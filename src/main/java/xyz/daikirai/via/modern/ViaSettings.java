package xyz.daikirai.via.modern;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import java.io.File;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Map.Entry;
import org.apache.logging.log4j.LogManager;

public final class ViaSettings {
   public static final String AUTO = "auto";
   public static final String NATIVE = "native";
   private static final File FILE = new File("./config/NeoRaven/", "via.json");
   private static String global = "auto";
   private static final Map<String, String> servers = new LinkedHashMap<>();
   private static boolean loaded;

   private ViaSettings() {
   }

   public static String key(String address) {
      if (address == null) {
         return "";
      }

      String key = address.trim().toLowerCase(Locale.ROOT);
      if (key.endsWith(":25565")) {
         key = key.substring(0, key.length() - 6);
      }

      if (key.endsWith(".")) {
         key = key.substring(0, key.length() - 1);
      }

      return key;
   }

   public static synchronized String global() {
      load();
      return global;
   }

   public static synchronized void setGlobal(String choice) {
      load();
      global = normalize(choice);
      save();
   }

   public static synchronized String override(String address) {
      load();
      return servers.get(key(address));
   }

   public static synchronized void setOverride(String address, String choice) {
      load();
      String key = key(address);
      if (!key.isEmpty()) {
         if (choice == null) {
            servers.remove(key);
         } else {
            servers.put(key, normalize(choice));
         }

         save();
      }
   }

   public static synchronized String choiceFor(String address) {
      String own = override(address);
      return own != null ? own : global();
   }

   private static String normalize(String choice) {
      if (choice == null) {
         return "auto";
      } else {
         String trimmed = choice.trim();
         if (trimmed.equalsIgnoreCase("auto")) {
            return "auto";
         } else {
            return trimmed.equalsIgnoreCase("native") ? "native" : trimmed;
         }
      }
   }

   private static void load() {
      if (!loaded) {
         loaded = true;
         if (FILE.isFile()) {
            try (Reader reader = Files.newBufferedReader(FILE.toPath(), StandardCharsets.UTF_8)) {
               JsonElement root = new JsonParser().parse(reader);
               if (root != null && root.isJsonObject()) {
                  JsonObject object = root.getAsJsonObject();
                  if (object.has("global") && object.get("global").isJsonPrimitive()) {
                     global = normalize(object.get("global").getAsString());
                  }

                  if (object.has("servers") && object.get("servers").isJsonObject()) {
                     for (Entry<String, JsonElement> entry : object.getAsJsonObject("servers").entrySet()) {
                        if (entry.getValue().isJsonPrimitive()) {
                           servers.put(key(entry.getKey()), normalize(entry.getValue().getAsString()));
                        }
                     }
                  }
               }
            } catch (Exception e) {
               LogManager.getLogger("NeoRaven/Via").warn("Failed to read Via settings", e);
            }
         }
      }
   }

   private static void save() {
      try {
         File dir = FILE.getParentFile();
         if (dir != null && !dir.isDirectory() && !dir.mkdirs()) {
            return;
         }

         JsonObject root = new JsonObject();
         root.add("global", new JsonPrimitive(global));
         JsonObject own = new JsonObject();

         for (Entry<String, String> entry : servers.entrySet()) {
            own.add(entry.getKey(), new JsonPrimitive(entry.getValue()));
         }

         root.add("servers", own);

         try (Writer writer = Files.newBufferedWriter(FILE.toPath(), StandardCharsets.UTF_8)) {
            writer.write(root.toString());
         }
      } catch (Exception e) {
         LogManager.getLogger("NeoRaven/Via").warn("Failed to save Via settings", e);
      }
   }
}
