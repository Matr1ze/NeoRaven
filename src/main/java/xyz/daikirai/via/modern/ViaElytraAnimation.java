package xyz.daikirai.via.modern;

public final class ViaElytraAnimation {
   private float x;
   private float y;
   private float z;
   private float oldX;
   private float oldY;
   private float oldZ;
   private double motionX;
   private double motionZ;
   private double oldMotionX;
   private double oldMotionZ;
   private int flyingTicks;

   public void tick(boolean flying, boolean crouching, double vx, double vy, double vz) {
      this.oldX = this.x;
      this.oldY = this.y;
      this.oldZ = this.z;
      this.oldMotionX = this.motionX;
      this.oldMotionZ = this.motionZ;
      this.motionX = vx;
      this.motionZ = vz;
      this.flyingTicks = flying ? this.flyingTicks + 1 : 0;
      float targetX = (float) (Math.PI / 12);
      float targetZ = (float) (-Math.PI / 12);
      float targetY = 0.0F;
      if (flying) {
         float factor = 1.0F;
         if (vy < 0.0) {
            double length = Math.sqrt(vx * vx + vy * vy + vz * vz);
            double normalizedY = length < 1.0E-5 ? 0.0 : vy / length;
            factor = 1.0F - (float)Math.pow(-normalizedY, 1.5);
         }

         targetX = lerp(factor, (float) (Math.PI / 12), (float) (Math.PI / 9));
         targetZ = lerp(factor, (float) (-Math.PI / 12), (float) (-Math.PI / 2));
      } else if (crouching) {
         targetX = (float) (Math.PI * 2.0 / 9.0);
         targetZ = (float) (-Math.PI / 4);
         targetY = 0.08726646F;
      }

      this.x = this.x + (targetX - this.x) * 0.3F;
      this.y = this.y + (targetY - this.y) * 0.3F;
      this.z = this.z + (targetZ - this.z) * 0.3F;
   }

   public float wingX(float partial) {
      return lerp(partial, this.oldX, this.x);
   }

   public float wingY(float partial) {
      return lerp(partial, this.oldY, this.y);
   }

   public float wingZ(float partial) {
      return lerp(partial, this.oldZ, this.z);
   }

   public float bodyPitch(float pitch, float partial) {
      float time = this.flyingTicks + partial;
      return Math.min(1.0F, time * time / 100.0F) * (-90.0F - pitch);
   }

   public float bodyYaw(ViaElytraPhysics.Vector look, float partial) {
      double vx = this.oldMotionX + (this.motionX - this.oldMotionX) * partial;
      double vz = this.oldMotionZ + (this.motionZ - this.oldMotionZ) * partial;
      double movement = vx * vx + vz * vz;
      double direction = look.x * look.x + look.z * look.z;
      if (!(movement <= 1.0E-5F) && !(direction <= 1.0E-5F)) {
         double movementLength = Math.sqrt(movement);
         double directionLength = Math.sqrt(direction);
         double dot = vx / movementLength * (look.x / directionLength) + vz / movementLength * (look.z / directionLength);
         return (float)(Math.signum(vx * look.z - vz * look.x) * Math.acos(Math.min(1.0, Math.abs(dot))));
      } else {
         return 0.0F;
      }
   }

   public static float lerp(float fraction, float start, float end) {
      return start + fraction * (end - start);
   }
}
