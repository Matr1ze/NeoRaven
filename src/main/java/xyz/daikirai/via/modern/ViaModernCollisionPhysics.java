package xyz.daikirai.via.modern;

import java.util.Arrays;
import java.util.List;

public final class ViaModernCollisionPhysics {
   private static final double EPSILON = 1.0E-7;

   private ViaModernCollisionPhysics() {
   }

   public static boolean horizontalEqual(double requested, double resolved) {
      return Math.abs(resolved - requested) < 1.0E-5F;
   }

   public static boolean minorHorizontalCollision(float yaw, float strafe, float forward, double resolvedX, double resolvedZ) {
      float radians = yaw * (float) (Math.PI / 180.0);
      double sin = sin(radians, false);
      double cos = sin(radians, true);
      double intendedX = strafe * cos - forward * sin;
      double intendedZ = forward * cos + strafe * sin;
      double intendedLength = intendedX * intendedX + intendedZ * intendedZ;
      double resolvedLength = resolvedX * resolvedX + resolvedZ * resolvedZ;
      if (!(intendedLength < 1.0E-5F) && !(resolvedLength < 1.0E-5F)) {
         double dot = intendedX * resolvedX + intendedZ * resolvedZ;
         return Math.acos(dot / Math.sqrt(intendedLength * resolvedLength)) < 0.13962634F;
      } else {
         return false;
      }
   }

   private static float sin(double radians, boolean cosine) {
      int index = (int)((long)(radians * 10430.378350470453 + (cosine ? 16384.0 : 0.0)) & 65535L);
      return (float)Math.sin(index / 10430.378350470453);
   }

   public static boolean appliesMovement(double x, double y, double z, double[] resolved) {
      double length = resolved[0] * resolved[0] + resolved[1] * resolved[1] + resolved[2] * resolved[2];
      return length > 1.0E-7 || x * x + y * y + z * z - length < 1.0E-7;
   }

   public static double[] collide(double[] box, double x, double y, double z, List<double[]> obstacles) {
      double[] result = new double[3];
      if (obstacles.isEmpty()) {
         return new double[]{x, y, z};
      }

      double[] moved = (double[])box.clone();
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

   public static double[] stepQuery(double[] box, double x, double y, double z, double[] normal, float stepHeight, boolean onGround) {
      boolean fallingCollision = normal[1] != y && y < 0.0;
      if (stepHeight > 0.0F && (fallingCollision || onGround) && (normal[0] != x || normal[2] != z)) {
         double[] base = (double[])box.clone();
         if (fallingCollision) {
            offset(base, 1, normal[1]);
         }

         double[] query = expand(base, x, stepHeight, z);
         if (!fallingCollision) {
            query = expand(query, 0.0, -1.0E-5F, 0.0);
         }

         return query;
      } else {
         return null;
      }
   }

   public static double[] step(double[] box, double x, double y, double z, double[] normal, float stepHeight, List<double[]> obstacles) {
      double[] base = (double[])box.clone();
      if (normal[1] != y && y < 0.0) {
         offset(base, 1, normal[1]);
      }

      float[] heights = new float[obstacles.size() * 2];
      int size = 0;

      for (double[] obstacle : obstacles) {
         for (int edge = 1; edge <= 4; edge += 3) {
            float height = (float)(obstacle[edge] - base[1]);
            if (!(height < 0.0F) && height != (float)normal[1] && !(height > stepHeight)) {
               boolean duplicate = false;

               for (int i = 0; i < size; i++) {
                  if (Float.floatToIntBits(heights[i]) == Float.floatToIntBits(height)) {
                     duplicate = true;
                  }
               }

               if (!duplicate) {
                  heights[size++] = height;
               }
            }
         }
      }

      Arrays.sort(heights, 0, size);

      for (int i = 0; i < size; i++) {
         double[] candidate = collide(base, x, heights[i], z, obstacles);
         if (candidate[0] * candidate[0] + candidate[2] * candidate[2] > normal[0] * normal[0] + normal[2] * normal[2]) {
            candidate[1] -= box[1] - base[1];
            return candidate;
         }
      }

      return normal;
   }

   private static double clip(int axis, double[] box, double movement, List<double[]> obstacles) {
      if (movement == 0.0) {
         return 0.0;
      }

      int first = (axis + 1) % 3;
      int second = (axis + 2) % 3;

      for (double[] obstacle : obstacles) {
         if (Math.abs(movement) < 1.0E-7) {
            return 0.0;
         }

         if (obstacle[0] < obstacle[3]
            && obstacle[1] < obstacle[4]
            && obstacle[2] < obstacle[5]
            && box[first] + 1.0E-7 < obstacle[first + 3]
            && box[first + 3] - 1.0E-7 >= obstacle[first]
            && box[second] + 1.0E-7 < obstacle[second + 3]
            && box[second + 3] - 1.0E-7 >= obstacle[second]) {
            if (movement > 0.0 && box[axis + 3] - 1.0E-7 < obstacle[axis]) {
               double gap = obstacle[axis] - box[axis + 3];
               if (gap >= -1.0E-7) {
                  movement = Math.min(movement, gap);
               }
            } else if (movement < 0.0 && box[axis] + 1.0E-7 >= obstacle[axis + 3]) {
               double gap = obstacle[axis + 3] - box[axis];
               if (gap <= 1.0E-7) {
                  movement = Math.max(movement, gap);
               }
            }
         }
      }

      return movement;
   }

   private static void offset(double[] box, int axis, double value) {
      box[axis] += value;
      box[axis + 3] = box[axis + 3] + value;
   }

   private static double[] expand(double[] box, double x, double y, double z) {
      double[] result = (double[])box.clone();
      double[] movement = new double[]{x, y, z};

      for (int axis = 0; axis < 3; axis++) {
         if (movement[axis] < 0.0) {
            result[axis] += movement[axis];
         } else if (movement[axis] > 0.0) {
            result[axis + 3] = result[axis + 3] + movement[axis];
         }
      }

      return result;
   }
}
