package xyz.daikirai.module.combat;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.network.play.server.S12PacketEntityVelocity;
import net.minecraft.potion.Potion;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.MathHelper;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import net.minecraftforge.client.event.MouseEvent;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.Setting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.util.PlayerUtils;
import xyz.daikirai.util.RotationUtils;

final class Velocity2Amunix {
   private static final Minecraft mc = Minecraft.func_71410_x();
   private static final int MODE_HYPIXEL = 0;
   private static final int MODE_VANILLA = 1;
   private static final int MODE_CANCEL = 2;
   private static final int TARGET_SMART = 0;
   private static final double ATTACK_RANGE = 3.0;
   private static final double AIR_PUSH_RANGE = 11.0;
   private final Velocity2Module parent;
   final SliderSetting mode;
   final SliderSetting motionXZ;
   final SliderSetting motionY;
   final ButtonSetting buffer;
   final SliderSetting bufferTicks;
   final ButtonSetting bufferUntilGround;
   final ButtonSetting airPush;
   final ButtonSetting attackReduce;
   final ButtonSetting jumpReset;
   final SliderSetting jumpTarget;
   private boolean handleVelocity;
   private int ticksSinceVelocity = -1;
   private int attackCount = -1;
   private boolean buffering;
   private S12PacketEntityVelocity buffered;
   private int bufferElapsed;
   private float[] jumpRotation;
   private float jumpDifference;
   private boolean needHandleRotation;
   private boolean jumping;
   private boolean wasSprinting;
   private long lastSyntheticAttack;

   Velocity2Amunix(Velocity2Module parent, List<Setting> target) {
      this.parent = parent;
      this.mode = new SliderSetting("Mode", "", "", 0.0, 0.0, 2.0, 1.0, new String[]{"Hypixel", "Vanilla", "Cancel"}, null);
      this.motionXZ = new SliderSetting("Motion XZ", "", "%", 0.0, 0.0, 100.0, 1.0, null, null);
      this.motionY = new SliderSetting("Motion Y", "", "%", 0.0, 0.0, 100.0, 1.0, null, null);
      this.buffer = new ButtonSetting("Buffer", true);
      this.bufferTicks = new SliderSetting("Buffer ticks", "", "t", 2.0, 1.0, 20.0, 1.0, null, null);
      this.bufferUntilGround = new ButtonSetting("Buffer until ground", false);
      this.airPush = new ButtonSetting("AirPush", true);
      this.attackReduce = new ButtonSetting("AttackReduce", true);
      this.jumpReset = new ButtonSetting("JumpReset", true);
      this.jumpTarget = new SliderSetting("JumpReset target", "", "", 0.0, 0.0, 1.0, 1.0, new String[]{"Smart", "Opposite"}, null);
      target.add(this.mode);
      target.add(this.motionXZ);
      target.add(this.motionY);
      target.add(this.buffer);
      target.add(this.bufferTicks);
      target.add(this.bufferUntilGround);
      target.add(this.airPush);
      target.add(this.attackReduce);
      target.add(this.jumpReset);
      target.add(this.jumpTarget);
   }

   int modeIndex() {
      return (int)Math.round(this.mode.getInput());
   }

   boolean jumpResetOn() {
      return this.jumpReset.isToggled();
   }

   boolean holding() {
      return this.buffering;
   }

   int delayRemaining() {
      return !this.buffering ? 0 : Math.max(0, (int)Math.round(this.bufferTicks.getInput()) - this.bufferElapsed);
   }

   String info() {
      int mode = this.modeIndex();
      if (mode == 1) {
         return "Vanilla " + (int)this.motionXZ.getInput() + "% " + (int)this.motionY.getInput() + "%";
      } else {
         return mode == 2 ? "Cancel" : "Hypixel";
      }
   }

   void reset() {
      this.handleVelocity = false;
      this.ticksSinceVelocity = -1;
      this.attackCount = -1;
      this.buffering = false;
      this.buffered = null;
      this.bufferElapsed = -1;
      this.jumpRotation = null;
      this.jumpDifference = 0.0F;
      this.needHandleRotation = false;
      this.jumping = false;
   }

   boolean onVelocity(S12PacketEntityVelocity packet) {
      if (mc.field_71439_g == null) {
         return true;
      }

      int mode = this.modeIndex();
      double x = packet.func_149411_d() / 8000.0;
      double y = packet.func_149410_e() / 8000.0;
      double z = packet.func_149409_f() / 8000.0;
      if (mode == 2) {
         return false;
      }

      if (mode == 1) {
         double scaleH = this.motionXZ.getInput() / 100.0;
         double scaleV = this.motionY.getInput() / 100.0;
         mc.field_71439_g.field_70159_w = x * scaleH;
         mc.field_71439_g.field_70181_x = y * scaleV;
         mc.field_71439_g.field_70179_y = z * scaleH;
         return false;
      }

      if (!(y <= 0.0)
         && !(Math.hypot(x, z) < 0.1)
         && !mc.field_71439_g.func_70617_f_()
         && !mc.field_71439_g.func_70090_H()
         && !mc.field_71439_g.func_180799_ab()) {
         this.attackCount = reduceTicks(packet.func_149411_d(), packet.func_149409_f());
         if (this.buffer.isToggled()) {
            this.buffered = packet;
            this.buffering = true;
            this.bufferElapsed = 0;
            return false;
         } else {
            this.beginWindow(x, z);
            return true;
         }
      } else {
         return true;
      }
   }

   private static int reduceTicks(int motionX, int motionZ) {
      double knockback = Math.hypot(motionX, motionZ);
      double ticks = 4.08163E-4 * knockback + 0.7142857;
      int result = (int)Math.round(ticks);
      return Math.max(1, Math.min(5, result));
   }

   private void beginWindow(double x, double z) {
      this.handleVelocity = true;
      this.ticksSinceVelocity = 0;
      if (this.jumpResetOn()) {
         this.computeJumpRotation(x, z);
      }
   }

   private void apply(S12PacketEntityVelocity packet) {
      mc.field_71439_g.field_70159_w = packet.func_149411_d() / 8000.0;
      mc.field_71439_g.field_70181_x = packet.func_149410_e() / 8000.0;
      mc.field_71439_g.field_70179_y = packet.func_149409_f() / 8000.0;
   }

   void tick() {
      if (mc.field_71439_g == null) {
         this.reset();
      } else {
         this.wasSprinting = mc.field_71439_g.func_70051_ag();
         if (this.ticksSinceVelocity >= 0) {
            this.ticksSinceVelocity++;
            if (this.ticksSinceVelocity >= 10) {
               this.ticksSinceVelocity = -1;
               this.handleVelocity = false;
            }

            if (this.attackCount >= 0 && this.ticksSinceVelocity >= this.attackCount) {
               this.handleVelocity = false;
            }
         }

         if (this.buffering) {
            this.bufferElapsed++;
            int max = (int)Math.round(this.bufferTicks.getInput());
            boolean delayTillGround = this.bufferUntilGround.isToggled() && !scaffolding();
            boolean sprinting = mc.field_71439_g.func_70051_ag();
            boolean cantSprint = this.cantSprint();
            boolean ready = delayTillGround
               ? this.bufferElapsed >= max || mc.field_71439_g.field_70122_E || cantSprint
               : this.bufferElapsed >= max || sprinting || cantSprint;
            if (ready || mc.field_71439_g.field_70128_L) {
               S12PacketEntityVelocity packet = this.buffered;
               this.buffering = false;
               this.buffered = null;
               this.bufferElapsed = -1;
               if (packet != null) {
                  this.apply(packet);
                  this.beginWindow(packet.func_149411_d() / 8000.0, packet.func_149409_f() / 8000.0);
               }
            }
         }
      }
   }

   private static boolean scaffolding() {
      Module scaffold = ModuleManager.enabled("Scaffold");
      return scaffold != null ? true : ModuleManager.enabled("Scaffold2") != null;
   }

   private boolean cantSprint() {
      return mc.field_71439_g == null
         ? true
         : mc.field_71439_g.func_70644_a(Potion.field_76440_q)
            || mc.field_71439_g.func_70644_a(Potion.field_76421_d)
            || mc.field_71439_g.func_70093_af()
            || mc.field_71439_g.func_70115_ae()
            || mc.field_71439_g.func_71024_bL().func_75116_a() <= 6 && !mc.field_71439_g.field_71075_bZ.field_75101_c;
   }

   void onMouse(MouseEvent event) {
      if (mc.field_71439_g != null && mc.field_71462_r == null) {
         if (event.button == 0 && event.buttonstate && this.handleVelocity) {
            if (mc.field_71439_g.func_70051_ag() || this.wasSprinting) {
               if (this.attackLocked()) {
                  EntityPlayer raycast = this.raycastPlayer(3.0);
                  if (raycast != null) {
                     if (this.attackReduce.isToggled()) {
                        event.setCanceled(true);
                        PlayerUtils.attack(raycast, false);
                        mc.field_71439_g.func_71038_i();
                        mc.field_71439_g.field_70159_w *= 0.6;
                        mc.field_71439_g.field_70179_y *= 0.6;
                        mc.field_71439_g.func_70031_b(false);
                     }
                  } else if (this.airPush.isToggled()) {
                     EntityPlayer far = this.closestFarPlayer(11.0);
                     if (far != null) {
                        event.setCanceled(true);
                        PlayerUtils.attack(far, false);
                        mc.field_71439_g.func_71038_i();
                        mc.field_71439_g.field_70159_w *= 0.6;
                        mc.field_71439_g.field_70179_y *= 0.6;
                     }
                  }
               }
            }
         }
      }
   }

   private boolean attackLocked() {
      long now = System.currentTimeMillis();
      if (now - this.lastSyntheticAttack < 45L) {
         return false;
      }

      this.lastSyntheticAttack = now;
      return true;
   }

   private EntityPlayer raycastPlayer(double range) {
      Vec3 eyes = mc.field_71439_g.func_174824_e(1.0F);
      Vec3 look = mc.field_71439_g.func_70676_i(1.0F);
      Vec3 end = eyes.func_72441_c(look.field_72450_a * range, look.field_72448_b * range, look.field_72449_c * range);
      MovingObjectPosition block = mc.field_71441_e.func_147447_a(eyes, end, false, false, false);
      double blockDistance = block == null ? Double.MAX_VALUE : eyes.func_72438_d(block.field_72307_f);
      EntityPlayer best = null;
      double bestDistance = Double.MAX_VALUE;
      AxisAlignedBB search = mc.field_71439_g.func_174813_aQ().func_72314_b(range, range, range);

      for (Object object : mc.field_71441_e.func_72839_b(mc.field_71439_g, search)) {
         if (object instanceof EntityPlayer && object != mc.field_71439_g) {
            EntityPlayer player = (EntityPlayer)object;
            if (!player.field_70128_L && player.field_70725_aQ == 0) {
               AxisAlignedBB box = player.func_174813_aQ().func_72314_b(0.1, 0.1, 0.1);
               MovingObjectPosition hit = box.func_72327_a(eyes, end);
               if (hit != null) {
                  double distance = eyes.func_72438_d(hit.field_72307_f);
                  if (!(distance > range) && !(distance > blockDistance) && !(distance >= bestDistance)) {
                     bestDistance = distance;
                     best = player;
                  }
               }
            }
         }
      }

      return best;
   }

   private EntityPlayer closestFarPlayer(double minimum) {
      EntityPlayer best = null;
      double bestDistance = Double.MAX_VALUE;

      for (Object object : mc.field_71441_e.field_73010_i) {
         EntityPlayer player = (EntityPlayer)object;
         if (player != mc.field_71439_g && !player.field_70128_L && player.field_70725_aQ == 0) {
            double distance = mc.field_71439_g.func_70032_d(player);
            if (distance >= minimum && distance < bestDistance) {
               bestDistance = distance;
               best = player;
            }
         }
      }

      return best;
   }

   float[] rotations(float yaw, float pitch) {
      if (this.jumpResetOn() && this.needHandleRotation && this.jumpRotation != null && mc.field_71439_g != null) {
         this.needHandleRotation = false;
         return mc.field_71439_g.field_70122_E && !(Math.abs(this.jumpDifference) > 45.0F) ? new float[]{this.jumpRotation[0], this.jumpRotation[1]} : null;
      } else {
         return null;
      }
   }

   void postInput() {
      if (mc.field_71439_g != null) {
         if (this.handleVelocity && (this.airPush.isToggled() || this.attackReduce.isToggled())) {
            PlayerUtils.setForward(1.0F);
         }

         if (this.jumpResetOn()) {
            if (this.ticksSinceVelocity >= 0 && this.ticksSinceVelocity < 4 && !(Math.abs(this.jumpDifference) > 45.0F)) {
               if (mc.field_71439_g.field_70122_E) {
                  this.jumping = true;
                  PlayerUtils.setJump(true);
               }

               if (this.jumping && this.jumpRotation != null) {
                  float[] movement = movementInput(this.jumpRotation[0], this.jumpDifference);
                  if (movement[0] != 0.0F) {
                     PlayerUtils.setForward(movement[0]);
                  }

                  if (movement[1] != 0.0F) {
                     PlayerUtils.setStrafe(movement[1]);
                  }
               }
            } else {
               this.jumping = false;
            }
         }
      }
   }

   private void computeJumpRotation(double velocityX, double velocityZ) {
      double length = Math.hypot(velocityX, velocityZ);
      if (length < 1.0E-4) {
         this.jumpRotation = null;
         this.jumpDifference = 0.0F;
         this.needHandleRotation = false;
      } else {
         Vec3 eyes = mc.field_71439_g.func_174824_e(1.0F);
         double awayX = -velocityX / length;
         double awayZ = -velocityZ / length;
         Vec3 awayPoint = new Vec3(mc.field_71439_g.field_70165_t + awayX, mc.field_71439_g.field_70163_u, mc.field_71439_g.field_70161_v + awayZ);
         float[] away = RotationUtils.toVec(awayPoint);
         float targetYaw = away[0];
         float[] best = null;
         float bestDifference = Float.MAX_VALUE;
         if (this.jumpTargetIndex() == 0) {
            for (Object object : mc.field_71441_e.field_73010_i) {
               EntityPlayer player = (EntityPlayer)object;
               if (player != mc.field_71439_g
                  && !player.field_70128_L
                  && player.field_70725_aQ == 0
                  && !(mc.field_71439_g.func_70032_d(player) > 6.0)
                  && !(this.boxDistance(player) > 3.0)) {
                  Vec3[] samples = samples(player.func_174813_aQ());

                  for (Vec3 sample : samples) {
                     double distance = eyes.func_72438_d(sample);
                     if (!(distance > 3.0) && (!(distance > 2.7) || !this.blocked(eyes, sample))) {
                        float[] rotation = RotationUtils.toVec(sample);
                        float difference = MathHelper.func_76142_g(rotation[0] - targetYaw);
                        if (Math.abs(difference) < Math.abs(bestDifference)) {
                           bestDifference = difference;
                           best = rotation;
                        }
                     }
                  }
               }
            }
         }

         if (best != null) {
            this.jumpRotation = best;
            this.jumpDifference = bestDifference;
         } else {
            this.jumpRotation = new float[]{targetYaw, mc.field_71439_g.field_70125_A};
            this.jumpDifference = 0.0F;
         }

         this.needHandleRotation = true;
      }
   }

   private int jumpTargetIndex() {
      return (int)Math.round(this.jumpTarget.getInput());
   }

   private static Vec3[] samples(AxisAlignedBB box) {
      double cx = (box.field_72340_a + box.field_72336_d) / 2.0;
      double cy = (box.field_72338_b + box.field_72337_e) / 2.0;
      double cz = (box.field_72339_c + box.field_72334_f) / 2.0;
      return new Vec3[]{
         new Vec3(cx, cy, cz),
         new Vec3(box.field_72340_a, box.field_72338_b, box.field_72339_c),
         new Vec3(box.field_72340_a, box.field_72338_b, box.field_72334_f),
         new Vec3(box.field_72340_a, box.field_72337_e, box.field_72339_c),
         new Vec3(box.field_72340_a, box.field_72337_e, box.field_72334_f),
         new Vec3(box.field_72336_d, box.field_72338_b, box.field_72339_c),
         new Vec3(box.field_72336_d, box.field_72338_b, box.field_72334_f),
         new Vec3(box.field_72336_d, box.field_72337_e, box.field_72339_c),
         new Vec3(box.field_72336_d, box.field_72337_e, box.field_72334_f)
      };
   }

   private boolean blocked(Vec3 from, Vec3 to) {
      return mc.field_71441_e.func_147447_a(from, to, false, false, false) != null;
   }

   private double boxDistance(Entity other) {
      AxisAlignedBB a = mc.field_71439_g.func_174813_aQ();
      AxisAlignedBB b = other.func_174813_aQ();
      double dx = Math.max(0.0, Math.max(a.field_72340_a - b.field_72336_d, b.field_72340_a - a.field_72336_d));
      double dy = Math.max(0.0, Math.max(a.field_72338_b - b.field_72337_e, b.field_72338_b - a.field_72337_e));
      double dz = Math.max(0.0, Math.max(a.field_72339_c - b.field_72334_f, b.field_72339_c - a.field_72334_f));
      return Math.sqrt(dx * dx + dy * dy + dz * dz);
   }

   private static float[] movementInput(float targetYaw, float difference) {
      float yaw = mc.field_71439_g == null ? targetYaw : mc.field_71439_g.field_70177_z;
      float deltaYaw = MathHelper.func_76142_g(targetYaw - yaw);
      if (difference > 22.5F) {
         deltaYaw -= 45.0F;
      } else if (difference < -22.5F) {
         deltaYaw += 45.0F;
      }

      double radians = Math.toRadians(deltaYaw);
      double x = Math.sin(radians);
      double z = Math.cos(radians);
      float forward = z > 0.707 ? 1.0F : (z < -0.707 ? -1.0F : 0.0F);
      float strafe = x > 0.707 ? -1.0F : (x < -0.707 ? 1.0F : 0.0F);
      return new float[]{forward, strafe};
   }
}
