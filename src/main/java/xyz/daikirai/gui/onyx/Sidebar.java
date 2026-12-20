package xyz.daikirai.gui.onyx;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import xyz.daikirai.client.UiLanguage;
import xyz.daikirai.gui.onyx.material.Material;
import xyz.daikirai.gui.onyx.material.Scheme;
import xyz.daikirai.gui.onyx.render.Anim;
import xyz.daikirai.gui.onyx.render.Ease;
import xyz.daikirai.gui.onyx.render.Typeface;
import xyz.daikirai.gui.onyx.render.UI;
import xyz.daikirai.module.Category;

public final class Sidebar {
   public static final float WIDTH = 62.0F;
   private static final float ITEM_HEIGHT = 50.0F;
   private static final float PILL_WIDTH = 46.0F;
   private static final float PILL_HEIGHT = 26.0F;
   private static final float BOTTOM_ITEM_HEIGHT = 50.0F;
   private final List<Category> categories = new ArrayList<>();
   private final Map<Category, Sidebar.Item> items = new HashMap<>();
   private final Anim pillY = new Anim(0.0F);
   private final Anim scroll = new Anim(0.0F);
   private float x;
   private float y;
   private float w;
   private float h;
   private float scrollTarget;
   private int selectedIndex;
   private Category selected;
   private boolean themeSelected;
   private final Sidebar.Item themeHover = new Sidebar.Item();

   public Sidebar(List<Category> categories, Category selected) {
      this.categories.addAll(categories);

      for (Category category : categories) {
         this.items.put(category, new Sidebar.Item());
      }

      this.selected = selected;
      this.selectedIndex = Math.max(0, categories.indexOf(selected));
      this.pillY.set(this.indexY(this.selectedIndex));
   }

   public void bounds(float x, float y, float w, float h) {
      boolean firstLayout = this.h <= 0.0F && h > 0.0F;
      this.x = x;
      this.y = y;
      this.w = w;
      this.h = h;
      if (firstLayout) {
         this.ensureVisible(this.selectedIndex);
         this.scroll.set(this.scrollTarget);
      }
   }

   public Category selected() {
      return this.selected;
   }

   public boolean themeSelected() {
      return this.themeSelected;
   }

   public void select(Category category) {
      this.themeSelected = false;
      if (category != null && this.categories.contains(category) && category != this.selected) {
         this.selected = category;
         int index = this.categories.indexOf(category);
         this.selectedIndex = index;
         this.pillY.to(this.indexY(index), 300.0F, Ease.EMPHASIZED_DECELERATE);
         this.ensureVisible(index);
      }
   }

   public void selectTheme() {
      this.themeSelected = true;
   }

   private float indexY(int index) {
      return index * 50.0F;
   }

   private float railHeight() {
      return this.h - 50.0F;
   }

   private float clipHeight() {
      float rail = this.railHeight();
      float whole = (float)Math.floor(rail / 50.0F) * 50.0F;
      return whole >= 50.0F ? whole : rail;
   }

   private float maxScroll() {
      return Math.max(0.0F, this.categories.size() * 50.0F - this.clipHeight());
   }

   private void ensureVisible(int index) {
      float top = this.indexY(index);
      if (top < this.scrollTarget) {
         this.scrollTarget = top;
      } else if (top + 50.0F > this.scrollTarget + this.clipHeight()) {
         this.scrollTarget = top + 50.0F - this.clipHeight();
      }

      this.scrollTarget = Material.clamp(this.scrollTarget, 0.0F, this.maxScroll());
   }

   public void update(float delta, float mouseX, float mouseY, boolean interactive) {
      this.scroll.to(this.scrollTarget, 250.0F, Ease.DECELERATE);
      this.scroll.update(delta);
      this.pillY.update(delta);

      for (int i = 0; i < this.categories.size(); i++) {
         Category category = this.categories.get(i);
         Sidebar.Item item = this.items.get(category);
         float itemY = this.y + this.indexY(i) - this.scroll.value();
         boolean hovered = interactive
            && mouseX >= this.x
            && mouseX < this.x + this.w
            && mouseY >= Math.max(itemY, this.y)
            && mouseY < Math.min(itemY + 50.0F, this.y + this.clipHeight());
         item.update(delta, hovered);
      }

      this.themeHover.update(delta, interactive && this.isOverTheme(mouseX, mouseY));
   }

   private boolean isOverTheme(float mouseX, float mouseY) {
      float itemY = this.y + this.h - 50.0F;
      return mouseX >= this.x && mouseX < this.x + this.w && mouseY >= itemY && mouseY < itemY + 50.0F;
   }

   public void draw(UI ui, Scheme scheme, float mouseX, float mouseY) {
      ui.scissorPush(this.x - 10.0F, this.y, this.w + 20.0F, this.clipHeight());
      float pill = this.pillY.value() - this.scroll.value() + 2.0F;
      ui.rounded(
         this.x + (this.w - 46.0F) / 2.0F,
         this.y + pill,
         46.0F,
         26.0F,
         13.0F,
         this.themeSelected ? Material.withAlpha(scheme.secondaryContainer, 0.0F) : scheme.secondaryContainer
      );

      for (int i = 0; i < this.categories.size(); i++) {
         Category category = this.categories.get(i);
         Sidebar.Item item = this.items.get(category);
         float itemY = this.y + this.indexY(i) - this.scroll.value();
         if (!(itemY + 50.0F < this.y - 1.0F) && !(itemY > this.y + this.clipHeight() + 1.0F)) {
            boolean active = !this.themeSelected && category == this.selected;
            float centerX = this.x + this.w / 2.0F;
            float pillCenterY = itemY + 2.0F + 13.0F;
            if (item.hover.value() > 0.001F && !active) {
               ui.rounded(this.x + (this.w - 46.0F) / 2.0F, itemY + 2.0F, 46.0F, 26.0F, 13.0F, Material.withAlpha(scheme.onSurface, 0.08F * item.hover.value()));
            }

            int iconColor = active ? scheme.onSecondaryContainer : scheme.onSurfaceVariant;
            ui.icon(Icons.forCategory(category), centerX, pillCenterY, 16.0F, iconColor);
            ui.text(
               Typeface.LABEL, Icons.label(category), centerX, itemY + 36.0F, active ? scheme.onSurface : Material.withAlpha(scheme.onSurfaceVariant, 0.9F), 1
            );
         }
      }

      ui.scissorPop();
      float themeY = this.y + this.h - 50.0F;
      boolean active = this.themeSelected;
      if (active) {
         ui.rounded(this.x + (this.w - 46.0F) / 2.0F, themeY + 2.0F, 46.0F, 26.0F, 13.0F, scheme.secondaryContainer);
      } else if (this.themeHover.hover.value() > 0.001F) {
         ui.rounded(
            this.x + (this.w - 46.0F) / 2.0F, themeY + 2.0F, 46.0F, 26.0F, 13.0F, Material.withAlpha(scheme.onSurface, 0.08F * this.themeHover.hover.value())
         );
      }

      float centerX = this.x + this.w / 2.0F;
      interfacesIcon(ui, centerX, themeY + 2.0F + 13.0F, 16.0F, active ? scheme.onSecondaryContainer : scheme.onSurfaceVariant);
      ui.text(
         Typeface.LABEL,
         UiLanguage.text("Interfaces"),
         centerX,
         themeY + 36.0F,
         active ? scheme.onSurface : Material.withAlpha(scheme.onSurfaceVariant, 0.9F),
         1
      );
   }

   static void interfacesIcon(UI ui, float cx, float cy, float size, int color) {
      float u = size / 16.0F;
      ui.rounded(cx - 8.0F * u, cy - 7.0F * u, 5.0F * u, 14.0F * u, 1.6F * u, color);
      ui.rounded(cx - u, cy - 7.0F * u, 9.0F * u, 5.0F * u, 1.6F * u, color);
      ui.outline(cx - u, cy, 9.0F * u, 7.0F * u, 1.6F * u, 1.5F * u, color);
   }

   public boolean click(float mouseX, float mouseY, int button) {
      if (button == 0 && !(mouseX < this.x) && !(mouseX >= this.x + this.w)) {
         float themeY = this.y + this.h - 50.0F;
         if (mouseY >= themeY && mouseY < themeY + 50.0F) {
            this.selectTheme();
            return true;
         }

         if (!(mouseY < this.y) && !(mouseY >= this.y + this.clipHeight())) {
            int index = (int)((mouseY - this.y + this.scroll.value()) / 50.0F);
            if (index >= 0 && index < this.categories.size()) {
               this.select(this.categories.get(index));
               return true;
            } else {
               return false;
            }
         } else {
            return false;
         }
      } else {
         return false;
      }
   }

   public boolean wheel(float mouseX, float mouseY, double amount) {
      if (mouseX < this.x || mouseX >= this.x + this.w || mouseY < this.y || mouseY >= this.y + this.clipHeight()) {
         return false;
      }

      if (this.maxScroll() <= 0.0F) {
         return false;
      }

      this.scrollTarget = Material.clamp(this.scrollTarget - (float)amount * 32.0F, 0.0F, this.maxScroll());
      return true;
   }

   private static final class Item {
      final Anim hover = new Anim(0.0F);

      private Item() {
      }

      void update(float delta, boolean hovered) {
         this.hover.to(hovered ? 1.0F : 0.0F, 150.0F, Ease.DECELERATE);
         this.hover.update(delta);
      }
   }
}
