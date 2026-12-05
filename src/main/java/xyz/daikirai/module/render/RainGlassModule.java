package xyz.daikirai.module.render;

import xyz.daikirai.gui.onyx.render.Shader;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.SliderSetting;

/** The rain material for HUD backgrounds that already use frosted glass. */
public final class RainGlassModule extends VisualModule {
    public static final String NAME = "Rain Glass";
    private static RainGlassModule instance;

    private final SliderSetting mist = slider("Rain mist", .45, 0, 1, .01, "");
    private final SliderSetting density = slider("Rain density", .85, .2, 2.5, .01, "x");
    private final SliderSetting delay = slider("Rain flow delay", 1.2, 0, 5, .1, " s");
    private final SliderSetting amount = slider("Rain amount", .75, .1, 1.5, .01, "x");
    private final SliderSetting speed = slider("Rain speed", 1, .2, 3, .01, "x");
    private final SliderSetting scale = slider("Rain drop scale", 1.1, .5, 2.5, .01, "x");
    private final SliderSetting refraction = slider("Rain refraction", 1.1, 0, 2.5, .01, "x");
    private final SliderSetting trails = slider("Rain trails", .85, 0, 1, .01, "");
    private final ButtonSetting beads = toggle("Rain static drops", true);

    private long opened;
    private long lastFrame;
    private double staticPhase;
    private double flowPhase;
    private float flowStrength;

    public RainGlassModule(int key) {
        super(NAME, key);
        instance = this;
    }

    public static RainGlassModule active() {
        return instance != null && instance.isEnabled() ? instance : null;
    }

    @Override
    public void onEnable() {
        opened = System.nanoTime();
        lastFrame = 0;
        staticPhase = 0;
        flowPhase = 0;
        flowStrength = 0;
    }

    public void updateFrame(long now) {
        double dt = lastFrame == 0 ? 0.0 : Math.min(.1, Math.max(0.0, (now - lastFrame) * 1.0e-9));
        lastFrame = now;
        double startDelay = delay.getInput();
        double elapsed = (now - opened) * 1.0e-9;
        double ramp = startDelay <= 0.001 ? 1.0 : Math.max(0.0, Math.min(1.0, (elapsed - startDelay) / 1.5));
        flowStrength = (float) (ramp * ramp * (3.0 - 2.0 * ramp));
        staticPhase += dt * speed.getInput() * .08;
        flowPhase += dt * speed.getInput() * .2 * flowStrength;
    }

    public void upload(Shader shader) {
        shader.uniform1f("StaticTime", (float) staticPhase);
        shader.uniform1f("FlowTime", (float) flowPhase);
        shader.uniform1f("Amount", (float) amount.getInput());
        shader.uniform1f("Density", (float) density.getInput());
        shader.uniform1f("Refraction", (float) refraction.getInput());
        shader.uniform1f("TrailClear", (float) trails.getInput());
        shader.uniform1f("StaticDrops", beads.isToggled() ? 1F : 0F);
        shader.uniform1f("DropletScale", (float) scale.getInput());
        shader.uniform1f("FlowStrength", flowStrength);
        shader.uniform1f("MistStrength", (float) mist.getInput());
    }
}
