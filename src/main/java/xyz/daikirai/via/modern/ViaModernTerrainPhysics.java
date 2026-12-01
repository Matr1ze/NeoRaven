package xyz.daikirai.via.modern;

/** The vanilla 26.3 terrain rules, kept separate from world access for numerical replay. */
public final class ViaModernTerrainPhysics {
    private ViaModernTerrainPhysics() { }

    public static int movementBlockY(double feetY) {
        return floor(feetY - (double) 0.500001F);
    }

    public static int onBlockY(double feetY, float offset) {
        return floor(feetY - (double) offset);
    }

    /** 26.2+ caps acceleration on blocks whose friction is at most .6. */
    public static float groundAcceleration(float speed, float friction) {
        return (double) friction > 0.6D
                ? speed * (0.21600002F / (friction * friction * friction)) : speed;
    }

    public static float horizontalDrag(float friction) {
        return friction * 0.91F;
    }

    /** 26.3 Player.getFlyingSpeed samples current sprint state instead of a prior-tick cache. */
    public static float airAcceleration(boolean sprinting) {
        return sprinting ? 0.025999999F : 0.02F;
    }

    /** Slime restitution in 26.3 includes the portion of this tick already consumed by landing. */
    public static double slimeBounce(double velocityY, double resolvedY) {
        if (-velocityY <= 0.08D) return 0.0D;
        double fraction = resolvedY / velocityY;
        double gravity = fraction * 0.08D;
        double drag = 1.0D + fraction * ((double) 0.98F - 1.0D);
        return (gravity - velocityY) * drag;
    }

    public static double slimeStepFactor(double velocityY, boolean steppingCarefully) {
        double absoluteY = Math.abs(velocityY);
        return absoluteY < 0.1D && !steppingCarefully ? 0.4D + absoluteY * 0.2D : 1.0D;
    }

    /** Modern soul-sand speedFactor is a float, not the legacy inside-block double constant. */
    public static float soulSandSpeedFactor(boolean insideWater, boolean insideSoulSand, boolean belowSoulSand) {
        return insideWater ? 1.0F : insideSoulSand || belowSoulSand ? 0.4F : 1.0F;
    }

    public static double supportDistance(int blockX, int blockY, int blockZ, double x, double y, double z) {
        double dx = blockX + 0.5D - x;
        double dy = blockY + 0.5D - y;
        double dz = blockZ + 0.5D - z;
        return dx * dx + dy * dy + dz * dz;
    }

    private static int floor(double value) {
        int integer = (int) value;
        return value < integer ? integer - 1 : integer;
    }
}
