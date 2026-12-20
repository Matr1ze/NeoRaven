package xyz.daikirai.module.render;

import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.setting.SliderSetting;

public class ExtraBobbingModule extends Module {
   public static SliderSetting offset;
   private boolean previousBobbing;

   public ExtraBobbingModule(int key) {
      super("Extra Bobbing", Category.render, key);
   }

   @Override
   public void link() {
      offset = (SliderSetting)ModuleManager.setting(this, "Offset");
   }

   @Override
   public void onUpdate() {
      if (!mc.field_71474_y.field_74336_f) {
         mc.field_71474_y.field_74336_f = true;
      }

      if (mc.field_71439_g.field_71158_b.field_78900_b != 0.0F || mc.field_71439_g.field_71158_b.field_78902_a != 0.0F) {
         mc.field_71439_g.field_71109_bG = (float)(mc.field_71439_g.field_71109_bG + offset.getInput() / 10.0);
      }
   }

   @Override
   public void onDisable() {
      mc.field_71474_y.field_74336_f = this.previousBobbing;
   }

   @Override
   public void onEnable() {
      this.previousBobbing = mc.field_71474_y.field_74336_f;
      if (!this.previousBobbing) {
         mc.field_71474_y.field_74336_f = true;
      }
   }
}
