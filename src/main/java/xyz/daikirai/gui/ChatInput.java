package xyz.daikirai.gui;

import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.renderer.GlStateManager;
import xyz.daikirai.gui.onyx.render.UI;

/** The same animation spans GuiChat's lifetime and the HUD frames after it closes. */
public final class ChatInput {
    private static long changed;
    private static boolean open;
    private static float startScale, startAlpha, scale, alpha;

    private ChatInput() { }

    private static void animate(boolean opening, long now) {
        if (opening != open) {
            open = opening;
            changed = now;
            startScale = scale;
            startAlpha = alpha;
        }
        float elapsed = now - changed;
        float t = Math.min(1, elapsed / (open ? 850 : 300));
        if (open) {
            double elastic = t >= 1 ? 1 : 1 - Math.pow(2, -10 * t) * Math.cos(t * 20 * Math.PI / 3);
            scale = startScale + (1 - startScale) * (float) elastic;
            if (scale > 1) scale = 1 + (scale - 1) * 0.4F;
        } else {
            scale = t >= 1 ? 0 : startScale * (1 - (float) Math.pow(2, 10 * (t - 1)));
        }
        alpha = startAlpha + ((open ? 1 : 0) - startAlpha) * Math.min(1, elapsed / 400);
    }

    public static void drawClosing(int width, int fontHeight, long now) {
        if (!open && scale <= 0) return;
        draw(null, width, 0, fontHeight, now);
    }

    public static void draw(GuiTextField field, int width, int bottom, int fontHeight, long now) {
        animate(field != null, now);
        if (scale <= 0 || alpha <= 0) return;
        float height = fontHeight + 7.5F;
        float x = ChatPanel.LEFT;
        float y = bottom - ChatPanel.LEFT - height;
        GlStateManager.pushMatrix();
        try {
            GlStateManager.translate((x + width / 2F) * (1 - scale), (y + height / 2) * (1 - scale), 0);
            GlStateManager.scale(scale, scale, 1);
            int opacity = (int) (alpha * 255);
            UI.drawChatBackdrop(x, y, width, height, 6, Math.min(110, opacity) << 24);
            if (field != null && opacity >= 4) {
                field.setTextColor((opacity << 24) | 0xFFFFFF);
                GlStateManager.enableBlend();
                field.drawTextBox();
            }
        } finally {
            GlStateManager.popMatrix();
        }
    }

    public static int unscale(int coordinate, float center) {
        return scale > 0 ? Math.round(center + (coordinate - center) / scale) : coordinate;
    }
}
