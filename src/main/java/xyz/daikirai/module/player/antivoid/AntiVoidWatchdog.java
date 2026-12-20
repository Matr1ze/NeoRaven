package xyz.daikirai.module.player.antivoid;

import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.network.play.client.C03PacketPlayer.C04PacketPlayerPosition;
import net.minecraft.util.BlockPos;
import xyz.daikirai.event.MotionEvent;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.player.AntiVoidModule;
import xyz.daikirai.util.MoveUtils;
import xyz.daikirai.util.PacketQueue;
import xyz.daikirai.util.PacketUtils;
import xyz.daikirai.util.PlayerUtils;
import xyz.daikirai.util.RotationManager;

public final class AntiVoidWatchdog extends AntiVoidMode {
   private static final double LAST_SAFE_Y_OFFSET = 0.09800000190735147;
   private final double[] lastSafePosition = new double[3];
   private final double[] lastSafeMotion = new double[3];
   private boolean hasSafePosition;
   private boolean blinking;
   private boolean positionSent;
   private int voidTicks;
   private boolean moving;

   public AntiVoidWatchdog(AntiVoidModule module) {
      super(module, 3.0, 0.0, 10.0, 0.1);
   }

   @Override
   public void onPreMotion(MotionEvent e) {
      if (this.mc.field_71439_g != null && this.mc.field_71441_e != null) {
         if (this.mc.field_71439_g.field_70173_aa > 75) {
            if (ModuleManager.enabled("Fly") != null) {
               this.release();
            } else {
               this.moving = Math.abs(PlayerUtils.getForward()) >= 0.8F || Math.abs(PlayerUtils.getStrafe()) >= 0.8F;
               boolean overVoid = false;
               int limit = (int)(this.dist() * 40.0);

               for (int i = 0; i <= limit; i++) {
                  double[] projected = this.project(i);
                  BlockPos pos = new BlockPos(projected[0], this.mc.field_71439_g.field_70163_u - i, projected[1]);
                  if (this.mc.field_71441_e.func_180495_p(pos).func_177230_c() != Blocks.field_150350_a || this.mc.field_71439_g.field_70122_E) {
                     overVoid = false;
                     break;
                  }

                  overVoid = true;
               }

               if (overVoid) {
                  this.voidTicks++;
               } else if (this.mc.field_71439_g.field_70122_E) {
                  this.voidTicks = 0;
               }

               boolean safe = !overVoid
                  || !this.hasSafePosition
                  || !(this.voidTicks < 30.0 + this.dist() * 30.0)
                  || ModuleManager.enabled("Long Jump") != null
                  || ModuleManager.enabled("Fly") != null
                  || this.mc.field_71439_g.field_71071_by.func_70301_a(0) != null
                     && this.mc.field_71439_g.field_71071_by.func_70301_a(0).func_77973_b() == Items.field_151111_aL
                  || ModuleManager.enabled("Scaffold") != null;
               if (safe) {
                  this.positionSent = false;
                  this.release();
                  this.lastSafeMotion[0] = this.mc.field_71439_g.field_70159_w;
                  this.lastSafeMotion[1] = this.mc.field_71439_g.field_70181_x;
                  this.lastSafeMotion[2] = this.mc.field_71439_g.field_70179_y;
                  this.lastSafePosition[0] = this.mc.field_71439_g.field_70165_t;
                  this.lastSafePosition[1] = this.mc.field_71439_g.field_70163_u;
                  this.lastSafePosition[2] = this.mc.field_71439_g.field_70161_v;
                  this.hasSafePosition = true;
               } else if (!this.positionSent) {
                  if (!this.blinking) {
                     this.blinking = true;
                     PacketQueue.open();
                  }

                  if (AntiVoidModule.serverFall > this.dist()) {
                     PacketUtils.sendNoEvent(
                        new C04PacketPlayerPosition(this.lastSafePosition[0], this.lastSafePosition[1] + 0.09800000190735147, this.lastSafePosition[2], false)
                     );
                     PacketQueue.drop();
                     this.release();
                     AntiVoidModule.serverFall = 0.0F;
                     this.positionSent = true;
                  }
               }
            }
         }
      }
   }

   @Override
   public void onDisable() {
      this.release();
      this.hasSafePosition = false;
      this.positionSent = false;
      this.voidTicks = 0;
      this.moving = false;
   }

   public boolean isBlinking() {
      return this.blinking;
   }

   private void release() {
      if (this.blinking) {
         this.blinking = false;
         PacketQueue.close();
      }
   }

   private double[] project(int ticks) {
      double dx = this.mc.field_71439_g.field_70165_t - this.mc.field_71439_g.field_70142_S;
      double dz = this.mc.field_71439_g.field_70161_v - this.mc.field_71439_g.field_70136_U;
      double x = this.mc.field_71439_g.field_70165_t;
      double z = this.mc.field_71439_g.field_70161_v;

      for (int i = 0; i <= ticks; i++) {
         dx *= 0.54600006F;
         dz *= 0.54600006F;
         double[] step = this.inputStep();
         x += dx + step[0];
         z += dz + step[1];
      }

      return new double[]{x, z};
   }

   private double[] inputStep() {
      float forward = PlayerUtils.getForward();
      float strafe = PlayerUtils.getStrafe();
      if (forward == 0.0F && strafe == 0.0F) {
         return new double[]{0.0, 0.0};
      }

      double yaw = Math.toRadians(MoveUtils.moveYaw(RotationManager.movementYaw(), forward, strafe));
      double speed = 0.02;
      return new double[]{-Math.sin(yaw) * speed, Math.cos(yaw) * speed};
   }
}
