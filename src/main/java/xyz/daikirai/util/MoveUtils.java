package xyz.daikirai.util;

import net.minecraft.client.Minecraft;
import net.minecraft.util.Timer;
import xyz.daikirai.mixin.IMinecraft;

public final class MoveUtils {
   private static final Minecraft mc = Minecraft.func_71410_x();

   private MoveUtils() {
   }

   public static float moveYaw(float yaw, float forward, float strafe) {
      float f4 = 1.0F;
      if (forward < 0.0F) {
         yaw += 180.0F;
         f4 = -0.5F;
      } else if (forward > 0.0F) {
         f4 = 0.5F;
      }

      if (strafe > 0.0F) {
         yaw -= 90.0F * f4;
      } else if (strafe < 0.0F) {
         yaw += 90.0F * f4;
      }

      return yaw;
   }

   public static float moveYaw(float yaw) {
      return moveYaw(yaw, mc.field_71439_g.field_71158_b.field_78900_b, mc.field_71439_g.field_71158_b.field_78902_a);
   }

   public static void setSpeed(double speed, float yaw) {
      if (speed == 0.0) {
         mc.field_71439_g.field_70179_y = 0.0;
         mc.field_71439_g.field_70159_w = 0.0;
      } else {
         float var3;
         mc.field_71439_g.field_70159_w = -Math.sin(var3 = yaw * (float) (Math.PI / 180.0)) * speed;
         mc.field_71439_g.field_70179_y = Math.cos(var3) * speed;
      }
   }

   public static void setSpeed(double speed) {
      float yaw = mc.field_71439_g.field_70177_z;
      if (mc.field_71439_g.field_71158_b.field_78900_b < 0.0F) {
         yaw += 180.0F;
      }

      setSpeed(speed, yaw);
   }

   public static void strafe(double speed) {
      setSpeed(speed, moveYaw(RotationManager.movementYaw()));
   }

   public static double speed() {
      return Math.sqrt(mc.field_71439_g.field_70159_w * mc.field_71439_g.field_70159_w + mc.field_71439_g.field_70179_y * mc.field_71439_g.field_70179_y);
   }

   public static Timer timer() {
      return ((IMinecraft)mc).getTimer();
   }

   public static void setTimer(float speed) {
      Timer timer = timer();
      if (timer != null) {
         timer.field_74278_d = speed;
      }
   }

   public static void resetTimer() {
      setTimer(1.0F);
   }
}
