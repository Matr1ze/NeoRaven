package xyz.daikirai.gui.onyx;

import xyz.daikirai.client.UiLanguage;
import xyz.daikirai.gui.onyx.material.Material;
import xyz.daikirai.gui.onyx.material.Scheme;
import xyz.daikirai.gui.onyx.material.Theme;
import xyz.daikirai.gui.onyx.render.Typeface;
import xyz.daikirai.gui.onyx.render.UI;

public final class Widgets {
   public static final float SWITCH_WIDTH = 38.0F;
   public static final float SWITCH_HEIGHT = 22.0F;
   private static final float MENU_ROW_HEIGHT = 32.0F;
   private static final float MENU_PADDING = 4.0F;

   private Widgets() {
   }

   public static void toggle(UI ui, Scheme scheme, float x, float y, float progress, boolean hovered, boolean pressed) {
      float width = 38.0F;
      float height = 22.0F;
      float t = Material.clamp(progress, 0.0F, 1.0F);
      float radius = height / 2.0F;
      int track = Material.mix(scheme.surfaceContainerHighest, scheme.primary, t);
      int knob = Material.mix(scheme.outline, scheme.onPrimary, t);
      ui.rounded(x, y, width, height, radius, track);
      float state = pressed ? 0.1F : (hovered ? 0.08F : 0.0F);
      if (state > 0.0F) {
         int stateColor = Material.mix(scheme.onSurfaceVariant, scheme.primary, t);
         ui.rounded(x, y, width, height, radius, Material.withAlpha(stateColor, state));
      }

      if (t < 0.999F) {
         ui.outline(x, y, width, height, radius, 1.5F, Material.withAlpha(scheme.outline, 1.0F - t));
      }

      float centerY = y + height / 2.0F;
      float travel = width - height;
      float centerX = x + height / 2.0F + travel * t;
      float knobRadius = 6.0F + 2.5F * t + (pressed ? 1.5F : 0.0F);
      ui.circle(centerX, centerY, knobRadius, knob);
   }

   public static void menu(UI ui, Scheme scheme, float x, float y, float width, String[] options, int selected, int hovered, float progress) {
      menu(ui, scheme, x, y, width, options, selected, hovered, progress, menuFullHeight(options.length), 0.0F);
   }

   public static float menuFullHeight(int count) {
      return count * 32.0F + 8.0F;
   }

   public static int menuOptionAt(float offset, int count) {
      float contentY = offset - 4.0F;
      return !(contentY < 0.0F) && !(contentY >= count * 32.0F) ? (int)(contentY / 32.0F) : -1;
   }

   public static void menu(
      UI ui, Scheme scheme, float x, float y, float width, String[] options, int selected, int hovered, float progress, float maxHeight, float scroll
   ) {
      menu(ui, scheme, x, y, width, options, selected, hovered, progress, maxHeight, scroll, 0.0F, 1.0F);
   }

   static void menu(
      UI ui,
      Scheme scheme,
      float x,
      float y,
      float width,
      String[] options,
      int selected,
      int hovered,
      float progress,
      float maxHeight,
      float scroll,
      float top,
      float bottom
   ) {
      float rowHeight = 32.0F;
      float height = Math.min(menuFullHeight(options.length), maxHeight);
      float visibleHeight = height * (bottom - top);
      if (!(visibleHeight <= 0.0F)) {
         float clipTop = y + height * top;
         float clipBottom = y + height * bottom;
         ui.alphaPush(progress * Material.clamp(visibleHeight / 24.0F, 0.0F, 1.0F));
         ui.scissorPush(x, clipTop, width, visibleHeight);
         ui.shadow(x, y, width, height, 8.0F, 2);
         ui.rounded(x, y, width, height, 8.0F, scheme.surfaceContainerHigh);

         for (int i = 0; i < options.length; i++) {
            float rowY = y + 4.0F + i * rowHeight - scroll;
            if (!(rowY + rowHeight < clipTop) && !(rowY > clipBottom)) {
               float center = rowY + rowHeight / 2.0F;
               float fadeIn = bottom < 1.0F ? Material.clamp((clipBottom - center) / 14.0F, 0.0F, 1.0F) : 1.0F;
               float fadeOut = top > 0.0F ? Material.clamp((center - clipTop) / 14.0F, 0.0F, 1.0F) : 1.0F;
               ui.alphaPush(Math.min(fadeIn, fadeOut));
               if (i == hovered) {
                  ui.rounded(x + 4.0F, rowY, width - 8.0F, rowHeight, 6.0F, Material.withAlpha(scheme.onSurface, 0.08F));
               }

               int color = i == selected ? scheme.primary : scheme.onSurface;
               ui.text(Typeface.BODY_MEDIUM, UiLanguage.text(options[i]), x + 12.0F, rowY + rowHeight / 2.0F, color, 0);
               if (i == selected) {
                  ui.icon("\ue5ca", x + width - 18.0F, center, 14.0F, scheme.primary);
               }

               ui.alphaPop();
            }
         }

         ui.scissorPop();
         ui.alphaPop();
      }
   }

   public static void divider(UI ui, Scheme scheme, float x, float y, float width) {
      ui.rect(x, y, width, 1.0F, Material.withAlpha(scheme.outlineVariant, 0.8F));
   }

   public static void stateLayer(UI ui, Scheme scheme, float x, float y, float w, float h, float radius, float hover, float press, int baseColor) {
      float alpha = press > 0.0F ? 0.1F : 0.08F * hover;
      if (!(alpha <= 0.001F)) {
         ui.rounded(x, y, w, h, Theme.radius(radius, w, h), Material.withAlpha(baseColor, alpha));
      }
   }
}
