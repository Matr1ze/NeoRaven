package xyz.daikirai.module.combat;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityItemFrame;
import net.minecraft.init.Blocks;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.BlockPos;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import net.minecraftforge.client.event.MouseEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import xyz.daikirai.client.BotCheck;
import xyz.daikirai.client.Chat;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.util.MathUtils;
import xyz.daikirai.util.PlayerUtils;

public class ReachModule extends Module {
   public static ReachModule instance;
   public static SliderSetting min;
   public static SliderSetting max;
   public static ButtonSetting weaponOnly;
   public static ButtonSetting movingOnly;
   public static ButtonSetting sprintOnly;
   public static ButtonSetting hitThroughBlocks;

   public ReachModule(int key) {
      super("Reach", Category.combat, key);
      instance = this;
   }

   @Override
   public void link() {
      min = (SliderSetting)ModuleManager.setting(this, "Min");
      max = (SliderSetting)ModuleManager.setting(this, "Max");
      weaponOnly = (ButtonSetting)ModuleManager.setting(this, "Weapon only");
      movingOnly = (ButtonSetting)ModuleManager.setting(this, "Moving only");
      sprintOnly = (ButtonSetting)ModuleManager.setting(this, "Sprint only");
      hitThroughBlocks = (ButtonSetting)ModuleManager.setting(this, "Hit through blocks");
   }

   @Override
   public void guiUpdate() {
      SliderSetting.order(min, max);
   }

   @SubscribeEvent
   public void onMouse(MouseEvent e) {
      if (e.buttonstate && e.button >= 0 && Chat.inWorld() && !AutoClickerModule.clickingLeft()) {
         pick(true);
      }
   }

   @Override
   public boolean overrideMouseOver() {
      return pick(false);
   }

   public static boolean pick(boolean fromClick) {
      Minecraft mc = Minecraft.func_71410_x();
      if (fromClick || instance != null && instance.isEnabled()) {
         if (weaponOnly.enabled && !PlayerUtils.holdingWeapon()) {
            return false;
         }

         if (movingOnly.enabled && !PlayerUtils.isMoving()) {
            return false;
         }

         if (sprintOnly.enabled && !mc.field_71439_g.func_70051_ag()) {
            return false;
         }

         if (!hitThroughBlocks.enabled && mc.field_71476_x != null) {
            BlockPos p = mc.field_71476_x.func_178782_a();
            if (p != null && mc.field_71441_e.func_180495_p(p).func_177230_c() != Blocks.field_150350_a) {
               return false;
            }
         }

         Object[] hit = rayTrace(MathUtils.randomBetween(min, max));
         if (hit == null) {
            return false;
         }

         Entity entity = (Entity)hit[0];
         mc.field_71476_x = new MovingObjectPosition(entity, (Vec3)hit[1]);
         mc.field_147125_j = entity;
         return true;
      } else {
         return false;
      }
   }

   public static Object[] rayTrace(double d) {
      Minecraft mc = Minecraft.func_71410_x();
      Entity viewer = mc.func_175606_aa();
      Entity found = null;
      if (viewer == null) {
         return null;
      }

      mc.field_71424_I.func_76320_a("pick");
      Vec3 eyes = viewer.func_174824_e(1.0F);
      Vec3 look = BotCheck.look(mc.field_71439_g.field_70177_z, mc.field_71439_g.field_70125_A);
      Vec3 end = eyes.func_72441_c(look.field_72450_a * d, look.field_72448_b * d, look.field_72449_c * d);
      Vec3 hitVec = null;
      List<Entity> list = mc.field_71441_e
         .func_72839_b(
            viewer, viewer.func_174813_aQ().func_72321_a(look.field_72450_a * d, look.field_72448_b * d, look.field_72449_c * d).func_72314_b(1.0, 1.0, 1.0)
         );
      double best = d;

      for (Entity e : list) {
         if (e.func_70067_L()) {
            float f = e.func_70111_Y();
            AxisAlignedBB box = e.func_174813_aQ().func_72314_b(f, f, f);
            MovingObjectPosition mop = box.func_72327_a(eyes, end);
            if (box.func_72318_a(eyes)) {
               if (0.0 < best || best == 0.0) {
                  found = e;
                  hitVec = mop == null ? eyes : mop.field_72307_f;
                  best = 0.0;
               }
            } else {
               double dist;
               if (mop != null && ((dist = eyes.func_72438_d(mop.field_72307_f)) < best || best == 0.0)) {
                  if (e == viewer.field_70154_o) {
                     if (best == 0.0) {
                        found = e;
                        hitVec = mop.field_72307_f;
                     }
                  } else {
                     found = e;
                     hitVec = mop.field_72307_f;
                     best = dist;
                  }
               }
            }
         }
      }

      if (best < d && !(found instanceof EntityLivingBase) && !(found instanceof EntityItemFrame)) {
         found = null;
      }

      mc.field_71424_I.func_76319_b();
      return found != null && hitVec != null ? new Object[]{found, hitVec} : null;
   }
}
