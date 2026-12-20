package xyz.daikirai.render.victory;

import org.lwjgl.opengl.GL11;
import xyz.daikirai.render.WorldRenderState;

final class TrophyMark {
   private static final double[][] CHEVRON = new double[][]{{-0.62, 0.76}, {-0.62, 0.44}, {-0.18, 0.0}, {0.18, 0.0}, {0.62, 0.44}, {0.62, 0.76}, {0.0, 0.16}};
   private static final double[][] CROWN = new double[][]{{-0.62, 0.76}, {-0.62, 0.44}, {-0.18, 0.0}, {0.13, 0.0}};
   private static final double[][] GEM = new double[][]{{0.05, 0.27}, {0.22, 0.1}, {0.48, 0.36}, {0.48, 0.69}};

   static void draw(double opacity, double pulse) {
      draw(opacity, pulse, false);
   }

   static void draw(double opacity, double pulse, boolean glass) {
      for (int pass = 0; pass < 3; pass++) {
         if (pass == 0) {
            GL11.glDepthMask(!glass);
            GL11.glBlendFunc(770, 771);
            if (glass) {
               WorldRenderState.color(16767602, opacity * 0.095);
            } else {
               WorldRenderState.color(2497293, opacity * 0.91);
            }
         } else {
            GL11.glDepthMask(false);
            GL11.glBlendFunc(770, 1);
            GL11.glLineWidth(pass == 1 ? 3.5F : 1.35F);
            WorldRenderState.color(pass == 1 ? 16756018 : 16772519, opacity * (pass == 1 ? 0.16 + 0.17 * pulse : 1.0));
         }

         shape(pass, 0.09);
      }
   }

   static void flat(double opacity, boolean burst) {
      for (int pass = 0; pass < 3; pass++) {
         if (pass == 0) {
            GL11.glBlendFunc(770, 771);
            WorldRenderState.color(burst ? 16757512 : 10703887, opacity * (burst ? 1.0 : 0.66));
         } else {
            GL11.glBlendFunc(770, 1);
            GL11.glLineWidth(pass == 1 ? 5.0F : 1.6F);
            WorldRenderState.color(pass == 1 ? 16740870 : 16763460, opacity * (pass == 1 ? 0.32 : 0.9));
         }

         shape(pass, 0.0);
      }
   }

   private static void shape(int pass, double depth) {
      for (int side = 0; side < 4; side++) {
         GL11.glPushMatrix();
         GL11.glRotated(90 * side, 0.0, 0.0, 1.0);
         GL11.glTranslated(0.0, 0.26, 0.0);
         if (side == 0) {
            prism(CROWN, pass, depth);
            prism(GEM, pass, depth);
         } else {
            prism(CHEVRON, pass, depth);
         }

         GL11.glPopMatrix();
      }
   }

   private static void face(double[][] points, int pass, double z) {
      if (pass == 0 && points == CHEVRON) {
         GL11.glBegin(6);
         vertex(points[6], z);

         for (int i = 0; i < 6; i++) {
            vertex(points[i], z);
         }
      } else {
         GL11.glBegin(pass == 0 ? 7 : 2);

         for (double[] point : points) {
            vertex(point, z);
         }
      }

      GL11.glEnd();
   }

   private static void prism(double[][] points, int pass, double depth) {
      face(points, pass, -depth);
      if (depth != 0.0) {
         face(points, pass, depth);
         GL11.glBegin(pass == 0 ? 7 : 1);

         for (int i = 0; i < points.length; i++) {
            vertex(points[i], -depth);
            vertex(points[i], depth);
            if (pass == 0) {
               double[] next = points[(i + 1) % points.length];
               vertex(next, depth);
               vertex(next, -depth);
            }
         }

         GL11.glEnd();
      }
   }

   private static void vertex(double[] point, double z) {
      GL11.glVertex3d(point[0], point[1], z);
   }
}
