package xyz.daikirai.client;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/** Runs without a game window and never writes the user's language preferences. */
public final class UiLanguageCheck {
    public static void main(String[] args) throws Exception {
        Field field = UiLanguage.class.getDeclaredField("current");
        field.setAccessible(true);
        Object original = field.get(null);
        try {
            JsonObject dictionary = new JsonParser().parse(new InputStreamReader(
                    UiLanguageCheck.class.getResourceAsStream("/assets/clickgui/lang/zh_cn.json"),
                    StandardCharsets.UTF_8)).getAsJsonObject();
            Map<String, String> aliases = new HashMap<>();
            for (Map.Entry<String, JsonElement> entry : dictionary.entrySet()) {
                String alias = entry.getKey().toLowerCase(Locale.ROOT).replace(" ", "");
                String value = entry.getValue().getAsString();
                String previous = aliases.put(alias, value);
                if (previous != null) equal(previous, value);
            }
            String[] labels = {"Accounts", "Search accounts", "No accounts yet", "No matching accounts",
                    "Restore launcher", "Proxy settings", "Create New World", "Re-Create", "Play",
                    "Add server", "Direct connect", "Protocol", "Refresh", "Edit", "Delete", "Join",
                    "Add account", "Copy username", "Use proxy", "Start session", "Menu background",
                    "Background image", "Dark mode", "Clock face", "Video", "Appearance",
                    "Key bindings", "Language", "Menu style", "ArrayList position", "Profile loaded"};
            field.set(null, UiLanguage.Language.CHINESE);
            for (String label : labels) {
                String translated = UiLanguage.text(label);
                if (translated.equals(label)) throw new AssertionError("Missing translation: " + label);
            }
            equal("账号管理", UiLanguage.text("Accounts"));
            equal("创建新世界", UiLanguage.text("Create New World"));
            equal("Telly桥", UiLanguage.text("Telly"));
            equal("§c已禁用", UiLanguage.text("§cDisabled"));
            equal("2 个世界", UiLanguage.format("%d worlds", 2));
            equal("0 个服务器", UiLanguage.format("%d servers", 0));
            equal("当前账号：100% Telly", UiLanguage.format("Session: %s", "100% Telly"));
            equal("破坏进度：75%", UiLanguage.format("Break Progress: %d%%", 75));
            equal("将永久删除“Creative 100%”及其存档文件夹。",
                    UiLanguage.format("\"%s\" and its folder will be deleted permanently.", "Creative 100%"));
            for (String term : new String[]{"Microsoft", "SOCKS5", "HTTP/HTTPS", "FisProxy", "Hypixel",
                    "Godbridge", "Flux", "1.8.9", "My custom profile"}) equal(term, UiLanguage.text(term));
            equal(null, UiLanguage.text(null));
            equal("", UiLanguage.text(""));
            field.set(null, UiLanguage.Language.ENGLISH);
            for (String label : labels) equal(label, UiLanguage.text(label));
            equal("2 worlds", UiLanguage.format("%d worlds", 2));
            equal("Delete 100% Telly?", UiLanguage.format("Delete %s?", "100% Telly"));
            System.out.println("Localization checks passed");
        } finally {
            field.set(null, original);
        }
    }

    private static void equal(String expected, String actual) {
        if (expected == null ? actual != null : !expected.equals(actual)) {
            throw new AssertionError(expected + " != " + actual);
        }
    }
}
