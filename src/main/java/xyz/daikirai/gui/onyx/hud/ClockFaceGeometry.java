package xyz.daikirai.gui.onyx.hud;

final class ClockFaceGeometry {
   static final float SVG_SIZE = 600.0F;
   static final float HOUR_LENGTH = 117.0F;
   static final float MINUTE_LENGTH = 166.0F;
   static final float STROKE = 40.0F;
   static final float DOT_ORBIT = 212.0F;
   static final float DOT_RADIUS = 24.0F;
   private static final double[][] HARMONICS = new double[][]{
      {1.0, 2.4321, 1.6149},
      {2.0, -0.0654, -0.0012},
      {6.0, -0.0417, 0.029},
      {11.0, -0.4806, 0.2322},
      {12.0, 7.8021, 0.8019},
      {13.0, 0.4474, 0.3325},
      {16.0, -0.0703, -3.0E-4},
      {24.0, 0.4594, 0.1249}
   };
   static final double[][] OUTLINE = outline();

   private ClockFaceGeometry() {
   }

   static double radius(double angle) {
      double result = 257.7628;

      for (double[] h : HARMONICS) {
         result += h[1] * Math.cos(h[0] * angle) + h[2] * Math.sin(h[0] * angle);
      }

      return result;
   }

   private static double[][] outline() {
      double[][] points = new double[361][2];

      for (int i = 0; i <= 360; i++) {
         double a = i * Math.PI / 180.0;
         double r = radius(a);
         points[i][0] = Math.round((300.0 + r * Math.sin(a)) * 100.0) / 100.0;
         points[i][1] = Math.round((300.0 - r * Math.cos(a)) * 100.0) / 100.0;
      }

      return points;
   }
}
