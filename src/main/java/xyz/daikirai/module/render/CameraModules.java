package xyz.daikirai.module.render;

public final class CameraModules {
   private CameraModules() {
   }

   public static float hurtCam() {
      return NoHurtCamModule.instance != null && NoHurtCamModule.instance.isEnabled() ? (int)NoHurtCamModule.multiplier.getInput() : 14.0F;
   }

   public static boolean shouldCameraClip() {
      return NoCameraClipModule.instance == null || !NoCameraClipModule.instance.isEnabled();
   }
}
