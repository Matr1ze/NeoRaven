package xyz.daikirai.gui.onyx.menu;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import xyz.daikirai.gui.onyx.material.Material;
import xyz.daikirai.gui.onyx.render.Anim;
import xyz.daikirai.gui.onyx.render.Blur;
import xyz.daikirai.gui.onyx.render.Ease;
import xyz.daikirai.gui.onyx.render.UI;

/** One reversible activity transition per screen. Dialogs and resizes reuse the settled page. */
final class MenuMotion {
    enum App {
        WORLDS(1, 0), SERVERS(2, 1), ACCOUNTS(3, 2), PROXY(4, 3), SETTINGS(5, 3);
        final int tablet, android;
        App(int tablet, int android) { this.tablet = tablet; this.android = android; }
    }

    private final GuiScreen home;
    private final App app;
    private final Anim position = new Anim(0);
    private Runnable onReturn;

    MenuMotion(GuiScreen home, App app) {
        this.home = home;
        this.app = app;
        position.to(1, 410, Ease.EMPHASIZED_DECELERATE);
    }

    boolean moving() { return !position.isDone() || onReturn != null; }

    float cornerRadius() { return 28 * (1 - position.value()); }

    void close(Runnable action) {
        if (onReturn != null) return;
        onReturn = action;
        position.to(0, 300 * (float) Math.sqrt(position.value()), Ease.STANDARD);
    }

    void settle() {
        if (onReturn == null) position.set(1);
    }

    /** Draw the desktop before capturing the blur. Never sample the incoming page itself. */
    void begin(UI ui, GuiScreen screen, int x, int y, float dt) {
        int w = screen.width, h = screen.height;
        position.update(Math.min(50, dt));
        float p = position.value();
        if (p >= 1) {
            ui.begin();
            M3Page.wallpaper(ui, x, y, w, h);
            ui.push();
            ui.alphaPush(1);
            return;
        }
        float desktop = 1 - Ease.STANDARD.get(p);
        float cx = w * 0.5F, cy = h * 0.5F;
        float sourceX = cx, sourceY = h * 0.85F;
        if (desktop > 0 && home instanceof TabletMainMenu) {
            float unit = TabletDesktop.unit(w, h);
            sourceX = cx + TabletDesktop.center(app.tablet) * unit;
            sourceY = h - 25 * unit;
            TabletDesktop.drawBehind(screen, x, y, desktop);
        } else if (desktop > 0 && home instanceof AndroidMainMenu) {
            AndroidMainMenu menu = (AndroidMainMenu) home;
            menu.drawBehind(w, h, x, y, desktop, dt);
            sourceX = menu.dockCenterX(app.android);
            sourceY = menu.dockCenterY();
        } else {
            ui.begin();
            M3Page.wallpaper(ui, x, y, w, h);
            ui.end();
        }

        // Blur peaks in transit and costs no framebuffer passes while the page is at rest.
        float blur = 4 * p * (1 - p);
        if (blur > 0.01F) Blur.prepareMenu(blur);
        ui.begin();
        if (blur > 0.01F && Blur.ready()) {
            ui.imageRounded(Blur.texture(), 0, 0, w, h, 0, 0, 1, 1, 0,
                    Material.withAlpha(0xFFFFFFFF, Math.min(1, blur * 2)));
            Blur.request();
        }
        ui.push();
        float remaining = 1 - p;
        // Lift the bottom edge clear of the dock, then settle into the final bounds.
        ui.translate((sourceX - cx) * remaining * remaining, (sourceY - cy) * remaining - h * 0.055F * blur);
        ui.scale(0.06F + 0.94F * p, cx, cy);
        ui.alphaPush(Math.min(1, p * 6));
    }

    /** Switch screens only after all transforms and scissor rectangles have been restored. */
    void end(UI ui, GuiScreen screen) {
        ui.alphaPop();
        ui.pop();
        ui.end();
        if (onReturn != null && position.isDone() && Minecraft.getMinecraft().currentScreen == screen) {
            Runnable action = onReturn;
            onReturn = null;
            action.run();
        }
    }
}
