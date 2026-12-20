package xyz.daikirai.gui.onyx.menu;

import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.util.ResourceLocation;
import xyz.daikirai.client.FontPreference;
import xyz.daikirai.client.UiLanguage;
import xyz.daikirai.gui.onyx.material.Material;
import xyz.daikirai.gui.onyx.material.Theme;
import xyz.daikirai.gui.onyx.render.Ease;
import xyz.daikirai.gui.onyx.render.Typeface;
import xyz.daikirai.gui.onyx.render.UI;

public final class FontSelectScreen extends GuiScreen {
   private static final float DESIGN_WIDTH = 640.0F;
   private static final float DESIGN_HEIGHT = 396.0F;
   private static final float MARGIN = 48.0F;
   private static final float TITLE_Y = 62.0F;
   private static final float SUBTITLE_Y = 90.0F;
   private static final float CARD_TOP = 122.0F;
   private static final float CARD_HEIGHT = 92.0F;
   private static final float CARD_GAP = 14.0F;
   private static final float CARD_WIDTH = 544.0F;
   private static final float BUTTON_Y = 356.0F;
   private static final float BUTTON_RIGHT = 592.0F;
   private static final Typeface.Style TITLE = Typeface.custom(24.0F, 22.0F, 30.0F, false);
   private static final Typeface.Style SUBTITLE = Typeface.custom(9.0F, 11.0F, 16.0F, false);
   private static final Typeface.Style SUMMARY = Typeface.custom(9.0F, 10.0F, 14.0F, false);
   private static final Typeface.Style PREVIEW_GOOGLE = Typeface.google(12.0F, 16.0F, false);
   private static final Typeface.Style PREVIEW_MISANS = Typeface.misans(12.0F, 16.0F);
   private static final Typeface.Style BUTTON_LABEL = Typeface.custom(9.0F, 11.0F, 14.0F, true);
   private final GuiScreen parent;
   private final UI ui = new UI();
   private FontPreference.Face selected;
   private float scale = 1.0F;
   private float ox;
   private float oy;
   private float mx;
   private float my;
   private long shownAt;
   private int background;
   private int card;
   private int cardSelected;
   private int ink;
   private int softInk;
   private int primary;
   private int onPrimary;

   public FontSelectScreen(GuiScreen parent) {
      this.parent = parent;
      this.selected = FontPreference.current();
      this.buildPalette();
   }

   private void buildPalette() {
      Material.Hct hct = Material.Hct.fromInt(Theme.accent());
      double hue = hct.hue;
      double chroma = hct.chroma;
      this.background = Material.TonalPalette.of(hue, chroma * 0.12).tone(7.0) | 0xFF000000;
      this.card = Material.TonalPalette.of(hue, Math.min(chroma, 10.0)).tone(16.0) | 0xFF000000;
      this.cardSelected = Material.TonalPalette.of(hue, Math.min(chroma, 14.0)).tone(22.0) | 0xFF000000;
      this.ink = Material.TonalPalette.of(hue, Math.min(chroma, 8.0)).tone(93.0) | 0xFF000000;
      this.softInk = Material.TonalPalette.of(hue, Math.min(chroma, 10.0)).tone(70.0) | 0xFF000000;
      this.primary = Material.TonalPalette.of(hue, chroma).tone(78.0) | 0xFF000000;
      this.onPrimary = Material.TonalPalette.of(hue, chroma * 0.25).tone(14.0) | 0xFF000000;
   }

   public void func_73866_w_() {
      this.scale = Math.max(0.1F, Theme.screenScale(Math.min((this.field_146294_l - 16.0F) / 640.0F, (this.field_146295_m - 16.0F) / 396.0F)));
      this.ox = (this.field_146294_l / this.scale - 640.0F) / 2.0F;
      this.oy = (this.field_146295_m / this.scale - 396.0F) / 2.0F;
      this.shownAt = System.currentTimeMillis();
   }

   public boolean func_73868_f() {
      return false;
   }

   public void func_73863_a(int mouseX, int mouseY, float partialTicks) {
      this.mx = mouseX / this.scale - this.ox;
      this.my = mouseY / this.scale - this.oy;
      float appear = Ease.EMPHASIZED.get(Material.clamp((float)(System.currentTimeMillis() - this.shownAt) / 420.0F, 0.0F, 1.0F));
      this.ui.begin();

      try {
         this.ui.rect(0.0F, 0.0F, this.field_146294_l, this.field_146295_m, this.background);
         this.ui.push();
         this.ui.scale(this.scale, 0.0F, 0.0F);
         this.ui.translate(this.ox, this.oy);
         this.ui.alphaPush(appear);
         this.ui.text(TITLE, UiLanguage.isChinese() ? "选择字体" : "Choose a font", 48.0F, 62.0F, this.ink, 0);
         this.ui
            .text(
               SUBTITLE,
               UiLanguage.isChinese() ? "中文使用 MiSans，拉丁文字使用 Google Sans。选择主要字体。" : "Chinese uses MiSans, Latin uses Google Sans — pick which leads.",
               48.0F,
               90.0F,
               this.softInk,
               0
            );
         FontPreference.Face[] faces = FontPreference.Face.values();

         for (int i = 0; i < faces.length; i++) {
            this.drawOption(faces[i], i);
         }

         this.drawDone();
         this.ui.alphaPop();
         this.ui.pop();
      } finally {
         this.ui.end();
      }
   }

   private void drawOption(FontPreference.Face face, int index) {
      float y = 122.0F + index * 106.0F;
      boolean active = face == this.selected;
      boolean hover = this.cardHit(index);
      this.ui.rounded(48.0F, y, 544.0F, 92.0F, 16.0F, active ? this.cardSelected : (hover ? Material.mix(this.card, this.ink, 0.06F) : this.card));
      if (active) {
         this.ui.outline(48.0F, y, 544.0F, 92.0F, 16.0F, 1.6F, this.primary);
      }

      Typeface.Style latinTitle = face == FontPreference.Face.MISANS ? PREVIEW_MISANS : PREVIEW_GOOGLE;
      this.ui.text(latinTitle, face.latinTitle(), 68.0F, y + 26.0F, active ? this.ink : this.softInk, 0);
      this.ui
         .text(
            SUMMARY,
            UiLanguage.isChinese()
               ? face.summary()
               : (face == FontPreference.Face.MISANS ? "MiSans for all text" : "Google Sans for Latin, MiSans for Chinese"),
            68.0F,
            y + 46.0F,
            this.softInk,
            0
         );
      float previewY = y + 70.0F;
      float x = 68.0F;
      String english = "The quick brown fox 123";
      Typeface.Style englishStyle = face == FontPreference.Face.MISANS ? PREVIEW_MISANS : PREVIEW_GOOGLE;
      this.ui.text(englishStyle, english, x, previewY, this.ink, 0);
      x += englishStyle.width(english) + 14.0F;
      this.ui.text(PREVIEW_MISANS, "中文示例", x, previewY, this.ink, 0);
      if (active) {
         this.ui.icon("\ue5ca", 566.0F, y + 26.0F, 16.0F, this.primary);
      }
   }

   private void drawDone() {
      String label = UiLanguage.isChinese() ? "完成" : "Done";
      float textWidth = BUTTON_LABEL.width(label);
      float w = Math.max(96.0F, textWidth + 36.0F);
      float h = 30.0F;
      float x = 592.0F - w;
      boolean hover = this.mouseOver(x, 356.0F, w, h);
      this.ui.rounded(x, 356.0F, w, h, h / 2.0F, hover ? Material.mix(this.primary, -1, 0.12F) : this.primary);
      this.ui.text(BUTTON_LABEL, label, x + w / 2.0F, 356.0F + h / 2.0F, this.onPrimary, 1);
   }

   private boolean cardHit(int index) {
      float y = 122.0F + index * 106.0F;
      return this.mouseOver(48.0F, y, 544.0F, 92.0F);
   }

   private boolean mouseOver(float x, float y, float w, float h) {
      return this.mx >= x && this.mx < x + w && this.my >= y && this.my < y + h;
   }

   private boolean doneHit() {
      String label = UiLanguage.isChinese() ? "完成" : "Done";
      float w = Math.max(96.0F, BUTTON_LABEL.width(label) + 36.0F);
      return this.mouseOver(592.0F - w, 356.0F, w, 30.0F);
   }

   protected void func_73864_a(int mouseX, int mouseY, int button) {
      if (button == 0) {
         this.mx = mouseX / this.scale - this.ox;
         this.my = mouseY / this.scale - this.oy;
         FontPreference.Face[] faces = FontPreference.Face.values();

         for (int i = 0; i < faces.length; i++) {
            if (this.cardHit(i)) {
               if (this.selected != faces[i]) {
                  this.selected = faces[i];
                  this.click();
               }

               return;
            }
         }

         if (this.doneHit()) {
            this.click();
            this.apply();
         }
      }
   }

   protected void func_73869_a(char typedChar, int keyCode) {
      if (keyCode != 28 && keyCode != 156) {
         if (keyCode == 1) {
            this.close();
         }
      } else {
         this.apply();
      }
   }

   private void apply() {
      FontPreference.select(this.selected);
      this.close();
   }

   private void close() {
      Minecraft mc = Minecraft.func_71410_x();
      mc.func_147108_a(this.parent);
   }

   private void click() {
      this.field_146297_k.func_147118_V().func_147682_a(PositionedSoundRecord.func_147674_a(new ResourceLocation("gui.button.press"), 1.0F));
   }
}
