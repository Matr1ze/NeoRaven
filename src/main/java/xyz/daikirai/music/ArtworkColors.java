package xyz.daikirai.music;

public final class ArtworkColors {
   private ArtworkColors() {
   }

   public static int dominant(int[] pixels) {
      int[] counts = new int[32768];
      long[] red = new long[32768];
      long[] green = new long[32768];
      long[] blue = new long[32768];
      int winner = -1;

      for (int pixel : pixels) {
         if (pixel >>> 24 >= 128) {
            int r = pixel >> 16 & 0xFF;
            int g = pixel >> 8 & 0xFF;
            int b = pixel & 0xFF;
            int bin = r >> 3 << 10 | g >> 3 << 5 | b >> 3;
            counts[bin]++;
            red[bin] += r;
            green[bin] += g;
            blue[bin] += b;
            if (winner < 0 || counts[bin] > counts[winner]) {
               winner = bin;
            }
         }
      }

      return winner < 0
         ? 0
         : 0xFF000000 | (int)(red[winner] / counts[winner]) << 16 | (int)(green[winner] / counts[winner]) << 8 | (int)(blue[winner] / counts[winner]);
   }
}
