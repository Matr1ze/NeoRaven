package xyz.daikirai.module.combat;

import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.setting.SliderSetting;

public class ReduceModule extends Module {
   public static ReduceModule instance;
   public static SliderSetting attackReduction;
   public static SliderSetting chance;

   public ReduceModule(int key) {
      super("Reduce", Category.combat, key);
      instance = this;
   }

   @Override
   public void link() {
      attackReduction = (SliderSetting)ModuleManager.setting(this, "Attack reduction");
      chance = (SliderSetting)ModuleManager.setting(this, "Chance");
   }

   @Override
   public void onAttackSlowdown(Entity entity) {
      Minecraft mc = Minecraft.func_71410_x();
      if (chance.getInput() != 100.0 && Math.random() >= chance.getInput() / 100.0) {
         mc.field_71439_g.field_70159_w *= 0.6;
         mc.field_71439_g.field_70179_y *= 0.6;
      } else {
         double d = (100.0 - (float)attackReduction.getInput()) / 100.0;
         mc.field_71439_g.field_70159_w *= d;
         mc.field_71439_g.field_70179_y *= d;
         mc.field_71439_g.func_70031_b(false);
      }
   }
}
