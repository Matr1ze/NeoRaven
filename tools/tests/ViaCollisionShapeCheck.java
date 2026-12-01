package xyz.daikirai.via.modern;

import net.minecraft.util.AxisAlignedBB;

import java.security.Permission;

/** Geometry checks against the native collision primitive; no game or server is started. */
public final class ViaCollisionShapeCheck {
    private static int assertions;

    private ViaCollisionShapeCheck() { }

    public static void main(String[] args) {
        SecurityManager previous = System.getSecurityManager();
        System.setSecurityManager(new SecurityManager() {
            @Override public void checkPermission(Permission permission) { }
            @Override public void checkConnect(String host, int port) {
                throw new AssertionError("Network access is forbidden in this geometry check");
            }
            @Override public void checkListen(int port) {
                throw new AssertionError("Listening is forbidden in this geometry check");
            }
            @Override public void checkAccept(String host, int port) {
                throw new AssertionError("Accepting connections is forbidden in this geometry check");
            }
        });
        try {
            disabledPathDoesNotReplaceNativeGeometry();
            exactBoundsAndWorldOffsets();
            modernLandingHeightMatchesTheObservedDifference();
            shrunkenEdgesUseNativeMaskIntersection();
            System.out.println("PASS ViaCollisionShapeCheck (" + assertions + " assertions; no sockets opened)");
        } finally {
            System.setSecurityManager(previous);
        }
    }

    private static void disabledPathDoesNotReplaceNativeGeometry() {
        int[][] positions = {{0, 0, 0}, {-24, -64, 31}, {29999999, 255, -29999999}};
        for (int[] pos : positions) {
            require(ViaModernCollisionShapes.lilyPadBounds(false, pos[0], pos[1], pos[2]) == null,
                    "Disabled compatibility must preserve the native method at every position");
        }
    }

    private static void exactBoundsAndWorldOffsets() {
        int[][] positions = {{0, 0, 0}, {23, 64, -41}, {-12, -64, 9},
                {29999999, 320, -29999999}, {-29999999, -64, 29999999}};
        for (int[] pos : positions) {
            double[] bounds = ViaModernCollisionShapes.lilyPadBounds(true, pos[0], pos[1], pos[2]);
            require(bounds != null && bounds.length == 6, "Enabled shape must provide six bounds");
            equal(bounds[0], pos[0] + 0.0625D, "Minimum X must be inset one pixel");
            equal(bounds[1], pos[1], "Minimum Y must stay at the block base");
            equal(bounds[2], pos[2] + 0.0625D, "Minimum Z must be inset one pixel");
            equal(bounds[3], pos[0] + 0.9375D, "Maximum X must be inset one pixel");
            equal(bounds[4], pos[1] + 0.09375D, "Top must be 1.5 pixels above the block base");
            equal(bounds[5], pos[2] + 0.9375D, "Maximum Z must be inset one pixel");
            AxisAlignedBB actual = box(bounds);
            equal(actual.maxX - actual.minX, 0.875D, "Actual native AABB width");
            equal(actual.maxZ - actual.minZ, 0.875D, "Actual native AABB depth");
            equal(actual.maxY - actual.minY, 0.09375D, "Actual native AABB height");
        }
        double[] first = ViaModernCollisionShapes.lilyPadBounds(true, 0, 0, 0);
        first[4] = 999.0D;
        equal(ViaModernCollisionShapes.lilyPadBounds(true, 0, 0, 0)[4], 0.09375D,
                "A caller cannot mutate shared geometry for future blocks");
    }

    private static void modernLandingHeightMatchesTheObservedDifference() {
        AxisAlignedBB nativeLily = new AxisAlignedBB(0.0D, 0.0D, 0.0D, 1.0D, 0.015625D, 1.0D);
        AxisAlignedBB modernLily = box(ViaModernCollisionShapes.lilyPadBounds(true, 0, 0, 0));
        AxisAlignedBB fallingPlayer = new AxisAlignedBB(0.2D, 1.0D, 0.2D, 0.8D, 2.8D, 0.8D);
        double nativeFall = nativeLily.calculateYOffset(fallingPlayer, -2.0D);
        double modernFall = modernLily.calculateYOffset(fallingPlayer, -2.0D);
        equal(fallingPlayer.minY + nativeFall, 0.015625D, "Legacy landing height control");
        equal(fallingPlayer.minY + modernFall, 0.09375D, "Modern landing height");
        equal(modernFall - nativeFall, 0.078125D, "Landing mismatch equals the logged Phase / Simulation offset");
        AxisAlignedBB outsideModernEdge = new AxisAlignedBB(0.95D, 1.0D, 0.2D, 1.55D, 2.8D, 0.8D);
        equal(nativeLily.calculateYOffset(outsideModernEdge, -2.0D), -0.984375D,
                "Legacy full-width edge incorrectly catches this falling player");
        equal(modernLily.calculateYOffset(outsideModernEdge, -2.0D), -2.0D,
                "Modern inset edge must not catch a player outside its footprint");
    }

    private static void shrunkenEdgesUseNativeMaskIntersection() {
        AxisAlignedBB modern = box(ViaModernCollisionShapes.lilyPadBounds(true, 0, 0, 0));
        AxisAlignedBB legacy = new AxisAlignedBB(0, 0, 0, 1, 0.015625D, 1);
        AxisAlignedBB cornerMask = new AxisAlignedBB(0.95D, 0, 0.95D, 1.55D, 0.01D, 1.55D);
        require(legacy.intersectsWith(cornerMask), "Legacy corner control must overlap");
        require(!modern.intersectsWith(cornerMask), "Modern diagonal corner must have no collision");
        require(modern.intersectsWith(new AxisAlignedBB(0.1D, 0.02D, 0.1D, 0.9D, 0.08D, 0.9D)),
                "The taller modern volume must collide above the old top");
        require(!legacy.intersectsWith(new AxisAlignedBB(0.1D, 0.02D, 0.1D, 0.9D, 0.08D, 0.9D)),
                "Legacy low-height control must not overlap that volume");
        require(!modern.intersectsWith(new AxisAlignedBB(0.9375D, 0, 0.1D, 1.5D, 0.05D, 0.9D)),
                "Touching the exact maximum edge must not count as overlap");
        require(modern.intersectsWith(new AxisAlignedBB(Math.nextDown(0.9375D), 0, 0.1D, 1.5D, 0.05D, 0.9D)),
                "A representable overlap before the maximum edge must collide");
        require(!modern.intersectsWith(new AxisAlignedBB(-0.5D, 0, 0.1D, 0.0625D, 0.05D, 0.9D)),
                "Touching the exact minimum edge must not count as overlap");
        require(modern.intersectsWith(new AxisAlignedBB(-0.5D, 0, 0.1D, Math.nextUp(0.0625D), 0.05D, 0.9D)),
                "A representable overlap past the minimum edge must collide");
        require(!modern.intersectsWith(new AxisAlignedBB(0.1D, 0.09375D, 0.1D, 0.9D, 1.0D, 0.9D)),
                "Standing exactly on top must not count as penetration");
        require(modern.intersectsWith(new AxisAlignedBB(0.1D, Math.nextDown(0.09375D), 0.1D, 0.9D, 1.0D, 0.9D)),
                "Penetration below the top must intersect");
        AxisAlignedBB translated = box(ViaModernCollisionShapes.lilyPadBounds(true, -20, 64, 30));
        require(translated.intersectsWith(new AxisAlignedBB(-19.9D, 64.02D, 30.1D, -19.1D, 64.08D, 30.9D)),
                "Native collision mask must work at a nonzero negative world position");
        require(!translated.intersectsWith(new AxisAlignedBB(-19.05D, 64.0D, 30.95D, -18.45D, 64.01D, 31.55D)),
                "Translated diagonal corner must remain empty");
    }

    private static AxisAlignedBB box(double[] bounds) {
        return new AxisAlignedBB(bounds[0], bounds[1], bounds[2], bounds[3], bounds[4], bounds[5]);
    }

    private static void equal(double actual, double expected, String message) {
        require(Double.doubleToLongBits(actual) == Double.doubleToLongBits(expected),
                message + ": expected=" + expected + ", actual=" + actual);
    }

    private static void require(boolean condition, String message) {
        assertions++;
        if (!condition) throw new AssertionError(message);
    }
}
