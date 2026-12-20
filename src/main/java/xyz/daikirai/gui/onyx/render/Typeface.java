package xyz.daikirai.gui.onyx.render;

import java.io.File;
import net.minecraft.client.renderer.GlStateManager;
import xyz.daikirai.client.FontPreference;

public final class Typeface {
   private static final String ROOT = "/assets/onyx/font/ttf/googlesansflex_";
   private static final String ICONS_PATH = "/assets/onyx/font/ttf/materialicons-regular.ttf";
   private static final String MISANS_PATH = "/assets/clickgui/font/misans-medium.ttf";
   public static final TtfFont ICONS = TtfFont.load("/assets/onyx/font/ttf/materialicons-regular.ttf", 16.0F);
   private static TtfFont regular9;
   private static TtfFont medium9;
   private static TtfFont regular24;
   private static TtfFont medium24;
   private static TtfFont misans24;
   public static final Typeface.Style DISPLAY = new Typeface.Style(24.0F, 42.0F, 48.0F, false);
   public static final Typeface.Style HEADLINE_LARGE = new Typeface.Style(24.0F, 22.0F, 28.0F, false);
   public static final Typeface.Style HEADLINE = new Typeface.Style(24.0F, 14.0F, 20.0F, true);
   public static final Typeface.Style TITLE = HEADLINE;
   public static final Typeface.Style BODY = new Typeface.Style(9.0F, 12.0F, 16.0F, false);
   public static final Typeface.Style BODY_MEDIUM = new Typeface.Style(9.0F, 12.0F, 16.0F, true);
   public static final Typeface.Style LABEL = new Typeface.Style(9.0F, 11.0F, 16.0F, true);
   public static final Typeface.Style LABEL_TIGHT = new Typeface.Style(9.0F, 11.0F, 14.0F, true);
   public static final Typeface.Style CAPTION = new Typeface.Style(9.0F, 10.0F, 12.0F, true);
   public static final Typeface.Style MICRO = new Typeface.Style(9.0F, 9.0F, 12.0F, true);
   public static final Typeface.Style TINY = new Typeface.Style(9.0F, 8.0F, 10.0F, true);
   private static TtfFont fallback;
   private static boolean fallbackLoaded;
   private static TtfFont symbols;
   private static boolean symbolsLoaded;

   public static Typeface.Style custom(float optical, float size, float lineHeight, boolean medium) {
      return new Typeface.Style(optical, size, lineHeight, medium);
   }

   public static Typeface.Style fromFont(TtfFont font, float size, float lineHeight) {
      return new Typeface.Style(font, size, lineHeight);
   }

   public static Typeface.Style mixed(float optical, float size, float lineHeight, boolean medium, TtfFont secondary) {
      return new Typeface.Style(optical, size, lineHeight, medium, null, secondary);
   }

   public static synchronized TtfFont fallback() {
      if (!fallbackLoaded) {
         fallback = TtfFont.load("/assets/clickgui/font/misans-medium.ttf", 9.0F, 4.0F, 2048);
         fallbackLoaded = true;
      }

      return fallback;
   }

   public static synchronized TtfFont symbols() {
      if (symbolsLoaded) {
         return symbols;
      }

      symbolsLoaded = true;
      String[] candidates = new String[]{
         "C:\\Windows\\Fonts\\seguisym.ttf",
         "C:\\Windows\\Fonts\\segoeui.ttf",
         "C:\\Windows\\Fonts\\arialuni.ttf",
         "/System/Library/Fonts/Apple Symbols.ttf",
         "/Library/Fonts/Arial Unicode.ttf"
      };

      for (String path : candidates) {
         File file = new File(path);
         if (file.isFile()) {
            TtfFont loaded = TtfFont.loadFile(file, 9.0F);
            if (loaded != null && loaded.has('✔')) {
               symbols = loaded;
               break;
            }
         }
      }

      return symbols;
   }

   static TtfFont runFont(TtfFont primary, char c) {
      if (c != ' ' && !primary.has(c)) {
         TtfFont cjk = fallback();
         if (cjk != null && cjk.has(c)) {
            return cjk;
         }

         TtfFont symbol = symbols();
         return symbol != null && symbol.has(c) ? symbol : primary;
      } else {
         return primary;
      }
   }

   private Typeface() {
   }

   private static TtfFont font(boolean medium, float optical) {
      return FontPreference.current() == FontPreference.Face.MISANS ? misansFace(optical > 16.0F) : googleSans(medium, optical);
   }

   public static synchronized void invalidate() {
      regular9 = null;
      medium9 = null;
      regular24 = null;
      medium24 = null;
      misans24 = null;
   }

   public static TtfFont googleSans(boolean medium, float optical) {
      if (optical > 16.0F) {
         if (medium) {
            if (medium24 == null) {
               medium24 = TtfFont.load("/assets/onyx/font/ttf/googlesansflex_24pt-medium.ttf", 24.0F);
            }

            return medium24;
         } else {
            if (regular24 == null) {
               regular24 = TtfFont.load("/assets/onyx/font/ttf/googlesansflex_24pt-regular.ttf", 24.0F);
            }

            return regular24;
         }
      } else if (medium) {
         if (medium9 == null) {
            medium9 = TtfFont.load("/assets/onyx/font/ttf/googlesansflex_9pt-medium.ttf", 9.0F);
         }

         return medium9;
      } else {
         if (regular9 == null) {
            regular9 = TtfFont.load("/assets/onyx/font/ttf/googlesansflex_9pt-regular.ttf", 9.0F);
         }

         return regular9;
      }
   }

   public static TtfFont misansFace() {
      return misansFace(false);
   }

   private static TtfFont misansFace(boolean large) {
      if (!large) {
         TtfFont shared = fallback();
         return shared != null ? shared : TtfFont.load("/assets/clickgui/font/misans-medium.ttf", 9.0F);
      }

      if (misans24 == null) {
         misans24 = TtfFont.load("/assets/clickgui/font/misans-medium.ttf", 24.0F, 2.0F, 2048);
         if (misans24 == null) {
            misans24 = TtfFont.load("/assets/clickgui/font/misans-medium.ttf", 9.0F, 4.0F, 2048);
         }
      }

      return misans24;
   }

   public static Typeface.Style google(float size, float lineHeight, boolean medium) {
      return fromFont(googleSans(medium, medium ? 24.0F : 9.0F), size, lineHeight);
   }

   public static Typeface.Style googleDisplay(float size, float lineHeight) {
      return fromFont(Typeface.DisplayFace.FONT, size, lineHeight);
   }

   public static Typeface.Style misans(float size, float lineHeight) {
      return fromFont(misansFace(size > 16.0F), size, lineHeight);
   }

   private static final class DisplayFace {
      private static final TtfFont FONT = load();

      private static TtfFont load() {
         TtfFont font = TtfFont.load("/assets/onyx/font/ttf/googlesansflex_24pt-regular.ttf", 48.0F, 4.0F, 1024);
         return font == null ? Typeface.googleSans(false, 24.0F) : font;
      }
   }

   public static final class Style {
      private final float optical;
      private final float size;
      public final float lineHeight;
      private final boolean medium;
      private final TtfFont explicit;
      private final TtfFont secondary;

      private Style(float optical, float size, float lineHeight, boolean medium) {
         this(optical, size, lineHeight, medium, null, null);
      }

      private Style(TtfFont explicit, float size, float lineHeight) {
         this(0.0F, size, lineHeight, false, explicit, null);
      }

      private Style(float optical, float size, float lineHeight, boolean medium, TtfFont explicit) {
         this(optical, size, lineHeight, medium, explicit, null);
      }

      private Style(float optical, float size, float lineHeight, boolean medium, TtfFont explicit, TtfFont secondary) {
         this.optical = optical;
         this.size = size;
         this.lineHeight = lineHeight;
         this.medium = medium;
         this.explicit = explicit;
         this.secondary = secondary;
      }

      public TtfFont font() {
         return this.explicit != null ? this.explicit : Typeface.font(this.medium, this.optical);
      }

      public TtfFont fontFor(char character) {
         return this.run(this.font(), character);
      }

      private TtfFont run(TtfFont primary, char c) {
         if (c == ' ' || primary.has(c)) {
            return primary;
         } else {
            return this.secondary != null && this.secondary.has(c) ? this.secondary : Typeface.runFont(primary, c);
         }
      }

      public float scale() {
         return this.size / this.font().size();
      }

      public float width(String text) {
         if (text != null && !text.isEmpty()) {
            TtfFont primary = this.font();
            float total = 0.0F;
            int i = 0;

            while (i < text.length()) {
               TtfFont run = this.run(primary, text.charAt(i));
               int j = i;

               while (j < text.length() && this.run(primary, text.charAt(j)) == run) {
                  j++;
               }

               total += run.width(text.substring(i, j)) * (primary.size() / run.size());
               i = j;
            }

            return total * this.scale();
         } else {
            return 0.0F;
         }
      }

      public void draw(String text, int color) {
         TtfFont primary = this.font();
         float x = 0.0F;
         int i = 0;

         while (i < text.length()) {
            TtfFont run = this.run(primary, text.charAt(i));
            int j = i;

            while (j < text.length() && this.run(primary, text.charAt(j)) == run) {
               j++;
            }

            String part = text.substring(i, j);
            float relative = primary.size() / run.size();
            GlStateManager.func_179094_E();
            GlStateManager.func_179109_b(x, 0.0F, 0.0F);
            if (relative != 1.0F) {
               GlStateManager.func_179152_a(relative, relative, 1.0F);
            }

            run.draw(part, color, 7.0F / relative);
            GlStateManager.func_179121_F();
            x += run.width(part) * relative;
            i = j;
         }
      }

      public void drawBlurredDigit(char digit, int color, float sigma) {
         this.font().drawBlurredDigit(digit, color, sigma);
      }

      public float ascent() {
         return this.font().ascent() * this.scale();
      }

      public float descent() {
         return this.font().descent() * this.scale();
      }

      public float height() {
         return this.ascent() + this.descent();
      }

      public float size() {
         return this.size;
      }

      public boolean supports(String text) {
         if (text != null && !text.isEmpty()) {
            TtfFont primary = this.font();

            for (int i = 0; i < text.length(); i++) {
               char c = text.charAt(i);
               if (c != ' ' && !this.run(primary, c).has(c)) {
                  return false;
               }
            }

            return true;
         } else {
            return true;
         }
      }
   }
}
