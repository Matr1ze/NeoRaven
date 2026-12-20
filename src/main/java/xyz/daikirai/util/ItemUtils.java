package xyz.daikirai.util;

import java.util.Map.Entry;
import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemAxe;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemFood;
import net.minecraft.item.ItemHoe;
import net.minecraft.item.ItemPickaxe;
import net.minecraft.item.ItemPotion;
import net.minecraft.item.ItemShears;
import net.minecraft.item.ItemSpade;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.DamageSource;
import xyz.daikirai.module.SettingsModule;

public final class ItemUtils {
   private static final Minecraft mc = Minecraft.func_71410_x();

   private ItemUtils() {
   }

   public static boolean is(ItemStack itemStack, Item item) {
      return itemStack != null && itemStack.func_77973_b() == item;
   }

   public static float digSpeed(ItemStack itemStack, Block block) {
      float f = itemStack.func_150997_a(block);
      int n;
      if (f > 1.0F && (n = EnchantmentHelper.func_77506_a(Enchantment.field_77349_p.field_77352_x, itemStack)) > 0) {
         f += n * n + 1;
      }

      return f;
   }

   public static boolean sameItem(ItemStack a, ItemStack b) {
      Item item = a == null ? null : a.func_77973_b();
      Item item2 = b == null ? null : b.func_77973_b();
      return item == item2;
   }

   public static boolean isTool(ItemStack itemStack) {
      if (itemStack == null) {
         return false;
      } else {
         Item item = itemStack.func_77973_b();
         if (item instanceof ItemPickaxe) {
            return true;
         } else {
            return !(item instanceof ItemAxe) && !(item instanceof ItemSpade) && !(item instanceof ItemHoe) ? item instanceof ItemShears : true;
         }
      }
   }

   public static double bowEnchantLevels(ItemStack itemStack) {
      return EnchantmentHelper.func_77506_a(Enchantment.field_77345_t.field_77352_x, itemStack)
         + EnchantmentHelper.func_77506_a(Enchantment.field_77344_u.field_77352_x, itemStack)
         + EnchantmentHelper.func_77506_a(Enchantment.field_77343_v.field_77352_x, itemStack);
   }

   public static boolean isConsumable(ItemStack itemStack) {
      if (itemStack == null) {
         return false;
      }

      Item item = itemStack.func_77973_b();
      return item instanceof ItemFood || item instanceof ItemPotion && !ItemPotion.func_77831_g(item.getMetadata(itemStack));
   }

   public static boolean isThrowable(ItemStack itemStack) {
      if (itemStack == null) {
         return false;
      }

      Item item = itemStack.func_77973_b();
      return item == Items.field_151059_bz
         || item == Items.field_151079_bi
         || item == Items.field_151061_bv
         || item == Items.field_151126_ay
         || item == Items.field_151110_aK
         || item == Items.field_151062_by
         || item == Items.field_151156_bN
         || item == Items.field_151068_bn && ItemPotion.func_77831_g(item.getMetadata(itemStack));
   }

   public static boolean isWeapon(ItemStack itemStack) {
      if (itemStack == null) {
         return SettingsModule.weaponFist.isToggled();
      }

      Item item = itemStack.func_77973_b();
      if (item instanceof ItemSword) {
         return true;
      }

      if (SettingsModule.weaponAxe.isToggled() && item instanceof ItemAxe) {
         return true;
      }

      if (SettingsModule.weaponHoe.isToggled() && item instanceof ItemHoe) {
         return true;
      }

      if (SettingsModule.weaponShovel.isToggled() && item instanceof ItemSpade) {
         return true;
      }

      if (SettingsModule.weaponRod.isToggled() && item == Items.field_151112_aM) {
         return true;
      }

      if (SettingsModule.weaponStick.isToggled() && item == Items.field_151055_y) {
         return true;
      }

      NBTTagList nBTTagList;
      if (SettingsModule.weaponEnchanted.isToggled() && (nBTTagList = itemStack.func_77986_q()) != null) {
         int n = nBTTagList.func_74745_c();

         for (int i = 0; i < n; i++) {
            short s = nBTTagList.func_150305_b(i).func_74765_d("id");
            if (s == Enchantment.field_180314_l.field_77352_x || s == Enchantment.field_180313_o.field_77352_x || s == Enchantment.field_77334_n.field_77352_x) {
               return true;
            }
         }
      }

      return false;
   }

   public static double attackDamage(ItemStack itemStack) {
      double d = 0.0;

      for (Entry<String, AttributeModifier> entry : itemStack.func_111283_C().entries()) {
         if (entry.getKey().equals("generic.attackDamage")) {
            d = entry.getValue().func_111164_d();
            break;
         }
      }

      int n = EnchantmentHelper.func_77506_a(Enchantment.field_180314_l.field_77352_x, itemStack);
      int n2 = EnchantmentHelper.func_77506_a(Enchantment.field_77334_n.field_77352_x, itemStack);
      return d + n * 1.25 + (n2 > 0 ? n2 * 4 - 1 : 0);
   }

   public static boolean isBlock(ItemStack itemStack, Block block) {
      if (itemStack == null) {
         return false;
      }

      Item item = itemStack.func_77973_b();
      return item instanceof ItemBlock && ((ItemBlock)item).func_179223_d() == block;
   }

   public static boolean isSword(ItemStack itemStack) {
      return itemStack != null && itemStack.func_77973_b() instanceof ItemSword;
   }

   public static String name(ItemStack itemStack) {
      return name(itemStack == null ? null : itemStack.func_77973_b());
   }

   public static String name(Item item) {
      return item == null ? "null" : item.getRegistryName().replaceFirst("minecraft:", "");
   }

   public static double armorValue(ItemStack itemStack) {
      DamageSource damageSource = DamageSource.field_76377_j;
      int n = ((ItemArmor)itemStack.func_77973_b()).field_77879_b;
      int n2 = 0;
      NBTTagList nBTTagList = itemStack.func_77986_q();
      if (nBTTagList != null) {
         for (int i = 0; i < nBTTagList.func_74745_c(); i++) {
            short s = nBTTagList.func_150305_b(i).func_74765_d("id");
            short s2 = nBTTagList.func_150305_b(i).func_74765_d("lvl");
            Enchantment enchantment = Enchantment.func_180306_c(s);
            if (enchantment != null) {
               n2 += enchantment.func_77318_a(s2, damageSource);
            }
         }
      }

      if (n2 > 25) {
         n2 = 25;
      }

      if (n2 < 0) {
         n2 = 0;
      }

      double d = (3 * n2 + (n2 & 1)) / 4.0;
      return n + d;
   }

   public static int bestToolSlot(Block block) {
      float f = 1.0F;
      int n = -1;

      for (int i = 0; i < InventoryPlayer.func_70451_h(); i++) {
         ItemStack itemStack = mc.field_71439_g.field_71071_by.func_70301_a(i);
         float f2;
         if (itemStack != null && (f2 = digSpeed(itemStack, block)) > f) {
            f = f2;
            n = i;
         }
      }

      return n;
   }

   public static boolean hasDurability(ItemStack itemStack, double fraction) {
      return itemStack != null
         && (
            !itemStack.func_77984_f()
               || itemStack.func_77958_k() <= 0
               || (double)(itemStack.func_77958_k() - itemStack.func_77952_i()) / itemStack.func_77958_k() >= fraction
         );
   }

   public static boolean isPlaceable(Item item) {
      return item instanceof ItemBlock
         || item == Items.field_151059_bz
         || item == Items.field_151063_bx
         || item == Items.field_151104_aV
         || item == Items.field_151107_aW
         || item == Items.field_151132_bS
         || item == Items.field_151144_bL
         || item == Items.field_151160_bD;
   }

   public static boolean isBlock(ItemStack itemStack) {
      return itemStack != null && itemStack.func_77973_b() instanceof ItemBlock;
   }

   public static boolean isScaffoldBlock(ItemStack itemStack) {
      if (!BlockUtils.isBlockItem(itemStack)) {
         return false;
      }

      Block block = ((ItemBlock)itemStack.func_77973_b()).func_179223_d();
      return BlockUtils.isPlaceable(block) && block != Blocks.field_150423_aK;
   }
}
