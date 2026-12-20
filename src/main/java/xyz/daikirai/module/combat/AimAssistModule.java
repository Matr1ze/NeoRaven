package xyz.daikirai.module.combat;

import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.MathHelper;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.MovingObjectPosition.MovingObjectType;
import org.lwjgl.input.Mouse;
import xyz.daikirai.client.BotCheck;
import xyz.daikirai.client.Friends;
import xyz.daikirai.client.Hypixel;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.module.world.AntiBotModule;
import xyz.daikirai.util.PlayerUtils;
import xyz.daikirai.util.RotationManager;
import xyz.daikirai.util.RotationUtils;

public class AimAssistModule extends Module {
   public static AimAssistModule instance;
   public static SliderSetting speed;
   public static SliderSetting fov;
   public static SliderSetting range;
   public static ButtonSetting rotateYaw;
   public static ButtonSetting rotatePitch;
   public static ButtonSetting aimInvis;
   public static ButtonSetting aimMobs;
   public static ButtonSetting aimThroughBlocks;
   public static ButtonSetting clickAim;
   public static ButtonSetting ignoreTeammates;
   public static ButtonSetting silentAim;
   public static ButtonSetting stopOnTarget;
   public static ButtonSetting stopWhenBreaking;
   public static ButtonSetting weaponOnly;
   public static EntityLivingBase target;
   private static float[] silentRotation;
   private static double rangeSq;
   public static boolean snap;

   public AimAssistModule(int key) {
      super("AimAssist", Category.combat, key);
      instance = this;
   }

   @Override
   public void link() {
      speed = (SliderSetting)ModuleManager.setting(this, "Speed");
      fov = (SliderSetting)ModuleManager.setting(this, "FOV");
      range = (SliderSetting)ModuleManager.setting(this, "Range");
      rotateYaw = (ButtonSetting)ModuleManager.setting(this, "Rotate yaw");
      rotatePitch = (ButtonSetting)ModuleManager.setting(this, "Rotate pitch");
      aimInvis = (ButtonSetting)ModuleManager.setting(this, "Aim invis");
      aimMobs = (ButtonSetting)ModuleManager.setting(this, "Aim mobs");
      aimThroughBlocks = (ButtonSetting)ModuleManager.setting(this, "Aim through blocks");
      clickAim = (ButtonSetting)ModuleManager.setting(this, "Click aim");
      ignoreTeammates = (ButtonSetting)ModuleManager.setting(this, "Ignore teammates");
      silentAim = (ButtonSetting)ModuleManager.setting(this, "Silent aim");
      stopOnTarget = (ButtonSetting)ModuleManager.setting(this, "Stop on target");
      stopWhenBreaking = (ButtonSetting)ModuleManager.setting(this, "Stop when breaking");
      weaponOnly = (ButtonSetting)ModuleManager.setting(this, "Weapon only");
   }

   @Override
   public boolean overrideMouseOver() {
      if (!silentAim.enabled) {
         return false;
      }

      silentRotation = aim(RotationManager.lastYaw, RotationManager.lastPitch);
      if (silentRotation == null) {
         return false;
      }

      Minecraft mc = Minecraft.func_71410_x();
      mc.field_71476_x = BotCheck.rayTrace(
         target,
         PlayerUtils.attackReach(),
         mc.field_71439_g.field_70165_t,
         mc.field_71439_g.field_70163_u,
         mc.field_71439_g.field_70161_v,
         silentRotation[0],
         silentRotation[1]
      );
      return true;
   }

   @Override
   public float[] getRotations(float yaw, float pitch) {
      if (silentAim.enabled && silentRotation != null) {
         float[] r = new float[2];
         if (rotateYaw.enabled) {
            r[0] = silentRotation[0];
         }

         if (rotatePitch.enabled) {
            r[1] = silentRotation[1];
         }

         silentRotation = null;
         return r;
      } else {
         return null;
      }
   }

   private static float[] aim(float lastYaw, float lastPitch) {
      Minecraft mc = Minecraft.func_71410_x();
      if (mc.field_71462_r != null || !mc.field_71415_G) {
         target = null;
         return null;
      }

      if (weaponOnly.enabled && !PlayerUtils.holdingWeapon()) {
         target = null;
         return null;
      }

      if (clickAim.enabled && !PlayerUtils.isClicking()) {
         target = null;
         return null;
      }

      if (stopWhenBreaking.enabled && mc.field_71439_g.field_71075_bZ.field_75099_e && Mouse.isButtonDown(0)) {
         MovingObjectPosition m = silentAim.enabled ? BotCheck.rayTraceBlocks(mc.field_71442_b.func_78749_i() ? 6.0 : 3.0) : mc.field_71476_x;
         if (m != null && m.field_72313_a == MovingObjectType.BLOCK) {
            target = null;
            return null;
         }
      }

      if ((target = findTarget()) == null) {
         return null;
      }

      if (stopOnTarget.enabled && mc.field_71476_x != null && mc.field_71476_x.field_72308_g == target) {
         return null;
      }

      if (speed.getInput() != speed.getMax() && !snap) {
         float baseYaw;
         float basePitch;
         if (silentAim.enabled) {
            baseYaw = lastYaw;
            basePitch = lastPitch;
         } else {
            baseYaw = mc.field_71439_g.field_70177_z;
            basePitch = mc.field_71439_g.field_70125_A;
         }

         float[] to = RotationUtils.toEntityBox(target);
         float dyaw = MathHelper.func_76142_g(to[0] - baseYaw);
         float dpitch = to[1] - basePitch;
         double s = speed.getInput() / 100.0;
         double rate = 0.3 + 14.7 * (s * s);
         double ay = Math.abs(dyaw);
         double ap = Math.abs(dpitch);
         double near = Math.min(1.0, ay / Math.max(10.0, fov.getInput()));
         double step = rate * (0.3 + (5 + (int)(3.0 * Math.random())) * near);
         double ky = ay / Math.max(1.0E-6, step);
         double kp = ap / Math.max(1.0E-6, step);
         double k = Math.max(1.0, Math.max(ky, kp));
         float my = (float)Math.copySign(Math.min(ay, ay / k), dyaw);
         float mp = (float)Math.copySign(Math.min(ap, ap / k), dpitch);
         float yaw = baseYaw + my;
         float pitch = RotationUtils.clampPitch(basePitch + mp);
         return RotationUtils.fixSensitivity(yaw, pitch, lastYaw, lastPitch, true);
      } else {
         snap = false;
         return RotationUtils.toEntityFixed(target, lastYaw, lastPitch);
      }
   }

   @Override
   public void guiUpdate() {
      rangeSq = range.getInput() * range.getInput();
   }

   @Override
   public void onUpdate() {
      Minecraft mc = Minecraft.func_71410_x();
      float[] r;
      if (!silentAim.enabled && (r = aim(RotationManager.lastYaw, RotationManager.lastPitch)) != null) {
         if (rotateYaw.enabled) {
            mc.field_71439_g.field_70177_z = r[0];
         }

         if (rotatePitch.enabled) {
            mc.field_71439_g.field_70125_A = r[1];
         }
      }
   }

   @Override
   public Entity getTarget() {
      return target;
   }

   @Override
   public void onDisable() {
      target = null;
      snap = false;
   }

   private static EntityLivingBase findTarget() {
      Minecraft mc = Minecraft.func_71410_x();
      double halfFov = fov.getInput() / 2.0;
      double best = 999.0;
      EntityLivingBase found = null;

      for (Entity entity : mc.field_71441_e.field_72996_f) {
         if (entity instanceof EntityLivingBase) {
            EntityLivingBase e = (EntityLivingBase)entity;
            if (e != mc.field_71439_g
               && e.field_70725_aQ == 0
               && (aimInvis.enabled || !PlayerUtils.isInvisibleUnarmoured(e))
               && !AntiBotModule.ignored(e)
               && !(mc.field_71439_g.func_70068_e(e) > rangeSq)) {
               double angle = Math.abs(
                  MathHelper.func_76138_g(
                     RotationUtils.yawBetween(mc.field_71439_g.field_70165_t, mc.field_71439_g.field_70161_v, e.field_70165_t, e.field_70161_v)
                        - mc.field_71439_g.field_70177_z
                  )
               );
               if (!(angle > halfFov)) {
                  if (e instanceof EntityPlayer) {
                     EntityPlayer p = (EntityPlayer)e;
                     if (Friends.isFriend(p.func_70005_c_()) || BotCheck.isBot(p) || ignoreTeammates.enabled && Hypixel.sameTeam(p)) {
                        continue;
                     }
                  } else if (!aimMobs.enabled || !PlayerUtils.matches(e, 1) || Hypixel.sameTeam(e)) {
                     continue;
                  }

                  if ((aimThroughBlocks.enabled || RotationUtils.canSee(e)) && (best == 999.0 || angle < best)) {
                     best = angle;
                     found = e;
                  }
               }
            }
         }
      }

      return found;
   }
}
