package xyz.daikirai.module.render;

import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.render.WhiteDrizzleRenderer;

public final class WhiteDrizzleModule extends VisualModule {
    private static WhiteDrizzleModule instance;
    private final WhiteDrizzleRenderer renderer = new WhiteDrizzleRenderer();
    private final SliderSetting density = slider("Drizzle density", 100, 25, 180, 5, "%");
    private final SliderSetting opacity = slider("Drizzle opacity", 80, 10, 100, 5, "%");
    private final SliderSetting length = slider("Drizzle length", 1, .5, 2, .05, "x");
    private final SliderSetting breeze = slider("Drizzle breeze", 1, 0, 2, .05, "x");

    public WhiteDrizzleModule(int key) {
        super("White Drizzle", key);
        instance = this;
    }

    public static boolean active() {
        return instance != null && instance.isEnabled();
    }

    public static WhiteDrizzleRenderer begin(float partialTicks) {
        WhiteDrizzleModule module = instance;
        if (!active()) return null;
        return module.renderer.begin(partialTicks, module.density.getInput() / 100,
                module.opacity.getInput() / 100, module.length.getInput(), module.breeze.getInput());
    }
}
