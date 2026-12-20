package xyz.daikirai.gui.onyx.menu;

import xyz.daikirai.client.UiLanguage;
import xyz.daikirai.gui.onyx.material.Material;
import xyz.daikirai.gui.onyx.material.Scheme;
import xyz.daikirai.gui.onyx.material.Theme;
import xyz.daikirai.gui.onyx.render.Spring;
import xyz.daikirai.gui.onyx.render.Typeface;
import xyz.daikirai.gui.onyx.render.UI;

final class MenuButton {
   final float x;
   final float y;
   final float w;
   final float h;
   final String label;
   final String icon;
   final Runnable action;
   final int style;
   boolean enabled = true;
   Spring hover = new Spring(0.0F);

   MenuButton(float x, float y, float w, float h, String label, String icon, int style, Runnable action) {
      this.x = x;
      this.y = y;
      this.w = w;
      this.h = h;
      this.label = label;
      this.icon = icon;
      this.style = style;
      this.action = action;
   }

   boolean hit(float mx, float my) {
      return mx >= this.x && my >= this.y && mx < this.x + this.w && my < this.y + this.h;
   }

   void draw(UI ui, Scheme s, float mx, float my, float dt) {
      boolean over = this.enabled && this.hit(mx, my);
      this.hover.target(over ? 1.0F : 0.0F);
      this.hover.update(dt);
      int foreground = this.style == 1 ? s.onPrimary : s.onSecondaryContainer;
      if (!this.enabled) {
         ui.alphaPush(0.38F);
      }

      if (this.style == 0) {
         ui.shadow(this.x, this.y, this.w, this.h, 12.0F, 1);
         ui.rounded(this.x, this.y, this.w, this.h, 12.0F, s.secondaryContainer);
         if (Theme.frost()) {
            ui.frost(this.x, this.y, this.w, this.h, 12.0F, s.secondaryContainer, 0.62F + 0.16F * this.hover.value());
         }
      } else if (this.style == 1) {
         ui.rounded(this.x, this.y, this.w, this.h, 20.0F, s.primary);
      }

      if (this.hover.value() > 0.001F) {
         ui.rounded(this.x, this.y, this.w, this.h, this.style == 0 ? 12.0F : 20.0F, Material.withAlpha(foreground, this.hover.value() * 0.08F));
      }

      if (this.icon != null) {
         ui.icon(this.icon, this.label.isEmpty() ? this.x + this.w / 2.0F : this.x + 17.0F, this.y + this.h / 2.0F, 18.0F, foreground);
      }

      if (!this.label.isEmpty()) {
         ui.text(
            Typeface.BODY_MEDIUM,
            UiLanguage.text(this.label),
            this.icon == null ? this.x + this.w / 2.0F : this.x + 34.0F,
            this.y + this.h / 2.0F,
            foreground,
            this.icon == null ? 1 : 0
         );
      }

      if (!this.enabled) {
         ui.alphaPop();
      }
   }
}
