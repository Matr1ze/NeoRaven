package xyz.daikirai.gui.samsara;

import java.io.IOException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import xyz.daikirai.client.ClientConfig;
import xyz.daikirai.client.Profile;
import xyz.daikirai.client.Profiles;
import xyz.daikirai.client.UiLanguage;
import xyz.daikirai.gui.onyx.material.Material;
import xyz.daikirai.gui.onyx.render.Blur;
import xyz.daikirai.gui.onyx.render.Typeface;
import xyz.daikirai.gui.onyx.render.UI;

final class SamsaraProfilesPane {
   private static final float PAD = 9.0F;
   private static final float HEADER_H = 27.0F;
   private static final float ROW_H = 21.0F;
   private static final float BUTTON_H = 19.0F;
   private static final float FOOTER_H = 49.0F;
   private static final Comparator<Profile> BY_NAME = Comparator.<Profile, String>comparing(profile -> profile.name, String.CASE_INSENSITIVE_ORDER)
      .thenComparing(profile -> profile.path);
   private final List<Profile> profiles = new ArrayList<>();
   private int revision = -1;
   private Profile selected;
   private boolean focused;
   private String status = "";
   private long statusUntil;
   private float x;
   private float y;
   private float w;
   private float h;
   private float listY;
   private float listH;
   private float buttonY;
   private float scroll;

   void bounds(float x, float y, float w, float maxHeight) {
      this.refresh();
      this.x = x;
      this.y = y;
      this.w = w;
      float requestedList = Math.max(2, Math.min(4, this.profiles.size())) * 21.0F;
      this.listH = Math.min(requestedList, Math.max(0.0F, maxHeight - 27.0F - 49.0F));
      this.h = this.listH >= 10.5F && w >= 58.0F ? 27.0F + this.listH + 49.0F : 0.0F;
      this.listY = y + 27.0F;
      this.buttonY = this.listY + this.listH + 8.0F;
      this.scroll = Material.clamp(this.scroll, 0.0F, this.maxScroll());
   }

   void draw(UI ui, float mouseX, float mouseY, SamsaraClickGui.Palette palette) {
      if (!(this.h <= 0.0F)) {
         if (Blur.ready()) {
            ui.frost(this.x, this.y, this.w, this.h, 10.0F, palette.body | 0xFF000000, 0.76F);
         } else {
            ui.rounded(this.x, this.y, this.w, this.h, 10.0F, palette.body);
         }

         ui.text(
            Typeface.LABEL,
            ui.truncate(Typeface.LABEL, UiLanguage.text("Profiles"), this.w - this.newButtonWidth() - 18.0F - 6.0F),
            this.x + 9.0F,
            this.y + 13.0F,
            palette.text,
            0
         );
         this.drawButton(ui, this.newButtonX(), this.y + 5.0F, this.newButtonWidth(), "New", true, true, mouseX, mouseY, palette);
         ui.rect(this.x + 9.0F, this.listY - 1.0F, this.w - 18.0F, 1.0F, Material.withAlpha(palette.scrollbar, 0.34F));
         ui.scissorPush(this.x + 9.0F, this.listY, this.w - 18.0F, this.listH);

         try {
            this.drawRows(ui, mouseX, mouseY, palette);
         } finally {
            ui.scissorPop();
         }

         if (this.maxScroll() > 0.0F) {
            float thumb = Math.max(9.0F, this.listH * this.listH / (this.profiles.size() * 21.0F));
            float top = this.listY + (this.listH - thumb) * this.scroll / this.maxScroll();
            ui.rounded(this.x + this.w - 9.0F - 2.0F, top, 2.0F, thumb, 1.0F, Material.withAlpha(palette.accent, 0.5F));
         }

         float actionWidth = (this.w - 18.0F - 5.0F) / 2.0F;
         this.drawButton(ui, this.x + 9.0F, this.buttonY, actionWidth, "Load", this.selected != null, false, mouseX, mouseY, palette);
         this.drawButton(ui, this.x + this.w - 9.0F - actionWidth, this.buttonY, actionWidth, "Save", this.canSave(), false, mouseX, mouseY, palette);
         if (System.currentTimeMillis() < this.statusUntil) {
            ui.text(
               Typeface.MICRO,
               ui.truncate(Typeface.MICRO, UiLanguage.text(this.status), this.w - 18.0F),
               this.x + 9.0F,
               this.buttonY + 19.0F + 9.0F,
               palette.muted,
               0
            );
         }
      }
   }

   private void drawRows(UI ui, float mouseX, float mouseY, SamsaraClickGui.Palette palette) {
      if (this.profiles.isEmpty()) {
         ui.text(
            Typeface.CAPTION,
            ui.truncate(Typeface.CAPTION, UiLanguage.text("No saved profiles"), this.w - 18.0F - 8.0F),
            this.x + 9.0F + 4.0F,
            this.listY + 10.5F,
            palette.muted,
            0
         );
      } else {
         float rowX = this.x + 9.0F;
         float rowWidth = this.w - 18.0F - (this.maxScroll() > 0.0F ? 5.0F : 0.0F);
         int first = (int)(this.scroll / 21.0F);

         for (int i = first; i < this.profiles.size(); i++) {
            float rowY = this.listY + i * 21.0F - this.scroll;
            if (rowY >= this.listY + this.listH) {
               break;
            }

            Profile profile = this.profiles.get(i);
            boolean active = profile == Profiles.current;
            boolean over = inside(mouseX, mouseY, rowX, rowY, rowWidth, 21.0F) && inside(mouseX, mouseY, rowX, this.listY, rowWidth, this.listH);
            if (profile == this.selected || over) {
               ui.rounded(rowX, rowY + 1.0F, rowWidth, 19.0F, 5.0F, Material.withAlpha(palette.accent, profile == this.selected ? 0.28F : 0.12F));
            }

            if (active) {
               ui.icon("\ue5ca", rowX + rowWidth - 8.0F, rowY + 10.5F, 10.0F, palette.accent);
            }

            String name = ui.truncate(Typeface.CAPTION, profile.name, rowWidth - (active ? 23.0F : 10.0F));
            ui.text(Typeface.CAPTION, name, rowX + 5.0F, rowY + 10.5F, palette.text, 0);
         }
      }
   }

   private void drawButton(
      UI ui, float left, float top, float width, String label, boolean enabled, boolean addIcon, float mouseX, float mouseY, SamsaraClickGui.Palette palette
   ) {
      boolean hover = enabled && inside(mouseX, mouseY, left, top, width, 19.0F);
      ui.rounded(left, top, width, 19.0F, 6.0F, Material.withAlpha(palette.accent, hover ? 0.33F : (enabled ? 0.22F : 0.08F)));
      float iconWidth = addIcon && width >= 35.0F ? 10.0F : 0.0F;
      int color = enabled ? palette.text : Material.withAlpha(palette.muted, 0.55F);
      if (iconWidth > 0.0F) {
         ui.icon("\ue145", left + 8.0F, top + 9.5F, 10.0F, palette.accent);
      }

      ui.text(
         Typeface.MICRO, ui.truncate(Typeface.MICRO, UiLanguage.text(label), width - iconWidth - 4.0F), left + (width + iconWidth) / 2.0F, top + 9.5F, color, 1
      );
   }

   boolean click(float mouseX, float mouseY, int button) {
      if (!inside(mouseX, mouseY, this.x, this.y, this.w, this.h)) {
         this.focused = false;
         return false;
      }

      if (button != 0) {
         return true;
      }

      if (inside(mouseX, mouseY, this.newButtonX(), this.y + 5.0F, this.newButtonWidth(), 19.0F)) {
         this.create();
      } else if (inside(mouseX, mouseY, this.x + 9.0F, this.listY, this.w - 18.0F, this.listH)) {
         int index = (int)((mouseY - this.listY + this.scroll) / 21.0F);
         if (index < this.profiles.size()) {
            this.selected = this.profiles.get(index);
            this.focused = true;
            this.statusUntil = 0L;
         }
      } else if (inside(mouseX, mouseY, this.x + 9.0F, this.buttonY, this.w - 18.0F, 19.0F)) {
         if (mouseX < this.x + this.w / 2.0F - 2.5F) {
            this.load();
         } else if (mouseX >= this.x + this.w / 2.0F + 2.5F) {
            this.save();
         }
      }

      return true;
   }

   boolean wheel(float mouseX, float mouseY, int wheel) {
      if (!inside(mouseX, mouseY, this.x, this.y, this.w, this.h)) {
         return false;
      }

      this.scroll = Material.clamp(this.scroll - Integer.signum(wheel) * 21.0F, 0.0F, this.maxScroll());
      return true;
   }

   boolean keyTyped(char typed, int key) {
      if (!this.focused || this.selected == null || this.h <= 0.0F) {
         return false;
      }

      if (key == 1) {
         this.focused = false;
         return true;
      }

      if (key == 28 || key == 156) {
         this.load();
         return true;
      }

      if (key != 200 && key != 208) {
         return false;
      }

      int index = this.profiles.indexOf(this.selected) + (key == 200 ? -1 : 1);
      this.selected = this.profiles.get(Material.clamp(index, 0, this.profiles.size() - 1));
      this.showSelected();
      return true;
   }

   void onClose() {
      this.focused = false;
   }

   private void refresh() {
      if (this.revision != Profiles.revision()) {
         this.revision = Profiles.revision();
         this.profiles.clear();
         this.profiles.addAll(Profiles.profiles.keySet());
         this.profiles.sort(BY_NAME);
         if (!this.profiles.contains(this.selected)) {
            this.selected = this.profiles.contains(Profiles.current) ? Profiles.current : null;
         }
      }
   }

   private void load() {
      if (this.selected != null) {
         boolean loaded = this.selected.load();
         this.setStatus(loaded ? "Profile loaded" : "Could not load");
      }
   }

   private boolean canSave() {
      return this.selected != null && this.selected == Profiles.current;
   }

   private void save() {
      if (this.canSave()) {
         boolean saved = this.selected.save();
         this.setStatus(saved ? "Profile saved" : "Could not save");
      }
   }

   private void create() {
      String name = Profiles.freeName();
      if (name.isEmpty()) {
         this.setStatus("No free profile slot");
      } else {
         Path file = Paths.get(ClientConfig.DIR, "profiles", name + ".json");

         try {
            Files.createDirectories(file.getParent());
            Files.createFile(file);
            if (!Profiles.create(name)) {
               Files.deleteIfExists(file);
               this.setStatus("Could not create");
               return;
            }
         } catch (FileAlreadyExistsException exception) {
            this.setStatus("No free profile slot");
            return;
         } catch (IOException exception) {
            this.setStatus("Could not create");
            return;
         }

         this.refresh();
         this.selected = Profiles.current;
         this.focused = true;
         this.showSelected();
         this.setStatus(UiLanguage.format("Created %s", name));
      }
   }

   private void showSelected() {
      float top = this.profiles.indexOf(this.selected) * 21.0F;
      float rowBottom = top + 21.0F;
      if (top < this.scroll) {
         this.scroll = top;
      } else if (rowBottom > this.scroll + this.listH) {
         this.scroll = rowBottom - this.listH;
      }

      this.scroll = Material.clamp(this.scroll, 0.0F, this.maxScroll());
   }

   private void setStatus(String message) {
      this.status = message;
      this.statusUntil = System.currentTimeMillis() + 3000L;
   }

   private float newButtonWidth() {
      return Math.min(42.0F, this.w * 0.36F);
   }

   private float newButtonX() {
      return this.x + this.w - 9.0F - this.newButtonWidth();
   }

   private float maxScroll() {
      return Math.max(0.0F, this.profiles.size() * 21.0F - this.listH);
   }

   private static boolean inside(float px, float py, float left, float top, float width, float height) {
      return px >= left && px < left + width && py >= top && py < top + height;
   }
}
