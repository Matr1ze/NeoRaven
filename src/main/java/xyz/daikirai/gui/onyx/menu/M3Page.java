package xyz.daikirai.gui.onyx.menu;

import org.lwjgl.input.Keyboard;
import xyz.daikirai.gui.onyx.Icons;
import xyz.daikirai.gui.onyx.SearchField;
import xyz.daikirai.gui.onyx.material.Material;
import xyz.daikirai.gui.onyx.render.Typeface;
import xyz.daikirai.gui.onyx.render.UI;

import java.util.Locale;
import static xyz.daikirai.client.UiLanguage.text;

/** Shared page geometry, connected list shapes and search for the Android and Tablet screens. */
final class M3Page {
    static final float SIDE = 8, GAP = 2, TOP = 64, PITCH = 54;
    private static final int[] BADGES = {0xFFABDAFF, 0xFFB5E3A1, 0xFFDAC0FF, 0xFFFFD8A1, 0xFFFFB8BD, 0xFFC7C8CE};
    private static final int[] GLYPHS = {0xFF104B70, 0xFF23522A, 0xFF513475, 0xFF704313, 0xFF762936, 0xFF383841};
    private final SearchField input = new SearchField();
    private float searchX, searchY, searchWidth;
    float width, height, rail, content, span, scale;

    void layout(int w, int h) {
        scale = Math.min(w / 720F, h / 480F);
        width = w / scale;
        height = h / scale;
        rail = Math.min(width * 0.355F, 344);
        content = rail + 12;
        span = width - content - 12;
        searchBounds(SIDE, 9, navWidth());
        input.focus(false);
    }

    void searchBounds(float x, float y, float w) {
        searchX = x;
        searchY = y;
        searchWidth = w;
        input.bounds(x, y, w);
    }

    static void wallpaper(UI ui, int x, int y, int w, int h) {
        MenuBackground.mouse(x, y, w, h);
        MenuBackground.draw(ui, w, h, MenuBackground.current() != MenuBackground.Style.CLOUDS);
    }

    float navWidth() { return rail - 2 * SIDE; }

    void background(UI ui, boolean translucent, float radius) {
        if (translucent) ui.alphaPush(0.78F);
        ui.roundedCorners(rail, 0, width - rail, height, 0, radius, radius, 0, MenuTheme.dark() ? 0xFF1A1922 : 0xFFF5F4FB);
        ui.roundedCorners(0, 0, rail, height, radius, 0, 0, radius, MenuTheme.dark() ? 0xFF0F0E16 : 0xFFEAE9F1);
        if (translucent) ui.alphaPop();
    }

    static int surface() { return MenuTheme.dark() ? 0xFF2B2A35 : 0xFFFFFFFF; }

    static void cell(UI ui, float x, float y, float w, float h, boolean first, boolean last,
                     float selection, float hover) {
        float shape = Material.clamp(hover, 0, 1);
        float inner = 3 + 6 * shape;
        float t = Material.clamp(selection, 0, 1);
        float top = (first ? 16 : inner) * (1 - t) + h * 0.5F * t;
        float bottom = (last ? 16 : inner) * (1 - t) + h * 0.5F * t;
        ui.roundedCorners(x, y, w, h, top, top, bottom, bottom, surface());
        if (t > 0.001F) {
            ui.roundedCorners(x, y, w, h, top, top, bottom, bottom,
                    Material.withAlpha(AndroidWallpaper.primaryContainer(), t));
        }
        if (shape > 0.001F) {
            ui.roundedCorners(x, y, w, h, top, top, bottom, bottom,
                    Material.withAlpha(AndroidWallpaper.ink(), 0.065F * shape));
        }
    }

    static void badge(UI ui, String icon, int color, float cx, float cy) {
        ui.circle(cx, cy, 14, BADGES[color]);
        ui.icon(icon, cx, cy, 17, GLYPHS[color]);
    }

    void nav(UI ui, float y, boolean first, boolean last, float selection, float hover,
             String icon, int color, String label, String hint, boolean enabled) {
        float h = PITCH - GAP, cy = y + h / 2;
        cell(ui, SIDE, y, navWidth(), h, first, last, selection, enabled ? hover : 0);
        if (!enabled) ui.alphaPush(0.47F);
        badge(ui, icon, color, SIDE + 25, cy);
        int ink = selection > 0.5F ? AndroidWallpaper.onPrimaryContainer() : AndroidWallpaper.ink();
        boolean subtitle = hint != null && !hint.isEmpty();
        ui.text(Typeface.BODY_MEDIUM, ui.truncate(Typeface.BODY_MEDIUM, text(label), navWidth() - 62),
                SIDE + 50, cy - (subtitle ? 7 : 0), ink, UI.ALIGN_LEFT);
        if (subtitle) {
            ui.text(Typeface.CAPTION, ui.truncate(Typeface.CAPTION, text(hint), navWidth() - 62),
                    SIDE + 50, cy + 9, Material.withAlpha(ink, 0.74F), UI.ALIGN_LEFT);
        }
        if (!enabled) ui.alphaPop();
    }

    void heading(UI ui, String title, String done, boolean hovered) {
        ui.text(Typeface.HEADLINE_LARGE, text(title), content + 8, 31, AndroidWallpaper.ink(), UI.ALIGN_LEFT);
        ui.rounded(width - 90, 14, 76, 34, 17, AndroidWallpaper.primaryContainer());
        if (hovered) ui.rounded(width - 90, 14, 76, 34, 17, Material.withAlpha(AndroidWallpaper.ink(), 0.08F));
        ui.text(Typeface.LABEL, text(done), width - 52, 31, AndroidWallpaper.onPrimaryContainer(), UI.ALIGN_CENTER);
    }

    boolean done(float x, float y) {
        return x >= width - 90 && x < width - 14 && y >= 14 && y < 48;
    }

    boolean navHit(float top, float x, float y) {
        return x >= SIDE && x < rail - SIDE && y >= top && y < top + PITCH - GAP;
    }

    String query() { return input.text().trim().toLowerCase(Locale.ROOT); }
    void clear() { input.clear(); input.focus(false); }

    boolean click(float x, float y) {
        boolean hit = input.click(x, searchY + (y - searchY) * SearchField.HEIGHT / 44, 0);
        if (!hit) input.focus(false);
        return hit;
    }

    boolean key(char typed, int key) {
        if (key == Keyboard.KEY_F && net.minecraft.client.gui.GuiScreen.isCtrlKeyDown()) {
            input.focus(true);
            return true;
        }
        if (key == Keyboard.KEY_ESCAPE && !input.text().isEmpty()) {
            clear();
            return true;
        }
        if (key == Keyboard.KEY_RETURN) input.focus(false);
        return input.key(typed, key);
    }

    void search(UI ui, String hint) {
        float cy = searchY + 22;
        int ink = AndroidWallpaper.ink();
        ui.rounded(searchX, searchY, searchWidth, 44, 22, MenuTheme.dark() ? 0xFF050508 : 0xFFFFFFFF);
        ui.outline(searchX, searchY, searchWidth, 44, 22, input.focused() ? 1.6F : 0.8F,
                input.focused() ? AndroidWallpaper.primary() : Material.withAlpha(ink, 0.3F));
        ui.icon(Icons.SEARCH, searchX + 21, cy, 17, AndroidWallpaper.softInk());
        String value = input.text();
        boolean empty = value.isEmpty();
        if (!empty) ui.icon(Icons.CLOSE, searchX + searchWidth - 15, cy, 16, ink);
        float room = searchWidth - 68;
        while (!value.isEmpty() && ui.width(Typeface.BODY, value) > room) value = value.substring(1);
        ui.text(Typeface.BODY, empty ? ui.truncate(Typeface.BODY, text(hint), room) : value, searchX + 38, cy,
                empty ? AndroidWallpaper.softInk() : ink, UI.ALIGN_LEFT);
        if (input.focused() && System.currentTimeMillis() / 500 % 2 == 0) {
            ui.rect(searchX + 37 + ui.width(Typeface.BODY, value), cy - 7, 1, 14, AndroidWallpaper.primary());
        }
    }
}
