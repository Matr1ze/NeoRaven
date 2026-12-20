package xyz.daikirai.via.modern;

public final class ViaModernMovementPhysics {
   public static final int LEGACY = 0;
   public static final int MODERN_PER_AXIS = 1;
   public static final int MODERN_HORIZONTAL_VECTOR = 2;

   private ViaModernMovementPhysics() {
   }

   public static double threshold(int mode, double original) {
      if (mode == 2) {
         return 0.0;
      } else {
         return mode == 1 ? 0.003 : original;
      }
   }

   public static boolean stopHorizontal(double motionX, double motionZ) {
      return motionX * motionX + motionZ * motionZ < 9.0E-6;
   }

   public static double stopVertical(double motionY) {
      return Math.abs(motionY) < 0.003 ? 0.0 : motionY;
   }
}
