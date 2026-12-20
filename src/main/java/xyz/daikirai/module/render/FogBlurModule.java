package xyz.daikirai.module.render;

import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.render.FogBlurRenderer;
import xyz.daikirai.util.Zoom;

public final class FogBlurModule extends VisualModule {
   public final SliderSetting distance = this.slider("Distance", 24.0, 4.0, 256.0, 1.0, " m");
   public final SliderSetting fade = this.slider("Fade", 48.0, 4.0, 256.0, 1.0, " m");
   public final ButtonSetting clientColor = this.toggle("Client Color", true);
   public final SliderSetting tint = this.slider("Tint", 0.5, 0.05, 0.95, 0.05, "");
   public final ButtonSetting disableOnZoom = this.toggle("Disable on zoom", true);
   private final FogBlurRenderer renderer = new FogBlurRenderer();

   public FogBlurModule(int key) {
      super("Fog Blur", key);
   }

   @Override
   public void onEnable() {
      this.renderer.reset();
   }

   @Override
   public void onDisable() {
      this.renderer.dispose();
   }

   @SubscribeEvent(priority = EventPriority.HIGHEST)
   public void render(RenderWorldLastEvent event) {
      if (mc.field_71441_e != null && mc.field_71439_g != null && (!this.disableOnZoom.isToggled() || !Zoom.isZooming())) {
         this.renderer.render(this, event.partialTicks);
      }
   }
}
