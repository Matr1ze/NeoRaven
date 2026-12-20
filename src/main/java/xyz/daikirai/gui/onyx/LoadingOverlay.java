package xyz.daikirai.gui.onyx;

import xyz.daikirai.client.UiLanguage;
import xyz.daikirai.gui.onyx.material.Material;
import xyz.daikirai.gui.onyx.material.Scheme;
import xyz.daikirai.gui.onyx.material.Theme;
import xyz.daikirai.gui.onyx.menu.MenuBackdrop;
import xyz.daikirai.gui.onyx.render.M3ShapeMorphProgress;
import xyz.daikirai.gui.onyx.render.Typeface;
import xyz.daikirai.gui.onyx.render.UI;

public final class LoadingOverlay {
   private static final UI UI = new UI();
   private static final M3ShapeMorphProgress INDICATOR = new M3ShapeMorphProgress();
   private static final float SHAPE = 64.0F;
   private static final float TITLE_GAP = 26.0F;
   private static final float SUBTITLE_GAP = 22.0F;
   private static final int CANCEL_WIDTH = 200;
   private static final int CANCEL_HEIGHT = 20;
   private static final float CANCEL_GAP = 26.0F;

   private LoadingOverlay() {
   }

   public static float cancelY(float height) {
      return height / 4.0F + 132.0F;
   }

   public static void render(int width, int height, String title, String subtitle) {
      UI ui = UI;
      ui.begin();

      try {
         drawLoading(ui, width, height, title, subtitle);
      } finally {
         ui.end();
      }
   }

   public static void renderConnecting(int width, int height, String title, String subtitle, int mouseX, int mouseY) {
      UI ui = UI;
      ui.begin();

      try {
         drawConnecting(ui, width, height, title, subtitle, mouseX, mouseY);
      } finally {
         ui.end();
      }
   }

   public static void drawConnecting(UI ui, int width, int height, String title, String subtitle, int mouseX, int mouseY) {
      drawLoading(ui, width, height, title, subtitle);
      drawCancelButton(ui, width, height, mouseX, mouseY);
   }

   private static void drawLoading(UI ui, int width, int height, String title, String subtitle) {
      MenuBackdrop.draw(ui, width, height);
      ui.rect(0.0F, 0.0F, width, height, Theme.scrim(0.35F));
      Scheme scheme = Theme.scheme();
      float x = width / 2.0F;
      float subtitleY = cancelY(height) - 26.0F - 8.0F;
      float titleY = subtitleY - 22.0F;
      INDICATOR.draw(ui, x, titleY - 26.0F - 32.0F, 64.0F, scheme.primary);
      ui.text(Typeface.HEADLINE, UiLanguage.text(title), x, titleY, scheme.onSurface, 1);
      if (subtitle != null && !subtitle.isEmpty()) {
         ui.text(Typeface.BODY, subtitle, x, subtitleY, scheme.onSurfaceVariant, 1);
      }
   }

   private static void drawCancelButton(UI ui, int width, int height, int mouseX, int mouseY) {
      Scheme scheme = Theme.scheme();
      float bx = width / 2.0F - 100.0F;
      float by = cancelY(height);
      boolean hover = mouseX >= bx && mouseX < bx + 200.0F && mouseY >= by && mouseY < by + 20.0F;
      int fill = hover ? Material.mix(scheme.primaryContainer, scheme.primary, 0.18F) : scheme.primaryContainer;
      ui.rounded(bx, by, 200.0F, 20.0F, 10.0F, fill);
      ui.text(Typeface.LABEL, UiLanguage.text("Cancel"), bx + 100.0F, by + 10.0F, scheme.onPrimaryContainer, 1);
   }
}
