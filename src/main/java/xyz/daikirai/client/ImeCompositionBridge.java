package xyz.daikirai.client;

import com.sun.jna.Memory;
import com.sun.jna.Native;
import com.sun.jna.Pointer;
import com.sun.jna.platform.win32.WinDef.HWND;
import com.sun.jna.platform.win32.WinDef.LPARAM;
import com.sun.jna.platform.win32.WinDef.LRESULT;
import com.sun.jna.platform.win32.WinDef.WPARAM;
import com.sun.jna.platform.win32.WinNT.HANDLE;
import com.sun.jna.win32.StdCallLibrary;
import com.sun.jna.win32.W32APIOptions;
import com.sun.jna.win32.StdCallLibrary.StdCallCallback;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.lwjgl.opengl.Display;

public final class ImeCompositionBridge {
   private static final int WM_IME_SETCONTEXT = 641;
   private static final int WM_IME_COMPOSITION = 271;
   private static final int WM_IME_ENDCOMPOSITION = 270;
   private static final int WM_IME_STARTCOMPOSITION = 269;
   private static final int WM_IME_NOTIFY = 642;
   private static final int GCS_COMPSTR = 8;
   private static final int GCS_CURSORPOS = 128;
   private static final int GCS_RESULTSTR = 2048;
   private static final int IMN_CHANGECANDIDATE = 3;
   private static final int IMN_CLOSECANDIDATE = 4;
   private static final int IMN_OPENCANDIDATE = 5;
   private static final long ISC_SHOWUI = 2147483663L;
   private static final int GWL_WNDPROC = -4;
   private static volatile String composition = "";
   private static volatile int caret;
   private static volatile String[] candidates = new String[0];
   private static volatile int selectedCandidate;
   private static volatile boolean active;
   private static boolean hooked;
   private static boolean unavailable;
   private static boolean callbackFailureLogged;
   private static final List<ImeCompositionBridge.WindowHook> hooks = new ArrayList<>();
   private static Pointer installedProc;
   private static Field displayImplementation;
   private static Field displayHwnd;
   private static boolean stateLogged;
   private static boolean visibilityDirty;
   private static boolean compositionReadLogged;
   private static boolean candidateReadLogged;
   private static HWND hookedWindow;
   private static boolean compositionLogged;

   private ImeCompositionBridge() {
   }

   public static synchronized void initialize() {
      if (!unavailable && isWindows() && Display.isCreated()) {
         try {
            if (displayImplementation == null) {
               displayImplementation = Display.class.getDeclaredField("display_impl");
               displayImplementation.setAccessible(true);
            }

            Object implementation = displayImplementation.get(null);
            if (displayHwnd == null) {
               displayHwnd = implementation.getClass().getDeclaredField("hwnd");
               displayHwnd.setAccessible(true);
            }

            long handle = displayHwnd.getLong(implementation);
            if (handle != 0L) {
               install(new HWND(new Pointer(handle)));
            }
         } catch (Throwable failure) {
            unavailable = true;
            System.err.println("[NeoRaven] In-game IME bridge unavailable: " + failure);
         }
      }
   }

   static synchronized void install(HWND hwnd) {
      Pointer current = Native.POINTER_SIZE == 8
         ? ImeCompositionBridge.User32Ext.INSTANCE.GetWindowLongPtr(hwnd, -4)
         : ImeCompositionBridge.User32Ext.INSTANCE.GetWindowLong(hwnd, -4);
      if (current != null && Pointer.nativeValue(current) != 0L) {
         if (!hooked || !hwnd.equals(hookedWindow) || !current.equals(installedProc)) {
            ImeCompositionBridge.WindowHook hook = new ImeCompositionBridge.WindowHook();
            hook.previous = Native.POINTER_SIZE == 8
               ? ImeCompositionBridge.User32Ext.INSTANCE.SetWindowLongPtr(hwnd, -4, hook.callback)
               : ImeCompositionBridge.User32Ext.INSTANCE.SetWindowLong(hwnd, -4, hook.callback);
            if (hook.previous != null && Pointer.nativeValue(hook.previous) != 0L) {
               hooks.add(hook);
               hookedWindow = hwnd;
               installedProc = Native.POINTER_SIZE == 8
                  ? ImeCompositionBridge.User32Ext.INSTANCE.GetWindowLongPtr(hwnd, -4)
                  : ImeCompositionBridge.User32Ext.INSTANCE.GetWindowLong(hwnd, -4);
               hooked = true;
               clear();
               stateLogged = false;
               visibilityDirty = true;
               System.out.println("[NeoRaven] IME window bridge installed on LWJGL HWND " + Pointer.nativeValue(hwnd.getPointer()));
            } else {
               throw new IllegalStateException("Cannot install IME window callback, Win32 error " + Native.getLastError());
            }
         }
      }
   }

   public static synchronized void setActive(boolean value) {
      if (!stateLogged || active != value) {
         stateLogged = true;
         System.out.println("[NeoRaven] IME in-game rendering " + (value ? "enabled" : "disabled"));
      }

      if (active != value || visibilityDirty) {
         visibilityDirty = false;
         active = value;
         clear();
         if (hooked) {
            try {
               ImeCompositionBridge.User32Ext.INSTANCE.SendMessage(hookedWindow, 641, new WPARAM(1L), new LPARAM(value ? 0L : 2147483663L));
            } catch (Throwable failure) {
               System.err.println("[NeoRaven] IME UI visibility update failed: " + failure);
            }
         }
      }
   }

   public static boolean hasInputContext() {
      if (!hooked) {
         return false;
      } else {
         HWND hwnd = hookedWindow;
         if (hwnd == null) {
            return false;
         } else {
            HANDLE context = ImeCompositionBridge.Imm32.INSTANCE.ImmGetContext(hwnd);
            if (context != null && Pointer.nativeValue(context.getPointer()) != 0L) {
               ImeCompositionBridge.Imm32.INSTANCE.ImmReleaseContext(hwnd, context);
               return true;
            } else {
               return false;
            }
         }
      }
   }

   public static boolean isActive() {
      return active && hooked;
   }

   public static String composition() {
      return composition;
   }

   public static int caret() {
      return caret;
   }

   public static String[] candidates() {
      return (String[])candidates.clone();
   }

   public static int selectedCandidate() {
      return selectedCandidate;
   }

   private static LRESULT handle(HWND hwnd, int message, WPARAM wParam, LPARAM lParam, Pointer previous) {
      if (message == 271 && !compositionLogged) {
         compositionLogged = true;
         System.out.println("[NeoRaven] IME composition message received; overlay active=" + active);
      }

      if (active) {
         if (message == 641) {
            lParam.setValue(lParam.longValue() & -2147483664L);
         } else {
            if (message == 269) {
               return new LRESULT(0L);
            }

            if (message == 271) {
               long flags = lParam.longValue();
               if ((flags & 136L) != 0L) {
                  readComposition(hwnd);
               }

               if ((flags & 8L) != 0L) {
                  readCandidates(hwnd);
               }

               if ((flags & 2048L) == 0L) {
                  return new LRESULT(0L);
               }
            } else if (message == 270) {
               clear();
            } else if (message == 642) {
               int notification = wParam.intValue();
               if (notification == 3 || notification == 5) {
                  readCandidates(hwnd);
                  return new LRESULT(0L);
               }

               if (notification == 4) {
                  candidates = new String[0];
                  selectedCandidate = 0;
                  return new LRESULT(0L);
               }
            }
         }
      }

      return forward(hwnd, message, wParam, lParam, previous);
   }

   private static LRESULT forward(HWND hwnd, int message, WPARAM wParam, LPARAM lParam, Pointer previous) {
      return previous == null ? new LRESULT(0L) : ImeCompositionBridge.User32Ext.INSTANCE.CallWindowProc(previous, hwnd, message, wParam, lParam);
   }

   private static void readComposition(HWND hwnd) {
      HANDLE context = ImeCompositionBridge.Imm32.INSTANCE.ImmGetContext(hwnd);
      if (context != null) {
         try {
            int bytes = ImeCompositionBridge.Imm32.INSTANCE.ImmGetCompositionStringW(context, 8, null, 0);
            if (bytes <= 0 || bytes > 65536) {
               composition = "";
               caret = 0;
               return;
            }

            char[] chars = new char[bytes / 2];
            ImeCompositionBridge.Imm32.INSTANCE.ImmGetCompositionStringW(context, 8, chars, bytes);
            composition = new String(chars);
            if (!compositionReadLogged && !composition.isEmpty()) {
               compositionReadLogged = true;
               System.out.println("[NeoRaven] IME preedit text available to overlay");
            }

            caret = Math.max(0, ImeCompositionBridge.Imm32.INSTANCE.ImmGetCompositionStringW(context, 128, null, 0));
         } finally {
            ImeCompositionBridge.Imm32.INSTANCE.ImmReleaseContext(hwnd, context);
         }
      }
   }

   private static void readCandidates(HWND hwnd) {
      HANDLE context = ImeCompositionBridge.Imm32.INSTANCE.ImmGetContext(hwnd);
      if (context != null) {
         try {
            int bytes = ImeCompositionBridge.Imm32.INSTANCE.ImmGetCandidateListW(context, 0, Pointer.NULL, 0);
            if (bytes < 24 || bytes > 1048576) {
               candidates = new String[0];
               selectedCandidate = 0;
            } else {
               Memory data = new Memory(bytes);
               int copied = ImeCompositionBridge.Imm32.INSTANCE.ImmGetCandidateListW(context, 0, data, bytes);
               if (copied >= 24 && copied <= bytes) {
                  bytes = copied;
                  int selected = data.getInt(12L);
                  int start = data.getInt(16L);
                  int total = data.getInt(8L);
                  if (total >= 0 && total <= (bytes - 24) / 4 && start >= 0 && start <= total) {
                     int count = Math.min(8, Math.min(total - start, Math.max(0, data.getInt(20L))));
                     String[] page = new String[count];

                     for (int i = 0; i < count; i++) {
                        long offset = data.getInt(24L + (start + i) * 4L) & 4294967295L;
                        if (offset < 24L + total * 4L || offset >= bytes || (offset & 1L) != 0L) {
                           return;
                        }

                        StringBuilder text = new StringBuilder();
                        long pos = offset;

                        while (true) {
                           if (pos + 1L < bytes) {
                              char ch = (char)(data.getShort(pos) & 65535);
                              if (ch != 0) {
                                 text.append(ch);
                                 pos += 2L;
                                 continue;
                              }
                           }

                           page[i] = text.toString();
                           break;
                        }
                     }

                     candidates = page;
                     if (!candidateReadLogged && page.length > 0) {
                        candidateReadLogged = true;
                        System.out.println("[NeoRaven] IME candidate page available to overlay (" + page.length + ")");
                     }

                     selectedCandidate = Math.max(0, Math.min(count - 1, selected - start));
                  }
               }
            }
         } finally {
            ImeCompositionBridge.Imm32.INSTANCE.ImmReleaseContext(hwnd, context);
         }
      }
   }

   private static void clear() {
      composition = "";
      caret = 0;
      candidates = new String[0];
      selectedCandidate = 0;
   }

   private static boolean isWindows() {
      return System.getProperty("os.name", "").toLowerCase(Locale.ROOT).startsWith("windows");
   }

   public interface Imm32 extends StdCallLibrary {
      ImeCompositionBridge.Imm32 INSTANCE = (ImeCompositionBridge.Imm32)Native.loadLibrary(
         "imm32", ImeCompositionBridge.Imm32.class, W32APIOptions.DEFAULT_OPTIONS
      );

      HANDLE ImmGetContext(HWND var1);

      boolean ImmReleaseContext(HWND var1, HANDLE var2);

      int ImmGetCompositionStringW(HANDLE var1, int var2, char[] var3, int var4);

      int ImmGetCandidateListW(HANDLE var1, int var2, Pointer var3, int var4);
   }

   public interface User32Ext extends StdCallLibrary {
      ImeCompositionBridge.User32Ext INSTANCE = (ImeCompositionBridge.User32Ext)Native.loadLibrary(
         "user32", ImeCompositionBridge.User32Ext.class, W32APIOptions.DEFAULT_OPTIONS
      );

      LRESULT CallWindowProc(Pointer var1, HWND var2, int var3, WPARAM var4, LPARAM var5);

      HWND GetActiveWindow();

      Pointer GetWindowLongPtr(HWND var1, int var2);

      Pointer GetWindowLong(HWND var1, int var2);

      Pointer SetWindowLongPtr(HWND var1, int var2, ImeCompositionBridge.WindowProc var3);

      Pointer SetWindowLong(HWND var1, int var2, ImeCompositionBridge.WindowProc var3);

      LRESULT SendMessage(HWND var1, int var2, WPARAM var3, LPARAM var4);
   }

   private static final class WindowHook {
      Pointer previous;
      final ImeCompositionBridge.WindowProc callback = (window, message, wParam, lParam) -> {
         try {
            return ImeCompositionBridge.handle(window, message, wParam, lParam, this.previous);
         } catch (Throwable failure) {
            if (!ImeCompositionBridge.callbackFailureLogged) {
               ImeCompositionBridge.callbackFailureLogged = true;
               System.err.println("[NeoRaven] IME message processing failed: " + failure);
            }

            return ImeCompositionBridge.forward(window, message, wParam, lParam, this.previous);
         }
      };

      private WindowHook() {
      }
   }

   public interface WindowProc extends StdCallCallback {
      LRESULT callback(HWND var1, int var2, WPARAM var3, LPARAM var4);
   }
}
