package xyz.daikirai.gui.onyx;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.lwjgl.input.Keyboard;
import xyz.daikirai.client.Profiles;
import xyz.daikirai.client.UiLanguage;
import xyz.daikirai.gui.onyx.material.Material;
import xyz.daikirai.gui.onyx.material.Scheme;
import xyz.daikirai.gui.onyx.render.Anim;
import xyz.daikirai.gui.onyx.render.Ease;
import xyz.daikirai.gui.onyx.render.Typeface;
import xyz.daikirai.gui.onyx.render.UI;
import xyz.daikirai.lua.LuaScripts;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;

public final class ModuleList {
   public static final float CARD_HEIGHT = 46.0F;
   private static final float GAP = 5.0F;
   private static final float SCROLLBAR_WIDTH = 4.0F;
   private static final float SETTINGS_WIDTH = 34.0F;
   private final List<ModuleList.Card> cards = new ArrayList<>();
   private final Map<Module, ModuleList.Card> byModule = new HashMap<>();
   private final Anim scroll = new Anim(0.0F);
   private float x;
   private float y;
   private float w;
   private float h;
   private float scrollTarget;
   private float contentHeight;
   private Module selected;
   private boolean focused;
   private String emptyText = "No modules here yet";
   private Category builtCategory;
   private String builtQuery = "";
   private int builtRevision = -1;
   private UiLanguage.Language builtLanguage;
   private int luaRevision;

   public void setContent(Category category, String query) {
      this.luaRevision = LuaScripts.revision();
      this.builtCategory = category;
      this.builtQuery = query == null ? "" : query;
      this.builtRevision = Profiles.revision();
      this.builtLanguage = UiLanguage.current();
      this.cards.clear();
      this.byModule.clear();
      String needle = this.builtQuery.trim().toLowerCase(Locale.ROOT);
      List<Module> source = new ArrayList<>(ModuleManager.modules);
      List<Module> profileModules = new ArrayList<>(Profiles.profiles.values());
      Collections.sort(profileModules, new Comparator<Module>() {
         public int compare(Module a, Module b) {
            return String.valueOf(a.getName()).compareToIgnoreCase(String.valueOf(b.getName()));
         }
      });

      for (Module profile : profileModules) {
         if (!source.contains(profile)) {
            source.add(profile);
         }
      }

      for (Module module : source) {
         boolean profile = module.isProfile();
         if (profile
            ? (!needle.isEmpty() || category == Category.profiles) && (needle.isEmpty() || matches(module, needle))
            : (!needle.isEmpty() ? matches(module, needle) : category == null || module.moduleCategory() == category)) {
            ModuleList.Card card = new ModuleList.Card(module);
            this.cards.add(card);
            this.byModule.put(module, card);
         }
      }

      this.emptyText = !needle.isEmpty() ? "No modules match" : "No modules here yet";
      this.contentHeight = this.cards.size() * 51.0F - 5.0F;
      this.scrollTarget = 0.0F;
      this.scroll.set(0.0F);
      if (this.selected != null && !this.byModule.containsKey(this.selected)) {
         this.selected = null;
      }

      if (this.selected == null && !this.cards.isEmpty()) {
         this.selected = this.cards.get(0).module;
      }
   }

   private static boolean matches(Module module, String needle) {
      if (UiLanguage.moduleHelp(module).toLowerCase(Locale.ROOT).contains(needle)) {
         return true;
      } else if (module.getName() == null
         || !module.getName().toLowerCase(Locale.ROOT).contains(needle) && !UiLanguage.moduleName(module).toLowerCase(Locale.ROOT).contains(needle)) {
         return module.getInfo() != null && module.getInfo().toLowerCase(Locale.ROOT).contains(needle)
            ? true
            : module.moduleCategory() != null
               && (
                  module.moduleCategory().name().toLowerCase(Locale.ROOT).contains(needle)
                     || Icons.label(module.moduleCategory()).toLowerCase(Locale.ROOT).contains(needle)
               );
      } else {
         return true;
      }
   }

   public void bounds(float x, float y, float w, float h) {
      this.x = x;
      this.y = y;
      this.w = w;
      this.h = h;
   }

   public int size() {
      return this.cards.size();
   }

   public Module selected() {
      return this.selected;
   }

   public float contentHeight() {
      return this.contentHeight;
   }

   public void focus(boolean focused) {
      this.focused = focused;
   }

   public void update(float delta, float mouseX, float mouseY, boolean interactive) {
      if (this.luaRevision != LuaScripts.revision()
         || this.builtRevision != Profiles.revision()
         || this.builtLanguage != UiLanguage.current() && !this.builtQuery.isEmpty()) {
         this.setContent(this.builtCategory, this.builtQuery);
      }

      this.scroll.to(this.scrollTarget, 250.0F, Ease.DECELERATE);
      this.scroll.update(delta);
      float visible = Math.max(0.0F, this.contentHeight - this.h);
      this.scrollTarget = Material.clamp(this.scrollTarget, 0.0F, visible);

      for (int i = 0; i < this.cards.size(); i++) {
         ModuleList.Card card = this.cards.get(i);
         float cardY = this.y + i * 51.0F - this.scroll.value();
         boolean hovered = interactive
            && mouseX >= this.x
            && mouseX < this.x + this.w - 9.0F
            && mouseY >= cardY
            && mouseY < cardY + 46.0F
            && cardY + 46.0F > this.y
            && cardY < this.y + this.h;
         card.update(delta, hovered);
      }
   }

   public void draw(UI ui, Scheme scheme, float mouseX, float mouseY) {
      if (this.cards.isEmpty()) {
         ui.text(Typeface.BODY, UiLanguage.text(this.emptyText), this.x + (this.w - 9.0F) / 2.0F, this.y + this.h / 2.0F, scheme.onSurfaceVariant, 1);
      } else {
         ui.scissorPush(this.x, this.y, this.w - 9.0F, this.h);

         for (int i = 0; i < this.cards.size(); i++) {
            ModuleList.Card card = this.cards.get(i);
            float cardY = this.y + i * 51.0F - this.scroll.value();
            if (!(cardY + 46.0F < this.y - 1.0F) && !(cardY > this.y + this.h + 1.0F)) {
               card.draw(ui, scheme, this.x, cardY, this.w - 9.0F, 46.0F, card.module == this.selected && this.focused, mouseX, mouseY);
            }
         }

         ui.scissorPop();
         float visible = this.contentHeight - this.h;
         if (visible > 0.5F) {
            float trackHeight = Math.max(24.0F, this.h * (this.h / this.contentHeight));
            float fraction = Material.clamp(this.scroll.value() / visible, 0.0F, 1.0F);
            float barY = this.y + (this.h - trackHeight) * fraction;
            ui.rounded(this.x + this.w - 7.0F, barY, 4.0F, trackHeight, 2.0F, Material.withAlpha(scheme.outlineVariant, 0.8F));
         }
      }
   }

   public boolean click(float mouseX, float mouseY, int button, ModuleList.Opener opener) {
      if (!(mouseX < this.x) && !(mouseX >= this.x + this.w) && !(mouseY < this.y) && !(mouseY >= this.y + this.h)) {
         for (int i = 0; i < this.cards.size(); i++) {
            ModuleList.Card card = this.cards.get(i);
            float cardY = this.y + i * 51.0F - this.scroll.value();
            if (!(cardY + 46.0F < this.y) && !(cardY > this.y + this.h) && mouseY >= cardY && mouseY < cardY + 46.0F && mouseX < this.x + this.w - 9.0F) {
               this.selected = card.module;
               this.focused = true;
               if (button != 1 && button != 2 && (button != 0 || !(mouseX >= this.x + this.w - 9.0F - 34.0F))) {
                  return card.click(button);
               }

               opener.open(card.module);
               return true;
            }
         }

         return false;
      } else {
         return false;
      }
   }

   public void release() {
      for (ModuleList.Card card : this.cards) {
         card.pressed = false;
      }
   }

   public boolean wheel(float mouseX, float mouseY, double amount) {
      if (!(mouseX < this.x) && !(mouseX >= this.x + this.w) && !(mouseY < this.y) && !(mouseY >= this.y + this.h)) {
         float visible = Math.max(0.0F, this.contentHeight - this.h);
         if (visible <= 0.0F) {
            return false;
         }

         this.scrollTarget = Material.clamp(this.scrollTarget - (float)amount * 32.0F, 0.0F, visible);
         return true;
      } else {
         return false;
      }
   }

   public void moveSelection(int delta) {
      if (!this.cards.isEmpty()) {
         boolean many = Math.abs(delta) > 1;
         int index = this.selected == null ? -1 : this.cards.indexOf(this.byModule.get(this.selected));
         if (index < 0) {
            index = 0;
         } else {
            index = (index + delta) % this.cards.size();
            if (index < 0) {
               index += this.cards.size();
            }
         }

         this.selected = this.cards.get(index).module;
         this.focused = true;
         if (many) {
            this.scrollTarget = 100000.0F;
         }

         this.ensureVisible(index);
      }
   }

   public Module openSelected() {
      if (this.selected != null) {
         this.focused = true;
      }

      return this.selected;
   }

   private void ensureVisible(int index) {
      float top = index * 51.0F;
      float visible = Math.max(0.0F, this.contentHeight - this.h);
      if (top < this.scrollTarget) {
         this.scrollTarget = top;
      } else if (top + 46.0F > this.scrollTarget + this.h) {
         this.scrollTarget = Math.min(top + 46.0F - this.h, visible);
      }

      this.scrollTarget = Material.clamp(this.scrollTarget, 0.0F, visible);
   }

   private static final class Card {
      final Module module;
      final Anim hover = new Anim(0.0F);
      final Anim toggle = new Anim(0.0F);
      boolean pressed;
      boolean hovered;
      boolean initialised;

      Card(Module module) {
         this.module = module;
      }

      void update(float delta, boolean hovered) {
         this.hovered = hovered;
         this.hover.to(hovered ? 1.0F : 0.0F, 150.0F, Ease.DECELERATE);
         this.hover.update(delta);
         if (!this.initialised) {
            this.initialised = true;
            this.toggle.set(this.module.isEnabled() ? 1.0F : 0.0F);
         }

         this.toggle.to(this.module.isEnabled() ? 1.0F : 0.0F, 250.0F, Ease.DECELERATE);
         this.toggle.update(delta);
      }

      void draw(UI ui, Scheme scheme, float x, float y, float w, float h, boolean selected, float mouseX, float mouseY) {
         float t = this.toggle.value();
         int background = Material.mix(scheme.surfaceContainerHigh, scheme.secondaryContainer, t);
         ui.rounded(x, y, w, h, 9.0F, background);
         if (this.hover.value() > 0.001F) {
            ui.rounded(x, y, w, h, 9.0F, Material.withAlpha(scheme.onSurface, this.pressed ? 0.1F : 0.08F * this.hover.value()));
         }

         if (selected) {
            ui.outline(x, y, w, h, 9.0F, 1.0F, Material.withAlpha(scheme.primary, 0.6F));
         }

         int titleColor = t > 0.5F
            ? Material.mix(scheme.onSurface, scheme.onSecondaryContainer, (t - 0.5F) * 2.0F)
            : Material.mix(scheme.onSecondaryContainer, scheme.onSurface, (0.5F - t) * 2.0F);
         int subColor = t > 0.5F ? Material.withAlpha(scheme.onSecondaryContainer, 0.72F) : scheme.onSurfaceVariant;
         boolean showSwitch = !this.module.noToggle;
         float settingsX = x + w - 34.0F;
         float textWidth = w - 12.0F - 10.0F - 34.0F - (showSwitch ? 50.0F : 0.0F);
         String title = ui.truncate(Typeface.HEADLINE, Text.strip(UiLanguage.moduleName(this.module)), textWidth);
         String sub = this.subtitle();
         float titleY = sub.isEmpty() ? y + h / 2.0F : y + h * 0.32F;
         ui.text(Typeface.HEADLINE, title, x + 12.0F, titleY, titleColor, 0);
         if (!sub.isEmpty()) {
            ui.text(Typeface.LABEL, ui.truncate(Typeface.LABEL, sub, textWidth), x + 12.0F, y + h * 0.7F, subColor, 0);
         }

         if (showSwitch) {
            float switchX = settingsX - 38.0F - 10.0F;
            float switchY = y + (h - 22.0F) / 2.0F;
            boolean switchHover = mouseX >= switchX && mouseX < switchX + 38.0F && mouseY >= switchY && mouseY < switchY + 22.0F;
            Widgets.toggle(ui, scheme, switchX, switchY, t, switchHover || this.pressed, this.pressed);
         }

         ui.rect(settingsX, y + 12.0F, 0.5F, h - 24.0F, scheme.outlineVariant);
         boolean settingsHover = this.hovered && mouseX >= settingsX;
         if (settingsHover) {
            ui.rounded(settingsX + 5.0F, y + (h - 24.0F) / 2.0F, 24.0F, 24.0F, 6.0F, Material.withAlpha(scheme.onSurface, 0.09F));
         }

         ui.icon("\ue8b8", settingsX + 17.0F, y + h / 2.0F, 14.0F, settingsHover ? scheme.primary : scheme.onSurfaceVariant);
      }

      private String subtitle() {
         String help = UiLanguage.moduleHelp(this.module);
         if (!help.isEmpty()) {
            return help;
         } else {
            String info = Text.strip(UiLanguage.text(this.module.getInfo()));
            if (!info.isEmpty()) {
               return info;
            } else {
               int key = this.module.getKeycode();
               if (key != 0) {
                  String name = Keyboard.getKeyName(Math.abs(key));
                  return name == null ? "" : name;
               } else {
                  return "";
               }
            }
         }
      }

      boolean click(int button) {
         if (button == 0 && !this.module.noToggle) {
            this.pressed = true;
            this.module.toggle();
            return true;
         } else {
            return false;
         }
      }
   }

   public interface Opener {
      void open(Module var1);
   }
}
