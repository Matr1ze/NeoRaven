package xyz.daikirai.via.modern;

import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.InventoryBasic;
import net.minecraft.inventory.Slot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemHoe;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
import net.minecraft.item.ItemTool;

public final class ViaSmithingContainer extends Container {
   private final InventoryBasic inputs = new InventoryBasic("smithing", false, 3);
   private final InventoryBasic result = new InventoryBasic("result", false, 1);

   public ViaSmithingContainer(InventoryPlayer inventory) {
      for (int i = 0; i < 3; i++) {
         this.func_75146_a(new Slot(this.inputs, i, 26 + i * 36, 35));
      }

      this.func_75146_a(new Slot(this.result, 0, 144, 35) {
         public boolean func_75214_a(ItemStack stack) {
            return false;
         }
      });

      for (int row = 0; row < 3; row++) {
         for (int column = 0; column < 9; column++) {
            this.func_75146_a(new Slot(inventory, column + row * 9 + 9, 8 + column * 18, 84 + row * 18));
         }
      }

      for (int column = 0; column < 9; column++) {
         this.func_75146_a(new Slot(inventory, column, 8 + column * 18, 142));
      }
   }

   public boolean func_75145_c(EntityPlayer player) {
      return true;
   }

   public boolean func_94530_a(ItemStack stack, Slot slot) {
      return slot.field_75224_c != this.result && super.func_94530_a(stack, slot);
   }

   public ItemStack func_82846_b(EntityPlayer player, int index) {
      if (index >= 0 && index < this.field_75151_b.size()) {
         Slot slot = this.func_75139_a(index);
         if (!slot.func_75216_d()) {
            return null;
         }

         ItemStack stack = slot.func_75211_c();
         ItemStack before = stack.func_77946_l();
         if (index < 4) {
            if (!this.func_75135_a(stack, 4, 40, true)) {
               return null;
            }
         } else {
            int destination = inputSlot(stack);
            if (!this.func_75135_a(stack, destination, destination + 1, false)) {
               if (index < 31) {
                  if (!this.func_75135_a(stack, 31, 40, false)) {
                     return null;
                  }
               } else if (!this.func_75135_a(stack, 4, 31, false)) {
                  return null;
               }
            }
         }

         if (stack.field_77994_a == 0) {
            slot.func_75215_d(null);
         } else {
            slot.func_75218_e();
         }

         if (stack.field_77994_a == before.field_77994_a) {
            return null;
         }

         slot.func_82870_a(player, stack);
         return before;
      } else {
         return null;
      }
   }

   static int inputSlot(ItemStack stack) {
      ModelResourceLocation model = ViaModernItemModels.modelLocation(stack);
      if (model != null && model.func_110623_a().endsWith("_smithing_template")) {
         return 0;
      }

      Item item = stack.func_77973_b();
      return !(item instanceof ItemArmor) && !(item instanceof ItemSword) && !(item instanceof ItemTool) && !(item instanceof ItemHoe) ? 2 : 1;
   }
}
