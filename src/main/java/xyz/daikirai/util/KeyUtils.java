package xyz.daikirai.util;

import java.lang.reflect.Field;
import java.nio.ByteBuffer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.client.settings.KeyBinding;
import net.minecraftforge.client.event.MouseEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.relauncher.ReflectionHelper;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

public final class KeyUtils {
   private static final Minecraft mc = Minecraft.func_71410_x();
   public static boolean simulatingMouse;
   private static Field eventButton;
   private static Field eventButtonState;
   private static Field mouseButtons;

   private KeyUtils() {
   }

   public static boolean isDown(KeyBinding keyBinding) {
      return GameSettings.func_100015_a(keyBinding);
   }

   public static boolean isDown(int code) {
      return code != 0 && (code < 0 ? Mouse.isButtonDown(code + 100) : Keyboard.isKeyDown(code));
   }

   public static void press(KeyBinding keyBinding) {
      KeyBinding.func_74510_a(keyBinding.func_151463_i(), true);
      KeyBinding.func_74507_a(keyBinding.func_151463_i());
   }

   public static void release(KeyBinding keyBinding) {
      KeyBinding.func_74510_a(keyBinding.func_151463_i(), false);
   }

   public static void click(KeyBinding keyBinding) {
      press(keyBinding);
      release(keyBinding);
   }

   public static int heldHotbarKey() {
      for (int i = 0; i < 9; i++) {
         if (isDown(mc.field_71474_y.field_151456_ac[i])) {
            return i;
         }
      }

      return -1;
   }

   public static boolean simulateMouse(int button, boolean state) {
      boolean notCancelled = true;

      try {
         if (eventButton == null) {
            eventButton = ReflectionHelper.findField(MouseEvent.class, new String[]{"button"});
            eventButtonState = ReflectionHelper.findField(MouseEvent.class, new String[]{"buttonstate"});
            mouseButtons = ReflectionHelper.findField(Mouse.class, new String[]{"buttons"});
         }

         MouseEvent mouseEvent = new MouseEvent();
         eventButton.set(mouseEvent, button);
         eventButtonState.set(mouseEvent, state);
         simulatingMouse = true;
         notCancelled = !MinecraftForge.EVENT_BUS.post(mouseEvent);
         simulatingMouse = false;
         if (notCancelled) {
            ByteBuffer byteBuffer = (ByteBuffer)mouseButtons.get(null);
            if (button >= 0 && button < byteBuffer.limit()) {
               byteBuffer.put(button, (byte)(state ? 1 : 0));
            }
         }
      } catch (IllegalAccessException var5) {
      }

      return notCancelled;
   }
}
