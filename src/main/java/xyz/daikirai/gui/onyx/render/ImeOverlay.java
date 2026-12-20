package xyz.daikirai.gui.onyx.render;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import org.lwjgl.input.Mouse;
import xyz.daikirai.client.ImeCompositionBridge;
import xyz.daikirai.gui.onyx.material.Material;
import xyz.daikirai.gui.onyx.material.Scheme;
import xyz.daikirai.gui.onyx.material.Theme;

public final class ImeOverlay {
   private static final UI UI = new UI();
   private static boolean renderLogged;
   private static boolean anchored;
   private static float anchorX;
   private static float anchorY;
   private static float anchorHeight;

   public static void beginScreen() {
      anchored = false;
   }

   public static void anchor(float x, float y, float height) {
      anchored = true;
      anchorX = x;
      anchorY = y;
      anchorHeight = height;
   }

   private ImeOverlay() {
   }

   public static void render() {
      if (ImeCompositionBridge.isActive()) {
         String composing = ImeCompositionBridge.composition();
         String[] choices = ImeCompositionBridge.candidates();
         if (composing != null && !composing.isEmpty() || choices.length != 0) {
            Minecraft mc = Minecraft.func_71410_x();
            ScaledResolution resolution = new ScaledResolution(mc);
            Scheme scheme = Theme.scheme();
            Typeface.Style font = Typeface.MICRO;
            int count = Math.min(choices.length, 6);
            String[] labels = new String[count];
            float[] cells = new float[count];
            float candidatesWidth = 0.0F;
            float maximumWidth = Math.min(320.0F, resolution.func_78326_a() - 8.0F);

            for (int i = 0; i < count; i++) {
               labels[i] = i + 1 + " " + (choices[i] == null ? "" : choices[i]);
               cells[i] = Math.min(90.0F, font.width(labels[i]) + 12.0F);
               candidatesWidth += cells[i];
            }

            boolean hasComposition = composing != null && !composing.isEmpty();
            float width = Math.min(maximumWidth, Math.max(64.0F, Math.max(hasComposition ? font.width(composing) + 16.0F : 0.0F, candidatesWidth + 8.0F)));
            if (!(width < 32.0F)) {
               float height = hasComposition && count > 0 ? 36.0F : 21.0F;
               float inputX = anchored ? anchorX : (float)(Mouse.getX() * resolution.func_78326_a()) / Math.max(1, mc.field_71443_c);
               float inputY = anchored
                  ? anchorY
                  : resolution.func_78328_b() - (float)(Mouse.getY() * resolution.func_78328_b()) / Math.max(1, mc.field_71440_d);
               float x = Math.max(4.0F, Math.min(inputX, resolution.func_78326_a() - width - 4.0F));
               float y = inputY + (anchored ? anchorHeight : 12.0F) + 3.0F;
               if (y + height > resolution.func_78328_b() - 4.0F) {
                  y = inputY - height - 3.0F;
               }

               y = Math.max(4.0F, Math.min(y, resolution.func_78328_b() - height - 4.0F));

               try {
                  UI.begin();
                  if (!renderLogged) {
                     renderLogged = true;
                     System.out.println("[NeoRaven] In-game IME panel drawing on GUI");
                  }

                  UI.shadow(x, y, width, height, 7.0F, 2);
                  UI.rounded(x, y, width, height, 7.0F, Material.withAlpha(scheme.surfaceContainerHigh, 0.98F));
                  if (hasComposition) {
                     String visible = UI.truncate(font, composing, width - 16.0F);
                     UI.text(font, visible, x + 8.0F, y + 10.0F, scheme.onSurface, 0);
                     int cursor = Math.max(0, Math.min(composing.length(), ImeCompositionBridge.caret()));
                     float caretX = x + 8.0F + Math.min(font.width(composing.substring(0, cursor)), width - 17.0F);
                     UI.rounded(caretX, y + 14.0F, 1.0F, 1.5F, 0.5F, scheme.primary);
                  }

                  float cellX = x + 4.0F;
                  float rowY = y + (hasComposition ? 26.0F : 10.0F);

                  for (int i = 0; i < count; i++) {
                     float cellWidth = Math.min(cells[i], x + width - 4.0F - cellX);
                     if (cellWidth < 18.0F) {
                        break;
                     }

                     boolean selected = i == ImeCompositionBridge.selectedCandidate();
                     if (selected) {
                        UI.rounded(cellX, rowY - 7.0F, cellWidth, 15.0F, 4.0F, scheme.secondaryContainer);
                     }

                     UI.text(
                        font,
                        UI.truncate(font, labels[i], cellWidth - 10.0F),
                        cellX + 5.0F,
                        rowY,
                        selected ? scheme.onSecondaryContainer : scheme.onSurfaceVariant,
                        0
                     );
                     cellX += cellWidth;
                  }
               } finally {
                  UI.end();
               }
            }
         }
      }
   }
}
