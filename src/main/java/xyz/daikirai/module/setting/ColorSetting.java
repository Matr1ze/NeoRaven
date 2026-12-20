package xyz.daikirai.module.setting;

import java.awt.Color;
import java.util.function.IntSupplier;
import xyz.daikirai.client.Profiles;
import xyz.daikirai.gui.onyx.material.Theme;

public final class ColorSetting extends ButtonSetting {
   private Integer color;
   private boolean accent = true;
   private final float hueShift;
   private final ColorSetting inherited;
   private final IntSupplier themeDefault;
   private Integer preview;

   public ColorSetting(String name, int color) {
      this(name, color, 0.0F);
   }

   public ColorSetting(String name, int color, float hueShift) {
      this(name, color, hueShift, null);
   }

   public ColorSetting(String name, int color, ColorSetting inherited) {
      this(name, color, 0.0F, inherited);
   }

   private ColorSetting(String name, int color, float hueShift, ColorSetting inherited) {
      this(name, color, hueShift, inherited, null);
   }

   public ColorSetting(String name, IntSupplier themeDefault) {
      this(name, null, 0.0F, null, themeDefault);
   }

   private ColorSetting(String name, Integer color, float hueShift, ColorSetting inherited, IntSupplier themeDefault) {
      super(name);
      this.color = color == null ? null : color | 0xFF000000;
      this.hueShift = hueShift;
      this.inherited = inherited;
      this.themeDefault = themeDefault;
      this.saved = true;
   }

   public int color() {
      return this.preview != null ? this.preview : (this.accent ? this.themeColor() : this.customColor());
   }

   public void drawPreview(int rgb, Runnable render) {
      Integer before = this.preview;
      this.preview = rgb;

      try {
         render.run();
      } finally {
         this.preview = before;
      }
   }

   public int customColor() {
      return this.color == null ? this.themeColor() : this.color;
   }

   public boolean followsTheme() {
      return this.accent;
   }

   public String followLabel() {
      return this.inherited == null ? "Follow theme" : "Module color";
   }

   public int themeColor() {
      if (this.inherited != null) {
         return this.inherited.color();
      }

      if (this.themeDefault != null) {
         return this.themeDefault.getAsInt();
      }

      int primary = Theme.scheme().primary;
      if (this.hueShift == 0.0F) {
         return primary;
      }

      float[] hsv = Color.RGBtoHSB(primary >> 16 & 0xFF, primary >> 8 & 0xFF, primary & 0xFF, null);
      return Color.HSBtoRGB((hsv[0] + this.hueShift / 360.0F) % 1.0F, hsv[1], hsv[2]);
   }

   public void setColor(int color) {
      this.setAppearance(color, false);
   }

   public void setAppearance(int color, boolean accent) {
      this.color = color | 0xFF000000;
      this.accent = accent;
      Profiles.markModified();
   }
}
