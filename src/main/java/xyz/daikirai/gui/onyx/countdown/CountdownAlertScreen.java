package xyz.daikirai.gui.onyx.countdown;

import net.minecraft.client.gui.GuiScreen;
import org.lwjgl.input.Keyboard;
import xyz.daikirai.client.UiLanguage;
import xyz.daikirai.gui.onyx.OnyxClickGui;
import xyz.daikirai.gui.onyx.material.Material;
import xyz.daikirai.gui.onyx.material.Scheme;
import xyz.daikirai.gui.onyx.material.Theme;
import xyz.daikirai.gui.onyx.render.Anim;
import xyz.daikirai.gui.onyx.render.Blur;
import xyz.daikirai.gui.onyx.render.Ease;
import xyz.daikirai.gui.onyx.render.Typeface;
import xyz.daikirai.gui.onyx.render.UI;
import xyz.daikirai.gui.samsara.SamsaraClickGui;

public final class CountdownAlertScreen extends GuiScreen {
    private static final float DESIGN_WIDTH = 400;
    private static final float DESIGN_HEIGHT = 322;
    private static final float CENTER = DESIGN_WIDTH / 2;
    private static final float BUTTON_WIDTH = 144;
    private static final float BUTTON_TOP = 256;
    private static final float BUTTON_HEIGHT = 48;
    private static final Typeface.Style TITLE = Typeface.custom(24, 30, 38, false);
    private static final Typeface.Style TIME = Typeface.googleDisplay(58, 68);
    private static final Typeface.Style ACTION = Typeface.custom(9, 14, 18, true);

    private final GuiScreen parent;
    private final UI ui = new UI();
    private final Anim visibility = new Anim(0);
    private Scheme scheme;
    private float scale;
    private float left;
    private float top;
    private long lastFrame;
    private boolean dismissing;

    public CountdownAlertScreen(GuiScreen parent) {
        this.parent = parent;
    }

    @Override
    public void initGui() {
        if (parent != null && (parent.width != width || parent.height != height)) {
            parent.setWorldAndResolution(mc, width, height);
        }
        scheme = Theme.translucent() ? Scheme.of(Theme.accent(), Theme.tint(), Theme.dark()) : Theme.scheme();
        float fit = Math.min((width - 16F) / DESIGN_WIDTH, (height - 16F) / DESIGN_HEIGHT);
        scale = Math.max(.03F, Theme.screenScale(fit));
        left = (width - DESIGN_WIDTH * scale) / 2;
        top = (height - DESIGN_HEIGHT * scale) / 2;
        if (lastFrame == 0) visibility.to(1, 350, Ease.EMPHASIZED_DECELERATE);
        lastFrame = System.nanoTime();
        Blur.request();
    }

    @Override
    public boolean doesGuiPauseGame() { return false; }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        long now = System.nanoTime();
        visibility.update((now - lastFrame) / 1_000_000F);
        lastFrame = now;
        if (dismissing && visibility.isDone()) {
            if (parent instanceof OnyxClickGui) {
                ((OnyxClickGui) parent).resumeAfterOverlay();
            } else if (parent instanceof SamsaraClickGui) {
                ((SamsaraClickGui) parent).resumeAfterOverlay();
            }
            mc.displayGuiScreen(parent);
            return;
        }
        if (parent != null) {
            parent.drawScreen(-1000, -1000, partialTicks);
            if (mc.currentScreen != this) return;
        }
        boolean frosted = Theme.frost();
        if (frosted) Blur.prepare();
        float alpha = visibility.value();
        ui.begin();
        try {
            ui.alphaPush(alpha);
            ui.overlayBackground(0, 0, width, height, 0, Material.withAlpha(scheme.surface, .82F), frosted, .68F);
            ui.push();
            ui.translate(left, top);
            ui.scale(scale, 0, 0);
            if (!dismissing) ui.translate(0, (1 - alpha) * 10);
            ui.rounded(CENTER - 55, 18, 110, 96, 36, scheme.primaryContainer);
            drawClock();
            ui.text(TITLE, UiLanguage.text("Countdown complete"), CENTER, 148, scheme.onSurface, UI.ALIGN_CENTER);
            ui.text(TIME, "00:00:00", CENTER, 205, scheme.primary, UI.ALIGN_CENTER);
            int fill = !dismissing && buttonContains(mouseX, mouseY)
                    ? Material.mix(scheme.primary, scheme.onPrimary, .08F) : scheme.primary;
            ui.rounded(CENTER - BUTTON_WIDTH / 2, BUTTON_TOP, BUTTON_WIDTH, BUTTON_HEIGHT, 24, fill);
            ui.text(ACTION, UiLanguage.text("Done"), CENTER, BUTTON_TOP + BUTTON_HEIGHT / 2,
                    scheme.onPrimary, UI.ALIGN_CENTER);
            ui.pop();
            ui.alphaPop();
        } finally {
            ui.end();
        }
    }

    private void drawClock() {
        int ink = scheme.onPrimaryContainer;
        ui.outline(CENTER - 22, 44, 44, 44, 22, 3, ink);
        ui.rounded(CENTER - 1.5F, 53, 3, 15, 1.5F, ink);
        ui.rounded(CENTER - 1.5F, 64.5F, 12, 3, 1.5F, ink);
    }

    private boolean buttonContains(int mouseX, int mouseY) {
        float x = (mouseX - left) / scale;
        float y = (mouseY - top) / scale;
        return Math.abs(x - CENTER) < BUTTON_WIDTH / 2 && y >= BUTTON_TOP && y < BUTTON_TOP + BUTTON_HEIGHT;
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int button) {
        if (button == 0 && buttonContains(mouseX, mouseY)) dismiss();
    }

    @Override
    protected void keyTyped(char pressed, int key) {
        if (key == Keyboard.KEY_ESCAPE || key == Keyboard.KEY_RETURN || key == Keyboard.KEY_NUMPADENTER) {
            dismiss();
        }
    }

    private void dismiss() {
        if (dismissing) return;
        dismissing = true;
        visibility.to(0, 220, Ease.STANDARD);
    }
}
