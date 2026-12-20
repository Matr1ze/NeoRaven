package xyz.daikirai.module.render;

import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.MovingObjectPosition.MovingObjectType;
import xyz.daikirai.client.BotCheck;
import xyz.daikirai.gui.onyx.render.HudTransition;
import xyz.daikirai.gui.onyx.render.UI;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.SettingsModule;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.util.RenderUtils;
import xyz.daikirai.util.Strings;

public class FallViewModule extends Module {
   public static ButtonSetting disableWhileFlying;
   public static ButtonSetting onlyWhileSneaking;
   public static ButtonSetting overrideHealthFormat;
   public static ButtonSetting showDamage;
   public static ButtonSetting showDistance;
   public static ButtonSetting showRemainingHealth;
   private static int halfWidth;
   private static boolean shown;
   private static double fallFrom;
   private static final StringBuilder sb = new StringBuilder();
   private static String text;
   private static long shownAt;
   private static long hiddenAt;
   private static final HudTransition TRANSITION = new HudTransition();

   public FallViewModule(int key) {
      super("Fall View", Category.render, key);
   }

   @Override
   public void link() {
      disableWhileFlying = (ButtonSetting)ModuleManager.setting(this, "Disable while flying");
      onlyWhileSneaking = (ButtonSetting)ModuleManager.setting(this, "Only while sneaking");
      overrideHealthFormat = (ButtonSetting)ModuleManager.setting(this, "Override health format");
      showDamage = (ButtonSetting)ModuleManager.setting(this, "Show damage");
      showDistance = (ButtonSetting)ModuleManager.setting(this, "Show distance");
      showRemainingHealth = (ButtonSetting)ModuleManager.setting(this, "Show remaining health");
   }

   @Override
   public void onDisable() {
      setShown(false);
      fallFrom = 0.0;
   }

   public static void render() {
      boolean enabled = ModuleManager.enabled("Fall View") != null;
      TRANSITION.render(enabled && text != null, () -> drawReadout(enabled));
      if (!enabled && TRANSITION.reveal() <= 0.0F) {
         text = null;
      }
   }

   private static void drawReadout(boolean enabled) {
      if (text != null) {
         long now = System.currentTimeMillis();
         int a;
         if (!enabled) {
            a = 240;
         } else if (shown) {
            long l = now - shownAt;
            a = l < 125L ? (int)((float)l / 125.0F * 240.0F) : 240;
         } else {
            long l = now - hiddenAt;
            if (l < 125L) {
               a = (int)(240.0F - (float)l / 125.0F * 240.0F);
            } else {
               a = 0;
               text = null;
            }
         }

         if (a > 0) {
            float x = RenderUtils.scaledWidth / 2.0F - halfWidth;
            float y = RenderUtils.scaledHeight / 2.0F - 15.0F;
            UI.drawHudLabelBackdrop(mc.field_71466_p, text, x, y, RenderUtils.clampAlpha(a));
            GlStateManager.func_179147_l();
            GlStateManager.func_179120_a(770, 771, 1, 0);
            mc.field_71466_p.func_175065_a(text, x, y, RenderUtils.withAlpha(-1, RenderUtils.clampAlpha(a)), true);
            GlStateManager.func_179084_k();
         }
      }
   }

   @Override
   public void onUpdate() {
      if (!this.active()) {
         setShown(false);
      } else {
         MovingObjectPosition mop = BotCheck.rayTraceBlocks(45.0);
         if (mop != null && mop.field_72313_a == MovingObjectType.BLOCK && mop.field_178784_b == EnumFacing.UP) {
            double dist = mc.field_71439_g.field_70163_u - mop.func_178782_a().func_177956_o() - 1.0;
            if (dist < 4.0) {
               setShown(false);
            } else {
               if (fallFrom != 0.0 && mc.field_71439_g.field_70143_R > 0.0F) {
                  dist = fallFrom;
               } else {
                  fallFrom = dist = mc.field_71439_g.field_70163_u - mop.func_178782_a().func_177956_o() - 1.0;
               }

               double dmg = Math.floor(dist - 3.0);
               PotionEffect jump = mc.field_71439_g.func_70660_b(Potion.field_76430_j);
               if (jump != null && (dmg -= jump.func_76458_c() + 1) <= 0.0) {
                  setShown(false);
               } else {
                  PotionEffect res = mc.field_71439_g.func_70660_b(Potion.field_76429_m);
                  if (res != null) {
                     int n3 = res.func_76458_c() + 1;
                     dmg *= 1.0 - 0.2 * n3;
                     if ((dmg = (int)Math.floor(dmg)) <= 0.0) {
                        setShown(false);
                        return;
                     }
                  }

                  ItemStack boots = mc.field_71439_g.func_71124_b(1);
                  int lvl;
                  if (boots != null && (lvl = EnchantmentHelper.func_77506_a(Enchantment.field_180309_e.field_77352_x, boots)) > 0) {
                     double d = (6 + lvl * lvl) * 2.5 / 3.0;
                     int n = (int)Math.floor(d);
                     if (n > 20) {
                        n = 20;
                     }

                     int n4 = n / 2;
                     if (n4 > 0) {
                        dmg *= 1.0 - n4 / 25.0;
                     }

                     dmg = (int)Math.ceil(dmg) - 1;
                     if (dmg <= 0.0) {
                        setShown(false);
                        return;
                     }
                  }

                  char c = color(dmg);
                  sb.setLength(0);
                  sb.append('§');
                  sb.append(c);
                  if (showDistance.isToggled()) {
                     sb.append((int)dist);
                  }

                  if (showDamage.isToggled()) {
                     if (sb.length() > 0) {
                        sb.append(' ');
                     }

                     boolean override = overrideHealthFormat.isToggled();
                     if (!override && !SettingsModule.healthAsHearts.isToggled()) {
                        sb.append((int)dmg);
                     } else {
                        sb.append(SliderSetting.formatNumber(Strings.round(dmg / 2.0, 1)));
                     }

                     if (override || SettingsModule.heartSymbol.isToggled()) {
                        Strings.heart(sb);
                     }
                  }

                  if (showRemainingHealth.isToggled()) {
                     if (sb.length() > 0) {
                        sb.append(' ');
                        sb.append('§');
                        sb.append(c);
                     }

                     double left = Math.max(0.0, 20.0 - dmg);
                     boolean override = overrideHealthFormat.isToggled();
                     if (!override && !SettingsModule.healthAsHearts.isToggled()) {
                        sb.append((int)left);
                     } else {
                        sb.append(SliderSetting.formatNumber(Strings.round(left / 2.0, 1)));
                     }

                     if (override || SettingsModule.heartSymbol.isToggled()) {
                        Strings.heart(sb);
                     }
                  }

                  text = sb.toString();
                  halfWidth = mc.field_71466_p.func_78256_a(text) / 2 + 1;
                  setShown(true);
               }
            }
         } else {
            setShown(false);
         }
      }
   }

   private boolean active() {
      if (mc.field_71439_g.field_70125_A < 55.0F) {
         return false;
      } else if (disableWhileFlying.isToggled() && mc.field_71439_g.field_71075_bZ.field_75101_c) {
         return false;
      } else {
         return onlyWhileSneaking.isToggled() && !mc.field_71439_g.func_70093_af() ? false : showDamage.isToggled() || showDistance.isToggled();
      }
   }

   private static void setShown(boolean b) {
      if (b) {
         if (!shown) {
            shown = true;
            shownAt = System.currentTimeMillis();
         }
      } else if (shown) {
         shown = false;
         hiddenAt = System.currentTimeMillis();
      }
   }

   private static char color(double d) {
      float f = Strings.health((EntityLivingBase)mc.field_71439_g);
      if (d >= f) {
         return 'c';
      } else if (d >= f * 0.6) {
         return '6';
      } else {
         return (char)(d >= f * 0.3 ? 'e' : 'a');
      }
   }
}
