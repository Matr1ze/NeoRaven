package xyz.daikirai.gui.onyx.render;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.opengl.GL11;
import xyz.daikirai.gui.onyx.material.Material;
import xyz.daikirai.gui.onyx.material.Theme;

public final class M3LoadingIndicator {
   public static final float MORPH_MS = 900.0F;
   public static final float SPIN_MS = 1800.0F;
   private static final float TAU = (float) (Math.PI * 2);
   private static final long START = System.nanoTime();
   private static Shader shader;
   private static boolean shaderFailed;
   private static final float[][] FORMS = new float[][]{
      {12.0F, 0.72F, 0.28F, 0.0F}, {9.0F, 0.68F, 0.32F, 0.0F}, {5.0F, 0.7F, 0.3F, 0.0F}, {9.0F, 0.68F, 0.32F, 1.0F}
   };
   private static final float QUAD = 1.4F;

   private M3LoadingIndicator() {
   }

   public static void draw(UI ui, float centerX, float centerY, float size) {
      draw(ui, centerX, centerY, size, Theme.scheme().primary);
   }

   public static void draw(UI ui, float centerX, float centerY, float size, int color) {
      if (ui != null && !(size <= 0.0F) && !Float.isNaN(size) && !Float.isInfinite(size)) {
         Shader shader = shader();
         if (shader != null && shader.valid()) {
            float milliseconds = (float)(System.nanoTime() - START) / 1000000.0F;
            float cycles = milliseconds / 900.0F;
            int index = (int)Math.floor(cycles);
            float eased = Ease.EMPHASIZED.get(cycles - index);
            float[] from = FORMS[Math.floorMod(index, FORMS.length)];
            float[] to = FORMS[Math.floorMod(index + 1, FORMS.length)];
            float radius = size * 0.5F;
            float circle = lerp(from[3], to[3], eased);
            float rotation = milliseconds / 1800.0F * (float) (Math.PI * 2);
            float scale = 1.0F - 0.05F * (1.0F - eased);
            int ink = Material.withAlpha(color, Material.alpha(color) / 255.0F * ui.alpha());
            float half = radius * 1.4F;
            float r = Material.red(ink) / 255.0F;
            float g = Material.green(ink) / 255.0F;
            float b = Material.blue(ink) / 255.0F;
            float a = Material.alpha(ink) / 255.0F;
            shader.use();
            shader.uniform1f("uPixel", pixel());
            shader.uniform1f("uSidesA", from[0]);
            shader.uniform1f("uApothemA", from[1] * radius);
            shader.uniform1f("uRoundA", from[2] * radius);
            shader.uniform1f("uSidesB", to[0]);
            shader.uniform1f("uApothemB", to[1] * radius);
            shader.uniform1f("uRoundB", to[2] * radius);
            shader.uniform1f("uMorph", eased);
            shader.uniform1f("uCircle", circle);
            shader.uniform1f("uRadius", radius);
            shader.uniform1f("uRotation", rotation);
            shader.uniform1f("uScale", scale);
            GlStateManager.func_179090_x();
            GL11.glBegin(7);
            vertex(centerX - half, centerY - half, centerX, centerY, r, g, b, a);
            vertex(centerX - half, centerY + half, centerX, centerY, r, g, b, a);
            vertex(centerX + half, centerY + half, centerX, centerY, r, g, b, a);
            vertex(centerX + half, centerY - half, centerX, centerY, r, g, b, a);
            GL11.glEnd();
            Shader.unbind();
            GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
            GlStateManager.func_179117_G();
         } else {
            ui.circle(centerX, centerY, size * 0.34F, color);
         }
      }
   }

   private static void vertex(float x, float y, float centerX, float centerY, float r, float g, float b, float a) {
      GL11.glColor4f(r, g, b, a);
      GL11.glTexCoord2f(x - centerX, y - centerY);
      GL11.glVertex2f(x, y);
   }

   private static float lerp(float from, float to, float t) {
      return from + (to - from) * t;
   }

   private static float pixel() {
      Minecraft mc = Minecraft.func_71410_x();
      int factor = mc == null ? 1 : new ScaledResolution(mc).func_78325_e();
      return 1.0F / Math.max(1, factor);
   }

   public static boolean ready() {
      Shader current = shader();
      return current != null && current.valid();
   }

   private static Shader shader() {
      if (shader == null && !shaderFailed) {
         shader = Shader.load("m3_loading", "onyx_shape");
         shaderFailed = !shader.valid();
      }

      return shader;
   }
}
