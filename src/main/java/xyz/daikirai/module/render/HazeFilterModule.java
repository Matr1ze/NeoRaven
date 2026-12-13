package xyz.daikirai.module.render;

import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.render.HazeRenderer;

/** Dreamy filter: chromatic dispersion, highlight overexposure and a soft haze that follows the terrain. */
public final class HazeFilterModule extends VisualModule {
    public final SliderSetting intensity = slider("Intensity", 0.9, 0, 1, 0.05, "");
    public final SliderSetting dispersion = slider("Dispersion", 0.85, 0, 1, 0.05, "");
    public final SliderSetting overexposure = slider("Overexposure", 0.85, 0, 1, 0.05, "");
    public final SliderSetting softness = slider("Softness", 0.85, 0, 1, 0.05, "");
    public final SliderSetting exitFlash = slider("Exit flash", 0.9, 0, 1, 0.05, "");
    public final ButtonSetting adaptive = toggle("Terrain adaptive", true);
    private final HazeRenderer renderer = new HazeRenderer();

    public HazeFilterModule(int key) { super("Haze Filter", key); }
    @Override public void onEnable() { renderer.reset(); }
    @Override public void onDisable() { renderer.dispose(); }

    // After Fog Blur (HIGHEST), before Cinematic (LOWEST).
    @SubscribeEvent(priority = EventPriority.LOW)
    public void render(RenderWorldLastEvent event) {
        if (mc.theWorld != null && mc.thePlayer != null) renderer.render(this, event.partialTicks);
    }
}
