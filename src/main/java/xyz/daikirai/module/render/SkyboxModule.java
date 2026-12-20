package xyz.daikirai.module.render;

import xyz.daikirai.module.setting.ColorSetting;
import xyz.daikirai.module.setting.SliderSetting;

public final class SkyboxModule extends VisualModule {
   public static SkyboxModule instance;
   private static final int OCTAVES_FAST = 3;
   private static final int OCTAVES_BALANCED = 4;
   private static final int OCTAVES_DETAILED = 6;
   private final SliderSetting preset = this.mode("Preset", 0, "Clouds", "Thunder", "Pulsar");
   private final ColorSetting color = this.color("Color", -9335297);
   private final SliderSetting speed = this.slider("Animation speed", 1.0, 0.1, 5.0, 0.1, "x");
   private final SliderSetting scale = this.slider("Scale", 5.0, 1.0, 20.0, 0.5, "x");
   private final SliderSetting intensity = this.slider("Intensity", 1.0, 0.1, 5.0, 0.1, "%");
   private final SliderSetting strikeInterval = this.slider("Strike interval", 4.0, 1.0, 10.0, 0.5, "s");
   private final SliderSetting strikeChance = this.slider("Strike chance", 0.65, 0.0, 1.0, 0.05, "");
   private final SliderSetting strikeGlow = this.slider("Strike glow", 1.0, 0.1, 3.0, 0.1, "x");
   private final SliderSetting quality = this.mode("Quality", 1, "Fast", "Balanced", "Detailed");
   private final SliderSetting resolution = this.slider("Resolution", 50.0, 25.0, 100.0, 25.0, "%");

   public SkyboxModule(int key) {
      super("Skybox", key);
      instance = this;
      this.color.setAppearance(-9335297, false);
   }

   public int preset() {
      return (int)Math.round(this.preset.getInput());
   }

   public int color() {
      return this.color.color();
   }

   public float animationSpeed() {
      return (float)this.speed.getInput();
   }

   public float scale() {
      return (float)this.scale.getInput();
   }

   public float intensity() {
      return (float)(this.intensity.getInput() / 100.0);
   }

   public float strikeInterval() {
      return (float)this.strikeInterval.getInput();
   }

   public float strikeChance() {
      return (float)this.strikeChance.getInput();
   }

   public float strikeGlow() {
      return (float)this.strikeGlow.getInput();
   }

   public int octaves() {
      int index = (int)Math.round(this.quality.getInput());
      if (index <= 0) {
         return 3;
      } else {
         return index == 1 ? 4 : 6;
      }
   }

   public float resolution() {
      return (float)Math.max(0.25, Math.min(1.0, this.resolution.getInput() / 100.0));
   }
}
