package xyz.daikirai.module.render;

import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.render.ChunkLoadAnimator;

/** Client-side terrain presentation only; never changes chunk data or collision. */
public final class ChunkAnimationModule extends VisualModule {
    public static ChunkAnimationModule instance;
    public final SliderSetting effect = mode("Chunk effect", 0,
            "AC Rise", "AC Fall", "AC Fly In", "AC Scale",
            "CA From Bottom", "CA From Top", "CA Horizon", "CA Side Early", "CA Side Late");
    public final SliderSetting duration = slider("Chunk duration", 1000, 100, 5000, 50, " ms");
    public final SliderSetting distance = slider("Chunk distance", 50, 16, 256, 1, " m");
    public final SliderSetting easing = mode("Chunk easing", 0,
            "Chunk Linear", "Chunk Sine", "Chunk Quadratic", "Chunk Elastic");
    public final ButtonSetting skipNearby = toggle("Skip nearby chunks", false);
    public ChunkAnimationModule(int key) {
        super("Chunk Animation", key);
        instance = this;
    }
    @Override public void onEnable() { ChunkLoadAnimator.stopAnimations(); }
    @Override public void onDisable() { ChunkLoadAnimator.stopAnimations(); }
}
