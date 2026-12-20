package xyz.daikirai.util;

import java.awt.Color;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms.TransformType;
import net.minecraft.client.renderer.entity.RenderItem;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.resources.model.IBakedModel;
import net.minecraft.item.ItemStack;
import net.minecraftforge.client.ForgeHooksClient;
import org.lwjgl.opengl.GL11;
import xyz.daikirai.render.HandState;
import xyz.daikirai.via.modern.ViaModernItemUsePhysics;

public final class RenderUtils {
   private static final Minecraft mc = Minecraft.func_71410_x();
   public static int scaledWidth;
   public static int scaledWidthD;
   public static int scaledHeight;
   public static int scaledHeightD;
   public static int scaleFactor = 1;
   public static final double[] SIN_0_90 = new double[31];
   public static final double[] COS_0_90 = new double[31];
   public static final double[] SIN_90_180 = new double[31];
   public static final double[] COS_90_180 = new double[31];

   private RenderUtils() {
   }

   public static void updateResolution() {
      ScaledResolution sr = new ScaledResolution(mc);
      scaledWidth = sr.func_78326_a();
      scaledWidthD = (int)sr.func_78327_c();
      scaledHeight = sr.func_78328_b();
      scaledHeightD = (int)sr.func_78324_d();
      scaleFactor = sr.func_78325_e();
   }

   public static int rainbow(long speed, long... offset) {
      long l2 = System.currentTimeMillis() + (offset.length > 0 ? offset[0] : 0L);
      return Color.getHSBColor((float)(l2 % (15000L / speed)) / (15000.0F / (float)speed), 0.75F, 1.0F).getRGB();
   }

   public static int blend(Color color, Color color2, double d) {
      int n = (int)(d * 255.0);
      int n2 = 255 - n;
      int r = color.getRed() * n + color2.getRed() * n2 >> 8;
      int g = color.getGreen() * n + color2.getGreen() * n2 >> 8;
      int b = color.getBlue() * n + color2.getBlue() * n2 >> 8;
      return 0xFF000000 | r << 16 | g << 8 | b;
   }

   public static int withAlpha(int rgb, int alpha) {
      return rgb & 16777215 | alpha << 24;
   }

   public static int clampAlpha(int n) {
      if (n > 255) {
         return 255;
      } else {
         return n < 4 ? 4 : n;
      }
   }

   public static String dots(long period) {
      StringBuilder sb = new StringBuilder();
      int n = (int)(System.currentTimeMillis() / period % 4L);

      for (int i = 0; i < n; i++) {
         sb.append('.');
      }

      return sb.toString();
   }

   public static void resetColor() {
      GlStateManager.func_179131_c(1.0F, 1.0F, 1.0F, 1.0F);
   }

   public static void setColor(int n) {
      float a = (n >> 24 & 0xFF) / 255.0F;
      float r = (n >> 16 & 0xFF) / 255.0F;
      float g = (n >> 8 & 0xFF) / 255.0F;
      float b = (n & 0xFF) / 255.0F;
      GlStateManager.func_179131_c(r, g, b, a);
   }

   public static void roundedRectOutlined(float x, float y, float x2, float y2, float r, GuiColor fill, GuiColor c2, GuiColor c3) {
      x *= 2.0F;
      y *= 2.0F;
      x2 *= 2.0F;
      y2 *= 2.0F;
      GL11.glPushAttrib(1);
      GL11.glScaled(0.5, 0.5, 0.5);
      GL11.glEnable(3042);
      GL11.glDisable(3553);
      GL11.glEnable(2848);
      GL11.glBegin(9);
      GuiColor.apply(fill);
      float f6 = x + r;
      float f7 = y + r;
      float f8 = x2 - r;
      float f9 = y2 - r;

      for (int n = 0; n <= 30; n++) {
         GL11.glVertex2d(f6 + SIN_0_90[n] * -r, f7 + COS_0_90[n] * -r);
      }

      for (int var17 = 0; var17 <= 30; var17++) {
         GL11.glVertex2d(f6 + SIN_90_180[var17] * -r, f9 + COS_90_180[var17] * -r);
      }

      for (int var18 = 0; var18 <= 30; var18++) {
         GL11.glVertex2d(f8 + SIN_0_90[var18] * r, f9 + COS_0_90[var18] * r);
      }

      for (int var19 = 0; var19 <= 30; var19++) {
         GL11.glVertex2d(f8 + SIN_90_180[var19] * r, f7 + COS_90_180[var19] * r);
      }

      GL11.glEnd();
      GL11.glPushMatrix();
      GL11.glShadeModel(7425);
      GL11.glLineWidth(2.0F);
      GL11.glBegin(2);
      if (c2 != null) {
         GuiColor.apply(c2);
      }

      for (int var20 = 0; var20 <= 30; var20++) {
         GL11.glVertex2d(f6 + SIN_0_90[var20] * -r, f7 + COS_0_90[var20] * -r);
      }

      for (int var21 = 0; var21 <= 30; var21++) {
         GL11.glVertex2d(f6 + SIN_90_180[var21] * -r, f9 + COS_90_180[var21] * -r);
      }

      if (c3 != null) {
         GuiColor.apply(c3);
      }

      for (int var22 = 0; var22 <= 30; var22++) {
         GL11.glVertex2d(f8 + SIN_0_90[var22] * r, f9 + COS_0_90[var22] * r);
      }

      for (int var23 = 0; var23 <= 30; var23++) {
         GL11.glVertex2d(f8 + SIN_90_180[var23] * r, f7 + COS_90_180[var23] * r);
      }

      GL11.glEnd();
      GL11.glPopMatrix();
      GL11.glEnable(3553);
      GL11.glDisable(3042);
      GL11.glDisable(2848);
      GL11.glEnable(3553);
      GL11.glScaled(2.0, 2.0, 2.0);
      GL11.glPopAttrib();
      GL11.glLineWidth(1.0F);
      GL11.glShadeModel(7424);
      resetColor();
   }

   public static void roundedRect(float x, float y, float x2, float y2, float r, int color) {
      float var11;
      float var12;
      float var13;
      float var14;
      r = Math.min(r, Math.min(((var13 = x2 * 2.0F) - (var11 = x * 2.0F)) / 2.0F, ((var14 = y2 * 2.0F) - (var12 = y * 2.0F)) / 2.0F));
      float f6 = var11 + r;
      float f7 = var12 + r;
      float f8 = var13 - r;
      float f9 = var14 - r;
      GL11.glPushAttrib(0);
      GL11.glScaled(0.5, 0.5, 0.5);
      GL11.glEnable(3042);
      GL11.glDisable(3553);
      GL11.glEnable(2848);
      GL11.glBegin(9);
      setColor(color);

      for (int n = 0; n <= 30; n++) {
         GL11.glVertex2d(f6 + SIN_0_90[n] * -r, f7 + COS_0_90[n] * -r);
      }

      for (int var16 = 0; var16 <= 30; var16++) {
         GL11.glVertex2d(f6 + SIN_90_180[var16] * -r, f9 + COS_90_180[var16] * -r);
      }

      for (int var17 = 0; var17 <= 30; var17++) {
         GL11.glVertex2d(f8 + SIN_0_90[var17] * r, f9 + COS_0_90[var17] * r);
      }

      for (int var18 = 0; var18 <= 30; var18++) {
         GL11.glVertex2d(f8 + SIN_90_180[var18] * r, f7 + COS_90_180[var18] * r);
      }

      GL11.glEnd();
      GL11.glEnable(3553);
      GL11.glDisable(3042);
      GL11.glDisable(2848);
      GL11.glEnable(3553);
      GL11.glScaled(2.0, 2.0, 2.0);
      GL11.glPopAttrib();
      resetColor();
   }

   public static void rect(float x, float y, float x2, float y2, int color) {
      beginRect();
      rawRect(x, y, x2, y2, color);
      endRect();
   }

   public static void beginRect() {
      GlStateManager.func_179147_l();
      GlStateManager.func_179090_x();
      GlStateManager.func_179120_a(770, 771, 1, 0);
   }

   public static void rawRect(float f, float f2, float f3, float f4, int n) {
      if (f < f3) {
         float t = f;
         f = f3;
         f3 = t;
      }

      if (f2 < f4) {
         float t = f2;
         f2 = f4;
         f4 = t;
      }

      float a = (n >>> 24) / 255.0F;
      float r = (n >> 16 & 0xFF) / 255.0F;
      float g = (n >> 8 & 0xFF) / 255.0F;
      float b = (n & 0xFF) / 255.0F;
      GlStateManager.func_179131_c(r, g, b, a);
      Tessellator tessellator = Tessellator.func_178181_a();
      WorldRenderer wr = tessellator.func_178180_c();
      wr.func_181668_a(7, DefaultVertexFormats.field_181705_e);
      wr.func_181662_b(f, f4, 0.0).func_181675_d();
      wr.func_181662_b(f3, f4, 0.0).func_181675_d();
      wr.func_181662_b(f3, f2, 0.0).func_181675_d();
      wr.func_181662_b(f, f2, 0.0).func_181675_d();
      tessellator.func_78381_a();
   }

   public static void endRect() {
      resetColor();
      GlStateManager.func_179098_w();
      GlStateManager.func_179084_k();
   }

   public static void quad(double x, double y, double w, double h) {
      GL11.glBegin(7);
      GL11.glTexCoord2f(0.0F, 0.0F);
      GL11.glVertex2d(x, y + h);
      GL11.glTexCoord2f(1.0F, 0.0F);
      GL11.glVertex2d(x + w, y + h);
      GL11.glTexCoord2f(1.0F, 1.0F);
      GL11.glVertex2d(x + w, y);
      GL11.glTexCoord2f(0.0F, 1.0F);
      GL11.glVertex2d(x, y);
      GL11.glEnd();
   }

   public static void screenQuad() {
      quad(0.0, 0.0, scaledWidth, scaledHeight);
   }

   public static void drawItem(ItemStack stack, float x, float y) {
      if (stack != null && stack.func_77973_b() != null) {
         RenderItem renderItem = mc.func_175599_af();
         float oldZLevel = renderItem.field_77023_b;
         HandState state = stack.func_77962_s() ? new HandState() : null;

         try {
            if (state != null) {
               xyz.daikirai.gui.onyx.render.Shader.unbind();
               GlStateManager.func_179138_g(OpenGlHelper.field_77478_a);
               GlStateManager.func_179098_w();
               GlStateManager.func_179147_l();
               GlStateManager.func_179120_a(770, 771, 1, 771);
               GlStateManager.func_179141_d();
               GlStateManager.func_179092_a(516, 0.1F);
               GlStateManager.func_179126_j();
               GlStateManager.func_179132_a(true);
               GlStateManager.func_179143_c(515);
               GlStateManager.func_179128_n(5888);
               GlStateManager.func_179131_c(1.0F, 1.0F, 1.0F, 1.0F);
            }

            RenderHelper.func_74520_c();
            renderItem.field_77023_b = -100.0F;
            IBakedModel model = renderItem.func_175037_a().func_178089_a(stack);
            GlStateManager.func_179094_E();

            try {
               mc.func_110434_K().func_110577_a(TextureMap.field_110575_b);
               mc.func_110434_K().func_110581_b(TextureMap.field_110575_b).func_174936_b(false, false);
               GlStateManager.func_179091_B();
               GlStateManager.func_179147_l();
               GlStateManager.func_179112_b(770, 771);
               resetColor();
               if (!ViaModernItemUsePhysics.isShield(stack)) {
                  GlStateManager.func_179109_b(x, y, 100.0F + renderItem.field_77023_b);
                  GlStateManager.func_179109_b(8.0F, 8.0F, 0.0F);
                  GlStateManager.func_179152_a(1.0F, 1.0F, -1.0F);
                  GlStateManager.func_179152_a(0.5F, 0.5F, 0.5F);
                  if (model.func_177556_c()) {
                     GlStateManager.func_179152_a(40.0F, 40.0F, 40.0F);
                     GlStateManager.func_179114_b(210.0F, 1.0F, 0.0F, 0.0F);
                     GlStateManager.func_179114_b(-135.0F, 0.0F, 1.0F, 0.0F);
                     GlStateManager.func_179145_e();
                  } else {
                     GlStateManager.func_179152_a(64.0F, 64.0F, 64.0F);
                     GlStateManager.func_179114_b(180.0F, 1.0F, 0.0F, 0.0F);
                     GlStateManager.func_179140_f();
                  }

                  model = ForgeHooksClient.handleCameraTransforms(model, TransformType.GUI);
                  renderItem.func_180454_a(stack, model);
                  return;
               }

               GlStateManager.func_179109_b(x, y, 0.0F);
               renderItem.func_175042_a(stack, 0, 0);
            } finally {
               GlStateManager.func_179121_F();
            }
         } finally {
            renderItem.field_77023_b = oldZLevel;
            RenderHelper.func_74518_a();
            mc.func_110434_K().func_110577_a(TextureMap.field_110575_b);
            mc.func_110434_K().func_110581_b(TextureMap.field_110575_b).func_174935_a();
            GlStateManager.func_179101_C();
            GlStateManager.func_179140_f();
            if (state == null) {
               GlStateManager.func_179084_k();
            } else {
               state.close();
            }

            GlStateManager.func_179131_c(1.0F, 1.0F, 1.0F, 1.0F);
         }
      }
   }

   public static int blendInt(int n, int n2, double d) {
      int n3 = (int)(d * 255.0);
      int n4 = 255 - n3;
      int a = (n >> 24 & 0xFF) * n3 + (n2 >> 24 & 0xFF) * n4 >> 8;
      int r = (n >> 16 & 0xFF) * n3 + (n2 >> 16 & 0xFF) * n4 >> 8;
      int g = (n >> 8 & 0xFF) * n3 + (n2 >> 8 & 0xFF) * n4 >> 8;
      int b = (n & 0xFF) * n3 + (n2 & 0xFF) * n4 >> 8;
      return a << 24 | r << 16 | g << 8 | b;
   }

   public static void gradientRect(float f, float f2, float f3, float f4, int n, int n2) {
      if (f < f3) {
         float t = f;
         f = f3;
         f3 = t;
      }

      if (f2 < f4) {
         float t = f2;
         f2 = f4;
         f4 = t;
      }

      float a = (n >> 24 & 0xFF) / 255.0F;
      float r = (n >> 16 & 0xFF) / 255.0F;
      float g = (n >> 8 & 0xFF) / 255.0F;
      float b = (n & 0xFF) / 255.0F;
      float a2 = (n2 >> 24 & 0xFF) / 255.0F;
      float r2 = (n2 >> 16 & 0xFF) / 255.0F;
      float g2 = (n2 >> 8 & 0xFF) / 255.0F;
      float b2 = (n2 & 0xFF) / 255.0F;
      GlStateManager.func_179090_x();
      GlStateManager.func_179147_l();
      GlStateManager.func_179118_c();
      GlStateManager.func_179120_a(770, 771, 1, 0);
      GlStateManager.func_179103_j(7425);
      Tessellator tessellator = Tessellator.func_178181_a();
      WorldRenderer wr = tessellator.func_178180_c();
      wr.func_181668_a(7, DefaultVertexFormats.field_181706_f);
      wr.func_181662_b(f3, f2, 0.0).func_181666_a(r, g, b, a).func_181675_d();
      wr.func_181662_b(f, f2, 0.0).func_181666_a(r, g, b, a).func_181675_d();
      wr.func_181662_b(f, f4, 0.0).func_181666_a(r2, g2, b2, a2).func_181675_d();
      wr.func_181662_b(f3, f4, 0.0).func_181666_a(r2, g2, b2, a2).func_181675_d();
      tessellator.func_78381_a();
      GlStateManager.func_179103_j(7424);
      GlStateManager.func_179084_k();
      GlStateManager.func_179141_d();
      GlStateManager.func_179098_w();
   }

   public static void roundedRectBorder(float f, float f2, float f3, float f4, float f5, int n, int n2, int n3) {
      f *= 2.0F;
      f2 *= 2.0F;
      f3 *= 2.0F;
      f4 *= 2.0F;
      GL11.glPushAttrib(1);
      GL11.glScaled(0.5, 0.5, 0.5);
      GL11.glEnable(3042);
      GL11.glDisable(3553);
      GL11.glEnable(2848);
      GL11.glBegin(9);
      setColor(n);
      float f6 = f + f5;
      float f7 = f2 + f5;
      float f8 = f3 - f5;
      float f9 = f4 - f5;

      for (int i = 0; i <= 30; i++) {
         GL11.glVertex2d(f6 + SIN_0_90[i] * -f5, f7 + COS_0_90[i] * -f5);
      }

      for (int var17 = 0; var17 <= 30; var17++) {
         GL11.glVertex2d(f6 + SIN_90_180[var17] * -f5, f9 + COS_90_180[var17] * -f5);
      }

      for (int var18 = 0; var18 <= 30; var18++) {
         GL11.glVertex2d(f8 + SIN_0_90[var18] * f5, f9 + COS_0_90[var18] * f5);
      }

      for (int var19 = 0; var19 <= 30; var19++) {
         GL11.glVertex2d(f8 + SIN_90_180[var19] * f5, f7 + COS_90_180[var19] * f5);
      }

      GL11.glEnd();
      GL11.glPushMatrix();
      GL11.glShadeModel(7425);
      GL11.glLineWidth(2.0F);
      GL11.glBegin(2);
      if (n2 != 0) {
         setColor(n2);
      }

      for (int var20 = 0; var20 <= 30; var20++) {
         GL11.glVertex2d(f6 + SIN_0_90[var20] * -f5, f7 + COS_0_90[var20] * -f5);
      }

      for (int var21 = 0; var21 <= 30; var21++) {
         GL11.glVertex2d(f6 + SIN_90_180[var21] * -f5, f9 + COS_90_180[var21] * -f5);
      }

      if (n3 != 0) {
         setColor(n3);
      }

      for (int var22 = 0; var22 <= 30; var22++) {
         GL11.glVertex2d(f8 + SIN_0_90[var22] * f5, f9 + COS_0_90[var22] * f5);
      }

      for (int var23 = 0; var23 <= 30; var23++) {
         GL11.glVertex2d(f8 + SIN_90_180[var23] * f5, f7 + COS_90_180[var23] * f5);
      }

      GL11.glEnd();
      GL11.glPopMatrix();
      GL11.glEnable(3553);
      GL11.glDisable(3042);
      GL11.glDisable(2848);
      GL11.glEnable(3553);
      GL11.glScaled(2.0, 2.0, 2.0);
      GL11.glPopAttrib();
      GL11.glLineWidth(1.0F);
      GL11.glShadeModel(7424);
      resetColor();
   }

   public static void roundedRectGradient(float f, float f2, float f3, float f4, float f5, int n, int n2, int n3, int n4) {
      float var14;
      float var15;
      float var16;
      float var17;
      f5 = Math.min(f5, Math.min(((var16 = f3 * 2.0F) - (var14 = f * 2.0F)) / 2.0F, ((var17 = f4 * 2.0F) - (var15 = f2 * 2.0F)) / 2.0F));
      float f6 = var14 + f5;
      float f7 = var15 + f5;
      float f8 = var16 - f5;
      float f9 = var17 - f5;
      GL11.glEnable(3042);
      GL11.glDisable(3553);
      GL11.glBlendFunc(770, 771);
      GL11.glEnable(2848);
      GL11.glShadeModel(7425);
      GL11.glPushAttrib(0);
      GL11.glScaled(0.5, 0.5, 0.5);
      GL11.glEnable(3042);
      GL11.glDisable(3553);
      GL11.glEnable(2848);
      GL11.glShadeModel(7425);
      GL11.glBegin(9);
      setColor(n);

      for (int i = 0; i <= 30; i++) {
         GL11.glVertex2d(f6 + SIN_0_90[i] * -f5, f7 + COS_0_90[i] * -f5);
      }

      setColor(n2);

      for (int var19 = 0; var19 <= 30; var19++) {
         GL11.glVertex2d(f6 + SIN_90_180[var19] * -f5, f9 + COS_90_180[var19] * -f5);
      }

      setColor(n3);

      for (int var20 = 0; var20 <= 30; var20++) {
         GL11.glVertex2d(f8 + SIN_0_90[var20] * f5, f9 + COS_0_90[var20] * f5);
      }

      setColor(n4);

      for (int var21 = 0; var21 <= 30; var21++) {
         GL11.glVertex2d(f8 + SIN_90_180[var21] * f5, f7 + COS_90_180[var21] * f5);
      }

      GL11.glEnd();
      GL11.glEnable(3553);
      GL11.glDisable(3042);
      GL11.glDisable(2848);
      GL11.glDisable(3042);
      GL11.glEnable(3553);
      GL11.glScaled(2.0, 2.0, 2.0);
      GL11.glPopAttrib();
      GL11.glEnable(3553);
      GL11.glDisable(3042);
      GL11.glDisable(2848);
      GL11.glShadeModel(7424);
      resetColor();
   }

   public static void shadowText(String s, float x, float y, int color) {
      GlStateManager.func_179147_l();
      mc.field_71466_p.func_175065_a(s, x, y, color, true);
      GlStateManager.func_179084_k();
      resetColor();
   }

   static {
      for (int n = 0; n <= 90; n += 3) {
         double d = n * (float) (Math.PI / 180.0);
         SIN_0_90[n / 3] = Math.sin(d);
         COS_0_90[n / 3] = Math.cos(d);
      }

      for (int n = 90; n <= 180; n += 3) {
         double d = n * (float) (Math.PI / 180.0);
         SIN_90_180[(n - 90) / 3] = Math.sin(d);
         COS_90_180[(n - 90) / 3] = Math.cos(d);
      }
   }
}
