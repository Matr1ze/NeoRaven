package xyz.daikirai.module.render;

import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.render.WhiteDrizzleRenderer;

public final class WhiteDrizzleModule extends VisualModule {
   private static WhiteDrizzleModule instance;
   private final WhiteDrizzleRenderer renderer = new WhiteDrizzleRenderer();
   private final SliderSetting density = this.slider("Drizzle density", 100.0, 25.0, 180.0, 5.0, "%");
   private final SliderSetting opacity = this.slider("Drizzle opacity", 80.0, 10.0, 100.0, 5.0, "%");
   private final SliderSetting length = this.slider("Drizzle length", 1.0, 0.5, 2.0, 0.05, "x");
   private final SliderSetting breeze = this.slider("Drizzle breeze", 1.0, 0.0, 2.0, 0.05, "x");

   public WhiteDrizzleModule(int key) {
      super("White Drizzle", key);
      instance = this;
   }

   public static boolean active() {
      return instance != null && instance.isEnabled();
   }

   public static WhiteDrizzleRenderer begin(float partialTicks) {
      WhiteDrizzleModule module = instance;
      return !active()
         ? null
         : module.renderer
            .begin(partialTicks, module.density.getInput() / 100.0, module.opacity.getInput() / 100.0, module.length.getInput(), module.breeze.getInput());
   }
}
