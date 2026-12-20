package xyz.daikirai.render.furiah.setting;

import xyz.daikirai.gui.onyx.material.Theme;
import xyz.daikirai.render.furiah.core.GameClock;

public final class ThemeTint {
   private static ThemeTint.Palette active;
   private final float shade;

   public ThemeTint() {
      this(0.0F);
   }

   private ThemeTint(float shade) {
      this.shade = shade;
   }

   public static ThemeTint detail(int reference) {
      int value = Math.max(reference >> 16 & 0xFF, Math.max(reference >> 8 & 0xFF, reference & 0xFF));
      return new ThemeTint(value < 112 ? -0.56F : (value > 230 ? 0.25F : -0.12F));
   }

   public static ThemeTint highlight() {
      return new ThemeTint(0.68F);
   }

   public int getColor(float position) {
      int color = primary();
      if (this.shade == 0.0F) {
         return color;
      }

      int target = this.shade < 0.0F ? 0 : 255;
      float amount = Math.abs(this.shade);
      return 0xFF000000 | mix(color >> 16 & 0xFF, target, amount) << 16 | mix(color >> 8 & 0xFF, target, amount) << 8 | mix(color & 0xFF, target, amount);
   }

   public int getColor(float position, double time) {
      return this.getColor(position);
   }

   public static double clock() {
      return GameClock.seconds();
   }

   public static int primary() {
      return active == null ? Theme.scheme().primary : active.color;
   }

   public static int recolor(int argb) {
      if (active == null) {
         return argb;
      }

      int r = argb >> 16 & 0xFF;
      int g = argb >> 8 & 0xFF;
      int b = argb & 0xFF;
      int max = Math.max(r, Math.max(g, b));
      int min = Math.min(r, Math.min(g, b));
      float range = max - min;
      return range < 3.0F
         ? argb
         : argb & 0xFF000000
            | Math.round(max - range * active.redLoss) << 16
            | Math.round(max - range * active.greenLoss) << 8
            | Math.round(max - range * active.blueLoss);
   }

   private static int mix(int start, int end, float amount) {
      return Math.round(start + (end - start) * amount);
   }

   public static ThemeTint.Scope use(int color) {
      ThemeTint.Palette previous = active;
      active = new ThemeTint.Palette(color);
      return () -> active = previous;
   }

   private static final class Palette {
      private final int color;
      private final float redLoss;
      private final float greenLoss;
      private final float blueLoss;

      private Palette(int color) {
         this.color = color | 0xFF000000;
         int r = color >> 16 & 0xFF;
         int g = color >> 8 & 0xFF;
         int b = color & 0xFF;
         int max = Math.max(r, Math.max(g, b));
         int min = Math.min(r, Math.min(g, b));
         float range = max - min;
         this.redLoss = range == 0.0F ? 0.4F : (max - r) / range;
         this.greenLoss = range == 0.0F ? 0.4F : (max - g) / range;
         this.blueLoss = range == 0.0F ? 0.4F : (max - b) / range;
      }
   }

   public interface Scope extends AutoCloseable {
      @Override
      void close();
   }
}
