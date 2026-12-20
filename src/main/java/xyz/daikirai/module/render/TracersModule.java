package xyz.daikirai.module.render;

import java.awt.Color;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import xyz.daikirai.client.BotCheck;
import xyz.daikirai.client.Chat;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.util.Render3D;
import xyz.daikirai.util.RenderUtils;

public class TracersModule extends Module {
   public static SliderSetting lineWidth;
   public static SliderSetting red;
   public static SliderSetting green;
   public static SliderSetting blue;
   public static ButtonSetting showInvis;
   public static ButtonSetting rainbow;
   private int color = 0;
   private boolean viewBobbing;

   public TracersModule(int key) {
      super("Tracers", Category.render, key);
   }

   @Override
   public void link() {
      showInvis = (ButtonSetting)ModuleManager.setting(this, "Show invis");
      lineWidth = (SliderSetting)ModuleManager.setting(this, "Line width");
      red = (SliderSetting)ModuleManager.setting(this, "Red");
      green = (SliderSetting)ModuleManager.setting(this, "Green");
      blue = (SliderSetting)ModuleManager.setting(this, "Blue");
      rainbow = (ButtonSetting)ModuleManager.setting(this, "Rainbow");
   }

   @SubscribeEvent
   public void onRenderWorld(RenderWorldLastEvent e) {
      if (Chat.inWorld()) {
         int n = rainbow.isToggled() ? RenderUtils.rainbow(2L, 0L) : this.color;
         float f = (float)lineWidth.getInput();

         for (EntityPlayer p : mc.field_71441_e.field_73010_i) {
            if (p != mc.field_71439_g && p.field_70725_aQ == 0 && (showInvis.isToggled() || !p.func_82150_aj()) && !BotCheck.isBot(p)) {
               Render3D.tracer(p, f, n, e.partialTicks);
            }
         }
      }
   }

   @Override
   public void onEnable() {
      this.viewBobbing = mc.field_71474_y.field_74336_f;
      if (this.viewBobbing) {
         mc.field_71474_y.field_74336_f = false;
      }
   }

   @Override
   public void onUpdate() {
      if (mc.field_71474_y.field_74336_f) {
         mc.field_71474_y.field_74336_f = false;
      }
   }

   @Override
   public void onDisable() {
      mc.field_71474_y.field_74336_f = this.viewBobbing;
   }

   @Override
   public void guiUpdate() {
      this.color = new Color((int)red.getInput(), (int)green.getInput(), (int)blue.getInput()).getRGB();
   }
}
