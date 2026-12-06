package xyz.daikirai.module.render;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import xyz.daikirai.client.Overlay;
import xyz.daikirai.gui.HealthHeartsPositionEditor;
import xyz.daikirai.gui.onyx.hud.HealthHearts;
import xyz.daikirai.gui.onyx.hud.HudViewMotion;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.ClickGuiModule;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.ColorSetting;
import xyz.daikirai.module.setting.Setting;
import xyz.daikirai.module.setting.SliderSetting;

/**
 * A second health readout, drawn wherever the player puts it (dead centre by default).
 *
 * <p>The hearts are redrawn instead of copied: in {@code Material} style each heart is the same
 * silhouette filled with one Material colour role, so the whole row shares the client accent (or a
 * colour picked in the palette) instead of vanilla's red. {@code Vanilla} style keeps the original
 * {@code textures/gui/icons.png} sprites for players who want the familiar hearts at a second
 * position. Both styles share the same scale, position and absorption options.</p>
 */
public final class HealthHeartsModule extends Module {

    public static HealthHeartsModule instance;

    private static final HealthHearts HUD = new HealthHearts();
    private static Object listener;

    public static ButtonSetting editPosition;
    private static SliderSetting style;
    private static SliderSetting scale;
    private static SliderSetting positionX;
    private static SliderSetting positionY;
    private static ButtonSetting absorption;
    private static ButtonSetting backdrop;
    private static ButtonSetting frostedGlass;
    private static ButtonSetting lowHealthPulse;
    private static ColorSetting heartColor;

    public HealthHeartsModule(int key) {
        super("Health Hearts", Category.render, key);
        instance = this;
    }

    @Override
    public void link() {
        style = slider("Style");
        heartColor = (ColorSetting) ModuleManager.setting(this, "Heart color");
        scale = slider("Scale");
        positionX = slider("Position X");
        positionY = slider("Position Y");
        absorption = button("Absorption");
        backdrop = button("Backdrop");
        frostedGlass = button("Frosted glass");
        lowHealthPulse = button("Low health pulse");
        editPosition = button("Edit position");
        registerRenderer();
    }

    private static ButtonSetting button(String name) {
        Setting setting = ModuleManager.setting(instance, name);
        return setting instanceof ButtonSetting ? (ButtonSetting) setting : null;
    }

    private static SliderSetting slider(String name) {
        Setting setting = ModuleManager.setting(instance, name);
        return setting instanceof SliderSetting ? (SliderSetting) setting : null;
    }

    /**
     * Registered once and never unregistered: the row has to keep drawing (and fading out) after
     * the module is disabled, exactly like the other ported HUD cards.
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
                HudViewMotion.render(() -> HUD.render(instance, false));
            }
        };
        MinecraftForge.EVENT_BUS.register(listener);
    }

    @Override
    public void guiButtonToggled(ButtonSetting button) {
        if (button == editPosition) {
            mc.displayGuiScreen(new HealthHeartsPositionEditor());
            return;
        }
        super.guiButtonToggled(button);
    }

    @Override
    public void onEnable() {
        HUD.reset();
    }

    public static HealthHearts hud() {
        return HUD;
    }

    /** Draws the row once from inside a screen (see {@code HudPass}). */
    public static void renderHud() {
        if (instance != null) {
            HUD.render(instance, false);
        }
    }

    public ColorSetting heartColor() {
        return heartColor;
    }

    /** {@code true} when the original {@code icons.png} hearts are drawn instead of the masks. */
    public boolean vanillaHearts() {
        return style != null && style.getInput() >= 0.5D;
    }

    public float scale() {
        return scale == null ? 1.0F : (float) scale.getInput();
    }

    public float positionX() {
        return positionX == null ? 50.0F : (float) positionX.getInput();
    }

    public float positionY() {
        return positionY == null ? 50.0F : (float) positionY.getInput();
    }

    public void setPosition(float percentX, float percentY) {
        if (positionX != null) {
            positionX.setValue(percentX);
        }
        if (positionY != null) {
            positionY.setValue(percentY);
        }
    }

    /** Used by the position editor's scroll wheel. */
    public void setScale(float value) {
        if (scale != null) {
            scale.setValue(value);
        }
    }

    public boolean showAbsorption() {
        return absorption == null || absorption.isToggled();
    }

    public boolean backdrop() {
        return backdrop != null && backdrop.isToggled();
    }

    public boolean frosted() {
        return frostedGlass == null || frostedGlass.isToggled();
    }

    public boolean lowHealthPulse() {
        return lowHealthPulse == null || lowHealthPulse.isToggled();
    }
}
