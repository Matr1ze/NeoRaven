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
    private ImeOverlay() { }

    public static void render() {
        if (!ImeCompositionBridge.isActive()) return;
        String composing = ImeCompositionBridge.composition();
        String[] choices = ImeCompositionBridge.candidates();
        if ((composing == null || composing.isEmpty()) && choices.length == 0) return;

        Minecraft mc = Minecraft.getMinecraft();
        ScaledResolution resolution = new ScaledResolution(mc);
        Scheme scheme = Theme.scheme();
        float width = Math.min(resolution.getScaledWidth() - 24.0F, 420.0F);
        if (width < 160.0F) return;
        float x = (resolution.getScaledWidth() - width) * 0.5F;
        float height = choices.length == 0 ? 44.0F : 70.0F;
        float y = Math.max(8.0F, resolution.getScaledHeight() - height - 54.0F);
        try {
            UI.begin();
            if (!renderLogged) {
                renderLogged = true;
                System.out.println("[NeoRaven] In-game IME panel drawing on GUI");
            }
            UI.shadow(x, y, width, height, 18.0F, 3);
            UI.rounded(x, y, width, height, 18.0F,
                    Material.withAlpha(scheme.surfaceContainerHigh, 0.97F));
            UI.rounded(x + 1.0F, y + 1.0F, width - 2.0F, height - 2.0F, 17.0F,
                    Material.withAlpha(scheme.surfaceContainer, 0.94F));

            if (composing != null && !composing.isEmpty()) {
                UI.rounded(x + 12.0F, y + 10.0F, 4.0F, 20.0F, 2.0F, scheme.primary);
                UI.text(Typeface.BODY_MEDIUM, composing, x + 24.0F, y + 20.0F,
                        scheme.onSurface, UI.ALIGN_LEFT);
                int cursor = Math.min(composing.length(), ImeCompositionBridge.caret());
                String before = composing.substring(0, cursor);
                float caretX = x + 24.0F + Typeface.BODY_MEDIUM.width(before);
                UI.rounded(caretX, y + 31.0F, 1.5F, 2.0F, 1.0F, scheme.primary);
            }

            if (choices.length > 0) {
                float cursorX = x + 12.0F;
                float rowY = y + (composing == null || composing.isEmpty() ? 25.0F : 48.0F);
                float available = width - 24.0F;
                int count = Math.min(choices.length, 6);
                float cellWidth = Math.min(available / count, 64.0F);
                for (int i = 0; i < count; i++) {
                    String candidate = choices[i] == null ? "" : choices[i];
                    float cellX = cursorX + i * cellWidth;
                    boolean selected = i == ImeCompositionBridge.selectedCandidate();
                    if (selected) {
                        UI.rounded(cellX, rowY - 10.0F, cellWidth - 4.0F, 22.0F, 11.0F,
                                scheme.secondaryContainer);
                    }
                    String label = (i + 1) + "  " + candidate;
                    UI.text(Typeface.LABEL, UI.truncate(Typeface.LABEL, label, cellWidth - 10.0F),
                            cellX + 5.0F, rowY, selected ? scheme.onSecondaryContainer : scheme.onSurfaceVariant,
                            UI.ALIGN_LEFT);
                }
            }
        } finally {
            UI.end();
        }
    }
}
