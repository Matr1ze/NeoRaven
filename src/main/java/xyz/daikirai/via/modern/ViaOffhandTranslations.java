package xyz.daikirai.via.modern;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.LinkedHashMap;

/** Classpath fallback for native controls and smithing labels, independent of Boop's UI language. */
public final class ViaOffhandTranslations {
    public static final String SWAP_OFFHAND = "key.boop.swapOffhand";
    private static final String[] KEYS = {SWAP_OFFHAND, "boop.smithing.template", "boop.smithing.base",
            "boop.smithing.addition", "boop.smithing.result"};
    private static final String[] ENGLISH = {"Swap Main Hand and Offhand", "Template", "Gear", "Material", "Result"};

    private ViaOffhandTranslations() { }

    /**
     * Boop is started by a tweaker, without an FML mod resource pack. Native Locale therefore
     * cannot discover assets/boop/lang itself. Fill only our missing keys after normal pack
     * loading, in Minecraft's own fallback/selected-language order. A pack's translation wins.
     */
    public static void loadFallback(Map<String, String> translations, List<String> languageCodes) {
        Map<String, String> fallback = new LinkedHashMap<String, String>();
        for (int i = 0; i < KEYS.length; i++) fallback.put(KEYS[i], ENGLISH[i]);
        read("en_US", fallback);
        for (String language : languageCodes) {
            read(language, fallback);
        }
        for (String key : KEYS) if (!translations.containsKey(key)) translations.put(key, fallback.get(key));
    }

    private static void read(String language, Map<String, String> fallback) {
        // Keep this loader scoped to the three shipped translations, not arbitrary classpath paths.
        if (!"en_US".equals(language) && !"zh_CN".equals(language) && !"zh_TW".equals(language)) return;
        InputStream stream = ViaOffhandTranslations.class.getResourceAsStream(
                "/assets/boop/lang/" + language + ".lang");
        if (stream == null) return;
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                int separator = line.indexOf('=');
                if (separator < 1 || separator == line.length() - 1) continue;
                String key = line.substring(0, separator);
                if (fallback.containsKey(key)) fallback.put(key, line.substring(separator + 1));
            }
        } catch (IOException ignored) {
            // Missing/broken resources must leave readable English labels.
        }
    }
}
