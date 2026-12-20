package xyz.daikirai.via.modern;

import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;

public final class ViaModernArmorModels {
   private static final String SOURCE_ID = "VB|Protocol1_16To1_15_2|id";
   private static final String OUTER_TEXTURE = "minecraft:textures/models/armor/netherite_layer_1.png";
   private static final String LEGGINGS_TEXTURE = "minecraft:textures/models/armor/netherite_layer_2.png";

   private ViaModernArmorModels() {
   }

   public static String texturePath(ItemStack stack, int layer, String type, String ordinary) {
      if (stack != null && stack.field_77994_a > 0 && type == null) {
         NBTTagCompound tag = stack.func_77978_p();
         if (tag != null && tag.func_150297_b("VB|Protocol1_16To1_15_2|id", 3)) {
            int sourceId = tag.func_74762_e("VB|Protocol1_16To1_15_2|id");
            Item proxy;
            switch (sourceId) {
               case 642:
                  proxy = Items.field_151161_ac;
                  break;
               case 643:
                  proxy = Items.field_151163_ad;
                  break;
               case 644:
                  proxy = Items.field_151173_ae;
                  break;
               case 645:
                  proxy = Items.field_151175_af;
                  break;
               default:
                  return ordinary;
            }

            int expectedLayer = sourceId == 644 ? 2 : 1;
            if (stack.func_77973_b() == proxy && layer == expectedLayer) {
               return expectedLayer == 2 ? "minecraft:textures/models/armor/netherite_layer_2.png" : "minecraft:textures/models/armor/netherite_layer_1.png";
            } else {
               return ordinary;
            }
         } else {
            return ordinary;
         }
      } else {
         return ordinary;
      }
   }
}
