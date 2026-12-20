package xyz.daikirai.module.movement;

import net.minecraft.client.Minecraft;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.setting.ButtonSetting;

public class StopMotionModule extends Module {
   public static ButtonSetting stopX;
   public static ButtonSetting stopY;
   public static ButtonSetting stopZ;

   public StopMotionModule(int key) {
      super("Stop Motion", Category.movement, key);
   }

   @Override
   public void link() {
      stopX = (ButtonSetting)ModuleManager.setting(this, "Stop X");
      stopY = (ButtonSetting)ModuleManager.setting(this, "Stop Y");
      stopZ = (ButtonSetting)ModuleManager.setting(this, "Stop Z");
   }

   @Override
   public void onEnable() {
      Minecraft mc = Minecraft.func_71410_x();
      if (stopX.enabled) {
         mc.field_71439_g.field_70159_w = 0.0;
      }

      if (stopY.enabled) {
         mc.field_71439_g.field_70181_x = 0.0;
      }

      if (stopZ.enabled) {
         mc.field_71439_g.field_70179_y = 0.0;
      }

      this.disable();
   }
}
