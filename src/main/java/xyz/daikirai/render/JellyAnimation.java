package xyz.daikirai.render;

public final class JellyAnimation {
   public static final double LENGTH = 0.91667;
   private static final double[] TIMES = new double[]{0.0, 0.25, 0.45833, 0.70833, 0.91667};
   private static final double[] VALUES = new double[]{0.0, 1.0, 0.0, 1.0, 0.0};

   private JellyAnimation() {
   }

   public static double phase(double seconds) {
      return Math.max(0.0, seconds) % 0.91667;
   }

   public static float angle(double seconds) {
      return (float)(-360.0 * phase(seconds) / 0.91667);
   }

   public static float squash(double seconds) {
      double time = phase(seconds);
      int i = 0;

      while (i < TIMES.length - 2 && time > TIMES[i + 1]) {
         i++;
      }

      double t = (time - TIMES[i]) / (TIMES[i + 1] - TIMES[i]);
      double from = VALUES[i];
      double to = VALUES[i + 1];
      return (float)(from + (to - from) * t * t * (3.0 - 2.0 * t));
   }

   public static float heightScale(float squash, double compressionPercent) {
      return (float)(1.0 - compressionPercent / 100.0 * squash);
   }

   public static float widthScale(float squash, double widthPercent) {
      return (float)(1.0 + widthPercent / 100.0 * squash);
   }

   public static void main(String[] args) {
      assert Math.abs(squash(0.0)) < 1.0E-6;
      assert Math.abs(squash(0.25) - 1.0) < 1.0E-6;
      assert Math.abs(squash(0.45833)) < 1.0E-6;
      assert Math.abs(squash(0.70833) - 1.0) < 1.0E-6;
      assert Math.abs(squash(0.91667)) < 1.0E-6;
      assert Math.abs(heightScale(0.0F, 50.0) - 1.0) < 1.0E-6;
      assert Math.abs(heightScale(1.0F, 50.0) - 0.5) < 1.0E-6;
      assert Math.abs(heightScale(0.0F, 0.0) - 1.0) < 1.0E-6;
      assert Math.abs(widthScale(0.0F, 200.0) - 1.0) < 1.0E-6;
      assert Math.abs(widthScale(1.0F, 200.0) - 3.0) < 1.0E-6;
      assert Math.abs(squash(0.05) - 0.104) < 1.0E-6;
      assert Math.abs(squash(0.15) - 0.648) < 1.0E-6;
      assert Math.abs(squash(0.9) - 0.0181819354) < 1.0E-6;
      assert Math.abs(squash(0.3166678181818182) - 0.7583220985758712) < 1.0E-5;
      assert Math.abs(squash(0.6500023636363637) - 0.8620985322330896) < 1.0E-5;

      for (double t = 0.0; t < 60.0; t += 0.0037) {
         assert Math.abs(squash(t) - squash(t + 0.91667)) < 1.0E-4;
         assert squash(t) >= -1.0E-4 && squash(t) <= 1.0001;
      }

      assert Math.abs(angle(0.458335) + 180.0) < 1.0E-4;

      for (double compression : new double[]{0.0, 50.0, 90.0}) {
         for (double width : new double[]{0.0, 50.0, 200.0}) {
            for (double t = 0.0; t < 180.0; t += 0.023) {
               float q = squash(t);
               double scale = heightScale(q, compression);
               double offset = 1.62 * (scale - 1.0);
               assert Math.abs(1.62 + offset - 1.62 * scale) < 1.0E-6;
               assert scale > 0.0 && widthScale(q, width) >= 1.0;
            }
         }
      }

      System.out.println("JellyAnimation curve, scale extremes and rotation phase passed.");
   }
}
