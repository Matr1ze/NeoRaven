package xyz.daikirai.client;

import com.sun.jna.Memory;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import org.lwjgl.opengl.Display;
import com.sun.jna.Pointer;
import com.sun.jna.platform.win32.WinDef.HWND;
import com.sun.jna.platform.win32.WinDef.LPARAM;
import com.sun.jna.platform.win32.WinDef.LRESULT;
import com.sun.jna.platform.win32.WinDef.WPARAM;
import com.sun.jna.platform.win32.WinNT.HANDLE;
import com.sun.jna.win32.StdCallLibrary.StdCallCallback;
import com.sun.jna.win32.W32APIOptions;

/**
 * Windows IME composition bridge. Message handling follows the WM_IME_COMPOSITION approach used
 * by IMBlocker (GPL-3.0); this 1.8.9 implementation is adapted for LWJGL 2 and NeoRaven's renderer.
 */
public final class ImeCompositionBridge {
    private static final int WM_IME_SETCONTEXT = 0x0281;
    private static final int WM_IME_COMPOSITION = 0x010F;
    private static final int WM_IME_ENDCOMPOSITION = 0x010E;
    private static final int WM_IME_STARTCOMPOSITION = 0x010D;
    private static final int WM_IME_NOTIFY = 0x0282;
    private static final int GCS_COMPSTR = 0x0008;
    private static final int GCS_CURSORPOS = 0x0080;
    private static final int GCS_RESULTSTR = 0x0800;
    private static final int IMN_CHANGECANDIDATE = 0x0003;
    private static final int IMN_CLOSECANDIDATE = 0x0004;
    private static final int IMN_OPENCANDIDATE = 0x0005;
    private static final long ISC_SHOWUI = 0x8000000FL;
    private static final int GWL_WNDPROC = -4;

    public interface Imm32 extends com.sun.jna.win32.StdCallLibrary {
        Imm32 INSTANCE = (Imm32) com.sun.jna.Native.loadLibrary("imm32", Imm32.class, W32APIOptions.DEFAULT_OPTIONS);
        HANDLE ImmGetContext(HWND hwnd);
        boolean ImmReleaseContext(HWND hwnd, HANDLE context);
        int ImmGetCompositionStringW(HANDLE context, int index, char[] buffer, int bytes);
        int ImmGetCandidateListW(HANDLE context, int index, Pointer buffer, int bytes);
    }

    public interface User32Ext extends com.sun.jna.win32.StdCallLibrary {
        User32Ext INSTANCE = (User32Ext) com.sun.jna.Native.loadLibrary("user32", User32Ext.class, W32APIOptions.DEFAULT_OPTIONS);
        LRESULT CallWindowProc(Pointer previous, HWND hwnd, int message, WPARAM wParam, LPARAM lParam);
        HWND GetActiveWindow();
        Pointer GetWindowLongPtr(HWND hwnd, int index);
        Pointer GetWindowLong(HWND hwnd, int index);
        // Let JNA marshal the callback. CallbackReference is package-private in JNA 3.4.0.
        Pointer SetWindowLongPtr(HWND hwnd, int index, WindowProc proc);
        Pointer SetWindowLong(HWND hwnd, int index, WindowProc proc);
        LRESULT SendMessage(HWND hwnd, int message, WPARAM wParam, LPARAM lParam);
    }

    public interface WindowProc extends StdCallCallback {
        LRESULT callback(HWND hwnd, int message, WPARAM wParam, LPARAM lParam);
    }

    private static volatile String composition = "";
    private static volatile int caret;
    private static volatile String[] candidates = new String[0];
    private static volatile int selectedCandidate;
    private static volatile boolean active;
    private static boolean hooked;
    private static boolean unavailable;
    private static boolean callbackFailureLogged;
    // Keep every callback in a subclass chain alive until process exit. Each callback must
    // forward to its own predecessor, including when another native library subclasses us.
    private static final List<WindowHook> hooks = new ArrayList<WindowHook>();
    private static Pointer installedProc;
    private static Field displayImplementation;
    private static Field displayHwnd;
    private static boolean stateLogged;
    private static boolean visibilityDirty;
    private static boolean compositionReadLogged;
    private static boolean candidateReadLogged;

    private static final class WindowHook {
        Pointer previous;
        final WindowProc callback = (window, message, wParam, lParam) -> {
            try {
                return handle(window, message, wParam, lParam, previous);
            } catch (Throwable failure) {
                if (!callbackFailureLogged) {
                    callbackFailureLogged = true;
                    System.err.println("[NeoRaven] IME message processing failed: " + failure);
                }
                return forward(window, message, wParam, lParam, previous);
            }
        };
    }
    private static HWND hookedWindow;
    private static boolean compositionLogged;

    private ImeCompositionBridge() { }

    /** Called on the client thread until the Minecraft window is available. */
    public static synchronized void initialize() {
        if (unavailable || !isWindows() || !Display.isCreated()) return;
        try {
            // GetActiveWindow can select a launcher/splash window and does not track
            // Display.setDisplayMode/setFullscreen, which destroy and recreate the HWND.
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
            if (handle != 0L) install(new HWND(new Pointer(handle)));
        } catch (Throwable failure) {
            unavailable = true;
            System.err.println("[NeoRaven] In-game IME bridge unavailable: " + failure);
        }
    }

    static synchronized void install(HWND hwnd) {
        Pointer current = com.sun.jna.Native.POINTER_SIZE == 8
                ? User32Ext.INSTANCE.GetWindowLongPtr(hwnd, GWL_WNDPROC)
                : User32Ext.INSTANCE.GetWindowLong(hwnd, GWL_WNDPROC);
        if (current == null || Pointer.nativeValue(current) == 0L) return;
        if (hooked && hwnd.equals(hookedWindow) && current.equals(installedProc)) return;
        WindowHook hook = new WindowHook();
        hook.previous = com.sun.jna.Native.POINTER_SIZE == 8
                ? User32Ext.INSTANCE.SetWindowLongPtr(hwnd, GWL_WNDPROC, hook.callback)
                : User32Ext.INSTANCE.SetWindowLong(hwnd, GWL_WNDPROC, hook.callback);
        if (hook.previous == null || Pointer.nativeValue(hook.previous) == 0L)
            throw new IllegalStateException("Cannot install IME window callback, Win32 error "
                    + com.sun.jna.Native.getLastError());
        hooks.add(hook);
        hookedWindow = hwnd;
        installedProc = com.sun.jna.Native.POINTER_SIZE == 8
                ? User32Ext.INSTANCE.GetWindowLongPtr(hwnd, GWL_WNDPROC)
                : User32Ext.INSTANCE.GetWindowLong(hwnd, GWL_WNDPROC);
        hooked = true;
        clear();
        stateLogged = false;
        visibilityDirty = true;
        System.out.println("[NeoRaven] IME window bridge installed on LWJGL HWND "
                + Pointer.nativeValue(hwnd.getPointer()));
    }

    public static synchronized void setActive(boolean value) {
        if (!stateLogged || active != value) {
            stateLogged = true;
            System.out.println("[NeoRaven] IME in-game rendering " + (value ? "enabled" : "disabled"));
        }
        if (active == value && !visibilityDirty) return;
        visibilityDirty = false;
        active = value;
        clear();
        if (hooked) {
            // Apply UI visibility immediately, even when the window already has focus.
            try {
                User32Ext.INSTANCE.SendMessage(hookedWindow, WM_IME_SETCONTEXT, new WPARAM(1L),
                        new LPARAM(value ? 0L : ISC_SHOWUI));
            } catch (Throwable failure) {
                System.err.println("[NeoRaven] IME UI visibility update failed: " + failure);
            }
        }
    }
    /** Detect a context restored by Windows after a focus or input-language change. */
    public static boolean hasInputContext() {
        if (!hooked) return false;
        HWND hwnd = hookedWindow;
        if (hwnd == null) return false;
        HANDLE context = Imm32.INSTANCE.ImmGetContext(hwnd);
        if (context == null || Pointer.nativeValue(context.getPointer()) == 0L) return false;
        Imm32.INSTANCE.ImmReleaseContext(hwnd, context);
        return true;
    }

    public static boolean isActive() { return active && hooked; }
    public static String composition() { return composition; }
    public static int caret() { return caret; }
    public static String[] candidates() { return candidates.clone(); }
    public static int selectedCandidate() { return selectedCandidate; }

    private static LRESULT handle(HWND hwnd, int message, WPARAM wParam, LPARAM lParam, Pointer previous) {
        if (message == WM_IME_COMPOSITION && !compositionLogged) {
            compositionLogged = true;
            System.out.println("[NeoRaven] IME composition message received; overlay active=" + active);
        }
        if (active) {
            if (message == WM_IME_SETCONTEXT) {
                lParam.setValue(lParam.longValue() & ~ISC_SHOWUI);
            } else if (message == WM_IME_STARTCOMPOSITION) {
                return new LRESULT(0L);
            } else if (message == WM_IME_COMPOSITION) {
                long flags = lParam.longValue();
                if ((flags & (GCS_COMPSTR | GCS_CURSORPOS)) != 0L) readComposition(hwnd);
                if ((flags & GCS_COMPSTR) != 0L) readCandidates(hwnd);
                if ((flags & GCS_RESULTSTR) == 0L) return new LRESULT(0L);
            } else if (message == WM_IME_ENDCOMPOSITION) {
                clear();
            } else if (message == WM_IME_NOTIFY) {
                int notification = wParam.intValue();
                if (notification == IMN_CHANGECANDIDATE || notification == IMN_OPENCANDIDATE) {
                    readCandidates(hwnd);
                    return new LRESULT(0L);
                }
                if (notification == IMN_CLOSECANDIDATE) {
                    candidates = new String[0];
                    selectedCandidate = 0;
                    return new LRESULT(0L);
                }
            }
        }
        return forward(hwnd, message, wParam, lParam, previous);
    }

    private static LRESULT forward(HWND hwnd, int message, WPARAM wParam, LPARAM lParam, Pointer previous) {
        return previous == null ? new LRESULT(0L)
                : User32Ext.INSTANCE.CallWindowProc(previous, hwnd, message, wParam, lParam);
    }

    private static void readComposition(HWND hwnd) {
        HANDLE context = Imm32.INSTANCE.ImmGetContext(hwnd);
        if (context == null) return;
        try {
            int bytes = Imm32.INSTANCE.ImmGetCompositionStringW(context, GCS_COMPSTR, null, 0);
            if (bytes <= 0 || bytes > 65536) { composition = ""; caret = 0; return; }
            char[] chars = new char[bytes / 2];
            Imm32.INSTANCE.ImmGetCompositionStringW(context, GCS_COMPSTR, chars, bytes);
            composition = new String(chars);
            if (!compositionReadLogged && !composition.isEmpty()) {
                compositionReadLogged = true;
                System.out.println("[NeoRaven] IME preedit text available to overlay");
            }
            caret = Math.max(0, Imm32.INSTANCE.ImmGetCompositionStringW(context, GCS_CURSORPOS, null, 0));
        } finally {
            Imm32.INSTANCE.ImmReleaseContext(hwnd, context);
        }
    }

    private static void readCandidates(HWND hwnd) {
        HANDLE context = Imm32.INSTANCE.ImmGetContext(hwnd);
        if (context == null) return;
        try {
            int bytes = Imm32.INSTANCE.ImmGetCandidateListW(context, 0, Pointer.NULL, 0);
            if (bytes < 24 || bytes > 1048576) { candidates = new String[0]; selectedCandidate = 0; return; }
            Memory data = new Memory(bytes);
            int copied = Imm32.INSTANCE.ImmGetCandidateListW(context, 0, data, bytes);
            if (copied < 24 || copied > bytes) return;
            bytes = copied;
            int selected = data.getInt(12);
            int start = data.getInt(16);
            int total = data.getInt(8);
            if (total < 0 || total > (bytes - 24) / 4 || start < 0 || start > total) return;
            int count = Math.min(8, Math.min(total - start, Math.max(0, data.getInt(20))));
            String[] page = new String[count];
            for (int i = 0; i < count; i++) {
                long offset = data.getInt(24L + (long) (start + i) * 4L) & 0xffffffffL;
                if (offset < 24L + total * 4L || offset >= bytes || (offset & 1L) != 0L) return;
                StringBuilder text = new StringBuilder();
                for (long pos = offset; pos + 1 < bytes; pos += 2) {
                    char ch = (char) (data.getShort(pos) & 0xffff);
                    if (ch == 0) break;
                    text.append(ch);
                }
                page[i] = text.toString();
            }
            candidates = page;
            if (!candidateReadLogged && page.length > 0) {
                candidateReadLogged = true;
                System.out.println("[NeoRaven] IME candidate page available to overlay (" + page.length + ")");
            }
            selectedCandidate = Math.max(0, Math.min(count - 1, selected - start));
        } finally {
            Imm32.INSTANCE.ImmReleaseContext(hwnd, context);
        }
    }

    private static void clear() {
        composition = "";
        caret = 0;
        candidates = new String[0];
        selectedCandidate = 0;
    }

    private static boolean isWindows() {
        return System.getProperty("os.name", "").toLowerCase(java.util.Locale.ROOT).startsWith("windows");
    }
}
