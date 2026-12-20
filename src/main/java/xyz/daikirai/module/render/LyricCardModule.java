package xyz.daikirai.module.render;

import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent.Phase;
import net.minecraftforge.fml.common.gameevent.TickEvent.RenderTickEvent;
import xyz.daikirai.client.Overlay;
import xyz.daikirai.gui.onyx.hud.HudViewMotion;
import xyz.daikirai.module.ClickGuiModule;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.music.LyricCardHud;

public final class LyricCardModule extends VisualModule {
   public static final String NAME = "Lyric Card";
   public static LyricCardModule instance;
   public final SliderSetting scale = this.slider("HUD scale", 100.0, 60.0, 160.0, 5.0, "%");
   public final SliderSetting opacity = this.slider("Background opacity", 88.0, 0.0, 100.0, 1.0, "%");
   public final SliderSetting positionX = this.slider("Position X", 50.0, 0.0, 100.0, 1.0, "%");
   public final SliderSetting positionY = this.slider("Position Y", 0.0, 0.0, 100.0, 1.0, "%");
   private final LyricCardHud hud = new LyricCardHud();

   public LyricCardModule(int key) {
      super("Lyric Card", key);
      instance = this;
   }

   @Override
   public void onDisable() {
      this.hud.reset();
   }

   @SubscribeEvent
   public void onRenderTick(RenderTickEvent event) {
      if (event.phase == Phase.END && Overlay.canRender()) {
         ClickGuiModule.sync();
         HudViewMotion.render(this::draw);
      }
   }

   public static void renderHud() {
      if (instance != null && instance.isEnabled()) {
         instance.draw();
      }
   }

   private void draw() {
      if (!mc.field_71474_y.field_74319_N && !mc.field_71474_y.field_74330_P) {
         this.hud.render(this);
      }
   }
}
