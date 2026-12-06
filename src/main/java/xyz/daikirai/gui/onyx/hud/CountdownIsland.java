package xyz.daikirai.gui.onyx.hud;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import org.lwjgl.input.Mouse;
import xyz.daikirai.client.UiLanguage;
import xyz.daikirai.gui.onyx.Icons;
import xyz.daikirai.gui.onyx.material.Material;
import xyz.daikirai.gui.onyx.material.Scheme;
import xyz.daikirai.gui.onyx.material.Theme;
import xyz.daikirai.gui.onyx.render.Typeface;
import xyz.daikirai.gui.onyx.render.UI;
import xyz.daikirai.module.render.WatermarkModule;

final class CountdownIsland {
    static final float WIDTH = 192;
    static final float HEIGHT = 52;
    static final float RADIUS = 18;
    static final float COMPACT_WIDTH = 91;
    static final float COMPACT_HEIGHT = 24;
    private static final float COMPACT_END_PADDING = 8;
    private static final float CENTER_Y = HEIGHT / 2F;
    private static final float TOGGLE_X = 137;
    private static final float CANCEL_X = 170;
    private static final float BUTTON_RADIUS = 12.5F;
    private static final String HOURGLASS = "\ue88c";
    private static final String PAUSE = "\ue034";
    private static final String PLAY = "\ue037";
    private static final Typeface.Style TIME = Typeface.google(16, 20, true);
    private static final Typeface.Style COMPACT_TIME = Typeface.google(12, 16, true);
    private static final Typeface.Style LABEL = Typeface.custom(9, 8.5F, 12, true);

    enum Button { NONE, TOGGLE, CANCEL }

    private float x;
    private float y;
    private float scale;

    void setHitArea(float left, float top, float width, float height) {
        scale = fit(width, height);
        x = left + (width - WIDTH * scale) / 2F;
        y = top + (height - HEIGHT * scale) / 2F;
    }

    void clearHitArea() {
        scale = 0;
    }

    Button buttonAt(float mouseX, float mouseY) {
        if (scale <= 0) return Button.NONE;
        float localX = (mouseX - x) / scale;
        float localY = (mouseY - y) / scale;
        if (insideButton(localX, localY, TOGGLE_X)) return Button.TOGGLE;
        if (insideButton(localX, localY, CANCEL_X)) return Button.CANCEL;
        return Button.NONE;
    }

    Button hovered(Minecraft mc, ScaledResolution resolution) {
        if (!WatermarkModule.countdownControlsVisible()) return Button.NONE;
        float mouseX = Mouse.getX() * resolution.getScaledWidth() / (float) mc.displayWidth;
        float mouseY = resolution.getScaledHeight()
                - Mouse.getY() * resolution.getScaledHeight() / (float) mc.displayHeight - 1;
        return buttonAt(mouseX, mouseY);
    }

    static void drawCompact(UI ui, Scheme scheme, float width, float height, String time) {
        float scale = fit(width, height, COMPACT_WIDTH, COMPACT_HEIGHT);
        if (scale <= 0) return;
        ui.push();
        ui.translate(0, (height - COMPACT_HEIGHT * scale) / 2F);
        ui.scale(scale, 0, 0);
        ui.icon(HOURGLASS, 15, COMPACT_HEIGHT / 2, 14, scheme.primary);
        ui.text(COMPACT_TIME, time, width / scale - COMPACT_END_PADDING, COMPACT_HEIGHT / 2,
                scheme.onSurface, UI.ALIGN_RIGHT);
        ui.pop();
    }

    static void draw(UI ui, Scheme scheme, float width, float height, String time, boolean paused, Button hover) {
        float scale = fit(width, height);
        ui.push();
        ui.translate((width - WIDTH * scale) / 2F, (height - HEIGHT * scale) / 2F);
        ui.scale(scale, 0, 0);
        ui.icon(HOURGLASS, 23, CENTER_Y, 20, scheme.primary);
        ui.text(TIME, time, 42, 20, scheme.onSurface, UI.ALIGN_LEFT);
        ui.text(LABEL, UiLanguage.text(paused ? "Countdown paused" : "Counting down"), 42, 37,
                scheme.onSurfaceVariant, UI.ALIGN_LEFT);
        int accent = Theme.accent();
        int toggleInk = Material.lstarFromArgb(accent) >= 50 ? 0xFF000000 : 0xFFFFFFFF;
        int toggleFill = hover == Button.TOGGLE ? Material.mix(accent, toggleInk, .08F) : accent;
        ui.circle(TOGGLE_X, CENTER_Y, BUTTON_RADIUS, toggleFill);
        ui.icon(paused ? PLAY : PAUSE, TOGGLE_X, CENTER_Y, 16, toggleInk);
        ui.circle(CANCEL_X, CENTER_Y, BUTTON_RADIUS,
                Material.withAlpha(scheme.onSurface, hover == Button.CANCEL ? .30F : .19F));
        ui.icon(Icons.CLOSE, CANCEL_X, CENTER_Y, 15, scheme.onSurface);
        ui.pop();
    }

    private static float fit(float width, float height) {
        return fit(width, height, WIDTH, HEIGHT);
    }

    private static float fit(float width, float height, float designWidth, float designHeight) {
        return Math.max(0, Math.min(width / designWidth, height / designHeight));
    }

    private static boolean insideButton(float x, float y, float centerX) {
        float dx = x - centerX;
        float dy = y - CENTER_Y;
        return dx * dx + dy * dy <= BUTTON_RADIUS * BUTTON_RADIUS;
    }
}
