package xyz.daikirai.gui.onyx;

import net.minecraft.client.gui.GuiScreen;
import xyz.daikirai.client.UiLanguage;
import xyz.daikirai.gui.onyx.material.Material;
import xyz.daikirai.gui.onyx.material.Scheme;
import xyz.daikirai.gui.onyx.render.Anim;
import xyz.daikirai.gui.onyx.render.Ease;
import xyz.daikirai.gui.onyx.render.Typeface;
import xyz.daikirai.gui.onyx.render.UI;

public final class SearchField {
   public static final float HEIGHT = 26.0F;
   private String text = "";
   private boolean focused;
   private long caretStamp = System.currentTimeMillis();
   private float x;
   private float y;
   private float w;
   private final Anim focus = new Anim(0.0F);
   private final Anim hover = new Anim(0.0F);

   public void bounds(float x, float y, float w) {
      this.x = x;
      this.y = y;
      this.w = w;
   }

   public String text() {
      return this.text;
   }

   public boolean focused() {
      return this.focused;
   }

   public void focus(boolean focused) {
      this.focused = focused;
      this.caretStamp = System.currentTimeMillis();
   }

   public void clear() {
      this.text = "";
      this.caretStamp = System.currentTimeMillis();
   }

   public void update(float delta, float mouseX, float mouseY) {
      this.focus.to(this.focused ? 1.0F : 0.0F, 200.0F, Ease.DECELERATE);
      this.focus.update(delta);
      this.hover.to(this.contains(mouseX, mouseY) ? 1.0F : 0.0F, 150.0F, Ease.DECELERATE);
      this.hover.update(delta);
   }

   private boolean contains(float mouseX, float mouseY) {
      return mouseX >= this.x && mouseX < this.x + this.w && mouseY >= this.y && mouseY < this.y + 26.0F;
   }

   public void draw(UI ui, Scheme scheme, float mouseX, float mouseY) {
      float centerY = this.y + 13.0F;
      ui.rounded(this.x, this.y, this.w, 26.0F, 13.0F, scheme.surfaceContainerHigh);
      if (this.hover.value() > 0.001F && !this.focused) {
         ui.rounded(this.x, this.y, this.w, 26.0F, 13.0F, Material.withAlpha(scheme.onSurface, 0.04F * this.hover.value()));
      }

      if (this.focus.value() > 0.01F) {
         ui.outline(this.x, this.y, this.w, 26.0F, 13.0F, 1.5F, Material.withAlpha(scheme.primary, this.focus.value()));
      }

      ui.icon("\ue8b6", this.x + 15.0F, centerY, 16.0F, scheme.onSurfaceVariant);
      float textStart = this.x + 28.0F;
      float clearSpace = this.text.isEmpty() ? 6.0F : 24.0F;
      float maxText = this.w - 28.0F - clearSpace;
      if (this.text.isEmpty() && !this.focused) {
         ui.text(
            Typeface.BODY_MEDIUM, UiLanguage.isChinese() ? "搜索模块" : "Search modules", textStart, centerY, Material.withAlpha(scheme.onSurfaceVariant, 0.7F), 0
         );
      } else {
         String visible = ui.truncate(Typeface.BODY_MEDIUM, this.text.isEmpty() ? "" : this.text, maxText);
         ui.text(Typeface.BODY_MEDIUM, visible, textStart, centerY, scheme.onSurface, 0);
         if (this.focused && (System.currentTimeMillis() - this.caretStamp) / 500L % 2L == 0L) {
            float caretX = textStart + Typeface.BODY_MEDIUM.width(visible) + 1.0F;
            ui.rect(caretX, centerY - 7.0F, 1.0F, 14.0F, scheme.primary);
         }
      }

      if (!this.text.isEmpty()) {
         boolean overClear = mouseX >= this.x + this.w - 26.0F && mouseX < this.x + this.w - 4.0F && mouseY >= this.y + 2.0F && mouseY < this.y + 26.0F - 2.0F;
         if (overClear) {
            ui.circle(this.x + this.w - 15.0F, centerY, 11.0F, Material.withAlpha(scheme.onSurface, 0.08F));
         }

         ui.icon("\ue5cd", this.x + this.w - 15.0F, centerY, 16.0F, scheme.onSurfaceVariant);
      }
   }

   public boolean click(float mouseX, float mouseY, int button) {
      if (button == 0 && this.contains(mouseX, mouseY)) {
         if (!this.text.isEmpty() && mouseX >= this.x + this.w - 26.0F) {
            this.clear();
            this.focus(true);
            return true;
         } else {
            this.focus(true);
            return true;
         }
      } else {
         return false;
      }
   }

   public boolean key(char typed, int key) {
      if (!this.focused) {
         return false;
      }

      this.caretStamp = System.currentTimeMillis();
      if (key == 1) {
         if (!this.text.isEmpty()) {
            this.clear();
         } else {
            this.focus(false);
         }

         return true;
      } else if (key == 14) {
         if (!this.text.isEmpty()) {
            this.text = this.text.substring(0, this.text.length() - 1);
         }

         return true;
      } else if (key == 47 && GuiScreen.func_146271_m()) {
         String clipboard = GuiScreen.func_146277_j();
         if (clipboard == null) {
            return true;
         }

         StringBuilder builder = new StringBuilder();

         for (int i = 0; i < clipboard.length() && builder.length() < 48; i++) {
            char c = clipboard.charAt(i);
            if (c >= ' ' && c != 127) {
               builder.append(c);
            }
         }

         if (builder.length() > 0) {
            this.text = (this.text + builder).length() > 48 ? (this.text + builder).substring(0, 48) : this.text + builder;
         }

         return true;
      } else if (typed >= ' ' && typed != 127 && this.text.length() < 48) {
         this.text = this.text + typed;
         return true;
      } else {
         return false;
      }
   }
}
