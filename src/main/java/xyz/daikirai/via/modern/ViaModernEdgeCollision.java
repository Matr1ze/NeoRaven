package xyz.daikirai.via.modern;

/** Vanilla modern-player support tests used by the narrow native sneak-edge hooks. */
public final class ViaModernEdgeCollision {
    private static final double EPSILON = 1.0E-7D;

    private ViaModernEdgeCollision() { }

    public static boolean needsSupportProbe(boolean flying, double movementY, boolean onGround,
                                            double fallDistance, double stepHeight) {
        return !flying && movementY <= 0.0D && !onGround && fallDistance < stepHeight;
    }

    public static boolean shouldClip(boolean flying, double movementY, boolean onGround,
                                     double fallDistance, double stepHeight, boolean supportProbeClear) {
        return !flying && movementY <= 0.0D
                && (onGround || (fallDistance < stepHeight && !supportProbeClear));
    }

    /** Probe only the column immediately below the feet, with modern horizontal margins. */
    public static double[] footBox(double minX, double feetY, double minZ, double maxX, double maxZ,
                                   double movementX, double movementZ, double depth) {
        return new double[]{minX + EPSILON + movementX, feetY - depth - EPSILON,
                minZ + EPSILON + movementZ, maxX - EPSILON + movementX,
                feetY, maxZ - EPSILON + movementZ};
    }
}
