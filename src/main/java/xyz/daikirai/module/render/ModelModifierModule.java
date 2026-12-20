package xyz.daikirai.module.render;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ModelBase;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import xyz.daikirai.module.setting.ButtonSetting;

public final class ModelModifierModule extends VisualModule {
   public static final String NAME = "Model Modifier";
   private static ModelModifierModule instance;
   private final ModelModifierModule.Options self = new ModelModifierModule.Options("Self");
   private final ModelModifierModule.Options others = new ModelModifierModule.Options("Others");

   public ModelModifierModule(int key) {
      super("Model Modifier", key);
      instance = this;
   }

   private static ModelModifierModule.Options options(EntityLivingBase player) {
      if (player instanceof EntityPlayer && instance != null && instance.isEnabled()) {
         return player == Minecraft.func_71410_x().field_71439_g ? instance.self : instance.others;
      } else {
         return null;
      }
   }

   public static void apply(EntityLivingBase player, ModelBase model) {
      ModelModifierModule.Options flags = options(player);
      if (flags != null) {
         model.field_78091_s = flags.baby.isToggled();
         model.field_78093_q = flags.riding.isToggled();
      }
   }

   public static boolean baby(EntityLivingBase player) {
      ModelModifierModule.Options flags = options(player);
      return flags != null && flags.baby.isToggled();
   }

   public static boolean hideArmor(EntityLivingBase player) {
      ModelModifierModule.Options flags = options(player);
      return flags != null && flags.hideArmor.isToggled();
   }

   private final class Options {
      final ButtonSetting baby;
      final ButtonSetting riding;
      final ButtonSetting hideArmor;

      Options(String group) {
         this.baby = ModelModifierModule.this.toggle(group + ": Baby", true);
         this.riding = ModelModifierModule.this.toggle(group + ": Riding", false);
         this.hideArmor = ModelModifierModule.this.toggle(group + ": Hide armor", false);
      }
   }
}
