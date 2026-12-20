package xyz.daikirai.render.victory;

import org.lwjgl.opengl.GL11;
import xyz.daikirai.render.WorldRenderState;

final class ChampionsStage {
   private static final int SIDES = 20;
   private static final int BANDS = 6;
   private static final int SEGMENTS = 32;
   private static final double[] SIN = new double[33];
   private static final double[] COS = new double[33];
   private static final double FLOOR_RADIUS = 4.05;
   private static final double MARK_RADIUS = 2.05;

   static void dome(double time, double gold, double fade) {
      double radius = 8.35 * (1.0 - Math.exp(-8.0 * time));
      GL11.glPushMatrix();
      GL11.glScaled(radius, radius, radius);
      GL11.glRotated(1.6 * time, 0.0, 1.0, 0.0);
      WorldRenderState.color(394257, (0.44 - 0.15 * gold) * fade);

      for (int band = 0; band < 6; band++) {
         GL11.glBegin(5);

         for (int i = 0; i <= 20; i++) {
            node(i, band);
            node(i, band + 1);
         }

         GL11.glEnd();
      }

      GL11.glBlendFunc(770, 1);
      GL11.glLineWidth(1.0F);
      GL11.glBegin(1);

      for (int band = 0; band < 6; band++) {
         for (int i = 0; i < 20; i++) {
            WorldRenderState.color(16768952, fade * (0.095 + 0.07 * Math.sin(i * 8 + band * 13 + time)));
            node(i, band);
            node(i + 1, band);
            node(i, band);
            node(i, band + 1);
            if (band < 5) {
               node(i + 1, band);
               node(i, band + 1);
            }
         }
      }

      GL11.glEnd();
      GL11.glPopMatrix();
   }

   private static void node(int i, int band) {
      double angle = (i + band * 0.5) * 2.0 * Math.PI / 20.0;
      double height = band * Math.PI / 12.0 + 0.061 * Math.sin(7.0 * angle) * Math.sin(band * Math.PI / 6.0);
      GL11.glVertex3d(Math.cos(height) * Math.cos(angle), Math.sin(height), Math.cos(height) * Math.sin(angle));
   }

   static void floor(double age, double heading, double fade) {
      double growth = 1.0 - Math.exp(-12.0 * age);
      double ignition = 1.0 - VictoryScene.smooth(0.04, 0.36, age);
      GL11.glPushMatrix();
      GL11.glTranslated(0.0, 0.022, 0.0);
      GL11.glRotated(heading, 0.0, 1.0, 0.0);
      GL11.glRotated(-90.0, 1.0, 0.0, 0.0);
      GL11.glScaled(4.05 * growth, 4.05 * growth, 1.0);
      GL11.glBlendFunc(770, 771);
      GL11.glBegin(6);
      WorldRenderState.color(3806987, fade);
      GL11.glVertex2d(0.0, 0.0);
      WorldRenderState.color(1050383, fade * 0.96);

      for (int i = 0; i <= 128; i++) {
         GL11.glVertex2d(Math.cos(i * Math.PI / 64.0), Math.sin(i * Math.PI / 64.0));
      }

      GL11.glEnd();
      GL11.glBlendFunc(770, 1);
      ring(0.995, 1.0, fade, fade);
      ring(0.88, 0.995, 0.0, 0.13 * fade);
      ring(1.0, 1.24, (0.09 + ignition) * fade, 0.0);
      if (ignition > 0.0) {
         ring(0.0, 1.0, ignition, ignition);
      }

      GL11.glTranslated(0.0, 0.0, 0.012);
      GL11.glScaled(0.5061728395061729, 0.5061728395061729, 1.0);
      TrophyMark.flat(fade, false);
      GL11.glPopMatrix();
   }

   private static void ring(double inner, double outer, double low, double high) {
      GL11.glBegin(8);

      for (int i = 0; i <= 128; i++) {
         double x = Math.cos(i * Math.PI / 64.0);
         double y = Math.sin(i * Math.PI / 64.0);
         WorldRenderState.color(16756782, low);
         GL11.glVertex2d(inner * x, inner * y);
         WorldRenderState.color(16767351, high);
         GL11.glVertex2d(outer * x, outer * y);
      }

      GL11.glEnd();
   }

   static void screens(double age, double heading, int skin, double fade, double lights) {
      double spread = VictoryScene.smooth(0.025, 0.51, age);
      if (spread != 0.0) {
         double flare = 1.0 - VictoryScene.smooth(0.27, 0.83, age);
         GL11.glPushMatrix();
         GL11.glRotated(heading + 6.0 * Math.sin(age * 0.59), 0.0, 1.0, 0.0);
         GL11.glTranslated(0.0, 0.13 + 1.36 * spread, 0.0);
         GL11.glScaled(0.26 + 0.74 * spread, spread, 0.26 + 0.74 * spread);
         GL11.glBlendFunc(770, 771);
         GL11.glDepthMask(true);

         for (int i = 0; i < 4; i++) {
            GL11.glRotated(90.0, 0.0, 1.0, 0.0);
            WorldRenderState.color(2624264, fade);
            panel(-1.0, 1.0, 0.0, 1.0, 0.0, 0.0, 0.0, 0.0, 0.0);
         }

         GL11.glDepthMask(false);

         for (int i = 0; i < 4; i++) {
            GL11.glRotated(90.0, 0.0, 1.0, 0.0);
            if (skin != 0) {
               portrait(skin, fade, 1);
            }

            GL11.glBlendFunc(770, 1);
            WorldRenderState.color(16744724, fade * 0.79 * flare);
            panel(-1.0, 1.0, 0.0, 1.0, 0.014, 0.0, 0.0, 0.0, 0.0);
            GL11.glLineWidth(1.0F);
            GL11.glBegin(1);

            for (int j = -63; j <= 63; j++) {
               double x = j / 64.0;
               double light = Math.pow(0.5 + 0.5 * Math.cos(6.0 * x - age * 3.0), 8.0);
               WorldRenderState.color(16743950, (0.05 + light * 0.19 + flare * 0.31) * fade);
               point(x, 0.0, 0.019);
               point(x, 1.0, 0.019);
            }

            WorldRenderState.color(16760917, (0.46 + flare) * fade);

            for (int edge = 0; edge <= 1; edge++) {
               for (int j = 0; j < 32; j++) {
                  point(2.0 * j / 32.0 - 1.0, edge, 0.02);
                  point(2.0 * (j + 1) / 32.0 - 1.0, edge, 0.02);
               }

               point(2 * edge - 1, 0.0, 0.02);
               point(2 * edge - 1, 1.0, 0.02);
            }

            GL11.glEnd();
            if (lights > 0.0) {
               if (skin != 0) {
                  portrait(skin, 0.77 * lights * fade, -1);
               }

               GL11.glBlendFunc(770, 1);
               WorldRenderState.color(16749598, 0.18 * lights * fade);
               GL11.glBegin(1);

               for (int j = -48; j <= 48; j++) {
                  point(j / 49.0, 0.0, -0.022);
                  point(j / 49.0, 1.0, -0.022);
               }

               GL11.glEnd();
            }
         }

         if (lights > 0.0) {
            spotlights(age, lights * fade);
         }

         GL11.glPopMatrix();
      }
   }

   private static void spotlights(double time, double alpha) {
      GL11.glPushMatrix();
      GL11.glRotated(45.0, 0.0, 1.0, 0.0);
      GL11.glBlendFunc(770, 1);

      for (int gap = 0; gap < 4; gap++) {
         double sweep = Math.sin(time * 1.38 + gap * Math.PI / 2.0);

         for (int lamp = -1; lamp <= 1; lamp++) {
            double x = 0.21 * lamp;
            double targetX = lamp * 2.35 + 1.64 * sweep;
            double targetZ = 1.85 + 0.95 * Math.cos(time * 1.12 + gap + lamp);
            double power = alpha * (0.82 + 0.18 * Math.sin(time * 4.7 + gap + lamp * 0.36));
            GL11.glPushMatrix();
            GL11.glTranslated(x, -0.54, 3.08);
            cone(targetX - x, targetZ - 3.08, power);
            GL11.glPopMatrix();
         }

         GL11.glRotated(90.0, 0.0, 1.0, 0.0);
      }

      GL11.glPopMatrix();
   }

   private static void cone(double dx, double dz, double alpha) {
      double drop = 4.68;

      for (int layer = 0; layer < 14; layer++) {
         double radius = 0.25 + 0.085 * layer;
         GL11.glBegin(8);

         for (int j = 0; j <= 32; j++) {
            double x = SIN[j];
            double z = COS[j];
            WorldRenderState.color(16758346, 0.019 * alpha);
            GL11.glVertex3d(0.075 * x, 0.0, 0.075 * z);
            WorldRenderState.color(16748316, 0.002 * alpha);
            GL11.glVertex3d(dx + radius * x, -drop, dz + radius * z);
         }

         GL11.glEnd();
      }

      GL11.glBegin(6);
      WorldRenderState.color(16772508, alpha);
      GL11.glVertex3d(0.0, 0.0, 0.0);
      WorldRenderState.color(16751128, 0.0);

      for (int i = 0; i <= 32; i++) {
         GL11.glVertex3d(0.24 * SIN[i], 0.0, 0.24 * COS[i]);
      }

      GL11.glEnd();
      GL11.glBegin(6);
      WorldRenderState.color(16754232, 0.36 * alpha);
      GL11.glVertex3d(dx, -drop, dz);
      WorldRenderState.color(16742673, 0.0);

      for (int i = 0; i <= 32; i++) {
         GL11.glVertex3d(dx + 1.5 * SIN[i], -drop, dz + 1.5 * COS[i]);
      }

      GL11.glEnd();
   }

   private static void portrait(int skin, double fade, int side) {
      GL11.glBlendFunc(770, 771);
      GL11.glEnable(3553);
      GL11.glBindTexture(3553, skin);
      WorldRenderState.color(10436877, fade);
      panel(-0.49, -0.29, 0.21, 1.0, 0.005 * side, 0.0, 8.0, 8.0, 16.0);
      panel(-0.51, -0.3, 0.19, 1.0, 0.008 * side, 32.0, 8.0, 40.0, 16.0);
      WorldRenderState.color(16752679, fade);
      panel(-0.29, 0.43, 0.21, 1.0, 0.005 * side, 8.0, 8.0, 16.0, 16.0);
      panel(-0.3, 0.45, 0.19, 1.0, 0.008 * side, 40.0, 8.0, 48.0, 16.0);
      WorldRenderState.color(13910282, fade);
      panel(-0.4, 0.4, 0.0, 0.21, 0.005 * side, 20.0, 20.0, 28.0, 22.0);
      panel(-0.8, -0.4, 0.0, 0.21, 0.005 * side, 44.0, 20.0, 48.0, 22.0);
      panel(0.4, 0.8, 0.0, 0.21, 0.005 * side, 36.0, 52.0, 40.0, 54.0);
      GL11.glDisable(3553);
      WorldRenderState.color(4918019, fade * 0.38);
      panel(-1.0, 1.0, 0.0, 1.0, 0.012 * side, 0.0, 0.0, 0.0, 0.0);
   }

   private static void panel(double left, double right, double bottom, double top, double depth, double u0, double v0, double u1, double v1) {
      GL11.glBegin(8);

      for (int i = 0; i <= 32; i++) {
         double t = i / 32.0;
         double x = left + (right - left) * t;
         double u = (u0 + (u1 - u0) * t) / 64.0;
         GL11.glTexCoord2d(u, v0 / 64.0);
         point(x, top, depth);
         GL11.glTexCoord2d(u, v1 / 64.0);
         point(x, bottom, depth);
      }

      GL11.glEnd();
   }

   private static void point(double x, double y, double depth) {
      double radius = 2.16 + 0.8 * y + depth;
      GL11.glVertex3d(radius * Math.sin(x * 0.65), (y - 0.5) * 1.72, radius * Math.cos(x * 0.65));
   }

   static {
      for (int i = 0; i <= 32; i++) {
         SIN[i] = Math.sin(i * 2 * Math.PI / 32.0);
         COS[i] = Math.cos(i * 2 * Math.PI / 32.0);
      }
   }
}
