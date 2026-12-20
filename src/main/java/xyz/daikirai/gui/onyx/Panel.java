package xyz.daikirai.gui.onyx;

import java.util.ArrayList;
import java.util.List;
import xyz.daikirai.client.UiLanguage;
import xyz.daikirai.gui.VisualPreview;
import xyz.daikirai.gui.onyx.material.Material;
import xyz.daikirai.gui.onyx.material.Scheme;
import xyz.daikirai.gui.onyx.material.Theme;
import xyz.daikirai.gui.onyx.render.Anim;
import xyz.daikirai.gui.onyx.render.Blur;
import xyz.daikirai.gui.onyx.render.Ease;
import xyz.daikirai.gui.onyx.render.Typeface;
import xyz.daikirai.gui.onyx.render.UI;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.ClickGuiModule;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;

public final class Panel {
   public static final float WIDTH = 640.0F;
   public static final float HEIGHT = 420.0F;
   public static final float RADIUS = 22.0F;
   public static final String TITLE = "NeoRaven";
   private static final float HEADER = 42.0F;
   private static final float BODY_TOP = 47.0F;
   private static final float PADDING = 14.0F;
   private static final float BODY_HEIGHT = 359.0F;
   private static final float PREVIEW_WIDTH = 138.0F;
   private static final float PREVIEW_GAP = 12.0F;
   private final Sidebar sidebar;
   private final ModuleList list = new ModuleList();
   private final SearchField search = new SearchField();
   private final DetailPage detail = new DetailPage();
   private final Toasts toasts = new Toasts();
   private final Anim page = new Anim(0.0F);
   private final Anim backHover = new Anim(0.0F);
   private Category category;
   private float x;
   private float y;
   private float parentWidth;
   private float parentHeight;
   private float dragOffsetX;
   private float dragOffsetY;
   private boolean dragging;
   private String lastQuery = "";
   private Module current;
   private boolean themeOpen;
   private float lastMouseX;
   private float lastMouseY;
   private static Category lastCategory;
   private static float offsetX;
   private static float offsetY;

   public Panel() {
      List<Category> categories = new ArrayList<>();

      for (Category candidate : Category.values()) {
         for (Module module : ModuleManager.modules) {
            if (!module.isHidden() && !module.isProfile() && module.moduleCategory() == candidate) {
               categories.add(candidate);
               break;
            }
         }
      }

      this.category = lastCategory != null && categories.contains(lastCategory) ? lastCategory : Category.combat;
      if (!categories.contains(this.category) && !categories.isEmpty()) {
         this.category = categories.get(0);
      }

      lastCategory = this.category;
      this.sidebar = new Sidebar(categories, this.category);
      this.list.setContent(this.category, "");
   }

   public SearchField search() {
      return this.search;
   }

   public Toasts toasts() {
      return this.toasts;
   }

   public DetailPage detail() {
      return this.detail;
   }

   public boolean detailOpen() {
      return this.page.target() >= 0.5F;
   }

   public void layout(float parentWidth, float parentHeight) {
      this.parentWidth = parentWidth;
      this.parentHeight = parentHeight;
      if (!this.dragging) {
         this.x = Math.round(Material.clamp((parentWidth - 640.0F) / 2.0F + offsetX, -544.0F, parentWidth - 96.0F));
         this.y = Math.round(Material.clamp((parentHeight - 420.0F) / 2.0F + offsetY, 0.0F, parentHeight - 420.0F));
      }
   }

   public float x() {
      return this.x;
   }

   public float y() {
      return this.y;
   }

   public void frame(float delta, float mouseX, float mouseY) {
      this.lastMouseX = mouseX;
      this.lastMouseY = mouseY;
      this.page.update(delta);
      this.backHover.update(delta);
      boolean listPage = this.page.target() < 0.5F;
      this.search.bounds(this.searchX(), this.y + 8.0F, this.searchWidth());
      this.search.update(delta, mouseX, mouseY);
      this.sidebar.bounds(this.x + 14.0F, this.y + 47.0F, 62.0F, 359.0F);
      this.sidebar.update(delta, mouseX, mouseY, listPage);
      this.list.bounds(this.searchX(), this.y + 47.0F, this.x + 640.0F - 14.0F - this.searchX(), 359.0F);
      this.list.update(delta, mouseX, mouseY, listPage);
      float detailWidth = 612.0F;
      if (VisualPreview.supports(this.detail.module())) {
         detailWidth -= 150.0F;
      }

      this.detail.bounds(this.x + 14.0F, this.y + 47.0F, detailWidth, 359.0F);
      this.detail.update(delta, mouseX, mouseY, !listPage);
      this.toasts.update(delta);
      String query = this.search.text();
      if (!query.equals(this.lastQuery)) {
         this.lastQuery = query;
         this.list.setContent(query.isEmpty() ? this.category : null, query);
      }

      if (listPage) {
         this.backHover.to(0.0F, 150.0F, Ease.DECELERATE);
      } else {
         boolean hovered = this.overBack(mouseX, mouseY);
         this.backHover.to(hovered ? 1.0F : 0.0F, 150.0F, Ease.DECELERATE);
      }
   }

   private float titleX() {
      return this.x + 14.0F + 6.0F;
   }

   private float titleEnd() {
      return this.titleX() + Typeface.HEADLINE.width("NeoRaven");
   }

   private float searchX() {
      return Math.max(this.x + 14.0F + 62.0F + 10.0F, this.titleEnd() + 12.0F);
   }

   private float searchWidth() {
      float right = this.x + 640.0F - 14.0F - 6.0F - this.rightLabelWidth() - 12.0F;
      return Math.max(80.0F, right - this.searchX());
   }

   private float rightLabelWidth() {
      return Typeface.LABEL.width(Icons.label(this.category));
   }

   private String currentCategoryLabel() {
      if (this.themeOpen) {
         return UiLanguage.text("Click GUI");
      } else {
         return this.current == null ? "" : Icons.label(this.current.moduleCategory());
      }
   }

   public void draw(UI ui) {
      Scheme scheme = Theme.scheme();
      ui.shadow(this.x, this.y, 640.0F, 420.0F, 22.0F, 3);
      ui.rounded(this.x, this.y, 640.0F, 420.0F, 22.0F, scheme.surfaceContainer);
      if (Theme.frost() && Blur.ready()) {
         ui.frost(this.x, this.y, 640.0F, 420.0F, 22.0F, scheme.surfaceContainer);
      } else {
         ui.rounded(this.x, this.y, 640.0F, 420.0F, 22.0F, Material.withAlpha(scheme.surfaceContainer, Theme.frost() ? 0.92F : 0.97F));
      }

      this.drawContents(ui);
   }

   public void drawContents(UI ui) {
      Scheme scheme = Theme.scheme();
      float fade = this.page.value();
      this.drawHeader(ui, scheme);
      ui.rect(this.x + 14.0F, this.y + 42.0F, 612.0F, 0.5F, scheme.outlineVariant);
      ui.scissorPush(this.x + 14.0F, this.y + 47.0F, 612.0F, 359.0F);
      if (fade < 0.999F) {
         ui.alphaPush(1.0F - fade);
         ui.push();
         ui.translate(-36.0F * fade, 0.0F);
         this.sidebar.draw(ui, scheme, this.lastMouseX, this.lastMouseY);
         ui.scissorPush(this.searchX(), this.y + 47.0F, this.x + 640.0F - 14.0F - this.searchX(), 359.0F);
         this.list.draw(ui, scheme, this.lastMouseX, this.lastMouseY);
         ui.scissorPop();
         ui.pop();
         ui.alphaPop();
      }

      if (fade > 0.001F) {
         ui.alphaPush(fade);
         ui.push();
         ui.translate(36.0F * (1.0F - fade), 0.0F);
         this.detail.draw(ui, scheme, this.lastMouseX, this.lastMouseY);
         ui.pop();
         ui.alphaPop();
      }

      ui.scissorPop();
      this.toasts.draw(ui, scheme, this.x + 320.0F, this.y + 420.0F);
   }

   void drawPreview(UI ui, Scheme scheme, VisualPreview preview, float delta) {
      Module module = this.detailOpen() ? this.detail.module() : null;
      if (!VisualPreview.supports(module)) {
         preview.close();
      } else {
         float left = this.x + 640.0F - 14.0F - 138.0F;
         ui.alphaPush(this.page.value());

         try {
            preview.drawCard(ui, scheme, module, left, this.y + 47.0F + 5.0F, 138.0F, 194.0F, delta);
         } finally {
            ui.alphaPop();
         }
      }
   }

   private void drawHeader(UI ui, Scheme scheme) {
      boolean listPage = this.page.target() < 0.5F;
      if (listPage) {
         ui.text(Typeface.HEADLINE, "NeoRaven", this.titleX(), this.y + 21.0F, scheme.onSurface, 0);
         String label;
         if (!this.search.text().isEmpty()) {
            int results = this.list.size();
            label = UiLanguage.format(results == 1 ? "%d result" : "%d results", results);
         } else {
            label = Icons.label(this.category);
         }

         ui.text(Typeface.LABEL, label, this.x + 640.0F - 14.0F - 6.0F, this.y + 21.0F, Material.withAlpha(scheme.onSurfaceVariant, 0.9F), 2);
         this.search.draw(ui, scheme, this.lastMouseX, this.lastMouseY);
      } else {
         float chipX = this.x + 14.0F;
         float chipY = this.y + 8.0F;
         ui.rounded(chipX, chipY, 26.0F, 26.0F, 8.0F, Material.mix(scheme.surfaceContainerHigh, scheme.secondaryContainer, this.backHover.value()));
         ui.icon("\ue5c4", chipX + 13.0F, this.y + 21.0F, 15.0F, scheme.onSurface);
         String title = !this.themeOpen && this.current != null ? Text.strip(UiLanguage.moduleName(this.current)) : UiLanguage.text("Interfaces");
         ui.text(Typeface.HEADLINE, ui.truncate(Typeface.HEADLINE, title, 340.0F), chipX + 26.0F + 8.0F, this.y + 21.0F, scheme.onSurface, 0);
         String label = this.currentCategoryLabel();
         float right = this.x + 640.0F - 14.0F;
         float badgeWidth = Typeface.LABEL.width(label) + 32.0F;
         ui.rounded(right - badgeWidth, this.y + 10.0F, badgeWidth, 22.0F, 8.0F, scheme.surfaceContainerHigh);
         if (!this.themeOpen && this.current != null) {
            ui.icon(Icons.forCategory(this.current.moduleCategory()), right - badgeWidth + 13.0F, this.y + 21.0F, 13.0F, scheme.primary);
         } else {
            Sidebar.interfacesIcon(ui, right - badgeWidth + 13.0F, this.y + 21.0F, 13.0F, scheme.primary);
         }

         ui.text(Typeface.LABEL, label, right - 9.0F, this.y + 21.0F, scheme.onSurfaceVariant, 2);
      }
   }

   private boolean overBack(float mouseX, float mouseY) {
      return mouseX >= this.x + 14.0F && mouseX < this.x + 14.0F + 26.0F && Math.abs(mouseY - (this.y + 21.0F)) < 13.0F;
   }

   public boolean mouseClicked(float mouseX, float mouseY, int button) {
      boolean listPage = this.page.target() < 0.5F;
      if (button == 0 && !listPage && this.overBack(mouseX, mouseY)) {
         this.back();
         return true;
      }

      if (listPage) {
         if (this.search.click(mouseX, mouseY, button)) {
            return true;
         }

         if (this.sidebar.click(mouseX, mouseY, button)) {
            if (this.sidebar.themeSelected()) {
               this.openTheme();
            } else {
               this.themeOpen = false;
               this.category = this.sidebar.selected();
               lastCategory = this.category;
               this.search.focus(false);
               this.list.setContent(this.category, "");
               this.search.clear();
               this.lastQuery = "";
            }

            return true;
         }

         if (this.list.click(mouseX, mouseY, button, this::openDetail)) {
            return true;
         }
      } else if (this.detail.click(mouseX, mouseY, button)) {
         return true;
      }

      if (button == 0 && listPage && mouseX >= this.x && mouseX < this.x + 640.0F && mouseY >= this.y && mouseY < this.y + 42.0F) {
         this.dragging = true;
         this.dragOffsetX = mouseX - this.x;
         this.dragOffsetY = mouseY - this.y;
         return true;
      } else {
         return false;
      }
   }

   public void mouseDragged(float mouseX, float mouseY, int button) {
      if (this.drawingDetail()) {
         this.detail.drag(mouseX, mouseY, button);
      } else {
         if (this.dragging && button == 0) {
            this.x = Math.round(Material.clamp(mouseX - this.dragOffsetX, -544.0F, this.parentWidth - 96.0F));
            this.y = Math.round(Material.clamp(mouseY - this.dragOffsetY, 0.0F, this.parentHeight - 420.0F));
            offsetX = this.x - (this.parentWidth - 640.0F) / 2.0F;
            offsetY = this.y - (this.parentHeight - 420.0F) / 2.0F;
         }
      }
   }

   private boolean drawingDetail() {
      return this.page.target() >= 0.5F;
   }

   public void mouseReleased(int button) {
      this.dragging = false;
      this.list.release();
      this.detail.release();
   }

   public boolean wheel(float mouseX, float mouseY, double amount) {
      if (this.drawingDetail()) {
         return this.detail.wheel(mouseX, mouseY, amount);
      } else {
         return this.sidebar.wheel(mouseX, mouseY, amount) ? true : this.list.wheel(mouseX, mouseY, amount);
      }
   }

   public boolean key(char typed, int key) {
      if (this.drawingDetail() && this.detail.key(typed, key)) {
         return true;
      }

      if (this.search.focused() && this.search.key(typed, key)) {
         return true;
      }

      if (key == 1) {
         if (this.drawingDetail()) {
            this.back();
            return true;
         } else {
            return false;
         }
      } else {
         if (!this.drawingDetail()) {
            if (key == 200) {
               this.list.moveSelection(-1);
               return true;
            }

            if (key == 208) {
               this.list.moveSelection(1);
               return true;
            }

            if (key == 28) {
               Module selected = this.list.openSelected();
               if (selected != null) {
                  this.openDetail(selected);
               }

               return true;
            }

            if (key == 57) {
               Module selected = this.list.openSelected();
               if (selected != null) {
                  selected.toggle();
                  this.toasts.show(Text.strip(selected.getName()) + (selected.isEnabled() ? " on" : " off"));
               }

               return true;
            }
         }

         return false;
      }
   }

   public void openDetail(Module module) {
      if (module != null) {
         this.current = module;
         this.themeOpen = false;
         this.search.focus(false);
         this.detail.open(module);
         this.page.to(1.0F, 300.0F, Ease.EMPHASIZED_DECELERATE);
      }
   }

   public void openTheme() {
      this.current = ClickGuiModule.instance;
      if (this.current != null) {
         this.themeOpen = true;
         this.search.focus(false);
         this.detail.open(ClickGuiModule.instance);
         this.page.to(1.0F, 300.0F, Ease.EMPHASIZED_DECELERATE);
      }
   }

   public void back() {
      this.detail.cancelInput();
      this.page.to(0.0F, 300.0F, Ease.EMPHASIZED_DECELERATE);
      this.themeOpen = false;
      this.list.focus(true);
   }

   public void recenter() {
      offsetX = 0.0F;
      offsetY = 0.0F;
      if (this.parentWidth > 0.0F && this.parentHeight > 0.0F) {
         this.x = Math.round(Material.clamp((this.parentWidth - 640.0F) / 2.0F, -544.0F, this.parentWidth - 96.0F));
         this.y = Math.round(Material.clamp((this.parentHeight - 420.0F) / 2.0F, 0.0F, this.parentHeight - 420.0F));
      }
   }

   public static void resetOffset() {
      offsetX = 0.0F;
      offsetY = 0.0F;
      if (OnyxClickGui.instance != null) {
         OnyxClickGui.instance.panel().recenter();
      }
   }

   public void toast(String message) {
      this.toasts.show(message);
   }

   public void toastError(String message) {
      this.toasts.error(message);
   }
}
