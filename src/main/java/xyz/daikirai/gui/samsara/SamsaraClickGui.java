package xyz.daikirai.gui.samsara;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.regex.Pattern;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import org.lwjgl.input.Mouse;
import xyz.daikirai.client.ClientConfig;
import xyz.daikirai.client.UiLanguage;
import xyz.daikirai.gui.BindComponent;
import xyz.daikirai.gui.ColorEditor;
import xyz.daikirai.gui.HudPositionEditor;
import xyz.daikirai.gui.VisualPreview;
import xyz.daikirai.gui.onyx.Icons;
import xyz.daikirai.gui.onyx.hud.HudPass;
import xyz.daikirai.gui.onyx.material.Material;
import xyz.daikirai.gui.onyx.material.Scheme;
import xyz.daikirai.gui.onyx.material.Theme;
import xyz.daikirai.gui.onyx.render.Anim;
import xyz.daikirai.gui.onyx.render.Blur;
import xyz.daikirai.gui.onyx.render.ClickGuiBlur;
import xyz.daikirai.gui.onyx.render.Ease;
import xyz.daikirai.gui.onyx.render.Typeface;
import xyz.daikirai.gui.onyx.render.UI;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.ClickGuiModule;
import xyz.daikirai.module.HudModule;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.ProfileManagerModule;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.ColorSetting;
import xyz.daikirai.module.setting.DescriptionSetting;
import xyz.daikirai.module.setting.Setting;
import xyz.daikirai.module.setting.SliderSetting;

public final class SamsaraClickGui extends GuiScreen implements VisualPreview.Owner {
   private static final float COL_W = 152.0F;
   private static final float COL_GAP = 8.0F;
   private static final float PREVIEW_SPACE = 196.0F;
   private static final float HEADER_H = 21.5F;
   private static final float ROW_H = 20.0F;
   private static final float FOOTER = 7.0F;
   private static final float PAD = 10.0F;
   private static final float COLUMN_RADIUS = 7.0F;
   private static final float COLUMN_TINT = 0.76F;
   private static final float HUD_CONTROL_SIZE = 32.0F;
   private static final Typeface.Style COLUMN_TITLE = Typeface.custom(9.0F, 10.5F, 21.5F, true);
   private static final Typeface.Style COLUMN_TEXT = Typeface.custom(9.0F, 9.4F, 20.0F, true);
   private static final Pattern ACRONYM_BOUNDARY = Pattern.compile("([A-Z]+)([A-Z][a-z])");
   private static final Pattern WORD_BOUNDARY = Pattern.compile("([a-z0-9])([A-Z])");
   private static final String[] GROUPS = new String[]{"Combat", "Movement", "Player", "Visual", "Misc", "Profiles"};
   private static final Comparator<Module> MODULE_ORDER = Comparator.comparing(SamsaraClickGui::moduleLabel, String.CASE_INSENSITIVE_ORDER);
   private final ClickGuiModule launcher;
   private final UI ui = new UI();
   private final SamsaraProfilesPane profilesPane = new SamsaraProfilesPane();
   private final SamsaraClickGui.Pane[] columns = new SamsaraClickGui.Pane[5];
   private final List<SamsaraClickGui.Pane> columnOrder = new ArrayList<>();
   private final SamsaraClickGui.Pane primary = new SamsaraClickGui.Pane(-1);
   private final SamsaraClickGui.Pane secondary = new SamsaraClickGui.Pane(-1);
   private final List<SamsaraClickGui.Pane> visible = new ArrayList<>();
   private final Map<Module, Anim> expansions = new IdentityHashMap<>();
   private final Map<Module, Anim> toggles = new IdentityHashMap<>();
   private final Properties positions = new Properties();
   private GuiTextField search;
   private int searchWidth;
   private float searchX;
   private float searchY;
   private String query = "";
   private int category;
   private int layout = -1;
   private boolean attached;
   private boolean positionsRead;
   private boolean positionDirty;
   private long openedAt;
   private long lastFrame;
   private float delta;
   private float scale;
   private float animationScale;
   private float logicalW;
   private float logicalH;
   private float mouseX;
   private float mouseY;
   private float horizontal;
   private float horizontalMax;
   private float windowX;
   private float windowY;
   private float windowW;
   private float windowH;
   private boolean draggingWindow;
   private SamsaraClickGui.Pane draggingPane;
   private SamsaraClickGui.Pane scrollingPane;
   private float dragX;
   private float dragY;
   private float scrollbarGrab;
   private Module binding;
   private Module focusModule;
   private Module previewed;
   private final VisualPreview preview = new VisualPreview();
   private SamsaraClickGui.Entry slider;
   private SamsaraClickGui.Pane sliderPane;
   private SliderSetting menuSetting;
   private SamsaraClickGui.Pane menuPane;
   private float menuScroll;
   private SamsaraClickGui.Menu menu;
   private float toolbarY;
   private float toolbarX;
   private float hudX;
   private float hudY;
   private float profilesX;
   private static final Setting BIND = new Setting("Bind");

   public SamsaraClickGui(ClickGuiModule launcher) {
      this.launcher = launcher;

      for (int i = 0; i < this.columns.length; i++) {
         this.columns[i] = new SamsaraClickGui.Pane(i);
         this.columnOrder.add(this.columns[i]);
      }
   }

   public void func_73866_w_() {
      super.func_73866_w_();
      if (!this.attached) {
         this.openedAt = System.nanoTime();
         this.attached = true;
      }

      this.lastFrame = 0L;
      this.loadPositions();
      this.search = new GuiTextField(0, this.field_146289_q, 0, 0, 160, 19);
      this.search.func_146203_f(64);
      this.search.func_146185_a(false);
      this.search.func_146180_a(this.query);
      this.searchWidth = 160;
   }

   public void func_73876_c() {
      this.launcher.updateScreenStyle(this);
      if (this.field_146297_k.field_71462_r == this && this.search != null) {
         this.search.func_146178_a();
      }
   }

   public void resumeAfterOverlay() {
      if (this.openedAt != 0L) {
         this.attached = true;
      }
   }

   public void func_146281_b() {
      this.preview.close();
      this.savePositions();
      this.attached = false;
      this.profilesPane.onClose();
      this.binding = null;
      this.clearDrag();
      this.closeMenu();
   }

   public boolean func_73868_f() {
      return false;
   }

   public void func_73863_a(int x, int y, float partialTicks) {
      if (!ClickGuiBlur.finishClosing(this)) {
         long now = System.nanoTime();
         this.delta = this.lastFrame == 0L ? 16.0F : Math.min(50.0F, (float)(now - this.lastFrame) / 1000000.0F);
         this.lastFrame = now;
         ClickGuiModule.sync();
         Scheme scheme = Theme.scheme();
         boolean columnsLayout = this.launcher.samsaraLayout() == 0;
         boolean glass = this.launcher.samsaraGlass();
         if (columnsLayout || glass) {
            Blur.prepare();
         }

         float visibility = ClickGuiBlur.visibility(this);
         if (columnsLayout) {
            this.drawScrim(scheme, 0.085F * visibility);
         }

         HudPass.render(partialTicks);
         if (!columnsLayout) {
            this.drawScrim(scheme, (glass ? 0.16F : 0.33F) * visibility);
         }

         float elapsed = (float)(now - this.openedAt) / 1000000.0F;
         this.updateLayout();
         this.unproject(x, y);
         SamsaraClickGui.Palette palette = this.palette(scheme);
         float alpha = ClickGuiBlur.enabled(this) ? 1.0F : Math.min(1.0F, elapsed / 140.0F);
         ClickGuiBlur.draw(this, () -> this.drawPanels(scheme, columnsLayout, glass, palette, alpha));
      }
   }

   private void drawPanels(Scheme scheme, boolean columnsLayout, boolean glass, SamsaraClickGui.Palette palette, float alpha) {
      this.ui.begin();
      this.ui.push();
      this.ui.alphaPush(alpha);
      this.ui.scale(this.animationScale, this.field_146294_l / 2.0F, this.field_146295_m / 2.0F);
      this.ui.scale(this.scale, 0.0F, 0.0F);

      try {
         if (this.layout != 0) {
            this.drawWindow(palette, glass);
         }

         for (SamsaraClickGui.Pane pane : this.visible) {
            this.drawPane(pane, palette);
         }

         if (columnsLayout) {
            this.profilesPane.draw(this.ui, this.mouseX, this.mouseY, palette);
         }

         this.drawToolbar(palette);
         this.drawPreview(scheme);
         if (this.menu != null) {
            this.drawMenu(palette);
         }
      } finally {
         this.ui.alphaPop();
         this.ui.pop();
         this.ui.end();
      }
   }

   @Override
   public Module previewModule() {
      Anim expansion = this.expansions.get(this.previewed);
      if (expansion != null && !(expansion.target() <= 0.0F)) {
         for (SamsaraClickGui.Pane pane : this.visible) {
            for (SamsaraClickGui.Entry row : pane.entries) {
               if (row.module == this.previewed) {
                  return this.previewed;
               }
            }
         }

         return null;
      } else {
         return null;
      }
   }

   private void drawPreview(Scheme scheme) {
      Module selected = this.previewModule();
      if (!VisualPreview.supports(selected)) {
         this.preview.close();
      } else {
         if (this.layout != 0) {
            this.preview.draw(this.ui, scheme, selected, this.windowX, this.windowY, this.windowW, this.windowH, this.logicalW, this.logicalH, this.delta);
         } else {
            SamsaraClickGui.Pane pane = this.columns[group(selected)];
            this.preview.draw(this.ui, scheme, selected, 0.0F, pane.y, this.logicalW - 196.0F, pane.h + pane.header, this.logicalW, this.logicalH, this.delta);
         }
      }
   }

   private void updateLayout() {
      int selected = this.launcher.samsaraLayout();
      if (this.layout != selected) {
         this.clearDrag();
         this.closeMenu();
         this.profilesPane.onClose();
         this.binding = null;
         this.layout = selected;
         this.primary.scroll = this.secondary.scroll = 0.0F;
         if (this.layout == 0 && this.category == 5) {
            this.category = 0;
         }
      }

      Anim expanded = this.expansions.get(this.previewed);
      boolean side = VisualPreview.supports(this.previewed)
         && expanded != null
         && expanded.target() > 0.0F
         && shown(this.previewed)
         && (this.layout == 0 ? this.columns[group(this.previewed)].open : this.matchesSearch(this.previewed, this.query.toLowerCase(Locale.ROOT).trim()));
      float baseWidth = side ? 795.0F : 500.0F;
      float fit;
      if (this.layout == 0) {
         float dockWidth = 196.0F + (this.columns.length + 1) * 116 + this.columns.length * 8.0F + 60.0F;
         fit = side ? Math.min(1.25F, this.field_146294_l / dockWidth) : 1.25F;
      } else {
         fit = Math.min((this.field_146294_l - 14.0F) / baseWidth, (this.field_146295_m - 14.0F) / 343.0F);
      }

      this.scale = Math.max(0.2F, Math.min(this.launcher.samsaraScale(), fit));
      this.logicalW = this.field_146294_l / this.scale;
      this.logicalH = this.field_146295_m / this.scale;
      double seconds = Math.max(0.0, (System.nanoTime() - this.openedAt) / 1.0E9);
      this.animationScale = !ClickGuiBlur.enabled(this) && !(seconds >= 0.32)
         ? 1.0F + (float)(0.18 * Math.exp(-17.0 * seconds) * Math.cos(23.0 * seconds))
         : 1.0F;
      this.visible.clear();
      List<Module> modules = new ArrayList<>(ModuleManager.modules);
      modules.sort(MODULE_ORDER);

      for (Module module : new ArrayList<>(this.expansions.keySet())) {
         if (!modules.contains(module)) {
            this.expansions.remove(module);
         }
      }

      for (Module module : new ArrayList<>(this.toggles.keySet())) {
         if (!modules.contains(module)) {
            this.toggles.remove(module);
         }
      }

      if (this.layout == 0) {
         this.layoutColumns(modules, side);
      } else {
         this.layoutWindow(modules);
      }

      this.focusEntry();
      this.rebuildMenu();
   }

   private void layoutColumns(List<Module> modules, boolean side) {
      int dockSlots = this.columns.length + 1;
      float columnsW = side ? this.logicalW - 196.0F : this.logicalW;
      float margin = Math.min(30.0F, columnsW * 0.032F);
      float room = columnsW - margin * 2.0F;
      float fitted = (room - (dockSlots - 1) * 8.0F) / dockSlots;
      float colW = Math.min(room, clamp(fitted, 116.0F, 152.0F));
      float top = Math.max(16.0F, this.logicalH * 0.095F);
      float bottomRoom = Math.max(28.0F, this.logicalH * 0.09F);
      this.horizontalMax = Math.max(0.0F, margin * 2.0F + dockSlots * colW + (dockSlots - 1) * 8.0F - columnsW);
      this.horizontal = clamp(this.horizontal, 0.0F, this.horizontalMax);

      for (SamsaraClickGui.Pane pane : this.columnOrder) {
         pane.w = colW;
         pane.x = clamp(
            this.position(pane.id(), "x", margin + pane.group * (colW + 8.0F)) - this.horizontal,
            4.0F - this.horizontalMax,
            Math.max(4.0F, columnsW - colW - 4.0F + this.horizontalMax)
         );
         pane.y = clamp(this.position(pane.id(), "y", top), 8.0F, Math.max(8.0F, this.logicalH - 21.5F - 20.0F - bottomRoom));
         pane.header = 21.5F;
         pane.entries.clear();
         float content = 0.0F;
         if (pane.open) {
            for (Module module : modules) {
               if (shown(module) && group(module) == pane.group) {
                  content = this.append(pane, module, content);
               }
            }
         }

         float cap = Math.max(20.0F, this.logicalH - pane.y - 21.5F - bottomRoom);
         pane.h = pane.open ? Math.min(cap, content + 7.0F) : 0.0F;
         pane.finish(content);
         this.visible.add(pane);
      }

      this.profilesPane.bounds(margin + this.columns.length * (colW + 8.0F) - this.horizontal, top, colW, this.logicalH - top - bottomRoom);
      this.hudX = this.logicalW - 42.0F;
      this.hudY = this.logicalH - 42.0F;
      this.toolbarX = this.hudX - 76.0F;
      this.toolbarY = this.hudY + 7.5F;
   }

   private void layoutWindow(List<Module> modules) {
      this.windowW = Math.min(this.layout == 1 ? 500.0F : 530.0F, this.logicalW - 8.0F);
      this.windowH = Math.min(this.layout == 1 ? 343.0F : 365.0F, this.logicalH - 8.0F);
      this.windowX = clamp(this.position(this.windowId(), "x", (this.logicalW - this.windowW) / 2.0F), 4.0F, this.logicalW - this.windowW - 4.0F);
      this.windowY = clamp(this.position(this.windowId(), "y", (this.logicalH - this.windowH) / 2.0F), 4.0F, this.logicalH - this.windowH - 4.0F);
      this.toolbarX = this.windowX + 9.0F;
      this.toolbarY = this.windowY + 5.0F;
      float left = this.windowX + 114.0F;
      float room = this.windowX + this.windowW - left - 9.0F;
      float columnW = this.layout == 1 ? (room - 7.0F) / 2.0F : room;
      this.initWindowPane(this.primary, left, columnW);
      if (this.layout == 1) {
         this.initWindowPane(this.secondary, left + columnW + 7.0F, columnW);
      }

      float first = 0.0F;
      float second = 0.0F;
      int index = 0;
      String needle = this.query.toLowerCase(Locale.ROOT).trim();

      for (Module module : modules) {
         if (shown(module) && this.matchesSearch(module, needle)) {
            if (this.layout == 1 && index++ % 2 == 1) {
               second = this.append(this.secondary, module, second);
            } else {
               first = this.append(this.primary, module, first);
            }
         }
      }

      float content = Math.max(first, second);
      this.primary.finish(content);
      this.visible.add(this.primary);
      if (this.layout == 1) {
         this.secondary.finish(content);
         this.secondary.scroll = this.primary.scroll;
         this.visible.add(this.secondary);
      }

      int wantedWidth = Math.max(1, Math.round(room - 12.0F));
      if (this.searchWidth != wantedWidth) {
         boolean focused = this.search.func_146206_l();
         this.search = new GuiTextField(0, this.field_146289_q, 0, 0, wantedWidth, 19);
         this.search.func_146203_f(64);
         this.search.func_146185_a(false);
         this.search.func_146180_a(this.query);
         this.search.func_146195_b(focused);
         this.searchWidth = wantedWidth;
      }

      this.searchX = left;
      this.searchY = this.windowY + 29.0F;
      this.search.field_146209_f = Math.round(this.searchX + 6.0F);
      this.search.field_146210_g = Math.round(this.searchY + 5.0F);
   }

   private boolean matchesSearch(Module module, String needle) {
      return needle.isEmpty()
         ? group(module) == this.category
         : moduleLabel(module).toLowerCase(Locale.ROOT).contains(needle) || module.getName().toLowerCase(Locale.ROOT).contains(needle);
   }

   private void initWindowPane(SamsaraClickGui.Pane pane, float x, float w) {
      pane.entries.clear();
      pane.x = x;
      pane.y = this.windowY + 54.0F;
      pane.w = w;
      pane.h = this.windowH - 63.0F;
      pane.header = 0.0F;
   }

   private float append(SamsaraClickGui.Pane pane, Module module, float y) {
      float rowHeight = this.layout == 1 ? 28.0F : 20.0F;
      pane.entries.add(new SamsaraClickGui.Entry(module, null, y, rowHeight, y + rowHeight));
      y += rowHeight;
      Anim anim = this.expansions.get(module);
      if (anim != null) {
         anim.update(this.delta);
         float clip = y;
         List<Setting> settings = module.getSettings();

         for (Setting setting : settings) {
            clip += height(setting);
         }

         clip = y + (clip - y + (module.canBeBound() ? 20.0F : 0.0F)) * anim.value();
         if (clip > y) {
            for (Setting setting : settings) {
               float h = height(setting);
               if (y >= clip) {
                  break;
               }

               pane.entries.add(new SamsaraClickGui.Entry(module, setting, y, h, Math.min(y + h, clip)));
               y += h;
            }

            if (y < clip && module.canBeBound()) {
               pane.entries.add(new SamsaraClickGui.Entry(module, BIND, y, 20.0F, Math.min(y + 20.0F, clip)));
            }

            y = clip;
         } else if (anim.isDone() && anim.target() == 0.0F) {
            this.expansions.remove(module);
         }
      }

      return y + (this.layout == 0 ? 0 : 5);
   }

   private static float height(Setting s) {
      if (s instanceof SliderSetting) {
         return ((SliderSetting)s).isMode() ? 39.0F : 23.0F;
      } else {
         return s instanceof DescriptionSetting ? 22.0F : 20.0F;
      }
   }

   private static boolean shown(Module module) {
      return !module.isHidden() || module == ModuleManager.gui;
   }

   private static int group(Module module) {
      switch (module.moduleCategory()) {
         case combat:
            return 0;
         case movement:
            return 1;
         case player:
            return 2;
         case render:
            return 3;
         case profiles:
            return 5;
         default:
            return 4;
      }
   }

   private void drawScrim(Scheme scheme, float opacity) {
      if (!Theme.translucent()) {
         func_73734_a(0, 0, this.field_146294_l, this.field_146295_m, Material.withAlpha(scheme.scrim, opacity));
      }
   }

   private SamsaraClickGui.Palette palette(Scheme scheme) {
      boolean translucent = Theme.translucent();
      boolean dark = Theme.dark() && !translucent;
      int text = translucent ? scheme.inverseOnSurface : scheme.onSurface;
      int muted = translucent ? Material.mix(text, -1, 0.3F) : scheme.onSurfaceVariant;
      int accent = translucent ? scheme.inversePrimary : scheme.primary;
      int onAccent = translucent ? -1 : scheme.onPrimary;
      int enabled = dark ? scheme.primary : scheme.primaryContainer;
      int onEnabled = dark ? scheme.onPrimary : (translucent ? text : scheme.onPrimaryContainer);
      return new SamsaraClickGui.Palette(
         scheme.surfaceContainerHigh | 0xFF000000,
         Material.withAlpha(scheme.surfaceContainer, this.layout == 0 ? 0.85F : 0.97F),
         enabled,
         accent,
         onEnabled,
         onAccent,
         text,
         muted,
         scheme.surfaceContainerHighest | 0xFF000000,
         translucent ? Material.withAlpha(text, 0.26F) : scheme.outlineVariant,
         translucent ? Material.withAlpha(text, 0.55F) : scheme.outline
      );
   }

   private void drawWindow(SamsaraClickGui.Palette p, boolean glass) {
      if (!Theme.translucent()) {
         this.ui.shadow(this.windowX, this.windowY, this.windowW, this.windowH, 12.0F, 3);
      }

      if (glass && Blur.ready()) {
         this.ui.frost(this.windowX, this.windowY, this.windowW, this.windowH, 12.0F, p.body | 0xFF000000, 0.62F);
      } else {
         this.ui.rounded(this.windowX, this.windowY, this.windowW, this.windowH, 12.0F, p.body);
      }

      this.ui.rounded(this.windowX + 7.0F, this.windowY + 28.0F, 101.0F, this.windowH - 35.0F, 8.0F, p.header);

      for (int i = 0; i < GROUPS.length; i++) {
         float y = this.navY(i);
         if (i == this.category && this.query.isEmpty()) {
            this.ui.rounded(this.windowX + 12.0F, y, 91.0F, 23.0F, 6.0F, p.enabled);
         }

         String label = this.groupLabel(i);
         this.ui.text(Typeface.LABEL, label, this.windowX + 20.0F, y + 11.5F, i == this.category && this.query.isEmpty() ? p.onEnabled : p.text, 0);
      }

      this.ui.rounded(this.searchX, this.searchY, this.searchWidth + 12, 19.0F, 6.0F, p.field);
      if (!this.search.func_146206_l() && this.query.isEmpty()) {
         this.ui.text(Typeface.LABEL, label("Search..."), this.searchX + 6.0F, this.searchY + 9.5F, p.text, 0);
      } else {
         this.search.func_146193_g(p.text & 16777215);
         this.search.func_146194_f();
      }

      if (this.primary.entries.isEmpty() && (this.layout != 1 || this.secondary.entries.isEmpty())) {
         this.ui.text(Typeface.LABEL, label("No modules match"), this.primary.x + 6.0F, this.primary.y + 11.0F, p.text, 0);
      }
   }

   private float navY(int group) {
      return this.windowY + 37.0F + 27 * group;
   }

   private void drawToolbar(SamsaraClickGui.Palette p) {
      if (this.layout == 0) {
         this.toolbarButton(label("Click GUI"), this.toolbarX, 68.0F, p);
         if (this.field_146297_k.field_71441_e != null) {
            boolean hover = inside(this.mouseX, this.mouseY, this.hudX, this.hudY, 32.0F, 32.0F);
            this.ui.rounded(this.hudX, this.hudY, 32.0F, 32.0F, 10.0F, hover ? p.accent : p.header);
            this.ui.icon("\ue3c9", this.hudX + 16.0F, this.hudY + 16.0F, 16.0F, hover ? p.onAccent : p.accent);
         }

         if (this.horizontalMax > 1.0F) {
            this.ui.rounded(10.0F, this.hudY, 56.0F, 32.0F, 10.0F, p.header);
            int leftInk = this.horizontal > 0.0F ? p.accent : p.scrollbar;
            int rightInk = this.horizontal < this.horizontalMax ? p.accent : p.scrollbar;
            this.ui.icon("\ue5cb", 24.0F, this.hudY + 16.0F, 14.0F, leftInk);
            this.ui.icon("\ue5cc", 52.0F, this.hudY + 16.0F, 14.0F, rightInk);
         }
      } else {
         this.hudX = this.toolbarX + 72.0F;
         this.profilesX = this.hudX + 38.0F;
         this.toolbarButton(label("Click GUI"), this.toolbarX, 68.0F, p);
         this.toolbarButton("HUD", this.hudX, 34.0F, p);
         this.toolbarButton(label("Profiles"), this.profilesX, 57.0F, p);
      }
   }

   private void toolbarButton(String text, float x, float w, SamsaraClickGui.Palette p) {
      this.ui.rounded(x, this.toolbarY, w, 17.0F, 5.0F, inside(this.mouseX, this.mouseY, x, this.toolbarY, w, 17.0F) ? p.field : p.header);
      this.ui.text(Typeface.CAPTION, this.ui.truncate(Typeface.CAPTION, text, w - 8.0F), x + w / 2.0F, this.toolbarY + 8.5F, p.text, 1);
   }

   private void drawPane(SamsaraClickGui.Pane pane, SamsaraClickGui.Palette p) {
      float bodyY = pane.body();
      if (this.layout == 0) {
         float surfaceHeight = pane.header + pane.h;
         if (Blur.ready()) {
            this.ui.frost(pane.x, pane.y, pane.w, surfaceHeight, 7.0F, p.body | 0xFF000000, 0.76F);
         } else {
            this.ui.rounded(pane.x, pane.y, pane.w, surfaceHeight, 7.0F, p.body);
         }

         float bottomRadius = pane.h > 0.0F ? 0.0F : 7.0F;
         this.ui.roundedCorners(pane.x, pane.y, pane.w, pane.header, 7.0F, 7.0F, bottomRadius, bottomRadius, Material.withAlpha(p.header, 0.58F));
         this.ui.text(COLUMN_TITLE, this.groupLabel(pane.group), pane.x + 10.0F, pane.y + 10.75F, p.text, 0);
         if (pane.h <= 0.0F) {
            return;
         }

         this.ui.rect(pane.x + 10.0F, bodyY - 1.0F, pane.w - 20.0F, 1.0F, Material.withAlpha(p.accent, 0.23F));
      }

      this.ui.scissorPush(pane.x + 1.0F, bodyY, pane.w - 2.0F, pane.viewHeight());

      for (SamsaraClickGui.Entry e : pane.entries) {
         float y = bodyY + e.top - pane.scroll;
         float bottom = bodyY + e.clipBottom - pane.scroll;
         if (!(bottom <= bodyY) && !(y >= bodyY + pane.viewHeight())) {
            if (e.clipBottom < e.top + e.height) {
               this.ui.scissorPush(pane.x, y, pane.w, bottom - y);
            }

            this.drawEntry(pane, e, y, p);
            if (e.clipBottom < e.top + e.height) {
               this.ui.scissorPop();
            }
         }
      }

      this.ui.scissorPop();
      if (pane.maxScroll > 0.0F && (this.layout != 1 || pane == this.secondary)) {
         this.ui.rounded(pane.x + pane.w - 3.5F, bodyY + pane.thumbTop(), 2.5F, pane.thumbHeight(), 1.25F, p.scrollbar);
      }
   }

   private void drawEntry(SamsaraClickGui.Pane pane, SamsaraClickGui.Entry e, float y, SamsaraClickGui.Palette p) {
      float x = pane.x;
      float center = y + e.height / 2.0F;
      float room = pane.w - 20.0F;
      boolean hover = this.menu == null
         && this.topPane() == pane
         && inside(
            this.mouseX,
            this.mouseY,
            x,
            Math.max(y, pane.body()),
            pane.w,
            Math.min(pane.body() + pane.viewHeight(), pane.body() + e.clipBottom - pane.scroll) - Math.max(y, pane.body())
         );
      if (e.setting == null) {
         Anim toggle = this.toggles.computeIfAbsent(e.module, ignored -> new Anim(e.module.isEnabled() ? 1.0F : 0.0F));
         toggle.to(e.module.isEnabled() ? 1.0F : 0.0F, 125.0F, Ease.DECELERATE);
         toggle.update(this.delta);
         float active = toggle.value();
         int fill = active > 0.0F ? Material.withAlpha(p.enabled, active) : Material.withAlpha(p.text, hover ? 0.12F : 0.06F);
         if (this.layout == 0) {
            if (active > 0.0F || hover) {
               this.ui.roundedCorners(x, y, pane.w, e.height, 0.0F, 0.0F, 0.0F, 0.0F, fill, true, true);
            }
         } else {
            this.ui.rounded(x + 1.0F, y, pane.w - 2.0F, e.height, 5.0F, fill);
         }

         Anim expansion = this.expansions.get(e.module);
         if (this.layout != 0 && (!e.module.getSettings().isEmpty() || e.module.canBeBound())) {
            this.chevron(x + pane.w - 11.0F, center, expansion != null && expansion.target() > 0.0F, p.text);
            room -= 9.0F;
         }

         String name = this.binding == e.module ? label("Press a key...") : moduleLabel(e.module);
         if (this.layout == 0) {
            name = WORD_BOUNDARY.matcher(ACRONYM_BOUNDARY.matcher(name).replaceAll("$1 $2")).replaceAll("$1 $2");
         }

         this.text(name, x + 10.0F, center, room, Material.mix(p.text, p.onEnabled, active));
      } else if (e.setting == BIND) {
         this.text(label("Bind"), x + 10.0F, center, room * 0.45F, p.text);
         String key = BindComponent.keyName(e.module.getKeycode());
         this.value(
            this.binding == e.module ? label("Press a key...") : (key == null ? label("None") : key), x + pane.w - 10.0F, center, room * 0.55F, p.accent
         );
      } else if (e.setting instanceof DescriptionSetting) {
         this.text(settingLabel(e.setting.getName()), x + 10.0F, center, room, p.text);
      } else if (e.setting instanceof SliderSetting) {
         SliderSetting setting = (SliderSetting)e.setting;
         if (setting.isMode()) {
            this.text(settingLabel(setting.getName()), x + 10.0F, y + 8.0F, room, p.text);
            this.ui.rounded(x + 10.0F - 2.0F, y + 16.0F, room + 4.0F, 20.0F, 3.0F, p.field);
            this.ui.rect(x + 10.0F - 1.0F, y + 35.0F, room + 2.0F, 1.0F, p.accent);
            this.text(settingLabel(setting.getDisplay(false)), x + 10.0F + 4.0F, y + 26.0F, room - 15.0F, p.text);
            this.chevron(x + pane.w - 10.0F - 3.0F, y + 26.0F, this.menuSetting == setting, p.text);
         } else {
            this.text(settingLabel(setting.getName()), x + 10.0F, y + 7.0F, room * 0.66F, p.text);
            this.value(UiLanguage.text(setting.getDisplay(false)), x + pane.w - 10.0F, y + 7.0F, room * 0.34F, p.text);
            double range = setting.getMax() - setting.getMin();
            float fraction = range <= 0.0 ? 0.0F : clamp((float)((setting.getInput() - setting.getMin()) / range), 0.0F, 1.0F);
            this.ui.rounded(x + 10.0F, y + 15.0F, room, 2.5F, 1.25F, p.track);
            if (fraction > 0.0F) {
               this.ui.rounded(x + 10.0F, y + 15.0F, room * fraction, 2.5F, 1.25F, p.accent);
            }

            this.ui.circle(x + 10.0F + room * fraction, y + 16.25F, 4.0F, p.accent);
         }
      } else {
         if (e.setting instanceof ButtonSetting) {
            ButtonSetting button = (ButtonSetting)e.setting;
            this.text(settingLabel(button.getName()), x + 10.0F, center, room - 31.0F, p.text);
            float right = x + pane.w - 10.0F;
            if (button instanceof ColorSetting) {
               this.ui.rounded(right - 21.0F, center - 5.0F, 21.0F, 10.0F, 3.0F, ((ColorSetting)button).color());
            } else if (button.isMethodButton()) {
               this.chevron(right - 3.0F, center, true, p.accent);
            } else {
               boolean on = button.isToggled();
               this.ui.rounded(right - 26.0F, center - 7.0F, 26.0F, 14.0F, 7.0F, on ? p.accent : p.track);
               this.ui.circle(right - (on ? 7 : 19), center, 4.0F, on ? p.onAccent : p.text);
            }
         }
      }
   }

   private void chevron(float x, float y, boolean expanded, int color) {
      this.ui.text(Typeface.CAPTION, expanded ? "−" : "+", x, y, color, 1);
   }

   private void text(String text, float x, float y, float w, int color) {
      Typeface.Style style = this.layout == 0 ? COLUMN_TEXT : Typeface.LABEL;
      this.ui.text(style, this.ui.truncate(style, text, w), x, y, color, 0);
   }

   private void value(String text, float x, float y, float w, int color) {
      this.ui.text(Typeface.CAPTION, this.ui.truncate(Typeface.CAPTION, text, w), x, y, color, 2);
   }

   private void rebuildMenu() {
      if (this.menuSetting != null && this.visible.contains(this.menuPane)) {
         for (SamsaraClickGui.Entry item : this.menuPane.entries) {
            if (item.setting == this.menuSetting) {
               float y = this.menuPane.body() + item.top - this.menuPane.scroll + 16.0F;
               if (!(y < this.menuPane.body()) && !(y + 20.0F > this.menuPane.body() + this.menuPane.viewHeight())) {
                  float total = this.menuSetting.options.length * 20.0F;
                  float below = this.logicalH - y - 24.0F;
                  float above = y - 4.0F;
                  boolean upward = below < Math.min(total, 105.0F) && above > below;
                  float h = Math.min(total, Math.min(150.0F, upward ? above : below));
                  if (!(h < 20.0F)) {
                     this.menu = new SamsaraClickGui.Menu(this.menuPane.x + 10.0F - 2.0F, upward ? y - h : y + 20.0F, this.menuPane.w - 20.0F + 4.0F, h);
                     this.menuScroll = clamp(this.menuScroll, 0.0F, total - h);
                     return;
                  }
               }
               break;
            }
         }

         this.closeMenu();
      } else {
         this.closeMenu();
      }
   }

   private void drawMenu(SamsaraClickGui.Palette p) {
      this.ui.shadow(this.menu.x, this.menu.y, this.menu.w, this.menu.h, 3.0F, 2);
      this.ui.rounded(this.menu.x, this.menu.y, this.menu.w, this.menu.h, 3.0F, p.field | 0xFF000000);
      this.ui.scissorPush(this.menu.x, this.menu.y, this.menu.w, this.menu.h);

      for (int i = 0; i < this.menuSetting.options.length; i++) {
         float y = this.menu.y + i * 20.0F - this.menuScroll;
         if (!(y + 20.0F <= this.menu.y) && !(y >= this.menu.y + this.menu.h)) {
            boolean selected = i == (int)this.menuSetting.getInput();
            if (selected || inside(this.mouseX, this.mouseY, this.menu.x, y, this.menu.w, 20.0F)) {
               this.ui.rect(this.menu.x + 1.0F, y, this.menu.w - 2.0F, 20.0F, selected ? p.enabled : Material.withAlpha(p.text, 0.14F));
            }

            this.text(settingLabel(this.menuSetting.options[i]), this.menu.x + 6.0F, y + 10.0F, this.menu.w - 12.0F, selected ? p.onEnabled : p.text);
         }
      }

      this.ui.scissorPop();
   }

   protected void func_73864_a(int x, int y, int button) throws IOException {
      this.unproject(x, y);
      if (this.binding != null) {
         if (button > 2) {
            this.finishBind(button - 100);
         } else {
            this.binding = null;
         }
      } else if (this.menu != null && this.menu.contains(this.mouseX, this.mouseY)) {
         int index = (int)((this.mouseY - this.menu.y + this.menuScroll) / 20.0F);
         if (button == 0 && index < this.menuSetting.options.length) {
            this.menuSetting.setValue(index);
            this.closeMenu();
         }
      } else {
         this.closeMenu();
         if (button != 0 || !this.clickToolbar()) {
            if (this.layout != 0 || !this.profilesPane.click(this.mouseX, this.mouseY, button)) {
               if (this.layout == 0 || !this.clickNavigation(button)) {
                  SamsaraClickGui.Pane pane = this.topPane();
                  if (pane != null) {
                     if (this.layout == 0 && this.mouseY < pane.body()) {
                        if (button == 1) {
                           pane.open = !pane.open;
                           this.binding = null;
                        } else if (button == 0) {
                           this.columnOrder.remove(pane);
                           this.columnOrder.add(pane);
                           this.draggingPane = pane;
                           this.dragX = this.mouseX - pane.x;
                           this.dragY = this.mouseY - pane.y;
                        }
                     } else if (button == 0 && pane.maxScroll > 0.0F && this.mouseX >= pane.x + pane.w - 5.0F && (this.layout != 1 || pane == this.secondary)) {
                        this.scrollingPane = pane;
                        float local = this.mouseY - pane.body() - pane.thumbTop();
                        this.scrollbarGrab = local >= 0.0F && local < pane.thumbHeight() ? local : pane.thumbHeight() / 2.0F;
                        this.moveScrollbar(pane);
                     } else {
                        double localY = this.mouseY - pane.body();
                        if (!(localY >= pane.viewHeight())) {
                           float rowY = (float)localY + pane.scroll;

                           for (SamsaraClickGui.Entry entry : pane.entries) {
                              if (rowY >= entry.top && rowY < entry.clipBottom) {
                                 this.clickEntry(pane, entry, button, rowY);
                                 return;
                              }
                           }
                        }
                     }
                  }
               }
            }
         }
      }
   }

   private boolean clickToolbar() {
      if (this.layout == 0 && this.horizontalMax > 1.0F && inside(this.mouseX, this.mouseY, 10.0F, this.hudY, 56.0F, 32.0F)) {
         float direction = this.mouseX < 38.0F ? -1.0F : 1.0F;
         this.horizontal = clamp(this.horizontal + direction * this.logicalW * 0.65F, 0.0F, this.horizontalMax);
         return true;
      }

      if (inside(this.mouseX, this.mouseY, this.toolbarX, this.toolbarY, 68.0F, 17.0F)) {
         this.openGroup(4, this.launcher);
         return true;
      }

      boolean hudHit = this.layout == 0
         ? inside(this.mouseX, this.mouseY, this.hudX, this.hudY, 32.0F, 32.0F)
         : inside(this.mouseX, this.mouseY, this.hudX, this.toolbarY, 34.0F, 17.0F);
      if (hudHit) {
         this.openHudEditor();
         return true;
      }

      if (this.layout == 0) {
         return false;
      }

      if (!inside(this.mouseX, this.mouseY, this.profilesX, this.toolbarY, 57.0F, 17.0F)) {
         return false;
      }

      Module manager = null;

      for (Module module : ModuleManager.modules) {
         if (module instanceof ProfileManagerModule) {
            manager = module;
            break;
         }
      }

      this.openGroup(5, manager);
      return true;
   }

   private void openHudEditor() {
      if (this.field_146297_k.field_71441_e != null && HudModule.editPosition != null) {
         this.field_146297_k.func_147108_a(new HudPositionEditor() {
            @Override
            protected void func_73869_a(char c, int key) {
               if (key == 1 || key == SamsaraClickGui.this.launcher.getKeycode()) {
                  this.field_146297_k.func_147108_a(SamsaraClickGui.this);
               }
            }
         });
      }
   }

   private void openGroup(int group, Module focus) {
      this.closeMenu();
      if (this.layout == 0) {
         SamsaraClickGui.Pane pane = this.columns[4];
         pane.open = true;
         this.horizontal = this.horizontalMax;
         this.columnOrder.remove(pane);
         this.columnOrder.add(pane);
      } else {
         this.category = group;
         this.search.func_146180_a("");
         this.search.func_146195_b(false);
         this.query = "";
         this.primary.scroll = this.secondary.scroll = 0.0F;
      }

      this.focusModule = focus;
      this.previewed = focus;
      if (focus != null) {
         this.expansions.computeIfAbsent(focus, ignored -> new Anim(0.0F)).to(1.0F, 180.0F, Ease.DECELERATE);
      }
   }

   private boolean clickNavigation(int button) {
      this.search.func_146192_a((int)this.mouseX, (int)this.mouseY, button);
      if (this.search.func_146206_l()) {
         return true;
      }

      if (button != 0) {
         return false;
      }

      for (int i = 0; i < GROUPS.length; i++) {
         if (inside(this.mouseX, this.mouseY, this.windowX + 12.0F, this.navY(i), 91.0F, 23.0F)) {
            this.openGroup(i, null);
            return true;
         }
      }

      if (inside(this.mouseX, this.mouseY, this.profilesX + 59.0F, this.toolbarY, this.windowX + this.windowW - this.profilesX - 59.0F, 19.0F)) {
         this.draggingWindow = true;
         this.dragX = this.mouseX - this.windowX;
         this.dragY = this.mouseY - this.windowY;
         return true;
      } else {
         return false;
      }
   }

   private void clickEntry(SamsaraClickGui.Pane pane, SamsaraClickGui.Entry e, int button, float rowY) {
      Module module = e.module;
      if (e.setting == null) {
         if (button == 0) {
            if (module == this.launcher) {
               this.openGroup(4, this.launcher);
            } else {
               module.toggle();
            }
         } else if (button == 1) {
            Anim anim = this.expansions.computeIfAbsent(module, ignored -> new Anim(0.0F));
            anim.to(anim.target() > 0.0F ? 0.0F : 1.0F, 180.0F, Ease.DECELERATE);
            this.previewed = anim.target() > 0.0F ? module : null;
         } else if (button == 2 && module.canBeBound()) {
            this.binding = module;
         }
      } else if (e.setting == BIND) {
         if (button == 0) {
            this.binding = module;
         } else if (button == 1) {
            module.setHoldBind(!module.isHoldBind());
         }
      } else if (button == 0) {
         this.previewed = module;
         if (e.setting instanceof ColorSetting) {
            this.field_146297_k.func_147108_a(new ColorEditor(this, (ColorSetting)e.setting));
         } else if (e.setting instanceof ButtonSetting) {
            ButtonSetting toggle = (ButtonSetting)e.setting;
            toggle.toggle();
            module.guiButtonToggled(toggle);
            module.guiUpdate();
         } else if (e.setting instanceof SliderSetting) {
            SliderSetting setting = (SliderSetting)e.setting;
            if (setting.isMode()) {
               if (rowY - e.top >= 15.0F) {
                  this.menuSetting = setting;
                  this.menuPane = pane;
                  this.rebuildMenu();
               }
            } else {
               this.slider = e;
               this.sliderPane = pane;
               this.moveSlider();
            }
         }
      }
   }

   protected void func_146273_a(int x, int y, int button, long elapsed) {
      if (button == 0) {
         this.unproject(x, y);
         if (this.draggingPane != null) {
            this.putPosition(
               this.draggingPane.id(),
               clamp(this.mouseX - this.dragX, 4.0F, this.logicalW - this.draggingPane.w - 4.0F) + this.horizontal,
               clamp(this.mouseY - this.dragY, 8.0F, this.logicalH - 21.5F - 20.0F - Math.max(28.0F, this.logicalH * 0.09F))
            );
         } else if (this.draggingWindow) {
            this.putPosition(
               this.windowId(),
               clamp(this.mouseX - this.dragX, 4.0F, this.logicalW - this.windowW - 4.0F),
               clamp(this.mouseY - this.dragY, 4.0F, this.logicalH - this.windowH - 4.0F)
            );
         } else if (this.scrollingPane != null) {
            this.moveScrollbar(this.scrollingPane);
         } else if (this.slider != null) {
            if (this.slider.module.getSettings().contains(this.slider.setting)) {
               this.moveSlider();
            } else {
               this.clearDrag();
            }
         }
      }
   }

   protected void func_146286_b(int x, int y, int button) {
      if (button == 0) {
         this.clearDrag();
         this.savePositions();
      }
   }

   private void moveSlider() {
      SliderSetting setting = (SliderSetting)this.slider.setting;
      float fraction = clamp((this.mouseX - this.sliderPane.x - 10.0F) / Math.max(1.0F, this.sliderPane.w - 20.0F), 0.0F, 1.0F);
      setting.setValue(setting.getMin() + (setting.getMax() - setting.getMin()) * fraction);
      this.slider.module.guiUpdate();
   }

   public void func_146274_d() throws IOException {
      super.func_146274_d();
      int wheel = Mouse.getEventDWheel();
      if (wheel != 0) {
         int x = Mouse.getEventX() * this.field_146294_l / this.field_146297_k.field_71443_c;
         int y = this.field_146295_m - Mouse.getEventY() * this.field_146295_m / this.field_146297_k.field_71440_d - 1;
         this.unproject(x, y);
         float move = -Integer.signum(wheel) * 20.0F * 2.0F;
         if (this.menu != null || this.layout != 0 || func_146272_n() || !this.profilesPane.wheel(this.mouseX, this.mouseY, wheel)) {
            if (this.menu != null && this.menu.contains(this.mouseX, this.mouseY)) {
               this.menuScroll = clamp(this.menuScroll + move, 0.0F, this.menuSetting.options.length * 20.0F - this.menu.h);
            } else {
               this.closeMenu();
               SamsaraClickGui.Pane pane = this.topPane();
               if (this.layout != 0 || pane != null && !func_146272_n()) {
                  if (pane != null) {
                     this.scroll(pane, pane.scroll + move);
                  }
               } else {
                  this.horizontal = clamp(this.horizontal + move * 1.8F, 0.0F, this.horizontalMax);
               }
            }
         }
      }
   }

   private void moveScrollbar(SamsaraClickGui.Pane pane) {
      float travel = pane.viewHeight() - 4.0F - pane.thumbHeight();
      if (travel > 0.0F) {
         this.scroll(pane, pane.maxScroll * (this.mouseY - pane.body() - this.scrollbarGrab - 2.0F) / travel);
      }
   }

   private void scroll(SamsaraClickGui.Pane pane, float target) {
      pane.scroll = clamp(target, 0.0F, pane.maxScroll);
      if (this.layout == 1) {
         this.primary.scroll = this.secondary.scroll = pane.scroll;
      }
   }

   protected void func_73869_a(char ch, int key) throws IOException {
      if (this.layout != 0 || !this.profilesPane.keyTyped(ch, key)) {
         if (this.binding == null) {
            if (key == 1) {
               if (this.menu != null) {
                  this.closeMenu();
               } else if (this.search.func_146206_l()) {
                  this.search.func_146195_b(false);
               } else {
                  this.field_146297_k.func_147108_a(null);
               }
            } else if (this.layout != 0 && this.search.func_146206_l() && this.search.func_146201_a(ch, key)) {
               this.query = this.search.func_146179_b();
               this.primary.scroll = this.secondary.scroll = 0.0F;
               this.closeMenu();
            } else {
               if (key != 0 && key == this.launcher.getKeycode()) {
                  this.field_146297_k.func_147108_a(null);
               }
            }
         } else {
            this.finishBind(key != 1 && key != 14 ? key : 0);
         }
      }
   }

   private void finishBind(int key) {
      if (this.binding != this.launcher || key != 0) {
         this.binding.setBind(key);
      }

      this.binding = null;
   }

   private void clearDrag() {
      this.draggingPane = this.scrollingPane = this.sliderPane = null;
      this.draggingWindow = false;
      this.slider = null;
   }

   private void closeMenu() {
      this.menuSetting = null;
      this.menuPane = null;
      this.menu = null;
      this.menuScroll = 0.0F;
   }

   private SamsaraClickGui.Pane topPane() {
      for (int i = this.visible.size() - 1; i >= 0; i--) {
         SamsaraClickGui.Pane pane = this.visible.get(i);
         if (inside(this.mouseX, this.mouseY, pane.x, pane.y, pane.w, pane.h + pane.header)) {
            return pane;
         }
      }

      return null;
   }

   private void unproject(int x, int y) {
      float transform = Math.max(0.1F, this.animationScale);
      float zoom = Math.max(0.1F, this.scale);
      this.mouseX = (this.field_146294_l / 2.0F + (x - this.field_146294_l / 2.0F) / transform) / zoom;
      this.mouseY = (this.field_146295_m / 2.0F + (y - this.field_146295_m / 2.0F) / transform) / zoom;
   }

   private void focusEntry() {
      if (this.focusModule != null) {
         for (SamsaraClickGui.Pane pane : this.visible) {
            for (SamsaraClickGui.Entry entry : pane.entries) {
               if (entry.module == this.focusModule) {
                  this.scroll(pane, entry.top);
                  this.focusModule = null;
                  return;
               }
            }
         }

         this.focusModule = null;
      }
   }

   private String windowId() {
      return this.layout == 1 ? "modern" : "sidebar";
   }

   private float position(String id, String axis, float fallback) {
      String saved = this.positions.getProperty(id + "." + axis);
      if (saved == null) {
         return fallback;
      }

      try {
         float parsed = Float.parseFloat(saved);
         return Float.isFinite(parsed) ? parsed : fallback;
      } catch (NumberFormatException ignored) {
         return fallback;
      }
   }

   private void putPosition(String id, float x, float y) {
      this.positions.setProperty(id + ".x", Float.toString(x));
      this.positions.setProperty(id + ".y", Float.toString(y));
      this.positionDirty = true;
   }

   private Path positionFile() {
      return Paths.get(ClientConfig.DIR, "samsara_clickgui.properties");
   }

   private void loadPositions() {
      if (!this.positionsRead) {
         this.positionsRead = true;
         if (Files.isRegularFile(this.positionFile())) {
            try (InputStream input = Files.newInputStream(this.positionFile())) {
               this.positions.load(input);
            } catch (IOException | IllegalArgumentException error) {
               System.err.println("[Samsara GUI] Could not read layout: " + error.getMessage());
            }
         }
      }
   }

   private void savePositions() {
      if (this.positionDirty) {
         try {
            Files.createDirectories(this.positionFile().getParent());

            try (OutputStream output = Files.newOutputStream(this.positionFile())) {
               this.positions.store(output, "NeoRaven Samsara Click GUI");
            }

            this.positionDirty = false;
         } catch (IOException error) {
            System.err.println("[Samsara GUI] Could not save layout: " + error.getMessage());
         }
      }
   }

   public void resetLayouts() {
      this.loadPositions();
      this.positions.clear();
      this.horizontal = 0.0F;

      for (SamsaraClickGui.Pane pane : this.columns) {
         pane.open = true;
         pane.scroll = 0.0F;
      }

      this.primary.scroll = this.secondary.scroll = 0.0F;
      this.positionDirty = true;
      this.savePositions();
   }

   private String groupLabel(int group) {
      return group != 3 && group != 4 ? Icons.label(Category.valueOf(GROUPS[group].toLowerCase(Locale.ROOT))) : label(GROUPS[group]);
   }

   private static String moduleLabel(Module module) {
      return UiLanguage.moduleName(module);
   }

   private static String settingLabel(String value) {
      return UiLanguage.text(value);
   }

   private static String label(String value) {
      return UiLanguage.text(value);
   }

   private static boolean inside(float x, float y, float left, float top, float w, float h) {
      return x >= left && y >= top && x < left + w && y < top + h;
   }

   private static float clamp(float value, float min, float max) {
      return Math.max(min, Math.min(max, value));
   }

   private static final class Entry {
      final Module module;
      final Setting setting;
      final float top;
      final float height;
      final float clipBottom;

      Entry(Module module, Setting setting, float top, float height, float clipBottom) {
         this.module = module;
         this.setting = setting;
         this.top = top;
         this.height = height;
         this.clipBottom = clipBottom;
      }
   }

   private static final class Menu {
      final float x;
      final float y;
      final float w;
      final float h;

      Menu(float x, float y, float w, float h) {
         this.x = x;
         this.y = y;
         this.w = w;
         this.h = h;
      }

      boolean contains(float mouseX, float mouseY) {
         return SamsaraClickGui.inside(mouseX, mouseY, this.x, this.y, this.w, this.h);
      }
   }

   static final class Palette {
      final int header;
      final int body;
      final int enabled;
      final int accent;
      final int onEnabled;
      final int onAccent;
      final int text;
      final int muted;
      final int field;
      final int track;
      final int scrollbar;

      Palette(int header, int body, int enabled, int accent, int onEnabled, int onAccent, int text, int muted, int field, int track, int scrollbar) {
         this.header = header;
         this.body = body;
         this.enabled = enabled;
         this.accent = accent;
         this.onEnabled = onEnabled;
         this.onAccent = onAccent;
         this.text = text;
         this.muted = muted;
         this.field = field;
         this.track = track;
         this.scrollbar = scrollbar;
      }
   }

   private static final class Pane {
      final int group;
      final List<SamsaraClickGui.Entry> entries = new ArrayList<>();
      boolean open = true;
      float x;
      float y;
      float w;
      float h;
      float header;
      float scroll;
      float maxScroll;

      Pane(int group) {
         this.group = group;
      }

      String id() {
         return "opai." + this.group;
      }

      float body() {
         return this.y + this.header;
      }

      float viewHeight() {
         return Math.max(0.0F, this.h - (this.group >= 0 ? 7.0F : 0.0F));
      }

      void finish(float content) {
         this.maxScroll = Math.max(0.0F, content - this.viewHeight());
         this.scroll = SamsaraClickGui.clamp(this.scroll, 0.0F, this.maxScroll);
      }

      float thumbHeight() {
         float track = Math.max(0.0F, this.viewHeight() - 4.0F);
         return Math.min(track, Math.max(12.0F, track * this.viewHeight() / (this.viewHeight() + this.maxScroll)));
      }

      float thumbTop() {
         return 2.0F + (this.maxScroll == 0.0F ? 0.0F : (this.viewHeight() - 4.0F - this.thumbHeight()) * this.scroll / this.maxScroll);
      }
   }
}
