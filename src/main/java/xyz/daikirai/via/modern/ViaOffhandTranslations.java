package xyz.daikirai.via.modern;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class ViaOffhandTranslations {
   public static final String SWAP_OFFHAND = "key.boop.swapOffhand";
   private static final String[] KEYS = new String[]{
      "key.boop.swapOffhand", "boop.smithing.template", "boop.smithing.base", "boop.smithing.addition", "boop.smithing.result"
   };
   private static final String[] ENGLISH = new String[]{"Swap Main Hand and Offhand", "Template", "Gear", "Material", "Result"};

   private ViaOffhandTranslations() {
   }

   public static void loadFallback(Map<String, String> translations, List<String> languageCodes) {
      Map<String, String> fallback = new LinkedHashMap<>();

      for (int i = 0; i < KEYS.length; i++) {
         fallback.put(KEYS[i], ENGLISH[i]);
      }

      read("en_US", fallback);

      for (String language : languageCodes) {
         read(language, fallback);
      }

      for (String key : KEYS) {
         if (!translations.containsKey(key)) {
            translations.put(key, fallback.get(key));
         }
      }
   }

   private static void read(String language, Map<String, String> fallback) {
      if ("en_US".equals(language) || "zh_CN".equals(language) || "zh_TW".equals(language)) {
         InputStream stream = ViaOffhandTranslations.class.getResourceAsStream("/assets/boop/lang/" + language + ".lang");
         if (stream != null) {
            String line;
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
               while ((line = reader.readLine()) != null) {
                  int separator = line.indexOf(61);
                  if (separator >= 1 && separator != line.length() - 1) {
                     String key = line.substring(0, separator);
                     if (fallback.containsKey(key)) {
                        fallback.put(key, line.substring(separator + 1));
                     }
                  }
               }
            } catch (IOException var18) {
            }
         }
      }
   }
}
