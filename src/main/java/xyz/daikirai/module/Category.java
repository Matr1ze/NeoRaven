package xyz.daikirai.module;

import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import xyz.daikirai.gui.CategoryComponent;

public enum Category {
   combat(new ItemStack(Items.field_151048_u)),
   movement(new ItemStack(Items.field_151175_af)),
   player(new ItemStack(Items.field_151153_ao, 1, 1), new ItemStack(Items.field_151153_ao, 1, 0)),
   world(new ItemStack(Items.field_151098_aY)),
   render(new ItemStack(Items.field_151061_bv)),
   network(new ItemStack(Items.field_151132_bS)),
   minigames(new ItemStack(Items.field_151043_k)),
   other(new ItemStack(Items.field_151113_aN)),
   client(new ItemStack(Items.field_151111_aL)),
   scripts(new ItemStack(Items.field_151137_ax)),
   lua(new ItemStack(Items.field_151099_bA)),
   profiles(new ItemStack(Items.field_151122_aG));

   public final ItemStack activeIcon;
   public final ItemStack icon;
   public CategoryComponent manager;

   Category(ItemStack icon) {
      this(icon, icon);
   }

   Category(ItemStack activeIcon, ItemStack icon) {
      this.activeIcon = activeIcon;
      this.icon = icon;
   }

   public void setManager(CategoryComponent c) {
      this.manager = c;
   }
}
