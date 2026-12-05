package xyz.daikirai.gui.onyx;

import java.awt.Desktop;
import java.io.IOException;
import java.nio.file.Files;
import net.minecraft.client.gui.GuiScreen;
import org.apache.logging.log4j.LogManager;
import org.lwjgl.input.Keyboard;
import xyz.daikirai.client.UiLanguage;
import xyz.daikirai.gui.ClickGui;
import xyz.daikirai.gui.onyx.material.Material;
import xyz.daikirai.gui.onyx.material.Scheme;
import xyz.daikirai.gui.onyx.material.Theme;
import xyz.daikirai.gui.onyx.render.Anim;
import xyz.daikirai.gui.onyx.render.Ease;
import xyz.daikirai.gui.onyx.render.Typeface;
import xyz.daikirai.gui.onyx.render.UI;
import xyz.daikirai.gui.samsara.SamsaraClickGui;
import xyz.daikirai.module.ClickGuiModule;
import xyz.daikirai.render.weaponmodel.BlockDeltaPaths;

public final class MissingWeaponModelScreen extends GuiScreen {
    private static final float W = 350;
    private static final float H = 224;
    private static final float BUTTON_Y = 166;
    private static final float BUTTON_H = 36;
    private static final float OK_W = 88;
    private static final float OK_X = W - 24 - OK_W;
    private static final float FOLDER_W = 166;
    private static final float FOLDER_X = OK_X - 8 - FOLDER_W;

    private final GuiScreen parent;
    private final UI ui = new UI();
    private final Anim entrance = new Anim(0);
    private float scale;
    private float left;
    private float top;
    private long lastFrame;
    private boolean folderOpenFailed;

    public MissingWeaponModelScreen(GuiScreen parent) {
        this.parent = parent;
    }

    @Override
    public void initGui() {
        ClickGuiModule.sync();
        if (parent != null && (parent.width != width || parent.height != height)) {
            parent.setWorldAndResolution(mc, width, height);
        }
        float fit = Math.min((width - 16F) / W, (height - 16F) / H);
        scale = Math.max(.03F, Theme.screenScale(Math.min(1F, fit)));
        left = (width - W * scale) / 2;
        top = (height - H * scale) / 2;
        entrance.to(1, 280, Ease.EMPHASIZED_DECELERATE);
        lastFrame = System.nanoTime();
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        if (parent != null) {
            parent.drawScreen(-1000, -1000, partialTicks);
            if (mc.currentScreen != this) return;
        }
        long now = System.nanoTime();
        entrance.update((now - lastFrame) / 1_000_000F);
        lastFrame = now;
        Scheme scheme = Theme.translucent() ? Scheme.of(Theme.accent(), Theme.tint(), Theme.dark()) : Theme.scheme();
        float progress = entrance.value();
        float center = W / 2;
        ui.begin();
        try {
            ui.rect(0, 0, width, height, Material.withAlpha(scheme.scrim, .42F * progress));
            ui.push();
            ui.translate(left, panelTop());
            ui.scale(scale, 0, 0);
            ui.alphaPush(progress);
            float radius = 28 + 12 * (1 - progress);
            ui.shadow(0, 0, W, H, radius, 3);
            ui.rounded(0, 0, W, H, radius, scheme.surfaceContainerHigh);
            ui.rounded(center - 22, 20, 44, 44, 22, scheme.primaryContainer);
            ui.icon(Icons.FOLDER, center, 42, 22, scheme.onPrimaryContainer);
            ui.text(Typeface.HEADLINE_LARGE, UiLanguage.text("Model pack not installed"), center, 85,
                    scheme.onSurface, UI.ALIGN_CENTER);
            ui.text(Typeface.BODY, UiLanguage.text("Put blockdelta-config-assets.zip in config/model."),
                    center, 113, scheme.onSurfaceVariant, UI.ALIGN_CENTER);
            ui.text(Typeface.BODY, UiLanguage.text("Then enable WeaponModel again."),
                    center, 130, scheme.onSurfaceVariant, UI.ALIGN_CENTER);
            if (folderOpenFailed) {
                ui.text(Typeface.BODY, UiLanguage.text("Could not open the model folder."),
                        center, 149, scheme.error, UI.ALIGN_CENTER);
            }
            drawAction(FOLDER_X, FOLDER_W, "Open model folder", scheme.secondaryContainer,
                    scheme.onSecondaryContainer, contains(mouseX, mouseY, FOLDER_X, FOLDER_W));
            drawAction(OK_X, OK_W, "OK", scheme.primary, scheme.onPrimary, contains(mouseX, mouseY, OK_X, OK_W));
            ui.alphaPop();
            ui.pop();
        } finally {
            ui.end();
        }
    }

    private void drawAction(float x, float w, String label, int fill, int ink, boolean hovered) {
        ui.rounded(x, BUTTON_Y, w, BUTTON_H, hovered ? 13 : BUTTON_H / 2,
                hovered ? Material.mix(fill, ink, .08F) : fill);
        ui.text(Typeface.LABEL, UiLanguage.text(label), x + w / 2, BUTTON_Y + BUTTON_H / 2, ink, UI.ALIGN_CENTER);
    }

    private float panelTop() {
        return top + (1 - entrance.value()) * 10 * scale;
    }

    private boolean contains(int mouseX, int mouseY, float x, float w) {
        float localX = (mouseX - left) / scale;
        float localY = (mouseY - panelTop()) / scale;
        return localX >= x && localX < x + w && localY >= BUTTON_Y && localY < BUTTON_Y + BUTTON_H;
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int button) {
        if (button != 0) return;
        if (contains(mouseX, mouseY, OK_X, OK_W)) dismiss();
        else if (contains(mouseX, mouseY, FOLDER_X, FOLDER_W)) openFolder();
    }

    @Override
    protected void keyTyped(char typed, int key) {
        if (key == Keyboard.KEY_ESCAPE || key == Keyboard.KEY_RETURN || key == Keyboard.KEY_NUMPADENTER) dismiss();
    }

    private void openFolder() {
        try {
            Desktop.getDesktop().open(Files.createDirectories(BlockDeltaPaths.modelDirectory()).toFile());
            folderOpenFailed = false;
        } catch (IOException | RuntimeException error) {
            folderOpenFailed = true;
            LogManager.getLogger("WeaponModel").warn("Could not open the model folder", error);
        }
    }

    private void dismiss() {
        if (parent instanceof OnyxClickGui) ((OnyxClickGui) parent).resumeAfterOverlay();
        else if (parent instanceof SamsaraClickGui) ((SamsaraClickGui) parent).resumeAfterOverlay();
        else if (parent == ClickGui.instance) ClickGuiModule.applyScale();
        mc.displayGuiScreen(parent);
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }
}
