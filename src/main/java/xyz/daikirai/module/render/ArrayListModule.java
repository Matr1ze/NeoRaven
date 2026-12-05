package xyz.daikirai.module.render;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import xyz.daikirai.client.Overlay;
import xyz.daikirai.gui.ArrayListPositionEditor;
import xyz.daikirai.gui.ColorEditor;
import xyz.daikirai.module.ClickGuiModule;
import xyz.daikirai.gui.onyx.hud.ArrayListHud;
import xyz.daikirai.gui.onyx.material.Theme;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.ColorSetting;
import xyz.daikirai.module.setting.Setting;
import xyz.daikirai.module.setting.SliderSetting;

import java.util.ArrayList;

/**
 * Material 3 Expressive module list, ported from OpenOnyx's {@code StyleModule} ("Array List").
 *
 * <p>Onyx listed every enabled module with an accent bar, a pill or plain text, coloured from the
 * theme, a static colour, a gradient, a pulse, a rainbow or the module's category, and let the
 * rows slide/fade/scale in. This port keeps all of that and adds the pieces the other ported HUDs
 * share: a scale slider, percentage position with an "Edit position" screen, chat dragging, and a
 * frosted-glass backdrop built on the shared blur pipeline.</p>
 */
public final class ArrayListModule extends Module {

    public static ArrayListModule instance;

    private static final ArrayListHud HUD = new ArrayListHud();
    private static Object listener;

    private final SliderSetting mode = mode("Mode", 0, "Onyx", "Moon");
    private final SliderSetting style = mode("Style", 0, "Accent Bar", "Pills", "Text");
    private final SliderSetting animation = mode("Animation", 2, "Slide", "Fade", "Slide + Fade", "Scale");
    private final SliderSetting sort = mode("Sort", 0, "Longest first", "Shortest first", "A-Z");
    private final SliderSetting colors = mode("Colors", 0, "Accent", "Static", "Fade", "Gradient", "Rainbow", "Category");
    private final ColorSetting color = colorSetting(new ColorSetting("Color", 0xFF7C4DFF));
    private final ColorSetting firstColor = colorSetting(new ColorSetting("First Color", 0xFF7C4DFF));
    private final ColorSetting secondColor = colorSetting(new ColorSetting("Second Color", Theme::hudHighlight));
    private final SliderSetting colorSpeed = slider("Color speed", 1, 0.1, 5, 0.1, "x");
    private final SliderSetting colorSpread = slider("Color spread", 12, 0, 60, 1, " deg");
    private final ButtonSetting suffix = flag("Suffix", true);
    private final ButtonSetting lowercase = flag("Lowercase", false);
    private final ButtonSetting showCombat = flag("Show combat", true);
    private final ButtonSetting showMovement = flag("Show movement", true);
    private final ButtonSetting showPlayer = flag("Show player", true);
    private final ButtonSetting showRender = flag("Show render", true);
    private final ButtonSetting showOther = flag("Show other categories", false);
    private final ButtonSetting background = flag("Background", true);
    /**
     * How the accent-bar style paints its backdrop: {@code Card} is one block behind the whole list
     * (as wide as the longest row), {@code Rows} gives every row its own block that hugs its text.
     */
    private final SliderSetting backgroundStyle = mode("Background style", 1, "Card", "Rows");
    private final ButtonSetting blur = flag("Blur", true);
    private final ButtonSetting dispersionBlur = flag("Dispersion blur", true);
    private final SliderSetting dispersionStrength = slider("Dispersion strength", 160, 50, 300, 5, "%");
    private final ButtonSetting textShadow = flag("Text shadow", true);
    private final ButtonSetting outline = flag("Outline", false);
    private final SliderSetting scale = slider("Scale", 1, 0.5, 2, 0.05, "x");
    private final SliderSetting rowSpacing = slider("Row spacing", 0, 0, 6, 0.5, "");
    private final SliderSetting animationSpeed = slider("Animation speed", 1, 0.25, 3, 0.05, "x");
    private final SliderSetting positionX = slider("Position X", 100, 0, 100, 0.01, "%");
    /** Right column, just under the watermark island, which owns the corner by default. */
    private final SliderSetting positionY = slider("Position Y", 12, 0, 100, 0.01, "%");
    private final ButtonSetting editPosition = button("Edit position");
    private final ArrayList<Setting> onyxSettings = new ArrayList<>(settings);
    public final MoonSettings moon = new MoonSettings();
    private final ArrayList<Setting> moonSettings = new ArrayList<>();

    public ArrayListModule(int key) {
        super("ArrayList", Category.render, key);
        instance = this;
        moonSettings.add(mode);
        moonSettings.addAll(settings.subList(onyxSettings.size(), settings.size()));
    }

    public final class MoonSettings {
        public final SliderSetting suffixStyle = mode("Suffix style", 0, "Space", "Dash", "Brackets", "None");
        public final ButtonSetting lowercase = flag("Lowercase", false);
        public final ButtonSetting shadow = flag("Text shadow", true);
        public final SliderSetting colors = mode("Colors", 1, "Static", "Gradient", "Pulse", "Rainbow", "Category");
        public final ColorSetting color = colorSetting(new ColorSetting("Color", 0xFF8DAEF8));
        public final ColorSetting secondColor = colorSetting(new ColorSetting("Second Color", 0xFFFF9CCB, 75.0F));
        public final SliderSetting colorSpeed = slider("Color speed", 0.8, 0.1, 3, 0.1, "x");
        public final ButtonSetting background = flag("Background", true);
        public final ButtonSetting blur = flag("Blur", true);
        public final SliderSetting backgroundShape = mode("Background shape", 0, "Stepped", "Rows");
        public final ColorSetting backgroundColor = colorSetting(new ColorSetting("Background color", () -> Theme.scheme().surfaceContainerHigh));
        public final SliderSetting backgroundOpacity = slider("Background opacity", 70, 0, 100, 1, "%");
        public final SliderSetting cornerRadius = slider("Corner radius", 3, 0, 6, 0.5, "");
        public final SliderSetting sidebar = mode("Sidebar", 1, "None", "Right", "Left", "Outline");
        public final ButtonSetting sidebarSync = flag("Sync sidebar color", true);
        public final ColorSetting sidebarColor = colorSetting(new ColorSetting("Sidebar color", 0xFFFFFFFF));
        public final SliderSetting sidebarWidth = slider("Sidebar width", 1.5, 0.5, 3, 0.25, "");
        public final SliderSetting padding = slider("Horizontal padding", 5, 3, 9, 0.5, "");
        private final SliderSetting rowSpacing = slider("Row spacing", 2, 0, 8, 0.5, "");
        private final SliderSetting animationSpeed = slider("Animation speed", 1, 0.25, 3, 0.05, "x");
        private final SliderSetting scale = slider("Scale", 1, 0.5, 2, 0.05, "x");
        private final SliderSetting positionX = slider("Position X", 98, 0, 100, 0.01, "%");
        private final SliderSetting positionY = slider("Position Y", 4, 0, 100, 0.01, "%");
        private final ButtonSetting editPosition = button("Edit position");
        private final ButtonSetting showCombat = flag("Show combat", true);
        private final ButtonSetting showMovement = flag("Show movement", true);
        private final ButtonSetting showPlayer = flag("Show player", true);
        private final ButtonSetting showRender = flag("Show render", true);
        private final ButtonSetting showOther = flag("Show other categories", true);

        private MoonSettings() {
            blur.nestInOnyx(background, "Blur");
            backgroundShape.nestInOnyx(background, "Background shape");
            backgroundColor.nestInOnyx(background, "Background color");
            backgroundOpacity.nestInOnyx(background, "Background opacity");
            cornerRadius.nestInOnyx(background, "Corner radius");
        }
    }

    public boolean isMoon() {
        return mode.getInput() == 1.0D;
    }

    @Override
    public ArrayList<Setting> getSettings() {
        return isMoon() ? moonSettings : onyxSettings;
    }

    @Override
    public ArrayList<Setting> persistedSettings() {
        return settings;
    }

    public String profileSettingKey(Setting setting) {
        return onyxSettings.contains(setting) ? setting.getName() : "Moon." + setting.getName();
    }

    public void resetProfileMode() {
        mode.setValue(mode.defaultValue);
    }

    // ------------------------------------------------------------------ //
    // Settings
    // ------------------------------------------------------------------ //

    private SliderSetting slider(String name, double value, double min, double max, double step, String suffix) {
        SliderSetting setting = new SliderSetting(name, "", suffix, value, min, max, step, null, null);
        registerSetting(setting);
        return setting;
    }

    private SliderSetting mode(String name, int value, String... options) {
        SliderSetting setting = new SliderSetting(name, "", "", value, 0, options.length - 1, 1, options, null);
        registerSetting(setting);
        return setting;
    }

    private ButtonSetting flag(String name, boolean value) {
        ButtonSetting setting = new ButtonSetting(name, value);
        registerSetting(setting);
        return setting;
    }

    private ButtonSetting button(String name) {
        ButtonSetting setting = new ButtonSetting(name);
        registerSetting(setting);
        return setting;
    }

    private ColorSetting colorSetting(ColorSetting setting) {
        registerSetting(setting);
        return setting;
    }

    @Override
    public void link() {
        registerRenderer();
    }

    /**
     * Registered once and never unregistered: the list has to keep drawing (and fading out) after
     * the module is disabled, exactly like the other ported HUD elements.
     */
    private static void registerRenderer() {
        if (listener != null) {
            return;
        }
        listener = new Object() {
            @SubscribeEvent
            public void onRenderTick(TickEvent.RenderTickEvent event) {
                if (event.phase != TickEvent.Phase.END || instance == null) {
                    return;
                }
                if (!Overlay.canRender()) {
                    return;
                }
                ClickGuiModule.sync();
                xyz.daikirai.gui.onyx.hud.HudViewMotion.render(() -> HUD.render(instance, false));
            }
        };
        MinecraftForge.EVENT_BUS.register(listener);
    }

    @Override
    public void guiButtonToggled(ButtonSetting setting) {
        if (setting == editPosition || setting == moon.editPosition) {
            mc.displayGuiScreen(new ArrayListPositionEditor());
        } else if (setting instanceof ColorSetting) {
            mc.displayGuiScreen(new ColorEditor(mc.currentScreen, (ColorSetting) setting));
        }
    }

    @Override
    public void onEnable() {
        HUD.reset();
    }

    @Override
    public void onDisable() {
        // No reset here: the list has to keep its rows while it fades out.
    }

    public static ArrayListHud hud() {
        return HUD;
    }

    /**
     * Draws the list once from inside a screen (see {@code HudPass}): the ClickGUI and the music
     * window morph out of the island with the HUD still on screen instead of cutting it on frame 1.
     */
    public static void renderHud() {
        if (instance != null) {
            HUD.render(instance, false);
        }
    }

    // ------------------------------------------------------------------ //
    // Accessors used by the renderer
    // ------------------------------------------------------------------ //

    public int style() {
        return (int) style.getInput();
    }

    /** 0 = slide, 1 = fade, 2 = slide + fade, 3 = scale. */
    public int animation() {
        return (int) animation.getInput();
    }

    /** 0 = longest first, 1 = shortest first, 2 = A-Z. */
    public int sortMode() {
        return (int) sort.getInput();
    }

    /** 0 = accent, 1 = static, 2 = fade, 3 = gradient, 4 = rainbow, 5 = category. */
    public int colors() {
        return (int) colors.getInput();
    }

    public ColorSetting color() {
        return color;
    }

    public ColorSetting firstColor() {
        return firstColor;
    }

    public ColorSetting secondColor() {
        return secondColor;
    }

    public float colorSpeed() {
        return (float) colorSpeed.getInput();
    }

    public float colorSpread() {
        return (float) colorSpread.getInput();
    }

    public boolean suffix() {
        return suffix.isToggled();
    }

    public boolean lowercase() {
        return lowercase.isToggled();
    }

    public boolean background() {
        return background.isToggled();
    }

    /** 0 = one card behind the whole list, 1 = one block per row (hugs each row's text). */
    public int backgroundStyle() {
        return (int) backgroundStyle.getInput();
    }

    public boolean blur() {
        return blur.isToggled();
    }

    public boolean dispersionBlur() {
        return dispersionBlur.isToggled();
    }

    public float dispersionStrength() {
        return (float) dispersionStrength.getInput() / 100.0F;
    }

    public boolean textShadow() {
        return textShadow.isToggled();
    }

    public boolean outline() {
        return outline.isToggled();
    }

    public float scale() {
        return (float) (isMoon() ? moon.scale : scale).getInput();
    }

    public void setScale(float value) {
        (isMoon() ? moon.scale : scale).setValue(value);
    }

    public float rowSpacing() {
        return (float) (isMoon() ? moon.rowSpacing : rowSpacing).getInput();
    }

    public float animationSpeed() {
        return (float) (isMoon() ? moon.animationSpeed : animationSpeed).getInput();
    }

    public float positionX() {
        return (float) (isMoon() ? moon.positionX : positionX).getInput();
    }

    public float positionY() {
        return (float) (isMoon() ? moon.positionY : positionY).getInput();
    }

    public void setPosition(float percentX, float percentY) {
        (isMoon() ? moon.positionX : positionX).setValue(percentX);
        (isMoon() ? moon.positionY : positionY).setValue(percentY);
    }

    /**
     * Whether the list shows this module: the category toggles from Onyx's multi-select, minus the
     * entry itself, hidden modules, profiles and the GUI/HUD containers (those are windows, not
     * features).
     */
    public boolean includes(Module module) {
        if (module == this || module == ModuleManager.hud || module == ModuleManager.gui
                || module == ModuleManager.commandLine) {
            return false;
        }
        if (module.isHidden() || module.isProfile() || module.isScript()) {
            return false;
        }
        boolean moonMode = isMoon();
        switch (module.moduleCategory()) {
            case combat:
                return (moonMode ? moon.showCombat : showCombat).isToggled();
            case movement:
                return (moonMode ? moon.showMovement : showMovement).isToggled();
            case player:
                return (moonMode ? moon.showPlayer : showPlayer).isToggled();
            case render:
                return (moonMode ? moon.showRender : showRender).isToggled();
            default:
                return (moonMode ? moon.showOther : showOther).isToggled();
        }
    }
}
