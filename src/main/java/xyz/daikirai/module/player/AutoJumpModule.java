package xyz.daikirai.module.player;

import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.KeyBinding;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.setting.ButtonSetting;

public class AutoJumpModule extends Module {
   public static ButtonSetting stopWhileSneaking;
   private boolean jumping;

   public AutoJumpModule(int key) {
      super("AutoJump", Category.player, key);
   }

   @Override
   public void link() {
      stopWhileSneaking = (ButtonSetting)ModuleManager.setting(this, "Stop while sneaking");
   }

   @Override
   public void onUpdate() {
      Minecraft mc = Minecraft.func_71410_x();
      if (mc.field_71439_g.field_70122_E && (!stopWhileSneaking.enabled || !mc.field_71439_g.func_70093_af())) {
         if (mc.field_71441_e
            .func_72945_a(
               mc.field_71439_g,
               mc.field_71439_g.func_174813_aQ().func_72317_d(mc.field_71439_g.field_70159_w / 3.0, -1.0, mc.field_71439_g.field_70179_y / 3.0)
            )
            .isEmpty()) {
            this.jumping = true;
            this.setJump(true);
         } else if (this.jumping) {
            this.jumping = false;
            this.setJump(false);
         }
      } else if (this.jumping) {
         this.jumping = false;
         this.setJump(false);
      }
   }

   @Override
   public void onDisable() {
      this.jumping = false;
      this.setJump(false);
   }

   private void setJump(boolean down) {
      Minecraft mc = Minecraft.func_71410_x();
      KeyBinding.func_74510_a(mc.field_71474_y.field_74314_A.func_151463_i(), down);
   }
}
