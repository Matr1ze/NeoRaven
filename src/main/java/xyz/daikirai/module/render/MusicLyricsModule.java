package xyz.daikirai.module.render;

import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import xyz.daikirai.client.Overlay;
import xyz.daikirai.gui.onyx.hud.HudViewMotion;
import xyz.daikirai.module.ClickGuiModule;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.ColorSetting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.music.LyricHud;

/** On-screen lyrics for the built-in player. The module owns only this HUD. */
public final class MusicLyricsModule extends VisualModule {
    public static final String NAME = "Music Lyrics";
    public static MusicLyricsModule instance;

    public final SliderSetting effect = mode("Lyric effect", 0, "Scroll", "Fade in", "Slide in", "Aurora");
    public final SliderSetting alignment = mode("Lyric alignment", 1, "Left", "Center", "Right", "Karaoke");
    public final SliderSetting width = slider("Width", 320, 120, 600, 5, "");
    public final SliderSetting height = slider("Height", 104, 50, 250, 1, "");
    public final SliderSetting positionX = slider("Position X", 50, 0, 100, 1, "%");
    public final SliderSetting positionY = slider("Position Y", 85, 0, 100, 1, "%");
    public final ButtonSetting singleLine = toggle("Single line", false);
    public final ButtonSetting translation = toggle("Show translation", true);
    public final ButtonSetting romanisation = toggle("Prefer romanization", false);
    public final ButtonSetting shadow = toggle("Text shadow", true);
    public final ColorSetting glow = color("Lyric glow color", 0xFF8CD7FF);
    public final ButtonSetting audioReactive = toggle("Audio reactive", true);
    private final LyricHud hud = new LyricHud();

    public MusicLyricsModule(int key) {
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
