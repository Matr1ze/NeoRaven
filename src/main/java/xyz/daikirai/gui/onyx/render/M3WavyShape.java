package xyz.daikirai.gui.onyx.render;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Shape;
import java.awt.geom.AffineTransform;
import java.awt.geom.PathIterator;
import java.awt.geom.Point2D.Double;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

final class M3WavyShape {
   static final double SIZE = 48.0;
   static final double THICKNESS = 4.0;
   static final double RADIUS = 22.0;
   static final double GAP = 1.0;
   static final double AMPLITUDE = 1.6;
   static final double WAVELENGTH = 15.0;
   private static final double TAU = Math.PI * 2;
   private static final double KAPPA = 0.5522848;
   private static final double SMOOTHNESS = 0.48;
   private double thickness = 4.0;
   private double radius = 22.0;
   private M3WavyShape.MeasuredPath base = new M3WavyShape.MeasuredPath(baseCircle(22.0));
   private M3WavyShape.MeasuredPath wave;
   private double cachedAmplitude = -1.0;

   boolean setThickness(double value) {
      value = Math.max(1.0, Math.min(8.0, value));
      if (this.thickness == value) {
         return false;
      }

      this.thickness = value;
      this.radius = 24.0 - this.thickness / 2.0;
      this.base = new M3WavyShape.MeasuredPath(baseCircle(this.radius));
      this.wave = null;
      this.cachedAmplitude = -1.0;
      return true;
   }

   void paint(Graphics2D target, double seconds, double progress, boolean indeterminate, double amplitudeFraction, int primary, int secondaryContainer) {
      Graphics2D g = (Graphics2D)target.create();

      try {
         g.translate(24.0, 24.0);
         double span = progress;
         double rotation = 0.0;
         if (indeterminate) {
            double ms = seconds * 1000.0 % 6000.0;
            rotation = 1080.0 * ms / 6000.0;

            for (int delay : new int[]{0, 1500, 3000, 4500}) {
               rotation += 90.0 * standard((ms - delay) / 500.0);
            }

            span = 0.1 + 0.77 * (standard(ms / 3000.0) - standard((ms - 3000.0) / 3000.0));
            amplitudeFraction = 1.0;
         }

         g.rotate(Math.toRadians(rotation - 90.0));
         double joinGap = Math.min(1.0, this.thickness * 0.35);
         double gap = indeterminate ? joinGap : joinGap * clamp(progress / 0.01);
         this.arc(g, span, 1.0 - span, gap, 0.0, false, secondaryContainer);
         this.arc(g, 0.0, span, 0.0, 1.6 * amplitudeFraction, true, primary);
      } finally {
         g.dispose();
      }
   }

   private void arc(Graphics2D g, double start, double span, double gap, double amplitude, boolean active, int color) {
      if (!(span <= 0.0) && (color >>> 24 & 0xFF) != 0) {
         double capAngle = this.thickness / 2.0 / this.radius;
         if (span >= 0.99) {
            double extra = (span - 0.99) / 0.01 * capAngle / Math.PI;
            span += extra;
            if (!active) {
               start -= extra / 2.0;
            }
         }

         double beginAngle = start * (Math.PI * 2) + gap / this.radius;
         double sweepAngle = span * (Math.PI * 2) - 2.0 * gap / this.radius;
         if (!(sweepAngle <= 0.0)) {
            g.setColor(new Color(color, true));
            boolean wavy = active && amplitude > 0.0;
            M3WavyShape.MeasuredPath path = wavy ? this.wave(amplitude) : null;
            if (sweepAngle < 2.0 * capAngle) {
               double ratio = sweepAngle / (2.0 * capAngle);
               double angle = beginAngle + sweepAngle / 2.0;
               Double p = wavy
                  ? path.at(mod1(angle / (Math.PI * 2)) * path.length / 2.0)
                  : new Double(this.radius * Math.cos(angle), this.radius * Math.sin(angle));
               double capRadius = this.thickness / 2.0 * ratio;
               g.fill(new java.awt.geom.Ellipse2D.Double(p.x - capRadius, p.y - capRadius, capRadius * 2.0, capRadius * 2.0));
            } else {
               double trimmedStart = beginAngle + capAngle;
               double trimmedSweep = sweepAngle - 2.0 * capAngle;
               Shape visible;
               if (wavy) {
                  visible = this.wavyArc(path, trimmedStart, trimmedSweep);
               } else {
                  visible = new java.awt.geom.Arc2D.Double(
                     -this.radius, -this.radius, this.radius * 2.0, this.radius * 2.0, -Math.toDegrees(trimmedStart), -Math.toDegrees(trimmedSweep), 0
                  );
               }

               g.setStroke(new BasicStroke((float)this.thickness, 1, 1));
               g.draw(visible);
            }
         }
      }
   }

   private Shape wavyArc(M3WavyShape.MeasuredPath wave, double start, double sweep) {
      java.awt.geom.Path2D.Double result = new java.awt.geom.Path2D.Double();
      int steps = Math.max(2, (int)Math.ceil(sweep / (Math.PI * 2) * 256.0));

      for (int i = 0; i <= steps; i++) {
         double angle = start + sweep * i / steps;
         double edgeDistance = Math.min(i, steps - i) * sweep / steps * this.radius;
         double taper = clamp(edgeDistance / 7.5);
         taper = taper * taper * (3.0 - 2.0 * taper);
         double r = this.radius + (wave.radiusAtAngle(angle) - this.radius) * taper;
         double x = r * Math.cos(angle);
         double y = r * Math.sin(angle);
         if (i == 0) {
            result.moveTo(x, y);
         } else {
            result.lineTo(x, y);
         }
      }

      return result;
   }

   private M3WavyShape.MeasuredPath wave(double amplitude) {
      if (this.wave != null && this.cachedAmplitude == amplitude) {
         return this.wave;
      }

      this.cachedAmplitude = amplitude;
      int cycleCount = 2 * Math.max(3, (int)(this.base.length / 15.0 / 2.0));
      double wavelength = this.base.length / cycleCount;
      int count = cycleCount * 2;
      Double[] anchors = new Double[count + 1];
      Double[] tangents = new Double[count + 1];

      for (int i = 0; i < count; i++) {
         double distance = wavelength * i / 2.0;
         Double p = this.base.at(distance);
         Double t = this.base.tangent(distance);
         if ((i & 1) == 1) {
            p.x = p.x - t.y * amplitude * 2.0;
            p.y = p.y + t.x * amplitude * 2.0;
         }

         anchors[i] = p;
         tangents[i] = t;
      }

      anchors[count] = anchors[0];
      tangents[count] = tangents[0];
      double handle = wavelength / 2.0 * 0.48;
      java.awt.geom.Path2D.Double p = new java.awt.geom.Path2D.Double();
      p.moveTo(anchors[0].x, anchors[0].y);

      for (int i = 1; i <= count; i++) {
         Double a = anchors[i - 1];
         Double b = anchors[i];
         Double u = tangents[i - 1];
         Double v = tangents[i];
         p.curveTo(a.x + handle * u.x, a.y + handle * u.y, b.x - handle * v.x, b.y - handle * v.y, b.x, b.y);
      }

      this.wave = new M3WavyShape.MeasuredPath(p);
      return this.wave;
   }

   private static java.awt.geom.Path2D.Double baseCircle(double radius) {
      java.awt.geom.Path2D.Double p = new java.awt.geom.Path2D.Double();
      p.moveTo(1.0, 0.0);

      for (int i = 0; i < 2; i++) {
         p.curveTo(1.0, 0.5522848, 0.5522848, 1.0, 0.0, 1.0);
         p.curveTo(-0.5522848, 1.0, -1.0, 0.5522848, -1.0, 0.0);
         p.curveTo(-1.0, -0.5522848, -0.5522848, -1.0, 0.0, -1.0);
         p.curveTo(0.5522848, -1.0, 1.0, -0.5522848, 1.0, 0.0);
      }

      p.transform(AffineTransform.getScaleInstance(radius, radius));
      return p;
   }

   static double clamp(double x) {
      return Math.max(0.0, Math.min(1.0, x));
   }

   private static double mod1(double x) {
      return x - Math.floor(x);
   }

   static double standard(double t) {
      return easing(t, 0.2, 0.0, 0.0, 1.0);
   }

   static double accelerate(double t) {
      return easing(t, 0.3, 0.0, 0.8, 0.2);
   }

   private static double easing(double x, double x1, double y1, double x2, double y2) {
      x = clamp(x);
      if (x != 0.0 && x != 1.0) {
         double low = 0.0;
         double high = 1.0;

         for (int i = 0; i < 30; i++) {
            double t = (low + high) / 2.0;
            if (cubic(t, x1, x2) < x) {
               low = t;
            } else {
               high = t;
            }
         }

         return cubic((low + high) / 2.0, y1, y2);
      } else {
         return x;
      }
   }

   private static double cubic(double t, double a, double b) {
      return 3.0 * (1.0 - t) * (1.0 - t) * t * a + 3.0 * (1.0 - t) * t * t * b + t * t * t;
   }

   private static final class MeasuredPath {
      final double[] x;
      final double[] y;
      final double[] distance;
      final double[] angles;
      final double length;

      MeasuredPath(Shape path) {
         List<Double> points = new ArrayList<>();
         PathIterator it = path.getPathIterator(null, 5.0E-4);
         double[] c = new double[6];

         while (!it.isDone()) {
            int type = it.currentSegment(c);
            if (type == 0 || type == 1) {
               Double p = new Double(c[0], c[1]);
               if (points.isEmpty() || points.get(points.size() - 1).distance(p) > 1.0E-12) {
                  points.add(p);
               }
            }

            it.next();
         }

         this.x = new double[points.size()];
         this.y = new double[this.x.length];
         this.distance = new double[this.x.length];
         this.angles = new double[this.x.length];

         for (int i = 0; i < this.x.length; i++) {
            this.x[i] = points.get(i).x;
            this.y[i] = points.get(i).y;
            double angle = Math.atan2(this.y[i], this.x[i]);
            if (i > 0) {
               while (angle < this.angles[i - 1] - Math.PI) {
                  angle += Math.PI * 2;
               }

               while (angle > this.angles[i - 1] + Math.PI) {
                  angle -= Math.PI * 2;
               }
            }

            this.angles[i] = angle;
            if (i > 0) {
               this.distance[i] = this.distance[i - 1] + Math.hypot(this.x[i] - this.x[i - 1], this.y[i] - this.y[i - 1]);
            }
         }

         this.length = this.distance[this.distance.length - 1];
      }

      double radiusAtAngle(double angle) {
         angle = M3WavyShape.mod1(angle / (Math.PI * 2)) * (Math.PI * 2);
         int at = Arrays.binarySearch(this.angles, angle);
         int i = Math.max(1, Math.min(this.angles.length - 1, at >= 0 ? at : -at - 1));
         double span = this.angles[i] - this.angles[i - 1];
         double t = span > 1.0E-12 ? (angle - this.angles[i - 1]) / span : 0.0;
         return Math.hypot(this.x[i - 1] + (this.x[i] - this.x[i - 1]) * t, this.y[i - 1] + (this.y[i] - this.y[i - 1]) * t);
      }

      private int index(double d) {
         int i = Arrays.binarySearch(this.distance, Math.max(0.0, Math.min(this.length, d)));
         return Math.max(1, Math.min(this.distance.length - 1, i >= 0 ? i : -i - 1));
      }

      Double at(double d) {
         d = Math.max(0.0, Math.min(this.length, d));
         int i = this.index(d);
         double t = (d - this.distance[i - 1]) / (this.distance[i] - this.distance[i - 1]);
         return new Double(this.x[i - 1] + t * (this.x[i] - this.x[i - 1]), this.y[i - 1] + t * (this.y[i] - this.y[i - 1]));
      }

      Double tangent(double d) {
         Double a = this.at(d <= 0.005 ? this.length + d - 0.005 : d - 0.005);
         Double b = this.at(d + 0.005 >= this.length ? d + 0.005 - this.length : d + 0.005);
         double n = a.distance(b);
         return new Double((b.x - a.x) / n, (b.y - a.y) / n);
      }

      java.awt.geom.Path2D.Double segment(double start, double span) {
         java.awt.geom.Path2D.Double p = new java.awt.geom.Path2D.Double();
         Double a = this.at(start);
         Double b = this.at(start + span);
         p.moveTo(a.x, a.y);

         for (int i = this.index(start); i < this.x.length && this.distance[i] < start + span; i++) {
            p.lineTo(this.x[i], this.y[i]);
         }

         p.lineTo(b.x, b.y);
         return p;
      }
   }
}
