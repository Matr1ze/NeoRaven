package xyz.daikirai.module.movement;

import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.util.Vec3;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.combat.KillAuraModule;
import xyz.daikirai.module.combat.ReachModule;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.SliderSetting;

public class KeepSprintModule extends Module {
   public static KeepSprintModule instance;
   public static SliderSetting slow;
   public static ButtonSetting disableWhileJumping;
   public static ButtonSetting disableSprinting;
   public static ButtonSetting onlyReduceReachHits;

   public KeepSprintModule(int key) {
      super("KeepSprint", Category.movement, key);
      instance = this;
   }

   @Override
   public void link() {
      slow = (SliderSetting)ModuleManager.setting(this, "Slow");
      disableWhileJumping = (ButtonSetting)ModuleManager.setting(this, "Disable while jumping");
      disableSprinting = (ButtonSetting)ModuleManager.setting(this, "Disable sprinting");
      onlyReduceReachHits = (ButtonSetting)ModuleManager.setting(this, "Only reduce reach hits");
   }

   @Override
   public void onAttackSlowdown(Entity entity) {
      Minecraft mc = Minecraft.func_71410_x();
      boolean vanilla = false;
      if (disableWhileJumping.enabled && !mc.field_71439_g.field_70122_E) {
         vanilla = true;
      } else if (onlyReduceReachHits.enabled && !mc.field_71439_g.field_71075_bZ.field_75098_d) {
         double d = -1.0;
         Vec3 eyes = mc.field_71439_g.func_174824_e(1.0F);
         if (ModuleManager.enabled("KillAura") != null && KillAuraModule.hasTarget()) {
            d = eyes.func_72438_d(KillAuraModule.target.entity.func_174824_e(1.0F));
         } else if (ReachModule.instance != null && ReachModule.instance.isEnabled() && mc.field_71476_x != null) {
            d = eyes.func_72438_d(mc.field_71476_x.field_72307_f);
         }

         if (d != -1.0 && d <= 3.0) {
            vanilla = true;
         }
      }

      if (vanilla) {
         mc.field_71439_g.field_70159_w *= 0.6;
         mc.field_71439_g.field_70179_y *= 0.6;
      } else {
         float f = (100.0F - (float)slow.getInput()) / 100.0F;
         mc.field_71439_g.field_70159_w *= f;
         mc.field_71439_g.field_70179_y *= f;
      }

      mc.field_71439_g.func_70031_b(!vanilla && !disableSprinting.enabled);
   }
}
