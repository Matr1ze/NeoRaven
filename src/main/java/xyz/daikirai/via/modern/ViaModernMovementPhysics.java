package xyz.daikirai.via.modern;

/** Version-selected vanilla movement cutoffs; independent of Minecraft or the network. */
public final class ViaModernMovementPhysics {
    public static final int LEGACY = 0;
    public static final int MODERN_PER_AXIS = 1;
    public static final int MODERN_HORIZONTAL_VECTOR = 2;

    private ViaModernMovementPhysics() { }

    /** The vector path already filtered the motion and must not run the old per-axis test. */
    public static double threshold(int mode, double original) {
        if (mode == MODERN_HORIZONTAL_VECTOR) return 0.0D;
        return mode == MODERN_PER_AXIS ? 0.003D : original;
    }

    /** Modern player motion uses horizontal magnitude, not each component independently. */
    public static boolean stopHorizontal(double motionX, double motionZ) {
        return motionX * motionX + motionZ * motionZ < 9.0E-6D;
    }

    public static double stopVertical(double motionY) {
        return Math.abs(motionY) < 0.003D ? 0.0D : motionY;
    }
}
