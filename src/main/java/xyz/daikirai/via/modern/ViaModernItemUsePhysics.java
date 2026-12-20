package xyz.daikirai.via.modern;

import net.minecraft.init.Items;
import net.minecraft.item.EnumAction;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;

public final class ViaModernItemUsePhysics {
   private static final String SHIELD_ID = "VR|Protocol1_9To1_8|id";
   private static final String CROSSBOW_ID = "VB|Protocol1_14To1_13_2|id";
   private static final String SPYGLASS_ID = "VB|Protocol1_17To1_16_4|id";
   private static final String TOTEM_ID = "VB|Protocol1_11To1_10|id";
   private static final String SPEAR_ID = "VB|Protocol1_21_11To1_21_9|id";
   private static final String USE_EFFECTS = "VB|Protocol1_21_11To1_21_9|backup";

   private ViaModernItemUsePhysics() {
   }

   public static boolean isShield(ItemStack stack) {
      return originalId(stack, "VR|Protocol1_9To1_8|id", 442);
   }

   public static boolean isCrossbow(ItemStack stack) {
      return originalId(stack, "VB|Protocol1_14To1_13_2|id", 856);
   }

   public static boolean isSpyglass(ItemStack stack) {
      return stack != null && stack.field_77994_a > 0 && stack.func_77973_b() == Items.field_151055_y && originalId(stack, "VB|Protocol1_17To1_16_4|id", 799);
   }

   public static boolean isPassiveTotem(ItemStack stack) {
      return stack != null && stack.field_77994_a > 0 && stack.func_77973_b() == Items.field_151136_bY && originalId(stack, "VB|Protocol1_11To1_10|id", 449);
   }

   public static boolean isSpear(ItemStack stack) {
      if (stack != null && stack.field_77994_a > 0) {
         NBTTagCompound tag = stack.func_77978_p();
         if (tag != null && tag.func_150297_b("VB|Protocol1_21_11To1_21_9|id", 3)) {
            switch (tag.func_74762_e("VB|Protocol1_21_11To1_21_9|id")) {
               case 1296:
                  return stack.func_77973_b() == Items.field_151041_m;
               case 1297:
                  return stack.func_77973_b() == Items.field_151052_q;
               case 1298:
               case 1299:
                  return stack.func_77973_b() == Items.field_151040_l;
               case 1300:
                  return stack.func_77973_b() == Items.field_151010_B;
               case 1301:
               case 1302:
                  return stack.func_77973_b() == Items.field_151048_u;
               default:
                  return false;
            }
         } else {
            return false;
         }
      } else {
         return false;
      }
   }

   public static int continuousUseDuration(ItemStack stack) {
      if (isSpyglass(stack)) {
         return 1200;
      } else {
         return !isShield(stack) && !isSpear(stack) && !isCrossbow(stack) ? (stack == null ? 0 : Math.max(1, stack.func_77988_m())) : 72000;
      }
   }

   private static boolean originalId(ItemStack stack, String key, int id) {
      NBTTagCompound tag = stack == null ? null : stack.func_77978_p();
      return tag != null && tag.func_150297_b(key, 3) && tag.func_74762_e(key) == id;
   }

   public static boolean sameSourceItem(ItemStack first, ItemStack second) {
      return first != null && second != null && first.field_77994_a > 0 && second.field_77994_a > 0 && first.func_77973_b() == second.func_77973_b()
         ? sameOriginalIds(first.func_77978_p(), second.func_77978_p()) && sameOriginalIds(second.func_77978_p(), first.func_77978_p())
         : false;
   }

   private static boolean sameOriginalIds(NBTTagCompound first, NBTTagCompound second) {
      if (first == null) {
         return true;
      }

      for (String key : first.func_150296_c()) {
         if ((key.startsWith("VB|") || key.startsWith("VR|"))
            && key.endsWith("|id")
            && (second == null || !first.func_74781_a(key).equals(second.func_74781_a(key)))) {
            return false;
         }
      }

      return true;
   }

   public static boolean hasTranslatedIdentity(ItemStack stack) {
      NBTTagCompound tag = stack == null ? null : stack.func_77978_p();
      if (tag == null) {
         return false;
      }

      for (String key : tag.func_150296_c()) {
         if ((key.startsWith("VB|") || key.startsWith("VR|")) && key.endsWith("|id")) {
            return true;
         }

         if ((key.startsWith("VB|") || key.startsWith("VV|")) && key.endsWith("|backup") && tag.func_150297_b(key, 10)) {
            NBTTagCompound backup = tag.func_74775_l(key);
            if (backup.func_74764_b("use_effects")
               || backup.func_74764_b("consumable")
               || backup.func_74764_b("blocks_attacks")
               || backup.func_74764_b("use_remainder")) {
               return true;
            }
         }
      }

      return false;
   }

   public static boolean isChargedCrossbow(ItemStack stack) {
      if (!isCrossbow(stack)) {
         return false;
      }

      NBTTagCompound tag = stack.func_77978_p();
      return tag.func_74767_n("Charged") || tag.func_150297_b("ChargedProjectiles", 9) && tag.func_150295_c("ChargedProjectiles", 10).func_74745_c() != 0;
   }

   public static boolean awaitsServerCompletion(ItemStack stack) {
      if (stack == null) {
         return false;
      }

      EnumAction action = stack.func_77975_n();
      return action == EnumAction.EAT || action == EnumAction.DRINK;
   }

   public static boolean isHeldProjectile(ItemStack stack, boolean crossbow) {
      return stack != null
         && stack.field_77994_a > 0
         && (stack.func_77973_b() == Items.field_151032_g || crossbow && stack.func_77973_b() == Items.field_151152_bP);
   }

   public static float speedMultiplier(ItemStack stack) {
      NBTTagCompound effects = useEffects(stack);
      if (effects == null) {
         return isSpear(stack) ? 1.0F : 0.2F;
      }

      if (!effects.func_150297_b("speed_multiplier", 99)) {
         return 0.2F;
      }

      float value = effects.func_74760_g("speed_multiplier");
      return !Float.isNaN(value) && !Float.isInfinite(value) && value >= 0.0F && value <= 1.0F ? value : 0.2F;
   }

   public static boolean canSprint(ItemStack stack) {
      NBTTagCompound effects = useEffects(stack);
      return effects == null ? isSpear(stack) : effects.func_74767_n("can_sprint");
   }

   private static NBTTagCompound useEffects(ItemStack stack) {
      NBTTagCompound tag = stack == null ? null : stack.func_77978_p();
      if (tag != null && tag.func_150297_b("VB|Protocol1_21_11To1_21_9|backup", 10)) {
         NBTTagCompound backup = tag.func_74775_l("VB|Protocol1_21_11To1_21_9|backup");
         return backup.func_150297_b("use_effects", 10) ? backup.func_74775_l("use_effects") : null;
      } else {
         return null;
      }
   }
}
