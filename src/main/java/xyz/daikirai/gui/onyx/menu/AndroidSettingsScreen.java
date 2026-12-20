package xyz.daikirai.gui.onyx.menu;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.client.audio.SoundCategory;
import net.minecraft.client.gui.GuiControls;
import net.minecraft.client.gui.GuiCustomizeSkin;
import net.minecraft.client.gui.GuiIngameMenu;
import net.minecraft.client.gui.GuiLanguage;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiScreenResourcePacks;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.client.settings.GameSettings.Options;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.client.GuiModList;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import xyz.daikirai.client.UiLanguage;
import xyz.daikirai.gui.onyx.material.Material;
import xyz.daikirai.gui.onyx.material.Theme;
import xyz.daikirai.gui.onyx.render.Anim;
import xyz.daikirai.gui.onyx.render.Ease;
import xyz.daikirai.gui.onyx.render.Spring;
import xyz.daikirai.gui.onyx.render.Typeface;
import xyz.daikirai.gui.onyx.render.UI;

public final class AndroidSettingsScreen extends GuiScreen {
   private static final float DESIGN_WIDTH = 640.0F;
   private static final float DESIGN_HEIGHT = 360.0F;
   private static final float PAD = 14.0F;
   private static final float RAIL_WIDTH = 196.0F;
   private static final float CARD_RADIUS = 24.0F;
   private static final float ROW = 52.0F;
   private static final float SLIDER_ROW = 66.0F;
   private static final float ITEM_HEIGHT = 52.0F;
   private static final float RAIL_Y = 50.0F;
   private static final int SWITCH = 0;
   private static final int CYCLE = 1;
   private static final int SLIDER = 2;
   private static final int LINK = 3;
   private static final int ACTION = 4;
   private static final String[] CATEGORY_LABELS = new String[]{"Video", "Sound", "Controls", "Chat", "Appearance"};
   private static final String[] CATEGORY_HINTS = new String[]{
      "Graphics, distance, FOV", "Music, blocks, mobs", "Sensitivity, key binds", "Visibility, opacity", "Packs, skin, language"
   };
   private static final String[] CATEGORY_ICONS = new String[]{"\ue30b", "\ue050", "\ue323", "\ue0ca", "\ue40a"};
   private static final String ICON_EXTENSION = "\ue87b";
   private static final String ICON_CHEVRON = "\ue5cc";
   private final GuiScreen parent;
   private final UI ui = new UI();
   private final Spring opening = new Spring(0.0F);
   private final Spring scrollSpring = new Spring(0.0F);
   private final Spring[] railHover = new Spring[CATEGORY_LABELS.length];
   private final Spring[] rowHover = new Spring[24];
   private final Anim paneAnim = new Anim(0.0F);
   private float scale = 1.0F;
   private float ox;
   private float oy;
   private float mx;
   private float my;
   private float dt;
   private long lastFrame;
   private float railX;
   private float railY;
   private float cardX;
   private float cardY;
   private float cardWidth;
   private float cardHeight;
   private float doneX;
   private float doneY;
   private float doneWidth;
   private float doneHeight;
   private float modsY;
   private float modsHeight;
   private int category;
   private float scrollTarget;
   private AndroidSettingsScreen.Row dragging;
   private float dragMin;
   private float dragMax;
   private final List<AndroidSettingsScreen.Row> rows = new ArrayList<>();

   public AndroidSettingsScreen(GuiScreen parent) {
      this.parent = parent;

      for (int i = 0; i < this.railHover.length; i++) {
         this.railHover[i] = new Spring(0.0F);
      }

      for (int i = 0; i < this.rowHover.length; i++) {
         this.rowHover[i] = new Spring(0.0F);
      }
   }

   private GameSettings gs() {
      return this.field_146297_k.field_71474_y;
   }

   public void func_73866_w_() {
      float fit = Math.max(0.05F, Math.min(this.field_146294_l / 640.0F, this.field_146295_m / 360.0F));
      this.scale = Math.min(Theme.screenScale(fit), 2.6F);
      this.ox = (this.field_146294_l / this.scale - 640.0F) / 2.0F;
      this.oy = (this.field_146295_m / this.scale - 360.0F) / 2.0F;
      this.railX = 14.0F;
      this.railY = 14.0F;
      this.cardX = this.railX + 196.0F + 12.0F;
      this.cardY = 46.0F;
      this.cardWidth = 626.0F - this.cardX;
      this.cardHeight = 360.0F - this.cardY - 14.0F;
      this.doneWidth = 68.0F;
      this.doneHeight = 30.0F;
      this.doneX = 626.0F - this.doneWidth;
      this.doneY = 6.0F;
      this.modsY = 320.0F;
      this.modsHeight = 26.0F;
      this.buildRows(this.category);
      this.lastFrame = 0L;
      this.opening.set(0.0F);
      this.opening.target(1.0F);
      this.scrollSpring.set(this.scrollTarget);
      this.paneAnim.set(1.0F);
   }

   private void selectCategory(int index) {
      if (index != this.category) {
         this.category = index;
         this.buildRows(index);
         this.scrollTarget = 0.0F;
         this.paneAnim.set(0.0F);
         this.paneAnim.to(1.0F, 220.0F, Ease.STANDARD);
      }
   }

   private AndroidSettingsScreen.Row toggle(Options option) {
      return new AndroidSettingsScreen.Row(0, option, null, I18n.func_135052_a(option.func_74378_d(), new Object[0]), null, null);
   }

   private AndroidSettingsScreen.Row cycle(Options option) {
      return new AndroidSettingsScreen.Row(1, option, null, I18n.func_135052_a(option.func_74378_d(), new Object[0]), null, null);
   }

   private AndroidSettingsScreen.Row slider(Options option) {
      return new AndroidSettingsScreen.Row(2, option, null, I18n.func_135052_a(option.func_74378_d(), new Object[0]), null, null);
   }

   private AndroidSettingsScreen.Row volume(SoundCategory category) {
      String name = I18n.func_135052_a("soundCategory." + category.func_147155_a(), new Object[0]);
      return new AndroidSettingsScreen.Row(2, null, category, name, null, null);
   }

   private AndroidSettingsScreen.Row link(String label, String hint, Runnable action) {
      return new AndroidSettingsScreen.Row(3, null, null, label, hint, action);
   }

   private AndroidSettingsScreen.Row action(String label, String hint, Runnable action) {
      return new AndroidSettingsScreen.Row(4, null, null, label, hint, action);
   }

   private void buildRows(int category) {
      this.rows.clear();
      GameSettings settings = this.gs();
      switch (category) {
         case 0:
            this.rows.add(this.slider(Options.FOV));
            this.rows.add(this.slider(Options.GAMMA));
            this.rows.add(this.slider(Options.RENDER_DISTANCE));
            this.rows.add(this.slider(Options.FRAMERATE_LIMIT));
            this.rows.add(this.cycle(Options.GRAPHICS));
            this.rows.add(this.cycle(Options.AMBIENT_OCCLUSION));
            this.rows.add(this.cycle(Options.RENDER_CLOUDS));
            this.rows.add(this.cycle(Options.PARTICLES));
            this.rows.add(this.toggle(Options.VIEW_BOBBING));
            this.rows.add(this.toggle(Options.ENTITY_SHADOWS));
            this.rows.add(this.action("Fullscreen", settings.field_74353_u ? "On" : "Off", this.field_146297_k::func_71352_k));
            break;
         case 1:
            this.rows.add(this.volume(SoundCategory.MASTER));
            this.rows.add(this.volume(SoundCategory.MUSIC));
            this.rows.add(this.volume(SoundCategory.RECORDS));
            this.rows.add(this.volume(SoundCategory.BLOCKS));
            this.rows.add(this.volume(SoundCategory.MOBS));
            this.rows.add(this.volume(SoundCategory.ANIMALS));
            this.rows.add(this.volume(SoundCategory.PLAYERS));
            this.rows.add(this.volume(SoundCategory.WEATHER));
            this.rows.add(this.volume(SoundCategory.AMBIENT));
            break;
         case 2:
            this.rows.add(this.slider(Options.SENSITIVITY));
            this.rows.add(this.toggle(Options.INVERT_MOUSE));
            this.rows.add(this.toggle(Options.TOUCHSCREEN));
            this.rows.add(this.link("Key bindings", "Movement, inventory, chat", () -> this.field_146297_k.func_147108_a(new GuiControls(this, this.gs()))));
            break;
         case 3:
            this.rows.add(this.cycle(Options.CHAT_VISIBILITY));
            this.rows.add(this.slider(Options.CHAT_OPACITY));
            this.rows.add(this.slider(Options.CHAT_SCALE));
            this.rows.add(this.slider(Options.CHAT_WIDTH));
            this.rows.add(this.slider(Options.CHAT_HEIGHT_FOCUSED));
            this.rows.add(this.slider(Options.CHAT_HEIGHT_UNFOCUSED));
            this.rows.add(this.toggle(Options.CHAT_COLOR));
            this.rows.add(this.toggle(Options.CHAT_LINKS));
            this.rows.add(this.toggle(Options.CHAT_LINKS_PROMPT));
            this.rows.add(this.toggle(Options.REDUCED_DEBUG_INFO));
            break;
         default:
            this.rows.add(this.cycle(Options.GUI_SCALE));
            this.rows.add(this.link("Resource packs", "Textures and sounds", () -> this.field_146297_k.func_147108_a(new GuiScreenResourcePacks(this))));
            this.rows.add(this.link("Skin customization", "Cape, jacket, sleeves", () -> this.field_146297_k.func_147108_a(new GuiCustomizeSkin(this))));
            this.rows
               .add(
                  this.link(
                     "Language",
                     this.field_146297_k.func_135016_M().func_135041_c().func_135034_a(),
                     () -> this.field_146297_k.func_147108_a(new GuiLanguage(this, this.gs(), this.field_146297_k.func_135016_M()))
                  )
               );
            this.rows.add(this.toggle(Options.FORCE_UNICODE_FONT));
            this.rows.add(this.toggle(Options.USE_VBO));
      }
   }

   private boolean enabled(AndroidSettingsScreen.Row row) {
      return row.option != null && this.gs().func_74308_b(row.option);
   }

   private String value(AndroidSettingsScreen.Row row) {
      if (row.kind == 4) {
         return UiLanguage.text(row.hint);
      } else if (row.kind == 3) {
         return UiLanguage.text(row.hint);
      } else if (row.sound != null) {
         return Math.round(this.gs().func_151438_a(row.sound) * 100.0F) + "%";
      } else if (row.kind == 1) {
         String text = this.gs().func_74297_c(row.option);
         int separator = text.indexOf(": ");
         return UiLanguage.text(separator > 0 ? text.substring(separator + 2) : text);
      } else {
         float value = this.gs().func_74296_a(row.option);
         if (row.option == Options.FRAMERATE_LIMIT) {
            return value >= 260.0F ? I18n.func_135052_a("options.framerateLimit.max", new Object[0]) : Math.round(value) + " fps";
         } else if (row.option == Options.RENDER_DISTANCE) {
            return UiLanguage.format("%d chunks", Math.round(value));
         } else if (row.option == Options.FOV) {
            return Math.round(value) + "°";
         } else {
            return row.option.func_148267_f() <= 1.001F ? Math.round(value * 100.0F) + "%" : String.valueOf(Math.round(value));
         }
      }
   }

   private float fraction(AndroidSettingsScreen.Row row) {
      return row.sound != null
         ? Material.clamp(this.gs().func_151438_a(row.sound), 0.0F, 1.0F)
         : Material.clamp(row.option.func_148266_c(this.gs().func_74296_a(row.option)), 0.0F, 1.0F);
   }

   private void clickRow(AndroidSettingsScreen.Row row) {
      if (row.kind == 3 || row.kind == 4) {
         row.action.run();
      } else if (row.kind == 0) {
         this.gs().func_74306_a(row.option, 1);
      } else {
         if (row.kind == 1) {
            this.gs().func_74306_a(row.option, 1);
            if (row.option == Options.GUI_SCALE) {
               ScaledResolution resolution = new ScaledResolution(this.field_146297_k);
               this.func_146280_a(this.field_146297_k, resolution.func_78326_a(), resolution.func_78328_b());
            }
         }
      }
   }

   private void setFraction(AndroidSettingsScreen.Row row, float normalized) {
      float value = Material.clamp(normalized, 0.0F, 1.0F);
      if (row.sound != null) {
         this.gs().func_151439_a(row.sound, value);
      } else {
         this.gs().func_74304_a(row.option, row.option.func_148262_d(value));
      }
   }

   public void func_73863_a(int mouseX, int mouseY, float partialTicks) {
      long now = System.nanoTime();
      this.dt = this.lastFrame == 0L ? 16.0F : Math.min(100.0F, (float)(now - this.lastFrame) / 1000000.0F);
      this.lastFrame = now;
      this.opening.update(this.dt);
      this.paneAnim.update(this.dt);
      this.scrollSpring.target(this.scrollTarget);
      this.scrollSpring.update(this.dt);
      this.mx = mouseX / this.scale - this.ox;
      this.my = this.canvasY(mouseY);
      this.updateDrag();
      float enter = Material.clamp(this.opening.value(), 0.0F, 1.0F);
      this.ui.begin();
      MenuBackground.mouse(mouseX, mouseY, this.field_146294_l, this.field_146295_m);
      MenuBackground.draw(this.ui, this.field_146294_l, this.field_146295_m, true);
      this.ui.rect(0.0F, 0.0F, this.field_146294_l, this.field_146295_m, Material.withAlpha(AndroidWallpaper.page(), 0.94F));
      this.ui.push();
      this.ui.scale(this.scale, 0.0F, 0.0F);
      this.ui.translate(this.ox, this.oy);
      this.ui.translate(0.0F, this.openingOffset());
      this.ui.alphaPush(Material.clamp(enter * 1.4F, 0.0F, 1.0F));
      this.drawRail();
      this.drawPane();
      this.ui.alphaPop();
      this.ui.pop();
      SettingsStyle.drawFab(this.ui, true, this.field_146294_l, this.field_146295_m, mouseX, mouseY, this.dt);
      this.ui.end();
   }

   private void drawRail() {
      this.ui.textBaseline(Typeface.HEADLINE_LARGE, UiLanguage.text("Options"), this.railX + 4.0F, 26.0F, AndroidWallpaper.ink(), 0);
      float groupHeight = 52.0F * CATEGORY_LABELS.length;
      this.ui.shadow(this.railX, 50.0F, 196.0F, groupHeight, 24.0F, 1);
      this.ui.rounded(this.railX, 50.0F, 196.0F, groupHeight, 24.0F, AndroidWallpaper.card());

      for (int i = 0; i < CATEGORY_LABELS.length; i++) {
         float y = 50.0F + i * 52.0F;
         boolean selected = i == this.category;
         boolean hovered = this.railHit(i, this.mx, this.my);
         this.railHover[i].target(hovered ? 1.0F : 0.0F);
         this.railHover[i].update(this.dt);
         if (selected) {
            this.ui.rounded(this.railX, y, 196.0F, 52.0F, 20.0F, AndroidWallpaper.primaryContainer());
         } else if (this.railHover[i].value() > 0.01F) {
            this.ui.rounded(this.railX, y, 196.0F, 52.0F, 20.0F, Material.withAlpha(AndroidWallpaper.ink(), 0.05F * this.railHover[i].value()));
         }

         int glyph = selected ? AndroidWallpaper.onPrimaryContainer() : AndroidWallpaper.onSurfaceVariant();
         this.ui
            .circle(
               this.railX + 30.0F,
               y + 26.0F,
               16.0F,
               selected ? Material.withAlpha(AndroidWallpaper.onPrimaryContainer(), 0.12F) : AndroidWallpaper.surfaceHigh()
            );
         this.ui.icon(CATEGORY_ICONS[i], this.railX + 30.0F, y + 26.0F, 17.0F, glyph);
         this.ui
            .text(
               Typeface.BODY_MEDIUM,
               UiLanguage.text(CATEGORY_LABELS[i]),
               this.railX + 54.0F,
               y + 20.0F,
               selected ? AndroidWallpaper.onPrimaryContainer() : AndroidWallpaper.ink(),
               0
            );
         this.ui
            .text(
               Typeface.CAPTION,
               UiLanguage.text(CATEGORY_HINTS[i]),
               this.railX + 54.0F,
               y + 35.0F,
               selected ? Material.withAlpha(AndroidWallpaper.onPrimaryContainer(), 0.7F) : AndroidWallpaper.faintInk(),
               0
            );
      }

      boolean modsHovered = point(this.mx, this.my, this.railX, this.modsY, 196.0F, this.modsHeight);
      this.ui.rounded(this.railX, this.modsY, 196.0F, this.modsHeight, 14.0F, Material.withAlpha(AndroidWallpaper.ink(), modsHovered ? 0.08F : 0.04F));
      this.ui.icon("\ue87b", this.railX + 22.0F, this.modsY + this.modsHeight / 2.0F, 16.0F, AndroidWallpaper.onSurfaceVariant());
      this.ui.text(Typeface.LABEL, UiLanguage.text("Mods"), this.railX + 40.0F, this.modsY + this.modsHeight / 2.0F, AndroidWallpaper.onSurfaceVariant(), 0);
   }

   private void drawPane() {
      float fade = Material.clamp(this.paneAnim.value(), 0.0F, 1.0F);
      this.ui.textBaseline(Typeface.HEADLINE_LARGE, UiLanguage.text(CATEGORY_LABELS[this.category]), this.cardX + 4.0F, 26.0F, AndroidWallpaper.ink(), 0);
      boolean doneHovered = point(this.mx, this.my, this.doneX, this.doneY, this.doneWidth, this.doneHeight);
      this.ui
         .rounded(
            this.doneX,
            this.doneY,
            this.doneWidth,
            this.doneHeight,
            15.0F,
            doneHovered ? AndroidWallpaper.primaryContainer() : Material.mix(AndroidWallpaper.card(), AndroidWallpaper.primaryContainer(), 0.55F)
         );
      this.ui
         .text(
            Typeface.LABEL,
            UiLanguage.text("Done"),
            this.doneX + this.doneWidth / 2.0F,
            this.doneY + this.doneHeight / 2.0F,
            AndroidWallpaper.onPrimaryContainer(),
            1
         );
      this.ui.shadow(this.cardX, this.cardY, this.cardWidth, this.cardHeight, 24.0F, 2);
      this.ui.rounded(this.cardX, this.cardY, this.cardWidth, this.cardHeight, 24.0F, AndroidWallpaper.card());
      this.ui.scissorPush(this.cardX, this.cardY, this.cardWidth, this.viewport());
      this.ui.push();
      this.ui.translate((1.0F - fade) * 14.0F, 0.0F);
      this.ui.alphaPush(fade);
      float y = this.cardY + 6.0F - this.scrollSpring.value();

      for (int i = 0; i < this.rows.size(); i++) {
         AndroidSettingsScreen.Row row = this.rows.get(i);
         float height = row.kind == 2 ? 66.0F : 52.0F;
         if (this.fullyVisible(y, height)) {
            this.drawRow(row, i, y, height);
            float divider = y + height;
            if (i < this.rows.size() - 1 && divider < this.cardY + this.viewport()) {
               this.ui.rect(this.cardX + 20.0F, divider, this.cardWidth - 40.0F, 1.0F, Material.withAlpha(AndroidWallpaper.ink(), 0.07F));
            }
         }

         y += height;
      }

      this.ui.alphaPop();
      this.ui.pop();
      this.ui.scissorPop();
      this.drawScrollbar();
   }

   private void drawRow(AndroidSettingsScreen.Row row, int index, float y, float height) {
      boolean hovered = this.rowHit(y, height, this.mx, this.my);
      Spring hover = this.rowHover[index % this.rowHover.length];
      hover.target(hovered ? 1.0F : 0.0F);
      hover.update(this.dt);
      int ink = AndroidWallpaper.ink();
      if (hover.value() > 0.01F && row.kind != 2) {
         this.ui.rounded(this.cardX + 8.0F, y + 4.0F, this.cardWidth - 16.0F, height - 8.0F, 14.0F, Material.withAlpha(ink, 0.04F * hover.value()));
      }

      float left = this.cardX + 20.0F;
      if (row.kind != 2) {
         this.ui.textBaseline(Typeface.BODY_MEDIUM, UiLanguage.text(row.label), left, y + 26.0F, ink, 0);
         if (row.hint != null && row.kind != 4) {
            this.ui.textBaseline(Typeface.CAPTION, UiLanguage.text(row.hint), left, y + 42.0F, AndroidWallpaper.faintInk(), 0);
         }

         if (row.kind == 0) {
            this.drawSwitch(this.cardX + this.cardWidth - 62.0F, y + height / 2.0F - 13.0F, this.enabled(row));
         } else if (row.kind == 1) {
            this.ui
               .rounded(
                  this.cardX + this.cardWidth - 20.0F - this.chipWidth(row),
                  y + height / 2.0F - 13.0F,
                  this.chipWidth(row),
                  26.0F,
                  13.0F,
                  AndroidWallpaper.surfaceHigh()
               );
            this.ui
               .text(
                  Typeface.LABEL,
                  this.value(row),
                  this.cardX + this.cardWidth - 20.0F - this.chipWidth(row) / 2.0F,
                  y + height / 2.0F,
                  AndroidWallpaper.ink(),
                  1
               );
         } else if (row.kind == 3) {
            this.ui.icon("\ue5cc", this.cardX + this.cardWidth - 30.0F, y + height / 2.0F, 16.0F, AndroidWallpaper.outlineVariant());
         } else if (row.kind == 4) {
            this.ui.text(Typeface.LABEL, this.value(row), this.cardX + this.cardWidth - 20.0F, y + height / 2.0F, AndroidWallpaper.primary(), 2);
         }
      } else {
         this.ui.textBaseline(Typeface.BODY_MEDIUM, UiLanguage.text(row.label), left, y + 26.0F, ink, 0);
         this.ui.textBaseline(Typeface.LABEL, this.value(row), this.cardX + this.cardWidth - 20.0F, y + 26.0F, AndroidWallpaper.softInk(), 2);
         this.drawSlider(left, y + 48.0F, this.cardWidth - 40.0F, this.fraction(row), hover.value() > 0.5F || row == this.dragging);
      }
   }

   private float chipWidth(AndroidSettingsScreen.Row row) {
      return Math.max(52.0F, Typeface.LABEL.width(this.value(row)) + 28.0F);
   }

   private void drawSwitch(float x, float y, boolean on) {
      float w = 44.0F;
      float h = 26.0F;
      float radius = h / 2.0F;
      this.ui.rounded(x, y, w, h, radius, on ? AndroidWallpaper.primary() : trackColor());
      if (!on) {
         this.ui.outline(x, y, w, h, radius, 1.5F, AndroidWallpaper.outlineVariant());
      }

      float knob = on ? 18.0F : 16.0F;
      float cx = on ? x + w - radius : x + radius;
      this.ui.circle(cx, y + radius, knob / 2.0F, on ? AndroidWallpaper.onPrimary() : AndroidWallpaper.outline());
   }

   private static int trackColor() {
      return Material.mix(AndroidWallpaper.surfaceHigh(), AndroidWallpaper.outlineVariant(), 0.55F);
   }

   private void drawSlider(float x, float y, float width, float fraction, boolean active) {
      float track = active ? 5.0F : 4.0F;
      this.ui.rounded(x, y - track / 2.0F, width, track, track / 2.0F, trackColor());
      float filled = Math.max(track, width * fraction);
      this.ui.rounded(x, y - track / 2.0F, filled, track, track / 2.0F, AndroidWallpaper.primary());
      if (active) {
         this.ui.circle(x + width * fraction, y, 12.0F, Material.withAlpha(AndroidWallpaper.primary(), 0.16F));
      }

      this.ui.circle(x + width * fraction, y, active ? 9.0F : 8.0F, AndroidWallpaper.primary());
   }

   private void drawScrollbar() {
      float content = 12.0F;

      for (AndroidSettingsScreen.Row row : this.rows) {
         content += row.kind == 2 ? 66.0F : 52.0F;
      }

      if (!(content <= this.viewport())) {
         float trackHeight = this.viewport() - 24.0F;
         float thumb = Math.max(24.0F, trackHeight * this.viewport() / content);
         float progress = Material.clamp(this.scrollSpring.value() / (content - this.viewport()), 0.0F, 1.0F);
         this.ui
            .rounded(
               this.cardX + this.cardWidth - 6.0F,
               this.cardY + 12.0F + (trackHeight - thumb) * progress,
               3.0F,
               thumb,
               1.5F,
               Material.withAlpha(AndroidWallpaper.ink(), 0.18F)
            );
      }
   }

   private static boolean point(float x, float y, float rx, float ry, float rw, float rh) {
      return x >= rx && y >= ry && x < rx + rw && y < ry + rh;
   }

   private boolean railHit(int index, float x, float y) {
      float top = 50.0F + index * 52.0F;
      return point(x, y, this.railX, top, 196.0F, 52.0F);
   }

   private float viewport() {
      return this.cardHeight - 46.0F;
   }

   private boolean fullyVisible(float y, float height) {
      return y < this.cardY + this.viewport() && y + height > this.cardY;
   }

   private boolean rowHit(float rowY, float height, float x, float y) {
      return this.fullyVisible(rowY, height) && point(x, y, this.cardX, rowY, this.cardWidth, height);
   }

   private AndroidSettingsScreen.Row rowAt(float x, float y) {
      if (!point(x, y, this.cardX, this.cardY, this.cardWidth, this.cardHeight)) {
         return null;
      }

      float rowY = this.cardY + 6.0F - this.scrollSpring.value();

      for (AndroidSettingsScreen.Row row : this.rows) {
         float height = row.kind == 2 ? 66.0F : 52.0F;
         if (this.rowHit(rowY, height, x, y)) {
            return row;
         }

         rowY += height;
      }

      return null;
   }

   private float sliderX() {
      return this.cardX + 20.0F;
   }

   private float sliderWidth() {
      return this.cardWidth - 40.0F;
   }

   private float openingOffset() {
      return (1.0F - Material.clamp(this.opening.value(), 0.0F, 1.0F)) * 26.0F;
   }

   private float canvasY(int mouseY) {
      return mouseY / this.scale - this.oy - this.openingOffset();
   }

   protected void func_73864_a(int mouseX, int mouseY, int button) {
      if (button == 0) {
         if (!SettingsStyle.clickFab(mouseX, mouseY, this.field_146294_l, this.field_146295_m)) {
            float x = mouseX / this.scale - this.ox;
            float y = this.canvasY(mouseY);
            if (point(x, y, this.doneX, this.doneY, this.doneWidth, this.doneHeight)) {
               this.close();
            } else if (point(x, y, this.railX, this.modsY, 196.0F, this.modsHeight)) {
               this.field_146297_k.func_147118_V().func_147682_a(PositionedSoundRecord.func_147674_a(new ResourceLocation("gui.button.press"), 1.0F));
               this.field_146297_k.func_147108_a(new GuiModList(this));
            } else {
               for (int i = 0; i < CATEGORY_LABELS.length; i++) {
                  if (this.railHit(i, x, y)) {
                     this.field_146297_k.func_147118_V().func_147682_a(PositionedSoundRecord.func_147674_a(new ResourceLocation("gui.button.press"), 1.0F));
                     this.selectCategory(i);
                     return;
                  }
               }

               AndroidSettingsScreen.Row row = this.rowAt(x, y);
               if (row != null) {
                  if (row.kind == 2) {
                     this.dragging = row;
                     float fraction = (x - this.sliderX()) / this.sliderWidth();
                     this.setFraction(row, fraction);
                  } else {
                     this.clickRow(row);
                  }
               }
            }
         }
      }
   }

   private void updateDrag() {
      if (this.dragging != null) {
         if (!Mouse.isButtonDown(0)) {
            this.dragging = null;
         } else {
            this.setFraction(this.dragging, (this.mx - this.sliderX()) / this.sliderWidth());
         }
      }
   }

   public void func_146274_d() throws IOException {
      int wheel = Mouse.getEventDWheel();
      super.func_146274_d();
      if (wheel != 0) {
         this.scrollTarget = Math.max(0.0F, Math.min(this.maxScroll(), this.scrollTarget - wheel * 0.55F));
      }
   }

   private float contentHeight() {
      float content = 12.0F;

      for (AndroidSettingsScreen.Row row : this.rows) {
         content += row.kind == 2 ? 66.0F : 52.0F;
      }

      return content;
   }

   private float maxScroll() {
      return Math.max(0.0F, this.contentHeight() - this.viewport());
   }

   protected void func_73869_a(char typedChar, int keyCode) {
      if (keyCode == 1) {
         this.close();
      } else {
         int step = 0;
         if (keyCode == 208) {
            step = 1;
         } else if (keyCode == 200) {
            step = -1;
         }

         if (step != 0) {
            this.scrollTarget = Math.max(0.0F, Math.min(this.maxScroll(), this.scrollTarget + step * 32.0F));
         } else {
            int digit = keyCode - 2;
            if (digit >= 0 && digit < CATEGORY_LABELS.length) {
               this.selectCategory(digit);
            }
         }
      }
   }

   private void close() {
      GuiScreen target = this.parent;
      if (target == null || AndroidScreens.needsWorld(target) && this.field_146297_k.field_71441_e == null) {
         target = (GuiScreen)(this.field_146297_k.field_71441_e != null ? new GuiIngameMenu() : new GuiMainMenu());
      }

      this.field_146297_k.func_147108_a(target);
   }

   public void func_146281_b() {
      this.gs().func_74303_b();
      if (this.field_146297_k.field_71439_g != null) {
         this.gs().func_82879_c();
      }

      Keyboard.enableRepeatEvents(false);
   }

   public void func_73876_c() {
   }

   public boolean func_73868_f() {
      return this.field_146297_k.field_71441_e == null || super.func_73868_f();
   }

   public String[] categoryLabels() {
      return (String[])CATEGORY_LABELS.clone();
   }

   public int rowCount() {
      return this.rows.size();
   }

   public float[] categoryCenter(int index) {
      return new float[]{this.railX + 40.0F, 50.0F + index * 52.0F + 26.0F};
   }

   public float[] rowCenter(int index) {
      float y = this.cardY + 6.0F - this.scrollSpring.value();

      for (int i = 0; i < this.rows.size(); i++) {
         AndroidSettingsScreen.Row row = this.rows.get(i);
         float height = row.kind == 2 ? 66.0F : 52.0F;
         if (i == index) {
            return new float[]{this.cardX + 40.0F, y + height / 2.0F};
         }

         y += height;
      }

      return new float[]{this.cardX + 40.0F, this.cardY + 28.0F};
   }

   public float[] sliderPoint(int index, float fraction) {
      float y = this.cardY + 6.0F - this.scrollSpring.value();

      for (int i = 0; i < this.rows.size(); i++) {
         AndroidSettingsScreen.Row row = this.rows.get(i);
         float height = row.kind == 2 ? 66.0F : 52.0F;
         if (i == index) {
            return new float[]{this.sliderX() + this.sliderWidth() * fraction, y + 48.0F};
         }

         y += height;
      }

      return new float[]{this.sliderX(), this.cardY + 48.0F};
   }

   public float scroll() {
      return this.scrollTarget;
   }

   private static final class Row {
      final int kind;
      final Options option;
      final SoundCategory sound;
      final String label;
      final String hint;
      final Runnable action;

      Row(int kind, Options option, SoundCategory sound, String label, String hint, Runnable action) {
         this.kind = kind;
         this.option = option;
         this.sound = sound;
         this.label = label;
         this.hint = hint;
         this.action = action;
      }
   }
}
