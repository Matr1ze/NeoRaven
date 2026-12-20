package xyz.daikirai.client;

import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.util.ChatComponentText;
import xyz.daikirai.gui.onyx.material.Theme;
import xyz.daikirai.module.Module;

public final class Chat {
   private static final Minecraft mc = Minecraft.func_71410_x();
   public static final String COLOR = "§";
   public static final String PREFIX_TEXT = "Neo >> ";
   public static final char SECTION = '§';
   private static final char[] ACCENT_CODES = new char[]{'d', '9', 'b', 'a', '6', 'c', 'd', '8', 'f', '8'};
   private static final int[] LEGACY_RGB = new int[]{
      0, 170, 43520, 43690, 11141120, 11141290, 16755200, 11184810, 5592405, 5592575, 5635925, 5636095, 16733525, 16733695, 16777045, 16777215
   };
   private static final String LEGACY = "0123456789abcdef";

   private Chat() {
   }

   public static boolean inWorld() {
      return mc.field_71439_g != null && mc.field_71441_e != null;
   }

   public static String hex(int argb) {
      return "§#" + String.format(Locale.ROOT, "%06X", argb & 16777215);
   }

   public static String prefix() {
      return "§" + accentCode() + "Neo >> " + "§r";
   }

   private static char accentCode() {
      int accent = Theme.accent();

      for (int i = 0; i < Math.min(Theme.ACCENTS.length, ACCENT_CODES.length); i++) {
         if (Theme.ACCENTS[i] == accent) {
            return ACCENT_CODES[i];
         }
      }

      int rgb = accent & 16777215;
      char best = 'f';
      int bestDistance = Integer.MAX_VALUE;

      for (int i = 0; i < LEGACY_RGB.length; i++) {
         int distance = distance(rgb, LEGACY_RGB[i]);
         if (distance < bestDistance) {
            bestDistance = distance;
            best = "0123456789abcdef".charAt(i);
         }
      }

      return best;
   }

   private static int distance(int a, int b) {
      int dr = (a >> 16 & 0xFF) - (b >> 16 & 0xFF);
      int dg = (a >> 8 & 0xFF) - (b >> 8 & 0xFF);
      int db = (a & 0xFF) - (b & 0xFF);
      return dr * dr + dg * dg + db * db;
   }

   public static String color(String s) {
      return s.isEmpty() ? s : s.replace("&", "§");
   }

   public static String strip(String s) {
      if (s != null && !s.isEmpty()) {
         StringBuilder sb = new StringBuilder(s.length());
         boolean skip = false;

         for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (skip) {
               skip = false;
            } else if (c == 167) {
               if (i + 1 < s.length() && s.charAt(i + 1) == '#') {
                  i += 7;
               } else {
                  skip = true;
               }
            } else if (c > 20 && c < 127) {
               sb.append(c);
            }
         }

         return sb.toString();
      } else {
         return "";
      }
   }

   public static void print(String s) {
      if (inWorld()) {
         mc.field_71439_g.func_145747_a(new ChatComponentText(color(prefix() + s)));
      }
   }

   public static void moduleMessage(Module m, String s) {
      print("&b" + m.getName() + "&7: &r" + s);
   }

   public static void raw(String s) {
      if (inWorld()) {
         mc.field_71439_g.func_145747_a(new ChatComponentText(color(s)));
      }
   }
}
