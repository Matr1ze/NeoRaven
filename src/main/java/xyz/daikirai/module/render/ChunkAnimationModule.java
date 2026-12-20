package xyz.daikirai.module.render;

import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.render.ChunkLoadAnimator;

public final class ChunkAnimationModule extends VisualModule {
   public static ChunkAnimationModule instance;
   public final SliderSetting effect = this.mode(
      "Chunk effect", 0, "AC Rise", "AC Fall", "AC Fly In", "AC Scale", "CA From Bottom", "CA From Top", "CA Horizon", "CA Side Early", "CA Side Late"
   );
   public final SliderSetting duration = this.slider("Chunk duration", 1000.0, 100.0, 5000.0, 50.0, " ms");
   public final SliderSetting distance = this.slider("Chunk distance", 50.0, 16.0, 256.0, 1.0, " m");
   public final SliderSetting easing = this.mode("Chunk easing", 0, "Chunk Linear", "Chunk Sine", "Chunk Quadratic", "Chunk Elastic");
   public final ButtonSetting skipNearby = this.toggle("Skip nearby chunks", false);

   public ChunkAnimationModule(int key) {
      super("Chunk Animation", key);
      instance = this;
   }

   @Override
   public void onEnable() {
      ChunkLoadAnimator.stopAnimations();
   }

   @Override
   public void onDisable() {
      ChunkLoadAnimator.stopAnimations();
   }
}
