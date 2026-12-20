package xyz.daikirai.via.modern;

public final class ViaModernTerrainPhysics {
   private ViaModernTerrainPhysics() {
   }

   public static int movementBlockY(double feetY) {
      return floor(feetY - 0.500001F);
   }

   public static int onBlockY(double feetY, float offset) {
      return floor(feetY - offset);
   }

   public static float groundAcceleration(float speed, float friction) {
      return friction > 0.6 ? speed * (0.21600002F / (friction * friction * friction)) : speed;
   }

   public static float horizontalDrag(float friction) {
      return friction * 0.91F;
   }

   public static float airAcceleration(boolean sprinting) {
      return sprinting ? 0.025999999F : 0.02F;
   }

   public static double slimeBounce(double velocityY, double resolvedY) {
      if (-velocityY <= 0.08) {
         return 0.0;
      }

      double fraction = resolvedY / velocityY;
      double gravity = fraction * 0.08;
      double drag = 1.0 + fraction * -0.01999998F;
      return (gravity - velocityY) * drag;
   }

   public static double slimeStepFactor(double velocityY, boolean steppingCarefully) {
      double absoluteY = Math.abs(velocityY);
      return absoluteY < 0.1 && !steppingCarefully ? 0.4 + absoluteY * 0.2 : 1.0;
   }

   public static float soulSandSpeedFactor(boolean insideWater, boolean insideSoulSand, boolean belowSoulSand) {
      return insideWater ? 1.0F : (!insideSoulSand && !belowSoulSand ? 1.0F : 0.4F);
   }

   public static double supportDistance(int blockX, int blockY, int blockZ, double x, double y, double z) {
      double dx = blockX + 0.5 - x;
      double dy = blockY + 0.5 - y;
      double dz = blockZ + 0.5 - z;
      return dx * dx + dy * dy + dz * dz;
   }

   private static int floor(double value) {
      int integer = (int)value;
      return value < integer ? integer - 1 : integer;
   }
}
