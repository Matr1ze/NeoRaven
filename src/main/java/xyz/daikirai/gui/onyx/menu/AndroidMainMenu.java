package xyz.daikirai.gui.onyx.menu;

import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.gui.GuiMultiplayer;
import net.minecraft.client.gui.GuiOptions;
import net.minecraft.client.gui.GuiSelectWorld;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.client.GuiModList;
import xyz.daikirai.client.UiLanguage;
import xyz.daikirai.gui.onyx.material.Material;
import xyz.daikirai.gui.onyx.material.Theme;
import xyz.daikirai.gui.onyx.render.Anim;
import xyz.daikirai.gui.onyx.render.Ease;
import xyz.daikirai.gui.onyx.render.Spring;
import xyz.daikirai.gui.onyx.render.Typeface;
import xyz.daikirai.gui.onyx.render.UI;
import xyz.daikirai.module.ClickGuiModule;

public final class AndroidMainMenu extends GuiMainMenu {
   private static final float DESIGN_WIDTH = 640.0F;
   private static final float DESIGN_HEIGHT = 360.0F;
   private static final String ICON_PLAY = "\ue037";
   private static final String ICON_GROUP = "\ue7ef";
   private static final String ICON_ACCOUNT = "\ue853";
   private static final String ICON_SETTINGS = "\ue8b8";
   private static final String ICON_CHEVRON = "\ue5cc";
   private static final String[] DOCK_ICONS = new String[]{"\ue037", "\ue7ef", "\ue853", "\ue8b8"};
   private static final String[] DOCK_LABELS = new String[]{"Singleplayer", "Multiplayer", "Alt Manager", "Settings"};
   private static final String[] SHEET_LABELS = new String[]{"Options", "Mods", "Proxy", "Background", "Quit Game"};
   private static final String[] SHEET_HINTS = new String[]{
      "Video, controls and language", "Forge mod list", "SOCKS5 and HTTP tunnel", "Pick the menu wallpaper", "Close the client"
   };
   private final UI ui = new UI();
   private final Spring[] dockHover = new Spring[DOCK_ICONS.length];
   private final Spring[] rowHover = new Spring[SHEET_LABELS.length];
   private float scale = 1.0F;
   private float ox;
   private float oy;
   private float mx;
   private float my;
   private float dt;
   private long lastFrame;
   private long shownAt;
   private float dockX;
   private float dockY;
   private float dockWidth;
   private float dockHeight;
   private float dockCell;
   private float iconSize;
   private boolean sheetOpen;
   private final Anim sheet = new Anim(0.0F);
   private float sheetX;
   private float sheetY;
   private float sheetWidth;
   private float sheetHeight;
   private float sheetHeader;
   private float rowHeight;

   public AndroidMainMenu() {
      for (int i = 0; i < this.dockHover.length; i++) {
         this.dockHover[i] = new Spring(0.0F);
      }

      for (int i = 0; i < this.rowHover.length; i++) {
         this.rowHover[i] = new Spring(0.0F);
      }
   }

   public void func_73866_w_() {
      ClickGuiModule.sync();
      MenuStyleSwitch.reset();
      this.sheetOpen = false;
      this.sheet.set(0.0F);
      this.lastFrame = 0L;
      this.shownAt = System.currentTimeMillis();
      this.layout();
   }

   private void layout() {
      float fit = Math.max(0.05F, Math.min(this.field_146294_l / 640.0F, this.field_146295_m / 360.0F));
      this.scale = Math.min(Theme.screenScale(fit), 2.6F);
      this.ox = (this.field_146294_l / this.scale - 640.0F) / 2.0F;
      this.oy = (this.field_146295_m / this.scale - 360.0F) / 2.0F;
      this.dockWidth = 296.0F;
      this.dockHeight = 62.0F;
      this.dockX = (640.0F - this.dockWidth) / 2.0F;
      this.dockY = 334.0F - this.dockHeight;
      this.dockCell = this.dockWidth / DOCK_ICONS.length;
      this.iconSize = 34.0F;
      this.rowHeight = 54.0F;
      this.sheetWidth = 340.0F;
      this.sheetHeader = 44.0F;
      this.sheetHeight = this.sheetHeader + this.rowHeight * SHEET_LABELS.length + 8.0F;
      this.sheetX = (640.0F - this.sheetWidth) / 2.0F;
      this.sheetY = 344.0F - this.sheetHeight;
   }

   public void func_73863_a(int mouseX, int mouseY, float partialTicks) {
      ClickGuiModule.sync();
      this.layout();
      long now = System.nanoTime();
      this.dt = this.lastFrame == 0L ? 16.0F : Math.min(100.0F, (float)(now - this.lastFrame) / 1000000.0F);
      this.lastFrame = now;
      this.sheet.to(this.sheetOpen ? 1.0F : 0.0F, 280.0F, Ease.EMPHASIZED_DECELERATE);
      this.sheet.update(this.dt);
      this.mx = mouseX / this.scale - this.ox;
      this.my = mouseY / this.scale - this.oy;
      this.ui.begin();
      MenuBackground.mouse(mouseX, mouseY, this.field_146294_l, this.field_146295_m);
      MenuBackground.draw(this.ui, this.field_146294_l, this.field_146295_m, true);
      this.ui.push();
      this.ui.scale(this.scale, 0.0F, 0.0F);
      this.ui.translate(this.ox, this.oy);
      this.drawClock();
      this.drawDock();
      this.ui.pop();
      this.drawSheet();
      if (!this.sheetOpen) {
         MenuStyleSwitch.draw(this.ui, true, this.field_146294_l, this.field_146295_m, mouseX, mouseY, this.dt);
      }

      this.ui.end();
   }

   private void drawClock() {
      float age = (float)(System.currentTimeMillis() - this.shownAt);
      float appear = Material.clamp(age / 520.0F, 0.0F, 1.0F);
      MenuClock.draw(this.ui, appear, 1.0F - 0.45F * this.sheet.value());
   }

   private void drawDock() {
      float age = (float)(System.currentTimeMillis() - this.shownAt);
      float enter = Ease.EMPHASIZED.get(Material.clamp(age / 420.0F, 0.0F, 1.0F));
      float dim = 1.0F - 0.45F * this.sheet.value();
      this.ui.alphaPush(enter * dim);
      this.ui.translate(0.0F, (1.0F - enter) * 26.0F);
      this.ui.shadow(this.dockX, this.dockY, this.dockWidth, this.dockHeight, this.dockHeight / 2.0F, 3);
      this.ui.rounded(this.dockX, this.dockY, this.dockWidth, this.dockHeight, this.dockHeight / 2.0F, AndroidWallpaper.dock());
      int hoveredIndex = -1;
      float strongest = 0.15F;

      for (int i = 0; i < DOCK_ICONS.length; i++) {
         float step = Ease.EMPHASIZED.get(Material.clamp((age - i * 55.0F) / 420.0F, 0.0F, 1.0F));
         float cx = this.dockX + this.dockCell * (i + 0.5F);
         float cy = this.dockY + this.dockHeight / 2.0F;
         boolean hovered = this.dockHit(i, this.mx, this.my) && !this.sheetOpen;
         this.dockHover[i].target(hovered ? 1.0F : 0.0F);
         this.dockHover[i].update(this.dt);
         if (this.dockHover[i].value() > strongest) {
            strongest = this.dockHover[i].value();
            hoveredIndex = i;
         }

         float d = this.iconSize * (0.55F + 0.45F * step) * (1.0F + 0.06F * this.dockHover[i].value());
         this.ui.alphaPush(step);
         this.ui.circle(cx, cy, d / 2.0F, container(i));
         this.ui.icon(DOCK_ICONS[i], cx, cy, d * 0.5F, glyph(i));
         this.ui.alphaPop();
      }

      this.ui.alphaPop();
      if (hoveredIndex >= 0 && !this.sheetOpen) {
         String label = UiLanguage.text(DOCK_LABELS[hoveredIndex]);
         float w = Typeface.LABEL.width(label) + 24.0F;
         float h = 24.0F;
         float cx = this.dockX + this.dockCell * (hoveredIndex + 0.5F);
         float x = Math.max(10.0F, Math.min(cx - w / 2.0F, 630.0F - w));
         float y = this.dockY - 12.0F - h;
         this.ui.alphaPush(strongest * Math.min(1.0F, age / 200.0F));
         this.ui.rounded(x, y, w, h, h / 2.0F, AndroidWallpaper.tooltip());
         this.ui.text(Typeface.LABEL, label, x + w / 2.0F, y + h / 2.0F, AndroidWallpaper.tooltipInk(), 1);
         this.ui.alphaPop();
      }
   }

   private static int container(int index) {
      return AndroidWallpaper.primaryContainer();
   }

   private static int glyph(int index) {
      return AndroidWallpaper.onPrimaryContainer();
   }

   private void drawSheet() {
      float e = Material.clamp(this.sheet.value(), 0.0F, 1.0F);
      if (!(e <= 0.001F)) {
         this.ui.push();
         this.ui.scale(this.scale, 0.0F, 0.0F);
         this.ui.translate(this.ox, this.oy);
         this.ui.rect(-this.ox, -this.oy, 640.0F + this.ox * 2.0F, 360.0F + this.oy * 2.0F, Material.withAlpha(-16777216, 0.3F * e));
         float slide = (1.0F - e) * 40.0F;
         this.ui.alphaPush(e);
         this.ui.shadow(this.sheetX, this.sheetY + slide, this.sheetWidth, this.sheetHeight, 28.0F, 4);
         this.ui.rounded(this.sheetX, this.sheetY + slide, this.sheetWidth, this.sheetHeight, 28.0F, AndroidWallpaper.sheet());
         float handleY = this.sheetY + slide + 14.0F;
         this.ui.rounded(304.0F, handleY, 32.0F, 4.0F, 2.0F, Material.withAlpha(AndroidWallpaper.ink(), 0.22F));
         this.ui
            .textBaseline(Typeface.BODY_MEDIUM, UiLanguage.text("Settings"), this.sheetX + 24.0F, this.sheetY + slide + 36.0F, AndroidWallpaper.softInk(), 0);

         for (int i = 0; i < SHEET_LABELS.length; i++) {
            float y = this.sheetY + slide + this.sheetHeader + i * this.rowHeight;
            boolean hovered = this.rowHit(i, this.mx, this.my) && this.sheetOpen;
            this.rowHover[i].target(hovered ? 1.0F : 0.0F);
            this.rowHover[i].update(this.dt);
            if (this.rowHover[i].value() > 0.01F) {
               this.ui
                  .rounded(
                     this.sheetX + 8.0F,
                     y,
                     this.sheetWidth - 16.0F,
                     this.rowHeight,
                     16.0F,
                     Material.withAlpha(AndroidWallpaper.ink(), 0.06F * this.rowHover[i].value())
                  );
            }

            boolean quit = i == SHEET_LABELS.length - 1;
            int color = quit ? AndroidWallpaper.errorInk() : AndroidWallpaper.ink();
            this.ui.textBaseline(Typeface.BODY_MEDIUM, UiLanguage.text(SHEET_LABELS[i]), this.sheetX + 24.0F, y + 24.0F, color, 0);
            this.ui
               .textBaseline(
                  Typeface.CAPTION,
                  UiLanguage.text(SHEET_HINTS[i]),
                  this.sheetX + 24.0F,
                  y + 40.0F,
                  quit ? AndroidWallpaper.errorInk() : AndroidWallpaper.faintInk(),
                  0
               );
            if (!quit) {
               this.ui.icon("\ue5cc", this.sheetX + this.sheetWidth - 26.0F, y + this.rowHeight / 2.0F, 16.0F, AndroidWallpaper.outlineVariant());
            }
         }

         this.ui.alphaPop();
         this.ui.pop();
      }
   }

   private boolean dockHit(int index, float x, float y) {
      float left = this.dockX + this.dockCell * index;
      return x >= left && x < left + this.dockCell && y >= this.dockY && y < this.dockY + this.dockHeight;
   }

   private boolean rowHit(int index, float x, float y) {
      if (!this.sheetOpen) {
         return false;
      }

      float rowY = this.sheetY + this.sheetHeader + index * this.rowHeight;
      return x >= this.sheetX + 8.0F && x < this.sheetX + this.sheetWidth - 8.0F && y >= rowY && y < rowY + this.rowHeight;
   }

   private boolean insideSheet(float x, float y) {
      return x >= this.sheetX && x < this.sheetX + this.sheetWidth && y >= this.sheetY && y < this.sheetY + this.sheetHeight;
   }

   protected void func_73864_a(int mouseX, int mouseY, int button) {
      if (button == 0) {
         float x = mouseX / this.scale - this.ox;
         float y = mouseY / this.scale - this.oy;
         if (this.sheetOpen) {
            for (int i = 0; i < SHEET_LABELS.length; i++) {
               if (this.rowHit(i, x, y)) {
                  this.click();
                  this.runSheet(i, mouseX, mouseY);
                  return;
               }
            }

            if (!this.insideSheet(x, y)) {
               this.sheetOpen = false;
            }
         } else if (!MenuStyleSwitch.click(mouseX, mouseY, this.field_146294_l, this.field_146295_m)) {
            for (int i = 0; i < DOCK_ICONS.length; i++) {
               if (this.dockHit(i, x, y)) {
                  this.click();
                  this.openDock(i, mouseX, mouseY);
                  return;
               }
            }
         }
      }
   }

   private void openDock(int index, int mouseX, int mouseY) {
      switch (index) {
         case 0:
            this.field_146297_k.func_147108_a(new GuiSelectWorld(this));
            break;
         case 1:
            this.field_146297_k.func_147108_a(new GuiMultiplayer(this));
            break;
         case 2:
            MenuScreen.enterFrom(mouseX, mouseY, true);
            this.field_146297_k.func_147108_a(new AccountsScreen(this));
            break;
         default:
            MenuStyleSwitch.close();
            this.sheetOpen = true;
      }
   }

   private void runSheet(int index, int mouseX, int mouseY) {
      this.sheetOpen = false;
      switch (index) {
         case 0:
            this.field_146297_k.func_147108_a(new GuiOptions(this, this.field_146297_k.field_71474_y));
            break;
         case 1:
            this.field_146297_k.func_147108_a(new GuiModList(this));
            break;
         case 2:
            MenuScreen.enterFrom(mouseX, mouseY, true);
            this.field_146297_k.func_147108_a(new ProxyScreen(this));
            break;
         case 3:
            MenuScreen.enterFrom(mouseX, mouseY, true);
            this.field_146297_k.func_147108_a(new BackgroundScreen(this));
            break;
         default:
            this.field_146297_k.func_71400_g();
      }
   }

   private void click() {
      this.field_146297_k.func_147118_V().func_147682_a(PositionedSoundRecord.func_147674_a(new ResourceLocation("gui.button.press"), 1.0F));
   }

   protected void func_73869_a(char typedChar, int keyCode) {
      if (this.sheetOpen && keyCode == 1) {
         this.sheetOpen = false;
      } else if (!MenuStyleSwitch.keyTyped(keyCode)) {
         if (ClickGuiModule.instance != null && keyCode != 0 && keyCode == ClickGuiModule.instance.getKeycode()) {
            ClickGuiModule.instance.enable();
         }
      }
   }

   public void func_73876_c() {
   }

   public void func_146281_b() {
      this.sheetOpen = false;
      MenuStyleSwitch.close();
   }
}
