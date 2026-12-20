package xyz.daikirai.gui.onyx.menu;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.util.Locale;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.gui.GuiScreen;
import xyz.daikirai.client.ClientConfig;

public enum MenuStyle {
   MINECRAFT("Minecraft"),
   ONYX("Onyx"),
   ANDROID("Android");

   private static final File FILE = new File(ClientConfig.DIR, "menu_style.txt");
   private final String label;
   private static MenuStyle current;

   MenuStyle(String label) {
      this.label = label;
   }

   public String label() {
      return this.label;
   }

   public static MenuStyle current() {
      if (current == null) {
         current = read();
      }

      return current;
   }

   public static void select(MenuStyle style) {
      if (style != null) {
         current = style;
         write(style);
      }
   }

   public GuiScreen screen() {
      switch (this) {
         case ANDROID:
            return new AndroidMainMenu();
         case ONYX:
            return new MainMenu();
         default:
            return new GuiMainMenu();
      }
   }

   public static GuiScreen wrap(GuiScreen requested) {
      if (requested != null && requested.getClass() == GuiMainMenu.class) {
         MenuStyle style = current();
         return style == MINECRAFT ? requested : style.screen();
      } else {
         return requested;
      }
   }

   private static MenuStyle read() {
      try {
         if (FILE.isFile()) {
            BufferedReader reader = new BufferedReader(new FileReader(FILE));

            try {
               String line = reader.readLine();
               if (line != null) {
                  String value = line.trim().toLowerCase(Locale.ROOT);

                  for (MenuStyle style : values()) {
                     if (style.label.toLowerCase(Locale.ROOT).equals(value)) {
                        return style;
                     }
                  }
               }
            } finally {
               reader.close();
            }
         }
      } catch (Exception var12) {
      }

      return ANDROID;
   }

   private static void write(MenuStyle style) {
      try {
         File parent = FILE.getParentFile();
         if (parent != null && !parent.isDirectory() && !parent.mkdirs()) {
            return;
         }

         FileWriter writer = new FileWriter(FILE, false);

         try {
            writer.write(style.label + "\n");
         } finally {
            writer.close();
         }
      } catch (Exception var7) {
      }
   }
}
