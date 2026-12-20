package xyz.daikirai.via.modern;

import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;

public final class ViaModernCollisionShapes {
   private ViaModernCollisionShapes() {
   }

   public static double[] snowLayerBounds(int layers, int x, int y, int z) {
      if (layers >= 1 && layers <= 8) {
         return layers == 1 ? null : new double[]{x, y, z, x + 1.0, y + (layers - 1) / 8.0, z + 1.0};
      } else {
         throw new IllegalArgumentException("Snow layers must be 1 through 8");
      }
   }

   public static double[][] fenceBounds(int x, int y, int z, boolean north, boolean east, boolean south, boolean west) {
      double[][] pieces = new double[1 + (north ? 1 : 0) + (east ? 1 : 0) + (south ? 1 : 0) + (west ? 1 : 0)][];
      int next = 0;
      pieces[next++] = new double[]{x + 0.375, y, z + 0.375, x + 0.625, y + 1.5, z + 0.625};
      if (north) {
         pieces[next++] = new double[]{x + 0.375, y, z, x + 0.625, y + 1.5, z + 0.5};
      }

      if (east) {
         pieces[next++] = new double[]{x + 0.5, y, z + 0.375, x + 1.0, y + 1.5, z + 0.625};
      }

      if (south) {
         pieces[next++] = new double[]{x + 0.375, y, z + 0.5, x + 0.625, y + 1.5, z + 1.0};
      }

      if (west) {
         pieces[next] = new double[]{x, y, z + 0.375, x + 0.5, y + 1.5, z + 0.625};
      }

      return pieces;
   }

   public static boolean coversFace(int axis, boolean maximum, List<double[]> pieces) {
      int a = (axis + 1) % 3;
      int b = (axis + 2) % 3;
      List<double[]> faces = new ArrayList<>();
      TreeSet<Double> first = new TreeSet<>();
      TreeSet<Double> second = new TreeSet<>();
      first.add(0.0);
      first.add(1.0);
      second.add(0.0);
      second.add(1.0);

      for (double[] p : pieces) {
         if (p[0] < p[3] && p[1] < p[4] && p[2] < p[5] && (maximum ? !(p[axis] > 1.0) && !(p[axis + 3] < 1.0) : !(p[axis] > 0.0) && !(p[axis + 3] < 0.0))) {
            double[] face = new double[]{Math.max(0.0, p[a]), Math.max(0.0, p[b]), Math.min(1.0, p[a + 3]), Math.min(1.0, p[b + 3])};
            if (!(face[0] >= face[2]) && !(face[1] >= face[3])) {
               faces.add(face);
               first.add(face[0]);
               first.add(face[2]);
               second.add(face[1]);
               second.add(face[3]);
            }
         }
      }

      if (faces.isEmpty()) {
         return false;
      }

      Double[] aa = first.toArray(new Double[first.size()]);
      Double[] bb = second.toArray(new Double[second.size()]);

      for (int i = 1; i < aa.length; i++) {
         for (int j = 1; j < bb.length; j++) {
            double ca = (aa[i - 1] + aa[i]) / 2.0;
            double cb = (bb[j - 1] + bb[j]) / 2.0;
            boolean covered = false;

            for (double[] face : faces) {
               if (ca >= face[0] && ca < face[2] && cb >= face[1] && cb < face[3]) {
                  covered = true;
                  break;
               }
            }

            if (!covered) {
               return false;
            }
         }
      }

      return true;
   }

   public static double[] lilyPadBounds(boolean modern, int blockX, int blockY, int blockZ) {
      return !modern ? null : new double[]{blockX + 0.0625, blockY, blockZ + 0.0625, blockX + 0.9375, blockY + 0.09375, blockZ + 0.9375};
   }
}
