package xyz.daikirai.module.render;

import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import xyz.daikirai.client.Overlay;
import xyz.daikirai.gui.onyx.hud.HudViewMotion;
import xyz.daikirai.module.ClickGuiModule;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.music.LyricCardHud;

public final class LyricCardModule extends VisualModule {
    public static final String NAME = "Lyric Card";
    public static LyricCardModule instance;

    public final SliderSetting scale = slider("HUD scale", 100, 60, 160, 5, "%");
    public final SliderSetting opacity = slider("Background opacity", 88, 0, 100, 1, "%");
    public final SliderSetting positionX = slider("Position X", 50, 0, 100, 1, "%");
    public final SliderSetting positionY = slider("Position Y", 0, 0, 100, 1, "%");
    private final LyricCardHud hud = new LyricCardHud();

    public LyricCardModule(int key) {
        super(NAME, key);
        instance = this;
    }

    @Override
    public void onDisable() {
        hud.reset();
    }

    @SubscribeEvent
    public void onRenderTick(TickEvent.RenderTickEvent event) {
        if (event.phase == TickEvent.Phase.END && Overlay.canRender()) {
            ClickGuiModule.sync();
            HudViewMotion.render(this::draw);
        }
    }

    public static void renderHud() {
        if (instance != null && instance.isEnabled()) instance.draw();
    }

    private void draw() {
        if (!mc.gameSettings.hideGUI && !mc.gameSettings.showDebugInfo) hud.render(this);
    }
}
