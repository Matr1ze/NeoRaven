package xyz.daikirai.util;

import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.client.settings.KeyBinding;

public final class Zoom {
   private static KeyBinding zoomKey;

   private Zoom() {
   }

   public static void find() {
      for (KeyBinding k : Minecraft.func_71410_x().field_71474_y.field_74324_K) {
         if (k.func_151464_g().equals("of.key.zoom")) {
            zoomKey = k;
         }
      }
   }

   public static boolean isZooming() {
      return zoomKey != null && GameSettings.func_100015_a(zoomKey);
   }
}
