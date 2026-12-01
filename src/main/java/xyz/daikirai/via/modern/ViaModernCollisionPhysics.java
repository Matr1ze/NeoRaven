package xyz.daikirai.via.modern;

import java.util.Arrays;
import java.util.List;

/** 26.3 collision resolution over the native world's world-space collision boxes. */
public final class ViaModernCollisionPhysics {
    private static final double EPSILON = 1.0E-7D;

    private ViaModernCollisionPhysics() { }

    public static boolean horizontalEqual(double requested, double resolved) {
        return Math.abs(resolved - requested) < (double) 1.0E-5F;
    }

    /** LocalPlayer's eight-degree grazing rule uses the resolved vector, even for a tiny position commit. */
    public static boolean minorHorizontalCollision(float yaw, float strafe, float forward,
                                                    double resolvedX, double resolvedZ) {
        float radians = yaw * 0.017453292F;
        double sin = sin(radians, false);
        double cos = sin(radians, true);
        double intendedX = (double) strafe * cos - (double) forward * sin;
        double intendedZ = (double) forward * cos + (double) strafe * sin;
        double intendedLength = intendedX * intendedX + intendedZ * intendedZ;
        double resolvedLength = resolvedX * resolvedX + resolvedZ * resolvedZ;
        if (intendedLength < (double) 1.0E-5F || resolvedLength < (double) 1.0E-5F) return false;
        double dot = intendedX * resolvedX + intendedZ * resolvedZ;
        return Math.acos(dot / Math.sqrt(intendedLength * resolvedLength)) < (double) 0.13962634F;
    }

    /** 26.3 Mth uses a double-indexed sine table; the 1.8 float index differs near table boundaries. */
    private static float sin(double radians, boolean cosine) {
        int index = (int) ((long) (radians * 10430.378350470453D + (cosine ? 16384.0D : 0.0D)) & 65535L);
        return (float) Math.sin((double) index / 10430.378350470453D);
    }

    /** Entity.move keeps its old position for a tiny result caused by a substantial collision. */
    public static boolean appliesMovement(double x, double y, double z, double[] resolved) {
        double length = resolved[0] * resolved[0] + resolved[1] * resolved[1] + resolved[2] * resolved[2];
        return length > EPSILON || x * x + y * y + z * z - length < EPSILON;
    }

    public static double[] collide(double[] box, double x, double y, double z, List<double[]> obstacles) {
        double[] result = new double[3];
        if (obstacles.isEmpty()) return new double[] { x, y, z };
        double[] moved = box.clone();
        result[1] = clip(1, moved, y, obstacles);
        offset(moved, 1, result[1]);
        if (Math.abs(x) < Math.abs(z)) {
            result[2] = clip(2, moved, z, obstacles);
            offset(moved, 2, result[2]);
            result[0] = clip(0, moved, x, obstacles);
        } else {
            result[0] = clip(0, moved, x, obstacles);
            offset(moved, 0, result[0]);
            result[2] = clip(2, moved, z, obstacles);
        }
        return result;
    }

    /** Null means the ordinary collision result cannot be improved by stepping. */
    public static double[] stepQuery(double[] box, double x, double y, double z,
                                     double[] normal, float stepHeight, boolean onGround) {
        boolean fallingCollision = normal[1] != y && y < 0.0D;
        if (!(stepHeight > 0.0F) || (!fallingCollision && !onGround)
                || (normal[0] == x && normal[2] == z)) return null;
        double[] base = box.clone();
        if (fallingCollision) offset(base, 1, normal[1]);
        double[] query = expand(base, x, (double) stepHeight, z);
        if (!fallingCollision) query = expand(query, 0.0D, (double) -1.0E-5F, 0.0D);
        return query;
    }

    public static double[] step(double[] box, double x, double y, double z, double[] normal,
                                float stepHeight, List<double[]> obstacles) {
        double[] base = box.clone();
        if (normal[1] != y && y < 0.0D) offset(base, 1, normal[1]);
        float[] heights = new float[obstacles.size() * 2];
        int size = 0;
        for (double[] obstacle : obstacles) {
            for (int edge = 1; edge <= 4; edge += 3) {
                float height = (float) (obstacle[edge] - base[1]);
                if (height < 0.0F || height == (float) normal[1] || height > stepHeight) continue;
                boolean duplicate = false;
                for (int i = 0; i < size; i++) {
                    if (Float.floatToIntBits(heights[i]) == Float.floatToIntBits(height)) duplicate = true;
                }
                if (!duplicate) heights[size++] = height;
            }
        }
        Arrays.sort(heights, 0, size);
        for (int i = 0; i < size; i++) {
            double[] candidate = collide(base, x, (double) heights[i], z, obstacles);
            if (candidate[0] * candidate[0] + candidate[2] * candidate[2]
                    > normal[0] * normal[0] + normal[2] * normal[2]) {
                candidate[1] -= box[1] - base[1];
                return candidate;
            }
        }
        return normal;
    }

    private static double clip(int axis, double[] box, double movement, List<double[]> obstacles) {
        if (movement == 0.0D) return 0.0D;
        int first = (axis + 1) % 3;
        int second = (axis + 2) % 3;
        for (double[] obstacle : obstacles) {
            if (Math.abs(movement) < EPSILON) return 0.0D;
            // Modern empty VoxelShapes do not become the zero-height collision planes that
            // native snow layer one can contribute to a broad-phase query.
            if (!(obstacle[0] < obstacle[3] && obstacle[1] < obstacle[4] && obstacle[2] < obstacle[5])) continue;
            // These comparisons are the single-box form of VoxelShape.findIndex(min+eps/max-eps).
            if (!(box[first] + EPSILON < obstacle[first + 3]
                    && box[first + 3] - EPSILON >= obstacle[first]
                    && box[second] + EPSILON < obstacle[second + 3]
                    && box[second + 3] - EPSILON >= obstacle[second])) continue;
            if (movement > 0.0D && box[axis + 3] - EPSILON < obstacle[axis]) {
                double gap = obstacle[axis] - box[axis + 3];
                if (gap >= -EPSILON) movement = Math.min(movement, gap);
            } else if (movement < 0.0D && box[axis] + EPSILON >= obstacle[axis + 3]) {
                double gap = obstacle[axis + 3] - box[axis];
                if (gap <= EPSILON) movement = Math.max(movement, gap);
            }
        }
        return movement;
    }

    private static void offset(double[] box, int axis, double value) {
        box[axis] += value;
        box[axis + 3] += value;
    }

    private static double[] expand(double[] box, double x, double y, double z) {
        double[] result = box.clone();
        double[] movement = { x, y, z };
        for (int axis = 0; axis < 3; axis++) {
            if (movement[axis] < 0.0D) result[axis] += movement[axis];
            else if (movement[axis] > 0.0D) result[axis + 3] += movement[axis];
        }
        return result;
    }
}
