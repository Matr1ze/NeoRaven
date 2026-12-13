package xyz.daikirai.music;

import java.io.IOException;
import java.util.Collections;
import java.util.List;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import xyz.daikirai.client.UiLanguage;
import xyz.daikirai.gui.onyx.material.Material;
import xyz.daikirai.gui.onyx.material.Scheme;
import xyz.daikirai.gui.onyx.material.Theme;
import xyz.daikirai.gui.onyx.render.Anim;
import xyz.daikirai.gui.onyx.render.Ease;
import xyz.daikirai.gui.onyx.render.UI;

/** An immersive view of the same player, queue, and lyrics already shown in MusicScreen. */
final class FullscreenLyricsScreen extends GuiScreen {
    private static final int TEXT = 0xFFF8F5FC;
    private static final int MUTED = 0xFFC1BBC9;

    private final MusicScreen parent;
    private final MusicManager player = MusicManager.get();
    private final UI ui = new UI();
    private final FullscreenLyricView timeline = new FullscreenLyricView();
    private final FullscreenMusicBackdrop backdrop = new FullscreenMusicBackdrop();
    private final Anim artFade = new Anim(0.0F);

    private ResourceLocation cover;
    private Scheme playbackPalette;
    private int playbackSeed;
    private long lastFrame;
    private Song clockSong;
    private long clockSample;
    private long clockSampleAt;
    private long lyricClock;
    private float scale, viewWidth, viewHeight;
    private float coverX, coverY, coverSize;
    private float seekY, transportY, volumeY, lyricsX, lyricsHeight;
    private float backWidth;
    private float mouseX, mouseY;
    private Song seekSong;
    private float seekPreview;
    private boolean draggingVolume;

    FullscreenLyricsScreen(MusicScreen parent) {
        this.parent = parent;
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }

    @Override
    public void initGui() {
        scale = Math.min(Math.max(1, width) / 900.0F, Math.max(1, height) / 540.0F);
        viewWidth = width / scale;
        viewHeight = height / scale;
        float playbackWidth = viewWidth * 0.43F;
        coverSize = Math.min(playbackWidth * 0.74F, viewHeight * 0.50F);
        coverX = (playbackWidth - coverSize) / 2.0F + viewWidth * 0.018F;
        coverY = (viewHeight - coverSize - 149.0F) / 2.0F;
        seekY = coverY + coverSize + 63.0F;
        transportY = seekY + 48.0F;
        volumeY = transportY + 40.0F;
        lyricsX = viewWidth * 0.47F;
        lyricsHeight = viewHeight - 76.0F;
        lastFrame = System.nanoTime();
    }

    @Override
    public void drawScreen(int guiX, int guiY, float partialTicks) {
        mouseX = guiX / scale;
        mouseY = guiY / scale;
        long now = System.nanoTime();
        float delta = Math.min(100.0F, (now - lastFrame) / 1_000_000.0F);
        lastFrame = now;

        Song song = player.current();
        if (seekSong != null && (seekSong != song || !canSeek())) seekSong = null;
        long duration = player.durationMs();
        boolean buffering = player.isLoadingTrack();
        boolean playing = !buffering && player.isPlaying();
        boolean animated = player.lyricAnimation();
        long position = seekSong != null ? (long) (duration * seekPreview) : buffering ? 0L : player.positionMs();
        long displayPosition = lyricPosition(song, position, playing && seekSong == null
                && !player.engine().isBuffering(), now);
        List<LyricLine> lines = song == null ? Collections.emptyList() : player.lyrics();

        String url = song == null ? "" : song.cover(300);
        ResourceLocation artwork = CoverCache.get(url);
        if (cover != artwork) {
            cover = artwork;
            artFade.set(0.0F);
            if (cover != null) artFade.to(1.0F, 320.0F, Ease.STANDARD);
        }
        artFade.update(delta);
        boolean tintArtwork = player.coverTint();
        int seed = tintArtwork ? CoverCache.artworkColor(url) : 0;
        if (seed == 0) seed = Theme.scheme().primary;
        if (playbackPalette == null || playbackSeed != seed) {
            playbackSeed = seed;
            playbackPalette = Scheme.of(seed, 0.0F);
        }

        ui.begin();
        ui.push();
        try {
            ui.scale(scale, 0.0F, 0.0F);
            backdrop.draw(ui, viewWidth, viewHeight, url, seed, tintArtwork, animated, playing, delta);
            drawPlayback(song, seed, position, duration, buffering);
            float divider = lyricsX - 18.0F;
            ui.gradient(divider, 59.0F, 1.0F, (viewHeight - 118.0F) / 2.0F, 0x00FFFFFF, 0x24FFFFFF);
            ui.gradient(divider, viewHeight / 2.0F, 1.0F, (viewHeight - 118.0F) / 2.0F, 0x24FFFFFF, 0x00FFFFFF);
            timeline.draw(ui, lines, displayPosition, song != null, player.lyricsLoading(), player.lyricScale(),
                    animated, seekSong != null, lyricsX, 52.0F, viewWidth - lyricsX - 30.0F, lyricsHeight,
                    mouseX, mouseY, now, delta);
            drawBackButton();
        } finally {
            ui.pop();
            ui.end();
        }
    }

    /** Interpolate between decoder frames. A stalled decoder can only advance the view by one frame. */
    private long lyricPosition(Song song, long position, boolean advancing, long now) {
        if (clockSong != song || !advancing || position < clockSample || position - clockSample > 250L) {
            clockSong = song;
            lyricClock = position;
            clockSampleAt = now;
        }
        if (clockSample != position) {
            clockSample = position;
            clockSampleAt = now;
        }
        if (advancing) lyricClock = Math.max(lyricClock, position + Math.min(28L, (now - clockSampleAt) / 1_000_000L));
        return lyricClock;
    }

    private void drawPlayback(Song song, int seed, long position, long duration, boolean buffering) {
        float coverBottom = coverY + coverSize;
        float center = coverX + coverSize / 2.0F;
        int accent = Material.mix(0xFFF3EEF9, seed, 0.31F);
        ui.shadow(coverX, coverY, coverSize, coverSize, 17.0F, 3);
        ui.rounded(coverX, coverY, coverSize, coverSize, 17.0F, Material.mix(0xFF252332, seed, 0.17F));
        if (cover == null || !artFade.isDone()) {
            ui.icon("\ue405", center, coverY + coverSize / 2.0F, 58.0F,
                    Material.withAlpha(TEXT, (1.0F - artFade.value()) * 0.65F));
        }
        if (cover != null) ui.imageRounded(cover, coverX, coverY, coverSize, coverSize, 17.0F,
                Material.withAlpha(0xFFFFFFFF, artFade.value()));

        String title = song == null ? UiLanguage.text("No track playing") : song.name;
        String status = buffering ? UiLanguage.text("Buffering track…") : player.playbackError();
        String artist = status != null ? status : song == null ? "" : song.artist;
        ui.text(MusicTypeface.HEADLINE_LARGE, ui.truncate(MusicTypeface.HEADLINE_LARGE, title, coverSize),
                coverX, coverBottom + 22.0F, TEXT, UI.ALIGN_LEFT);
        ui.text(MusicTypeface.ROW_SUB, ui.truncate(MusicTypeface.ROW_SUB, artist, coverSize),
                coverX, coverBottom + 42.0F, MUTED, UI.ALIGN_LEFT);

        MusicIsland.drawPlaybackProgress(ui, coverX, seekY, coverSize,
                duration > 0L ? position / (float) duration : 0.0F, playbackPalette.primary,
                canSeek() ? 0x55FFFFFF : 0x28FFFFFF);
        ui.text(MusicTypeface.CARD_CLOCK, MusicScreen.clock(position), coverX, seekY + 13.0F, MUTED, UI.ALIGN_LEFT);
        String remaining = duration > 0L ? "−" + MusicScreen.clock(duration - position) : "–:––";
        ui.text(MusicTypeface.CARD_CLOCK, remaining, coverX + coverSize, seekY + 13.0F, MUTED, UI.ALIGN_RIGHT);

        transportButton("\ue045", center - 61.0F, transportY, song != null);
        boolean hovered = song != null && overButton(center, transportY, 23.0F);
        int buttonColor = hovered ? Material.mix(playbackPalette.primary, TEXT, 0.15F) : playbackPalette.primary;
        ui.circle(center, transportY, 23.0F, song == null ? 0x38FFFFFF : buttonColor);
        ui.icon(player.isPlaying() ? "\ue034" : "\ue037", center, transportY, 27.0F,
                song == null ? 0x65FFFFFF : playbackPalette.onPrimary);
        transportButton("\ue044", center + 61.0F, transportY, song != null);

        ui.icon(player.volume() > 0.0F ? "\ue04d" : "\ue04f", coverX + 6.0F, volumeY, 13.0F, MUTED);
        ui.icon("\ue050", coverX + coverSize - 6.0F, volumeY, 14.0F, MUTED);
        drawVolume(coverX + 21.0F, coverSize - 42.0F, accent);
    }

    private void drawVolume(float x, float w, int accent) {
        float fill = w * player.volume();
        ui.rounded(x, volumeY - 2.0F, w, 4.0F, 2.0F, 0x55FFFFFF);
        if (fill > 0.0F) ui.rounded(x, volumeY - 2.0F, fill, 4.0F, 2.0F, accent);
        if (draggingVolume || overSlider(x, volumeY, w)) ui.circle(x + fill, volumeY, 4.5F, TEXT);
    }

    private void transportButton(String icon, float x, float y, boolean enabled) {
        if (enabled && overButton(x, y, 17.0F)) ui.circle(x, y, 17.0F, 0x21FFFFFF);
        ui.icon(icon, x, y, 22.0F, enabled ? TEXT : 0x65FFFFFF);
    }

    private void drawBackButton() {
        String label = UiLanguage.text("Back to player");
        backWidth = ui.width(MusicTypeface.LABEL, label) + 40.0F;
        float x = viewWidth - backWidth - 24.0F;
        ui.rounded(x, 17.0F, backWidth, 27.0F, 13.5F, overBack() ? 0x44FFFFFF : 0x26FFFFFF);
        ui.icon("\ue5d1", x + 16.0F, 30.5F, 16.0F, TEXT);
        ui.text(MusicTypeface.LABEL, label, x + 30.0F, 30.5F, TEXT, UI.ALIGN_LEFT);
    }

    @Override
    protected void mouseClicked(int x, int y, int button) {
        if (button != 0) return;
        mouseX = x / scale;
        mouseY = y / scale;
        float center = coverX + coverSize / 2.0F;
        if (overBack()) mc.displayGuiScreen(parent);
        else if (canSeek() && overSlider(coverX, seekY, coverSize)) {
            seekSong = player.current();
            seekPreview = fraction(coverX, coverSize);
            timeline.follow();
        } else if (overSlider(coverX + 21.0F, volumeY, coverSize - 42.0F)) {
            draggingVolume = true;
            player.engine().setVolume(fraction(coverX + 21.0F, coverSize - 42.0F));
        } else if (overButton(center, transportY, 23.0F)) player.togglePlay();
        else if (overButton(center - 61.0F, transportY, 17.0F)) player.previous();
        else if (overButton(center + 61.0F, transportY, 17.0F)) player.next();
        else if (canSeek() && overLyrics()) {
            long time = timeline.timeAt(mouseY, player.lyrics());
            if (time >= 0L) seek(time);
        }
    }

    @Override
    protected void mouseClickMove(int x, int y, int button, long elapsed) {
        if (button != 0) return;
        mouseX = x / scale;
        if (seekSong != null) seekPreview = fraction(coverX, coverSize);
        if (draggingVolume) player.engine().setVolume(fraction(coverX + 21.0F, coverSize - 42.0F));
    }

    @Override
    protected void mouseReleased(int x, int y, int button) {
        if (button != 0) return;
        mouseX = x / scale;
        if (seekSong != null && seekSong == player.current() && canSeek()) {
            seek((long) (player.durationMs() * fraction(coverX, coverSize)));
        }
        seekSong = null;
        if (draggingVolume) {
            draggingVolume = false;
            player.setVolume(fraction(coverX + 21.0F, coverSize - 42.0F));
        }
    }

    @Override
    public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        int wheel = Mouse.getEventDWheel();
        if (wheel == 0) return;
        mouseX = Mouse.getEventX() * width / (float) mc.displayWidth / scale;
        mouseY = (height - Mouse.getEventY() * height / (float) mc.displayHeight - 1.0F) / scale;
        if (seekSong == null && overLyrics()) {
            int steps = Math.max(1, Math.abs(wheel) / 120);
            timeline.browse(wheel > 0 ? -steps : steps, System.nanoTime());
        }
    }

    @Override
    protected void keyTyped(char typed, int key) {
        switch (key) {
            case Keyboard.KEY_ESCAPE: mc.displayGuiScreen(parent); break;
            case Keyboard.KEY_SPACE: player.togglePlay(); break;
            case Keyboard.KEY_LEFT: player.previous(); break;
            case Keyboard.KEY_RIGHT: player.next(); break;
            case Keyboard.KEY_UP: player.setVolume(Math.min(1.0F, player.volume() + 0.05F)); break;
            case Keyboard.KEY_DOWN: player.setVolume(Math.max(0.0F, player.volume() - 0.05F)); break;
            default: break;
        }
    }

    @Override
    public void onGuiClosed() {
        backdrop.close();
        if (draggingVolume) player.saveSettings();
    }

    private boolean canSeek() {
        return player.current() != null && !player.isLoadingTrack() && player.engine().hasTrack()
                && player.durationMs() > 0L;
    }

    private void seek(long time) {
        player.seek(time);
        timeline.follow();
    }

    private float fraction(float x, float w) {
        return Material.clamp((mouseX - x) / w, 0.0F, 1.0F);
    }

    private boolean overBack() {
        return mouseX >= viewWidth - 24.0F - backWidth && mouseX <= viewWidth - 24.0F
                && mouseY >= 17.0F && mouseY <= 44.0F;
    }

    private boolean overLyrics() {
        return mouseX >= lyricsX && mouseX < viewWidth - 30.0F && mouseY >= 52.0F && mouseY < 52.0F + lyricsHeight;
    }

    private boolean overButton(float x, float y, float radius) {
        float dx = x - mouseX, dy = y - mouseY;
        return dx * dx + dy * dy <= radius * radius;
    }

    private boolean overSlider(float x, float y, float w) {
        return mouseX >= x - 4.0F && mouseX <= x + w + 4.0F && Math.abs(mouseY - y) <= 7.0F;
    }
}
