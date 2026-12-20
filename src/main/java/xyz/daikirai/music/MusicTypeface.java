package xyz.daikirai.music;

import java.io.File;
import net.minecraft.client.Minecraft;
import xyz.daikirai.gui.onyx.render.TtfFont;
import xyz.daikirai.gui.onyx.render.Typeface;

public final class MusicTypeface {
   private static final float RASTER_SIZE = 12.0F;
   private static final float SUPERSAMPLE = 4.0F;
   private static final int ATLAS = 4096;
   private static final String BUNDLED = "/assets/clickgui/font/misans-medium.ttf";
   private static final String MEDIUM_FILE = "MiSans-Medium.ttf";
   private static boolean loaded;
   private static boolean usable;
   private static TtfFont regular;
   private static TtfFont bold;
   public static final Typeface.Style DISPLAY = style(24.0F, 30.0F, true);
   public static final Typeface.Style HEADLINE_LARGE = style(20.0F, 26.0F, true);
   public static final Typeface.Style HEADLINE = style(14.0F, 18.0F, true);
   public static final Typeface.Style BODY = style(12.0F, 16.0F, false);
   public static final Typeface.Style LABEL = style(11.0F, 14.0F, true);
   public static final Typeface.Style LABEL_TIGHT = style(11.0F, 14.0F, true);
   public static final Typeface.Style CAPTION = style(10.0F, 13.0F, false);
   public static final Typeface.Style MICRO = style(9.0F, 12.0F, true);
   public static final Typeface.Style SEARCH = style(15.0F, 20.0F, false);
   public static final Typeface.Style ROW = style(14.0F, 18.0F, true);
   public static final Typeface.Style ROW_SUB = style(12.0F, 16.0F, false);
   public static final Typeface.Style CARD_TITLE = style(12.0F, 16.0F, true);
   public static final Typeface.Style ISLAND_ROW = style(12.0F, 15.0F, true);
   public static final Typeface.Style CARD_HEADLINE = style(17.0F, 22.0F, true);
   public static final Typeface.Style CARD_ARTIST = style(12.5F, 16.0F, false);
   public static final Typeface.Style CARD_CLOCK = style(10.5F, 13.0F, true);
   public static final Typeface.Style CARD_LYRIC = mixed(14.0F, 18.0F, true);
   public static final Typeface.Style CARD_SUB = mixed(11.0F, 14.0F, true);
   public static final Typeface.Style CARD_TIME = mixed(9.0F, 12.0F, true);

   private MusicTypeface() {
   }

   public static Typeface.Style style(float size, float lineHeight, boolean strong) {
      load();
      return usable ? Typeface.fromFont(strong ? bold : regular, size, lineHeight) : Typeface.custom(size > 16.0F ? 24.0F : 9.0F, size, lineHeight, strong);
   }

   private static Typeface.Style mixed(float size, float lineHeight, boolean strong) {
      load();
      float optical = size >= 13.0F ? 24.0F : 9.0F;
      return usable ? Typeface.mixed(optical, size, lineHeight, strong, strong ? bold : regular) : Typeface.custom(optical, size, lineHeight, strong);
   }

   public static synchronized void load() {
      if (!loaded) {
         loaded = true;
         regular = loadMiSans();
         if (regular == null) {
            System.out.println("[music] typeface: MiSans Medium not found, falling back to a system CJK face");
            regular = loadFace(new File("C:\\Windows\\Fonts", "msyh.ttc"));
         }

         if (regular == null) {
            regular = loadFace(new File("C:\\Windows\\Fonts", "Deng.ttf"));
         }

         if (regular == null) {
            regular = loadFace(new File("C:\\Windows\\Fonts", "simhei.ttf"));
         }

         bold = regular;
         usable = regular != null;
         if (!usable) {
            System.out.println("[music] typeface: no CJK face found, using the ClickGUI ramp");
         }
      }
   }

   private static TtfFont loadMiSans() {
      TtfFont bundled = TtfFont.load("/assets/clickgui/font/misans-medium.ttf", 12.0F, 4.0F, 4096);
      if (bundled != null) {
         System.out.println("[music] typeface: MiSans Medium (bundled)");
         return bundled;
      }

      File[] candidates = new File[]{
         new File("D:\\Downloads", "MiSans-Medium.ttf"), new File(new File(Minecraft.func_71410_x().field_71412_D, "keystrokes"), "fonts/MiSans-Medium.ttf")
      };

      for (File file : candidates) {
         TtfFont font = loadFace(file);
         if (font != null) {
            System.out.println("[music] typeface: MiSans Medium (" + file + ")");
            return font;
         }
      }

      return null;
   }

   private static TtfFont loadFace(File file) {
      if (file != null && file.isFile()) {
         TtfFont font = TtfFont.loadFile(file, 12.0F, 4.0F, 4096);
         return font != null && (font.has('中') || font.has('あ') || font.has('한')) ? font : null;
      } else {
         return null;
      }
   }

   public static boolean usable() {
      load();
      return usable;
   }
}
