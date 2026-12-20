package xyz.daikirai.gui.onyx.render;

import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import org.lwjgl.opengl.GL11;
import xyz.daikirai.client.FontPreference;
import xyz.daikirai.module.render.CustomGuiModule;

public final class GuiFont {
   private static final String ROOT = "/assets/onyx/font/ttf/googlesansflex_24pt-";
   private static final String COLORS = "0123456789abcdef";
   private static final String OBFUSCATED = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789";
   private static final int BOLD = 1;
   private static final int ITALIC = 2;
   private static final int RANDOM = 4;
   private static final int STRIKE = 8;
   private static final int UNDERLINE = 16;
   private static final TtfFont[] FONTS = new TtfFont[4];
   private static final ThreadLocal<Integer> SCOPE = new ThreadLocal<Integer>() {
      protected Integer initialValue() {
         return 0;
      }
   };
   private static int bypass;
   private static boolean failed;
   private static int draws;

   private GuiFont() {
   }

   public static void begin() {
      SCOPE.set(SCOPE.get() + 1);
   }

   public static void end() {
      SCOPE.set(Math.max(0, SCOPE.get() - 1));
   }

   public static boolean active() {
      return SCOPE.get() > 0 && bypass == 0 && !failed && CustomGuiModule.replacesFont();
   }

   public static void reset() {
      failed = false;
   }

   public static int drawCount() {
      return draws;
   }

   public static void resetDrawCount() {
      draws = 0;
   }

   private static void fail(Throwable error) {
      failed = true;
      System.err.println("[onyx] GUI font fell back to Minecraft's bitmap font: " + error);
   }

   private static TtfFont font(int index) {
      if (FontPreference.current() == FontPreference.Face.MISANS) {
         return Typeface.misansFace();
      }

      if (FONTS[index] == null) {
         String[] weights = new String[]{"regular", "medium", "semibold", "bold"};
         FONTS[index] = TtfFont.load("/assets/onyx/font/ttf/googlesansflex_24pt-" + weights[index] + ".ttf", 24.0F);
      }

      return FONTS[index];
   }

   private static int codeLength(String text, int i) {
      if (i + 1 >= text.length()) {
         return 1;
      } else {
         return text.charAt(i + 1) == 35 && isHex(text, i + 2) ? 8 : 2;
      }
   }

   private static boolean isHex(String text, int i) {
      if (i + 6 > text.length()) {
         return false;
      }

      for (int k = i; k < i + 6; k++) {
         if (Character.digit(text.charAt(k), 16) < 0) {
            return false;
         }
      }

      return true;
   }

   private static int hexColor(String text, int i) {
      return 0xFF000000 | Integer.parseInt(text.substring(i, i + 6), 16);
   }

   private static int format(int flags, char code) {
      if ("0123456789abcdef".indexOf(code) < 0 && code != 'r') {
         switch (code) {
            case 'k':
               return flags | 4;
            case 'l':
               return flags | 1;
            case 'm':
               return flags | 8;
            case 'n':
               return flags | 16;
            case 'o':
               return flags | 2;
            default:
               return flags;
         }
      } else {
         return 0;
      }
   }

   private static float bitmapWidth(FontRenderer renderer, char c) {
      bypass++;

      try {
         return renderer.func_78263_a(c);
      } finally {
         bypass--;
      }
   }

   private static void bitmapGlyph(FontRenderer renderer, char c, float x, float y, int color, int flags) {
      String text = ((flags & 1) != 0 ? "§l" : "") + ((flags & 2) != 0 ? "§o" : "") + c;
      bypass++;

      try {
         renderer.func_175065_a(text, x, y, color, false);
      } finally {
         bypass--;
      }

      GlStateManager.func_179098_w();
      GlStateManager.func_179147_l();
      GlStateManager.func_179120_a(770, 771, 1, 771);
   }

   private static int darken(int color) {
      return color & 0xFF000000 | (color & 16579836) >> 2;
   }

   private static void line(float x, float y, float width, int color) {
      GlStateManager.func_179090_x();
      GlStateManager.func_179131_c((color >> 16 & 0xFF) / 255.0F, (color >> 8 & 0xFF) / 255.0F, (color & 0xFF) / 255.0F, (color >>> 24) / 255.0F);
      GL11.glBegin(7);
      GL11.glVertex2f(x, y);
      GL11.glVertex2f(x, y + 1.0F);
      GL11.glVertex2f(x + width, y + 1.0F);
      GL11.glVertex2f(x + width, y);
      GL11.glEnd();
      GlStateManager.func_179098_w();
   }

   private static float layout(FontRenderer renderer, GuiFont.Metrics metrics, String text, float x, float y, int base, boolean shadow, boolean draw) {
      if (text == null) {
         return 0.0F;
      }

      float width = 0.0F;
      int flags = 0;
      int color = shadow ? darken(base) : base;

      for (int i = 0; i < text.length(); i++) {
         char c = text.charAt(i);
         if (c != 167 || i + 1 >= text.length()) {
            float advance = metrics.advance(renderer, c, (flags & 1) != 0);
            if (draw && c != 167 && c != '\n' && c != '\r') {
               char glyph = (flags & 4) != 0 && c != ' '
                  ? "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789".charAt(renderer.field_78289_c.nextInt("ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789".length()))
                  : c;
               TtfFont font = metrics.resolve(glyph, (flags & 1) != 0);
               if (font.has(glyph)) {
                  font.drawGlyph(glyph, x + width, y + 7.0F, metrics.scale(font), color, (flags & 2) != 0);
               } else {
                  bitmapGlyph(renderer, glyph, x + width, y, color, flags);
               }

               if ((flags & 8) != 0) {
                  line(x + width, y + 3.85F, advance, color);
               }

               if ((flags & 16) != 0) {
                  line(x + width, y + 8.0F, advance, color);
               }
            }

            width += advance;
         } else if (text.charAt(i + 1) == '#' && isHex(text, i + 2)) {
            int hex = hexColor(text, i + 2);
            color = shadow ? darken(hex) : hex;
            flags = 0;
            i += 7;
         } else {
            char code = Character.toLowerCase(text.charAt(++i));
            flags = format(flags, code);
            if ("0123456789abcdef".indexOf(code) >= 0) {
               int palette = renderer.func_175064_b(code);
               color = base & 0xFF000000 | (shadow ? darken(palette) : palette);
            } else if (code == 'r') {
               color = shadow ? darken(base) : base;
            }
         }
      }

      return width;
   }

   public static Integer draw(FontRenderer renderer, String text, float x, float y, int color, boolean shadow, boolean singlePass) {
      boolean blend = GL11.glIsEnabled(3042);
      boolean texture = GL11.glIsEnabled(3553);
      boolean lighting = GL11.glIsEnabled(2896);
      boolean alphaTest = GL11.glIsEnabled(3008);
      boolean colorLogic = GL11.glIsEnabled(3058);
      int activeUnit = GL11.glGetInteger(34016);
      int envMode = GL11.glGetTexEnvi(8960, 8704);
      int srcRgb = GL11.glGetInteger(32969);
      int dstRgb = GL11.glGetInteger(32968);
      int srcAlpha = GL11.glGetInteger(32971);
      int dstAlpha = GL11.glGetInteger(32970);

      try {
         if (text == null) {
            return 0;
         }

         draws++;
         if ((color & -67108864) == 0) {
            color |= -16777216;
         }

         GuiFont.Metrics metrics = new GuiFont.Metrics();
         metrics.prepare(text);
         GlStateManager.func_179138_g(OpenGlHelper.field_77478_a);
         GlStateManager.func_179140_f();
         GlStateManager.func_179118_c();
         GlStateManager.func_179134_v();
         GlStateManager.func_179098_w();
         GlStateManager.func_179147_l();
         GlStateManager.func_179120_a(770, 771, 1, 771);
         GL11.glTexEnvi(8960, 8704, 8448);
         if (singlePass) {
            if (!shadow || CustomGuiModule.fontShadow()) {
               layout(renderer, metrics, text, x, y, color, shadow, true);
            }
         } else {
            if (shadow && CustomGuiModule.fontShadow()) {
               layout(renderer, metrics, text, x + 1.0F, y + 1.0F, color, true, true);
            }

            layout(renderer, metrics, text, x, y, color, false, true);
         }

         return (int)(x + Math.round(layout(renderer, metrics, text, 0.0F, 0.0F, 0, false, false)));
      } catch (Throwable error) {
         fail(error);
         return null;
      } finally {
         GL11.glTexEnvi(8960, 8704, envMode);
         GlStateManager.func_179120_a(srcRgb, dstRgb, srcAlpha, dstAlpha);
         if (blend) {
            GlStateManager.func_179084_k();
            GlStateManager.func_179147_l();
         } else {
            GlStateManager.func_179084_k();
         }

         if (texture) {
            GlStateManager.func_179090_x();
            GlStateManager.func_179098_w();
         } else {
            GlStateManager.func_179090_x();
         }

         if (lighting) {
            GlStateManager.func_179140_f();
            GlStateManager.func_179145_e();
         } else {
            GlStateManager.func_179140_f();
         }

         if (alphaTest) {
            GlStateManager.func_179118_c();
            GlStateManager.func_179141_d();
         } else {
            GlStateManager.func_179118_c();
         }

         if (colorLogic) {
            GlStateManager.func_179134_v();
            GlStateManager.func_179115_u();
         } else {
            GlStateManager.func_179134_v();
         }

         GlStateManager.func_179138_g(activeUnit);
         GlStateManager.func_179131_c(1.0F, 1.0F, 1.0F, 1.0F);
      }
   }

   public static Integer width(FontRenderer renderer, String text) {
      try {
         return Math.round(layout(renderer, new GuiFont.Metrics(), text, 0.0F, 0.0F, 0, false, false));
      } catch (Throwable error) {
         fail(error);
         return null;
      }
   }

   public static Integer charWidth(FontRenderer renderer, char c) {
      try {
         return c == 167 ? -1 : Math.round(new GuiFont.Metrics().advance(renderer, c, false));
      } catch (Throwable error) {
         fail(error);
         return null;
      }
   }

   private static int codeStartAt(String text, int i) {
      for (int start = Math.max(0, i - 7); start <= i; start++) {
         if (text.charAt(start) == 167) {
            int length = codeLength(text, start);
            if (i < start + length) {
               return start;
            }
         }
      }

      return -1;
   }

   private static float[] advances(FontRenderer renderer, String text) {
      GuiFont.Metrics metrics = new GuiFont.Metrics();
      float[] widths = new float[text.length()];
      int flags = 0;

      for (int i = 0; i < text.length(); i++) {
         char c = text.charAt(i);
         if (c == 167 && i + 1 < text.length()) {
            int length = codeLength(text, i);
            if (length == 8) {
               flags = 0;
            } else {
               flags = format(flags, Character.toLowerCase(text.charAt(i + 1)));
            }

            i += length - 1;
         } else {
            widths[i] = metrics.advance(renderer, c, (flags & 1) != 0);
         }
      }

      return widths;
   }

   public static String trim(FontRenderer renderer, String text, int limit, boolean reverse) {
      try {
         if (text != null && !text.isEmpty()) {
            float[] widths = advances(renderer, text);
            float width = 0.0F;
            if (reverse) {
               int start = text.length();

               for (int i = text.length() - 1; i >= 0; i--) {
                  int codeStart = codeStartAt(text, i);
                  if (codeStart >= 0) {
                     start = codeStart;
                     i = codeStart;
                  } else {
                     if (Math.round(width + widths[i]) > limit) {
                        break;
                     }

                     width += widths[i];
                     start = i;
                  }
               }

               return text.substring(start);
            } else {
               int end = 0;

               for (int i = 0; i < text.length(); i++) {
                  if (text.charAt(i) == 167 && i + 1 < text.length()) {
                     int length = codeLength(text, i);
                     end = i + length;
                     i += length - 1;
                  } else {
                     if (Math.round(width + widths[i]) > limit) {
                        break;
                     }

                     width += widths[i];
                     end = i + 1;
                  }
               }

               return text.substring(0, end);
            }
         } else {
            return text;
         }
      } catch (Throwable error) {
         fail(error);
         return null;
      }
   }

   public static Integer wrapIndex(FontRenderer renderer, String text, int limit) {
      try {
         float[] widths = advances(renderer, text);
         float width = 0.0F;
         int space = -1;
         int visible = 0;

         for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == 167 && i + 1 < text.length()) {
               i += codeLength(text, i) - 1;
            } else {
               if (c == '\n') {
                  return i;
               }

               if (c == ' ') {
                  space = i;
               }

               width += widths[i];
               if (Math.round(width) > limit) {
                  return space >= 0 ? space : (visible == 0 ? i + 1 : i);
               }

               visible++;
            }
         }

         return text.length();
      } catch (Throwable error) {
         fail(error);
         return null;
      }
   }

   private static final class Metrics {
      final TtfFont normal = GuiFont.font(CustomGuiModule.mediumFont() ? 1 : 0);
      final TtfFont bold = GuiFont.font(CustomGuiModule.mediumFont() ? 3 : 2);
      final float scale = 7.0F / Math.max(1.0F, this.normal.ascent()) * CustomGuiModule.fontSize();
      final float spacing = CustomGuiModule.fontSpacing();

      private Metrics() {
      }

      TtfFont resolve(char c, boolean heavy) {
         return Typeface.runFont(heavy ? this.bold : this.normal, c);
      }

      float scale(TtfFont font) {
         return this.scale * this.normal.size() / font.size();
      }

      float advance(FontRenderer renderer, char c, boolean heavy) {
         if (c != 167 && c != '\n' && c != '\r') {
            TtfFont font = this.resolve(c, false);
            float width = font.has(c) ? font.advance(c) * this.scale(font) : GuiFont.bitmapWidth(renderer, c);
            return Math.max(0.0F, width + this.spacing) + (heavy ? 1.0F : 0.0F);
         } else {
            return 0.0F;
         }
      }

      void prepare(String text) {
         for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            this.resolve(c, false).glyph(c);
            this.resolve(c, true).glyph(c);
         }

         if (text.indexOf(167) >= 0) {
            for (int i = 0; i < "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789".length(); i++) {
               char c = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789".charAt(i);
               this.normal.glyph(c);
               this.bold.glyph(c);
            }
         }
      }
   }
}
