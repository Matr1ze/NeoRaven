package xyz.daikirai.module.render;

import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.setting.ColorSetting;

/**
 * Tints the falling rain and snow.
 *
 * <p>1.8.9 draws both weather passes in {@code EntityRenderer.renderRainSnow} with the vertex colour
 * forced to white, so the texture colour is the particle colour. Each pass binds its own texture
 * ({@code rain.png} / {@code snow.png}) before the vertices; the renderer redirect records which one
 * is active and replaces the white with the module colour, keeping the per-vertex shimmer alpha.</p>
 *
 * <p>Both colours are ordinary {@link ColorSetting}s: they follow the client theme by default and
 * can be changed from the ClickGUI palette (which also offers "Follow theme" again), with the same
 * profile persistence as every other colour row.</p>
 */
public final class WeatherColorModule extends Module {
    private static WeatherColorModule instance;

    private ColorSetting rainColor;
    private ColorSetting snowColor;

    public WeatherColorModule(int key) {
        super("Weather Color", Category.render, key);
        instance = this;
    }

    @Override
    public void link() {
        rainColor = (ColorSetting) ModuleManager.setting(this, "Rain color");
        snowColor = (ColorSetting) ModuleManager.setting(this, "Snow color");
    }

    /** ARGB tint for the active weather texture, or -1 when no tint should be applied. */
    public static int tint(boolean snow) {
        WeatherColorModule module = instance;
        if (module == null || !module.isEnabled()) {
            return -1;
        }
        ColorSetting setting = snow ? module.snowColor : module.rainColor;
        return setting == null ? -1 : setting.color();
    }

    public static boolean active() {
        return instance != null && instance.isEnabled();
    }
}
