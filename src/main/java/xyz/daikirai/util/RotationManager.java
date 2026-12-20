package xyz.daikirai.util;

import net.minecraft.client.Minecraft;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.MathHelper;
import xyz.daikirai.hook.Hooks;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.SettingsModule;
import xyz.daikirai.module.player.ChestAuraModule;
import xyz.daikirai.script.ScriptEvents;
import xyz.daikirai.script.ScriptManager;

public final class RotationManager {
   private static final Minecraft mc = Minecraft.func_71410_x();
   public static RotationSource source;
   public static boolean rotating;
   public static boolean wasRotating;
   public static float serverYaw;
   public static float serverPitch;
   public static float lastYaw;
   public static float lastPitch;
   public static float previousPitch;
   public static float playerYawAtSend;
   public static Float smoothYaw;
   private static final RotationManager.Provider[] PROVIDERS = new RotationManager.Provider[]{
      new RotationManager.Provider("Freecam", false, RotationSource.FREECAM),
      new RotationManager.Provider("AutoBlockin", true, RotationSource.AUTOBLOCKIN),
      new RotationManager.Provider("Scaffold", false, RotationSource.SCAFFOLD),
      new RotationManager.Provider("Scaffold2", false, RotationSource.SCAFFOLD2),
      new RotationManager.Provider("Long Jump", false, RotationSource.LONGJUMP),
      new RotationManager.Provider("AutoLadder", false, RotationSource.AUTOLADDER),
      new RotationManager.Provider("Water Bucket", true, RotationSource.WATERBUCKET),
      new RotationManager.Provider("Displace", false, RotationSource.DISPLACE),
      new RotationManager.Provider("AimAssist", true, RotationSource.AIMASSIST),
      new RotationManager.Provider("NoSlow", false, RotationSource.NOSLOW),
      new RotationManager.Provider("BedAura", true, RotationSource.BEDAURA),
      new RotationManager.Provider("KillAura", false, RotationSource.KILLAURA),
      new RotationManager.Provider("KillAura2", false, RotationSource.KILLAURA2),
      new RotationManager.Provider("AutoRod", true, RotationSource.AUTOROD),
      new RotationManager.Provider("AutoRodNew", true, RotationSource.AUTORODNEW),
      new RotationManager.Provider("Velocity2", true, RotationSource.VELOCITY2),
      new RotationManager.Provider("AntiFireball", true, RotationSource.ANTIFIREBALL),
      new RotationManager.Provider("WoolWars", true, RotationSource.WOOLWARS),
      new RotationManager.Provider("InvMove", true, RotationSource.INVMANAGER),
      new RotationManager.Provider("45 Jump", true, RotationSource.JUMP45),
      new RotationManager.Provider("Bridge Assist", true, RotationSource.BRIDGEASSIST),
      new RotationManager.Provider("ChestAura", true, RotationSource.CHESTAURA)
   };
   public static boolean scaffold2NoMovementFix;
   public static boolean killAura2NoMovementFix;

   private RotationManager() {
   }

   public static float[] request(float yaw, float pitch) {
      for (RotationManager.Provider p : PROVIDERS) {
         Module m = p.needsEnabled ? ModuleManager.enabled(p.module) : ModuleManager.get(p.module);
         if (m != null) {
            float[] rotations = m.getRotations(yaw, pitch);
            if (rotations != null) {
               source = p.source;
               return rotations;
            }
         }
      }

      float[] rotations;
      if (ScriptManager.events != null && (rotations = ScriptEvents.rotations(yaw, pitch)) != null) {
         source = RotationSource.SCRIPT;
         return rotations;
      } else {
         return null;
      }
   }

   public static void set(float[] rotations) {
      serverYaw = rotations[0];
      serverPitch = rotations[1];
   }

   public static void setLast(float yaw, float pitch, float lastReportedPitch) {
      lastYaw = yaw;
      lastPitch = pitch;
      previousPitch = lastReportedPitch;
      playerYawAtSend = mc.field_71439_g.field_70177_z;
   }

   public static boolean remapMovementInput() {
      return movementFix() && (source != RotationSource.CHESTAURA || ChestAuraModule.instance.movementMode() != 1);
   }

   public static boolean movementFix() {
      if (source == RotationSource.CHESTAURA) {
         ChestAuraModule aura = ChestAuraModule.instance;
         return Hooks.movementFixSetting() && rotating && aura != null && aura.movementMode() != 2;
      } else {
         return !scaffold2NoMovementFix && !killAura2NoMovementFix ? Hooks.movementFixSetting() && rotating && source != null && source.movementFix : false;
      }
   }

   public static float movementYaw() {
      Float f = null;
      if (movementFix()) {
         f = serverYaw;
      } else {
         Module targetStrafe = ModuleManager.enabled("TargetStrafe");
         if (targetStrafe != null) {
            f = targetStrafe.getMovementYaw();
         }
      }

      if (ScriptManager.events != null) {
         Float f2 = ScriptEvents.movementYaw(f == null ? mc.field_71439_g.field_70177_z : f);
         if (f2 != null) {
            f = f2;
         }
      }

      return f == null ? mc.field_71439_g.field_70177_z : f;
   }

   private static Module scaffold() {
      Module m = ModuleManager.get("Scaffold");
      return m != null && m.isScaffolding() ? m : null;
   }

   public static float headPitch(EntityLivingBase entity, float partialTicks) {
      if (rotating) {
         Module scaffold = scaffold();
         if (scaffold != null) {
            FakeRotation mode = scaffold.fakeRotation();
            if (mode == FakeRotation.None) {
               return previousPitch + (serverPitch - previousPitch) * partialTicks;
            }

            if (mode == FakeRotation.Forward) {
               return entity.field_70127_C + (entity.field_70125_A - entity.field_70127_C) * partialTicks;
            }

            long l = System.currentTimeMillis() - scaffold.fakeRotationStart();
            long l2 = 140L;
            float f2 = Math.min((float)l / (float)l2, 1.0F);
            float f3 = 84.5F;
            return scaffold.fakeRotationStartPitch() + f2 * (f3 - scaffold.fakeRotationStartPitch());
         } else {
            return previousPitch + (serverPitch - previousPitch) * partialTicks;
         }
      } else {
         return entity.field_70127_C + (entity.field_70125_A - entity.field_70127_C) * partialTicks;
      }
   }

   public static void updateBody(float f) {
      Module scaffold = scaffold();
      if (scaffold != null) {
         FakeRotation mode = scaffold.fakeRotation();
         if (mode == FakeRotation.Smooth) {
            if (smoothYaw == null) {
               smoothYaw = mc.field_71439_g.field_70177_z;
            }

            float f3 = PlayerUtils.movementAngle() - 0.01F;
            float f2 = 0.4F;
            float f4 = f3 - smoothYaw;
            if ((f4 = (f4 + 180.0F) % 360.0F - 180.0F) < -180.0F) {
               f4 += 360.0F;
            } else if (f4 > 180.0F) {
               f4 -= 360.0F;
            }

            smoothYaw = smoothYaw + f4 * f2;
            f = smoothYaw;
         } else if (mode == FakeRotation.Forward) {
            f = mc.field_71439_g.field_70759_as;
         } else if (mode == FakeRotation.Spin) {
            long l = 750L;
            long l2 = System.currentTimeMillis() - scaffold.fakeRotationStart();
            f = mc.field_71439_g.field_70177_z + (float)(l2 % l) / (float)l * 360.0F;
         }
      }

      mc.field_71439_g.field_70759_as = f;
      if (SettingsModule.rotateBody != null && SettingsModule.rotateBody.isToggled()) {
         if (SettingsModule.fullBody.isToggled()) {
            mc.field_71439_g.field_70761_aq = f;
         } else {
            float f3 = MathHelper.func_76142_g(f - mc.field_71439_g.field_70761_aq);
            mc.field_71439_g.field_70761_aq += f3 * 0.3F;
            float f2 = MathHelper.func_76142_g(f - mc.field_71439_g.field_70761_aq);
            f2 = Math.max(-75.0F, Math.min(75.0F, f2));
            mc.field_71439_g.field_70761_aq = f - f2;
            if (f2 * f2 > 2500.0F) {
               mc.field_71439_g.field_70761_aq += f2 * 0.2F;
            }
         }
      }
   }

   private static final class Provider {
      final String module;
      final boolean needsEnabled;
      final RotationSource source;

      Provider(String module, boolean needsEnabled, RotationSource source) {
         this.module = module;
         this.needsEnabled = needsEnabled;
         this.source = source;
      }
   }
}
