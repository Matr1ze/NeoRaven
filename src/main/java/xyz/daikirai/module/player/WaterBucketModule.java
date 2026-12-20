package xyz.daikirai.module.player;

import net.minecraft.client.Minecraft;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.MovingObjectPosition.MovingObjectType;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.util.PlayerUtils;

public class WaterBucketModule extends Module {
   public static WaterBucketModule instance;
   public static SliderSetting minimumFallDistance;
   public static ButtonSetting pickupWater;
   public static ButtonSetting silentAim;
   public static ButtonSetting switchToItem;
   private static long stage;
   private static long placedAt;
   private static float aimPitch;

   public WaterBucketModule(int key) {
      super("Water Bucket", Category.player, key);
      instance = this;
   }

   @Override
   public void link() {
      minimumFallDistance = (SliderSetting)ModuleManager.setting(this, "Minimum fall distance");
      pickupWater = (ButtonSetting)ModuleManager.setting(this, "Pickup water");
      silentAim = (ButtonSetting)ModuleManager.setting(this, "Silent aim");
      switchToItem = (ButtonSetting)ModuleManager.setting(this, "Switch to item");
   }

   private static boolean holding(Item item) {
      ItemStack s = Minecraft.func_71410_x().field_71439_g.func_70694_bm();
      return s != null && s.func_77973_b() == item;
   }

   private static MovingObjectPosition target() {
      Minecraft mc = Minecraft.func_71410_x();
      MovingObjectPosition m = PlayerUtils.rayTraceBlocks(
         mc.field_71442_b.func_78757_d(), mc.field_71439_g.field_70177_z, silentAim.enabled ? aimPitch : mc.field_71439_g.field_70125_A
      );
      return m != null && m.field_72313_a == MovingObjectType.BLOCK && m.field_178784_b == EnumFacing.UP ? m : null;
   }

   private static void use(MovingObjectPosition m) {
      Minecraft mc = Minecraft.func_71410_x();
      mc.field_71442_b
         .func_178890_a(mc.field_71439_g, mc.field_71441_e, mc.field_71439_g.func_70694_bm(), m.func_178782_a(), m.field_178784_b, m.field_72307_f);
      mc.field_71442_b.func_78769_a(mc.field_71439_g, mc.field_71441_e, mc.field_71439_g.func_70694_bm());
   }

   private static double minFall() {
      PotionEffect e = Minecraft.func_71410_x().field_71439_g.func_70660_b(Potion.field_76430_j);
      return minimumFallDistance.getInput() - 1.5 + (e == null ? 0 : e.func_76458_c() + 1);
   }

   @Override
   public void onPreUpdate() {
      Minecraft mc = Minecraft.func_71410_x();
      if (!mc.func_147113_T()) {
         if (stage == 1L) {
            boolean reset = false;
            if (!mc.field_71439_g.field_70122_E) {
               if (Math.abs(System.currentTimeMillis() - placedAt) > 500L) {
                  reset = true;
               }
            } else {
               if (pickupWater.enabled && holding(Items.field_151133_ar)) {
                  MovingObjectPosition m = target();
                  if (m != null) {
                     use(m);
                     stage = !silentAim.enabled ? 0L : 2L;
                  }
               }

               if (stage != 2L) {
                  reset = true;
               }
            }

            if (reset) {
               stage = 0L;
               aimPitch = 0.0F;
            }
         } else if (stage == 2L) {
            stage = 0L;
            aimPitch = 0.0F;
         } else if (stage == 0L && aimPitch != 0.0F && PlayerUtils.inLiquid()) {
            aimPitch = 0.0F;
         } else {
            if (!mc.field_71439_g.field_71075_bZ.field_75100_b
               && !mc.field_71439_g.field_71075_bZ.field_75098_d
               && !mc.field_71439_g.field_70122_E
               && !(mc.field_71439_g.field_70143_R < minFall())) {
               int slot = waterSlot();
               if (slot != -1) {
                  if (!silentAim.enabled) {
                     if (mc.field_71439_g.field_70125_A < 77.0F) {
                        return;
                     }
                  } else if (aimPitch == 0.0F) {
                     if (PlayerUtils.heightAboveGround() > 1.0) {
                        aimPitch = mc.field_71439_g.field_71158_b.field_78900_b != 1.0F ? 90.0F : 81 + (int)(3.0 * Math.random());
                     }

                     return;
                  }

                  long now = System.currentTimeMillis();
                  if (Math.abs(now - placedAt) >= 500L) {
                     MovingObjectPosition m = target();
                     if (m == null) {
                        return;
                     }

                     if (holding(Items.field_151131_as) || switchToItem.enabled && select(slot)) {
                        placedAt = now;
                        use(m);
                        stage = 1L;
                        return;
                     }

                     aimPitch = 0.0F;
                  }

                  return;
               }
            }

            if (aimPitch != 0.0F) {
               stage = 0L;
               aimPitch = 0.0F;
            }
         }
      }
   }

   @Override
   public void onDisable() {
      stage = 0L;
      placedAt = 0L;
      aimPitch = 0.0F;
   }

   @Override
   public float[] getRotations(float yaw, float pitch) {
      return aimPitch != 0.0F ? new float[]{Minecraft.func_71410_x().field_71439_g.field_70177_z, aimPitch} : null;
   }

   private static int waterSlot() {
      Minecraft mc = Minecraft.func_71410_x();

      for (int i = 0; i < InventoryPlayer.func_70451_h(); i++) {
         ItemStack s = mc.field_71439_g.field_71071_by.func_70301_a(i);
         if (s != null && s.func_77973_b() == Items.field_151131_as) {
            return i;
         }
      }

      return -1;
   }

   private static boolean select(int n) {
      if (n != -1) {
         Minecraft.func_71410_x().field_71439_g.field_71071_by.field_70461_c = n;
         return true;
      } else {
         return false;
      }
   }
}
