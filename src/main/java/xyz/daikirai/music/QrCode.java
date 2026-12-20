package xyz.daikirai.music;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;
import java.util.HashMap;
import java.util.Map;

public final class QrCode {
   private QrCode() {
   }

   public static boolean[][] encode(String content, int quietZone) {
      try {
         Map<EncodeHintType, Object> hints = new HashMap<>();
         hints.put(EncodeHintType.MARGIN, quietZone);
         hints.put(EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.M);
         hints.put(EncodeHintType.CHARACTER_SET, "UTF-8");
         BitMatrix matrix = new QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, 0, 0, hints);
         int width = matrix.getWidth();
         int height = matrix.getHeight();
         boolean[][] modules = new boolean[height][width];

         for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
               modules[y][x] = matrix.get(x, y);
            }
         }

         return modules;
      } catch (Throwable t) {
         return (boolean[][])null;
      }
   }
}
