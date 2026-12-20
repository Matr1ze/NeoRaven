package xyz.daikirai.via.modern;

public final class ViaModernFluidMovement {
   private static final long[] FLUID_FLOW_BLOCKERS = new long[]{-615869318546067266L, 9184943004274100185L, -149534124666905L, 63L};

   private ViaModernFluidMovement() {
   }

   public static boolean blocksFluidFlow(int nativeBlockId, boolean nativeFallback) {
      return nativeBlockId >= 0 && nativeBlockId <= 197 ? (FLUID_FLOW_BLOCKERS[nativeBlockId >>> 6] & 1L << (nativeBlockId & 63)) != 0L : nativeFallback;
   }

   public static float waterDrag(boolean sprinting) {
      return sprinting ? 0.9F : 0.8F;
   }

   public static float waterEfficiency(int depthStrider, boolean onGround) {
      int level = Math.max(0, Math.min(3, depthStrider));
      float efficiency = level == 0 ? 0.0F : 0.33333334F + 0.33333334F * (level - 1);
      return onGround ? efficiency : efficiency * 0.5F;
   }

   public static float waterDrag(boolean sprinting, int depthStrider, boolean onGround) {
      float drag = waterDrag(sprinting);
      float efficiency = waterEfficiency(depthStrider, onGround);
      return efficiency > 0.0F ? drag + (0.54600006F - drag) * efficiency : drag;
   }

   public static float waterAcceleration(float speed, int depthStrider, boolean onGround) {
      float efficiency = waterEfficiency(depthStrider, onGround);
      return efficiency > 0.0F ? 0.02F + (speed - 0.02F) * efficiency : 0.02F;
   }

   public static double fallingAfterWaterDrag(double y, boolean falling, boolean sprinting) {
      if (sprinting) {
         return y;
      }

      double gravity = 0.005;
      return falling && Math.abs(y - 0.005) >= 0.003 && Math.abs(y - gravity) < 0.003 ? -0.003 : y - gravity;
   }

   public static boolean liquidJump(boolean onGround, double waterDepth) {
      return waterDepth > 0.0 && (!onGround || waterDepth > 0.4);
   }

   public static double climbMinimum() {
      return -0.15F;
   }

   public static float ownWaterHeight(int legacyLevel) {
      return (8 - (legacyLevel >= 8 ? 0 : legacyLevel)) / 9.0F;
   }

   public static double[] normalized(double x, double y, double z) {
      double length = Math.sqrt(x * x + y * y + z * z);
      return length < 1.0E-5F ? new double[]{0.0, 0.0, 0.0} : new double[]{x / length, y / length, z / length};
   }

   public static double[] current(double x, double y, double z, int count, double motionX, double motionZ) {
      if (count != 0 && !(x * x + y * y + z * z < 1.0E-5F)) {
         double scale = 1.0 / count;
         x = x * scale * 0.014;
         y = y * scale * 0.014;
         z = z * scale * 0.014;
         if (Math.abs(motionX) < 0.003 && Math.abs(motionZ) < 0.003 && Math.sqrt(x * x + y * y + z * z) < 0.0045000000000000005) {
            double[] unit = normalized(x, y, z);
            x = unit[0] * 0.0045000000000000005;
            y = unit[1] * 0.0045000000000000005;
            z = unit[2] * 0.0045000000000000005;
         }

         return new double[]{x, y, z};
      } else {
         return new double[]{0.0, 0.0, 0.0};
      }
   }

   public static double[] ladderBounds(int facing, int x, int y, int z) {
      switch (facing) {
         case 2:
            return new double[]{x, y, z + 0.8125, x + 1.0, y + 1.0, z + 1.0};
         case 3:
            return new double[]{x, y, z, x + 1.0, y + 1.0, z + 0.1875};
         case 4:
            return new double[]{x + 0.8125, y, z, x + 1.0, y + 1.0, z + 1.0};
         case 5:
            return new double[]{x, y, z, x + 0.1875, y + 1.0, z + 1.0};
         default:
            return null;
      }
   }
}
