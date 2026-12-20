package xyz.daikirai.gui.onyx.menu;

import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.multiplayer.GuiConnecting;
import net.minecraft.client.multiplayer.ServerData;
import xyz.daikirai.client.UiLanguage;
import xyz.daikirai.gui.onyx.material.Material;
import xyz.daikirai.gui.onyx.material.Theme;
import xyz.daikirai.gui.onyx.render.Spring;
import xyz.daikirai.gui.onyx.render.Typeface;
import xyz.daikirai.gui.onyx.render.UI;

public final class AndroidDirectConnectScreen extends GuiScreen {
   private static final float DESIGN_WIDTH = 640.0F;
   private static final float DESIGN_HEIGHT = 360.0F;
   private static final float CARD_HEIGHT = 196.0F;
   private final GuiScreen parent;
   private final UI ui = new UI();
   private final Spring opening = new Spring(0.0F);
   private final GuiTextField addressField;
   private float scale = 1.0F;
   private float ox;
   private float oy;
   private float mx;
   private float my;
   private float dt;
   private long lastFrame;
   private String error = "";
   private float cardX;
   private float cardY;
   private float cardWidth;

   public AndroidDirectConnectScreen(GuiScreen parent, String initial) {
      this.parent = parent;
      this.addressField = new GuiTextField(0, this.field_146289_q, 0, 0, 220, 20);
      if (initial != null && !initial.trim().isEmpty()) {
         this.addressField.func_146180_a(initial.trim());
      }

      this.addressField.func_146195_b(true);
   }

   public void func_73866_w_() {
      float fit = Math.max(0.05F, Math.min(this.field_146294_l / 640.0F, this.field_146295_m / 360.0F));
      this.scale = Math.min(Theme.screenScale(fit), 2.6F);
      this.ox = (this.field_146294_l / this.scale - 640.0F) / 2.0F;
      this.oy = (this.field_146295_m / this.scale - 360.0F) / 2.0F;
      this.cardWidth = 360.0F;
      this.cardX = (640.0F - this.cardWidth) / 2.0F;
      this.cardY = 88.0F;
      this.lastFrame = 0L;
      this.opening.set(0.0F);
      this.opening.target(1.0F);
   }

   public void func_73863_a(int mouseX, int mouseY, float partialTicks) {
      long now = System.nanoTime();
      this.dt = this.lastFrame == 0L ? 16.0F : Math.min(100.0F, (float)(now - this.lastFrame) / 1000000.0F);
      this.lastFrame = now;
      this.opening.update(this.dt);
      this.mx = mouseX / this.scale - this.ox;
      this.my = mouseY / this.scale - this.oy;
      float enter = Material.clamp(this.opening.value(), 0.0F, 1.0F);
      this.ui.begin();
      MenuBackground.mouse(mouseX, mouseY, this.field_146294_l, this.field_146295_m);
      MenuBackground.draw(this.ui, this.field_146294_l, this.field_146295_m, true);
      this.ui.rect(0.0F, 0.0F, this.field_146294_l, this.field_146295_m, -1291845632);
      this.ui.push();
      this.ui.scale(this.scale, 0.0F, 0.0F);
      this.ui.translate(this.ox, this.oy);
      this.ui.translate(0.0F, (1.0F - enter) * 20.0F);
      this.ui.alphaPush(Material.clamp(enter * 1.4F, 0.0F, 1.0F));
      this.ui.shadow(this.cardX, this.cardY, this.cardWidth, 196.0F, 28.0F, 4);
      this.ui.rounded(this.cardX, this.cardY, this.cardWidth, 196.0F, 28.0F, AndroidWallpaper.sheet());
      this.ui.textBaseline(Typeface.BODY_MEDIUM, UiLanguage.text("Direct connect"), this.cardX + 24.0F, this.cardY + 40.0F, AndroidWallpaper.ink(), 0);
      this.ui
         .textBaseline(
            Typeface.CAPTION, UiLanguage.text("Server address, host or host:port"), this.cardX + 24.0F, this.cardY + 62.0F, AndroidWallpaper.faintInk(), 0
         );
      this.drawField();
      float bw = 84.0F;
      float by = this.cardY + 196.0F - 30.0F - 18.0F;
      float bx = this.cardX + this.cardWidth - 18.0F - bw;
      boolean connectHovered = point(this.mx, this.my, bx, by, bw, 30.0F);
      this.ui
         .rounded(
            bx, by, bw, 30.0F, 15.0F, connectHovered ? Material.mix(AndroidWallpaper.primary(), AndroidWallpaper.card(), 0.12F) : AndroidWallpaper.primary()
         );
      this.ui.text(Typeface.LABEL, UiLanguage.text("Connect"), bx + bw / 2.0F, by + 15.0F, AndroidWallpaper.onPrimary(), 1);
      this.ui.rounded(bx - 8.0F - bw, by, bw, 30.0F, 15.0F, AndroidWallpaper.surfaceHigh());
      this.ui.text(Typeface.LABEL, UiLanguage.text("Cancel"), bx - 8.0F - bw / 2.0F, by + 15.0F, AndroidWallpaper.ink(), 1);
      this.ui.alphaPop();
      this.ui.pop();
      this.ui.end();
   }

   private void drawField() {
      float x = this.cardX + 24.0F;
      float y = this.cardY + 82.0F;
      boolean focused = this.addressField.func_146206_l();
      this.ui
         .rounded(
            x,
            y + 12.0F,
            this.cardWidth - 48.0F,
            36.0F,
            12.0F,
            focused ? Material.mix(AndroidWallpaper.card(), AndroidWallpaper.primaryContainer(), 0.35F) : AndroidWallpaper.surfaceHigh()
         );
      this.ui
         .outline(
            x, y + 12.0F, this.cardWidth - 48.0F, 36.0F, 12.0F, focused ? 1.6F : 1.0F, focused ? AndroidWallpaper.primary() : AndroidWallpaper.outlineVariant()
         );
      String text = this.addressField.func_146179_b();
      this.ui.scissorPush(x + 10.0F, y + 14.0F, this.cardWidth - 68.0F, 32.0F);
      this.ui.text(Typeface.BODY, text, x + 12.0F, y + 30.0F, AndroidWallpaper.ink(), 0);
      if (focused && System.currentTimeMillis() / 500L % 2L == 0L) {
         float caret = this.ui.width(Typeface.BODY, text);
         this.ui.rect(x + 12.0F + caret, y + 20.0F, 1.0F, 18.0F, AndroidWallpaper.primary());
      }

      this.ui.scissorPop();
      if (!this.error.isEmpty()) {
         this.ui.textBaseline(Typeface.CAPTION, UiLanguage.text(this.error), this.cardX + 24.0F, this.cardY + 148.0F, AndroidWallpaper.errorInk(), 0);
      }
   }

   private static boolean point(float x, float y, float rx, float ry, float rw, float rh) {
      return x >= rx && y >= ry && x < rx + rw && y < ry + rh;
   }

   protected void func_73864_a(int mouseX, int mouseY, int button) {
      if (button == 0) {
         float x = mouseX / this.scale - this.ox;
         float y = mouseY / this.scale - this.oy;
         float bw = 84.0F;
         float by = this.cardY + 196.0F - 48.0F;
         float bx = this.cardX + this.cardWidth - 18.0F - bw;
         if (point(x, y, bx, by, bw, 30.0F)) {
            this.connect();
         } else if (point(x, y, bx - 8.0F - bw, by, bw, 30.0F)) {
            this.back();
         } else {
            this.addressField.func_146195_b(point(x, y, this.cardX + 24.0F, this.cardY + 94.0F, this.cardWidth - 48.0F, 36.0F));
         }
      }
   }

   private void connect() {
      String address = this.addressField.func_146179_b().trim();
      if (address.isEmpty()) {
         this.error = "Enter a server address";
      } else if (address.indexOf(32) >= 0) {
         this.error = "Server addresses cannot contain spaces";
      } else {
         ServerData data = new ServerData("Direct Connect", address, false);
         this.field_146297_k.func_147108_a(new GuiConnecting(this.parent, this.field_146297_k, data));
      }
   }

   private void back() {
      this.field_146297_k.func_147108_a(this.parent);
   }

   protected void func_73869_a(char typedChar, int keyCode) {
      if (keyCode == 1) {
         this.back();
      } else if (keyCode == 28) {
         this.connect();
      } else {
         this.addressField.func_146201_a(typedChar, keyCode);
      }
   }

   public void func_73876_c() {
      this.addressField.func_146178_a();
   }

   public boolean func_73868_f() {
      return false;
   }
}
