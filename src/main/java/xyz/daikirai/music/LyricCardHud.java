package xyz.daikirai.music;

import java.util.List;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.ResourceLocation;
import xyz.daikirai.client.UiLanguage;
import xyz.daikirai.gui.onyx.hud.ChatHudDrag;
import xyz.daikirai.gui.onyx.hud.HudViewMotion;
import xyz.daikirai.gui.onyx.material.Material;
import xyz.daikirai.gui.onyx.material.Theme;
import xyz.daikirai.gui.onyx.render.Anim;
import xyz.daikirai.gui.onyx.render.Blur;
import xyz.daikirai.gui.onyx.render.Ease;
import xyz.daikirai.gui.onyx.render.HudBlur;
import xyz.daikirai.gui.onyx.render.UI;
import xyz.daikirai.module.render.LyricCardModule;
import xyz.daikirai.module.render.WatermarkModule;

/** A draggable album sleeve and a small viewport into the fullscreen lyrics. */
public final class LyricCardHud {
    private static final float WIDTH = 260, HEIGHT = 78, MARGIN = 6;
    private static final float INSET = 7, COVER = HEIGHT - 2 * INSET;
    private static final float LYRICS_X = INSET + COVER + 9;
    private static final float LYRIC_SCALE = 0.38F;
    private static final Pattern INSTRUMENTAL = Pattern.compile(
            "[纯純]音[乐樂]\\s*[,，]?\\s*[请請]欣[赏賞][。.!！]?", Pattern.UNICODE_CHARACTER_CLASS);
    private final Anim collapse = new Anim(0.0F);
    private final Anim artFade = new Anim(0.0F);
    private List<LyricLine> checkedSheet;
    private UI ui;
    private Song song;
    private String coverUrl;
    private ResourceLocation cover;
    private FullscreenLyricView timeline;
    private long lastFrame;

    public void reset() {
        ChatHudDrag.release(this);
        timeline = null;
        song = null;
        cover = null;
        checkedSheet = null;
        collapse.set(0);
        artFade.set(0);
        lastFrame = 0L;
    }

    private static boolean instrumental(List<LyricLine> lines) {
        for (LyricLine line : lines) {
            if (INSTRUMENTAL.matcher(line.text.trim()).matches()) return true;
        }
        return false;
    }

    public void render(LyricCardModule module) {
        MusicManager player = MusicManager.get();
        Song track = player.current();
        long position = player.positionMs();
        long duration = player.durationMs();
        if (track == null || !player.engine().hasTrack()
                || (!player.isPlaying() && duration > 0L && position >= duration)) {
            reset();
            return;
        }
        // Do not reset a centred cover between tracks. The next lyric sheet decides whether
        // to unfold, even if the audio and lyric requests finish in the opposite order.
        if (player.isLoadingTrack()) {
            ChatHudDrag.release(this);
            lastFrame = 0L;
            return;
        }
        if (track != song) {
            song = track;
            coverUrl = track.cover(300);
            timeline = new FullscreenLyricView(true);
            checkedSheet = null;
        }
        long now = System.nanoTime();
        float delta = lastFrame == 0L ? 0 : Math.min(100.0F, (now - lastFrame) / 1_000_000.0F);
        lastFrame = now;
        List<LyricLine> lines = player.lyrics();
        if (lines != checkedSheet && !player.lyricsLoading()) {
            checkedSheet = lines;
            boolean fold = instrumental(lines);
            collapse.to(fold ? 1 : 0, fold ? 540 : 460, Ease.LINEAR);
        }
        collapse.update(delta);
        float phase = collapse.value();
        float lyricsAlpha = 1 - FullscreenLyricText.smooth(phase / 0.43F);
        float slide = FullscreenLyricText.smooth((phase - 0.24F) / 0.76F);
        // Fold to a square without changing the cover padding or the HUD material.
        float insetX = (WIDTH - HEIGHT) * 0.5F * slide;
        float panelWidth = WIDTH - 2 * insetX;
        float background = (float) module.opacity.getInput() / 100;
        Minecraft mc = Minecraft.getMinecraft();
        ScaledResolution screen = new ScaledResolution(mc);
        float availableX = screen.getScaledWidth() - 2 * MARGIN;
        float availableY = screen.getScaledHeight() - 2 * MARGIN;
        float scale = Math.min((float) module.scale.getInput() / 100.0F,
                Math.min(availableX / WIDTH, availableY / HEIGHT));
        if (scale <= 0) return;
        float w = WIDTH * scale, h = HEIGHT * scale;
        float travelX = availableX - w, travelY = availableY - h;
        float x = MARGIN + travelX * (float) module.positionX.getInput() / 100.0F;
        float y = MARGIN + travelY * (float) module.positionY.getInput() / 100.0F;
        // Only the top docking position yields to the watermark. User-placed cards stay put.
        if (module.positionY.getInput() == 0) {
            y += Math.min(travelY, WatermarkModule.topHudBottom(x, x + w, y + h));
        }
        // The full card remains the positioning anchor, but only visible pixels can start a drag.
        ChatHudDrag.update(this, screen, x + insetX * scale, y, panelWidth * scale, h, (left, top) -> {
            if (travelX > 0) module.positionX.setValue(Material.clamp((left - insetX * scale - MARGIN) * 100 / travelX, 0, 100));
            if (travelY > 0) module.positionY.setValue(Material.clamp((top - MARGIN) * 100 / travelY, 0, 100));
        });

        if (ui == null) ui = new UI();
        GlStateManager.pushMatrix();
        mc.entityRenderer.setupOverlayRendering();
        if (background > 0 && Theme.frost() && HudBlur.texture() <= 0) Blur.prepare();
        ui.begin();
        try {
            HudViewMotion.orientElement(x + w / 2);
            ui.translate(x, y);
            ui.scale(scale, 0, 0);
            if (background > 0) {
                ui.alphaPush(background);
                ui.hudBackground(insetX, 0, panelWidth, HEIGHT, 13,
                        Theme.scheme().surfaceContainerHigh, true, 0.64F);
                ui.alphaPop();
            }
            drawCover(insetX + INSET, delta);
            if (lyricsAlpha <= 0) return;
            ui.alphaPush(lyricsAlpha);
            if (lines.isEmpty()) {
                float width = WIDTH - LYRICS_X - 16;
                String subtitle = player.lyricsLoading() ? UiLanguage.text("Loading lyrics…") : track.artist;
                ui.text(MusicTypeface.HEADLINE, ui.truncate(MusicTypeface.HEADLINE, track.name, width),
                        LYRICS_X + 4, subtitle.isEmpty() ? HEIGHT / 2 : HEIGHT / 2 - 9, Theme.scheme().onSurface, UI.ALIGN_LEFT);
                ui.text(MusicTypeface.CAPTION, ui.truncate(MusicTypeface.CAPTION, subtitle, width),
                        LYRICS_X + 4, HEIGHT / 2 + 10, Theme.scheme().onSurfaceVariant, UI.ALIGN_LEFT);
            } else {
                long display = timeline.lyricPosition(track, position, player.isPlaying() && !player.engine().isBuffering(), now);
                ui.scale(LYRIC_SCALE, 0, 0);
                timeline.draw(ui, lines, display, true, false, player.lyricScale(), player.lyricAnimation(), false,
                        LYRICS_X / LYRIC_SCALE, 0, (WIDTH - LYRICS_X - INSET) / LYRIC_SCALE, HEIGHT / LYRIC_SCALE,
                        -1, -1, now, delta);
            }
            ui.alphaPop();
        } finally {
            ui.end();
            GlStateManager.popMatrix();
        }
    }

    private void drawCover(float left, float delta) {
        ResourceLocation art = CoverCache.get(coverUrl);
        if (cover != art) {
            cover = art;
            artFade.set(0);
            if (cover != null) artFade.to(1, 320, Ease.STANDARD);
        }
        artFade.update(delta);
        if (cover == null || !artFade.isDone()) {
            ui.rounded(left, INSET, COVER, COVER, 8, Theme.scheme().surfaceContainerHighest);
            ui.icon("\ue405", left + COVER / 2, HEIGHT / 2, 24, Theme.scheme().onSurfaceVariant);
        }
        if (cover != null) ui.imageRounded(cover, left, INSET, COVER, COVER, 8,
                Material.withAlpha(0xFFFFFFFF, artFade.value()));
    }
}
