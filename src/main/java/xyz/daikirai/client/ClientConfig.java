package xyz.daikirai.client;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import net.minecraft.client.Minecraft;
import xyz.daikirai.gui.CategoryComponent;
import xyz.daikirai.gui.ClickGui;
import xyz.daikirai.module.ClickGuiModule;
import xyz.daikirai.module.minigames.SpeedBuildersModule;
import xyz.daikirai.module.render.WatermarkModule;

public final class ClientConfig {
   public static final String DIR = Minecraft.func_71410_x().field_71412_D + File.separator + "keystrokes";
   public static String defaultProfile;

   private ClientConfig() {
   }

   private static void write(FileWriter w, String key, Object value) throws Exception {
      w.write(key + ": " + value + "\n");
   }

   public static void save() {
      try {
         File file = new File(DIR, "config.txt");
         if (!file.exists()) {
            file.getParentFile().mkdirs();
            file.createNewFile();
         }

         FileWriter w = new FileWriter(file, false);
         write(w, "default_profile", defaultProfile == null ? "" : defaultProfile);
         write(w, "save_categories", ClickGuiModule.saveCategoryPositions.isToggled());
         if (Profiles.current == null) {
            write(w, "island_text", Base64.getEncoder().encodeToString(WatermarkModule.instance.islandText().getBytes(StandardCharsets.UTF_8)));
         }

         for (CategoryComponent c : ClickGui.categories) {
            write(w, "category-" + c.categoryName.name(), c.getX() + "," + c.getY());
         }

         write(w, "friends", String.join(",", Friends.friends));
         write(w, "enemies", String.join(",", Friends.enemies));
         w.close();
      } catch (Exception var4) {
      }
   }

   public static void load() {
      Friends.friends.clear();
      Friends.enemies.clear();
      File file = new File(DIR, "config.txt");
      boolean loaded = false;
      if (file.exists()) {
         try {
            BufferedReader r = new BufferedReader(new FileReader(file));

            String line;
            while ((line = r.readLine()) != null) {
               if (line.contains(": ")) {
                  String[] kv = line.split(": ");
                  if (kv.length > 1) {
                     String key = kv[0];
                     String value = kv[1];
                     if (key.equals("default_profile")) {
                        defaultProfile = value;
                     } else if (key.equals("island_text")) {
                        try {
                           WatermarkModule.instance.setIslandText(new String(Base64.getDecoder().decode(value), StandardCharsets.UTF_8));
                        } catch (IllegalArgumentException var13) {
                        }
                     } else if (key.equals("save_categories")) {
                        ClickGuiModule.saveCategoryPositions.setEnabled(value.equals("true"));
                        ClickGuiModule.saveCategoryPositions.updateLabel();
                     } else if (key.startsWith("category-") && ClickGuiModule.saveCategoryPositions.isToggled()) {
                        String name = key.substring("category-".length());
                        String[] xy = value.split(",");
                        if (xy.length == 2) {
                           try {
                              float x = Float.parseFloat(xy[0]);
                              float y = Float.parseFloat(xy[1]);

                              for (CategoryComponent c : ClickGui.categories) {
                                 if (c.categoryName.name().equals(name)) {
                                    c.setX(x);
                                    c.setY(y);
                                    break;
                                 }
                              }
                           } catch (Exception var14) {
                           }
                        }
                     } else if (key.startsWith("friends")) {
                        for (String s : value.split(",")) {
                           if (!s.isEmpty()) {
                              Friends.friends.add(s);
                           }
                        }
                     } else if (key.startsWith("enemies")) {
                        for (String s : value.split(",")) {
                           if (!s.isEmpty()) {
                              Friends.enemies.add(s);
                           }
                        }
                     }
                  }
               }
            }

            r.close();
            loaded = true;
         } catch (Exception var15) {
         }
      }

      if (!loaded) {
         save();
      }

      Profiles.loadAll();
      SpeedBuildersModule.loadTimes();
   }
}
