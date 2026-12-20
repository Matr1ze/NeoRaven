package xyz.daikirai.util;

import com.google.common.collect.Multimap;
import java.util.ArrayList;
import java.util.Iterator;
import net.minecraft.block.Block;
import net.minecraft.block.BlockAnvil;
import net.minecraft.block.BlockBasePressurePlate;
import net.minecraft.block.BlockBed;
import net.minecraft.block.BlockBush;
import net.minecraft.block.BlockButton;
import net.minecraft.block.BlockCactus;
import net.minecraft.block.BlockCarpet;
import net.minecraft.block.BlockContainer;
import net.minecraft.block.BlockDoor;
import net.minecraft.block.BlockEndPortal;
import net.minecraft.block.BlockEndPortalFrame;
import net.minecraft.block.BlockFalling;
import net.minecraft.block.BlockFence;
import net.minecraft.block.BlockFenceGate;
import net.minecraft.block.BlockJukebox;
import net.minecraft.block.BlockLadder;
import net.minecraft.block.BlockLever;
import net.minecraft.block.BlockPane;
import net.minecraft.block.BlockPumpkin;
import net.minecraft.block.BlockRailBase;
import net.minecraft.block.BlockRedstoneDiode;
import net.minecraft.block.BlockRedstoneWire;
import net.minecraft.block.BlockSlab;
import net.minecraft.block.BlockSlime;
import net.minecraft.block.BlockSnow;
import net.minecraft.block.BlockStairs;
import net.minecraft.block.BlockTNT;
import net.minecraft.block.BlockTorch;
import net.minecraft.block.BlockTrapDoor;
import net.minecraft.block.BlockTripWire;
import net.minecraft.block.BlockTripWireHook;
import net.minecraft.block.BlockVine;
import net.minecraft.block.BlockWall;
import net.minecraft.block.BlockWeb;
import net.minecraft.block.BlockWorkbench;
import net.minecraft.block.material.Material;
import net.minecraft.client.Minecraft;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemAppleGold;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemBow;
import net.minecraft.item.ItemEgg;
import net.minecraft.item.ItemEnderPearl;
import net.minecraft.item.ItemFishingRod;
import net.minecraft.item.ItemFood;
import net.minecraft.item.ItemMonsterPlacer;
import net.minecraft.item.ItemPickaxe;
import net.minecraft.item.ItemPotion;
import net.minecraft.item.ItemSnowball;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
import net.minecraft.item.ItemTool;
import net.minecraft.potion.PotionEffect;

public final class InvItemUtil {
   private static final Minecraft mc = Minecraft.func_71410_x();
   private static final ArrayList<Integer> SPECIAL_POTIONS = new InvItemUtil.SpecialPotions();

   private InvItemUtil() {
   }

   public static boolean isNotSpecialItem(ItemStack itemStack) {
      if (itemStack == null) {
         return false;
      }

      Item item = itemStack.func_77973_b();
      if (item instanceof ItemPotion) {
         for (PotionEffect effect : ((ItemPotion)item).func_77832_l(itemStack)) {
            if (SPECIAL_POTIONS.contains(effect.func_76456_a())) {
               return false;
            }
         }

         return true;
      } else if (item instanceof ItemEnderPearl) {
         return false;
      } else if (item instanceof ItemFood && item != Items.field_151070_bp) {
         return false;
      } else {
         return item instanceof ItemMonsterPlacer ? false : item != Items.field_151156_bN;
      }
   }

   public static boolean isBlock(ItemStack itemStack) {
      if (itemStack != null && itemStack.field_77994_a >= 1) {
         Item item = itemStack.func_77973_b();
         return item instanceof ItemBlock && isContainerBlock((ItemBlock)item);
      } else {
         return false;
      }
   }

   public static boolean isProjectile(ItemStack itemStack) {
      if (itemStack != null && itemStack.field_77994_a >= 1) {
         Item item = itemStack.func_77973_b();
         return item instanceof ItemEgg || item instanceof ItemSnowball;
      } else {
         return false;
      }
   }

   private static boolean isContainerBlock(ItemBlock itemBlock) {
      Block block = itemBlock.func_179223_d();
      return !isInteractable(block) && isSolid(block);
   }

   public static boolean isInteractable(Block block) {
      if (block instanceof BlockContainer || block instanceof BlockWorkbench || block instanceof BlockAnvil) {
         return true;
      } else if (block instanceof BlockBed || block instanceof BlockLever || block instanceof BlockJukebox) {
         return true;
      } else {
         return block instanceof BlockDoor
            ? block.func_149688_o() != Material.field_151573_f
            : block instanceof BlockTrapDoor || block instanceof BlockFenceGate || block instanceof BlockFence || block instanceof BlockButton;
      }
   }

   public static boolean isSolid(Block block) {
      return !(block instanceof BlockStairs)
            && !(block instanceof BlockSlab)
            && !(block instanceof BlockEndPortalFrame)
            && !(block instanceof BlockEndPortal)
            && !(block instanceof BlockVine)
            && !(block instanceof BlockPumpkin)
            && !(block instanceof BlockCactus)
            && !(block instanceof BlockBush)
            && !(block instanceof BlockFalling)
            && !(block instanceof BlockWeb)
            && !(block instanceof BlockPane)
            && !(block instanceof BlockCarpet)
            && !(block instanceof BlockSnow)
            && !(block instanceof BlockFence)
            && !(block instanceof BlockFenceGate)
            && !(block instanceof BlockWall)
            && !(block instanceof BlockLadder)
            && !(block instanceof BlockTorch)
            && !(block instanceof BlockRedstoneWire)
            && !(block instanceof BlockRedstoneDiode)
            && !(block instanceof BlockBasePressurePlate)
            && !(block instanceof BlockTripWire)
            && !(block instanceof BlockTripWireHook)
            && !(block instanceof BlockRailBase)
            && !(block instanceof BlockSlime)
         ? !(block instanceof BlockTNT)
         : false;
   }

   public static double attackBonus(ItemStack itemStack) {
      double bonus = 0.0;
      if (itemStack == null) {
         return 0.0;
      }

      Multimap<String, AttributeModifier> modifiers = itemStack.func_111283_C();

      for (String attribute : modifiers.keySet()) {
         if (attribute.equals("generic.attackDamage")) {
            Iterator<AttributeModifier> iterator = modifiers.get(attribute).iterator();
            if (iterator.hasNext()) {
               bonus += iterator.next().func_111164_d();
            }
            break;
         }
      }

      if (itemStack.func_77948_v()) {
         bonus += EnchantmentHelper.func_77506_a(Enchantment.field_77334_n.field_77352_x, itemStack);
         bonus += EnchantmentHelper.func_77506_a(Enchantment.field_180314_l.field_77352_x, itemStack) * 1.25;
      }

      return bonus;
   }

   public static float toolEfficiency(ItemStack itemStack) {
      float efficiency = 1.0F;
      if (itemStack != null && itemStack.func_77973_b() instanceof ItemTool) {
         efficiency = ((ItemTool)itemStack.func_77973_b()).func_150913_i().func_77998_b();
         int level;
         if (efficiency > 1.0F && (level = EnchantmentHelper.func_77506_a(Enchantment.field_77349_p.field_77352_x, itemStack)) > 0) {
            efficiency += level * level + 1;
         }
      }

      return efficiency;
   }

   public static float toolEfficiency(ItemStack itemStack, Block block) {
      float efficiency = 1.0F;
      if (itemStack != null) {
         efficiency = !itemStack.func_150998_b(block) && itemStack.func_77973_b() instanceof ItemPickaxe ? 1.0F : itemStack.func_150997_a(block);
         int level;
         if (itemStack.func_77973_b() instanceof ItemTool
            && efficiency > 1.0F
            && (level = EnchantmentHelper.func_77506_a(Enchantment.field_77349_p.field_77352_x, itemStack)) > 0) {
            efficiency += level * level + 1;
         }
      }

      return efficiency;
   }

   public static double armorProtection(ItemStack itemStack) {
      double protection = 0.0;
      if (itemStack != null && itemStack.func_77973_b() instanceof ItemArmor) {
         protection += ((ItemArmor)itemStack.func_77973_b()).field_77879_b;
         if (itemStack.func_77948_v()) {
            protection += EnchantmentHelper.func_77506_a(Enchantment.field_180310_c.field_77352_x, itemStack) * 0.8;
            protection += EnchantmentHelper.func_77506_a(Enchantment.field_180309_e.field_77352_x, itemStack) * 0.05;
            protection += EnchantmentHelper.func_77506_a(Enchantment.field_180308_g.field_77352_x, itemStack) * 0.01;
         }
      }

      return protection;
   }

   public static double bowAttackBonus(ItemStack itemStack) {
      double bonus = 0.0;
      if (itemStack != null && itemStack.func_77973_b() instanceof ItemBow) {
         bonus = 2.0;
         if (itemStack.func_77948_v()) {
            int power = EnchantmentHelper.func_77506_a(Enchantment.field_77345_t.field_77352_x, itemStack);
            if (power > 0) {
               bonus += (power + 1) * 0.25;
            }

            bonus += EnchantmentHelper.func_77506_a(Enchantment.field_77343_v.field_77352_x, itemStack) * 0.25;
            bonus += EnchantmentHelper.func_77506_a(Enchantment.field_77342_w.field_77352_x, itemStack) * 0.05;
         }
      }

      return bonus;
   }

   public static int findSwordSlot(int startSlot, boolean checkDurability) {
      int bestSlot = -1;
      double bestBonus = 0.0;
      if (startSlot < 0) {
         return bestSlot;
      }

      for (int i = 0; i < 36; i++) {
         int slot = (startSlot + i) % 36;
         ItemStack stack = mc.field_71439_g.field_71071_by.func_70301_a(slot);
         if (stack != null && stack.func_77973_b() instanceof ItemSword && (!checkDurability || !tooDamaged(stack))) {
            double bonus = attackBonus(stack);
            if (bonus > bestBonus) {
               bestSlot = slot;
               bestBonus = bonus;
            }
         }
      }

      return bestSlot;
   }

   public static int findBowSlot(int startSlot, boolean checkDurability) {
      int bestSlot = -1;
      double bestBonus = 0.0;
      if (startSlot < 0) {
         return bestSlot;
      }

      for (int i = 0; i < 36; i++) {
         int slot = (startSlot + i) % 36;
         ItemStack stack = mc.field_71439_g.field_71071_by.func_70301_a(slot);
         if (stack != null && stack.func_77973_b() instanceof ItemBow && (!checkDurability || !tooDamaged(stack))) {
            double bonus = bowAttackBonus(stack);
            if (bonus > bestBonus) {
               bestSlot = slot;
               bestBonus = bonus;
            }
         }
      }

      return bestSlot;
   }

   public static int findToolSlot(String toolClass, int startSlot, boolean checkDurability) {
      int bestSlot = -1;
      float bestEfficiency = 1.0F;
      if (startSlot < 0) {
         return bestSlot;
      }

      for (int i = 0; i < 36; i++) {
         int slot = (startSlot + i) % 36;
         ItemStack stack = mc.field_71439_g.field_71071_by.func_70301_a(slot);
         if (stack != null
            && stack.func_77973_b() instanceof ItemTool
            && stack.func_77973_b().getToolClasses(stack).contains(toolClass)
            && (!checkDurability || !tooDamaged(stack))) {
            float efficiency = toolEfficiency(stack);
            if (efficiency > bestEfficiency) {
               bestSlot = slot;
               bestEfficiency = efficiency;
            }
         }
      }

      return bestSlot;
   }

   public static int findArmorSlot(int armorType, boolean checkDurability) {
      int bestSlot = -1;
      double bestProtection = 0.0;

      for (int i = 0; i < 40; i++) {
         ItemStack stack = mc.field_71439_g.field_71071_by.func_70301_a(i);
         if (stack != null
            && stack.func_77973_b() instanceof ItemArmor
            && ((ItemArmor)stack.func_77973_b()).field_77881_a == armorType
            && (!checkDurability || !tooDamaged(stack))) {
            double protection = armorProtection(stack);
            if (protection >= bestProtection) {
               bestSlot = i;
               bestProtection = protection;
            }
         }
      }

      return bestSlot;
   }

   public static int findTypeSlot(int startSlot, InvItemUtil.ItemType type) {
      int bestSlot = -1;
      int bestSize = 0;
      if (startSlot < 0) {
         startSlot = 0;
      }

      for (int i = 0; i < 36; i++) {
         int slot = (startSlot + i) % 36;
         ItemStack stack = mc.field_71439_g.field_71071_by.func_70301_a(slot);
         if (stack != null && type.contains(stack) && bestSize < stack.field_77994_a) {
            bestSlot = slot;
            bestSize = stack.field_77994_a;
         }
      }

      return bestSlot;
   }

   public static int countType(InvItemUtil.ItemType type) {
      int total = 0;

      for (int i = 0; i < 36; i++) {
         ItemStack stack = mc.field_71439_g.field_71071_by.func_70301_a(i);
         if (stack != null && type.contains(stack)) {
            total += stack.field_77994_a;
         }
      }

      return total;
   }

   private static boolean tooDamaged(ItemStack stack) {
      return stack.func_77951_h() && stack.func_77958_k() - stack.func_77952_i() < 30;
   }

   public enum ItemType {
      Block {
         @Override
         public boolean contains(ItemStack itemStack) {
            return InvItemUtil.isBlock(itemStack);
         }
      },
      Projectile {
         @Override
         public boolean contains(ItemStack itemStack) {
            return InvItemUtil.isProjectile(itemStack);
         }
      },
      FishRod {
         @Override
         public boolean contains(ItemStack itemStack) {
            return itemStack.func_77973_b() instanceof ItemFishingRod;
         }
      },
      GoldApple {
         @Override
         public boolean contains(ItemStack itemStack) {
            return itemStack.func_77973_b() instanceof ItemAppleGold;
         }
      },
      Arrow {
         @Override
         public boolean contains(ItemStack itemStack) {
            return itemStack.func_77973_b() == Items.field_151032_g;
         }
      };

      ItemType() {
      }

      public abstract boolean contains(ItemStack var1);
   }

   private static final class SpecialPotions extends ArrayList<Integer> {
      private SpecialPotions() {
         this.add(1);
         this.add(3);
         this.add(5);
         this.add(6);
         this.add(8);
         this.add(10);
         this.add(11);
         this.add(12);
         this.add(14);
         this.add(21);
         this.add(22);
      }
   }
}
