package xyz.daikirai.gui.onyx.render;

final class MiningShapeGeometry {
   static final int SAMPLES = 256;
   static final double TAU = Math.PI * 2;
   static final double[][] SHAPES = shapes();
   final double[] x = new double[257];
   final double[] y = new double[257];
   final double[] cumulative = new double[257];
   double progress;
   double rotation;
   int shapeIndex;

   void set(int shape, double fraction, double angle) {
      this.shapeIndex = Math.max(0, Math.min(SHAPES.length - 1, shape));
      this.progress = Math.max(0.0, Math.min(1.0, Double.isNaN(fraction) ? 0.0 : fraction));
      this.rotation = angle;
      this.cumulative[0] = 0.0;

      for (int i = 0; i <= 256; i++) {
         double theta = i / 256.0 * (Math.PI * 2) + angle;
         double radius = SHAPES[this.shapeIndex][i % 256];
         this.x[i] = radius * Math.cos(theta);
         this.y[i] = radius * Math.sin(theta);
         if (i > 0) {
            this.cumulative[i] = this.cumulative[i - 1] + Math.hypot(this.x[i] - this.x[i - 1], this.y[i] - this.y[i - 1]);
         }
      }
   }

   void track(java.awt.geom.Path2D.Double path, double cx, double cy, double radius) {
      path.reset();
      path.moveTo(cx + this.x[0] * radius, cy + this.y[0] * radius);

      for (int i = 1; i <= 256; i++) {
         path.lineTo(cx + this.x[i] * radius, cy + this.y[i] * radius);
      }

      path.closePath();
   }

   void active(java.awt.geom.Path2D.Double path, double cx, double cy, double radius) {
      path.reset();
      if (!(this.progress <= 0.0)) {
         if (this.progress >= 1.0) {
            this.track(path, cx, cy, radius);
         } else {
            double end = this.progress * this.cumulative[256];
            path.moveTo(cx + this.x[0] * radius, cy + this.y[0] * radius);

            for (int i = 1; i <= 256; i++) {
               if (!(this.cumulative[i] <= end)) {
                  double t = (end - this.cumulative[i - 1]) / (this.cumulative[i] - this.cumulative[i - 1]);
                  path.lineTo(cx + (this.x[i - 1] + (this.x[i] - this.x[i - 1]) * t) * radius, cy + (this.y[i - 1] + (this.y[i] - this.y[i - 1]) * t) * radius);
                  break;
               }

               path.lineTo(cx + this.x[i] * radius, cy + this.y[i] * radius);
            }
         }
      }
   }

   private static double pill(double theta, double length, double radius) {
      double c = Math.cos(theta);
      double s = Math.sin(theta);
      double sa = Math.abs(s);
      double ca = Math.abs(c);
      if (sa < 1.0E-6) {
         return length + radius;
      } else {
         return sa * length >= radius * ca ? radius / sa : length * ca + Math.sqrt(Math.max(0.0, radius * radius - length * length * s * s));
      }
   }

   private static double[][] shapes() {
      double[][] result = new double[7][256];
      int[] passes = new int[]{3, 2, 5, 2, 3, 2, 1};

      for (int shape = 0; shape < 7; shape++) {
         double[] samples = result[shape];

         for (int i = 0; i < 256; i++) {
            double t = i / 256.0 * (Math.PI * 2);
            switch (shape) {
               case 0:
                  samples[i] = 1.0 + 0.15 * Math.cos(8.0 * t);
                  break;
               case 1:
                  samples[i] = 1.0 + 0.13 * Math.cos(9.0 * t);
                  break;
               case 2:
                  samples[i] = polygon(t, 5, -Math.PI / 2);
                  break;
               case 3:
                  samples[i] = pill(t, 0.3, 0.7);
                  break;
               case 4:
                  samples[i] = polygon(t, 12, -Math.PI / 2);
                  break;
               case 5:
                  samples[i] = 1.0 + 0.18 * Math.cos(4.0 * t);
                  break;
               default:
                  double c = Math.cos(t);
                  double s = Math.sin(t) / 0.72;
                  samples[i] = 1.0 / Math.sqrt(c * c + s * s);
            }
         }

         for (int p = 0; p < passes[shape]; p++) {
            double[] next = new double[256];

            for (int i = 0; i < 256; i++) {
               next[i] = (
                     samples[(i + 256 - 2) % 256]
                        + samples[(i + 256 - 1) % 256] * 2.0
                        + samples[i] * 3.0
                        + samples[(i + 1) % 256] * 2.0
                        + samples[(i + 2) % 256]
                  )
                  / 9.0;
            }

            samples = next;
         }

         double max = 0.0;

         for (double value : samples) {
            max = Math.max(max, value);
         }

         for (int i = 0; i < 256; i++) {
            result[shape][i] = samples[i] / max;
         }
      }

      return result;
   }

   private static double polygon(double theta, int n, double rotation) {
      double sector = (Math.PI * 2) / n;
      double a = theta - rotation;
      a -= Math.floor(a / sector) * sector;
      a -= sector / 2.0;
      return Math.cos(sector / 2.0) / Math.cos(a);
   }
}
