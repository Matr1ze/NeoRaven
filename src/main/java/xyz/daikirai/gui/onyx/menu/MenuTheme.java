package xyz.daikirai.gui.onyx.menu;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.util.Locale;
import xyz.daikirai.client.ClientConfig;
import xyz.daikirai.module.ClickGuiModule;

public final class MenuTheme {
   private static final File FILE = new File(ClientConfig.DIR, "menu_theme.txt");
   public static final int CLOCK_DIGITAL = 0;
   public static final int CLOCK_ANALOG = 1;
   private static boolean loaded;
   private static boolean dark = true;
   private static boolean dockFollows = true;
   private static int dock;
   private static int blurMode = 2;
   private static int clockStyle = 0;
   private static boolean glass;

   private MenuTheme() {
   }

   private static void load() {
      if (!loaded) {
         loaded = true;

         try {
            if (!FILE.isFile()) {
               return;
            }

            BufferedReader reader = new BufferedReader(new FileReader(FILE));

            String line;
            try {
               while ((line = reader.readLine()) != null) {
                  int eq = line.indexOf(61);
                  if (eq > 0) {
                     String key = line.substring(0, eq).trim().toLowerCase(Locale.ROOT);
                     String value = line.substring(eq + 1).trim();
                     if (key.equals("glass")) {
                        glass = value.equals("1");
                     } else if (key.equals("dark")) {
                        dark = value.equals("1");
                     } else if (key.equals("dockfollow")) {
                        dockFollows = value.equals("1");
                     } else if (key.equals("blurmode")) {
                        try {
                           blurMode = Math.max(0, Math.min(2, Integer.parseInt(value)));
                        } catch (NumberFormatException var14) {
                        }
                     } else if (key.equals("blur")) {
                        blurMode = value.equals("1") ? 1 : 0;
                     } else if (key.equals("clockface")) {
                        try {
                           clockStyle = Integer.parseInt(value) == 1 ? 1 : 0;
                        } catch (NumberFormatException var13) {
                        }
                     } else if (key.equals("dock")) {
                        try {
                           dock = (int)Long.parseLong(value.startsWith("0x") ? value.substring(2) : value, 16);
                        } catch (NumberFormatException var12) {
                        }
                     }
                  }
               }
            } finally {
               reader.close();
            }
         } catch (Exception var16) {
         }
      }
   }

   private static void save() {
      try {
         File parent = FILE.getParentFile();
         if (parent != null && !parent.isDirectory() && !parent.mkdirs()) {
            return;
         }

         FileWriter writer = new FileWriter(FILE, false);

         try {
            writer.write("dark=" + (dark ? 1 : 0) + "\n");
            writer.write("glass=" + (glass ? 1 : 0) + "\n");
            writer.write("dockFollow=" + (dockFollows ? 1 : 0) + "\n");
            writer.write("blurMode=" + blurMode + "\n");
            writer.write("clockFace=" + clockStyle + "\n");
            writer.write(String.format(Locale.ROOT, "dock=%08X\n", dock));
         } finally {
            writer.close();
         }
      } catch (Exception var6) {
      }
   }

   public static boolean dark() {
      load();
      return dark;
   }

   public static void setDark(boolean value) {
      load();
      if (dark != value) {
         dark = value;
         save();
      }

      ClickGuiModule.syncModeFromMenu(value);
   }

   public static void toggle() {
      setDark(!dark());
   }

   public static boolean glass() {
      load();
      return glass;
   }

   public static void setGlass(boolean value) {
      load();
      if (glass != value) {
         glass = value;
         save();
      }

      ClickGuiModule.syncModeFromMenu(dark);
   }

   public static int blurMode() {
      load();
      return blurMode;
   }

   public static void setBlurMode(int mode) {
      load();
      int clamped = Math.max(0, Math.min(2, mode));
      if (blurMode != clamped) {
         blurMode = clamped;
         save();
      }
   }

   public static void nextBlurMode() {
      setBlurMode((blurMode() + 1) % 3);
   }

   public static boolean blur() {
      return blurMode() != 0;
   }

   public static int dockColor() {
      load();
      return dockFollows ? 0 : dock;
   }

   public static boolean dockFollows() {
      load();
      return dockFollows;
   }

   public static void setDock(int argb, boolean follow) {
      load();
      dockFollows = follow;
      if (!follow) {
         dock = argb | 0xFF000000;
      }

      save();
   }

   public static int clockStyle() {
      load();
      return clockStyle;
   }

   public static void setClockStyle(int style) {
      load();
      int clamped = style == 1 ? 1 : 0;
      if (clockStyle != clamped) {
         clockStyle = clamped;
         save();
      }
   }

   public static void nextClockStyle() {
      setClockStyle(clockStyle() == 0 ? 1 : 0);
   }
}
