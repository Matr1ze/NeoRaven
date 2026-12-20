package xyz.daikirai.module.render;

import net.minecraft.client.gui.GuiChat;
import xyz.daikirai.client.BlockRateTracker;
import xyz.daikirai.gui.onyx.hud.BlockRateHud;
import xyz.daikirai.module.setting.SliderSetting;

public final class BlockRateModule extends VisualModule {
   public static final String NAME = "Block Rate";
   private static BlockRateModule instance;
   private final SliderSetting style = this.mode("Style", 0, "M3 Expressive", "Mini");
   private final SliderSetting scale = this.slider("Scale", 1.0, 0.5, 2.0, 0.05, "x");
   private final SliderSetting positionX = this.slider("Position X", 0.0, 0.0, 100.0, 0.01, "%");
   private final SliderSetting positionY = this.slider("Position Y", 28.0, 0.0, 100.0, 0.01, "%");
   private final BlockRateHud hud = new BlockRateHud();

   public BlockRateModule(int key) {
      super("Block Rate", key);
      instance = this;
   }

   public static void renderHud() {
      if (instance != null && instance.isEnabled()) {
         instance.draw();
      }
   }

   private void draw() {
      if (mc.field_71439_g != null && !mc.field_71474_y.field_74319_N && !mc.field_71474_y.field_74330_P) {
         if (mc.field_71462_r instanceof GuiChat || BlockRateTracker.holdsSword(mc.field_71439_g)) {
            this.hud.draw(mc, BlockRateTracker.fraction(mc.field_71439_g), this.style.getInput() == 1.0, this.scale, this.positionX, this.positionY);
         }
      }
   }
}
