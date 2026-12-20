package xyz.daikirai.via.modern;

public final class ViaModernEdgeCollision {
   private static final double EPSILON = 1.0E-7;

   private ViaModernEdgeCollision() {
   }

   public static boolean needsSupportProbe(boolean flying, double movementY, boolean onGround, double fallDistance, double stepHeight) {
      return !flying && movementY <= 0.0 && !onGround && fallDistance < stepHeight;
   }

   public static boolean shouldClip(boolean flying, double movementY, boolean onGround, double fallDistance, double stepHeight, boolean supportProbeClear) {
      return !flying && movementY <= 0.0 && (onGround || fallDistance < stepHeight && !supportProbeClear);
   }

   public static double[] footBox(double minX, double feetY, double minZ, double maxX, double maxZ, double movementX, double movementZ, double depth) {
      return new double[]{
         minX + 1.0E-7 + movementX, feetY - depth - 1.0E-7, minZ + 1.0E-7 + movementZ, maxX - 1.0E-7 + movementX, feetY, maxZ - 1.0E-7 + movementZ
      };
   }
}
