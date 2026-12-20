package xyz.daikirai.module.render;

import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.render.HazeRenderer;

public final class HazeFilterModule extends VisualModule {
   public final SliderSetting intensity = this.slider("Intensity", 0.9, 0.0, 1.0, 0.05, "");
   public final SliderSetting dispersion = this.slider("Dispersion", 0.85, 0.0, 1.0, 0.05, "");
   public final SliderSetting overexposure = this.slider("Overexposure", 0.85, 0.0, 1.0, 0.05, "");
   public final SliderSetting softness = this.slider("Softness", 0.85, 0.0, 1.0, 0.05, "");
   public final SliderSetting exitFlash = this.slider("Exit flash", 0.9, 0.0, 1.0, 0.05, "");
   public final ButtonSetting adaptive = this.toggle("Terrain adaptive", true);
   private final HazeRenderer renderer = new HazeRenderer();

   public HazeFilterModule(int key) {
      super("Haze Filter", key);
   }

   @Override
   public void onEnable() {
      this.renderer.reset();
   }

   @Override
   public void onDisable() {
      this.renderer.dispose();
   }

   @SubscribeEvent(priority = EventPriority.LOW)
   public void render(RenderWorldLastEvent event) {
      if (mc.field_71441_e != null && mc.field_71439_g != null) {
         this.renderer.render(this, event.partialTicks);
      }
   }
}
