package xyz.daikirai.gui.onyx.hud;

import net.minecraft.client.Minecraft;
import xyz.daikirai.client.Overlay;

public final class HudReturn {
   private static boolean pending;
   private static boolean shadePass;
   private static long start;
   private static Object world;

   private HudReturn() {
   }

   public static void arm() {
      pending = true;
      start = 0L;
      world = Minecraft.func_71410_x().field_71441_e;
   }

   public static void shadePass(boolean value) {
      shadePass = value;
   }

   public static void cancel() {
      pending = false;
      start = 0L;
   }

   public static float elapsed() {
      Minecraft mc = Minecraft.func_71410_x();
      if (world == mc.field_71441_e && mc.field_71441_e != null) {
         if ((Overlay.canRender() || shadePass) && pending) {
            long now = System.nanoTime();
            if (start == 0L) {
               start = now;
            }

            float seconds = (float)(now - start) / 1.0E9F;
            if (seconds >= 0.85F) {
               cancel();
               return -1.0F;
            } else {
               return seconds;
            }
         } else {
            return -1.0F;
         }
      } else {
         cancel();
         return -1.0F;
      }
   }

   public static float displacement(float seconds) {
      return (float)(Math.exp(-8.0F * seconds) * (Math.cos(14.0F * seconds) + 0.5714285714285714 * Math.sin(14.0F * seconds)));
   }
}
