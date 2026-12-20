package xyz.daikirai.gui.onyx;

import java.util.ArrayList;
import java.util.List;
import xyz.daikirai.gui.onyx.render.Typeface;
import xyz.daikirai.gui.onyx.render.UI;

public final class LegacyText {
   private static final String ELLIPSIS = "...";

   private LegacyText() {
   }

   public static List<LegacyText.Run> parse(String text, int baseColor) {
      List<LegacyText.Run> runs = new ArrayList<>();
      if (text != null && !text.isEmpty()) {
         StringBuilder current = new StringBuilder();
         int color = baseColor;
         boolean strikethrough = false;
         boolean underline = false;

         for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == 167) {
               if (i + 1 >= text.length()) {
                  break;
               }

               if (text.charAt(i + 1) == '#' && i + 7 < text.length()) {
                  String hex = text.substring(i + 2, i + 8);
                  i += 7;
                  if (isHex(hex)) {
                     flush(runs, current, color, strikethrough, underline);
                     color = 0xFF000000 | Integer.parseInt(hex, 16);
                     strikethrough = false;
                     underline = false;
                     continue;
                  }
               }

               char code = Character.toLowerCase(text.charAt(++i));
               int parsed = colorOf(code);
               if (parsed != 0) {
                  flush(runs, current, color, strikethrough, underline);
                  color = parsed;
                  strikethrough = false;
                  underline = false;
               } else if (code == 'm') {
                  flush(runs, current, color, strikethrough, underline);
                  strikethrough = true;
               } else if (code == 'n') {
                  flush(runs, current, color, strikethrough, underline);
                  underline = true;
               } else if (code == 'r') {
                  flush(runs, current, color, strikethrough, underline);
                  color = baseColor;
                  strikethrough = false;
                  underline = false;
               }
            } else {
               current.append(c);
            }
         }

         flush(runs, current, color, strikethrough, underline);
         return runs;
      } else {
         return runs;
      }
   }

   private static void flush(List<LegacyText.Run> runs, StringBuilder current, int color, boolean strikethrough, boolean underline) {
      if (current.length() > 0) {
         runs.add(new LegacyText.Run(current.toString(), color, strikethrough, underline));
         current.setLength(0);
      }
   }

   public static float width(Typeface.Style style, String text) {
      if (text != null && !text.isEmpty()) {
         float width = 0.0F;
         int start = 0;

         for (int i = 0; i < text.length(); i++) {
            if (text.charAt(i) == 167 && i + 1 < text.length()) {
               if (i > start) {
                  width += style.width(text.substring(start, i));
               }

               start = ++i + 1;
            }
         }

         if (start < text.length()) {
            width += style.width(text.substring(start));
         }

         return width;
      } else {
         return 0.0F;
      }
   }

   public static void draw(UI ui, Typeface.Style style, String text, float x, float y, int align, int baseColor) {
      List<LegacyText.Run> runs = parse(text, baseColor);
      if (!runs.isEmpty()) {
         float total = 0.0F;

         for (LegacyText.Run run : runs) {
            total += style.width(run.text);
         }

         float cursor = align == 1 ? x - total / 2.0F : (align == 2 ? x - total : x);

         for (LegacyText.Run run : runs) {
            float runWidth = style.width(run.text);
            ui.text(style, run.text, cursor, y, run.color, 0);
            if (run.strikethrough) {
               ui.rect(cursor, y - 0.5F, runWidth, 1.0F, run.color);
            }

            if (run.underline) {
               ui.rect(cursor, y + style.ascent() * 0.5F + 1.0F, runWidth, 1.0F, run.color);
            }

            cursor += runWidth;
         }
      }
   }

   public static String truncate(Typeface.Style style, String text, float maxWidth) {
      if (text != null && !text.isEmpty() && !(width(style, text) <= maxWidth)) {
         float limit = maxWidth - style.width("...");
         if (limit <= 0.0F) {
            return "...";
         }

         StringBuilder out = new StringBuilder(text.length());
         float used = 0.0F;

         for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == 167 && i + 1 < text.length()) {
               out.append(c).append(text.charAt(++i));
            } else {
               float width = style.width(String.valueOf(c));
               if (used + width > limit) {
                  break;
               }

               out.append(c);
               used += width;
            }
         }

         return out.append("...").toString();
      } else {
         return text;
      }
   }

   private static boolean isHex(String digits) {
      if (digits.length() != 6) {
         return false;
      }

      for (int i = 0; i < digits.length(); i++) {
         if (Character.digit(digits.charAt(i), 16) < 0) {
            return false;
         }
      }

      return true;
   }

   private static int colorOf(char code) {
      switch (code) {
         case '0':
            return -16777216;
         case '1':
            return -16777046;
         case '2':
            return -16733696;
         case '3':
            return -16733526;
         case '4':
            return -5636096;
         case '5':
            return -5635926;
         case '6':
            return -22016;
         case '7':
            return -5592406;
         case '8':
            return -11184811;
         case '9':
            return -11184641;
         case ':':
         case ';':
         case '<':
         case '=':
         case '>':
         case '?':
         case '@':
         case 'A':
         case 'B':
         case 'C':
         case 'D':
         case 'E':
         case 'F':
         case 'G':
         case 'H':
         case 'I':
         case 'J':
         case 'K':
         case 'L':
         case 'M':
         case 'N':
         case 'O':
         case 'P':
         case 'Q':
         case 'R':
         case 'S':
         case 'T':
         case 'U':
         case 'V':
         case 'W':
         case 'X':
         case 'Y':
         case 'Z':
         case '[':
         case '\\':
         case ']':
         case '^':
         case '_':
         case '`':
         default:
            return 0;
         case 'a':
            return -11141291;
         case 'b':
            return -11141121;
         case 'c':
            return -43691;
         case 'd':
            return -43521;
         case 'e':
            return -171;
         case 'f':
            return -1;
      }
   }

   public static final class Run {
      public final String text;
      public final int color;
      public final boolean strikethrough;
      public final boolean underline;

      Run(String text, int color, boolean strikethrough, boolean underline) {
         this.text = text;
         this.color = color;
         this.strikethrough = strikethrough;
         this.underline = underline;
      }
   }
}
