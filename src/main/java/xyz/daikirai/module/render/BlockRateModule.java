package xyz.daikirai.module.render;

import net.minecraft.client.gui.GuiChat;
import xyz.daikirai.client.BlockRateTracker;
import xyz.daikirai.gui.onyx.hud.BlockRateHud;
import xyz.daikirai.module.setting.SliderSetting;

public final class BlockRateModule extends VisualModule {
    public static final String NAME = "Block Rate";
    private static BlockRateModule instance;

    private final SliderSetting style = mode("Style", 0, "M3 Expressive", "Mini");
    private final SliderSetting scale = slider("Scale", 1.0, 0.5, 2.0, 0.05, "x");
    private final SliderSetting positionX = slider("Position X", 0, 0, 100, 0.01, "%");
    private final SliderSetting positionY = slider("Position Y", 28, 0, 100, 0.01, "%");
    private final BlockRateHud hud = new BlockRateHud();

    public BlockRateModule(int key) {
        super(NAME, key);
        instance = this;
    }

    public static void renderHud() {
        if (instance != null && instance.isEnabled()) instance.draw();
    }

    private void draw() {
        if (mc.thePlayer == null || mc.gameSettings.hideGUI || mc.gameSettings.showDebugInfo) return;
        if (!(mc.currentScreen instanceof GuiChat) && !BlockRateTracker.holdsSword(mc.thePlayer)) return;

        hud.draw(mc, BlockRateTracker.fraction(mc.thePlayer), style.getInput() == 1, scale, positionX, positionY);
    }
}
