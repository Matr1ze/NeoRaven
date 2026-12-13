package xyz.daikirai.module.render;

import net.minecraft.client.renderer.ActiveRenderInfo;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.render.RainSurface;
import xyz.daikirai.render.RainReflectionRenderer;
import xyz.daikirai.render.furiah.render.OptiFineCompat;

public final class RainReflectionsModule extends VisualModule {
    public static final String NAME = "Rain Reflections";
    private final SliderSetting quality = mode("Reflection quality", 0, "Classic", "Cinematic SSR");
    private final RainReflectionRenderer renderer = new RainReflectionRenderer();
    private final RainSurface surface = new RainSurface();
    private static RainReflectionsModule instance;

    public RainReflectionsModule(int key) {
        super(NAME, key);
        instance = this;
    }

    public static void splash(net.minecraft.world.World world, double x, double y, double z) {
        if (instance != null && instance.isEnabled() && instance.quality.getInput() == 1) {
            instance.surface.splash(world, x, y, z);
        }
    }

    public void resetProfileSettings() {
        quality.setValue(quality.defaultValue);
        surface.clear();
    }

    @Override public void onEnable() {
        renderer.reset();
    }

    @Override public void onDisable() {
        surface.clear();
        renderer.dispose();
    }

    @SubscribeEvent public void unload(WorldEvent.Unload event) {
        if (event.world.isRemote) onDisable();
    }

    @SubscribeEvent public void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        if (quality.getInput() == 0 || mc.theWorld == null || mc.theWorld.provider.getHasNoSky()
                || OptiFineCompat.shadersActive()) {
            surface.clear();
            return;
        }
        if (!mc.isGamePaused()) surface.tick(mc.theWorld);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void render(RenderWorldLastEvent event) {
        if (mc.theWorld == null || mc.theWorld.provider.getHasNoSky() || mc.getRenderViewEntity() == null) return;
        float rain = mc.theWorld.getRainStrength(event.partialTicks);
        RainSurface film = quality.getInput() == 0 ? null : surface;
        if (OptiFineCompat.shadersActive()) return;
        if (rain <= 0.01F && (film == null || !film.wet())) return;
        if (ActiveRenderInfo.getBlockAtEntityViewpoint(mc.theWorld, mc.getRenderViewEntity(), event.partialTicks)
                .getMaterial().isLiquid()) return;
        renderer.render(event.partialTicks, rain, film);
    }
}
