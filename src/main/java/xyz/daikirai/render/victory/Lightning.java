package xyz.daikirai.render.victory;

import java.util.Random;
import org.lwjgl.opengl.GL11;
import xyz.daikirai.render.WorldRenderState;

final class Lightning {
   static void strike(double time, double height, double flash) {
      Random random = new Random((long)(time * 26.0));
      double end = Math.max(1.1, 15.0 - 14.0 * (time - 0.91) / 0.1) - height;
      GL11.glBlendFunc(770, 1);
      GL11.glBegin(4);
      bolt(random, 0.0, 24.0, 0.0, end, 0.092, flash, 38, 0.32);

      for (int i = 0; i < 5; i++) {
         double x = (i % 2 == 0 ? 1 : -1) * (1.0 + random.nextDouble() * 3.7);
         double y = 6.0 - random.nextDouble() * 9.0;
         bolt(random, 0.0, y, x * 0.67, y - 2.6, 0.03, flash, 9, 0.36);
         if (time >= 1.0) {
            bolt(random, 0.0, end, x * 0.56, end + random.nextDouble() * 2.0, 0.033, flash, 6, 0.24);
         }
      }

      if (time >= 1.0) {
         flare(0.0, end, 1.62, flash);
         flare(0.0, end, 0.84, flash);
         double spread = Math.min(1.0, (time - 1.0) / 0.31);
         random.setSeed(31L);

         for (int i = 0; i < 32; i++) {
            double x = (random.nextDouble() * 2.0 - 1.0) * spread * 2.5;
            double y = end - 0.7 + random.nextDouble() * spread * 1.35;
            flare(x, y, 0.24 + random.nextDouble() * 0.48, flash * 0.36);
         }

         impact(spread, height, flash);
      }

      GL11.glEnd();
   }

   private static void impact(double spread, double height, double flash) {
      Random random = new Random(19L);
      double radius = height - 1.82;
      double angle = spread * Math.PI * 0.56;
      double extent = radius * Math.sin(angle);
      double y = -radius * Math.cos(angle);

      for (int i = 0; i < 16; i++) {
         double x = extent * (i / 8.0 - 1.0);
         double tip = x + extent * random.nextDouble() * 0.2;
         double top = y + random.nextDouble() * 1.3;
         segment(x, y, tip, top, 0.003, 0.029, flash);
         segment(tip, top, x + extent / 8.0, y, 0.029, 0.003, flash);
         flare(tip, top, 0.22, flash);
      }
   }

   static void burst(double beats, double crescendo, double alpha) {
      int accent = (int)(beats * 2.0);
      GL11.glBegin(4);

      for (int index = Math.max(0, accent - 1); index <= accent; index++) {
         if (index >= 12 || index != 2 && index != 3 && index != 6 && index != 7) {
            double age = beats * 2.0 - index;
            double intensity = alpha * Math.max(0.0, 1.0 - age / (0.92 + crescendo * 0.48));
            if ((index & 1) == 1) {
               intensity *= 0.44 + 0.29 * crescendo;
            }

            if (!(intensity < 0.02)) {
               Random random = new Random(12345L + index * 7919L + (long)(age * 3.8));
               int count = 4 + (int)(crescendo * 5.0) + index % 3;
               double rotation = index * 2.4 + age * 0.37;

               for (int i = 0; i < count; i++) {
                  double angle = rotation + (i + random.nextDouble() * 0.8) * Math.PI * 2.0 / count;
                  double length = 0.72 + random.nextDouble() * 0.3;
                  double start = 0.14 + random.nextDouble() * (0.37 - 0.28 * crescendo);
                  double x = length * Math.cos(angle);
                  double y = length * Math.sin(angle);
                  double width = (0.0038 + 0.0017 * crescendo) * (0.6 + random.nextDouble() * 0.8);
                  double power = intensity * (1.0 - 0.18 * crescendo) * (0.6 + random.nextDouble() * 0.52);
                  bolt(random, start * Math.cos(angle), start * Math.sin(angle), x, y, width, power, 10, 0.068);
                  double fork = angle + 0.48 * (random.nextDouble() - 0.5);
                  bolt(random, x, y, 0.64 * Math.cos(fork), 0.64 * Math.sin(fork), width * 0.72, power, 6, 0.077);
                  flare(x, y, 0.046, power * 0.34);
               }
            }
         }
      }

      GL11.glEnd();
   }

   private static void bolt(Random random, double x, double y, double endX, double endY, double width, double power, int steps, double jitter) {
      double dx = (endX - x) / steps;
      double dy = (endY - y) / steps;
      double lastWidth = width * 0.27;

      for (int i = steps - 1; i >= 0; i--) {
         double nx = endX - dx * i;
         double ny = endY - dy * i;
         if (i != 0) {
            nx += (random.nextDouble() * 2.0 - 1.0) * jitter;
            ny += (random.nextDouble() * 2.0 - 1.0) * jitter;
         }

         double nextWidth = i == 0 ? 0.0 : width * (0.24 + random.nextDouble());
         segment(x, y, nx, ny, lastWidth, nextWidth, power);
         if (nextWidth > width * 0.75) {
            flare(nx, ny, nextWidth * 6.0, power * 0.46);
         }

         if (i > 1 && random.nextDouble() < 0.24) {
            double sx = nx + dx + (random.nextDouble() - 0.5) * jitter * 4.0;
            double sy = ny + dy + (random.nextDouble() - 0.5) * jitter * 4.0;
            segment(nx, ny, sx, sy, nextWidth, width * 0.35, power * 0.86);
            segment(sx, sy, sx + dx * 1.7, sy + dy * 1.7, width * 0.35, 0.0, power * 0.86);
         }

         x = nx;
         y = ny;
         lastWidth = nextWidth;
      }
   }

   private static void segment(double x, double y, double nx, double ny, double a, double b, double power) {
      double length = Math.max(1.0E-5, Math.hypot(nx - x, ny - y));
      double u = (y - ny) / length;
      double v = (nx - x) / length;

      for (int side = -1; side <= 1; side += 2) {
         double ax = x + u * a * side;
         double ay = y + v * a * side;
         double bx = nx + u * b * side;
         double by = ny + v * b * side;
         WorldRenderState.color(16773553, power * 1.65);
         GL11.glVertex2d(x, y);
         GL11.glVertex2d(nx, ny);
         GL11.glVertex2d(ax, ay);
         GL11.glVertex2d(ax, ay);
         GL11.glVertex2d(nx, ny);
         GL11.glVertex2d(bx, by);
         WorldRenderState.color(16762965, power * 0.26);
         GL11.glVertex2d(x, y);
         GL11.glVertex2d(nx, ny);
         WorldRenderState.color(16094496, 0.0);
         GL11.glVertex2d(x + u * a * side * 7.0, y + v * a * side * 7.0);
         GL11.glVertex2d(x + u * a * side * 7.0, y + v * a * side * 7.0);
         WorldRenderState.color(16762965, power * 0.26);
         GL11.glVertex2d(nx, ny);
         WorldRenderState.color(16094496, 0.0);
         GL11.glVertex2d(nx + u * b * side * 7.0, ny + v * b * side * 7.0);
      }
   }

   private static void flare(double x, double y, double radius, double alpha) {
      for (int i = 0; i < 20; i++) {
         WorldRenderState.color(16774333, alpha);
         GL11.glVertex2d(x, y);
         WorldRenderState.color(16757297, 0.0);
         GL11.glVertex2d(x + radius * Math.cos(i * Math.PI / 10.0), y + radius * Math.sin(i * Math.PI / 10.0));
         GL11.glVertex2d(x + radius * Math.cos((i + 1) * Math.PI / 10.0), y + radius * Math.sin((i + 1) * Math.PI / 10.0));
      }
   }
}
