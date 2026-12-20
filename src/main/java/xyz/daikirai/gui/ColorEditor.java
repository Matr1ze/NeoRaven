package xyz.daikirai.gui;

import java.awt.Color;
import java.io.IOException;
import net.minecraft.client.gui.GuiScreen;
import xyz.daikirai.client.UiLanguage;
import xyz.daikirai.gui.onyx.Text;
import xyz.daikirai.gui.onyx.material.Material;
import xyz.daikirai.gui.onyx.material.Scheme;
import xyz.daikirai.gui.onyx.material.Theme;
import xyz.daikirai.gui.onyx.render.Blur;
import xyz.daikirai.gui.onyx.render.Spring;
import xyz.daikirai.gui.onyx.render.Typeface;
import xyz.daikirai.gui.onyx.render.UI;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.setting.ColorSetting;

public final class ColorEditor extends GuiScreen {
   private static final float W = 340.0F;
   private static final float H = 415.0F;
   private static final float RADIUS = 30.0F;
   private static final float MARGIN = 24.0F;
   private static final float COLUMN = 292.0F;
   private static final float HEADER_Y = 18.0F;
   private static final float BADGE = 40.0F;
   private static final float SEGMENT_Y = 70.0F;
   private static final float SEGMENT_H = 44.0F;
   private static final float PLANE_Y = 126.0F;
   private static final float PLANE_H = 140.0F;
   private static final float PLANE_RADIUS = 16.0F;
   private static final float PLANE_INSET = 12.0F;
   private static final float HUE_Y = 278.0F;
   private static final float HUE_H = 20.0F;
   private static final float PRESET_Y = 328.0F;
   private static final float PRESET_RADIUS = 14.0F;
   private static final float FOOTER_Y = 357.0F;
   private static final float FOOTER_H = 40.0F;
   private static final float BUTTON_RADIUS = 20.0F;
   private static final float SAVE_W = 104.0F;
   private static final float SAVE_X = 212.0F;
   private static final float CANCEL_W = 88.0F;
   private static final float CANCEL_X = 116.0F;
   private static final float PREVIEW_W = 84.0F;
   private static final float CLOSE_SIZE = 32.0F;
   private static final float CLOSE_X = 284.0F;
   private static final float CLOSE_Y = 22.0F;
   private static final int HUE_SLICES = 24;
   private final GuiScreen parent;
   private final ColorSetting setting;
   private final UI ui = new UI();
   private final VisualPreview preview = new VisualPreview();
   private final Module previewModule;
   private final Spring open = new Spring(0.0F);
   private final Spring segment = new Spring(0.0F);
   private final Spring grab = new Spring(0.0F);
   private final Spring close = new Spring(0.0F);
   private final Spring cancel = new Spring(0.0F);
   private final Spring save = new Spring(0.0F);
   private final Spring[] swatches = new Spring[Theme.ACCENTS.length];
   private float hue;
   private float saturation;
   private float value;
   private float scale = 1.0F;
   private float left;
   private float top;
   private float delta = 16.0F;
   private long lastFrame;
   private boolean firstFrame = true;
   private boolean entered;
   private boolean theme;
   private int dragging;
   private int pressing;

   public ColorEditor(GuiScreen parent, ColorSetting setting) {
      this.parent = parent;
      this.setting = setting;
      this.previewModule = VisualPreview.editing(parent);
      this.theme = setting.followsTheme();

      for (int i = 0; i < this.swatches.length; i++) {
         this.swatches[i] = new Spring(0.0F);
      }

      this.segment.set(this.theme ? 0.0F : 1.0F);
      this.select(setting.customColor());
   }

   private void select(int color) {
      float[] hsv = Color.RGBtoHSB(color >> 16 & 0xFF, color >> 8 & 0xFF, color & 0xFF, null);
      this.hue = hsv[0];
      this.saturation = hsv[1];
      this.value = hsv[2];
   }

   public void func_73866_w_() {
      float desiredWidth = VisualPreview.supports(this.previewModule) ? 605.0F : 340.0F;
      this.scale = Math.min(1.0F, Math.min((this.field_146294_l - 16.0F) / desiredWidth, (this.field_146295_m - 16.0F) / 415.0F));
      this.scale = Math.max(0.1F, this.scale);
      this.left = (this.field_146294_l - 340.0F * this.scale) / 2.0F;
      this.top = (this.field_146295_m - 415.0F * this.scale) / 2.0F;
      this.dragging = 0;
      this.pressing = 0;
      Blur.request();
      this.lastFrame = System.nanoTime();
      this.firstFrame = true;
      if (!this.entered) {
         this.entered = true;
         this.open.set(0.0F);
         this.open.target(1.0F);
      }
   }

   private void tick() {
      long now = System.nanoTime();
      this.delta = this.firstFrame ? 16.0F : Math.min((float)(now - this.lastFrame) / 1000000.0F, 100.0F);
      this.firstFrame = false;
      this.lastFrame = now;
      this.segment.target(this.theme ? 0.0F : 1.0F);
      this.grab.target(this.dragging != 0 ? 1.0F : 0.0F);
      this.open.update(this.delta);
      this.segment.update(this.delta);
      this.grab.update(this.delta);
   }

   private float entrance() {
      return 0.94F + 0.06F * this.open.value();
   }

   private float sheetRadius() {
      return 30.0F + 22.0F * (1.0F - clamp(this.open.value()));
   }

   private float interaction(Spring spring, boolean hover, boolean pressed) {
      spring.target(pressed ? 1.0F : (hover ? 0.5F : 0.0F));
      spring.update(this.delta);
      return spring.value();
   }

   private float localX(float mouseX) {
      return 170.0F + ((mouseX - this.left) / this.scale - 170.0F) / this.entrance();
   }

   private float localY(float mouseY) {
      return 207.5F + ((mouseY - this.top) / this.scale - 207.5F) / this.entrance();
   }

   private int custom() {
      return Color.HSBtoRGB(this.hue, this.saturation, this.value);
   }

   private int preview() {
      return this.theme ? this.setting.themeColor() : this.custom();
   }

   private float[] shown() {
      if (!this.theme) {
         return new float[]{this.hue, this.saturation, this.value};
      }

      int rgb = this.setting.themeColor();
      return Color.RGBtoHSB(rgb >> 16 & 0xFF, rgb >> 8 & 0xFF, rgb & 0xFF, null);
   }

   private static float clamp(float v) {
      return Math.max(0.0F, Math.min(1.0F, v));
   }

   private static boolean in(float x, float y, float l, float t, float w, float h) {
      return x >= l && y >= t && x < l + w && y < t + h;
   }

   private static boolean same(int first, int second) {
      return Math.abs((first >> 16 & 0xFF) - (second >> 16 & 0xFF)) <= 2
         && Math.abs((first >> 8 & 0xFF) - (second >> 8 & 0xFF)) <= 2
         && Math.abs((first & 0xFF) - (second & 0xFF)) <= 2;
   }

   private static int contrast(int rgb) {
      int luminance = ((rgb >> 16 & 0xFF) * 299 + (rgb >> 8 & 0xFF) * 587 + (rgb & 0xFF) * 114) / 1000;
      return luminance > 145 ? -15461864 : -1;
   }

   private static float presetX(int index) {
      float spacing = 264.0F / (Theme.ACCENTS.length - 1);
      return 38.0F + index * spacing;
   }

   public void func_73863_a(int mouseX, int mouseY, float partialTicks) {
      this.tick();
      Scheme s = Theme.scheme();
      boolean scene = this.field_146297_k.field_71441_e != null && this.field_146297_k.field_71439_g != null;
      boolean frosted = scene && Theme.frost();
      if (frosted) {
         Blur.prepare();
      }

      float mx = this.localX(mouseX);
      float my = this.localY(mouseY);
      this.ui.begin();

      try {
         this.drawBackdrop(s, scene);
         this.ui.push();
         this.ui.translate(this.left, this.top);
         this.ui.scale(this.scale, 0.0F, 0.0F);
         this.ui.scale(this.entrance(), 170.0F, 207.5F);
         float radius = this.sheetRadius();
         this.ui.shadow(0.0F, 0.0F, 340.0F, 415.0F, radius, 3);
         this.ui.rounded(0.0F, 0.0F, 340.0F, 415.0F, radius, s.surfaceContainer);
         if (frosted && Blur.ready()) {
            this.ui.frost(0.0F, 0.0F, 340.0F, 415.0F, radius, s.surfaceContainer);
         }

         this.ui.outline(0.0F, 0.0F, 340.0F, 415.0F, radius, 1.0F, Material.withAlpha(s.outlineVariant, 0.5F));
         this.drawHeader(s, mx, my);
         this.drawSegment(s, mx, my);
         this.drawPlane(s);
         this.drawHue();
         this.drawPresets(s, mx, my);
         this.drawFooter(s, mx, my);
         this.ui.pop();
         if (VisualPreview.supports(this.previewModule)) {
            this.ui.push();
            this.ui.scale(this.scale, 0.0F, 0.0F);

            try {
               this.setting
                  .drawPreview(
                     this.theme ? this.setting.themeColor() : this.custom(),
                     () -> this.preview
                        .draw(
                           this.ui,
                           s,
                           this.previewModule,
                           this.left / this.scale,
                           this.top / this.scale,
                           340.0F,
                           415.0F,
                           this.field_146294_l / this.scale,
                           this.field_146295_m / this.scale,
                           this.delta
                        )
                  );
            } finally {
               this.ui.pop();
            }
         }
      } finally {
         this.ui.end();
      }
   }

   private void drawBackdrop(Scheme s, boolean scene) {
      if (!scene) {
         this.ui.rect(0.0F, 0.0F, this.field_146294_l, this.field_146295_m, s.surface);
         this.ui.gradient(0.0F, 0.0F, this.field_146294_l, this.field_146295_m, s.surfaceContainerLow, s.surface);
      } else {
         this.ui.rect(0.0F, 0.0F, this.field_146294_l, this.field_146295_m, Theme.scrim(clamp(this.open.value())));
      }
   }

   private void drawHeader(Scheme s, float mx, float my) {
      this.ui.rounded(24.0F, 18.0F, 40.0F, 40.0F, 20.0F, s.primaryContainer);
      this.ui.icon("\ue40a", 44.0F, 38.0F, 21.0F, s.onPrimaryContainer);
      String title = UiLanguage.text(Text.strip(this.setting.getName()));
      float titleWidth = 196.0F;
      this.ui.text(Typeface.HEADLINE, this.ui.truncate(Typeface.HEADLINE, title, titleWidth), 76.0F, 38.0F, s.onSurface, 0);
      boolean hover = in(mx, my, 284.0F, 22.0F, 32.0F, 32.0F);
      float state = this.interaction(this.close, hover, this.pressing == 1);
      this.ui.push();
      this.ui.scale(1.0F - 0.06F * state, 300.0F, 38.0F);
      if (state > 0.01F) {
         this.ui.rounded(284.0F, 22.0F, 32.0F, 32.0F, 16.0F, Material.withAlpha(s.onSurface, 0.16F * state));
      }

      this.ui.icon("\ue5cd", 300.0F, 38.0F, 18.0F, s.onSurfaceVariant);
      this.ui.pop();
   }

   private void drawSegment(Scheme s, float mx, float my) {
      float inner = 4.0F;
      float thumbW = (292.0F - inner * 2.0F) / 2.0F;
      float thumbH = 44.0F - inner * 2.0F;
      this.ui.rounded(24.0F, 70.0F, 292.0F, 44.0F, 22.0F, s.surfaceContainerHighest);
      float travel = clamp(this.segment.value());
      this.ui.rounded(24.0F + inner + thumbW * travel, 70.0F + inner, thumbW, thumbH, thumbH / 2.0F, s.primaryContainer);
      float themeCenter = 24.0F + inner + thumbW / 2.0F;
      float customCenter = themeCenter + thumbW;
      float centerY = 92.0F;
      boolean themeHover = in(mx, my, 24.0F + inner, 70.0F + inner, thumbW, thumbH);
      boolean customHover = in(mx, my, 24.0F + inner + thumbW, 70.0F + inner, thumbW, thumbH);
      if (themeHover) {
         this.ui.rounded(24.0F + inner, 70.0F + inner, thumbW, thumbH, thumbH / 2.0F, Material.withAlpha(s.onSurface, 0.07F));
      }

      if (customHover) {
         this.ui.rounded(24.0F + inner + thumbW, 70.0F + inner, thumbW, thumbH, thumbH / 2.0F, Material.withAlpha(s.onSurface, 0.07F));
      }

      this.segmentLabel("\ue427", this.setting.followLabel(), themeCenter, centerY, this.theme, s);
      this.segmentLabel("\ue3ae", "Custom", customCenter, centerY, !this.theme, s);
   }

   private void segmentLabel(String icon, String label, float centerX, float y, boolean active, Scheme s) {
      int color = active ? s.onPrimaryContainer : s.onSurfaceVariant;
      float total = 25.0F + this.ui.width(Typeface.LABEL, label);
      float start = centerX - total / 2.0F;
      this.ui.icon(icon, start + 9.0F, y, 18.0F, color);
      this.ui.text(Typeface.LABEL, UiLanguage.text(label), start + 25.0F, y, color, 0);
   }

   private void drawPlane(Scheme s) {
      float[] hsv = this.shown();
      int pure = Color.HSBtoRGB(hsv[0], 1.0F, 1.0F);
      this.ui.gradient4(24.0F, 126.0F, 292.0F, 140.0F, 16.0F, -1, -1, pure, pure);
      this.ui.gradient4(24.0F, 126.0F, 292.0F, 140.0F, 16.0F, 0, -16777216, -16777216, 0);
      this.ui.outline(24.0F, 126.0F, 292.0F, 140.0F, 16.0F, 1.0F, Material.withAlpha(s.outlineVariant, 0.45F));
      float spanX = 268.0F;
      float spanY = 116.0F;
      float handleX = 36.0F + hsv[1] * spanX;
      float handleY = 138.0F + (1.0F - hsv[2]) * spanY;
      float grow = this.grab.value();
      this.ui.circle(handleX, handleY, 13.0F + 2.0F * grow, Material.withAlpha(this.preview(), 0.14F + 0.12F * grow));
      this.ui.circle(handleX, handleY, 9.5F, Material.withAlpha(-16777216, 0.3F));
      this.ui.circle(handleX, handleY, 8.0F, -1);
      this.ui.circle(handleX, handleY, 5.0F, this.preview());
   }

   private void drawHue() {
      float[] hsv = this.shown();
      float radius = 10.0F;
      float span = 292.0F - radius * 2.0F;
      float step = span / 24.0F;
      int first = Color.HSBtoRGB(0.0F, 1.0F, 1.0F);

      for (int i = 0; i < 24; i++) {
         int from = Color.HSBtoRGB(i / 24.0F, 1.0F, 1.0F);
         int to = Color.HSBtoRGB((i + 1.0F) / 24.0F, 1.0F, 1.0F);
         this.ui.gradient4(24.0F + radius + i * step - 0.5F, 278.0F, step + 1.0F, 20.0F, 0.0F, from, from, to, to);
      }

      this.ui.roundedCorners(24.0F, 278.0F, radius, 20.0F, radius, 0.0F, 0.0F, radius, first);
      this.ui.roundedCorners(316.0F - radius, 278.0F, radius, 20.0F, 0.0F, radius, radius, 0.0F, first);
      float thumbX = 24.0F + radius + hsv[0] * span;
      float thumbY = 288.0F;
      float grow = this.grab.value();
      this.ui.circle(thumbX, thumbY, 11.5F + grow, Material.withAlpha(-16777216, 0.28F));
      this.ui.circle(thumbX, thumbY, 9.5F + grow, -1);
      this.ui.circle(thumbX, thumbY, 5.5F, Color.HSBtoRGB(hsv[0], 1.0F, 1.0F));
   }

   private void drawPresets(Scheme s, float mx, float my) {
      int selected = this.preview();

      for (int i = 0; i < Theme.ACCENTS.length; i++) {
         float cx = presetX(i);
         boolean hover = in(mx, my, cx - 16.0F, 312.0F, 32.0F, 32.0F);
         float grow = this.interaction(this.swatches[i], hover, false);
         float radius = 14.0F * (1.0F + 0.1F * grow);
         if (grow > 0.01F) {
            this.ui.circle(cx, 328.0F, radius + 5.0F, Material.withAlpha(s.onSurface, 0.08F * grow));
         }

         this.ui.circle(cx, 328.0F, radius, Theme.ACCENTS[i]);
         if (same(Theme.ACCENTS[i], selected)) {
            float ring = 18.5F;
            this.ui.outline(cx - ring, 328.0F - ring, ring * 2.0F, ring * 2.0F, ring, 2.0F, s.onSurface);
         }
      }
   }

   private void drawFooter(Scheme s, float mx, float my) {
      int rgb = this.preview();
      this.ui.rounded(24.0F, 357.0F, 84.0F, 40.0F, 20.0F, rgb);
      this.ui.outline(24.0F, 357.0F, 84.0F, 40.0F, 20.0F, 1.0F, Material.withAlpha(s.outlineVariant, 0.6F));
      this.ui.text(Typeface.LABEL, Material.hex(rgb), 66.0F, 377.0F, contrast(rgb), 1);
      float centerY = 377.0F;
      boolean cancelHover = in(mx, my, 116.0F, 357.0F, 88.0F, 40.0F);
      float cancelState = this.interaction(this.cancel, cancelHover, this.pressing == 2);
      this.ui.push();
      this.ui.scale(1.0F - 0.03F * cancelState, 160.0F, centerY);
      if (cancelState > 0.01F) {
         this.ui.rounded(116.0F, 357.0F, 88.0F, 40.0F, 20.0F, Material.withAlpha(s.onSurface, 0.16F * cancelState));
      }

      this.ui.text(Typeface.LABEL, UiLanguage.text("Cancel"), 160.0F, centerY, s.onSurfaceVariant, 1);
      this.ui.pop();
      boolean saveHover = in(mx, my, 212.0F, 357.0F, 104.0F, 40.0F);
      float saveState = this.interaction(this.save, saveHover, this.pressing == 3);
      this.ui.push();
      this.ui.scale(1.0F - 0.03F * saveState, 264.0F, centerY);
      this.ui.rounded(212.0F, 357.0F, 104.0F, 40.0F, 20.0F, s.primary);
      if (saveState > 0.01F) {
         this.ui.rounded(212.0F, 357.0F, 104.0F, 40.0F, 20.0F, Material.withAlpha(s.onPrimary, 0.16F * saveState));
      }

      String label = UiLanguage.text("Save");
      float total = 25.0F + Typeface.LABEL.width(label);
      float start = 212.0F + (104.0F - total) / 2.0F;
      this.ui.icon("\ue5ca", start + 9.0F, centerY, 18.0F, s.onPrimary);
      this.ui.text(Typeface.LABEL, UiLanguage.text(label), start + 25.0F, centerY, s.onPrimary, 0);
      this.ui.pop();
   }

   protected void func_73864_a(int mouseX, int mouseY, int button) throws IOException {
      if (button == 0) {
         float x = this.localX(mouseX);
         float y = this.localY(mouseY);
         if (in(x, y, 284.0F, 22.0F, 32.0F, 32.0F)) {
            this.pressing = 1;
            this.cancel();
         } else if (in(x, y, 24.0F, 70.0F, 292.0F, 44.0F)) {
            this.theme = x < 170.0F;
         } else if (in(x, y, 212.0F, 357.0F, 104.0F, 40.0F)) {
            this.pressing = 3;
            this.save();
         } else if (in(x, y, 116.0F, 357.0F, 88.0F, 40.0F)) {
            this.pressing = 2;
            this.cancel();
         } else {
            for (int i = 0; i < Theme.ACCENTS.length; i++) {
               if (in(x, y, presetX(i) - 16.0F, 312.0F, 32.0F, 32.0F)) {
                  this.select(Theme.ACCENTS[i]);
                  this.theme = false;
                  this.swatches[i].impulse(4.0F);
                  return;
               }
            }

            if (in(x, y, 24.0F, 126.0F, 292.0F, 140.0F)) {
               this.dragging = 1;
            } else if (in(x, y, 24.0F, 278.0F, 292.0F, 20.0F)) {
               this.dragging = 2;
            }

            if (this.dragging != 0) {
               if (this.theme) {
                  this.select(this.setting.themeColor());
                  this.theme = false;
               }

               this.drag(x, y);
            }
         }
      }
   }

   private void drag(float x, float y) {
      if (this.dragging == 1) {
         this.saturation = clamp((x - 24.0F - 12.0F) / 268.0F);
         this.value = 1.0F - clamp((y - 126.0F - 12.0F) / 116.0F);
      } else if (this.dragging == 2) {
         float radius = 10.0F;
         this.hue = clamp((x - 24.0F - radius) / (292.0F - radius * 2.0F));
      }
   }

   protected void func_146273_a(int mouseX, int mouseY, int button, long elapsed) {
      if (button == 0) {
         this.drag(this.localX(mouseX), this.localY(mouseY));
      }
   }

   protected void func_146286_b(int mouseX, int mouseY, int button) {
      if (button == 0) {
         this.dragging = 0;
         this.pressing = 0;
      }
   }

   protected void func_73869_a(char typed, int key) throws IOException {
      if (key == 1) {
         this.cancel();
      } else if (key == 28 || key == 156) {
         this.save();
      }
   }

   private void save() {
      this.setting.setAppearance(this.custom(), this.theme);
      this.field_146297_k.func_147108_a(this.parent);
   }

   private void cancel() {
      this.field_146297_k.func_147108_a(this.parent);
   }

   public void func_146281_b() {
      this.preview.close();
      Blur.request();
   }

   public boolean func_73868_f() {
      return false;
   }
}
