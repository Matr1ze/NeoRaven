package xyz.daikirai.client;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

public final class FontPreference {
   private static final String FILE_NAME = "ui-font.txt";
   private static FontPreference.Face current = FontPreference.Face.AUTO;

   private FontPreference() {
   }

   public static FontPreference.Face current() {
      return current;
   }

   public static synchronized void select(FontPreference.Face face) {
      FontPreference.Face next = face == null ? FontPreference.Face.AUTO : face;
      if (next != current) {
         current = next;
         save();
      }
   }

   public static synchronized void load() {
      File file = file();
      if (file.isFile()) {
         String line;
         try (BufferedReader reader = new BufferedReader(new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8))) {
            while ((line = reader.readLine()) != null) {
               line = line.trim();
               if (!line.isEmpty() && !line.startsWith("#")) {
                  current = FontPreference.Face.of(line);
                  break;
               }
            }
         } catch (IOException e) {
            System.err.println("[onyx] could not read ui-font.txt: " + e);
         }
      }
   }

   private static void save() {
      File file = file();

      try {
         File parent = file.getParentFile();
         if (parent != null && !parent.isDirectory() && !parent.mkdirs()) {
            throw new IOException("could not create " + parent);
         }

         try (FileWriter writer = new FileWriter(file, false)) {
            writer.write("# UI font chosen on first launch (.font).\n");
            writer.write("# auto   = Latin Google Sans, Chinese MiSans\n");
            writer.write("# misans = everything MiSans\n");
            writer.write(current.id());
            writer.write(10);
         }
      } catch (IOException e) {
         System.err.println("[onyx] could not write ui-font.txt: " + e);
      }
   }

   private static File file() {
      return new File(ClientConfig.DIR, "ui-font.txt");
   }

   public enum Face {
      AUTO("auto", "Google Sans · MiSans", "自动（英文 Google Sans，中文 MiSans）"),
      MISANS("misans", "MiSans", "全部 MiSans（中英文统一）");

      private final String id;
      private final String latinTitle;
      private final String summary;

      Face(String id, String latinTitle, String summary) {
         this.id = id;
         this.latinTitle = latinTitle;
         this.summary = summary;
      }

      public String id() {
         return this.id;
      }

      public String latinTitle() {
         return this.latinTitle;
      }

      public String summary() {
         return this.summary;
      }

      static FontPreference.Face of(String raw) {
         if (raw == null) {
            return AUTO;
         }

         String value = raw.trim().toLowerCase(Locale.ROOT);

         for (FontPreference.Face face : values()) {
            if (face.id.equals(value)) {
               return face;
            }
         }

         return AUTO;
      }
   }
}
