package xyz.daikirai.gui.onyx.render;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import xyz.daikirai.client.ImeCompositionBridge;
import xyz.daikirai.gui.onyx.material.Material;
import xyz.daikirai.gui.onyx.material.Scheme;
import xyz.daikirai.gui.onyx.material.Theme;

/** Material 3 composition and candidate surface for the Windows in-game IME. */
public final class ImeOverlay {
    private static final UI UI = new UI();
    private static boolean renderLogged;
    private static boolean anchored;
    private static float anchorX, anchorY, anchorHeight;

    public static void beginScreen() { anchored = false; }

    public static void anchor(float x, float y, float height) {
        anchored = true;
        anchorX = x;
        anchorY = y;
        anchorHeight = height;
    }
    private ImeOverlay() { }

    public static void render() {
        if (!ImeCompositionBridge.isActive()) return;
        String composing = ImeCompositionBridge.composition();
        String[] choices = ImeCompositionBridge.candidates();
        if ((composing == null || composing.isEmpty()) && choices.length == 0) return;

        Minecraft mc = Minecraft.getMinecraft();
        ScaledResolution resolution = new ScaledResolution(mc);
        Scheme scheme = Theme.scheme();
        Typeface.Style font = Typeface.MICRO;
        int count = Math.min(choices.length, 6);
        String[] labels = new String[count];
        float[] cells = new float[count];
        float candidatesWidth = 0;
        float maximumWidth = Math.min(320.0F, resolution.getScaledWidth() - 8.0F);
        for (int i = 0; i < count; i++) {
            labels[i] = (i + 1) + " " + (choices[i] == null ? "" : choices[i]);
            cells[i] = Math.min(90.0F, font.width(labels[i]) + 12.0F);
            candidatesWidth += cells[i];
        }
        boolean hasComposition = composing != null && !composing.isEmpty();
        float width = Math.min(maximumWidth, Math.max(64.0F,
                Math.max(hasComposition ? font.width(composing) + 16.0F : 0, candidatesWidth + 8.0F)));
        if (width < 32.0F) return;
        float height = hasComposition && count > 0 ? 36.0F : 21.0F;
        float inputX = anchored ? anchorX : org.lwjgl.input.Mouse.getX()
                * resolution.getScaledWidth() / (float) Math.max(1, mc.displayWidth);
        float inputY = anchored ? anchorY : resolution.getScaledHeight() - org.lwjgl.input.Mouse.getY()
                * resolution.getScaledHeight() / (float) Math.max(1, mc.displayHeight);
        float x = Math.max(4.0F, Math.min(inputX, resolution.getScaledWidth() - width - 4.0F));
        float y = inputY + (anchored ? anchorHeight : 12.0F) + 3.0F;
        if (y + height > resolution.getScaledHeight() - 4.0F) y = inputY - height - 3.0F;
        y = Math.max(4.0F, Math.min(y, resolution.getScaledHeight() - height - 4.0F));
        try {
            UI.begin();
            if (!renderLogged) {
                renderLogged = true;
                System.out.println("[NeoRaven] In-game IME panel drawing on GUI");
            }
            UI.shadow(x, y, width, height, 7.0F, 2);
            UI.rounded(x, y, width, height, 7.0F,
                    Material.withAlpha(scheme.surfaceContainerHigh, 0.98F));
            if (hasComposition) {
                String visible = UI.truncate(font, composing, width - 16.0F);
                UI.text(font, visible, x + 8.0F, y + 10.0F, scheme.onSurface, UI.ALIGN_LEFT);
                int cursor = Math.max(0, Math.min(composing.length(), ImeCompositionBridge.caret()));
                float caretX = x + 8.0F + Math.min(font.width(composing.substring(0, cursor)), width - 17.0F);
                UI.rounded(caretX, y + 14.0F, 1.0F, 1.5F, 0.5F, scheme.primary);
            }
            float cellX = x + 4.0F;
            float rowY = y + (hasComposition ? 26.0F : 10.0F);
            for (int i = 0; i < count; i++) {
                float cellWidth = Math.min(cells[i], x + width - 4.0F - cellX);
                if (cellWidth < 18.0F) break;
                boolean selected = i == ImeCompositionBridge.selectedCandidate();
                if (selected) UI.rounded(cellX, rowY - 7.0F, cellWidth, 15.0F, 4.0F,
                        scheme.secondaryContainer);
                UI.text(font, UI.truncate(font, labels[i], cellWidth - 10.0F),
                        cellX + 5.0F, rowY, selected ? scheme.onSecondaryContainer : scheme.onSurfaceVariant,
                        UI.ALIGN_LEFT);
                cellX += cellWidth;
            }
        } finally {
            UI.end();
        }
    }
}
