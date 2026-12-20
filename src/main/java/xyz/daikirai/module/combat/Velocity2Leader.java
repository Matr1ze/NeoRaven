package xyz.daikirai.module.combat;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.network.play.server.S12PacketEntityVelocity;
import net.minecraft.network.play.server.S19PacketEntityStatus;
import net.minecraft.network.play.server.S27PacketExplosion;
import net.minecraft.util.BlockPos;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import net.minecraftforge.client.event.MouseEvent;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.Setting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.util.BlockUtils;
import xyz.daikirai.util.PlayerUtils;
import xyz.daikirai.util.RotationUtils;

final class Velocity2Leader {
   private static final Minecraft mc = Minecraft.func_71410_x();
   private static final int MODE_VANILLA = 0;
   private static final int MODE_PREDICTION = 1;
   private static final int MODE_GRIM = 2;
   private static final int MODE_SKIP = 3;
   private static final int REDUCE_ATTACK = 0;
   private static final int REDUCE_SPRINTING = 1;
   final SliderSetting mode;
   final SliderSetting chance;
   final SliderSetting horizontal;
   final SliderSetting vertical;
   final SliderSetting explosionHorizontal;
   final SliderSetting explosionVertical;
   final ButtonSetting fakeCheck;
   final ButtonSetting jump;
   final ButtonSetting delay;
   final SliderSetting delayTicks;
   final ButtonSetting airBuffer;
   final ButtonSetting reduce;
   final SliderSetting reduceMode;
   final ButtonSetting onlySprinting;
   final SliderSetting attackTimes;
   final ButtonSetting airPush;
   final ButtonSetting keepSprint;
   final ButtonSetting rotate;
   final SliderSetting rotateTicks;
   final ButtonSetting autoMove;
   final SliderSetting grimTicks;
   final SliderSetting skipTicks;
   final ButtonSetting delayFirst;
   final ButtonSetting rangeCheck;
   final SliderSetting range;
   private int chanceCounter;
   private boolean pendingExplosion;
   private boolean allowNext = true;
   private boolean hasReceivedVelocity;
   private int ticksSinceVelocity = -1;
   private int reduceTick;
   private int airPushLeft;
   private boolean delayFlag;
   private S12PacketEntityVelocity held;
   private int heldTicks;
   private boolean jumpFlag;
   private boolean grimActive;
   private int grimTick;
   private int rotateTickCounter;
   private float[] targetRotation;
   private double knockbackX;
   private double knockbackZ;
   private boolean skipHeld;
   private S12PacketEntityVelocity skipPacket;
   private int skipElapsed;
   private boolean skipWaitingGround;
   private long lastAttack;

   Velocity2Leader(Velocity2Module parent, List<Setting> target) {
      this.mode = this.mode("Mode", 0, "Vanilla", "Prediction", "GrimReduce", "SkipTick");
      this.chance = this.slider("Chance", 100.0, 0.0, 100.0, 1.0, "%");
      this.horizontal = this.slider("Horizontal", 100.0, 0.0, 100.0, 1.0, "%");
      this.vertical = this.slider("Vertical", 100.0, 0.0, 100.0, 1.0, "%");
      this.explosionHorizontal = this.slider("Explosions horizontal", 100.0, 0.0, 100.0, 1.0, "%");
      this.explosionVertical = this.slider("Explosions vertical", 100.0, 0.0, 100.0, 1.0, "%");
      this.fakeCheck = this.flag("Fake check", true);
      this.jump = this.flag("Jump", true);
      this.delay = this.flag("Delay", false);
      this.delayTicks = this.slider("Delay ticks", 1.0, 1.0, 10.0, 1.0, "t");
      this.airBuffer = this.flag("Delay till on ground", true);
      this.reduce = this.flag("Reduce", true);
      this.reduceMode = this.mode("Reduce mode", 0, "Attack", "ReleaseWhenSprinting");
      this.onlySprinting = this.flag("Only sprinting", true);
      this.attackTimes = this.slider("Attack times", 1.0, 1.0, 5.0, 1.0, "");
      this.airPush = this.flag("AirPush", false);
      this.keepSprint = this.flag("Keep sprint", false);
      this.rotate = this.flag("Rotate", false);
      this.rotateTicks = this.slider("Rotate ticks", 3.0, 1.0, 12.0, 1.0, "t");
      this.autoMove = this.flag("Auto move", false);
      this.grimTicks = this.slider("Grim reduce ticks", 4.0, 1.0, 10.0, 1.0, "t");
      this.skipTicks = this.slider("Skip tick", 3.0, 1.0, 5.0, 1.0, "t");
      this.delayFirst = this.flag("Delay first", false);
      this.rangeCheck = this.flag("Range check", true);
      this.range = this.slider("Range", 3.0, 0.0, 6.0, 0.1, "");

      for (Setting setting : new Setting[]{
         this.mode,
         this.chance,
         this.horizontal,
         this.vertical,
         this.explosionHorizontal,
         this.explosionVertical,
         this.fakeCheck,
         this.jump,
         this.delay,
         this.delayTicks,
         this.airBuffer,
         this.reduce,
         this.reduceMode,
         this.onlySprinting,
         this.attackTimes,
         this.airPush,
         this.keepSprint,
         this.rotate,
         this.rotateTicks,
         this.autoMove,
         this.grimTicks,
         this.skipTicks,
         this.delayFirst,
         this.rangeCheck,
         this.range
      }) {
         target.add(setting);
      }
   }

   private SliderSetting slider(String name, double value, double min, double max, double step, String suffix) {
      return new SliderSetting(name, "", suffix, value, min, max, step, null, null);
   }

   private SliderSetting mode(String name, int value, String... options) {
      return new SliderSetting(name, "", "", value, 0.0, options.length - 1, 1.0, options, null);
   }

   private ButtonSetting flag(String name, boolean value) {
      return new ButtonSetting(name, value);
   }

   int modeIndex() {
      return (int)Math.round(this.mode.getInput());
   }

   private int reduceModeIndex() {
      return (int)Math.round(this.reduceMode.getInput());
   }

   String info() {
      int mode = this.modeIndex();
      if (mode == 0) {
         return (int)this.horizontal.getInput() + "% " + (int)this.vertical.getInput() + "%";
      } else {
         return mode == 1 ? "Prediction" : (mode == 2 ? "GrimReduce" : "SkipTick");
      }
   }

   void reset() {
      this.chanceCounter = 0;
      this.pendingExplosion = false;
      this.allowNext = true;
      this.hasReceivedVelocity = false;
      this.ticksSinceVelocity = -1;
      this.reduceTick = 0;
      this.airPushLeft = 0;
      this.delayFlag = false;
      this.held = null;
      this.heldTicks = 0;
      this.jumpFlag = false;
      this.grimActive = false;
      this.grimTick = 0;
      this.rotateTickCounter = 0;
      this.targetRotation = null;
      this.knockbackX = 0.0;
      this.knockbackZ = 0.0;
      this.skipHeld = false;
      this.skipPacket = null;
      this.skipElapsed = 0;
      this.skipWaitingGround = false;
   }

   private static int reduceTicks(int motionX, int motionZ) {
      double knockback = Math.hypot(motionX, motionZ);
      int ticks = (int)Math.round(6.43153527E-4 * knockback + 2.9419087136);
      return Math.max(1, Math.min(10, ticks));
   }

   boolean onVelocity(S12PacketEntityVelocity packet) {
      if (mc.field_71439_g == null) {
         return true;
      } else {
         int mode = this.modeIndex();
         if (mode == 0) {
            return this.vanilla(packet);
         } else {
            return mode == 3 ? this.skip(packet) : this.prediction(packet);
         }
      }
   }

   private boolean vanilla(S12PacketEntityVelocity packet) {
      if (this.allowNext && this.fakeCheck.isToggled()) {
         this.chanceCounter = this.chanceCounter % 100 + (int)Math.round(this.chance.getInput());
         if (this.chanceCounter < 100) {
            return true;
         }

         this.chanceCounter = 0;
         this.scale(packet, this.horizontal.getInput(), this.vertical.getInput());
         return false;
      } else {
         this.allowNext = true;
         if (this.pendingExplosion) {
            this.pendingExplosion = false;
            this.scale(packet, this.explosionHorizontal.getInput(), this.explosionVertical.getInput());
            return false;
         } else {
            return true;
         }
      }
   }

   private void scale(S12PacketEntityVelocity packet, double horizontalPercent, double verticalPercent) {
      double scaleH = horizontalPercent / 100.0;
      double scaleV = verticalPercent / 100.0;
      mc.field_71439_g.field_70159_w = horizontalPercent > 0.0 ? packet.func_149411_d() / 8000.0 * scaleH : mc.field_71439_g.field_70159_w;
      mc.field_71439_g.field_70179_y = horizontalPercent > 0.0 ? packet.func_149409_f() / 8000.0 * scaleH : mc.field_71439_g.field_70179_y;
      mc.field_71439_g.field_70181_x = verticalPercent > 0.0 ? packet.func_149410_e() / 8000.0 * scaleV : mc.field_71439_g.field_70181_x;
      this.captureRotation(packet);
   }

   private boolean prediction(S12PacketEntityVelocity packet) {
      this.airPushLeft = reduceTicks(packet.func_149411_d(), packet.func_149409_f());
      this.captureRotation(packet);
      boolean hold = this.airBuffer.isToggled() && !mc.field_71439_g.field_70122_E || this.delay.isToggled() && !mc.field_71439_g.field_70122_E;
      if (hold && !this.isInLiquidOrWeb()) {
         this.held = packet;
         this.heldTicks = 0;
         this.delayFlag = true;
         return false;
      } else {
         this.hasReceivedVelocity = true;
         this.ticksSinceVelocity = 0;
         this.jumpFlag = this.jump.isToggled() && mc.field_71439_g.field_70122_E;
         return true;
      }
   }

   private boolean skip(S12PacketEntityVelocity packet) {
      if (this.skipHeld) {
         return true;
      }

      if (this.rangeCheck.isToggled() && !this.targetInRange((float)this.range.getInput())) {
         return true;
      }

      this.skipPacket = packet;
      this.skipHeld = true;
      this.skipElapsed = 0;
      this.skipWaitingGround = this.delayFirst.isToggled() && !mc.field_71439_g.field_70122_E;
      return false;
   }

   void onStatus(S19PacketEntityStatus packet) {
      Entity entity = packet.func_149161_a(mc.field_71441_e);
      if (entity != null && entity == mc.field_71439_g && packet.func_149160_c() == 2) {
         this.allowNext = false;
      }
   }

   void onExplosion(S27PacketExplosion packet) {
      if (this.modeIndex() == 0) {
         this.pendingExplosion = true;
      }
   }

   void tick() {
      if (mc.field_71439_g == null) {
         this.reset();
      } else {
         int mode = this.modeIndex();
         if (mode == 3) {
            this.tickSkip();
         } else {
            if (this.ticksSinceVelocity >= 0) {
               this.ticksSinceVelocity++;
               if (this.ticksSinceVelocity >= 10) {
                  this.ticksSinceVelocity = -1;
                  this.hasReceivedVelocity = false;
                  this.reduceTick = 0;
               }
            }

            if (this.delayFlag) {
               this.releaseHeld();
            }

            if (mode == 2 && this.grimActive) {
               this.attackTarget(true);
               this.grimTick++;
               if (this.grimTick >= (int)Math.round(this.grimTicks.getInput())) {
                  this.grimActive = false;
                  this.grimTick = 0;
               }
            }

            if (mode == 1 && this.hasReceivedVelocity && this.ticksSinceVelocity < 0) {
               this.hasReceivedVelocity = false;
               this.reduceTick = 0;
               this.rotateTickCounter = 0;
               this.targetRotation = null;
            }
         }
      }
   }

   private void tickSkip() {
      if (this.skipHeld && this.skipPacket != null) {
         this.skipElapsed++;
         if (this.skipWaitingGround) {
            if (!mc.field_71439_g.field_70122_E) {
               return;
            }

            this.skipWaitingGround = false;
         }

         if (this.skipElapsed >= (int)Math.round(this.skipTicks.getInput())) {
            S12PacketEntityVelocity packet = this.skipPacket;
            this.skipHeld = false;
            this.skipPacket = null;
            this.apply(packet);
            this.jumpFlag = this.jump.isToggled();
            this.captureRotation(packet);
         }
      }
   }

   private void releaseHeld() {
      if (this.held == null) {
         this.delayFlag = false;
      } else {
         this.heldTicks++;
         if (this.shouldRelease()) {
            S12PacketEntityVelocity packet = this.held;
            this.held = null;
            this.delayFlag = false;
            this.apply(packet);
            this.ticksSinceVelocity = 0;
            this.hasReceivedVelocity = true;
            this.reduceTick = 0;
            this.jumpFlag = this.jump.isToggled();
            if (this.modeIndex() == 2) {
               this.grimActive = true;
               this.grimTick = 0;
            }
         }
      }
   }

   private boolean shouldRelease() {
      boolean onGround = mc.field_71439_g.field_70122_E;
      if (this.airBuffer.isToggled()) {
         return onGround || this.isInLiquidOrWeb();
      } else {
         return !this.delay.isToggled() ? onGround : this.isInLiquidOrWeb() || this.heldTicks >= (int)Math.round(this.delayTicks.getInput()) || onGround;
      }
   }

   private void apply(S12PacketEntityVelocity packet) {
      mc.field_71439_g.field_70159_w = packet.func_149411_d() / 8000.0;
      mc.field_71439_g.field_70181_x = packet.func_149410_e() / 8000.0;
      mc.field_71439_g.field_70179_y = packet.func_149409_f() / 8000.0;
   }

   private boolean isInLiquidOrWeb() {
      return mc.field_71439_g.func_70090_H()
         || mc.field_71439_g.func_180799_ab()
         || BlockUtils.getBlock(new BlockPos(mc.field_71439_g.field_70165_t, mc.field_71439_g.field_70163_u, mc.field_71439_g.field_70161_v))
            == Blocks.field_150321_G;
   }

   private boolean attackTarget(boolean respectKeepSprint) {
      EntityPlayer target = this.raycastPlayer(3.0);
      if (target == null) {
         return false;
      }

      if (this.onlySprinting.isToggled() && !mc.field_71439_g.func_70051_ag()) {
         return false;
      }

      if (System.currentTimeMillis() - this.lastAttack < 45L) {
         return false;
      }

      this.lastAttack = System.currentTimeMillis();
      PlayerUtils.attack(target, false);
      this.hitSlowDown(respectKeepSprint);
      return true;
   }

   private void hitSlowDown(boolean respectKeepSprint) {
      if (mc.field_71439_g.func_70051_ag()) {
         mc.field_71439_g.field_70159_w *= 0.6;
         mc.field_71439_g.field_70179_y *= 0.6;
         if (!respectKeepSprint || !this.keepSprint.isToggled()) {
            mc.field_71439_g.func_70031_b(false);
         }
      }
   }

   private EntityPlayer raycastPlayer(double reach) {
      Vec3 eyes = mc.field_71439_g.func_174824_e(1.0F);
      Vec3 look = mc.field_71439_g.func_70676_i(1.0F);
      Vec3 end = eyes.func_72441_c(look.field_72450_a * reach, look.field_72448_b * reach, look.field_72449_c * reach);
      MovingObjectPosition block = mc.field_71441_e.func_147447_a(eyes, end, false, false, false);
      double blockDistance = block == null ? Double.MAX_VALUE : eyes.func_72438_d(block.field_72307_f);
      EntityPlayer best = null;
      double bestDistance = Double.MAX_VALUE;

      for (Object object : mc.field_71441_e.func_72839_b(mc.field_71439_g, mc.field_71439_g.func_174813_aQ().func_72314_b(reach, reach, reach))) {
         if (object instanceof EntityPlayer && object != mc.field_71439_g) {
            EntityPlayer player = (EntityPlayer)object;
            if (!player.field_70128_L && player.field_70725_aQ == 0) {
               MovingObjectPosition hit = player.func_174813_aQ().func_72314_b(0.1, 0.1, 0.1).func_72327_a(eyes, end);
               if (hit != null) {
                  double distance = eyes.func_72438_d(hit.field_72307_f);
                  if (!(distance > reach) && !(distance > blockDistance) && !(distance >= bestDistance)) {
                     bestDistance = distance;
                     best = player;
                  }
               }
            }
         }
      }

      return best;
   }

   private EntityPlayer airPushTarget(double nearRange) {
      EntityPlayer farthest = null;
      double farthestDistance = 11.0;

      for (Object object : mc.field_71441_e.field_73010_i) {
         EntityPlayer player = (EntityPlayer)object;
         if (player != mc.field_71439_g && !player.field_70128_L && player.field_70725_aQ == 0) {
            double distance = mc.field_71439_g.func_70032_d(player);
            if (distance <= nearRange) {
               return null;
            }

            if (!(distance < farthestDistance)) {
               farthestDistance = distance;
               farthest = player;
            }
         }
      }

      return farthest;
   }

   void onMouse(MouseEvent event) {
      if (this.modeIndex() == 1 && this.reduce.isToggled() && this.hasReceivedVelocity) {
         if (event.button == 0 && event.buttonstate && mc.field_71462_r == null) {
            if (this.raycastPlayer(3.0) != null) {
               this.hitSlowDown(true);
            }
         }
      }
   }

   void attackWindow() {
      if (this.modeIndex() == 1 && this.reduce.isToggled() && this.hasReceivedVelocity) {
         if (this.reduceTick >= (int)Math.round(this.attackTimes.getInput())) {
            this.reduceTick = 0;
            this.hasReceivedVelocity = false;
         } else {
            boolean sprinting = mc.field_71439_g.func_70051_ag() || !this.onlySprinting.isToggled();
            if (sprinting) {
               if (this.reduceModeIndex() != 1 || mc.field_71439_g.func_70051_ag()) {
                  if (this.attackTarget(false)) {
                     this.reduceTick++;
                  }
               }
            }
         }
      }
   }

   void airPushWindow() {
      if (this.modeIndex() == 1 && this.reduce.isToggled() && this.airPush.isToggled() && this.hasReceivedVelocity && this.airPushLeft > 0) {
         if (this.raycastPlayer(3.0) == null) {
            EntityPlayer target = this.airPushTarget(3.0);
            if (target != null) {
               this.airPushLeft--;
               PlayerUtils.attack(target, false);
               this.hitSlowDown(true);
            }
         }
      }
   }

   private void captureRotation(S12PacketEntityVelocity packet) {
      if (this.rotate.isToggled() && packet.func_149410_e() > 0) {
         this.knockbackX = packet.func_149411_d() / 8000.0;
         this.knockbackZ = packet.func_149409_f() / 8000.0;
         if (Math.abs(this.knockbackX) > 0.01 || Math.abs(this.knockbackZ) > 0.01) {
            this.rotateTickCounter = 1;
            this.targetRotation = RotationUtils.toVec(
               new Vec3(mc.field_71439_g.field_70165_t - this.knockbackX, mc.field_71439_g.field_70163_u, mc.field_71439_g.field_70161_v - this.knockbackZ)
            );
         }
      }
   }

   float[] rotations(float yaw, float pitch) {
      int mode = this.modeIndex();
      if (mode != 1 && mode != 3) {
         return null;
      }

      if (this.rotate.isToggled() && this.targetRotation != null) {
         if (this.rotateTickCounter <= 0 || this.rotateTickCounter > (int)Math.round(this.rotateTicks.getInput())) {
            return null;
         }

         if (scaffolding()) {
            return null;
         }

         if (mode == 1) {
            this.rotateTickCounter++;
         }

         return new float[]{this.targetRotation[0], this.targetRotation[1]};
      } else {
         return null;
      }
   }

   private static boolean scaffolding() {
      Module scaffold = ModuleManager.enabled("Scaffold");
      return scaffold != null || ModuleManager.enabled("Scaffold2") != null;
   }

   void postInput() {
      if (this.modeIndex() != 3 && this.autoMove.isToggled() && this.targetRotation != null) {
         if (this.rotateTickCounter > 0 && this.rotateTickCounter <= (int)Math.round(this.rotateTicks.getInput())) {
            PlayerUtils.setForward(1.0F);
         }

         if (this.jumpFlag && mc.field_71439_g.field_70122_E && mc.field_71439_g.func_70051_ag()) {
            PlayerUtils.setJump(true);
         }

         this.jumpFlag = false;
      } else {
         if (this.jumpFlag && mc.field_71439_g.field_70122_E) {
            PlayerUtils.setJump(true);
            this.jumpFlag = false;
         }
      }
   }

   private boolean targetInRange(float reach) {
      if (Float.isFinite(reach) && !(reach < 0.0F)) {
         for (Object object : mc.field_71441_e.field_73010_i) {
            EntityPlayer player = (EntityPlayer)object;
            if (player != mc.field_71439_g && !player.field_70128_L && player.field_70725_aQ == 0 && mc.field_71439_g.func_70032_d(player) <= reach) {
               return true;
            }
         }

         return false;
      } else {
         return false;
      }
   }

   boolean holding() {
      return this.delayFlag || this.skipHeld;
   }

   int delayRemaining() {
      if (this.skipHeld) {
         return Math.max(0, (int)Math.round(this.skipTicks.getInput()) - this.skipElapsed);
      } else {
         return this.delayFlag ? Math.max(0, (int)Math.round(this.delayTicks.getInput()) - this.heldTicks) : 0;
      }
   }
}
