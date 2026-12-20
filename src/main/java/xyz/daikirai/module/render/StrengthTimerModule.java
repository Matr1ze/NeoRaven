package xyz.daikirai.module.render;

import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import xyz.daikirai.gui.onyx.material.Material;
import xyz.daikirai.gui.onyx.material.Theme;
import xyz.daikirai.gui.onyx.render.Blur;
import xyz.daikirai.gui.onyx.render.HudTransition;
import xyz.daikirai.gui.onyx.render.M3WavyProgress;
import xyz.daikirai.gui.onyx.render.Shader;
import xyz.daikirai.gui.onyx.render.Typeface;
import xyz.daikirai.gui.onyx.render.UI;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.ClickGuiModule;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.SliderSetting;

public final class StrengthTimerModule extends Module {
   public static StrengthTimerModule instance;
   private final M3WavyProgress indicator = new M3WavyProgress();
   private final UI ui = new UI();
   private SliderSetting size;
   private SliderSetting thickness;
   private ButtonSetting showTime;
   private ButtonSetting followTheme;
   private Object world;
   private int totalTicks;
   private int remainingTicks;
   private int amplifier = -1;
   private final HudTransition transition = new HudTransition();

   public StrengthTimerModule(int key) {
      super("Strength Timer", Category.render, key);
      instance = this;
   }

   @Override
   public void link() {
      this.size = (SliderSetting)ModuleManager.setting(this, "Size");
      this.thickness = (SliderSetting)ModuleManager.setting(this, "Thickness");
      this.showTime = (ButtonSetting)ModuleManager.setting(this, "Show time");
      this.followTheme = (ButtonSetting)ModuleManager.setting(this, "Follow theme");
   }

   @Override
   public void onEnable() {
      this.reset();
   }

   private void reset() {
      this.indicator.close();
      this.totalTicks = this.remainingTicks = 0;
      this.amplifier = -1;
      this.world = null;
   }

   private void sample() {
      if (this.world != mc.field_71441_e) {
         this.reset();
         this.world = mc.field_71441_e;
      }

      PotionEffect effect = mc.field_71439_g == null ? null : mc.field_71439_g.func_70660_b(Potion.field_76420_g);
      if (effect != null && effect.func_76459_b() > 0 && mc.field_71441_e != null) {
         int ticks = effect.func_76459_b();
         int level = effect.func_76458_c();
         if (this.totalTicks != 0 && level == this.amplifier) {
            int refreshThreshold = Math.max(40, this.totalTicks / 10);
            if ((long)ticks - this.remainingTicks >= refreshThreshold) {
               this.totalTicks = ticks;
            } else {
               this.totalTicks = Math.max(this.totalTicks, ticks);
            }
         } else {
            this.totalTicks = ticks;
            this.indicator.setProgress(1.0F, false);
         }

         this.remainingTicks = ticks;
         this.amplifier = level;
      } else {
         if (this.remainingTicks > 0) {
            this.reset();
            this.world = mc.field_71441_e;
         }
      }
   }

   public static void renderHud(float partialTicks) {
      if (instance != null) {
         boolean enabled = instance.isEnabled();
         if (enabled) {
            instance.sample();
         }

         instance.transition.render(enabled, () -> instance.draw(partialTicks));
         if (!enabled && instance.transition.reveal() <= 0.0F && instance.world != null) {
            instance.reset();
         }
      }
   }

   private void draw(float partialTicks) {
      if (this.remainingTicks > 0 && this.totalTicks > 0) {
         ClickGuiModule.sync();
         ScaledResolution resolution = new ScaledResolution(mc);
         float side = Math.max(16.0F, Math.min((float)this.size.getInput(), Math.min(resolution.func_78326_a(), resolution.func_78328_b()) - 16));
         float cx = resolution.func_78326_a() / 2.0F;
         float cy = resolution.func_78328_b() / 2.0F;
         float ticks = Math.max(0.0F, this.remainingTicks - Material.clamp(partialTicks, 0.0F, 1.0F));
         this.indicator.setProgress(ticks / Math.max(1, this.totalTicks));
         this.indicator.setThickness((float)this.thickness.getInput());
         GlStateManager.func_179094_E();
         mc.field_71460_t.func_78478_c();
         if (Theme.hudDispersion() && this.showTime.isToggled()) {
            Blur.prepare();
         }

         this.ui.begin();

         try {
            this.indicator
               .setColors(
                  Material.withAlpha(this.followTheme.isToggled() ? Theme.scheme().primary : -10006364, this.ui.alpha()),
                  Material.withAlpha(this.followTheme.isToggled() ? Theme.scheme().secondaryContainer : -1515784, this.ui.alpha())
               );
            Shader.unbind();
            if (!this.showTime.isToggled()) {
               this.ui.softHudBackdrop(cx - side / 2.0F, cy - side / 2.0F, side, side, side / 2.0F, -603452396);
            }

            this.indicator.draw(cx - side / 2.0F, cy - side / 2.0F, side, resolution.func_78325_e());
            if (this.showTime.isToggled()) {
               int seconds = this.remainingTicks / 20 + (this.remainingTicks % 20 == 0 ? 0 : 1);
               String text = seconds / 60 + ":" + (seconds % 60 < 10 ? "0" : "") + seconds % 60;
               this.ui.push();
               this.ui.translate(cx, cy);
               this.ui.scale(Math.min(1.0F, side / 64.0F), 0.0F, 0.0F);
               float textWidth = Typeface.BODY_MEDIUM.width(text);
               if (!this.ui.hudDispersion(-textWidth / 2.0F - 4.0F, -8.0F, textWidth + 8.0F, 16.0F, 6.0F, -267908076)) {
                  this.ui.rounded(-textWidth / 2.0F - 4.0F, -8.0F, textWidth + 8.0F, 16.0F, 6.0F, -267908076);
               }

               this.ui.text(Typeface.BODY_MEDIUM, text, 0.0F, 0.0F, -1, 1);
               this.ui.pop();
            }
         } finally {
            this.ui.end();
            GlStateManager.func_179121_F();
         }
      }
   }
}
