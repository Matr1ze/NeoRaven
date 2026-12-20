package xyz.daikirai.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Map.Entry;
import xyz.daikirai.lua.LuaModule;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;

public final class UiLanguage {
   private static final String FILE_NAME = "ui-language.txt";
   private static final Map<String, String> CHINESE = new HashMap<>();
   private static final Map<String, String[]> MODULE_HELP = new HashMap<>();
   private static UiLanguage.Language current = UiLanguage.Language.ENGLISH;

   private UiLanguage() {
   }

   public static UiLanguage.Language current() {
      return current;
   }

   public static boolean isChinese() {
      return current == UiLanguage.Language.CHINESE;
   }

   public static void select(UiLanguage.Language language) {
      current = language == null ? UiLanguage.Language.ENGLISH : language;
      save();
   }

   public static void load() {
      current = UiLanguage.Language.ENGLISH;
      File file = file();
      if (file.isFile()) {
         String line;
         try (BufferedReader reader = Files.newBufferedReader(file.toPath(), StandardCharsets.UTF_8)) {
            while ((line = reader.readLine()) != null) {
               line = line.trim();
               if (!line.isEmpty() && !line.startsWith("#")) {
                  current = line.equalsIgnoreCase("zh_cn") ? UiLanguage.Language.CHINESE : UiLanguage.Language.ENGLISH;
                  break;
               }
            }
         } catch (IOException e) {
            System.err.println("[NeoRaven] could not read ui-language.txt: " + e);
         }
      }
   }

   public static String moduleName(Module module) {
      if (module.moduleCategory() == Category.lua) {
         return text(module.getDisplayName());
      } else if (!module.isScript() && !module.isProfile() && "Manager".equals(module.getName())) {
         return isChinese() ? (module.moduleCategory() == Category.profiles ? "配置管理" : "脚本管理") : module.getName();
      } else {
         return !module.isProfile() && !module.isScript() ? text(module.getName()) : module.getName();
      }
   }

   public static String moduleHelp(Module module) {
      if (module instanceof LuaModule) {
         return ((LuaModule)module).description();
      }

      if (!module.isProfile() && !module.isScript()) {
         String name = module.getName();
         String[] pair = MODULE_HELP.get(module.moduleCategory().name() + ":" + name);
         if (pair == null) {
            pair = MODULE_HELP.get(name);
         }

         return pair == null ? "" : pair[isChinese() ? 1 : 0];
      } else {
         return "";
      }
   }

   public static String text(String english) {
      if (isChinese() && english != null && !english.isEmpty()) {
         String translated = CHINESE.get(english.toLowerCase(Locale.ROOT));
         if (translated != null) {
            return translated;
         }

         int prefix = 0;

         while (prefix + 1 < english.length() && english.charAt(prefix) == 167) {
            prefix += 2;
         }

         if (prefix > 0) {
            translated = CHINESE.get(english.substring(prefix).toLowerCase(Locale.ROOT));
            if (translated != null) {
               return english.substring(0, prefix) + translated;
            }
         }

         return english;
      } else {
         return english;
      }
   }

   public static String format(String english, Object... arguments) {
      return String.format(Locale.ROOT, text(english), arguments);
   }

   private static void save() {
      File file = file();

      try {
         Files.createDirectories(file.toPath().getParent());

         try (BufferedWriter writer = Files.newBufferedWriter(file.toPath(), StandardCharsets.UTF_8)) {
            writer.write(isChinese() ? "zh_cn" : "en_us");
            writer.newLine();
         }
      } catch (IOException e) {
         System.err.println("[NeoRaven] could not write ui-language.txt: " + e);
      }
   }

   private static File file() {
      return new File(ClientConfig.DIR, "ui-language.txt");
   }

   static {
      try (InputStream in = UiLanguage.class.getResourceAsStream("/assets/clickgui/lang/zh_cn.json")) {
         if (in == null) {
            throw new IOException("Missing Chinese UI dictionary");
         }

         JsonObject entries = new JsonParser().parse(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();

         for (Entry<String, JsonElement> entry : entries.entrySet()) {
            String key = entry.getKey().toLowerCase(Locale.ROOT);
            String value = entry.getValue().getAsString();
            CHINESE.put(key, value);
            CHINESE.put(key.replace(" ", ""), value);
         }
      } catch (IOException | RuntimeException e) {
         System.err.println("[NeoRaven] could not load Chinese UI translations: " + e);
      }

      try (InputStream in = UiLanguage.class.getResourceAsStream("/assets/clickgui/lang/module-help.json")) {
         if (in == null) {
            throw new IOException("Missing module help");
         }

         JsonObject entries = new JsonParser().parse(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();

         for (Entry<String, JsonElement> entry : entries.entrySet()) {
            JsonArray pair = entry.getValue().getAsJsonArray();
            MODULE_HELP.put(entry.getKey(), new String[]{pair.get(0).getAsString(), pair.get(1).getAsString()});
         }
      } catch (IOException | RuntimeException e) {
         System.err.println("[NeoRaven] could not load module help: " + e);
      }
   }

   public enum Language {
      ENGLISH,
      CHINESE;
   }
}
