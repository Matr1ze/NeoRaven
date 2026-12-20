package xyz.daikirai.util;

import net.minecraft.client.Minecraft;
import net.minecraft.item.ItemStack;

public enum SwapSlot {
   FastPlace,
   Scaffold;

   public int slot;

   public ItemStack getItemStack() {
      return Minecraft.func_71410_x().field_71439_g.field_71071_by.func_70301_a(this.slot);
   }
}
