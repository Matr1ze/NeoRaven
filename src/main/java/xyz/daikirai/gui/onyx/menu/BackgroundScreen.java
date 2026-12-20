package xyz.daikirai.gui.onyx.menu;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import java.util.function.IntConsumer;
import java.util.function.IntFunction;
import java.util.function.IntSupplier;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.util.ResourceLocation;
import xyz.daikirai.client.UiLanguage;
import xyz.daikirai.gui.ColorEditor;
import xyz.daikirai.gui.onyx.Widgets;
import xyz.daikirai.gui.onyx.hud.AndroidClock;
import xyz.daikirai.gui.onyx.material.Material;
import xyz.daikirai.gui.onyx.material.Scheme;
import xyz.daikirai.gui.onyx.render.Typeface;
import xyz.daikirai.module.setting.ColorSetting;

final class BackgroundScreen extends MenuScreen {
   private static final float PANEL_HEIGHT = 442.0F;
   private static final float LEFT = 22.0F;
   private static final float WIDTH = 516.0F;
   private static final float PREVIEW_Y = 52.0F;
   private static final float PREVIEW_H = 150.0F;
   private static final float ROWS_Y = 216.0F;
   private static final float ROW_H = 36.0F;
   private static final float ROW_GAP = 6.0F;
   private static final float MENU_W = 208.0F;
   private static final float MENU_X = 330.0F;
   private static final float DOCK_Y = rowY(1);
   private static final float DARK_Y = rowY(2);
   private static final String[] BLUR_OPTIONS = new String[]{"Off", "Mica", "Frosted glass"};
   private static final String[] CLOCK_OPTIONS = new String[]{"Digital", "Analog"};
   private final ColorSetting dockColor = new ColorSetting("Dock colour", -1);
   private final List<MenuBackground.Style> backgrounds = Arrays.asList(MenuBackground.styles());
   private final BackgroundScreen.Dropdown wallpaper = new BackgroundScreen.Dropdown(
      "Background image",
      rowY(0),
      this.backgrounds.size(),
      index -> MenuBackground.label(this.backgrounds.get(index)),
      () -> this.backgrounds.indexOf(MenuBackground.current()),
      index -> MenuBackground.select(this.backgrounds.get(index))
   );
   private final BackgroundScreen.Dropdown blur = new BackgroundScreen.Dropdown(
      "Background blur", rowY(3), BLUR_OPTIONS.length, index -> BLUR_OPTIONS[index], MenuTheme::blurMode, MenuTheme::setBlurMode
   );
   private final BackgroundScreen.Dropdown clock = new BackgroundScreen.Dropdown(
      "Clock face", rowY(4), CLOCK_OPTIONS.length, index -> CLOCK_OPTIONS[index], MenuTheme::clockStyle, MenuTheme::setClockStyle
   );
   private final BackgroundScreen.Dropdown[] dropdowns = new BackgroundScreen.Dropdown[]{this.wallpaper, this.blur, this.clock};
   private BackgroundScreen.Dropdown openDropdown;

   BackgroundScreen(GuiScreen parent) {
      super(parent, 560.0F, 442.0F);
      this.dockColor.setAppearance(MenuTheme.dockColor() == 0 ? -1 : MenuTheme.dockColor(), MenuTheme.dockFollows());
   }

   private static float rowY(int index) {
      return 216.0F + index * 42.0F;
   }

   private static boolean rowHit(float y, float mx, float my) {
      return mx >= 22.0F && mx < 538.0F && my >= y && my < y + 36.0F;
   }

   @Override
   void drawContent(Scheme s) {
      this.title("Menu background");
      int wanted = this.dockColor.followsTheme() ? 0 : this.dockColor.color();
      if (wanted != MenuTheme.dockColor() || this.dockColor.followsTheme() != MenuTheme.dockFollows()) {
         MenuTheme.setDock(this.dockColor.color(), this.dockColor.followsTheme());
      }

      MenuBackground.Style current = MenuBackground.current();
      this.ui.scissorPush(22.0F, 52.0F, 516.0F, 150.0F);
      MenuBackground.drawInto(this.ui, this.previewStyle(), 22.0F, 52.0F, 516.0F, 150.0F, false, System.currentTimeMillis());
      this.ui.scissorPop();
      this.ui.outline(22.0F, 52.0F, 516.0F, 150.0F, 18.0F, 1.0F, s.outlineVariant);
      this.drawDropdown(s, this.wallpaper, MenuBackground.label(current));
      this.drawDock(s);
      this.drawDarkMode(s);
      this.drawDropdown(s, this.blur, this.blur.optionLabel.apply(MenuTheme.blurMode()));
      if (!current.wallpaper()) {
         this.caption(s, this.blur.y, "Only affects wallpapers");
      }

      this.drawDropdown(s, this.clock, this.clock.optionLabel.apply(MenuTheme.clockStyle()));
      this.drawClockGlyph(s, 422.0F, this.clock.y + 18.0F, 11.0F, MenuTheme.clockStyle() == 1);
   }

   private MenuBackground.Style previewStyle() {
      int hovered = this.openDropdown == this.wallpaper ? this.wallpaper.optionAt(this.mx, this.my) : -1;
      return hovered >= 0 ? this.backgrounds.get(hovered) : MenuBackground.current();
   }

   @Override
   void drawOverlay(Scheme s) {
      if (this.openDropdown != null) {
         BackgroundScreen.Dropdown dropdown = this.openDropdown;
         String[] options = new String[dropdown.count];

         for (int i = 0; i < options.length; i++) {
            options[i] = dropdown.optionLabel.apply(i);
         }

         Widgets.menu(this.ui, s, 330.0F, dropdown.popupY(), 208.0F, options, dropdown.selected.getAsInt(), dropdown.optionAt(this.mx, this.my), 1.0F);
      }
   }

   private void drawRow(Scheme s, float y, String label) {
      boolean hovered = rowHit(y, this.mx, this.my) && (this.openDropdown == null || !this.openDropdown.popupHit(this.mx, this.my));
      this.ui.rounded(22.0F, y, 516.0F, 36.0F, 14.0F, Material.mix(s.surfaceContainerHighest, s.onSurface, hovered ? 0.08F : 0.0F));
      this.ui.text(Typeface.BODY_MEDIUM, UiLanguage.text(label), 40.0F, y + 18.0F, s.onSurface, 0);
   }

   private void drawDropdown(Scheme s, BackgroundScreen.Dropdown dropdown, String summary) {
      this.drawRow(s, dropdown.y, dropdown.label);
      float centerY = dropdown.y + 18.0F;
      this.ui.text(Typeface.BODY_MEDIUM, UiLanguage.text(summary), 494.0F, centerY, s.primary, 2);
      this.ui.icon("\ue5cf", 516.0F, centerY, 16.0F, this.openDropdown == dropdown ? s.primary : s.onSurfaceVariant);
   }

   private void drawDock(Scheme s) {
      this.drawRow(s, DOCK_Y, "Dock colour");
      this.caption(s, DOCK_Y, this.dockColor.followsTheme() ? "Follows the wallpaper" : "Custom colour");
      float centerY = DOCK_Y + 18.0F;
      int swatch = this.dockColor.followsTheme() ? AndroidWallpaper.dock() : this.dockColor.color();
      this.ui.rounded(462.0F, centerY - 11.0F, 40.0F, 22.0F, 11.0F, swatch);
      this.ui.outline(462.0F, centerY - 11.0F, 40.0F, 22.0F, 11.0F, 1.0F, s.outlineVariant);
      this.ui.icon("\ue40a", 516.0F, centerY, 16.0F, s.outlineVariant);
   }

   private void drawDarkMode(Scheme s) {
      this.drawRow(s, DARK_Y, "Dark mode");
      this.caption(s, DARK_Y, "Shared across client screens and HUDs");
      float trackX = 478.0F;
      Widgets.toggle(this.ui, s, trackX, DARK_Y + 7.0F, MenuTheme.dark() ? 1.0F : 0.0F, rowHit(DARK_Y, this.mx, this.my) && this.openDropdown == null, false);
   }

   private void caption(Scheme s, float y, String caption) {
      this.ui.text(Typeface.CAPTION, UiLanguage.text(caption), 172.0F, y + 18.0F, s.onSurfaceVariant, 0);
   }

   private void drawClockGlyph(Scheme s, float cx, float cy, float radius, boolean analog) {
      if (analog) {
         AndroidClock.glyph(this.ui, cx, cy, radius, s);
      } else {
         this.ui.rounded(cx - radius * 0.72F, cy - radius * 0.6F, radius * 0.46F, radius * 1.1F, radius * 0.16F, s.onSurface);
         this.ui.rounded(cx - radius * 0.1F, cy - radius * 0.6F, radius * 0.46F, radius * 1.1F, radius * 0.16F, s.onSurface);
         this.ui.circle(cx + radius * 0.56F, cy - radius * 0.28F, radius * 0.12F, s.onSurface);
         this.ui.circle(cx + radius * 0.56F, cy + radius * 0.32F, radius * 0.12F, s.onSurface);
      }
   }

   @Override
   boolean clickContent(float x, float y) {
      if (this.openDropdown != null) {
         BackgroundScreen.Dropdown dropdown = this.openDropdown;
         this.openDropdown = null;
         if (dropdown.popupHit(x, y)) {
            int option = dropdown.optionAt(x, y);
            if (option >= 0) {
               dropdown.select.accept(option);
               this.click();
            }

            return true;
         }

         if (rowHit(dropdown.y, x, y)) {
            this.click();
            return true;
         }
      }

      for (BackgroundScreen.Dropdown dropdown : this.dropdowns) {
         if (rowHit(dropdown.y, x, y)) {
            this.openDropdown = dropdown;
            this.click();
            return true;
         }
      }

      if (rowHit(DOCK_Y, x, y)) {
         this.click();
         this.field_146297_k.func_147108_a(new ColorEditor(this, this.dockColor));
         return true;
      } else if (rowHit(DARK_Y, x, y)) {
         this.click();
         MenuTheme.toggle();
         return true;
      } else {
         return false;
      }
   }

   @Override
   protected void func_73869_a(char c, int key) throws IOException {
      if (key == 1 && this.openDropdown != null) {
         this.openDropdown = null;
      } else {
         super.func_73869_a(c, key);
      }
   }

   private void click() {
      this.field_146297_k.func_147118_V().func_147682_a(PositionedSoundRecord.func_147674_a(new ResourceLocation("gui.button.press"), 1.0F));
   }

   private static final class Dropdown {
      final String label;
      final float y;
      final int count;
      final IntFunction<String> optionLabel;
      final IntSupplier selected;
      final IntConsumer select;

      Dropdown(String label, float y, int count, IntFunction<String> optionLabel, IntSupplier selected, IntConsumer select) {
         this.label = label;
         this.y = y;
         this.count = count;
         this.optionLabel = optionLabel;
         this.selected = selected;
         this.select = select;
      }

      float popupY() {
         float below = this.y + 36.0F + 4.0F;
         float height = Widgets.menuFullHeight(this.count);
         return below + height <= 430.0F ? below : this.y - height - 4.0F;
      }

      boolean popupHit(float x, float y) {
         float top = this.popupY();
         return x >= 330.0F && x < 538.0F && y >= top && y < top + Widgets.menuFullHeight(this.count);
      }

      int optionAt(float x, float y) {
         return this.popupHit(x, y) ? Widgets.menuOptionAt(y - this.popupY(), this.count) : -1;
      }
   }
}
