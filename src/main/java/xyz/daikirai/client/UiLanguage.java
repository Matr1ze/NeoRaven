package xyz.daikirai.client;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.Minecraft;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/** Presentation-only localization. Module IDs, setting keys and user names stay unchanged. */
public final class UiLanguage {
    public enum Language { ENGLISH, CHINESE }

    private static final String FILE_NAME = "ui-language.txt";
    private static final Map<String, String> CHINESE = new HashMap<>();
    private static final Map<String, String[]> MODULE_HELP = new HashMap<>();
    private static Language current = Language.ENGLISH;

    static {
        try (InputStream in = UiLanguage.class.getResourceAsStream("/assets/clickgui/lang/zh_cn.json")) {
            if (in == null) throw new IOException("Missing Chinese UI dictionary");
            JsonObject entries = new JsonParser().parse(
                    new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            for (Map.Entry<String, JsonElement> entry : entries.entrySet()) {
                String key = entry.getKey().toLowerCase(Locale.ROOT);
                String value = entry.getValue().getAsString();
                CHINESE.put(key, value);
                // The registry uses both AutoClicker and Auto Clicker for built-in labels.
                CHINESE.put(key.replace(" ", ""), value);
            }
        } catch (IOException | RuntimeException e) {
            System.err.println("[NeoRaven] could not load Chinese UI translations: " + e);
        }
        try (InputStream in = UiLanguage.class.getResourceAsStream("/assets/clickgui/lang/module-help.json")) {
            if (in == null) throw new IOException("Missing module help");
            JsonObject entries = new JsonParser().parse(
                    new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            for (Map.Entry<String, JsonElement> entry : entries.entrySet()) {
                com.google.gson.JsonArray pair = entry.getValue().getAsJsonArray();
                MODULE_HELP.put(entry.getKey(), new String[]{pair.get(0).getAsString(), pair.get(1).getAsString()});
            }
        } catch (IOException | RuntimeException e) {
            System.err.println("[NeoRaven] could not load module help: " + e);
        }
    }

    private UiLanguage() {}

    public static Language current() { return current; }
    public static boolean isChinese() { return current == Language.CHINESE; }

    public static void select(Language language) {
        current = language == null ? Language.ENGLISH : language;
        save();
    }

    /** Load before constructing the GUI; older installs inherit their game language. */
    public static void load() {
        File file = file();
        if (!file.isFile()) {
            String gameLanguage = Minecraft.getMinecraft().gameSettings.language;
            current = gameLanguage != null && gameLanguage.startsWith("zh")
                    ? Language.CHINESE : Language.ENGLISH;
            if (!new File(ClientConfig.DIR, "ui-font.txt").isFile()) {
                FontPreference.select(isChinese() ? FontPreference.Face.MISANS : FontPreference.Face.AUTO);
            }
            return;
        }
        try (BufferedReader reader = Files.newBufferedReader(file.toPath(), StandardCharsets.UTF_8)) {
            String line;
            while ((line = reader.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty() || line.startsWith("#")) continue;
                current = line.equalsIgnoreCase("zh_cn") ? Language.CHINESE : Language.ENGLISH;
                break;
            }
        } catch (IOException e) {
            System.err.println("[NeoRaven] could not read " + FILE_NAME + ": " + e);
        }
    }

    public static String moduleName(xyz.daikirai.module.Module module) {
        if (!module.isScript() && !module.isProfile() && "Manager".equals(module.getName())) {
            return isChinese() ? (module.moduleCategory() == xyz.daikirai.module.Category.profiles
                    ? "配置管理" : "脚本管理") : module.getName();
        }
        return module.isProfile() || module.isScript() ? module.getName() : text(module.getName());
    }

    public static String moduleHelp(xyz.daikirai.module.Module module) {
        if (module.isProfile() || module.isScript()) return "";
        String name = module.getName();
        String[] pair = MODULE_HELP.get(module.moduleCategory().name() + ":" + name);
        if (pair == null) pair = MODULE_HELP.get(name);
        return pair == null ? "" : pair[isChinese() ? 1 : 0];
    }

    /** Exact dictionary lookup only: unknown terms and user-provided text are never guessed. */
    public static String text(String english) {
        if (!isChinese() || english == null || english.isEmpty()) return english;
        String translated = CHINESE.get(english.toLowerCase(Locale.ROOT));
        if (translated != null) return translated;
        // Preserve leading Minecraft color codes on labels such as §cDisabled.
        int prefix = 0;
        while (prefix + 1 < english.length() && english.charAt(prefix) == '\u00a7') prefix += 2;
        if (prefix > 0) {
            translated = CHINESE.get(english.substring(prefix).toLowerCase(Locale.ROOT));
            if (translated != null) return english.substring(0, prefix) + translated;
        }
        return english;
    }

    public static String format(String english, Object... arguments) {
        return String.format(Locale.ROOT, text(english), arguments);
    }

    private static void save() {
        File file = file();
        try {
            Files.createDirectories(file.toPath().getParent());
            try (java.io.BufferedWriter writer = Files.newBufferedWriter(file.toPath(), StandardCharsets.UTF_8)) {
                writer.write(isChinese() ? "zh_cn" : "en_us");
                writer.newLine();
            }
        } catch (IOException e) {
            System.err.println("[NeoRaven] could not write " + FILE_NAME + ": " + e);
        }
    }

    private static File file() { return new File(ClientConfig.DIR, FILE_NAME); }
}
