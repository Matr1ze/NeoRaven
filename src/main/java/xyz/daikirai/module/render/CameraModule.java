package xyz.daikirai.module.render;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.EntityRenderer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.entity.Entity;
import net.minecraft.util.MathHelper;
import net.minecraftforge.fml.relauncher.ReflectionHelper;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.SliderSetting;

public final class CameraModule extends Module {
   private static final Minecraft mc = Minecraft.func_71410_x();
   private static final float VANILLA_DISTANCE = 4.0F;
   private static final double MAX_OFFSET = 6.0;
   private static final double SNAP_DISTANCE_SQUARED = 64.0;
   public static CameraModule instance;
   public static SliderSetting smoothing;
   public static ButtonSetting smoothPitch;
   public static ButtonSetting firstPerson;
   public static SliderSetting distance;
   private float smoothYaw;
   private float smoothPitchValue;
   private float lastYaw;
   private float lastPitch;
   private long angleNanos;
   private double trailX;
   private double trailY;
   private double trailZ;
   private double lastX;
   private double lastY;
   private double lastZ;
   private boolean trailReady;
   private long trailNanos;
   private float trailOffsetX;
   private float trailOffsetY;
   private float trailOffsetZ;

   public CameraModule(int key) {
      super("Camera", Category.render, key);
      instance = this;
   }

   @Override
   public void link() {
      smoothing = (SliderSetting)ModuleManager.setting(this, "Smoothing");
      smoothPitch = (ButtonSetting)ModuleManager.setting(this, "Smooth pitch");
      firstPerson = (ButtonSetting)ModuleManager.setting(this, "First person");
      distance = (SliderSetting)ModuleManager.setting(this, "Distance");
   }

   @Override
   public String getInfo() {
      return smoothing == null ? null : (int)Math.round(smoothing.getInput()) + "%";
   }

   @Override
   public void onEnable() {
      this.reset();
      this.applyDistance();
   }

   @Override
   public void onDisable() {
      this.reset();
      this.restoreDistance();
   }

   @Override
   public void onUpdate() {
      this.applyDistance();
   }

   private void reset() {
      if (mc.field_71439_g != null) {
         this.smoothYaw = mc.field_71439_g.field_70177_z;
         this.smoothPitchValue = mc.field_71439_g.field_70125_A;
      }

      this.lastYaw = this.smoothYaw;
      this.lastPitch = this.smoothPitchValue;
      this.angleNanos = 0L;
      this.trailReady = false;
      this.trailNanos = 0L;
      this.trailOffsetX = this.trailOffsetY = this.trailOffsetZ = 0.0F;
   }

   private void applyDistance() {
      if (distance != null && this.isEnabled()) {
         if (ExtendCameraModule.instance == null || !ExtendCameraModule.instance.isEnabled()) {
            setThirdPersonDistance(4.0F * (float)(distance.getInput() / 100.0));
         }
      }
   }

   private void restoreDistance() {
      if (ExtendCameraModule.instance == null || !ExtendCameraModule.instance.isEnabled()) {
         setThirdPersonDistance(4.0F);
      }
   }

   private static void setThirdPersonDistance(float value) {
      try {
         ReflectionHelper.setPrivateValue(EntityRenderer.class, mc.field_71460_t, value, new String[]{"thirdPersonDistance", "field_78490_B"});
      } catch (Exception var2) {
      }
   }

   public static float cameraAngle(Entity entity, float value, boolean pitch, boolean previous) {
      float freelook = FreelookModule.cameraAngle(entity, value, pitch, previous);
      if (freelook != value) {
         return freelook;
      }

      CameraModule module = instance;
      if (module != null
         && module.isEnabled()
         && entity == mc.field_71439_g
         && smoothing != null
         && mc.field_71474_y.field_74320_O == 0
         && firstPerson != null
         && firstPerson.isToggled()) {
         module.step(entity);
         if (pitch) {
            return previous ? module.lastPitch : module.smoothPitchValue;
         } else {
            return previous ? module.lastYaw : module.smoothYaw;
         }
      } else {
         return value;
      }
   }

   private void step(Entity entity) {
      long now = System.nanoTime();
      float delta = this.angleNanos == 0L ? 16.0F : Math.min(100.0F, (float)(now - this.angleNanos) / 1000000.0F);
      this.angleNanos = now;
      float rate = (float)easing(delta, smoothing.getInput());
      this.lastYaw = this.smoothYaw;
      this.lastPitch = this.smoothPitchValue;
      float yawDiff = MathHelper.func_76142_g(entity.field_70177_z - this.smoothYaw);
      this.smoothYaw += yawDiff * rate;
      if (smoothPitch != null && !smoothPitch.isToggled()) {
         this.smoothPitchValue = entity.field_70125_A;
      } else {
         this.smoothPitchValue = this.smoothPitchValue + (entity.field_70125_A - this.smoothPitchValue) * rate;
      }
   }

   private static double easing(float delta, double percent) {
      return percent <= 0.0 ? 1.0 : 1.0 - Math.exp(-delta / (Math.max(1.0, percent) / 100.0 * 400.0));
   }

   public static void applyTrail(float partialTicks) {
      CameraModule module = instance;
      if (module != null && module.isEnabled() && smoothing != null) {
         if (mc.field_71474_y.field_74320_O != 0 && !mc.field_71474_y.field_74325_U) {
            Entity view = mc.func_175606_aa();
            if (view != null) {
               module.updateTrail(view, partialTicks);
               if (module.trailOffsetX != 0.0F || module.trailOffsetY != 0.0F || module.trailOffsetZ != 0.0F) {
                  GlStateManager.func_179109_b(-module.trailOffsetX, -module.trailOffsetY, -module.trailOffsetZ);
               }
            }
         }
      }
   }

   private void updateTrail(Entity view, float partialTicks) {
      double x = view.field_70169_q + (view.field_70165_t - view.field_70169_q) * partialTicks;
      double y = view.field_70167_r + (view.field_70163_u - view.field_70167_r) * partialTicks;
      double z = view.field_70166_s + (view.field_70161_v - view.field_70166_s) * partialTicks;
      long now = System.nanoTime();
      float delta = this.trailNanos == 0L ? 16.0F : Math.min(100.0F, (float)(now - this.trailNanos) / 1000000.0F);
      if (this.trailNanos == 0L || !(delta < 1.0F)) {
         this.trailNanos = now;
         double rate = easing(delta, smoothing.getInput());
         if (!this.trailReady) {
            this.trailReady = true;
            this.trailX = x;
            this.trailY = y;
            this.trailZ = z;
         } else {
            double jumpX = x - this.lastX;
            double jumpY = y - this.lastY;
            double jumpZ = z - this.lastZ;
            if (jumpX * jumpX + jumpY * jumpY + jumpZ * jumpZ > 64.0) {
               this.trailX = x;
               this.trailY = y;
               this.trailZ = z;
            } else {
               this.trailX = this.trailX + (x - this.trailX) * rate;
               this.trailY = this.trailY + (y - this.trailY) * rate;
               this.trailZ = this.trailZ + (z - this.trailZ) * rate;
            }
         }

         this.lastX = x;
         this.lastY = y;
         this.lastZ = z;
         double offsetX = this.trailX - x;
         double offsetY = this.trailY - y;
         double offsetZ = this.trailZ - z;
         double length = Math.sqrt(offsetX * offsetX + offsetY * offsetY + offsetZ * offsetZ);
         if (length > 6.0) {
            double scale = 6.0 / length;
            offsetX *= scale;
            offsetY *= scale;
            offsetZ *= scale;
         }

         this.trailOffsetX = (float)offsetX;
         this.trailOffsetY = (float)offsetY;
         this.trailOffsetZ = (float)offsetZ;
      }
   }
}
