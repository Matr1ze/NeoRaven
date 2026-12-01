package xyz.daikirai.via.modern;

/** Collision geometry that the legacy block ID cannot encode for a newer server. */
public final class ViaModernCollisionShapes {
    private ViaModernCollisionShapes() { }

    /** The first snow layer is an empty collision shape; support/outline heights are separate. */
    public static double[] snowLayerBounds(int layers, int x, int y, int z) {
        if (layers < 1 || layers > 8) throw new IllegalArgumentException("Snow layers must be 1 through 8");
        return layers == 1 ? null : new double[] {x, y, z, x + 1.0D, y + (layers - 1) / 8.0D, z + 1.0D};
    }

    /** Fence collision is a four-pixel post and optional four-pixel arms, all 24 pixels high. */
    public static double[][] fenceBounds(int x, int y, int z, boolean north, boolean east, boolean south, boolean west) {
        double[][] pieces = new double[1 + (north ? 1 : 0) + (east ? 1 : 0) + (south ? 1 : 0) + (west ? 1 : 0)][];
        int next = 0;
        pieces[next++] = new double[] {x + .375D, y, z + .375D, x + .625D, y + 1.5D, z + .625D};
        if (north) pieces[next++] = new double[] {x + .375D, y, z, x + .625D, y + 1.5D, z + .5D};
        if (east) pieces[next++] = new double[] {x + .5D, y, z + .375D, x + 1.0D, y + 1.5D, z + .625D};
        if (south) pieces[next++] = new double[] {x + .375D, y, z + .5D, x + .625D, y + 1.5D, z + 1.0D};
        if (west) pieces[next] = new double[] {x, y, z + .375D, x + .5D, y + 1.5D, z + .625D};
        return pieces;
    }

    /** Exact union coverage of a unit-cube face by native collision pieces, in block-local coordinates. */
    public static boolean coversFace(int axis, boolean maximum, java.util.List<double[]> pieces) {
        int a = (axis + 1) % 3, b = (axis + 2) % 3;
        java.util.List<double[]> faces = new java.util.ArrayList<double[]>();
        java.util.TreeSet<Double> first = new java.util.TreeSet<Double>(), second = new java.util.TreeSet<Double>();
        first.add(0.0D); first.add(1.0D); second.add(0.0D); second.add(1.0D);
        for (double[] p : pieces) {
            if (!(p[0] < p[3] && p[1] < p[4] && p[2] < p[5])) continue;
            if (maximum ? p[axis] > 1.0D || p[axis + 3] < 1.0D : p[axis] > 0.0D || p[axis + 3] < 0.0D) continue;
            double[] face = {Math.max(0, p[a]), Math.max(0, p[b]), Math.min(1, p[a + 3]), Math.min(1, p[b + 3])};
            if (face[0] >= face[2] || face[1] >= face[3]) continue;
            faces.add(face); first.add(face[0]); first.add(face[2]); second.add(face[1]); second.add(face[3]);
        }
        if (faces.isEmpty()) return false;
        Double[] aa = first.toArray(new Double[first.size()]), bb = second.toArray(new Double[second.size()]);
        for (int i = 1; i < aa.length; i++) for (int j = 1; j < bb.length; j++) {
            double ca = (aa[i - 1] + aa[i]) / 2, cb = (bb[j - 1] + bb[j]) / 2;
            boolean covered = false;
            for (double[] face : faces) if (ca >= face[0] && ca < face[2] && cb >= face[1] && cb < face[3]) { covered = true; break; }
            if (!covered) return false;
        }
        return true;
    }

    /**
     * The modern lily pad is a centered 14 by 14 pixel column, 1.5 pixels tall.
     * A null result leaves the caller's native collision implementation untouched.
     */
    public static double[] lilyPadBounds(boolean modern, int blockX, int blockY, int blockZ) {
        if (!modern) return null;
        return new double[] {
                blockX + 1.0D / 16.0D, blockY, blockZ + 1.0D / 16.0D,
                blockX + 15.0D / 16.0D, blockY + 1.5D / 16.0D, blockZ + 15.0D / 16.0D
        };
    }
}
