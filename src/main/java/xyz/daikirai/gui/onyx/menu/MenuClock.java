package xyz.daikirai.gui.onyx.menu;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Locale;
import xyz.daikirai.client.UiLanguage;
import xyz.daikirai.gui.onyx.hud.AndroidClock;
import xyz.daikirai.gui.onyx.material.Material;
import xyz.daikirai.gui.onyx.render.Ease;
import xyz.daikirai.gui.onyx.render.TtfFont;
import xyz.daikirai.gui.onyx.render.Typeface;
import xyz.daikirai.gui.onyx.render.UI;

public final class MenuClock {
   private static final String DISPLAY_FACE = "/assets/onyx/font/ttf/googlesansflex_24pt-regular.ttf";
   private static final float CENTER_X = 320.0F;
   private static final float DIGITAL_Y = 122.0F;
   private static final float DIGITAL_SIZE = 104.0F;
   private static final float DIGITAL_DATE_Y = 190.0F;
   private static final float ANALOG_Y = 128.0F;
   private static final float ANALOG_RADIUS = 70.0F;
   private static final String[] WEEKDAYS = new String[]{"周日", "周一", "周二", "周三", "周四", "周五", "周六"};
   private static final Calendar CALENDAR = Calendar.getInstance();
   private static final SimpleDateFormat ENGLISH_DATE = new SimpleDateFormat("MMM d, EEE", Locale.US);
   private static TtfFont digits;
   private static Typeface.Style display;
   private static boolean digitsTried;

   private MenuClock() {
   }

   private static Typeface.Style display() {
      if (!digitsTried) {
         digitsTried = true;
         digits = TtfFont.load("/assets/onyx/font/ttf/googlesansflex_24pt-regular.ttf", 48.0F, 4.0F, 1024);
      }

      if (display == null) {
         display = digits == null ? Typeface.DISPLAY : Typeface.fromFont(digits, 104.0F, 116.48F);
      }

      return display;
   }

   private static void now() {
      CALENDAR.setTimeInMillis(System.currentTimeMillis());
   }

   private static String time() {
      int hour = CALENDAR.get(11);
      int minute = CALENDAR.get(12);
      return hour + ":" + (minute < 10 ? "0" : "") + minute;
   }

   private static String date() {
      return !UiLanguage.isChinese()
         ? ENGLISH_DATE.format(CALENDAR.getTime())
         : CALENDAR.get(2) + 1 + "月" + CALENDAR.get(5) + "日" + WEEKDAYS[CALENDAR.get(7) - 1];
   }

   public static int style() {
      return MenuTheme.clockStyle();
   }

   public static void draw(UI ui, float appear, float dim) {
      draw(ui, appear, dim, AndroidWallpaper.ink(), AndroidWallpaper.softInk());
   }

   public static void draw(UI ui, float appear, float dim, int ink, int softInk) {
      now();
      float enter = Ease.EMPHASIZED.get(Material.clamp(appear, 0.0F, 1.0F));
      ui.alphaPush(enter * dim);
      ui.push();
      ui.translate(0.0F, (1.0F - enter) * 18.0F);
      if (style() == 1) {
         analog(ui);
      } else {
         digital(ui, ink, softInk);
      }

      ui.pop();
      ui.alphaPop();
   }

   private static void digital(UI ui, int ink, int softInk) {
      ui.text(display(), time(), 320.0F, 122.0F, ink, 1);
      ui.text(Typeface.BODY, date(), 320.0F, 190.0F, softInk, 1);
   }

   private static void analog(UI ui) {
      AndroidClock.Hands hands = AndroidClock.hands(true);
      AndroidClock.draw(ui, 320.0F, 128.0F, 140.0F, AndroidClock.Palette.wallpaper(false), hands, false, false);
   }

   public static String styleName() {
      return style() == 1 ? "Analog clock" : "Digital clock";
   }
}
