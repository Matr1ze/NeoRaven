package xyz.daikirai.gui.onyx;

import xyz.daikirai.client.UiLanguage;
import xyz.daikirai.gui.onyx.material.Scheme;
import xyz.daikirai.gui.onyx.material.Theme;
import xyz.daikirai.gui.onyx.menu.MenuBackdrop;
import xyz.daikirai.gui.onyx.render.M3ShapeMorphProgress;
import xyz.daikirai.gui.onyx.render.Typeface;
import xyz.daikirai.gui.onyx.render.UI;

/** Singleplayer terrain screen, using the user-supplied seven-outline morph animation. */
public final class LoadingOverlay {

    private static final UI UI = new UI();
    private static final M3ShapeMorphProgress INDICATOR = new M3ShapeMorphProgress();
    /** Diameter of the morphing shape, in GUI pixels. */
    private static final float SHAPE = 64.0F;
    private static final float TITLE_GAP = 26.0F;
    private static final float SUBTITLE_GAP = 22.0F;
    private LoadingOverlay() {
    }

    /** Backdrop, morphing shape and status text for the whole screen. */
    public static void render(int width, int height, String title, String subtitle) {
        UI ui = UI;
        ui.begin();
        try {
            drawLoading(ui, width, height, title, subtitle);
        } finally {
            ui.end();
        }
    }

    private static void drawLoading(UI ui, int width, int height, String title, String subtitle) {
        MenuBackdrop.draw(ui, width, height);
        ui.rect(0.0F, 0.0F, width, height, Theme.scrim(0.35F));
        Scheme scheme = Theme.scheme();
        float x = width / 2.0F;
        float subtitleY = height / 4.0F + 98.0F;
        float titleY = subtitleY - SUBTITLE_GAP;
        INDICATOR.draw(ui, x, titleY - TITLE_GAP - SHAPE / 2.0F, SHAPE, scheme.primary);
        ui.text(Typeface.HEADLINE, UiLanguage.text(title), x, titleY, scheme.onSurface, UI.ALIGN_CENTER);
        if (subtitle != null && !subtitle.isEmpty()) {
            ui.text(Typeface.BODY, subtitle, x, subtitleY, scheme.onSurfaceVariant, UI.ALIGN_CENTER);
        }
    }
}
