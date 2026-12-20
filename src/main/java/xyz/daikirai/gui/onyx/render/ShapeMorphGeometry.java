package xyz.daikirai.gui.onyx.render;

import java.awt.geom.Path2D.Double;

final class ShapeMorphGeometry {
   static final int SAMPLES = 256;
   private static final int SOFT_BURST = 0;
   static final double TAU = Math.PI * 2;
   static final double ACTIVE = 1.5;
   static final double PAUSE = 0.175;
   static final double CYCLE = 1.675;
   private static final double MIN_ARC = 0.04;
   private static final double AMP = 0.72;
   private static final double RSTART = 0.78;
   private static final double WHIP = 1.3;
   static final double[][] SHAPES = shapes();
   final double[] radii = new double[256];
   final double[] x = new double[257];
   final double[] y = new double[257];
   final double[] cumulative = new double[257];
   double phase;
   double base;
   double head;
   double tail;
   double rotation;
   int laps;
   int shapeIndex;

   ShapeMorphGeometry() {
      this.reset();
   }

   void reset() {
      this.phase = this.base = this.rotation = 0.0;
      this.laps = 0;
      this.shapeIndex = 2;
      this.advance(0.0);
   }

   void advance(double dt) {
      dt = Math.max(0.0, Math.min(0.05, dt));
      this.phase += dt;
      int crossed = (int)Math.floor(this.phase / 1.675);
      this.phase -= crossed * 1.675;
      this.laps += crossed;
      this.base += dt / 2.4;
      double stretch;
      double catchup;
      if (this.phase < 0.63) {
         stretch = 1.0 - Math.pow(1.0 - this.phase / 0.63, 2.2);
         catchup = 0.0;
      } else if (this.phase < 0.78) {
         stretch = 1.0;
         catchup = 0.0;
      } else if (this.phase < 1.5) {
         stretch = 1.0;
         catchup = ease((this.phase - 0.78) / 0.72);
      } else {
         catchup = 1.0;
         stretch = 1.0;
      }

      this.tail = this.base + 0.6799999999999999 * (this.laps + catchup);
      this.head = this.base + 0.04 + 0.6799999999999999 * (this.laps + stretch);
      this.shapeIndex = (this.shapeIndex + crossed) % SHAPES.length;
      double mt = ease(clamp((this.phase - 0.924) / 0.5184));
      double[] from = SHAPES[this.shapeIndex];
      double[] to = SHAPES[(this.shapeIndex + 1) % SHAPES.length];
      double mid = 0.0;

      for (int i = 0; i < 256; i++) {
         mid += from[i] + to[i];
      }

      mid /= 512.0;

      for (int i = 0; i < 256; i++) {
         this.radii[i] = mt < 0.5 ? from[i] + (mid - from[i]) * mt * 2.0 : mid + (to[i] - mid) * (mt - 0.5) * 2.0;
      }

      double rate = Math.PI / 10;
      double multiplier = 1.0;
      double k = Math.toRadians(225.0) / (rate * 1.3);
      double whip = (this.phase - 0.78) / 1.3;
      double previous = (this.phase + 1.675 - 0.78) / 1.3;
      if (whip >= 0.0 && whip < 1.0) {
         multiplier += k * (1.0 - Math.cos((Math.PI * 2) * whip));
      }

      if (previous >= 0.0 && previous < 1.0) {
         multiplier += k * (1.0 - Math.cos((Math.PI * 2) * previous));
      }

      this.rotation += dt * rate * multiplier;
      this.measureOutline(this.rotation);
   }

   void softBurst() {
      System.arraycopy(SHAPES[0], 0, this.radii, 0, 256);
      this.measureOutline(-Math.PI / 2);
   }

   private void measureOutline(double angle) {
      this.cumulative[0] = 0.0;

      for (int i = 0; i <= 256; i++) {
         double theta = i / 256.0 * (Math.PI * 2) + angle;
         this.x[i] = this.radii[i % 256] * Math.cos(theta);
         this.y[i] = this.radii[i % 256] * Math.sin(theta);
         if (i > 0) {
            this.cumulative[i] = this.cumulative[i - 1] + Math.hypot(this.x[i] - this.x[i - 1], this.y[i] - this.y[i - 1]);
         }
      }
   }

   void track(Double path, double cx, double cy, double radius) {
      path.reset();
      path.moveTo(cx + this.x[0] * radius, cy + this.y[0] * radius);

      for (int i = 1; i <= 256; i++) {
         path.lineTo(cx + this.x[i] * radius, cy + this.y[i] * radius);
      }

      path.closePath();
   }

   void active(Double path, double cx, double cy, double radius) {
      path.reset();
      double length = this.cumulative[256];
      double start = (this.tail - Math.floor(this.tail)) * length;
      double end = (this.head - Math.floor(this.head)) * length;
      if (end <= start + 1.0E-9) {
         this.span(path, start, length, cx, cy, radius);
         this.span(path, 0.0, end, cx, cy, radius);
      } else {
         this.span(path, start, end, cx, cy, radius);
      }
   }

   void progress(Double path, double fraction, double cx, double cy, double radius) {
      if (fraction >= 1.0) {
         this.track(path, cx, cy, radius);
      } else {
         path.reset();
         this.span(path, 0.0, fraction * this.cumulative[256], cx, cy, radius);
      }
   }

   private void span(Double path, double start, double end, double cx, double cy, double radius) {
      if (!(end - start < 1.0E-9)) {
         boolean started = false;

         for (int i = 1; i <= 256; i++) {
            double a = this.cumulative[i - 1];
            double b = this.cumulative[i];
            if (!(b < start) && !(a > end)) {
               double segment = b - a == 0.0 ? 1.0E-9 : b - a;
               double t0 = (Math.max(a, start) - a) / segment;
               double t1 = (Math.min(b, end) - a) / segment;
               double x0 = this.x[i - 1] + (this.x[i] - this.x[i - 1]) * t0;
               double y0 = this.y[i - 1] + (this.y[i] - this.y[i - 1]) * t0;
               if (!started) {
                  path.moveTo(cx + radius * x0, cy + radius * y0);
                  started = true;
               } else {
                  path.lineTo(cx + radius * x0, cy + radius * y0);
               }

               path.lineTo(cx + radius * (this.x[i - 1] + (this.x[i] - this.x[i - 1]) * t1), cy + radius * (this.y[i - 1] + (this.y[i] - this.y[i - 1]) * t1));
            }
         }
      }
   }

   private static double[][] shapes() {
      double[][] result = new double[7][256];
      int[] passes = new int[]{3, 2, 5, 4, 3, 2, 1};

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
                  samples[i] = polygon(t, 4, -Math.PI / 4);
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

   private static double clamp(double value) {
      return Math.max(0.0, Math.min(1.0, value));
   }

   private static double ease(double t) {
      return t < 0.5 ? 2.0 * t * t : 1.0 - Math.pow(-2.0 * t + 2.0, 2.0) / 2.0;
   }
}
