package xyz.daikirai.gui.onyx.hud;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.opengl.GL11;
import xyz.daikirai.module.ClickGuiModule;

public final class HudViewMotion {
   private static final Minecraft mc = Minecraft.func_71410_x();
   private static float offsetX;
   private static float offsetY;
   private static float cameraTiltX;
   private static float cameraTiltY;
   private static float previousYaw;
   private static float previousPitch;
   private static boolean hasPreviousView;
   private static long previousUpdate;
   private static int renderDepth;
   private static boolean elementOriented;

   private HudViewMotion() {
   }

   public static void render(Runnable hud) {
      if (mc.field_71439_g != null
         && ClickGuiModule.hudViewMotion != null
         && ClickGuiModule.threeDimensionalHud != null
         && ClickGuiModule.hudMotionAmount != null
         && ClickGuiModule.threeDimensionalHudTilt != null) {
         updateMotion();
         boolean motion = ClickGuiModule.hudViewMotion.isToggled();
         boolean threeDimensional = ClickGuiModule.threeDimensionalHud.isToggled();
         if (!motion && !threeDimensional) {
            hud.run();
         } else {
            mc.field_71460_t.func_78478_c();
            GlStateManager.func_179094_E();
            if (threeDimensional) {
               GlStateManager.func_179128_n(5889);
               GlStateManager.func_179094_E();
               GlStateManager.func_179128_n(5888);
            }

            renderDepth++;
            afterOverlaySetup();

            try {
               hud.run();
            } finally {
               renderDepth--;
               if (threeDimensional) {
                  GlStateManager.func_179128_n(5889);
                  GlStateManager.func_179121_F();
                  GlStateManager.func_179128_n(5888);
               }

               GlStateManager.func_179121_F();
            }
         }
      } else {
         hud.run();
      }
   }

   public static void afterOverlaySetup() {
      if (renderDepth > 0) {
         if (ClickGuiModule.threeDimensionalHud.isToggled()) {
            setupPerspectiveProjection();
         }

         GlStateManager.func_179128_n(5888);
         applyTransform();
      }
   }

   public static void beginElement() {
      elementOriented = false;
   }

   public static void orientElement(float x) {
      if (renderDepth > 0 && !elementOriented && ClickGuiModule.threeDimensionalHud.isToggled()) {
         elementOriented = true;
         ScaledResolution resolution = new ScaledResolution(mc);
         float centerX = resolution.func_78326_a() * 0.5F;
         float halfWidth = Math.max(1.0F, centerX);
         float side = clamp((x - centerX) / halfWidth, -1.0F, 1.0F);
         float tilt = (float)ClickGuiModule.threeDimensionalHudTilt.getInput();
         float inwardYaw = -side * tilt;
         GlStateManager.func_179109_b(x, 0.0F, 0.0F);
         GlStateManager.func_179114_b(inwardYaw, 0.0F, 1.0F, 0.0F);
         GlStateManager.func_179109_b(-x, 0.0F, 0.0F);
      }
   }

   private static void setupPerspectiveProjection() {
      ScaledResolution resolution = new ScaledResolution(mc);
      double near = 1.0;
      double distance = 2000.0;
      double scale = near / distance;
      double width = resolution.func_78326_a();
      double height = resolution.func_78328_b();
      GlStateManager.func_179128_n(5889);
      GlStateManager.func_179096_D();
      GL11.glFrustum(0.0, width * scale, height * scale, 0.0, near, 4000.0);
      GlStateManager.func_179128_n(5888);
   }

   private static void applyTransform() {
      boolean motion = ClickGuiModule.hudViewMotion.isToggled();
      boolean threeDimensional = ClickGuiModule.threeDimensionalHud.isToggled();
      ScaledResolution resolution = new ScaledResolution(mc);
      float centerX = resolution.func_78326_a() * 0.5F;
      float centerY = resolution.func_78328_b() * 0.5F;
      GlStateManager.func_179109_b(centerX + (motion ? offsetX : 0.0F), centerY + (motion ? offsetY : 0.0F), 0.0F);
      if (threeDimensional) {
         float tilt = (float)ClickGuiModule.threeDimensionalHudTilt.getInput();
         GlStateManager.func_179114_b(clamp(tilt + cameraTiltX, -20.0F, 20.0F), 1.0F, 0.0F, 0.0F);
         GlStateManager.func_179114_b(clamp(cameraTiltY, -8.0F, 8.0F), 0.0F, 1.0F, 0.0F);
         GlStateManager.func_179152_a(0.96F, 0.96F, 1.0F);
      }

      GlStateManager.func_179109_b(-centerX, -centerY, 0.0F);
   }

   private static void updateMotion() {
      long now = System.currentTimeMillis();
      float yaw = mc.func_175598_ae().field_78735_i;
      float pitch = mc.func_175598_ae().field_78732_j;
      if (hasPreviousView) {
         float yawDelta = wrapDegrees(yaw - previousYaw);
         float pitchDelta = pitch - previousPitch;
         float strength = (float)ClickGuiModule.hudMotionAmount.getInput();
         offsetX = clamp(offsetX - yawDelta * strength, -22.0F, 22.0F);
         offsetY = clamp(offsetY + pitchDelta * strength, -16.0F, 16.0F);
         cameraTiltX = clamp(cameraTiltX + pitchDelta * 0.35F, -8.0F, 8.0F);
         cameraTiltY = clamp(cameraTiltY - yawDelta * 0.35F, -8.0F, 8.0F);
         long elapsed = Math.max(0L, Math.min(100L, now - previousUpdate));
         float decay = (float)Math.exp(-elapsed / 230.0);
         offsetX *= decay;
         offsetY *= decay;
         cameraTiltX *= decay;
         cameraTiltY *= decay;
      }

      previousYaw = yaw;
      previousPitch = pitch;
      previousUpdate = now;
      hasPreviousView = true;
   }

   private static float wrapDegrees(float angle) {
      while (angle >= 180.0F) {
         angle -= 360.0F;
      }

      while (angle < -180.0F) {
         angle += 360.0F;
      }

      return angle;
   }

   private static float clamp(float value, float min, float max) {
      return Math.max(min, Math.min(max, value));
   }
}
