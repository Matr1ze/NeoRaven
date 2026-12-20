package xyz.daikirai.via.modern;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.ContainerPlayer;
import net.minecraft.inventory.IInventory;
import net.minecraft.inventory.InventoryBasic;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;

public final class ViaOffhandInventory extends InventoryBasic {
   public static final int SLOT = 45;
   public static final int X = 80;
   public static final int Y = 62;
   private final EntityPlayer player;

   private ViaOffhandInventory(EntityPlayer player) {
      super("container.inventory", false, 1);
      this.player = player;
   }

   public static IInventory ownerInventory(Slot slot) {
      return (IInventory)(slot.field_75224_c instanceof ViaOffhandInventory
         ? ((ViaOffhandInventory)slot.field_75224_c).player.field_71071_by
         : slot.field_75224_c);
   }

   public static void attach(EntityPlayer player) {
      if (player != null && player.field_71069_bz instanceof ContainerPlayer) {
         Container container = player.field_71069_bz;
         if (container.field_75151_b.size() == 45 && container.field_75153_a.size() == 45) {
            Slot slot = new Slot(new ViaOffhandInventory(player), 0, 80, 62);
            slot.field_75222_d = container.field_75151_b.size();
            container.field_75151_b.add(slot);
            container.field_75153_a.add(null);
         }
      }
   }

   public static boolean attached(EntityPlayer player) {
      return player != null
         && player.field_71069_bz != null
         && player.field_71069_bz.field_75151_b.size() > 45
         && player.field_71069_bz.func_75139_a(45).field_75224_c instanceof ViaOffhandInventory;
   }

   public static void detach(EntityPlayer player) {
      if (attached(player)) {
         Container container = player.field_71069_bz;
         if (container.field_75151_b.size() == 46 && container.field_75153_a.size() == 46) {
            container.field_75151_b.remove(45);
            container.field_75153_a.remove(45);
         }
      }
   }

   public ItemStack func_70301_a(int index) {
      return index == 0 ? ViaOffhandState.get(this.player) : null;
   }

   public void func_70299_a(int index, ItemStack stack) {
      if (index == 0) {
         ViaOffhandState.set(this.player, stack);
      }

      this.func_70296_d();
   }

   public ItemStack func_70298_a(int index, int amount) {
      ItemStack stack = this.func_70301_a(index);
      if (stack == null || amount <= 0) {
         return null;
      } else if (stack.field_77994_a <= amount) {
         this.func_70299_a(index, null);
         return stack;
      } else {
         ItemStack taken = stack.func_77979_a(amount);
         this.func_70299_a(index, stack);
         return taken;
      }
   }

   public ItemStack func_70304_b(int index) {
      ItemStack stack = this.func_70301_a(index);
      this.func_70299_a(index, null);
      return stack;
   }

   public boolean func_70300_a(EntityPlayer user) {
      return user == this.player;
   }

   public void func_174888_l() {
      this.func_70299_a(0, null);
   }
}
