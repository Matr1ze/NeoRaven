package xyz.daikirai.module.render;

import net.minecraft.block.material.Material;
import net.minecraft.client.renderer.ActiveRenderInfo;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.event.world.WorldEvent.Unload;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.ColorSetting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.render.FloatingFogRenderer;

public final class FloatingFogModule extends Module {
   private final FloatingFogRenderer renderer = new FloatingFogRenderer();
   private SliderSetting density;
   private SliderSetting range;
   private SliderSetting speed;
   private ColorSetting color;
   private ButtonSetting particles;

   public FloatingFogModule(int key) {
      super("Floating Fog", Category.render, key);
   }

   @Override
   public void link() {
      this.density = (SliderSetting)ModuleManager.setting(this, "Fog density");
      this.range = (SliderSetting)ModuleManager.setting(this, "Fog range");
      this.speed = (SliderSetting)ModuleManager.setting(this, "Drift speed");
      this.color = (ColorSetting)ModuleManager.setting(this, "Color");
      this.color.setColor(this.color.customColor());
      this.particles = (ButtonSetting)ModuleManager.setting(this, "Floating particles");
   }

   @Override
   public void onEnable() {
      this.renderer.reset();
   }

   @Override
   public void onDisable() {
      this.renderer.dispose();
   }

   @SubscribeEvent
   public void unload(Unload event) {
      if (event.world.field_72995_K) {
         this.renderer.dispose();
      }
   }

   @SubscribeEvent(priority = EventPriority.HIGH)
   public void render(RenderWorldLastEvent event) {
      if (mc.field_71441_e != null && mc.field_71439_g != null && mc.func_175606_aa() != null) {
         Material material = ActiveRenderInfo.func_180786_a(mc.field_71441_e, mc.func_175606_aa(), event.partialTicks).func_149688_o();
         if (!material.func_76224_d()) {
            this.renderer
               .render(
                  event.partialTicks,
                  (float)(this.density.getInput() / 100.0),
                  (float)this.range.getInput(),
                  (float)(this.speed.getInput() / 100.0),
                  this.color.color(),
                  this.particles.isToggled()
               );
         }
      }
   }
}
