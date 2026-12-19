package xyz.daikirai.gui.onyx.menu;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.util.ResourceLocation;
import xyz.daikirai.client.UiLanguage;
import xyz.daikirai.gui.onyx.hud.AndroidClock;
import xyz.daikirai.gui.onyx.material.Material;
import xyz.daikirai.gui.onyx.render.Anim;
import xyz.daikirai.gui.onyx.render.Ease;
import xyz.daikirai.gui.onyx.render.Spring;
import xyz.daikirai.gui.onyx.render.Typeface;
import xyz.daikirai.gui.onyx.render.UI;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Shared desktop layer. Modals draw only this layer, without title-screen input or popups. */
public final class TabletDesktop {
    // Six white alpha masks share a single MD3 primary colour.
    private static final ResourceLocation ICONS = new ResourceLocation("clickgui", "textures/menu/tablet_icons.png");
    private static final String[] LABELS = {"Click GUI", "Singleplayer", "Multiplayer", "Alt Manager", "Proxy", "Options"};
    private static final Typeface.Style STATUS = Typeface.custom(9, 16, 20, true);
    private static final DateTimeFormatter EN = DateTimeFormatter.ofPattern("h:mm   EEE, MMM d", Locale.US);
    private static final DateTimeFormatter ZH = DateTimeFormatter.ofPattern("H:mm   M月d日 EEE", Locale.CHINA);

    private final UI ui = new UI();
    private int width, height;
    private final Spring[] hover = new Spring[LABELS.length];
    private long lastFrame;
    private long minute = -1;
    private boolean chinese;
    private String status;
    private final Anim colors = new Anim(1);
    private int oldBar, oldTile, oldInk;
    private int bar, tile, ink;

    TabletDesktop() {
        for (int i = 0; i < hover.length; i++) hover[i] = new Spring(0);
    }

    void reset(int width, int height) {
        this.width = width;
        this.height = height;
        bar = dockColor();
        tile = AndroidWallpaper.card();
        ink = AndroidWallpaper.primary();
        colors.set(1);
        lastFrame = 0;
        for (Spring spring : hover) spring.set(0);
    }

    static float unit(int width, int height) {
        return Math.min(height / 720F, width / 540F);
    }

    float unit() {
        return unit(width, height);
    }

    private static int desktopHeight(int width, int height) {
        return (int) (height - 50 * unit(width, height));
    }

    int desktopHeight() {
        return desktopHeight(width, height);
    }

    private static boolean active() {
        return Minecraft.getMinecraft().theWorld == null && MenuStyle.current() == MenuStyle.TABLET;
    }

    /** Leave the taskbar visible when a colour sheet would otherwise cover its icons. */
    public static int availableHeight(GuiScreen screen) {
        return active() ? desktopHeight(screen.width, screen.height) : screen.height;
    }

    static float center(int i) {
        return i == 0 ? -160 : -68 + (i - 1) * 57;
    }

    int hit(int x, int y) {
        float u = unit();
        if (y < height - 50 * u) return -1;
        float dx = (x - width / 2F) / u;
        for (int i = 0; i < LABELS.length; i++) {
            if (Math.abs(dx - center(i)) <= 25) return i;
        }
        return -1;
    }

    // Interpolate opaque sRGB channels directly to preserve the exact MD3 endpoints.
    private static int blend(int from, int to, float t) {
        if (t <= 0) return from;
        if (t >= 1) return to;
        float inverse = 1 - t;
        return Material.rgb(Math.round(Material.red(from) * inverse + Material.red(to) * t),
                Math.round(Material.green(from) * inverse + Material.green(to) * t),
                Math.round(Material.blue(from) * inverse + Material.blue(to) * t));
    }

    static int dockColor() {
        boolean dark = MenuTheme.dark();
        int base = dark ? 0xFF101115 : 0xFFFFFFFF;
        if (MenuTheme.dockFollows()) {
            return blend(base, MenuBackground.averageColor(), dark ? 0.12F : 0.085F);
        }
        // Keep the saved colour intact when adapting a custom dock to the opposite mode.
        int custom = MenuTheme.dockColor();
        double tone = Material.lstarFromArgb(custom);
        if (dark && tone > 25) return blend(base, custom, (float) (16 / tone));
        if (!dark && tone < 75) return blend(base, custom, (float) (20 / (100 - tone)));
        return custom;
    }

    private void updateColors(float dt) {
        int nextBar = dockColor();
        int nextTile = AndroidWallpaper.card();
        int nextInk = AndroidWallpaper.primary();
        if (bar != nextBar || tile != nextTile || ink != nextInk) {
            oldBar = blend(oldBar, bar, colors.value());
            oldTile = blend(oldTile, tile, colors.value());
            oldInk = blend(oldInk, ink, colors.value());
            bar = nextBar;
            tile = nextTile;
            ink = nextInk;
            colors.set(0);
            colors.to(1, 240, Ease.STANDARD);
        }
        colors.update(dt);
    }

    private static final class Backdrop {
        static final TabletDesktop DESKTOP = new TabletDesktop();
    }

    /** Paint before the modal takes its blur snapshot. Never cover an active world. */
    public static boolean drawBehind(GuiScreen screen, int x, int y) {
        if (!active()) return false;
        drawBehind(screen, x, y, 1);
        return true;
    }

    static void drawBehind(GuiScreen screen, int x, int y, float opacity) {
        TabletDesktop desktop = Backdrop.DESKTOP;
        if (desktop.width != screen.width || desktop.height != screen.height) {
            desktop.reset(screen.width, screen.height);
        }
        desktop.draw(x, y, -1, opacity);
    }

    float draw(int x, int y, int hot) {
        return draw(x, y, hot, 1);
    }

    private float draw(int x, int y, int hot, float opacity) {
        long now = System.nanoTime();
        float dt = lastFrame == 0 ? 16 : Math.min(100, (now - lastFrame) / 1E6F);
        lastFrame = now;
        ui.begin();
        MenuBackground.mouse(x, y, width, height);
        MenuBackground.draw(ui, width, height, MenuBackground.current() != MenuBackground.Style.CLOUDS);
        float u = unit();
        ui.push();
        ui.scale(u, 0, 0);
        ui.alphaPush(opacity);
        drawStatus();
        ui.translate(width / (2 * u), height / u - 25);
        drawDock(width / u, hot, dt);
        ui.alphaPop();
        ui.pop();
        ui.end();
        return dt;
    }

    private void drawStatus() {
        long currentMinute = System.currentTimeMillis() / 60000;
        if (currentMinute != minute || chinese != UiLanguage.isChinese()) {
            minute = currentMinute;
            chinese = UiLanguage.isChinese();
            status = LocalDateTime.now().format(chinese ? ZH : EN);
        }
        float x = 21;
        if (MenuTheme.clockStyle() == MenuTheme.CLOCK_ANALOG) {
            AndroidClock.draw(ui, 32, 18, 24, AndroidClock.Palette.wallpaper(false),
                    AndroidClock.hands(chinese), false, false);
            x = 51;
        }
        ui.text(STATUS, status, x, 17, 0xB0000000, UI.ALIGN_LEFT);
        ui.text(STATUS, status, x, 16, 0xFFFFFFFF, UI.ALIGN_LEFT);
    }

    private void drawDock(float span, int hot, float dt) {
        updateColors(dt);
        float t = colors.value();
        int bg = blend(oldBar, bar, t);
        int surface = blend(oldTile, tile, t);
        int primary = blend(oldInk, ink, t);
        ui.rect(-span / 2 - 1, -25, span + 2, 51, bg);
        ui.rounded(-115, -10, 2, 20, 1, Material.withAlpha(AndroidWallpaper.ink(), 0.38F));
        for (int i = 0; i < LABELS.length; i++) {
            float cx = center(i);
            hover[i].target(hot == i ? 1 : 0).update(dt);
            float amount = Material.clamp(hover[i].value(), 0, 1);
            ui.push();
            ui.translate(cx, -3 * amount);
            ui.scale(1 + amount * 0.08F, 0, 0);
            ui.circle(0, 1.2F, 18, 0x19000000);
            ui.circle(0, 0, 18, blend(surface, primary, amount * 0.12F));
            float size = i == 0 ? 22 : 24;
            ui.image(ICONS, -size / 2, -size / 2, size, size,
                    (float) i / LABELS.length, 0, (i + 1F) / LABELS.length, 1, primary);
            ui.pop();
            if (amount > 0.5F) {
                String label = UiLanguage.text(LABELS[i]);
                float w = ui.width(STATUS, label) + 24;
                ui.alphaPush(2 * amount - 1);
                ui.rounded(cx - w / 2, -67, w, 30, 12, AndroidWallpaper.tooltip());
                ui.text(STATUS, label, cx, -52, AndroidWallpaper.tooltipInk(), UI.ALIGN_CENTER);
                ui.alphaPop();
            }
        }
    }
}
