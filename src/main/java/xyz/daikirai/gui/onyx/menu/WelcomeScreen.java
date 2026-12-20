package xyz.daikirai.gui.onyx.menu;

import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.client.gui.GuiOptions;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.ResourceLocation;
import xyz.daikirai.client.FirstRun;
import xyz.daikirai.client.FontPreference;
import xyz.daikirai.client.UiLanguage;
import xyz.daikirai.gui.onyx.material.Material;
import xyz.daikirai.gui.onyx.material.Theme;
import xyz.daikirai.gui.onyx.render.Typeface;
import xyz.daikirai.gui.onyx.render.UI;

public final class WelcomeScreen extends GuiScreen {
   private static final float DESIGN_WIDTH = 640.0F;
   private static final float DESIGN_HEIGHT = 396.0F;
   private static final long SPIN_PERIOD_MS = 8000L;
   private static final float COOKIE_X = 150.0F;
   private static final float COOKIE_Y = 20.0F;
   private static final float COOKIE_RADIUS = 150.0F;
   private static final int COOKIE_LOBES = 12;
   private static final float COOKIE_LOBE = 0.235F;
   private static final float COOKIE_CORE = 0.865F;
   private static final float ARC_X = 437.0F;
   private static final float ARC_Y = 459.0F;
   private static final float ARC_RADIUS = 345.0F;
   private static final float ARC_FROM = 186.0F;
   private static final float ARC_TO = 308.0F;
   private static final float TEXT_LEFT = 330.0F;
   private static final float HEADLINE_Y = 188.0F;
   private static final float HEADLINE_LINE = 46.0F;
   private static final float ROW_LANGUAGE = 262.0F;
   private static final float ROW_ACCESSIBILITY = 298.0F;
   private static final float ROW_FONT = 334.0F;
   private static final float ROW_HEIGHT = 32.0F;
   private static final float BUTTON_RIGHT = 616.0F;
   private static final float BUTTON_Y = 366.0F;
   private static final Typeface.Style HEADLINE = Typeface.custom(24.0F, 36.0F, 44.0F, false);
   private static final Typeface.Style LABEL = Typeface.custom(9.0F, 14.0F, 18.0F, false);
   private static final Typeface.Style BUTTON_LABEL = Typeface.custom(9.0F, 12.0F, 16.0F, true);
   private final UI ui = new UI();
   private float scale = 1.0F;
   private float ox;
   private float oy;
   private float mx;
   private float my;
   private float dt;
   private long lastFrame;
   private float angle;
   private boolean firstFrame = true;
   private int background;
   private int ink;
   private int softInk;
   private int ring;
   private int face;
   private int primary;
   private int onPrimary;

   public WelcomeScreen() {
      this.buildPalette();
   }

   private void buildPalette() {
      Material.Hct hct = Material.Hct.fromInt(Theme.accent());
      double hue = hct.hue;
      double chroma = hct.chroma;
      this.background = Material.TonalPalette.of(hue, chroma * 0.12).tone(7.0) | 0xFF000000;
      this.ink = Material.TonalPalette.of(hue, Math.min(chroma, 8.0)).tone(93.0) | 0xFF000000;
      this.softInk = Material.TonalPalette.of(hue, Math.min(chroma, 10.0)).tone(72.0) | 0xFF000000;
      this.ring = Material.TonalPalette.of(hue, Math.min(chroma, 10.0)).tone(44.0) | 0xFF000000;
      this.face = Material.TonalPalette.of(hue, chroma * 0.12).tone(16.0) | 0xFF000000;
      this.primary = Material.TonalPalette.of(hue, chroma).tone(78.0) | 0xFF000000;
      this.onPrimary = Material.TonalPalette.of(hue, chroma * 0.25).tone(14.0) | 0xFF000000;
   }

   public void func_73866_w_() {
      this.scale = this.fitScale();
      this.ox = (this.field_146294_l / this.scale - 640.0F) / 2.0F;
      this.oy = (this.field_146295_m / this.scale - 396.0F) / 2.0F;
      this.lastFrame = 0L;
      this.angle = 0.0F;
   }

   private float fitScale() {
      float fit = Math.min((this.field_146294_l - 16.0F) / 640.0F, (this.field_146295_m - 16.0F) / 396.0F);
      return Math.max(0.1F, Theme.screenScale(fit));
   }

   public boolean func_73868_f() {
      return false;
   }

   private void tickFrame() {
      long now = System.nanoTime();
      this.dt = this.lastFrame == 0L ? 16.0F : Math.min(100.0F, (float)(now - this.lastFrame) / 1000000.0F);
      this.lastFrame = now;
      this.angle = (float)(System.currentTimeMillis() % 8000L) * 0.045F;
   }

   public void func_73863_a(int mouseX, int mouseY, float partialTicks) {
      if (this.firstFrame) {
         this.firstFrame = false;
         System.out.println("[NeoRaven] First-run setup visible: " + UiLanguage.current() + ", " + FontPreference.current());
      }

      this.tickFrame();
      this.mx = mouseX / this.scale - this.ox;
      this.my = mouseY / this.scale - this.oy;
      float appear = 1.0F;
      this.ui.begin();

      try {
         this.ui.rect(0.0F, 0.0F, this.field_146294_l, this.field_146295_m, this.background);
         this.ui.push();
         this.ui.scale(this.scale, 0.0F, 0.0F);
         this.ui.translate(this.ox, this.oy);
         this.drawArc();
         this.drawCookie();
         this.ui.alphaPush(appear);
         this.drawText(appear);
         this.ui.alphaPop();
         this.ui.pop();
      } finally {
         this.ui.end();
      }
   }

   private void drawArc() {
      int segments = 260;
      float thickness = 1.4F;

      for (int i = 0; i < segments; i++) {
         double a0 = Math.toRadians(186.0F + 122.0F * i / segments);
         double a1 = Math.toRadians(186.0F + 122.0F * (i + 1) / segments);
         float x0 = 437.0F + (float)Math.cos(a0) * 345.0F;
         float y0 = 459.0F + (float)Math.sin(a0) * 345.0F;
         float x1 = 437.0F + (float)Math.cos(a1) * 345.0F;
         float y1 = 459.0F + (float)Math.sin(a1) * 345.0F;
         this.stroke(x0, y0, x1, y1, thickness, this.ring, 0.85F);
      }
   }

   private void stroke(float x0, float y0, float x1, float y1, float thickness, int color, float alpha) {
      float dx = x1 - x0;
      float dy = y1 - y0;
      float length = (float)Math.sqrt(dx * dx + dy * dy);
      if (!(length < 0.01F)) {
         float deg = (float)Math.toDegrees(Math.atan2(dy, dx));
         this.ui.alphaPush(alpha);
         this.ui.push();
         this.ui.translate((x0 + x1) / 2.0F, (y0 + y1) / 2.0F);
         GlStateManager.func_179114_b(deg, 0.0F, 0.0F, 1.0F);
         this.ui.rounded(-length / 2.0F - thickness / 2.0F, -thickness / 2.0F, length + thickness, thickness, thickness / 2.0F, color);
         this.ui.pop();
         this.ui.alphaPop();
      }
   }

   private void drawCookie() {
      float lobe = 35.25F;
      float distance = 150.0F - lobe;
      this.ui.circle(150.0F, 20.0F, 129.75F, this.face);

      for (int i = 0; i < 12; i++) {
         double a = Math.toRadians(this.angle + i * 360.0 / 12.0);
         this.ui.circle(150.0F + (float)Math.cos(a) * distance, 20.0F + (float)Math.sin(a) * distance, lobe, this.face);
      }
   }

   private void drawText(float appear) {
      float slide = (1.0F - appear) * 14.0F;
      this.ui.text(HEADLINE, UiLanguage.isChinese() ? "欢迎使用" : "Welcome to your", 330.0F, 188.0F + slide, this.ink, 0);
      this.ui.text(HEADLINE, "NeoRaven", 330.0F, 234.0F + slide, this.ink, 0);
      this.drawRow(0, 262.0F + slide, "\ue894", this.languageLabel(), false);
      this.drawRow(1, 298.0F + slide, "\ue853", UiLanguage.text("Accessibility"), true);
      this.drawRow(2, 334.0F + slide, "\ue8d2", this.fontLabel(), true);
      this.drawButton(slide);
   }

   private String fontLabel() {
      FontPreference.Face face = FontPreference.current();
      return (UiLanguage.isChinese() ? "字体 · " : "Font · ") + (face == FontPreference.Face.MISANS ? "MiSans" : "Google Sans · MiSans");
   }

   private void drawRow(int index, float y, String glyph, String label, boolean chevron) {
      boolean hover = this.rowHit(index);
      if (hover) {
         this.ui.rounded(320.0F, y - 16.0F + 2.0F, 296.0F, 28.0F, 12.0F, Material.withAlpha(this.ink, 0.06F));
      }

      this.ui.icon(glyph, 334.0F, y, 16.0F, this.softInk);
      this.ui.text(LABEL, label, 354.0F, y, hover ? this.ink : this.softInk, 0);
      if (chevron) {
         this.ui.icon("\ue5cf", 608.0F, y, 14.0F, Material.withAlpha(this.softInk, hover ? 0.9F : 0.7F));
      }
   }

   private String languageLabel() {
      return UiLanguage.text("Client language") + " · " + (UiLanguage.isChinese() ? "简体中文" : "English");
   }

   private void drawButton(float slide) {
      String label = UiLanguage.isChinese() ? "开始使用" : "Get started";
      float textWidth = BUTTON_LABEL.width(label);
      float buttonWidth = Math.max(86.0F, textWidth + 32.0F);
      float buttonHeight = 28.0F;
      float x = 616.0F - buttonWidth;
      float y = 366.0F + slide;
      boolean hover = this.mouseOver(x, y, buttonWidth, buttonHeight);
      this.ui.shadow(x, y, buttonWidth, buttonHeight, buttonHeight / 2.0F, 3);
      this.ui.rounded(x, y, buttonWidth, buttonHeight, buttonHeight / 2.0F, hover ? Material.mix(this.primary, -1, 0.12F) : this.primary);
      this.ui.text(BUTTON_LABEL, label, x + buttonWidth / 2.0F, y + buttonHeight / 2.0F, this.onPrimary, 1);
   }

   private boolean rowHit(int index) {
      float y = rowY(index);
      return this.mx >= 320.0F && this.mx < 616.0F && this.my >= y - 16.0F && this.my < y + 16.0F;
   }

   private static float rowY(int index) {
      switch (index) {
         case 0:
            return 262.0F;
         case 1:
            return 298.0F;
         default:
            return 334.0F;
      }
   }

   private boolean mouseOver(float x, float y, float w, float h) {
      return this.mx >= x && this.mx < x + w && this.my >= y && this.my < y + h;
   }

   private boolean buttonHit() {
      String label = UiLanguage.isChinese() ? "开始使用" : "Get started";
      float buttonWidth = Math.max(86.0F, BUTTON_LABEL.width(label) + 32.0F);
      return this.mouseOver(616.0F - buttonWidth, 366.0F, buttonWidth, 28.0F);
   }

   protected void func_73864_a(int mouseX, int mouseY, int button) {
      if (button == 0) {
         this.mx = mouseX / this.scale - this.ox;
         this.my = mouseY / this.scale - this.oy;
         if (this.buttonHit()) {
            this.click();
            this.start();
         } else if (this.rowHit(0)) {
            this.click();
            UiLanguage.select(UiLanguage.isChinese() ? UiLanguage.Language.ENGLISH : UiLanguage.Language.CHINESE);
         } else if (this.rowHit(1)) {
            this.click();
            this.field_146297_k.func_147108_a(new GuiOptions(this, this.field_146297_k.field_71474_y));
         } else {
            if (this.rowHit(2)) {
               this.click();
               this.field_146297_k.func_147108_a(new FontSelectScreen(this));
            }
         }
      }
   }

   protected void func_73869_a(char typedChar, int keyCode) {
      if (keyCode == 1 || keyCode == 28) {
         this.start();
      }
   }

   private void start() {
      FirstRun.dismissed();
      this.field_146297_k.func_147108_a(MenuStyle.current().screen());
   }

   private void click() {
      this.field_146297_k.func_147118_V().func_147682_a(PositionedSoundRecord.func_147674_a(new ResourceLocation("gui.button.press"), 1.0F));
   }
}
