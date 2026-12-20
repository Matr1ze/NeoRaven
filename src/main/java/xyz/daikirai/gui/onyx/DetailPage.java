package xyz.daikirai.gui.onyx;

import java.text.BreakIterator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import org.lwjgl.input.Keyboard;
import xyz.daikirai.client.Sounds;
import xyz.daikirai.client.UiLanguage;
import xyz.daikirai.gui.onyx.material.Material;
import xyz.daikirai.gui.onyx.material.Scheme;
import xyz.daikirai.gui.onyx.render.Anim;
import xyz.daikirai.gui.onyx.render.Ease;
import xyz.daikirai.gui.onyx.render.Typeface;
import xyz.daikirai.gui.onyx.render.UI;
import xyz.daikirai.module.ClickGuiModule;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.ColorSetting;
import xyz.daikirai.module.setting.DescriptionSetting;
import xyz.daikirai.module.setting.Setting;
import xyz.daikirai.module.setting.SliderSetting;

public final class DetailPage {
   private static final float COLUMN_WIDTH = 492.0F;
   private static final float INSET = 14.0F;
   private static final float RAIL_INSET = 4.0F;
   private static final Typeface.Style LABEL = Typeface.custom(9.0F, 11.0F, 15.0F, false);
   private static final Typeface.Style HELP = Typeface.custom(9.0F, 10.0F, 13.0F, false);
   private static final Typeface.Style VALUE = Typeface.LABEL_TIGHT;
   private final List<DetailPage.Row> rows = new ArrayList<>();
   private final List<Setting> builtFrom = new ArrayList<>();
   private UiLanguage.Language builtLanguage;
   private final List<Setting> visible = new ArrayList<>();
   private final Anim scroll = new Anim(0.0F);
   private Module module;
   private float x;
   private float y;
   private float w;
   private float h;
   private float contentHeight;
   private float scrollTarget;
   private boolean binding;
   private DetailPage.Row activeRow;
   private DetailPage.ModeRow popup;
   private boolean popupOpen;
   private final Anim popupTop = new Anim(0.0F);
   private final Anim popupBottom = new Anim(0.0F);
   private float popupScroll;
   private float popupExitY;

   public Module module() {
      return this.module;
   }

   public void bounds(float x, float y, float w, float h) {
      this.x = x;
      this.y = y;
      this.w = w;
      this.h = h;
   }

   public void open(Module module) {
      this.cancelInput();
      this.module = module;
      this.builtFrom.clear();
      this.rows.clear();
      this.scrollTarget = 0.0F;
      this.scroll.set(0.0F);
      if (module != null) {
         this.rebuild(this.visibleSettings());
      }
   }

   public void cancelInput() {
      this.release();
      this.binding = false;
      this.popupOpen = false;
      this.popup = null;
   }

   private void showPopup(DetailPage.ModeRow row) {
      if (this.popup != row) {
         this.popup = row;
         this.popupTop.set(0.0F);
         this.popupBottom.set(0.0F);
         this.popupScroll = Material.clamp((int)row.slider.getInput() * 32 - row.menuHeight() / 2.0F, 0.0F, row.menuMaxScroll());
      }

      this.popupOpen = true;
      this.popupTop.to(0.0F, 180.0F, Ease.STANDARD);
      this.popupBottom.to(1.0F, 220.0F, Ease.EMPHASIZED_DECELERATE);
   }

   private void hidePopup() {
      if (this.popupOpen) {
         this.popupExitY = this.popup.menuY();
         this.popupOpen = false;
         this.popupBottom.set(this.popupBottom.value());
         this.popupTop.to(this.popupBottom.value(), 180.0F, Ease.STANDARD);
      }
   }

   private List<Setting> visibleSettings() {
      this.visible.clear();

      for (Setting setting : this.module.getSettings()) {
         if (setting.isVisibleInOnyx()) {
            this.visible.add(setting);
         }
      }

      return this.visible;
   }

   private void rebuild(List<Setting> settings) {
      this.release();
      this.hidePopup();
      this.builtFrom.clear();
      this.builtFrom.addAll(settings);
      this.builtLanguage = UiLanguage.current();
      this.rows.clear();
      String help = UiLanguage.moduleHelp(this.module);
      if (!help.isEmpty()) {
         this.rows.add(new DetailPage.DescriptionRow(new DescriptionSetting(help)));
      }

      if (this.module.canBeBound()) {
         this.rows.add(new DetailPage.BindRow());
      }

      String group = null;

      for (int i = 0; i < settings.size(); i++) {
         Setting setting = settings.get(i);
         String nextGroup = setting.onyxGroup();
         if (!isToggle(setting)
            && nextGroup != null
            && !nextGroup.equals(group)
            && nextGroup.equals(setting.getName())
            && (i + 1 == settings.size() || !nextGroup.equals(settings.get(i + 1).onyxGroup()))) {
            nextGroup = null;
         }

         if (nextGroup != null && !nextGroup.equals(group)) {
            if (isToggle(setting) && nextGroup.equals(setting.getName())) {
               this.rows.add(new DetailPage.ToggleRow((ButtonSetting)setting, true));
               group = nextGroup;
               continue;
            }

            this.rows.add(new DetailPage.SectionRow(nextGroup));
         }

         group = nextGroup;
         DetailPage.Row row;
         if (isChip(setting)) {
            List<ButtonSetting> buttons = new ArrayList<>();
            buttons.add((ButtonSetting)setting);

            while (i + 1 < settings.size() && isChip(settings.get(i + 1)) && Objects.equals(group, settings.get(i + 1).onyxGroup())) {
               buttons.add((ButtonSetting)settings.get(++i));
            }

            row = new DetailPage.ChipRow(buttons);
         } else if (setting instanceof SliderSetting) {
            SliderSetting slider = (SliderSetting)setting;
            row = slider.isMode() ? new DetailPage.ModeRow(slider) : new DetailPage.SliderRow(slider);
         } else if (isToggle(setting)) {
            row = new DetailPage.ToggleRow((ButtonSetting)setting, false);
         } else if (setting instanceof ButtonSetting) {
            row = new DetailPage.ActionRow((ButtonSetting)setting);
         } else {
            if (!(setting instanceof DescriptionSetting)) {
               continue;
            }

            row = new DetailPage.DescriptionRow((DescriptionSetting)setting);
         }

         row.nested = group != null;
         this.rows.add(row);
      }
   }

   private static boolean isToggle(Setting setting) {
      return setting instanceof ButtonSetting && !((ButtonSetting)setting).isMethodButton();
   }

   private static boolean isChip(Setting setting) {
      return setting.onyxControl() == Setting.OnyxControl.CHIP && isToggle(setting);
   }

   public void update(float delta, float mouseX, float mouseY, boolean interactive) {
      if (this.module != null) {
         if (interactive) {
            List<Setting> settings = this.visibleSettings();
            if (!this.builtFrom.equals(settings) || this.builtLanguage != UiLanguage.current()) {
               this.rebuild(settings);
            }
         }

         float columnWidth = Math.min(492.0F, this.w - 12.0F);
         float columnX = this.x + (this.w - columnWidth) / 2.0F;
         float top = this.y - this.scroll.value();
         float rowY = top;

         for (DetailPage.Row row : this.rows) {
            float inset = row.nested ? 14.0F : 0.0F;
            row.layout(columnX + inset, rowY, columnWidth - inset);
            rowY += row.height;
         }

         this.contentHeight = rowY - top;
         this.scrollTarget = Material.clamp(this.scrollTarget, 0.0F, this.maxScroll());
         float previousScroll = this.scroll.value();
         if (previousScroll > this.maxScroll()) {
            this.scroll.set(this.maxScroll());
         }

         this.scroll.to(this.scrollTarget, 220.0F, Ease.DECELERATE);
         this.scroll.update(delta);
         boolean pointer = interactive && inside(this.x, this.y, this.w, this.h, mouseX, mouseY);

         for (DetailPage.Row row : this.rows) {
            row.y = row.y + (previousScroll - this.scroll.value());
            row.update(delta, pointer && !this.popupOpen && row.contains(mouseX, mouseY));
         }

         if (this.popupOpen && (this.popup.y + this.popup.height <= this.y || this.popup.y >= this.y + this.h)) {
            this.hidePopup();
         }

         this.popupTop.update(delta);
         this.popupBottom.update(delta);
         if (!this.popupOpen && this.popupTop.isDone()) {
            this.popup = null;
         }
      }
   }

   public void draw(UI ui, Scheme scheme, float mouseX, float mouseY) {
      if (this.module != null) {
         ui.scissorPush(this.x, this.y, this.w, this.h);

         try {
            for (int i = 0; i < this.rows.size(); i++) {
               DetailPage.Row row = this.rows.get(i);
               if (!(row.y + row.height <= this.y) && !(row.y >= this.y + this.h)) {
                  if (row.nested) {
                     ui.rect(row.x - 14.0F + 4.0F, row.y, 1.0F, row.height, Material.withAlpha(scheme.primary, 0.28F));
                  }

                  row.draw(ui, scheme, mouseX, mouseY);
                  if (!row.section && i + 1 < this.rows.size()) {
                     ui.rect(row.x, row.y + row.height - 0.5F, row.w, 0.5F, Material.withAlpha(scheme.outlineVariant, 0.8F));
                  }
               }
            }

            if (this.builtFrom.isEmpty()) {
               ui.text(
                  Typeface.BODY, UiLanguage.text("This module has no settings"), this.x + this.w / 2.0F, this.y + this.h / 2.0F, scheme.onSurfaceVariant, 1
               );
            }

            if (this.maxScroll() > 0.5F) {
               float barHeight = Math.max(20.0F, this.h * this.h / this.contentHeight);
               float barY = this.y + (this.h - barHeight) * this.scroll.value() / this.maxScroll();
               ui.rounded(this.x + this.w - 4.0F, barY, 2.0F, barHeight, 1.0F, Material.withAlpha(scheme.onSurfaceVariant, 0.28F));
            }

            if (this.popup != null) {
               this.popup.drawMenu(ui, scheme, mouseX, mouseY);
            }
         } finally {
            ui.scissorPop();
         }
      }
   }

   public boolean click(float mouseX, float mouseY, int button) {
      if (this.module == null) {
         return false;
      }

      if (this.binding && button >= 0 && button < 16) {
         this.module.setBind(button - 100);
         this.binding = false;
         return true;
      }

      if (this.popupOpen) {
         if (button == 0 && this.popup.insideMenu(mouseX, mouseY) && !this.popup.insideReveal(mouseX, mouseY)) {
            return true;
         }

         int index = this.popup.menuIndexAt(mouseX, mouseY);
         this.hidePopup();
         if (button == 0 && index >= 0) {
            this.popup.select(index);
         }

         return true;
      } else if (this.popup != null && this.popup.insideReveal(mouseX, mouseY)) {
         if (button == 0 && this.rows.contains(this.popup) && this.popup.overTrigger(mouseX, mouseY)) {
            this.showPopup(this.popup);
         }

         return true;
      } else if (button == 0 && inside(this.x, this.y, this.w, this.h, mouseX, mouseY)) {
         for (DetailPage.Row row : this.rows) {
            if (row.contains(mouseX, mouseY) && row.click(mouseX, mouseY)) {
               this.activeRow = row;
               return true;
            }
         }

         return false;
      } else {
         return false;
      }
   }

   public void drag(float mouseX, float mouseY, int button) {
      if (this.activeRow != null && button == 0) {
         this.activeRow.drag(mouseX);
      }
   }

   public void release() {
      if (this.activeRow != null) {
         this.activeRow.release();
         this.activeRow = null;
      }
   }

   public boolean wheel(float mouseX, float mouseY, double amount) {
      if (!inside(this.x, this.y, this.w, this.h, mouseX, mouseY)) {
         return false;
      }

      if (this.popupOpen && this.popup.insideReveal(mouseX, mouseY)) {
         this.popupScroll = Material.clamp(this.popupScroll - (float)amount * 32.0F, 0.0F, this.popup.menuMaxScroll());
         return true;
      }

      if (this.maxScroll() <= 0.0F) {
         return false;
      }

      this.hidePopup();
      this.scrollTarget = Material.clamp(this.scrollTarget - (float)amount * 32.0F, 0.0F, this.maxScroll());
      return true;
   }

   public boolean key(char typed, int key) {
      if (this.binding && this.module != null) {
         if (key > 0 && key < 256) {
            this.module.setBind(key == 1 ? 0 : key);
            this.binding = false;
         }

         return true;
      } else if (this.popupOpen && key == 1) {
         this.hidePopup();
         return true;
      } else {
         return false;
      }
   }

   private float maxScroll() {
      return Math.max(0.0F, this.contentHeight - this.h);
   }

   private static boolean inside(float x, float y, float w, float h, float mx, float my) {
      return mx >= x && mx < x + w && my >= y && my < y + h;
   }

   private static void sectionBackground(UI ui, Scheme scheme, DetailPage.Row row, float hover) {
      ui.rounded(row.x, row.y + 3.0F, row.w, row.height - 6.0F, 7.0F, Material.mix(scheme.surfaceContainerHigh, scheme.surfaceContainerHighest, hover * 0.45F));
   }

   private static void segments(UI ui, Scheme scheme, float x, float y, float w, String[] options, int selected, float mx, float my) {
      float cell = w / options.length;
      ui.rounded(x, y, w, 22.0F, 9.0F, scheme.surfaceContainerLow);
      ui.outline(x, y, w, 22.0F, 9.0F, 1.0F, scheme.outline);

      for (int i = 0; i < options.length; i++) {
         float start = x + i * cell;
         boolean active = i == selected;
         boolean hovered = inside(start, y, cell, 22.0F, mx, my);
         if (active || hovered) {
            ui.rounded(start + 2.0F, y + 2.0F, cell - 4.0F, 18.0F, 7.0F, active ? scheme.secondaryContainer : scheme.surfaceContainerHighest);
         }

         if (i > 0 && !active && i - 1 != selected) {
            ui.rect(start, y + 5.0F, 0.5F, 12.0F, scheme.outlineVariant);
         }

         ui.text(
            VALUE,
            ui.truncate(VALUE, UiLanguage.text(options[i]), cell - 12.0F),
            start + cell / 2.0F,
            y + 11.0F,
            active ? scheme.onSecondaryContainer : scheme.onSurfaceVariant,
            1
         );
      }
   }

   private final class ActionRow extends DetailPage.SettingRow {
      private final ButtonSetting button;

      ActionRow(ButtonSetting button) {
         super(button);
         this.button = button;
      }

      @Override
      void layout(float x, float y, float w) {
         super.layout(x, y, w);
         this.measureHelp(this.button instanceof ColorSetting ? 106.0F : 24.0F);
         this.height = 34.0F + this.helpHeight;
      }

      @Override
      void draw(UI ui, Scheme scheme, float mx, float my) {
         if (this.contains(mx, my)) {
            ui.rounded(this.x, this.y + 1.0F, this.w, this.height - 2.0F, 6.0F, Material.withAlpha(scheme.onSurface, 0.06F));
         }

         boolean colorRow = this.button instanceof ColorSetting;
         this.label(ui, scheme, this.y + 16.0F, 0.0F, colorRow ? 106.0F : 24.0F);
         ui.icon(colorRow ? "\ue5cf" : "\ue5cc", this.x + this.w - 6.0F, this.y + 16.0F, 13.0F, scheme.onSurfaceVariant);
         if (colorRow) {
            int color = ((ColorSetting)this.button).color();
            ui.text(
               DetailPage.VALUE, String.format(Locale.ROOT, "#%06X", color & 16777215), this.x + this.w - 37.0F, this.y + 16.0F, scheme.onSurfaceVariant, 2
            );
            ui.circle(this.x + this.w - 23.0F, this.y + 16.0F, 8.0F, color);
            ui.outline(this.x + this.w - 31.0F, this.y + 8.0F, 16.0F, 16.0F, 8.0F, 1.0F, scheme.outline);
         }
      }

      @Override
      boolean click(float mx, float my) {
         this.button.toggle();
         DetailPage.this.module.guiButtonToggled(this.button);
         return true;
      }
   }

   private final class BindRow extends DetailPage.Row {
      private static final float KEY_WIDTH = 82.0F;
      private static final float SEGMENT_WIDTH = 54.0F;
      private final String[] modes = new String[]{"Toggle", "Hold"};

      private BindRow() {
      }

      @Override
      void layout(float x, float y, float w) {
         super.layout(x, y, w);
         this.height = 36.0F;
      }

      private float keyX() {
         return this.x + this.w - 82.0F;
      }

      private float modeX() {
         return this.keyX() - 8.0F - 54.0F * this.modes.length;
      }

      private boolean hasModes() {
         return DetailPage.this.module.supportsHoldBind();
      }

      @Override
      void draw(UI ui, Scheme scheme, float mx, float my) {
         ui.text(DetailPage.LABEL, UiLanguage.text("Bind"), this.x, this.y + 18.0F, scheme.onSurface, 0);
         if (this.hasModes()) {
            DetailPage.segments(
               ui, scheme, this.modeX(), this.y + 7.0F, 54.0F * this.modes.length, this.modes, DetailPage.this.module.isHoldBind() ? 1 : 0, mx, my
            );
         }

         boolean hover = DetailPage.inside(this.keyX(), this.y + 7.0F, 82.0F, 22.0F, mx, my);
         int outline = !DetailPage.this.binding && !hover ? scheme.outline : scheme.primary;
         if (hover || DetailPage.this.binding) {
            ui.rounded(this.keyX(), this.y + 7.0F, 82.0F, 22.0F, 8.0F, scheme.surfaceContainerHigh);
         }

         ui.outline(this.keyX(), this.y + 7.0F, 82.0F, 22.0F, 8.0F, 1.0F, outline);
         ui.text(
            DetailPage.VALUE,
            DetailPage.this.binding
               ? UiLanguage.text("Press a key...")
               : (DetailPage.this.module.getKeycode() == 0 ? UiLanguage.text("Unbound") : this.keyName(DetailPage.this.module.getKeycode())),
            this.keyX() + 41.0F,
            this.y + 18.0F,
            DetailPage.this.binding ? scheme.primary : scheme.onSurface,
            1
         );
      }

      @Override
      boolean click(float mx, float my) {
         if (DetailPage.inside(this.keyX(), this.y + 7.0F, 82.0F, 22.0F, mx, my)) {
            DetailPage.this.binding = true;
            return true;
         } else if (this.hasModes() && DetailPage.inside(this.modeX(), this.y + 7.0F, 108.0F, 22.0F, mx, my)) {
            DetailPage.this.module.setHoldBind(mx >= this.modeX() + 54.0F);
            return true;
         } else {
            return false;
         }
      }

      private String keyName(int key) {
         if (key == 0 || key == -1) {
            return "None";
         }

         if (key < 0) {
            return "Mouse " + (key + 101);
         }

         String name = Keyboard.getKeyName(key);
         return name == null ? UiLanguage.text("None") : name;
      }
   }

   private final class ChipRow extends DetailPage.Row {
      private static final float CHIP_HEIGHT = 23.0F;
      private static final float GAP = 5.0F;
      private final List<ButtonSetting> buttons;
      private final float[] left;
      private final float[] top;
      private final float[] widths;
      private float measuredWidth = -1.0F;

      ChipRow(List<ButtonSetting> buttons) {
         this.buttons = buttons;
         this.left = new float[buttons.size()];
         this.top = new float[buttons.size()];
         this.widths = new float[buttons.size()];
      }

      @Override
      void layout(float x, float y, float w) {
         super.layout(x, y, w);
         if (this.measuredWidth != w) {
            this.measuredWidth = w;
            float cursor = 0.0F;
            float line = 7.0F;

            for (int i = 0; i < this.buttons.size(); i++) {
               float width = Math.min(w, Math.max(48.0F, DetailPage.VALUE.width(UiLanguage.text(this.buttons.get(i).getName())) + 34.0F));
               if (cursor > 0.0F && cursor + width > w) {
                  cursor = 0.0F;
                  line += 28.0F;
               }

               this.left[i] = cursor;
               this.top[i] = line;
               this.widths[i] = width;
               cursor += width + 5.0F;
            }

            this.height = line + 23.0F + 7.0F;
         }
      }

      @Override
      void draw(UI ui, Scheme scheme, float mx, float my) {
         for (int i = 0; i < this.buttons.size(); i++) {
            ButtonSetting button = this.buttons.get(i);
            float chipX = this.x + this.left[i];
            float chipY = this.y + this.top[i];
            float width = this.widths[i];
            boolean selected = button.isToggled();
            boolean hover = DetailPage.inside(chipX, chipY, width, 23.0F, mx, my);
            if (selected || hover) {
               ui.rounded(chipX, chipY, width, 23.0F, 8.0F, selected ? scheme.secondaryContainer : scheme.surfaceContainerHigh);
            }

            if (!selected || hover) {
               ui.outline(chipX, chipY, width, 23.0F, 8.0F, 1.0F, hover ? scheme.primary : scheme.outline);
            }

            int color = selected ? scheme.onSecondaryContainer : scheme.onSurfaceVariant;
            if (selected) {
               ui.icon("\ue5ca", chipX + 11.0F, chipY + 11.5F, 12.0F, scheme.primary);
            }

            float textX = selected ? chipX + 21.0F : chipX + 10.0F;
            ui.text(
               DetailPage.VALUE, ui.truncate(DetailPage.VALUE, UiLanguage.text(button.getName()), chipX + width - textX - 6.0F), textX, chipY + 11.5F, color, 0
            );
         }
      }

      @Override
      boolean click(float mx, float my) {
         for (int i = 0; i < this.buttons.size(); i++) {
            if (DetailPage.inside(this.x + this.left[i], this.y + this.top[i], this.widths[i], 23.0F, mx, my)) {
               ButtonSetting button = this.buttons.get(i);
               button.toggle();
               DetailPage.this.module.guiButtonToggled(button);
               return true;
            }
         }

         return false;
      }
   }

   private static final class DescriptionRow extends DetailPage.Row {
      private final DescriptionSetting setting;
      private final DetailPage.HelpText help = new DetailPage.HelpText();

      DescriptionRow(DescriptionSetting setting) {
         this.setting = setting;
      }

      @Override
      void layout(float x, float y, float w) {
         super.layout(x, y, w);
         this.height = this.help.measure(this.setting.getDesc(), w - 6.0F) + 15.0F;
      }

      @Override
      void draw(UI ui, Scheme scheme, float mx, float my) {
         this.help.draw(ui, scheme, this.x, this.y + 12.0F);
      }
   }

   private static final class HelpText {
      private String text;
      private float width = -1.0F;
      private List<String> lines = Collections.emptyList();

      private HelpText() {
      }

      float measure(String description, float maxWidth) {
         String visible = Text.strip(UiLanguage.text(description));
         if (!visible.equals(this.text) || this.width != maxWidth) {
            this.text = visible;
            this.width = maxWidth;
            this.lines = wrap(visible, maxWidth);
         }

         return this.lines.size() * DetailPage.HELP.lineHeight;
      }

      void draw(UI ui, Scheme scheme, float x, float y) {
         for (String line : this.lines) {
            ui.text(DetailPage.HELP, ui.truncate(DetailPage.HELP, line, this.width), x, y, scheme.onSurfaceVariant, 0);
            y += DetailPage.HELP.lineHeight;
         }
      }

      private static List<String> wrap(String text, float width) {
         if (text.isEmpty()) {
            return Collections.emptyList();
         }

         List<String> lines = new ArrayList<>();

         for (String paragraph : text.split("\\R")) {
            String current = "";
            BreakIterator breaks = BreakIterator.getLineInstance(Locale.CHINA);
            breaks.setText(paragraph);
            int start = breaks.first();

            for (int end = breaks.next(); end != -1; end = breaks.next()) {
               String word = paragraph.substring(start, end);
               String next = current + word;
               if (!current.isEmpty() && DetailPage.HELP.width(next.trim()) > width) {
                  lines.add(current.trim());
                  current = word;
               } else {
                  current = next;
               }

               start = end;
            }

            if (!current.isEmpty()) {
               lines.add(current);
            }
         }

         return lines;
      }
   }

   private final class ModeRow extends DetailPage.SettingRow {
      private final SliderSetting slider;

      ModeRow(SliderSetting slider) {
         super(slider);
         this.slider = slider;
      }

      private boolean segmented() {
         return this.slider.onyxControl() == Setting.OnyxControl.SEGMENTED && this.slider.options.length > 0;
      }

      private float optionsY() {
         return this.y + 24.0F + this.helpHeight;
      }

      @Override
      void layout(float x, float y, float w) {
         super.layout(x, y, w);
         this.measureHelp(this.segmented() ? 4.0F : 150.0F);
         this.height = (this.segmented() ? 54 : 38) + this.helpHeight;
      }

      @Override
      void draw(UI ui, Scheme scheme, float mx, float my) {
         int selected = (int)this.slider.getInput();
         this.label(ui, scheme, this.y + 14.0F, 0.0F, this.segmented() ? 0.0F : 150.0F);
         if (this.segmented()) {
            DetailPage.segments(ui, scheme, this.x, this.optionsY(), this.w, this.slider.options, selected, mx, my);
         } else {
            float buttonX = this.x + this.w - 144.0F;
            int border = DetailPage.this.popupOpen && DetailPage.this.popup == this ? scheme.primary : scheme.outlineVariant;
            ui.rounded(buttonX, this.y + 4.0F, 144.0F, 22.0F, 7.0F, scheme.surfaceContainerHigh);
            ui.outline(buttonX, this.y + 4.0F, 144.0F, 22.0F, 7.0F, 1.0F, border);
            String display = selected >= 0 && selected < this.slider.options.length ? UiLanguage.text(this.slider.options[selected]) : "";
            ui.text(DetailPage.VALUE, ui.truncate(DetailPage.VALUE, display, 113.0F), buttonX + 9.0F, this.y + 15.0F, scheme.onSurface, 0);
            ui.icon("\ue5cf", this.x + this.w - 12.0F, this.y + 15.0F, 14.0F, scheme.onSurfaceVariant);
         }
      }

      @Override
      boolean click(float mx, float my) {
         if (this.slider.options.length == 0) {
            return false;
         }

         if (this.segmented()) {
            if (!DetailPage.inside(this.x, this.optionsY(), this.w, 22.0F, mx, my)) {
               return false;
            }

            this.select((int)((mx - this.x) * this.slider.options.length / this.w));
         } else {
            DetailPage.this.showPopup(this);
         }

         return true;
      }

      private void select(int index) {
         if (index >= 0 && index < this.slider.options.length) {
            boolean changed = (int)Math.round(this.slider.getInput()) != index;
            this.slider.setValue(index);
            if (changed && this.slider == ClickGuiModule.soundStyle) {
               Sounds.preview();
            }
         }
      }

      private boolean overTrigger(float mx, float my) {
         return DetailPage.inside(this.x + this.w - 144.0F, this.y + 4.0F, 144.0F, 22.0F, mx, my);
      }

      private float menuWidth() {
         return 198.0F;
      }

      private float menuX() {
         return this.x + this.w - this.menuWidth();
      }

      private float menuHeight() {
         return Math.min(Widgets.menuFullHeight(this.slider.options.length), DetailPage.this.h - 12.0F);
      }

      private float menuMaxScroll() {
         return Widgets.menuFullHeight(this.slider.options.length) - this.menuHeight();
      }

      private float menuY() {
         float pageTop = DetailPage.this.y + 6.0F;
         float limit = DetailPage.this.y + DetailPage.this.h - 6.0F;
         float below = this.y + this.height + 3.0F;
         float wanted = below + this.menuHeight() <= limit ? below : this.y - this.menuHeight() - 3.0F;
         return Material.clamp(wanted, pageTop, limit - this.menuHeight());
      }

      private boolean insideMenu(float mx, float my) {
         return DetailPage.inside(this.menuX(), this.menuY(), this.menuWidth(), this.menuHeight(), mx, my);
      }

      private boolean insideReveal(float mx, float my) {
         float height = this.menuHeight();
         float top = (DetailPage.this.popupOpen ? this.menuY() : DetailPage.this.popupExitY) + height * DetailPage.this.popupTop.value();
         return DetailPage.inside(
            this.menuX(), top, this.menuWidth(), height * (DetailPage.this.popupBottom.value() - DetailPage.this.popupTop.value()), mx, my
         );
      }

      private int menuIndexAt(float mx, float my) {
         return this.insideReveal(mx, my) ? Widgets.menuOptionAt(my - this.menuY() + DetailPage.this.popupScroll, this.slider.options.length) : -1;
      }

      private void drawMenu(UI ui, Scheme scheme, float mx, float my) {
         Widgets.menu(
            ui,
            scheme,
            this.menuX(),
            DetailPage.this.popupOpen ? this.menuY() : DetailPage.this.popupExitY,
            this.menuWidth(),
            this.slider.options,
            (int)this.slider.getInput(),
            DetailPage.this.popupOpen ? this.menuIndexAt(mx, my) : -1,
            1.0F,
            this.menuHeight(),
            DetailPage.this.popupScroll,
            DetailPage.this.popupTop.value(),
            DetailPage.this.popupBottom.value()
         );
      }
   }

   private abstract static class Row {
      float x;
      float y;
      float w;
      float height;
      boolean nested;
      boolean section;

      private Row() {
      }

      void layout(float x, float y, float w) {
         this.x = x;
         this.y = y;
         this.w = w;
      }

      final boolean contains(float mx, float my) {
         return DetailPage.inside(this.x, this.y, this.w, this.height, mx, my);
      }

      void update(float delta, boolean hovered) {
      }

      abstract void draw(UI var1, Scheme var2, float var3, float var4);

      boolean click(float mx, float my) {
         return false;
      }

      void drag(float mx) {
      }

      void release() {
      }
   }

   private static final class SectionRow extends DetailPage.Row {
      private final String title;

      SectionRow(String title) {
         this.title = title;
         this.section = true;
         this.height = 30.0F;
      }

      @Override
      void draw(UI ui, Scheme scheme, float mx, float my) {
         DetailPage.sectionBackground(ui, scheme, this, 0.0F);
         ui.text(Typeface.BODY_MEDIUM, UiLanguage.text(this.title), this.x + 9.0F, this.y + this.height / 2.0F, scheme.onSurface, 0);
      }
   }

   private abstract static class SettingRow extends DetailPage.Row {
      final Setting setting;
      final DetailPage.HelpText help = new DetailPage.HelpText();
      float helpHeight;

      SettingRow(Setting setting) {
         this.setting = setting;
      }

      void measureHelp(float reserve) {
         this.helpHeight = this.help.measure(this.setting.onyxDescription(), this.w - reserve);
      }

      void label(UI ui, Scheme scheme, float centerY, float inset, float reserve) {
         Typeface.Style style = this.section ? Typeface.BODY_MEDIUM : DetailPage.LABEL;
         ui.text(style, ui.truncate(style, UiLanguage.text(this.setting.onyxLabel()), this.w - inset - reserve), this.x + inset, centerY, scheme.onSurface, 0);
         this.help.draw(ui, scheme, this.x + inset, centerY + 13.0F);
      }
   }

   private static final class SliderRow extends DetailPage.SettingRow {
      private final SliderSetting slider;
      private final Anim visual = new Anim(0.0F);
      private boolean dragging;

      SliderRow(SliderSetting setting) {
         super(setting);
         this.slider = setting;
         this.visual.set(this.fraction());
      }

      @Override
      void layout(float x, float y, float w) {
         super.layout(x, y, w);
         this.measureHelp(4.0F);
         this.height = 47.0F + this.helpHeight;
      }

      private float fraction() {
         double range = this.slider.getMax() - this.slider.getMin();
         return range <= 0.0 ? 0.0F : (float)((this.slider.getVisualInput() - this.slider.getMin()) / range);
      }

      private float trackY() {
         return this.y + 33.0F + this.helpHeight;
      }

      @Override
      void update(float delta, boolean hovered) {
         if (this.dragging) {
            this.visual.set(this.fraction());
         } else {
            this.visual.to(this.fraction(), 120.0F, Ease.DECELERATE);
         }

         this.visual.update(delta);
      }

      @Override
      void draw(UI ui, Scheme scheme, float mx, float my) {
         String value = UiLanguage.text(this.slider.getDisplay(false));
         this.label(ui, scheme, this.y + 13.0F, 0.0F, DetailPage.VALUE.width(value) + 14.0F);
         ui.text(DetailPage.VALUE, value, this.x + this.w, this.y + 13.0F, scheme.onSurfaceVariant, 2);
         float thumbX = this.x + 3.0F + (this.w - 6.0F) * Material.clamp(this.visual.value(), 0.0F, 1.0F);
         float trackY = this.trackY();
         float leftWidth = thumbX - this.x - 6.0F;
         float rightX = thumbX + 6.0F;
         if (leftWidth > 0.0F) {
            ui.rounded(this.x, trackY - 1.5F, leftWidth, 3.0F, 1.5F, scheme.primary);
         }

         if (rightX < this.x + this.w) {
            ui.rounded(rightX, trackY - 1.5F, this.x + this.w - rightX, 3.0F, 1.5F, scheme.surfaceContainerHighest);
         }

         float handleWidth = !this.dragging && (!(Math.abs(my - trackY) <= 9.0F) || !this.contains(mx, my)) ? 3.0F : 5.0F;
         ui.rounded(thumbX - handleWidth / 2.0F, trackY - 8.0F, handleWidth, 16.0F, 1.5F, scheme.primary);
      }

      @Override
      boolean click(float mx, float my) {
         if (Math.abs(my - this.trackY()) > 10.0F) {
            return false;
         }

         this.dragging = true;
         this.drag(mx);
         return true;
      }

      @Override
      void drag(float mx) {
         if (this.dragging) {
            float fraction = Material.clamp((mx - this.x - 3.0F) / (this.w - 6.0F), 0.0F, 1.0F);
            this.slider.setValue(this.slider.getMin() + fraction * (this.slider.getMax() - this.slider.getMin()));
         }
      }

      @Override
      void release() {
         this.dragging = false;
      }
   }

   private final class ToggleRow extends DetailPage.SettingRow {
      private final ButtonSetting toggle;
      private final Anim animation;
      private final Anim hover = new Anim(0.0F);

      ToggleRow(ButtonSetting toggle, boolean section) {
         super(toggle);
         this.toggle = toggle;
         this.section = section;
         this.animation = new Anim(toggle.isToggled() ? 1.0F : 0.0F);
      }

      @Override
      void layout(float x, float y, float w) {
         super.layout(x, y, w);
         this.measureHelp(this.section ? 55.0F : 27.0F);
         this.height = (this.section ? 37 : 34) + this.helpHeight;
      }

      @Override
      void update(float delta, boolean hovered) {
         this.hover.to(hovered ? 1.0F : 0.0F, 120.0F, Ease.DECELERATE);
         this.hover.update(delta);
         this.animation.to(this.toggle.isToggled() ? 1.0F : 0.0F, 190.0F, Ease.DECELERATE);
         this.animation.update(delta);
      }

      @Override
      void draw(UI ui, Scheme scheme, float mx, float my) {
         float center = this.y + (this.section ? 18 : 16);
         if (this.section) {
            DetailPage.sectionBackground(ui, scheme, this, this.hover.value());
         } else {
            Widgets.stateLayer(ui, scheme, this.x, this.y + 1.0F, this.w, this.height - 2.0F, 6.0F, this.hover.value(), 0.0F, scheme.onSurface);
         }

         if (this.section) {
            this.label(ui, scheme, center, 9.0F, 55.0F);
            Widgets.toggle(ui, scheme, this.x + this.w - 38.0F - 6.0F, center - 11.0F, this.animation.value(), this.hover.value() > 0.5F, false);
         } else {
            this.label(ui, scheme, center, 0.0F, 27.0F);
            float checkX = this.x + this.w - 15.0F;
            float t = this.animation.value();
            if (t > 0.001F) {
               ui.rounded(checkX, center - 7.5F, 15.0F, 15.0F, 3.0F, Material.withAlpha(scheme.primary, t));
               ui.icon("\ue5ca", checkX + 7.5F, center, 12.0F, Material.withAlpha(scheme.onPrimary, t));
            }

            if (t < 0.999F) {
               ui.outline(checkX, center - 7.5F, 15.0F, 15.0F, 3.0F, 1.5F, Material.withAlpha(scheme.onSurfaceVariant, 1.0F - t));
            }
         }
      }

      @Override
      boolean click(float mx, float my) {
         this.toggle.toggle();
         DetailPage.this.module.guiButtonToggled(this.toggle);
         return true;
      }
   }
}
