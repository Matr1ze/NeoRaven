package xyz.daikirai.module.render;

import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.setting.SliderSetting;

public final class ZoomModule extends Module {
   public static ZoomModule instance;
   private static final float EPSILON = 5.0E-4F;
   private final SliderSetting distance = this.slider("Distance", 4.0, 1.5, 12.0, 0.5, "x");
   private final SliderSetting animation = this.slider("Animation", 180.0, 0.0, 500.0, 10.0, " ms");
   private float current;
   private long lastFrame;

   public ZoomModule(int key) {
      super("Zoom", Category.render, key);
      instance = this;
      this.setHoldBind(true);
   }

   private SliderSetting slider(String name, double value, double min, double max, double step, String suffix) {
      SliderSetting setting = new SliderSetting(name, "", suffix, value, min, max, step, null, null);
      this.registerSetting(setting);
      return setting;
   }

   public float distance() {
      return (float)Math.max(1.0, this.distance.getInput());
   }

   public void tick() {
      long now = System.nanoTime();
      float delta = this.lastFrame == 0L ? 16.0F : Math.min((float)(now - this.lastFrame) / 1000000.0F, 100.0F);
      this.lastFrame = now;
      this.tick(delta);
   }

   public void tick(float deltaMillis) {
      float target = this.isEnabled() ? 1.0F : 0.0F;
      float duration = (float)this.animation.getInput();
      if (duration <= 0.0F) {
         this.current = target;
      } else {
         float step = Math.min(1.0F, Math.max(0.0F, deltaMillis) / duration);
         float eased = 1.0F - (1.0F - step) * (1.0F - step) * (1.0F - step);
         this.current = this.current + (target - this.current) * eased;
         if (Math.abs(target - this.current) < 5.0E-4F) {
            this.current = target;
         }
      }
   }

   public float apply(float fov) {
      if (this.current <= 5.0E-4F) {
         return fov;
      }

      float eased = this.current * this.current * (3.0F - 2.0F * this.current);
      float zoomed = fov / this.distance();
      return fov + (zoomed - fov) * eased;
   }

   public float value() {
      return this.current;
   }

   @Override
   public void onEnable() {
      this.lastFrame = 0L;
   }

   public static void tickStatic() {
      ZoomModule module = instance;
      if (module != null) {
         module.tick();
      }
   }

   public static float applyStatic(float fov) {
      ZoomModule module = instance;
      return module == null ? fov : module.apply(fov);
   }
}
