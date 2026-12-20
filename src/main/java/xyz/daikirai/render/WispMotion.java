package xyz.daikirai.render;

import java.util.ArrayDeque;
import java.util.Deque;

public final class WispMotion {
   public static final int COUNT = 3;
   private static final double TAU = Math.PI * 2;
   private static final long SAMPLE = 8333333L;
   public final WispMotion.Point[] points = new WispMotion.Point[3];
   public final Deque<WispMotion.Sample>[] trails;
   private final WispMotion.Point[] from = new WispMotion.Point[3];
   private final WispMotion.Point[] velocity = new WispMotion.Point[3];
   private final WispMotion.Point[] launchVelocity = new WispMotion.Point[3];
   private long key = Long.MIN_VALUE;
   private long changed;
   private long previousTime;
   private long sampled;

   public WispMotion() {
      this.trails = new Deque[3];

      for (int i = 0; i < 3; i++) {
         this.trails[i] = new ArrayDeque<>();
      }
   }

   public static WispMotion.Point weapon(int orb, double seconds, double speed, double radius) {
      return weapon(orb, seconds, speed, radius, 0L);
   }

   public static WispMotion.Point weapon(int orb, double seconds, double speed, double radius, long seed) {
      double t = seconds * speed * 2.1;
      long s = seed + orb * 7146057691288625177L;
      return new WispMotion.Point(
         radius * (0.34 * noise(s, t) + 0.1 * noise(s + 11L, t * 1.63 + 7.4)),
         radius * (0.038 * noise(s + 23L, t * 0.71 + 2.3) + 0.012 * noise(s + 31L, t * 1.27 + 9.1)),
         radius * (0.23 * noise(s + 47L, t * 0.89 + 4.8) + 0.07 * noise(s + 59L, t * 1.49 + 1.2))
      );
   }

   private static double random(long seed, long index) {
      long x = seed + index * -7046029254386353131L;
      x = (x ^ x >>> 30) * -4658895280553007687L;
      x = (x ^ x >>> 27) * -7723592293110705685L;
      return ((x ^ x >>> 31) >>> 11) * 2.220446E-16F - 1.0;
   }

   private static double noise(long seed, double time) {
      long n = (long)Math.floor(time);
      double t = time - n;
      double a = random(seed, n - 1L);
      double b = random(seed, n);
      double c = random(seed, n + 1L);
      double d = random(seed, n + 2L);
      return 0.5 * (2.0 * b + (c - a) * t + (2.0 * a - 5.0 * b + 4.0 * c - d) * t * t + (-a + 3.0 * b - 3.0 * c + d) * t * t * t);
   }

   public static WispMotion.Point home(int orb, double seconds, double speed, double radius, double height) {
      double a = seconds * 2.8 * speed + orb * (Math.PI * 2) / 3.0;
      return new WispMotion.Point(radius * Math.cos(a), height * (0.53 + 0.36 * Math.sin(a + orb * 0.48)), radius * Math.sin(a));
   }

   public static WispMotion.Point strike(int orb, double seconds, double speed, double radius, double height) {
      double a = seconds * 3.8 * speed + orb * (Math.PI * 2) / 3.0;
      double x = radius * Math.sin(a);
      double z = radius * 0.72 * Math.sin(2.0 * a);
      double angle = seconds * 0.28 + orb * 0.8;
      double c = Math.cos(angle);
      double s = Math.sin(angle);
      return new WispMotion.Point(x * c - z * s, height * (0.5 + 0.37 * Math.sin(a)), x * s + z * c);
   }

   public void clear() {
      this.key = Long.MIN_VALUE;
      this.changed = this.previousTime = this.sampled = 0L;

      for (int i = 0; i < 3; i++) {
         this.points[i] = this.from[i] = this.velocity[i] = this.launchVelocity[i] = null;
         this.trails[i].clear();
      }
   }

   public boolean settled(long now) {
      return this.points[0] != null && now - this.changed >= 320000000L;
   }

   public boolean at(long destination) {
      return this.key == destination;
   }

   public double progress(long now) {
      return Math.max(0.0, Math.min(1.0, (now - this.changed) / 3.2E8));
   }

   public void update(long now, long destination, WispMotion.Point[] desired, double lifetime) {
      WispMotion.Point[] before = (WispMotion.Point[])this.points.clone();
      if (this.points[0] == null) {
         this.key = destination;
         this.changed = now - 320000000L;

         for (int i = 0; i < 3; i++) {
            this.points[i] = this.from[i] = desired[i];
            this.velocity[i] = this.launchVelocity[i] = new WispMotion.Point(0.0, 0.0, 0.0);
         }

         before = (WispMotion.Point[])this.points.clone();
      } else if (this.key != destination) {
         this.key = destination;
         this.changed = now;

         for (int i = 0; i < 3; i++) {
            this.from[i] = this.points[i];
            this.launchVelocity[i] = this.velocity[i];
         }
      }

      double t = this.progress(now);
      double blend = t * t * (3.0 - 2.0 * t);
      double carry = 0.32 * t * (1.0 - t) * (1.0 - t);

      for (int i = 0; i < 3; i++) {
         this.points[i] = WispMotion.Point.mix(this.from[i], desired[i], blend).plus(this.launchVelocity[i].times(carry));
         if (this.previousTime != 0L && now > this.previousTime && now - this.previousTime < 250000000L) {
            this.velocity[i] = this.points[i].minus(before[i]).times(1.0E9 / (now - this.previousTime));
         }
      }

      if (this.previousTime == 0L || now - this.previousTime > 250000000L || now < this.previousTime) {
         for (Deque<WispMotion.Sample> trail : this.trails) {
            trail.clear();
         }

         this.sampled = now - 8333333L;
         this.previousTime = now;
      }

      long start = this.sampled + 8333333L;

      for (long time = start; time <= now; time += 8333333L) {
         double k = now == this.previousTime ? 1.0 : Math.max(0.0, Math.min(1.0, (double)(time - this.previousTime) / (now - this.previousTime)));

         for (int i = 0; i < 3; i++) {
            this.trails[i].addLast(new WispMotion.Sample(WispMotion.Point.mix(before[i], this.points[i], k), time));
         }

         this.sampled = time;
      }

      long oldest = now - (long)(lifetime * 1.0E9);

      for (Deque<WispMotion.Sample> trail : this.trails) {
         while (!trail.isEmpty() && (trail.peekFirst().time < oldest || trail.size() > 160)) {
            trail.removeFirst();
         }
      }

      this.previousTime = now;
   }

   public static final class Point {
      public final double x;
      public final double y;
      public final double z;

      public Point(double x, double y, double z) {
         this.x = x;
         this.y = y;
         this.z = z;
      }

      public WispMotion.Point plus(WispMotion.Point p) {
         return new WispMotion.Point(this.x + p.x, this.y + p.y, this.z + p.z);
      }

      public WispMotion.Point minus(WispMotion.Point p) {
         return new WispMotion.Point(this.x - p.x, this.y - p.y, this.z - p.z);
      }

      public WispMotion.Point times(double s) {
         return new WispMotion.Point(this.x * s, this.y * s, this.z * s);
      }

      public WispMotion.Point cross(WispMotion.Point p) {
         return new WispMotion.Point(this.y * p.z - this.z * p.y, this.z * p.x - this.x * p.z, this.x * p.y - this.y * p.x);
      }

      public double length() {
         return Math.sqrt(this.x * this.x + this.y * this.y + this.z * this.z);
      }

      public WispMotion.Point unit() {
         double n = this.length();
         return n < 1.0E-9 ? new WispMotion.Point(1.0, 0.0, 0.0) : this.times(1.0 / n);
      }

      public static WispMotion.Point mix(WispMotion.Point a, WispMotion.Point b, double t) {
         return new WispMotion.Point(a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t, a.z + (b.z - a.z) * t);
      }
   }

   public static final class Sample {
      public final WispMotion.Point point;
      public final long time;

      public Sample(WispMotion.Point point, long time) {
         this.point = point;
         this.time = time;
      }
   }
}
