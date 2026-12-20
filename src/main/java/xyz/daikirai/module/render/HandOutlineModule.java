package xyz.daikirai.module.render;

import net.minecraft.client.renderer.ItemRenderer;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.ColorSetting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.render.HandOutlineRenderer;

public final class HandOutlineModule extends VisualModule {
   public static HandOutlineModule instance;
   public final ColorSetting primary = this.color("Color", -3105793);
   public final ColorSetting secondary = this.color("Second color", -6559745, 14.0F);
   public final SliderSetting alpha = this.slider("Opacity", 100.0, 0.0, 100.0, 5.0, "%");
   public final ButtonSetting outlineOnly = this.toggle("Outline only", false);
   public final SliderSetting outline = this.slider("Outline", 2.0, 0.0, 8.0, 0.5, " px");
   public final SliderSetting glow = this.slider("Glow", 125.0, 0.0, 200.0, 5.0, "%");
   public final SliderSetting fill = this.slider("Fill", 35.0, 0.0, 200.0, 5.0, "%");
   public final SliderSetting padding = this.slider("Padding", 16.0, 0.0, 20.0, 1.0, " px");
   public final SliderSetting smoothing = this.slider("Smoothing", 30.0, 0.0, 32.0, 0.5, " px");
   public final SliderSetting speed = this.slider("Speed", 1.0, 0.1, 5.0, 0.05, "x");
   public final ButtonSetting trail = this.toggle("Motion trail", false);
   public final SliderSetting trailFade = this.slider("Motion trail fade", 91.0, 55.0, 98.0, 1.0, "%");
   public final SliderSetting trailIntensity = this.slider("Motion trail intensity", 85.0, 10.0, 150.0, 1.0, "%");
   private final HandOutlineRenderer renderer = new HandOutlineRenderer();

   public HandOutlineModule(int key) {
      super("HandOutline", key);
      instance = this;
   }

   public void render(ItemRenderer itemRenderer, float partialTicks) {
      if (mc.field_71441_e != null && mc.field_71439_g != null && mc.field_71474_y.field_74320_O == 0) {
         this.renderer.render(itemRenderer, partialTicks, this);
      }
   }

   @Override
   public void onEnable() {
      this.renderer.reset();
   }

   @Override
   public void onDisable() {
      this.renderer.dispose();
   }
}
