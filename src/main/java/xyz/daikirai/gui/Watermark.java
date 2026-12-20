package xyz.daikirai.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.util.MathHelper;
import xyz.daikirai.module.ClickGuiModule;
import xyz.daikirai.util.RenderUtils;

public final class Watermark {
   private static final Minecraft mc = Minecraft.func_71410_x();
   public static String userId = "1";

   public static String username() {
      return mc.func_110432_I().func_111285_a();
   }

   private Watermark() {
   }

   public static void render(int x, int y, boolean animate) {
      FontRenderer fr = mc.field_71466_p;
      int cx = x;
      int color = ClickGuiModule.watermarkColor.rgb;
      String user = username();
      fr.func_175063_a("welcome, ", cx, y - 20, color);
      cx += 45;
      int end = rainbowText(user, cx, y - 20, fr);
      fr.func_175063_a(" #" + userId, end, y - 20, color);
      fr.func_175063_a("neoraven premium-20", x, y - 10, color);
      scramble("dev. ", "blowsy", x, y, animate, fr);
   }

   private static int rainbowText(String s, int x, int y, FontRenderer fr) {
      if (s.isEmpty()) {
         return x;
      }

      long offset = 0L;

      for (int i = 0; i < s.length(); i++) {
         char c = s.charAt(i);
         fr.func_175065_a(String.valueOf(c), x, y, RenderUtils.rainbow(3L, offset), true);
         x += fr.func_78263_a(c);
         if (c != ' ') {
            offset -= 90L;
         }
      }

      RenderUtils.resetColor();
      return x;
   }

   private static void scramble(String prefix, String name, float x, float y, boolean animate, FontRenderer fr) {
      long now = System.currentTimeMillis();
      int base = ClickGuiModule.watermarkColor.rgb;
      fr.func_175063_a(prefix, x, y, base);
      float cx = x + fr.func_78256_a(prefix);
      long since = now - ClickGui.openedAt;

      for (int i = 0; i < name.length(); i++) {
         char c = name.charAt(i);
         float reveal = animate ? MathHelper.func_76131_a(((float)since - i * 110.0F) / 400.0F, 0.0F, 1.0F) : 1.0F;
         if (!(reveal <= 0.0F)) {
            char shown = c;
            if (reveal < 0.75F && (now / 45L + i) % 3L != 0L) {
               shown = (char)(97 + Math.abs((int)(now / 35L + i * 13)) % 26);
            }

            float bob = (float)Math.sin(now / 220.0 + i * 0.7) * 0.6F * reveal;
            double wave = now % 1800L / 1800.0 * (name.length() + 4) - 2.0;
            double dist = Math.abs(i - wave);
            float glow = (float)Math.max(0.0, 1.0 - dist / 1.5);
            int r = base >> 16 & 0xFF;
            int g = base >> 8 & 0xFF;
            int b = base & 0xFF;
            r = Math.min(255, (int)(r + (255 - r) * glow * 0.8F));
            g = Math.min(255, (int)(g + (255 - g) * glow * 0.8F));
            b = Math.min(255, (int)(b + (255 - b) * glow * 0.8F));
            int a = (int)(255.0F * reveal);
            fr.func_175063_a(String.valueOf(shown), cx, y + bob, a << 24 | r << 16 | g << 8 | b);
            cx += fr.func_78263_a(c);
         }
      }

      RenderUtils.resetColor();
   }
}
