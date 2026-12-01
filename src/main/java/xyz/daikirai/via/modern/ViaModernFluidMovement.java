package xyz.daikirai.via.modern;

/** Numeric rules read from the selected 26.3 vanilla client, independent of game classes. */
public final class ViaModernFluidMovement {
    private ViaModernFluidMovement() { }

    // All 198 native vanilla IDs mapped to the recursively resolved 26.3 blocks_fluid_flow tag.
    // Pre-flattening variants in each native block have identical membership. Unknown modded IDs stay native.
    private static final long[] FLUID_FLOW_BLOCKERS = {
            0xf773fe1e27fff0beL, 0x7f7778ff9bf787d9L, 0xffff77ffdf9e0fe7L, 0x000000000000003fL
    };

    public static boolean blocksFluidFlow(int nativeBlockId, boolean nativeFallback) {
        if (nativeBlockId < 0 || nativeBlockId > 197) return nativeFallback;
        return (FLUID_FLOW_BLOCKERS[nativeBlockId >>> 6] & (1L << (nativeBlockId & 63))) != 0L;
    }

    public static float waterDrag(boolean sprinting) { return sprinting ? 0.9F : 0.8F; }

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
        if (sprinting) return y;
        double gravity = 0.08D / 16.0D;
        return falling && Math.abs(y - 0.005D) >= 0.003D && Math.abs(y - gravity) < 0.003D
                ? -0.003D : y - gravity;
    }

    public static boolean liquidJump(boolean onGround, double waterDepth) {
        return waterDepth > 0.0D && (!onGround || waterDepth > 0.4D);
    }

    public static double climbMinimum() { return -(double) 0.15F; }

    public static float ownWaterHeight(int legacyLevel) {
        return (8 - (legacyLevel >= 8 ? 0 : legacyLevel)) / 9.0F;
    }

    public static double[] normalized(double x, double y, double z) {
        double length = Math.sqrt(x * x + y * y + z * z);
        if (length < 9.999999747378752E-6D) return new double[] {0.0D, 0.0D, 0.0D};
        return new double[] {x / length, y / length, z / length};
    }

    public static double[] current(double x, double y, double z, int count, double motionX, double motionZ) {
        if (count == 0 || x * x + y * y + z * z < 9.999999747378752E-6D) {
            return new double[] {0.0D, 0.0D, 0.0D};
        }
        double scale = 1.0D / count;
        x = x * scale * 0.014D;
        y = y * scale * 0.014D;
        z = z * scale * 0.014D;
        if (Math.abs(motionX) < 0.003D && Math.abs(motionZ) < 0.003D
                && Math.sqrt(x * x + y * y + z * z) < 0.0045000000000000005D) {
            double[] unit = normalized(x, y, z);
            x = unit[0] * 0.0045000000000000005D;
            y = unit[1] * 0.0045000000000000005D;
            z = unit[2] * 0.0045000000000000005D;
        }
        return new double[] {x, y, z};
    }

    /** EnumFacing horizontal indices: NORTH=2, SOUTH=3, WEST=4, EAST=5. */
    public static double[] ladderBounds(int facing, int x, int y, int z) {
        switch (facing) {
            case 2: return new double[] {x, y, z + 0.8125D, x + 1.0D, y + 1.0D, z + 1.0D};
            case 3: return new double[] {x, y, z, x + 1.0D, y + 1.0D, z + 0.1875D};
            case 4: return new double[] {x + 0.8125D, y, z, x + 1.0D, y + 1.0D, z + 1.0D};
            case 5: return new double[] {x, y, z, x + 0.1875D, y + 1.0D, z + 1.0D};
            default: return null;
        }
    }
}
