package xyz.daikirai.module.player;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.inventory.GuiChest;
import net.minecraft.client.gui.inventory.GuiInventory;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.inventory.ContainerChest;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemPotion;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
import net.minecraft.potion.PotionEffect;
import org.lwjgl.input.Mouse;
import xyz.daikirai.client.Hypixel;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.movement.InvMoveModule;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.script.ScriptProtected;
import xyz.daikirai.util.BlockUtils;
import xyz.daikirai.util.ItemUtils;
import xyz.daikirai.util.PacketUtils;

public class InvManagerModule extends Module {
   public static SliderSetting autoArmor;
   public static SliderSetting autoSort;
   public static SliderSetting chestStealer;
   public static SliderSetting inventoryCleaner;
   public static SliderSetting swordSlot;
   public static SliderSetting bowSlot;
   public static SliderSetting blocksSlot;
   public static SliderSetting goldenAppleSlot;
   public static SliderSetting projectileSlot;
   public static SliderSetting speedPotionSlot;
   public static SliderSetting enderPearlSlot;
   public static SliderSetting waterBucketSlot;
   public static SliderSetting lavaBucketSlot;
   public static ButtonSetting closeChest;
   public static ButtonSetting closeInventory;
   public static ButtonSetting disableInLobby;
   public static ButtonSetting stealFromCustomChests;
   public static ButtonSetting middleClickToClean;
   public static ButtonSetting rodOverProjectile;
   public static ButtonSetting onlyWithKnockback;
   private static final InvManagerModule.ArmorSlot[] armor = InvManagerModule.ArmorSlot.values();
   private static int bestSwordSlot = -1;
   private static double bestSword = -1.0;
   private static int swordDuplicates;
   private static int bestBowSlot = -1;
   private static double bestBow = -1.0;
   private static int bowDuplicates;
   private static long delay;
   private static long waited;
   private static long clicks;
   private static long chestTicks;

   public InvManagerModule(int key) {
      super("InvManager", Category.player, key);
   }

   @Override
   public void link() {
      closeChest = (ButtonSetting)ModuleManager.setting(this, "Close chest");
      closeInventory = (ButtonSetting)ModuleManager.setting(this, "Close inventory");
      disableInLobby = (ButtonSetting)ModuleManager.setting(this, "Disable in lobby");
      autoArmor = (SliderSetting)ModuleManager.setting(this, "Auto armor");
      autoSort = (SliderSetting)ModuleManager.setting(this, "Auto sort");
      chestStealer = (SliderSetting)ModuleManager.setting(this, "Chest stealer");
      stealFromCustomChests = (ButtonSetting)ModuleManager.setting(this, "Steal from custom chests");
      inventoryCleaner = (SliderSetting)ModuleManager.setting(this, "Inventory cleaner");
      middleClickToClean = (ButtonSetting)ModuleManager.setting(this, "Middle click to clean");
      swordSlot = (SliderSetting)ModuleManager.setting(this, "Sword");
      bowSlot = (SliderSetting)ModuleManager.setting(this, "Bow");
      blocksSlot = (SliderSetting)ModuleManager.setting(this, "Blocks");
      goldenAppleSlot = (SliderSetting)ModuleManager.setting(this, "Golden apple");
      projectileSlot = (SliderSetting)ModuleManager.setting(this, "Projectile/Rod");
      speedPotionSlot = (SliderSetting)ModuleManager.setting(this, "Speed potion");
      enderPearlSlot = (SliderSetting)ModuleManager.setting(this, "Ender pearl");
      waterBucketSlot = (SliderSetting)ModuleManager.setting(this, "Water bucket");
      lavaBucketSlot = (SliderSetting)ModuleManager.setting(this, "Lava bucket");
      rodOverProjectile = (ButtonSetting)ModuleManager.setting(this, "Rod over projectile");
      onlyWithKnockback = (ButtonSetting)ModuleManager.setting(this, "^ Only with knockback");
   }

   private static Minecraft mc() {
      return Minecraft.func_71410_x();
   }

   private static boolean sortBow(InvManagerModule.Scan s, boolean player) {
      if (s.bow[1] != -1.0) {
         if (bowSlot.isNotDefault()) {
            if (s.bow[1] > bestBow) {
               int n = (int)s.bow[0];
               if (player) {
                  n = n < 9 ? n + 36 : n;
               }

               return click(n, (int)(bowSlot.getInput() - 1.0), 2, InvManagerModule.Action.SORT);
            }
         } else if (!player) {
            return click((int)s.bow[0], 0, 1, InvManagerModule.Action.SORT);
         }
      }

      return false;
   }

   private static boolean sortSword(InvManagerModule.Scan s, boolean player) {
      if (s.sword[1] != -1.0) {
         if (swordSlot.isNotDefault()) {
            if (s.sword[1] > bestSword) {
               int n = (int)s.sword[0];
               if (player) {
                  n = n < 9 ? n + 36 : n;
               }

               return click(n, (int)(swordSlot.getInput() - 1.0), 2, InvManagerModule.Action.SORT);
            }
         } else if (!player) {
            return click((int)s.sword[0], 0, 1, InvManagerModule.Action.SORT);
         }
      }

      return false;
   }

   private static boolean preferredRod(ItemStack stack) {
      return rodOverProjectile.isToggled()
         && stack != null
         && stack.func_77973_b() == Items.field_151112_aM
         && (!onlyWithKnockback.isToggled() || EnchantmentHelper.func_77506_a(Enchantment.field_180313_o.field_77352_x, stack) > 0);
   }

   public static boolean pausedInLobby() {
      return disableInLobby.isToggled() && (Hypixel.state == Hypixel.State.LOBBY || Hypixel.skywars(1));
   }

   private static boolean isUtilityBlock(Item item) {
      return item == Item.func_150898_a(Blocks.field_150486_ae)
         || item == Item.func_150898_a(Blocks.field_150462_ai)
         || item == Item.func_150898_a(Blocks.field_150381_bn)
         || item == Item.func_150898_a(Blocks.field_150467_bQ);
   }

   private static boolean durable(ItemStack stack) {
      return ItemUtils.hasDurability(stack, 0.1);
   }

   @Override
   public void onPreUpdate() {
      Minecraft mc = mc();
      if (mc.field_71462_r == null || pausedInLobby()) {
         delay = 0L;
         chestTicks = 0L;
      } else if (!PacketUtils.sentClickWindow
         && (!PacketUtils.sentOpenInventory || ModuleManager.enabled("InvMove") != null && InvMoveModule.inventory == InvMoveModule.Inventory.Close)) {
         if (++waited >= delay) {
            clicks = 0L;
            waited = 0L;
            if (mc.field_71462_r instanceof GuiInventory) {
               if (autoArmor.isNotDefault() || autoSort.isNotDefault() || inventoryCleaner.isNotDefault()) {
                  updateArmor();
                  InvManagerModule.Scan s = new InvManagerModule.Scan(mc.field_71439_g.field_71071_by, true);
                  if (autoArmor.isNotDefault()) {
                     for (int n = 0; n < s.armor[0].length; n++) {
                        if (s.armor[1][n] != -1.0) {
                           InvManagerModule.ArmorSlot a = armor[n];
                           if (s.armor[1][n] > a.value) {
                              if (a.getItemStack() != null) {
                                 click(a.slot, 0, 4, InvManagerModule.Action.AUTOARMOR);
                              }

                              int n2 = (int)s.armor[0][n];
                              int n3 = n2 < 9 ? n2 + 36 : n2;
                              if (click(n3, 0, 1, InvManagerModule.Action.AUTOARMOR)) {
                                 return;
                              }
                           }
                        }
                     }
                  }

                  if (autoSort.isNotDefault()) {
                     if (sortSword(s, true)) {
                        return;
                     }

                     if (sortBow(s, true)) {
                        return;
                     }

                     for (int n = 0; n < s.size; n++) {
                        ItemStack stack = s.inv.func_70301_a(n);
                        if (stack != null && !isSword(stack) && !isBow(stack) && !isArmor(stack)) {
                           Item item = stack.func_77973_b();
                           int n4 = n < 9 ? n + 36 : n;
                           if (isBlock(item)) {
                              int n5 = (int)(blocksSlot.getInput() - 1.0);
                              if (n5 != -1 && n != n5) {
                                 ItemStack other = s.inv.func_70301_a(n5);
                                 if (other != null && isBlock(other.func_77973_b())) {
                                    if (other.field_77994_a < 64) {
                                       if (item == other.func_77973_b() && stack.func_77952_i() == other.func_77952_i()) {
                                          if (stack.field_77994_a == 64) {
                                             if (click(n4, n5, 2, InvManagerModule.Action.SORT)) {
                                                return;
                                             }
                                          } else if ((s.emptyMain != 0 || n == n4) && click(n4, 0, 1, InvManagerModule.Action.SORT)) {
                                             return;
                                          }
                                       } else if (stack.field_77994_a > other.field_77994_a && click(n4, n5, 2, InvManagerModule.Action.SORT)) {
                                          return;
                                       }
                                    }
                                 } else if (click(n4, n5, 2, InvManagerModule.Action.SORT)) {
                                    return;
                                 }
                              }
                           } else if (item == Items.field_151153_ao) {
                              int n5 = (int)(goldenAppleSlot.getInput() - 1.0);
                              if (n5 != -1 && n != n5) {
                                 ItemStack other = s.inv.func_70301_a(n5);
                                 if ((other == null || other.func_77973_b() != Items.field_151153_ao) && click(n4, n5, 2, InvManagerModule.Action.SORT)) {
                                    return;
                                 }
                              }
                           } else if (item == Items.field_151126_ay || item == Items.field_151110_aK || item == Items.field_151112_aM) {
                              int n5 = (int)(projectileSlot.getInput() - 1.0);
                              if (n5 != -1 && n != n5) {
                                 ItemStack other = s.inv.func_70301_a(n5);
                                 if (other != null
                                    && (
                                       other.func_77973_b() == Items.field_151126_ay
                                          || other.func_77973_b() == Items.field_151110_aK
                                          || other.func_77973_b() == Items.field_151112_aM
                                    )) {
                                    if (!preferredRod(other)) {
                                       if (preferredRod(stack)) {
                                          if (click(n4, n5, 2, InvManagerModule.Action.SORT)) {
                                             return;
                                          }
                                       } else if (item != Items.field_151112_aM) {
                                          if (stack.field_77994_a >= 16) {
                                             if (stack.field_77994_a > other.field_77994_a && click(n4, n5, 2, InvManagerModule.Action.SORT)) {
                                                return;
                                             }
                                          } else if (other.field_77994_a < 16) {
                                             if (item == other.func_77973_b()) {
                                                if ((s.emptyMain != 0 || n == n4) && click(n4, 0, 1, InvManagerModule.Action.SORT)) {
                                                   return;
                                                }
                                             } else if (stack.field_77994_a > other.field_77994_a && click(n4, n5, 2, InvManagerModule.Action.SORT)) {
                                                return;
                                             }
                                          }
                                       }
                                    }
                                 } else if (click(n4, n5, 2, InvManagerModule.Action.SORT)) {
                                    return;
                                 }
                              }
                           } else if (item == Items.field_151131_as || item == Items.field_151129_at) {
                              int n5 = (int)((item == Items.field_151131_as ? waterBucketSlot : lavaBucketSlot).getInput() - 1.0);
                              if (n5 != -1 && n != n5) {
                                 ItemStack other = s.inv.func_70301_a(n5);
                                 if ((other == null || other.func_77973_b() != item) && click(n4, n5, 2, InvManagerModule.Action.SORT)) {
                                    return;
                                 }
                              }
                           } else if (item == Items.field_151068_bn) {
                              int n5 = (int)(speedPotionSlot.getInput() - 1.0);
                              if (n5 != -1
                                 && n != n5
                                 && isSpeedPotion(stack)
                                 && !isSpeedPotion(s.inv.func_70301_a(n5))
                                 && click(n4, n5, 2, InvManagerModule.Action.SORT)) {
                                 return;
                              }
                           } else {
                              int n5;
                              if (item == Items.field_151079_bi && (n5 = (int)(enderPearlSlot.getInput() - 1.0)) != -1 && n != n5) {
                                 ItemStack other = s.inv.func_70301_a(n5);
                                 if ((other == null || other.func_77973_b() != Items.field_151079_bi) && click(n4, n5, 2, InvManagerModule.Action.SORT)) {
                                    return;
                                 }
                              }
                           }
                        }
                     }
                  }

                  if (inventoryCleaner.isNotDefault() && (!middleClickToClean.isToggled() || Mouse.isButtonDown(2))) {
                     ArrayList<Integer> seen = new ArrayList<>();

                     for (int i = 0; i < s.size; i++) {
                        ItemStack stack = s.inv.func_70301_a(i);
                        if (stack != null) {
                           Item item = stack.func_77973_b();
                           int n12 = i < 9 ? i + 36 : i;
                           if (isSword(stack)) {
                              if (durable(stack)) {
                                 double d = ItemUtils.attackDamage(stack);
                                 if (bestSword < d || bestSword == d && ++swordDuplicates <= 2) {
                                    continue;
                                 }
                              }
                           } else if (item == Items.field_151031_f) {
                              if (durable(stack)) {
                                 double d = ItemUtils.bowEnchantLevels(stack);
                                 if (bestBow < d || bestBow == d && ++bowDuplicates <= 2) {
                                    continue;
                                 }
                              }
                           } else if (isArmor(stack)) {
                              if (durable(stack)) {
                                 int type = 3 - ((ItemArmor)item).field_77881_a;
                                 double d = armor[type].value;
                                 double d2 = ItemUtils.armorValue(stack);
                                 if (d < d2 || d == d2 && ++armor[type].duplicates <= 1) {
                                    continue;
                                 }
                              }
                           } else {
                              if (isBlock(item)
                                 || item == Items.field_151153_ao
                                 || item == Items.field_151126_ay
                                 || item == Items.field_151110_aK
                                 || item == Items.field_151079_bi
                                 || item == Items.field_151032_g
                                 || item == Items.field_151063_bx
                                 || item == Items.field_151113_aN
                                 || item == Items.field_151045_i
                                 || item == Items.field_151166_bC
                                 || item == Items.field_151043_k
                                 || item == Items.field_151042_j
                                 || isUtilityBlock(item)) {
                                 continue;
                              }

                              if (item == Items.field_151068_bn) {
                                 if (!isBadPotion(stack)) {
                                    continue;
                                 }
                              } else {
                                 int id;
                                 if (stack.func_77976_d() == 1 && !seen.contains(id = Item.func_150891_b(item))) {
                                    seen.add(id);
                                    continue;
                                 }
                              }
                           }

                           if (click(n12, 1, 4, InvManagerModule.Action.CLEANER)) {
                              return;
                           }
                        }
                     }
                  }

                  if (closeInventory.isToggled()) {
                     mc.field_71439_g.func_71053_j();
                  }
               }
            } else if (mc.field_71462_r instanceof GuiChest && chestStealer.isNotDefault() && ++chestTicks > 1L) {
               IInventory chest = ((ContainerChest)mc.field_71439_g.field_71070_bA).func_85151_d();
               if (!stealFromCustomChests.isToggled() && !chest.func_70005_c_().isEmpty() && !chest.func_70005_c_().contains("Chest")) {
                  return;
               }

               updateArmor();
               InvManagerModule.Scan c = new InvManagerModule.Scan(chest, false);
               InvManagerModule.Scan p = new InvManagerModule.Scan(mc.field_71439_g.field_71071_by, true);
               c.dropWorse(p);
               if (p.size != p.filled) {
                  if (sortSword(c, false)) {
                     return;
                  }

                  if (sortBow(c, false)) {
                     return;
                  }

                  for (int n = 0; n < c.armor[0].length; n++) {
                     if (c.armor[1][n] != -1.0 && c.armor[1][n] > armor[n].value && click((int)c.armor[0][n], 0, 1, InvManagerModule.Action.STEALER)) {
                        return;
                     }
                  }

                  for (int n = 0; n < c.size; n++) {
                     ItemStack stack = c.inv.func_70301_a(n);
                     if (stack != null && !isSword(stack) && !isBow(stack) && !isArmor(stack)) {
                        Item item = stack.func_77973_b();
                        if (isBlock(item)) {
                           int n16 = (int)(blocksSlot.getInput() - 1.0);
                           if (n16 == -1) {
                              if (click(n, 0, 1, InvManagerModule.Action.STEALER)) {
                                 return;
                              }
                              continue;
                           }

                           ItemStack other = p.inv.func_70301_a(n16);
                           if ((
                                 other == null
                                    || !isBlock(other.func_77973_b())
                                    || ((ItemBlock)item).func_179223_d() != ((ItemBlock)other.func_77973_b()).func_179223_d()
                                       && stack.field_77994_a > other.field_77994_a
                              )
                              && click(n, n16, 2, InvManagerModule.Action.STEALER)) {
                              return;
                           }
                        } else if (item == Items.field_151153_ao) {
                           int n16 = (int)(goldenAppleSlot.getInput() - 1.0);
                           if (n16 == -1) {
                              if (click(n, 0, 1, InvManagerModule.Action.STEALER)) {
                                 return;
                              }
                              continue;
                           }

                           ItemStack other = p.inv.func_70301_a(n16);
                           if ((other == null || other.func_77973_b() != Items.field_151153_ao) && click(n, n16, 2, InvManagerModule.Action.STEALER)) {
                              return;
                           }
                        } else if (item != Items.field_151126_ay && item != Items.field_151110_aK && item != Items.field_151112_aM) {
                           if (item == Items.field_151131_as || item == Items.field_151129_at) {
                              if (item == Items.field_151131_as ? p.water : p.lava) {
                                 continue;
                              }

                              int n16 = (int)((item == Items.field_151131_as ? waterBucketSlot : lavaBucketSlot).getInput() - 1.0);
                              if (n16 == -1) {
                                 if (click(n, 0, 1, InvManagerModule.Action.STEALER)) {
                                    return;
                                 }
                              } else if (click(n, n16, 2, InvManagerModule.Action.STEALER)) {
                                 return;
                              }

                              if (item == Items.field_151131_as) {
                                 p.water = true;
                              } else {
                                 p.lava = true;
                              }
                              continue;
                           }

                           if (item == Items.field_151068_bn) {
                              if (isSpeedPotion(stack)) {
                                 int n16 = (int)(speedPotionSlot.getInput() - 1.0);
                                 if (n16 == -1) {
                                    if (click(n, 0, 1, InvManagerModule.Action.STEALER)) {
                                       return;
                                    }
                                    continue;
                                 }

                                 ItemStack other = p.inv.func_70301_a(n16);
                                 if (!isSpeedPotion(other) && click(n, n16, 2, InvManagerModule.Action.STEALER)) {
                                    return;
                                 }
                              }
                           } else if (item == Items.field_151079_bi) {
                              int n16 = (int)(enderPearlSlot.getInput() - 1.0);
                              if (n16 == -1) {
                                 if (click(n, 0, 1, InvManagerModule.Action.STEALER)) {
                                    return;
                                 }
                                 continue;
                              }

                              ItemStack other = p.inv.func_70301_a(n16);
                              if ((other == null || other.func_77973_b() != Items.field_151079_bi) && click(n, n16, 2, InvManagerModule.Action.STEALER)) {
                                 return;
                              }
                           }
                        } else {
                           int n16 = (int)(projectileSlot.getInput() - 1.0);
                           if (n16 == -1) {
                              if (click(n, 0, 1, InvManagerModule.Action.STEALER)) {
                                 return;
                              }
                              continue;
                           }

                           ItemStack other = p.inv.func_70301_a(n16);
                           if (other == null
                              || other.func_77973_b() != Items.field_151126_ay
                                 && other.func_77973_b() != Items.field_151110_aK
                                 && other.func_77973_b() != Items.field_151112_aM
                              || preferredRod(stack) && !preferredRod(other)) {
                              if (click(n, n16, 2, InvManagerModule.Action.STEALER)) {
                                 return;
                              }
                           } else if (stack.field_77994_a > other.field_77994_a && other.func_77973_b() != Items.field_151112_aM) {
                              boolean done = item == other.func_77973_b()
                                 ? (
                                    stack.field_77994_a <= 16
                                       ? click(n, 0, 1, InvManagerModule.Action.STEALER)
                                       : click(n, n16, 2, InvManagerModule.Action.STEALER)
                                 )
                                 : click(n, n16, 2, InvManagerModule.Action.STEALER);
                              if (done) {
                                 return;
                              }
                           }
                        }

                        if ((!(item instanceof ItemBlock) || isBlock(item) || isUtilityBlock(item)) && click(n, 0, 1, InvManagerModule.Action.STEALER)) {
                           return;
                        }
                     }
                  }
               } else {
                  for (int i = 0; i < c.size; i++) {
                     ItemStack stack = c.inv.func_70301_a(i);
                     Item item;
                     if (stack != null
                        && (
                           isBlock(item = stack.func_77973_b())
                              || item == Items.field_151153_ao
                              || item == Items.field_151126_ay
                              || item == Items.field_151110_aK
                              || item == Items.field_151079_bi
                              || item == Items.field_151032_g
                              || item == Items.field_151113_aN
                              || item == Items.field_151045_i
                              || item == Items.field_151166_bC
                              || item == Items.field_151043_k
                              || item == Items.field_151042_j
                              || isUtilityBlock(item)
                        )) {
                        for (int j = 0; j < p.size; j++) {
                           ItemStack own = p.inv.func_70301_a(j);
                           if (own != null
                              && item == own.func_77973_b()
                              && own.field_77994_a < own.func_77976_d()
                              && (!isBlock(item) || ((ItemBlock)item).func_179223_d() == ((ItemBlock)own.func_77973_b()).func_179223_d())
                              && click(i, 0, 1, InvManagerModule.Action.STEALER)) {
                              return;
                           }
                        }
                     }
                  }
               }

               if (closeChest.isToggled()) {
                  mc.field_71439_g.func_71053_j();
               }
            }
         }
      }
   }

   private static boolean isBadPotion(ItemStack stack) {
      List<PotionEffect> list;
      if (stack != null && stack.func_77973_b() == Items.field_151068_bn && (list = ((ItemPotion)stack.func_77973_b()).func_77832_l(stack)) != null) {
         for (PotionEffect e : list) {
            String s = e.toString();
            if (s.contains("poison") || s.contains("moveSlowdown")) {
               return true;
            }
         }
      }

      return false;
   }

   private static boolean isSpeedPotion(ItemStack stack) {
      List<PotionEffect> list;
      if (stack != null && stack.func_77973_b() == Items.field_151068_bn && (list = ((ItemPotion)stack.func_77973_b()).func_77832_l(stack)) != null) {
         for (PotionEffect e : list) {
            if (e.toString().contains("moveSpeed")) {
               return true;
            }
         }
      }

      return false;
   }

   private static void updateArmor() {
      for (InvManagerModule.ArmorSlot a : armor) {
         ItemStack stack = a.getItemStack();
         a.value = stack != null && isArmor(stack) && durable(stack) ? ItemUtils.armorValue(stack) : 0.0;
         a.duplicates = 0;
      }
   }

   private static boolean isSword(ItemStack stack) {
      return stack.func_77973_b() instanceof ItemSword;
   }

   private static boolean click(int slot, int button, int mode, InvManagerModule.Action action) {
      delay = action.getDelay();
      clicks++;
      ScriptProtected.guiClick(slot, button, mode);
      return delay != 0L;
   }

   @Override
   public void onDisable() {
      clicks = 0L;
      chestTicks = 0L;
      delay = 0L;
      waited = 0L;
   }

   private static boolean isBlock(Item item) {
      return item instanceof ItemBlock && BlockUtils.isPlaceable(((ItemBlock)item).func_179223_d());
   }

   private static boolean isBow(ItemStack stack) {
      return stack.func_77973_b() == Items.field_151031_f;
   }

   private static boolean isArmor(ItemStack stack) {
      return stack.func_77973_b() instanceof ItemArmor;
   }

   enum Action {
      AUTOARMOR,
      SORT,
      STEALER,
      CLEANER;

      long getDelay() {
         switch (this) {
            case AUTOARMOR:
               return (long)InvManagerModule.autoArmor.getInput();
            case SORT:
               return (long)InvManagerModule.autoSort.getInput();
            case STEALER:
               return (long)InvManagerModule.chestStealer.getInput();
            default:
               return (long)InvManagerModule.inventoryCleaner.getInput();
         }
      }
   }

   enum ArmorSlot {
      BOOTS(0, 8),
      LEGGINGS(1, 7),
      CHESTPLATE(2, 6),
      HELMET(3, 5);

      final int index;
      final int slot;
      double value;
      int duplicates;

      ArmorSlot(int index, int slot) {
         this.index = index;
         this.slot = slot;
      }

      ItemStack getItemStack() {
         return Minecraft.func_71410_x().field_71439_g.field_71071_by.func_70440_f(this.index);
      }
   }

   static class Scan {
      final IInventory inv;
      final int size;
      final double[] sword = new double[]{-1.0, -1.0};
      final double[] bow = new double[]{-1.0, -1.0};
      final double[][] armor = new double[][]{{-1.0, -1.0, -1.0, -1.0}, {-1.0, -1.0, -1.0, -1.0}};
      int emptyMain;
      int filled;
      boolean water;
      boolean lava;

      Scan(IInventory inv, boolean player) {
         this.inv = inv;
         this.size = !player ? inv.func_70302_i_() : inv.func_70302_i_() - 4;
         int sw = (int)(InvManagerModule.swordSlot.getInput() - 1.0) + (!player ? (this.size != 54 ? 54 : 81) : 0);
         int bw = (int)(InvManagerModule.bowSlot.getInput() - 1.0) + (!player ? (this.size != 54 ? 54 : 81) : 0);

         for (int i = 0; i < this.size; i++) {
            ItemStack stack = inv.func_70301_a(i);
            if (stack != null) {
               this.filled++;
               Item item = stack.func_77973_b();
               this.water = this.water | item == Items.field_151131_as;
               this.lava = this.lava | item == Items.field_151129_at;
            } else if (i >= 9) {
               this.emptyMain++;
            }

            if (i == sw) {
               InvManagerModule.swordDuplicates = 0;
               if (stack != null && InvManagerModule.isSword(stack) && InvManagerModule.durable(stack)) {
                  InvManagerModule.bestSwordSlot = i;
                  InvManagerModule.bestSword = ItemUtils.attackDamage(stack);
                  continue;
               }

               InvManagerModule.bestSwordSlot = -1;
               InvManagerModule.bestSword = -1.0;
            } else if (i == bw) {
               InvManagerModule.bowDuplicates = 0;
               if (stack != null && InvManagerModule.isBow(stack) && InvManagerModule.durable(stack)) {
                  InvManagerModule.bestBowSlot = i;
                  InvManagerModule.bestBow = ItemUtils.bowEnchantLevels(stack);
                  continue;
               }

               InvManagerModule.bestBowSlot = -1;
               InvManagerModule.bestBow = -1.0;
            }

            if (stack != null && InvManagerModule.durable(stack)) {
               if (InvManagerModule.isSword(stack)) {
                  double d = ItemUtils.attackDamage(stack);
                  if (d > this.sword[1]) {
                     this.sword[1] = d;
                     this.sword[0] = i;
                  }
               } else if (InvManagerModule.isBow(stack)) {
                  double d = ItemUtils.bowEnchantLevels(stack);
                  if (d > this.bow[1]) {
                     this.bow[1] = d;
                     this.bow[0] = i;
                  }
               } else if (InvManagerModule.isArmor(stack)) {
                  int type = 3 - ((ItemArmor)stack.func_77973_b()).field_77881_a;
                  double d = ItemUtils.armorValue(stack);
                  if (d > this.armor[1][type]) {
                     this.armor[1][type] = d;
                     this.armor[0][type] = i;
                  }
               }
            }
         }
      }

      void dropWorse(InvManagerModule.Scan player) {
         if (player.sword[1] > this.sword[1]) {
            this.sword[1] = -1.0;
         }

         if (player.bow[1] > this.bow[1]) {
            this.bow[1] = -1.0;
         }

         for (int i = 0; i < this.armor[0].length; i++) {
            if (player.armor[1][i] > this.armor[1][i]) {
               this.armor[1][i] = -1.0;
            }
         }
      }
   }
}
