package xyz.daikirai.gui;

import xyz.daikirai.client.UiLanguage;
import net.minecraft.client.gui.GuiScreen;
import org.lwjgl.input.Mouse;
import xyz.daikirai.gui.onyx.hud.HealthHearts;
import xyz.daikirai.gui.onyx.material.Scheme;
import xyz.daikirai.gui.onyx.material.Theme;
import xyz.daikirai.gui.onyx.render.Typeface;
import xyz.daikirai.gui.onyx.render.UI;
import xyz.daikirai.module.render.HealthHeartsModule;

import java.io.IOException;
import java.util.Locale;

/**
 * Drag editor for the health hearts row.
 *
 * <p>Same interaction as the other ported HUD editors: drag the row anywhere, scroll to resize,
 * {@code Esc} to finish. The row is pinned to its configured position and previews ten hearts with
 * a half one plus an absorption row, so it can be placed without waiting to take damage.</p>
 */
public final class HealthHeartsPositionEditor extends GuiScreen {

    private static final double SIZE_STEP = 0.05D;

    private final UI ui = new UI();

    private boolean dragging;
    private float offsetX;
    private float offsetY;

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawRect(0, 0, this.width, this.height, 0x77000000);
        HealthHeartsModule module = HealthHeartsModule.instance;
        if (module == null) {
            return;
        }
        HealthHearts hud = HealthHeartsModule.hud();
        hud.render(module, true);

        Scheme scheme = Theme.scheme();
        ui.begin();
        try {
            ui.text(Typeface.HEADLINE, UiLanguage.text("Health hearts position"), this.width / 2.0F, 26.0F,
                    scheme.onSurface, UI.ALIGN_CENTER);
            ui.text(Typeface.BODY, UiLanguage.text("Drag to move  ·  Scroll to resize  ·  Esc when done"),
                    this.width / 2.0F, 46.0F, scheme.onSurfaceVariant, UI.ALIGN_CENTER);

            String position = (UiLanguage.text("Position") + " ") + Math.round(module.positionX()) + "% / "
                    + Math.round(module.positionY()) + "%"
                    + ("   ·   " + UiLanguage.text("Size") + " ") + String.format(Locale.ROOT, "%.2fx", module.scale());
            String hint = UiLanguage.text("Drag to move  ·  Scroll to resize  ·  Esc when done");
            float boxWidth = Math.max(Typeface.BODY.width(position) + 40.0F,
                    Typeface.BODY.width(hint) + 40.0F);
            ui.rounded(this.width / 2.0F - boxWidth / 2.0F, this.height - 46.0F, boxWidth, 26.0F, 13.0F,
                    scheme.surfaceContainerHigh);
            ui.text(Typeface.BODY, position, this.width / 2.0F, this.height - 33.0F,
                    scheme.onSurfaceVariant, UI.ALIGN_CENTER);
        } finally {
            ui.end();
        }
    }

    @Override
    public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        int wheel = Mouse.getEventDWheel();
        HealthHeartsModule module = HealthHeartsModule.instance;
        if (wheel == 0 || module == null) {
            return;
        }
        double next = module.scale() + (wheel > 0 ? SIZE_STEP : -SIZE_STEP);
        module.setScale((float) next);
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int button) {
        if (button != 0 || HealthHeartsModule.instance == null) {
            return;
        }
        HealthHearts hud = HealthHeartsModule.hud();
        if (hud.inside(mouseX, mouseY)) {
            this.dragging = true;
            this.offsetX = mouseX - hud.left();
            this.offsetY = mouseY - hud.top();
        }
    }

    @Override
    protected void mouseClickMove(int mouseX, int mouseY, int button, long timeSinceLastClick) {
        if (this.dragging && button == 0 && HealthHeartsModule.instance != null) {
            HealthHeartsModule.hud().dragTo(HealthHeartsModule.instance, mouseX - offsetX, mouseY - offsetY);
        }
    }

    @Override
    protected void mouseReleased(int mouseX, int mouseY, int button) {
        if (button == 0) {
            this.dragging = false;
        }
    }

    @Override
    protected void keyTyped(char typed, int key) {
        if (key == 1 || key == 28) {
            mc.displayGuiScreen(null);
        }
    }
}
