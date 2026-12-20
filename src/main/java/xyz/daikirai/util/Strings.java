package xyz.daikirai.util;

import java.util.Map.Entry;
import net.minecraft.client.Minecraft;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemAxe;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
import xyz.daikirai.module.SettingsModule;
import xyz.daikirai.module.setting.SliderSetting;

public final class Strings {
   private static final Minecraft mc = Minecraft.func_71410_x();
   public static final char SECTION = '§';
   public static final char HEART = '❤';
   public static final String RED = "§c";
   public static final String GOLD = "§6";
   public static final String YELLOW = "§e";
   public static final String GREEN = "§a";
   public static final String DARK_GREEN = "§2";

   private Strings() {
   }

   public static float health(EntityLivingBase e) {
      return e.func_110143_aJ() + e.func_110139_bj();
   }

   public static double round(double d, int n) {
      if (n == 0) {
         return Math.round(d);
      }

      double d2 = Math.pow(10.0, n);
      return Math.round(d * d2) / d2;
   }

   public static void heart(StringBuilder sb) {
      sb.append('§');
      sb.append('c');
      sb.append('❤');
   }

   public static StringBuilder reset(StringBuilder sb) {
      sb.append('§').append('r').append(' ');
      return sb;
   }

   public static String health(double d, double d2) {
      String prefix = d < 0.3 ? "§c" : (d < 0.5 ? "§6" : (d < 0.7 ? "§e" : "§a"));
      if (SettingsModule.healthAsHearts.isToggled()) {
         d2 /= 2.0;
      }

      String s = SliderSetting.formatNumber(round(d2, 1));
      StringBuilder sb = new StringBuilder(16);
      sb.append(prefix);
      sb.append(s);
      if (SettingsModule.heartSymbol.isToggled()) {
         heart(sb);
      }

      return sb.toString();
   }

   public static String health(EntityPlayer p) {
      float f = health((EntityLivingBase)p);
      return health(Math.min(f / p.func_110138_aP(), 1.0F), f);
   }

   public static String healthDifference(float f, boolean heart) {
      String prefix = f >= 8.0F ? "§2" : (f > 2.0F ? "§a" : (f > -2.0F ? "§e" : (f > -6.0F ? "§6" : "§c")));
      if (SettingsModule.healthAsHearts.isToggled()) {
         f /= 2.0F;
      }

      String s = SliderSetting.formatNumber(round(f, 1));
      StringBuilder sb = new StringBuilder(16);
      sb.append(prefix);
      if (f >= 0.0F) {
         sb.append('+');
      }

      sb.append(s);
      if (heart && SettingsModule.heartSymbol.isToggled()) {
         heart(sb);
      }

      return sb.toString();
   }

   public static int healthColor(double d) {
      return d < 0.3 ? -55770 : (d < 0.5 ? -12250 : (d < 0.7 ? -218 : -14221530));
   }

   public static char distanceColor(double d) {
      if (d <= 10.0) {
         return 'c';
      } else if (d <= 25.0) {
         return '6';
      } else if (d <= 50.0) {
         return 'e';
      } else {
         return (char)(d <= 100.0 ? 'a' : '2');
      }
   }

   public static double attackDamage(ItemStack stack) {
      double d = 0.0;

      for (Entry<String, AttributeModifier> e : stack.func_111283_C().entries()) {
         if (e.getKey().equals("generic.attackDamage")) {
            d = e.getValue().func_111164_d();
            break;
         }
      }

      int n = EnchantmentHelper.func_77506_a(Enchantment.field_180314_l.field_77352_x, stack);
      int n2 = EnchantmentHelper.func_77506_a(Enchantment.field_77334_n.field_77352_x, stack);
      return d + n * 1.25 + (n2 > 0 ? n2 * 4 - 1 : 0);
   }

   public static double hitsToKill(EntityPlayer p, ItemStack stack) {
      double d = 1.0;
      if (stack != null && (stack.func_77973_b() instanceof ItemSword || stack.func_77973_b() instanceof ItemAxe)) {
         d += attackDamage(stack);
      }

      double d2 = 0.0;
      double d3 = 0.0;

      for (int i = 0; i < 4; i++) {
         ItemStack armor = p.field_71071_by.func_70440_f(i);
         if (armor != null && armor.func_77973_b() instanceof ItemArmor) {
            d2 += ((ItemArmor)armor.func_77973_b()).field_77879_b * 0.04;
            int n = EnchantmentHelper.func_77506_a(Enchantment.field_180310_c.field_77352_x, armor);
            if (n != 0) {
               d3 += Math.floor(0.75 * (6 + n * n) / 3.0);
            }
         }
      }

      d3 = 0.04 * Math.min(Math.ceil(Math.min(d3, 25.0) * 0.75), 20.0);
      double d5 = d2 + d3 * (1.0 - d2);
      double d6 = d * (1.0 - d5);
      return round(health((EntityLivingBase)p) / d6, 1);
   }

   public static String hitsToKillString(EntityPlayer p, ItemStack stack) {
      int n = (int)Math.ceil(hitsToKill(p, stack));
      return '§' + (n <= 1 ? "c" : (n <= 3 ? "6" : (n <= 5 ? "e" : "a"))) + n;
   }
}
