package xyz.daikirai.via.modern;

public final class ViaElytraPhysics {
   private static final float[] SIN = new float[65536];

   private ViaElytraPhysics() {
   }

   public static float sin(double value) {
      return SIN[(int)((long)(value * 10430.378350470453) & 65535L)];
   }

   public static float cos(double value) {
      return SIN[(int)((long)(value * 10430.378350470453 + 16384.0) & 65535L)];
   }

   public static double square(double value) {
      return value * value;
   }

   public static ViaElytraPhysics.Vector look(float pitch, float yaw) {
      float p = pitch * (float) (Math.PI / 180.0);
      float y = -yaw * (float) (Math.PI / 180.0);
      float cy = cos(y);
      float sy = sin(y);
      float cp = cos(p);
      float sp = sin(p);
      return new ViaElytraPhysics.Vector(sy * cp, -sp, cy * cp);
   }

   public static ViaElytraPhysics.Vector movement(ViaElytraPhysics.Vector motion, ViaElytraPhysics.Vector look, float pitch, double gravity) {
      float radians = pitch * (float) (Math.PI / 180.0);
      double direction = Math.sqrt(look.x * look.x + look.z * look.z);
      double speed = motion.horizontalDistance();
      double lift = square(Math.cos(radians));
      motion = motion.add(0.0, gravity * (-1.0 + lift * 0.75), 0.0);
      if (motion.y < 0.0 && direction > 0.0) {
         double falling = motion.y * -0.1 * lift;
         motion = motion.add(look.x * falling / direction, falling, look.z * falling / direction);
      }

      if (radians < 0.0F && direction > 0.0) {
         double climb = speed * -sin(radians) * 0.04;
         motion = motion.add(-look.x * climb / direction, climb * 3.2, -look.z * climb / direction);
      }

      if (direction > 0.0) {
         motion = motion.add((look.x / direction * speed - motion.x) * 0.1, 0.0, (look.z / direction * speed - motion.z) * 0.1);
      }

      return motion.multiply(0.99F, 0.98F, 0.99F);
   }

   static {
      for (int i = 0; i < SIN.length; i++) {
         SIN[i] = (float)Math.sin(i / 10430.378350470453);
      }
   }

   public static final class Vector {
      public final double x;
      public final double y;
      public final double z;

      public Vector(double x, double y, double z) {
         this.x = x;
         this.y = y;
         this.z = z;
      }

      public ViaElytraPhysics.Vector add(double x, double y, double z) {
         return new ViaElytraPhysics.Vector(this.x + x, this.y + y, this.z + z);
      }

      public ViaElytraPhysics.Vector multiply(double x, double y, double z) {
         return new ViaElytraPhysics.Vector(this.x * x, this.y * y, this.z * z);
      }

      public double horizontalDistance() {
         return Math.sqrt(this.x * this.x + this.z * this.z);
      }
   }
}
