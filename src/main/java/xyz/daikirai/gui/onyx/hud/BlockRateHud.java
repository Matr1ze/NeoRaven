package xyz.daikirai.gui.onyx.hud;

import java.lang.ref.WeakReference;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.input.Mouse;
import xyz.daikirai.client.UiLanguage;
import xyz.daikirai.gui.onyx.material.Scheme;
import xyz.daikirai.gui.onyx.material.Theme;
import xyz.daikirai.gui.onyx.render.Anim;
import xyz.daikirai.gui.onyx.render.Blur;
import xyz.daikirai.gui.onyx.render.Ease;
import xyz.daikirai.gui.onyx.render.M3ShapeMorphProgress;
import xyz.daikirai.gui.onyx.render.Typeface;
import xyz.daikirai.gui.onyx.render.UI;
import xyz.daikirai.module.ClickGuiModule;
import xyz.daikirai.module.render.BlockRateModule;
import xyz.daikirai.module.setting.SliderSetting;

public final class BlockRateHud {
    private static final float WIDTH = 128.0F;
    private static final float HEIGHT = 54.0F;
    private static final float MINI_HEIGHT = 24.0F;
    private static final float MINI_PADDING = 10.0F;
    private static final float MINI_TEXT_GAP = 7.0F;
    private static final float MARGIN = 6.0F;
    private static final Typeface.Style RATE = Typeface.custom(24.0F, 24.0F, 28.0F, true);

    private final UI ui = new UI();
    private final Anim progress = new Anim(0.0F);
    private WeakReference<EntityPlayerSP> player = new WeakReference<>(null);
    private M3ShapeMorphProgress ring;
    private long lastFrame;
    private boolean dragging, mouseHeld;
    private float dragX, dragY;

    public void draw(Minecraft mc, float rate, boolean mini, SliderSetting size,
                     SliderSetting horizontal, SliderSetting vertical) {
        String title = UiLanguage.text(BlockRateModule.NAME);
        // Reserve space for the full percentage so the card stays put as the number changes.
        float cardWidth = mini ? 2.0F * MINI_PADDING + Typeface.LABEL.width(title) + MINI_TEXT_GAP
                + Typeface.BODY_MEDIUM.width("100%") : WIDTH;
        float cardHeight = mini ? MINI_HEIGHT : HEIGHT;
        ScaledResolution screen = new ScaledResolution(mc);
        float availableWidth = screen.getScaledWidth() - 2.0F * MARGIN;
        float availableHeight = screen.getScaledHeight() - 2.0F * MARGIN;
        float scale = Math.min((float) size.getInput(), Math.min(availableWidth / cardWidth, availableHeight / cardHeight));
        if (scale <= 0.0F) return;

        float width = cardWidth * scale, height = cardHeight * scale;
        float travelX = availableWidth - width, travelY = availableHeight - height;
        float x = position(horizontal, travelX), y = position(vertical, travelY);
        handleDrag(mc, screen, horizontal, vertical, x, y, width, height, travelX, travelY);
        x = position(horizontal, travelX);
        y = position(vertical, travelY);

        long now = System.nanoTime();
        if (player.get() != mc.thePlayer || now - lastFrame > 500_000_000L) {
            player = new WeakReference<>(mc.thePlayer);
            progress.set(rate);
        } else {
            progress.to(rate, 155.0F, Ease.EMPHASIZED_DECELERATE).update((now - lastFrame) / 1_000_000.0F);
        }
        lastFrame = now;
        float displayed = progress.value();
        String percent = Math.round(displayed * 100.0F) + "%";

        ClickGuiModule.sync();
        Scheme scheme = Theme.scheme();
        int titleColor = Theme.hudTextColor() ? scheme.primary : scheme.onSurfaceVariant;

        GlStateManager.pushMatrix();
        try {
            mc.entityRenderer.setupOverlayRendering();
            if (Theme.frost()) Blur.prepare();
            ui.begin();
            ui.translate(x + width / 2.0F, y);
            ui.scale(scale, 0.0F, 0.0F);
            ui.translate(-cardWidth / 2.0F, 0.0F);
            ui.hudBackground(0, 0, cardWidth, cardHeight, mini ? MINI_HEIGHT / 2.0F : 19.0F,
                    scheme.surfaceContainerHigh, true, 0.64F);
            if (mini) {
                float centerY = MINI_HEIGHT / 2.0F;
                ui.text(Typeface.LABEL, title, MINI_PADDING, centerY, titleColor, UI.ALIGN_LEFT);
                ui.text(Typeface.BODY_MEDIUM, percent, cardWidth - MINI_PADDING, centerY,
                        scheme.primary, UI.ALIGN_RIGHT);
            } else {
                if (ring == null) ring = new M3ShapeMorphProgress();
                ring.drawSoftBurst(ui, 26.0F, 27.0F, 33.0F, scheme.primary, displayed, 1.0F);
                ui.icon("\ue8e8", 26.0F, 26.0F, 14.0F, scheme.primary);
                ui.text(Typeface.LABEL, title, 51.0F, 16.0F, titleColor, UI.ALIGN_LEFT);
                ui.text(RATE, percent, 50.0F, 34.0F, scheme.primary, UI.ALIGN_LEFT);
            }
        } finally {
            ui.end();
            GlStateManager.popMatrix();
            GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
            GlStateManager.disableDepth();
        }
    }

    private void handleDrag(Minecraft mc, ScaledResolution screen, SliderSetting horizontal, SliderSetting vertical,
                            float x, float y, float width, float height, float travelX, float travelY) {
        boolean down = Mouse.isButtonDown(0);
        boolean pressed = down && !mouseHeld;
        mouseHeld = down;
        if (!(mc.currentScreen instanceof GuiChat) || !down) {
            dragging = false;
            return;
        }

        float mouseX = Mouse.getX() * screen.getScaledWidth() / (float) mc.displayWidth;
        float mouseY = screen.getScaledHeight() - Mouse.getY() * screen.getScaledHeight() / (float) mc.displayHeight - 1.0F;
        if (pressed && mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height) {
            dragging = true;
            dragX = mouseX - x;
            dragY = mouseY - y;
        }
        if (dragging) {
            if (travelX > 0.0F) horizontal.setValue((mouseX - dragX - MARGIN) / travelX * 100.0F);
            if (travelY > 0.0F) vertical.setValue((mouseY - dragY - MARGIN) / travelY * 100.0F);
        }
    }

    private static float position(SliderSetting setting, float travel) {
        return MARGIN + Math.max(0.0F, travel) * (float) setting.getInput() / 100.0F;
    }
}
