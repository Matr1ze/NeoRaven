package xyz.daikirai.music;

import java.nio.DoubleBuffer;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.BufferUtils;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;
import xyz.daikirai.gui.onyx.hud.HudViewMotion;
import xyz.daikirai.gui.onyx.material.Material;
import xyz.daikirai.gui.onyx.render.Typeface;
import xyz.daikirai.gui.onyx.render.UI;
import xyz.daikirai.module.render.MusicLyricsModule;

/**
 * Adapted from Tritium Music's MusicLyricsWidget by IzumiiKonata (GPL-3.0).
 * The widget's layout and timing effects use NeoRaven's playback clock and HUD transforms.
 *
 * <p>The lyrics are their own drag handle: while the chat is open the drawn widget can be grabbed
 * with the left mouse button and moved, which writes straight back into the module's
 * {@code Position X}/{@code Position Y} sliders. Nothing is drawn as an editor frame ??with no
 * track on screen there is nothing to grab either.</p>
 */
public final class LyricHud {
    private static final int SCROLL = 0;
    private static final int FADE = 1;
    private static final int SLIDE = 2;
    private static final int AURORA = 3;
    private static final int LEFT = 0;
    private static final int CENTER = 1;
    private static final int RIGHT = 2;
    private static final int KARAOKE = 3;
    private static final float PAD = 8.0F;

    private final DoubleBuffer clipEquation = BufferUtils.createDoubleBuffer(4);
    private UI ui;
    private List<LyricLine> sheet;
    private Song song;
    private float scroll;
    private int lastIndex = -1;
    private long lastPosition;
    private long lastDraw;
    private boolean dragging;
    private float dragOffsetX;
    private float dragOffsetY;
    private float boxX;
    private float boxY;
    private float boxW;
    private float boxH;

    public void reset() {
        sheet = null;
        song = null;
        lastIndex = -1;
        lastDraw = 0L;
    }

    public void render(MusicLyricsModule module) {
        MusicManager player = MusicManager.get();
        Song track = player.current();
        List<LyricLine> lines = player.lyrics();
        long position = player.positionMs();
        Minecraft mc = Minecraft.getMinecraft();
        if (track == null || player.isLoadingTrack() || !player.engine().hasTrack() || lines.isEmpty()
                || (!player.isPlaying() && player.durationMs() > 0L && position >= player.durationMs())) {
            reset();
            return;
        }

        ScaledResolution screen = new ScaledResolution(mc);
        // Lyrics are on screen from here, so they are the drag handle: lay the box out, let the
        // chat drag it, then lay it out again so the move lands in the same frame.
        layout(module, screen);
        dragWithMouse(module, mc, screen);
        layout(module, screen);
        float width = boxW;
        float height = boxH;
        float x = boxX;
        float y = boxY;

        int index = LyricPanel.indexAt(lines, position);
        long now = System.nanoTime();
        float elapsed = Math.min(100.0F, (now - lastDraw) / 1_000_000.0F);
        if (lines != sheet || track != song || Math.abs(index - lastIndex) > 1
                || position < lastPosition || position - lastPosition > 500L) {
            scroll = index;
        } else {
            scroll += (index - scroll) * (1.0F - (float) Math.exp(-elapsed / 110.0F));
        }
        sheet = lines;
        song = track;
        lastIndex = index;
        lastPosition = position;
        lastDraw = now;

        float scale = player.lyricScale();
        int effect = (int) module.effect.getInput();
        float beat = effect == AURORA && module.audioReactive.isToggled() && player.isPlaying()
                ? Material.clamp(player.engine().level() * 3.0F, 0.0F, 1.0F) : 0.0F;
        float pitch = (module.translation.isToggled() ? 30.0F : 23.0F) * scale;
        if (ui == null) ui = new UI();

        GlStateManager.pushMatrix();
        mc.entityRenderer.setupOverlayRendering();
        ui.begin();
        try {
            HudViewMotion.orientElement(x + width / 2.0F);
            ui.translate(x, y);
            drawLines(module, lines, index, position, effect, width, height, pitch, scale, beat);
        } finally {
            ui.end();
            GlStateManager.popMatrix();
        }
    }

    /** Places the widget box from the module's size and position sliders, in GUI pixels. */
    private void layout(MusicLyricsModule module, ScaledResolution screen) {
        float scale = MusicManager.get().lyricScale();
        float pitch = (module.translation.isToggled() ? 30.0F : 23.0F) * scale;
        boxW = Math.min((float) module.width.getInput(), screen.getScaledWidth());
        boxH = Math.min(screen.getScaledHeight(), Math.max((float) module.height.getInput(), pitch * 2.1F));
        boxX = (screen.getScaledWidth() - boxW) * (float) module.positionX.getInput() / 100.0F;
        boxY = (screen.getScaledHeight() - boxH) * (float) module.positionY.getInput() / 100.0F;
    }

    /**
     * Chat-open dragging, the same handle the other HUD cards use: grab inside the laid-out box,
     * then follow the pointer while the button stays down. Only the module's own sliders are
     * written, so the position keeps saving through the normal profile path.
     */
    private boolean dragWithMouse(MusicLyricsModule module, Minecraft mc, ScaledResolution screen) {
        return drag(module, screen,
                Mouse.getX() * screen.getScaledWidth() / (float) mc.displayWidth,
                screen.getScaledHeight() - Mouse.getY() * screen.getScaledHeight() / (float) mc.displayHeight - 1.0F,
                Mouse.isButtonDown(0), mc.currentScreen instanceof GuiChat);
    }

    /**
     * Geometry half of {@link #dragWithMouse} with the pointer passed in, so the same maths can be
     * driven from a probe.
     *
     * @return {@code true} while the widget is being dragged
     */
    public boolean drag(MusicLyricsModule module, ScaledResolution screen, float mouseX, float mouseY,
                        boolean down, boolean chatOpen) {
        if (!chatOpen || !down) {
            dragging = false;
            return false;
        }
        if (!dragging) {
            if (mouseX >= boxX && mouseX < boxX + boxW && mouseY >= boxY && mouseY < boxY + boxH) {
                dragging = true;
                dragOffsetX = mouseX - boxX;
                dragOffsetY = mouseY - boxY;
            }
            return dragging;
        }
        float travelX = Math.max(1.0F, screen.getScaledWidth() - boxW);
        float travelY = Math.max(1.0F, screen.getScaledHeight() - boxH);
        module.positionX.setValue(Material.clamp((mouseX - dragOffsetX) / travelX * 100.0F, 0.0F, 100.0F));
        module.positionY.setValue(Material.clamp((mouseY - dragOffsetY) / travelY * 100.0F, 0.0F, 100.0F));
        return true;
    }

    private void drawLines(MusicLyricsModule module, List<LyricLine> lines, int index, long position, int effect,
                           float width, float height, float pitch, float scale, float beat) {
        int alignment = (int) module.alignment.getInput();
        if (module.singleLine.isToggled()) {
            drawLine(module, lines.get(index), position, effect, true, alignment == KARAOKE ? CENTER : alignment,
                    width, height / 2.0F, 1.0F, scale, beat);
        } else if (alignment == KARAOKE) {
            int side = index % 2 == 0 ? LEFT : RIGHT;
            drawLine(module, lines.get(index), position, effect, true, side,
                    width, side == LEFT ? pitch / 2.0F : height - pitch / 2.0F, 1.0F, scale, beat);
            if (index + 1 < lines.size()) {
                drawLine(module, lines.get(index + 1), position, effect, false, side == LEFT ? RIGHT : LEFT,
                        width, side == LEFT ? height - pitch / 2.0F : pitch / 2.0F, 0.52F, scale, beat);
            }
        } else {
            float room = (height - pitch) * 0.5F;
            int radius = (int) Math.ceil(height / (2.0F * pitch)) + 1;
            for (int i = Math.max(0, index - radius); i <= Math.min(lines.size() - 1, index + radius); i++) {
                float offset = (i - scroll) * pitch;
                float fade = Material.clamp((room - Math.abs(offset)) / (pitch * 0.65F), 0.0F, 1.0F);
                if (i == index) fade = Math.max(0.8F, fade);
                if (fade > 0.0F) {
                    drawLine(module, lines.get(i), position, effect, i == index, alignment, width,
                            height / 2.0F + Material.clamp(offset, -room, room),
                            fade * (i == index ? 1.0F : 0.46F), scale, beat);
                }
            }
        }
    }

    private void drawLine(MusicLyricsModule module, LyricLine line, long position, int effect, boolean current,
                          int align, float width, float centerY, float alpha, float scale, float beat) {
        String secondary = module.translation.isToggled()
                ? module.romanisation.isToggled() && !line.romanisation.isEmpty()
                    ? line.romanisation : line.translation.isEmpty() ? line.romanisation : line.translation
                : "";
        float lineY = centerY - (secondary.isEmpty() ? 0.0F : 6.0F * scale);
        int glow = module.glow.color();
        // Give long lyrics the full widget width without clipping the timed words.
        Typeface.Style font = MusicTypeface.CARD_HEADLINE;
        float textWidth = font.width(line.text);
        float textScale = Math.min((current ? 1.04F : 0.91F) * scale, (width - 2 * PAD) / Math.max(1, textWidth));
        float left = left(align, width, textWidth * textScale);
        ui.push();
        try {
            ui.scale(textScale, left, lineY);
            drawTimedText(line, font, left, lineY, textWidth, current, effect, position, alpha, glow, beat);
        } finally {
            ui.pop();
        }
        if (!secondary.isEmpty()) {
            Typeface.Style sub = MusicTypeface.CARD_SUB;
            String shown = ui.truncate(sub, secondary, (width - PAD * 2.0F) / scale);
            float subX = left(align, width, sub.width(shown) * scale);
            float subY = centerY + 9.0F * scale;
            ui.push();
            try {
                ui.scale(scale, subX, subY);
                ui.text(sub, shown, subX, subY, ink(0xFFFFFF, alpha * 0.74F), UI.ALIGN_LEFT);
            } finally {
                ui.pop();
            }
        }
    }

    private void drawTimedText(LyricLine line, Typeface.Style font, float x, float y, float width, boolean current,
                               int effect, long position, float alpha, int glow, float beat) {
        boolean timed = current && line.hasWords();
        ui.text(font, line.text, x, y, ink(0xFFFFFF, timed ? alpha * 0.35F : alpha), UI.ALIGN_LEFT);
        if (!timed) return;

        float complete = 0.0F;
        float progress = 0.0F;
        String fragment = "";
        boolean leading = true;
        // LyricsParser trims the displayed line. Skip the matching leading whitespace in its timings.
        for (LyricWord word : line.words) {
            String part = word.text;
            if (leading) {
                int start = 0;
                while (start < part.length() && part.charAt(start) <= ' ') start++;
                part = part.substring(start);
                leading = part.isEmpty();
            }
            if (position >= word.endMs) {
                complete += font.width(part);
            } else {
                fragment = part;
                progress = word.progress(position);
                break;
            }
        }
        float head = Math.min(width, complete + font.width(fragment) * progress);
        if (head <= 0.0F) return;
        int sung = ink(effect == AURORA ? Material.mix(0xFFFFFFFF, glow, 0.22F) : 0xFFFFFF, alpha);
        if (effect == FADE || effect == SLIDE) {
            sweep(font, line.text, x, y, width, complete, sung);
            float offset = effect == SLIDE ? (1.0F - progress) * 6.0F : 0.0F;
            ui.text(font, fragment, x + complete + offset, y,
                    ink(0xFFFFFF, alpha * Math.min(1.0F, progress * 1.25F)), UI.ALIGN_LEFT);
        } else if (effect == SCROLL) {
            sweep(font, line.text, x, y, width, head, sung);
        } else {
            float intensity = alpha * (0.25F + beat * 0.30F);
            sweep(font, line.text, x - 0.65F, y - 0.55F, width, head, ink(glow, intensity));
            sweep(font, line.text, x + 0.65F, y + 0.65F, width, head, ink(glow, intensity));
            sweep(font, line.text, x, y, width, head, sung);
            if (progress > 0.0F && progress < 1.0F) {
                ui.circle(x + head, y, 2.5F + beat, ink(glow, intensity));
                ui.circle(x + head, y, 0.85F, ink(0xFFFFFF, alpha * 0.88F));
            }
        }
    }

    private void sweep(Typeface.Style font, String text, float x, float y, float width, float reveal, int color) {
        if (reveal <= 0.0F) return;
        if (reveal >= width - 0.01F) {
            ui.text(font, text, x, y, color, UI.ALIGN_LEFT);
            return;
        }
        // Clip on the text's tilted plane so the reveal follows the glyphs in 3D HUD mode.
        clipEquation.clear();
        clipEquation.put(-1.0).put(0.0).put(0.0).put(x + reveal).flip();
        GL11.glPushAttrib(GL11.GL_TRANSFORM_BIT);
        try {
            GL11.glClipPlane(GL11.GL_CLIP_PLANE0, clipEquation);
            GL11.glEnable(GL11.GL_CLIP_PLANE0);
            ui.text(font, text, x, y, color, UI.ALIGN_LEFT);
        } finally {
            GL11.glPopAttrib();
        }
    }

    private static float left(int align, float width, float textWidth) {
        if (align == LEFT) return PAD;
        if (align == RIGHT) return width - PAD - textWidth;
        return (width - textWidth) / 2.0F;
    }

    private static int ink(int rgb, float opacity) {
        return Material.withAlpha(rgb, opacity);
    }
}
