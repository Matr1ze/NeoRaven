package xyz.daikirai.module.render;

import xyz.daikirai.gui.onyx.render.Shader;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.SliderSetting;

public final class RainGlassModule extends VisualModule {
   public static final String NAME = "Rain Glass";
   private static RainGlassModule instance;
   private final SliderSetting mist = this.slider("Rain mist", 0.45, 0.0, 1.0, 0.01, "");
   private final SliderSetting density = this.slider("Rain density", 0.85, 0.2, 2.5, 0.01, "x");
   private final SliderSetting delay = this.slider("Rain flow delay", 1.2, 0.0, 5.0, 0.1, " s");
   private final SliderSetting amount = this.slider("Rain amount", 0.75, 0.1, 1.5, 0.01, "x");
   private final SliderSetting speed = this.slider("Rain speed", 1.0, 0.2, 3.0, 0.01, "x");
   private final SliderSetting scale = this.slider("Rain drop scale", 1.1, 0.5, 2.5, 0.01, "x");
   private final SliderSetting refraction = this.slider("Rain refraction", 1.1, 0.0, 2.5, 0.01, "x");
   private final SliderSetting trails = this.slider("Rain trails", 0.85, 0.0, 1.0, 0.01, "");
   private final ButtonSetting beads = this.toggle("Rain static drops", true);
   private long opened;
   private long lastFrame;
   private double staticPhase;
   private double flowPhase;
   private float flowStrength;

   public RainGlassModule(int key) {
      super("Rain Glass", key);
      instance = this;
   }

   public static RainGlassModule active() {
      return instance != null && instance.isEnabled() ? instance : null;
   }

   @Override
   public void onEnable() {
      this.opened = System.nanoTime();
      this.lastFrame = 0L;
      this.staticPhase = 0.0;
      this.flowPhase = 0.0;
      this.flowStrength = 0.0F;
   }

   public void updateFrame(long now) {
      double dt = this.lastFrame == 0L ? 0.0 : Math.min(0.1, Math.max(0.0, (now - this.lastFrame) * 1.0E-9));
      this.lastFrame = now;
      double startDelay = this.delay.getInput();
      double elapsed = (now - this.opened) * 1.0E-9;
      double ramp = startDelay <= 0.001 ? 1.0 : Math.max(0.0, Math.min(1.0, (elapsed - startDelay) / 1.5));
      this.flowStrength = (float)(ramp * ramp * (3.0 - 2.0 * ramp));
      this.staticPhase = this.staticPhase + dt * this.speed.getInput() * 0.08;
      this.flowPhase = this.flowPhase + dt * this.speed.getInput() * 0.2 * this.flowStrength;
   }

   public void upload(Shader shader) {
      shader.uniform1f("StaticTime", (float)this.staticPhase);
      shader.uniform1f("FlowTime", (float)this.flowPhase);
      shader.uniform1f("Amount", (float)this.amount.getInput());
      shader.uniform1f("Density", (float)this.density.getInput());
      shader.uniform1f("Refraction", (float)this.refraction.getInput());
      shader.uniform1f("TrailClear", (float)this.trails.getInput());
      shader.uniform1f("StaticDrops", this.beads.isToggled() ? 1.0F : 0.0F);
      shader.uniform1f("DropletScale", (float)this.scale.getInput());
      shader.uniform1f("FlowStrength", this.flowStrength);
      shader.uniform1f("MistStrength", (float)this.mist.getInput());
   }
}
