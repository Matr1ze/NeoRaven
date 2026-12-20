package xyz.daikirai.gui.onyx.hud;

import java.util.Calendar;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import org.lwjgl.opengl.GL11;
import xyz.daikirai.gui.onyx.material.Material;
import xyz.daikirai.gui.onyx.material.Scheme;
import xyz.daikirai.gui.onyx.material.Theme;
import xyz.daikirai.gui.onyx.render.HudBlur;
import xyz.daikirai.gui.onyx.render.Shader;
import xyz.daikirai.gui.onyx.render.Typeface;
import xyz.daikirai.gui.onyx.render.UI;

public final class AndroidClock {
   public static final float DIAL = 128.0F;
   private static final float CENTER = 64.0F;
   private static final float SVG_SCALE = 0.21333334F;
   private static final float HOUR_LENGTH = 24.960001F;
   private static final float MINUTE_LENGTH = 35.413334F;
   private static final float HAND_THICKNESS = 8.533334F;
   private static final float DOT_RADIUS = 5.12F;
   private static final float DOT_ORBIT = 45.22667F;
   private static Shader faceShader;
   private static boolean faceShaderTried;
   private static final float DATE_ORBIT = 46.0F;
   private static final float DATE_STILL_ORBIT = 34.0F;
   private static final float DATE_STILL_ANGLE = 225.0F;
   private static final float DATE_STILL_TILT = 45.0F;
   private static final float DATE_SIZE = 10.5F;
   private static final int DOT_COLOR = -7901296;
   private static final String[] WEEKDAYS = new String[]{"周日", "周一", "周二", "周三", "周四", "周五", "周六"};
   private static final String[] WEEKDAYS_EN = new String[]{"Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat"};
   private static final Calendar CALENDAR = Calendar.getInstance();

   private AndroidClock() {
   }

   public static AndroidClock.Hands hands(boolean chinese) {
      return handsAt(System.currentTimeMillis(), chinese);
   }

   private static AndroidClock.Hands handsAt(long millis, boolean chinese) {
      CALENDAR.setTimeInMillis(millis);
      float seconds = CALENDAR.get(13) + (float)(millis % 1000L) / 1000.0F;
      float minutes = CALENDAR.get(12) + seconds / 60.0F;
      float hours = CALENDAR.get(10) % 12 + minutes / 60.0F;
      String weekday = chinese ? WEEKDAYS[CALENDAR.get(7) - 1] : WEEKDAYS_EN[CALENDAR.get(7) - 1];
      String date = chinese ? weekday + " " + CALENDAR.get(5) : weekday + " " + CALENDAR.get(5);
      return new AndroidClock.Hands(hours * 30.0F, minutes * 6.0F, seconds * 6.0F, date);
   }

   public static void draw(
      UI ui, float cx, float cy, float size, AndroidClock.Palette palette, AndroidClock.Hands hands, boolean showDate, boolean dateFollowsSeconds
   ) {
      draw(ui, cx, cy, size, palette, hands, showDate, dateFollowsSeconds, false);
   }

   public static void drawHud(UI ui, float size, AndroidClock.Palette palette, AndroidClock.Hands hands, boolean showDate, boolean dateFollowsSeconds) {
      draw(ui, 0.0F, 0.0F, size, palette, hands, showDate, dateFollowsSeconds, true);
   }

   private static void draw(
      UI ui, float cx, float cy, float size, AndroidClock.Palette palette, AndroidClock.Hands hands, boolean showDate, boolean dateFollowsSeconds, boolean hud
   ) {
      float scale = size / 128.0F;
      ui.push();
      ui.translate(cx - 64.0F * scale, cy - 64.0F * scale);
      ui.scale(scale, 0.0F, 0.0F);
      if (palette.shadow) {
         float inset = 7.04F;
         ui.shadow(inset, inset, 128.0F - inset * 2.0F, 128.0F - inset * 2.0F, 64.0F - inset, 3);
      }

      int blur = hud ? HudBlur.texture() : 0;
      if (blur > 0 || !hud || !ui.hudClockDispersion(128.0F, palette.face)) {
         dial(ui, palette.face, blur);
      }

      hand(ui, hands.hourAngle, 24.960001F, palette.ink);
      hand(ui, hands.minuteAngle, 35.413334F, palette.accent);
      double radians = Math.toRadians(hands.secondAngle);
      ui.circle(64.0F + (float)Math.sin(radians) * 45.22667F, 64.0F - (float)Math.cos(radians) * 45.22667F, 5.12F, palette.dot);
      if (showDate) {
         ui.push();
         if (dateFollowsSeconds) {
            ui.translate(64.0F, 64.0F);
            GlStateManager.func_179114_b(hands.secondAngle + 180.0F, 0.0F, 0.0F, 1.0F);
            ui.text(Typeface.LABEL_TIGHT, hands.date, 0.0F, -46.0F, palette.dateInk, 1);
         } else {
            double still = Math.toRadians(225.0);
            ui.translate(64.0F + (float)Math.sin(still) * 34.0F, 64.0F - (float)Math.cos(still) * 34.0F);
            GlStateManager.func_179114_b(45.0F, 0.0F, 0.0F, 1.0F);
            ui.text(Typeface.LABEL_TIGHT, hands.date, 0.0F, 0.0F, palette.dateInk, 1);
         }

         ui.pop();
      }

      ui.pop();
   }

   private static void dial(UI ui, int color, int blur) {
      if (!faceShaderTried) {
         faceShaderTried = true;
         faceShader = Shader.load("m3_clock_face", "onyx_shape");
      }

      int ink = Material.withAlpha(color, Material.alpha(color) / 255.0F * ui.alpha());
      GlStateManager.func_179090_x();
      GL11.glColor4f(Material.red(ink) / 255.0F, Material.green(ink) / 255.0F, Material.blue(ink) / 255.0F, Material.alpha(ink) / 255.0F);
      if (faceShader != null && faceShader.valid()) {
         faceShader.use();
         faceShader.uniform1i("uBlur", blur > 0 ? 1 : 0);
         if (blur > 0) {
            Minecraft mc = Minecraft.func_71410_x();
            GlStateManager.func_179138_g(OpenGlHelper.field_77478_a);
            GlStateManager.func_179144_i(blur);
            faceShader.uniform1i("Sampler0", 0);
            faceShader.uniform2f("uResolution", mc.field_71443_c, mc.field_71440_d);
            faceShader.uniform1f("uOpacity", Theme.hudBlurOpacity());
         }

         GL11.glBegin(7);
         vertex(0.0F, 0.0F);
         vertex(0.0F, 128.0F);
         vertex(128.0F, 128.0F);
         vertex(128.0F, 0.0F);
         GL11.glEnd();
         Shader.unbind();
      } else {
         GL11.glBegin(6);
         GL11.glVertex2f(64.0F, 64.0F);

         for (int i = ClockFaceGeometry.OUTLINE.length - 1; i >= 0; i--) {
            double[] p = ClockFaceGeometry.OUTLINE[i];
            GL11.glVertex2d(p[0] * 0.21333334F, p[1] * 0.21333334F);
         }

         GL11.glEnd();
      }

      GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
      GlStateManager.func_179117_G();
   }

   private static void vertex(float x, float y) {
      GL11.glTexCoord2f((x - 64.0F) / 0.21333334F, (y - 64.0F) / 0.21333334F);
      GL11.glVertex2f(x, y);
   }

   private static void hand(UI ui, float angle, float length, int color) {
      ui.push();
      ui.translate(64.0F, 64.0F);
      GlStateManager.func_179114_b(angle, 0.0F, 0.0F, 1.0F);
      ui.rounded(-4.266667F, -length - 4.266667F, 8.533334F, length + 8.533334F, 4.266667F, color);
      ui.pop();
   }

   public static void glyph(UI ui, float cx, float cy, float radius, Scheme scheme) {
      float scale = radius * 2.0F / 128.0F;
      ui.push();
      ui.translate(cx - 64.0F * scale, cy - 64.0F * scale);
      ui.scale(scale, 0.0F, 0.0F);
      dial(ui, Material.withAlpha(scheme.onSurface, 0.9F), 0);
      ui.pop();
   }

   public static float dateBudget(float size) {
      return size / 128.0F * 10.5F * 2.0F;
   }

   public static final class Hands {
      public final float hourAngle;
      public final float minuteAngle;
      public final float secondAngle;
      public final String date;

      Hands(float hourAngle, float minuteAngle, float secondAngle, String date) {
         this.hourAngle = hourAngle;
         this.minuteAngle = minuteAngle;
         this.secondAngle = secondAngle;
         this.date = date;
      }
   }

   public static final class Palette {
      public final int face;
      public final int ink;
      public final int accent;
      public final int dateInk;
      public final int dot;
      public final boolean shadow;

      public Palette(int face, int ink, int accent, int dateInk, boolean shadow) {
         this(face, ink, accent, dateInk, -7901296, shadow);
      }

      private Palette(int face, int ink, int accent, int dateInk, int dot, boolean shadow) {
         this.face = face;
         this.ink = ink;
         this.accent = accent;
         this.dateInk = dateInk;
         this.dot = dot;
         this.shadow = shadow;
      }

      private static AndroidClock.Palette reference(boolean shadow) {
         return Theme.dark()
            ? new AndroidClock.Palette(-14407115, -4471337, -6636816, -2301200, -3562033, shadow)
            : new AndroidClock.Palette(-1314306, -12498857, -10913368, -12498857, shadow);
      }

      public static AndroidClock.Palette wallpaper(boolean shadow) {
         return reference(shadow);
      }

      public static AndroidClock.Palette scheme(boolean shadow) {
         return reference(shadow);
      }
   }
}
