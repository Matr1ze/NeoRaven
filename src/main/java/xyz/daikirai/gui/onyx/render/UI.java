package xyz.daikirai.gui.onyx.render;

import java.nio.Buffer;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.util.glu.GLU;
import xyz.daikirai.gui.onyx.LegacyText;
import xyz.daikirai.gui.onyx.hud.HudReturn;
import xyz.daikirai.gui.onyx.hud.HudViewMotion;
import xyz.daikirai.gui.onyx.material.Material;
import xyz.daikirai.gui.onyx.material.Scheme;
import xyz.daikirai.gui.onyx.material.Theme;
import xyz.daikirai.module.render.RainGlassModule;

public final class UI {
   public static final int ALIGN_LEFT = 0;
   public static final int ALIGN_CENTER = 1;
   public static final int ALIGN_RIGHT = 2;
   public static final float DEFAULT_TINT_COVERAGE = 0.88F;
   private static final float DISPERSION_HALO = 12.0F;
   private static final FloatBuffer PROJECTION_BUFFER = BufferUtils.createFloatBuffer(16);
   private static final FloatBuffer MODELVIEW_BUFFER = BufferUtils.createFloatBuffer(16);
   private static final IntBuffer VIEWPORT_BUFFER = BufferUtils.createIntBuffer(16);
   private static final FloatBuffer SCREEN_BUFFER = BufferUtils.createFloatBuffer(3);
   private static Shader shapeShader;
   private static Shader steppedShader;
   private static Shader frostShader;
   private static Shader hudFrostShader;
   private static Shader hudBloomShader;
   private static UI vanillaHud;
   private static Shader rainGlassShader;
   private static Shader liquidWaveShader;
   private static Shader imageShader;
   private static boolean shapeFailed;
   private static boolean frostFailed;
   private static boolean imageFailed;
   private final Deque<int[]> scissors = new ArrayDeque<>();
   private final Deque<Float> savedAlphas = new ArrayDeque<>();
   private final Deque<Float> savedPixels = new ArrayDeque<>();
   private float alpha = 1.0F;
   private float pixel = 1.0F;
   private float surfaceAlpha = 1.0F;
   private boolean hudReturnTransform;

   public UI() {
      if (shapeShader == null && !shapeFailed) {
         shapeShader = Shader.load("onyx_shape");
         shapeFailed = !shapeShader.valid();
      }

      if (frostShader == null && !frostFailed) {
         frostShader = Shader.load("onyx_frost");
         frostFailed = !frostShader.valid();
      }

      if (imageShader == null && !imageFailed) {
         imageShader = Shader.load("onyx_image");
         imageFailed = !imageShader.valid();
      }
   }

   public void begin() {
      HudViewMotion.beginElement();
      Minecraft mc = Minecraft.func_71410_x();
      this.pixel = 1.0F / Math.max(1, new ScaledResolution(mc).func_78325_e());
      this.alpha = 1.0F;
      this.savedAlphas.clear();
      this.savedPixels.clear();
      GlStateManager.func_179140_f();
      GlStateManager.func_179106_n();
      GlStateManager.func_179138_g(OpenGlHelper.field_77476_b);
      GlStateManager.func_179098_w();
      GlStateManager.func_179090_x();
      GlStateManager.func_179138_g(OpenGlHelper.field_77478_a);
      GL11.glTexEnvi(8960, 8704, 8448);
      GlStateManager.func_179084_k();
      GlStateManager.func_179147_l();
      GlStateManager.func_179120_a(770, 771, 1, 771);
      GlStateManager.func_179118_c();
      GlStateManager.func_179097_i();
      GlStateManager.func_179103_j(7425);
      float returning = HudReturn.elapsed();
      if (returning >= 0.0F) {
         float displacement = HudReturn.displacement(returning);
         ScaledResolution resolution = new ScaledResolution(mc);
         float cx = resolution.func_78326_a() / 2.0F;
         float cy = resolution.func_78328_b() / 2.0F;
         GlStateManager.func_179094_E();
         this.hudReturnTransform = true;
         GlStateManager.func_179109_b(cx, cy + 16.0F * displacement, 0.0F);
         float size = 1.0F - 0.1F * displacement;
         GlStateManager.func_179152_a(size, size, 1.0F);
         GlStateManager.func_179109_b(-cx, -cy, 0.0F);
         this.alpha = Math.min(1.0F, 0.25F + returning / 0.16F);
      }
   }

   public void end() {
      if (this.hudReturnTransform) {
         GlStateManager.func_179121_F();
         this.hudReturnTransform = false;
      }

      while (!this.scissors.isEmpty()) {
         this.scissorPop();
      }

      Shader.unbind();
      GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
      GlStateManager.func_179117_G();
      GlStateManager.func_179103_j(7424);
      GlStateManager.func_179090_x();
      GlStateManager.func_179098_w();
      GlStateManager.func_179097_i();
      GlStateManager.func_179126_j();
      GlStateManager.func_179132_a(true);
      GlStateManager.func_179143_c(515);
      GlStateManager.func_179118_c();
      GlStateManager.func_179141_d();
      GlStateManager.func_179092_a(516, 0.1F);
      GlStateManager.func_179084_k();
      GlStateManager.func_179147_l();
      GlStateManager.func_179120_a(770, 771, 1, 771);
      this.alpha = 1.0F;
      this.pixel = 1.0F;
   }

   public float alpha() {
      return this.alpha;
   }

   public void alphaPush(float factor) {
      this.savedAlphas.push(this.alpha);
      this.alpha = Material.clamp(this.alpha * factor, 0.0F, 1.0F);
   }

   public void alphaPop() {
      if (!this.savedAlphas.isEmpty()) {
         this.alpha = this.savedAlphas.pop();
      }
   }

   public void push() {
      this.savedPixels.push(this.pixel);
      GlStateManager.func_179094_E();
   }

   public void pop() {
      GlStateManager.func_179121_F();
      if (!this.savedPixels.isEmpty()) {
         this.pixel = this.savedPixels.pop();
      }
   }

   public void translate(float x, float y) {
      HudViewMotion.orientElement(x);
      GlStateManager.func_179109_b(x, y, 0.0F);
   }

   public void albumQuad(ResourceLocation texture, float x1, float y1, float x2, float y2, float x3, float y3, float x4, float y4, float alpha) {
      if (texture != null && !(alpha <= 0.001F)) {
         Minecraft.func_71410_x().func_110434_K().func_110577_a(texture);
         GlStateManager.func_179098_w();
         GlStateManager.func_179147_l();
         GlStateManager.func_179120_a(770, 771, 1, 771);
         GL11.glColor4f(1.0F, 1.0F, 1.0F, Material.clamp(alpha, 0.0F, 1.0F));
         GL11.glBegin(7);
         GL11.glTexCoord2f(1.0F, 0.0F);
         GL11.glVertex2f(x1, y1);
         GL11.glTexCoord2f(1.0F, 1.0F);
         GL11.glVertex2f(x2, y2);
         GL11.glTexCoord2f(0.0F, 1.0F);
         GL11.glVertex2f(x3, y3);
         GL11.glTexCoord2f(0.0F, 0.0F);
         GL11.glVertex2f(x4, y4);
         GL11.glEnd();
         GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
         GlStateManager.func_179090_x();
      }
   }

   public void scale(float factor, float centerX, float centerY) {
      GlStateManager.func_179109_b(centerX, centerY, 0.0F);
      GlStateManager.func_179152_a(factor, factor, 1.0F);
      GlStateManager.func_179109_b(-centerX, -centerY, 0.0F);
      if (factor > 0.0F) {
         this.pixel /= factor;
      }
   }

   public void scissorPush(float x, float y, float w, float h) {
      int[] rect = windowRect(x, y, x + w, y + h);
      int[] parent = this.scissors.peek();
      if (parent != null) {
         rect = intersect(rect, parent);
      }

      this.scissors.push(rect);
      applyScissor(rect);
   }

   public void scissorPop() {
      if (!this.scissors.isEmpty()) {
         this.scissors.pop();
         int[] parent = this.scissors.peek();
         if (parent == null) {
            GL11.glDisable(3089);
         } else {
            applyScissor(parent);
         }
      }
   }

   private static void applyScissor(int[] rect) {
      GL11.glEnable(3089);
      GL11.glScissor(rect[0], rect[1], rect[2], rect[3]);
   }

   public static void pushVanillaClip(float left, float top, float right, float bottom) {
      int[] rect = windowRect(left, top, right, bottom);
      GL11.glPushAttrib(524288);
      if (GL11.glIsEnabled(3089)) {
         ((Buffer)VIEWPORT_BUFFER).clear();
         GL11.glGetInteger(3088, VIEWPORT_BUFFER);
         rect = intersect(rect, new int[]{VIEWPORT_BUFFER.get(0), VIEWPORT_BUFFER.get(1), VIEWPORT_BUFFER.get(2), VIEWPORT_BUFFER.get(3)});
      }

      applyScissor(rect);
   }

   public static void popVanillaClip() {
      GL11.glPopAttrib();
   }

   private static int[] intersect(int[] a, int[] b) {
      int x = Math.max(a[0], b[0]);
      int y = Math.max(a[1], b[1]);
      int right = Math.min(a[0] + a[2], b[0] + b[2]);
      int top = Math.min(a[1] + a[3], b[1] + b[3]);
      return new int[]{x, y, Math.max(0, right - x), Math.max(0, top - y)};
   }

   private static int[] windowRect(float x0, float y0, float x1, float y1) {
      float[] a = project(x0, y0);
      float[] b = project(x1, y1);
      int x = Math.round(Math.min(a[0], b[0]));
      int y = Math.round(Math.min(a[1], b[1]));
      int right = Math.round(Math.max(a[0], b[0]));
      int top = Math.round(Math.max(a[1], b[1]));
      return new int[]{x, y, Math.max(0, right - x), Math.max(0, top - y)};
   }

   private static float[] project(float x, float y) {
      ((Buffer)MODELVIEW_BUFFER).clear();
      ((Buffer)PROJECTION_BUFFER).clear();
      ((Buffer)VIEWPORT_BUFFER).clear();
      ((Buffer)SCREEN_BUFFER).clear();
      GL11.glGetFloat(2982, MODELVIEW_BUFFER);
      GL11.glGetFloat(2983, PROJECTION_BUFFER);
      GL11.glGetInteger(2978, VIEWPORT_BUFFER);
      GLU.gluProject(x, y, 0.0F, MODELVIEW_BUFFER, PROJECTION_BUFFER, VIEWPORT_BUFFER, SCREEN_BUFFER);
      return new float[]{SCREEN_BUFFER.get(0), SCREEN_BUFFER.get(1)};
   }

   public void rect(float x, float y, float w, float h, int color) {
      this.shape(x, y, w, h, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, color, color, color, color);
   }

   public void rounded(float x, float y, float w, float h, float radius, int color) {
      float r = Theme.radius(radius, w, h);
      this.shape(x, y, w, h, r, r, r, r, 0.0F, 0.0F, color, color, color, color);
   }

   public void roundedCorners(float x, float y, float w, float h, float topLeft, float topRight, float bottomRight, float bottomLeft, int color) {
      this.roundedCorners(x, y, w, h, topLeft, topRight, bottomRight, bottomLeft, color, false, false);
   }

   public void roundedCorners(
      float x, float y, float w, float h, float topLeft, float topRight, float bottomRight, float bottomLeft, int color, boolean joinTop, boolean joinBottom
   ) {
      this.shape(
         x,
         y,
         w,
         h,
         Theme.radius(topLeft, w, h),
         Theme.radius(topRight, w, h),
         Theme.radius(bottomRight, w, h),
         Theme.radius(bottomLeft, w, h),
         0.0F,
         0.0F,
         color,
         color,
         color,
         color,
         joinTop,
         joinBottom
      );
   }

   public void steppedRow(
      float anchor,
      float top,
      float height,
      float width,
      float previousWidth,
      float nextWidth,
      float radius,
      boolean rightAnchored,
      int color,
      boolean frosted,
      float coverage,
      float listHeight
   ) {
      float left = rightAnchored ? anchor - width : anchor;
      UI.SteppedBand band = new UI.SteppedBand(previousWidth, nextWidth, radius, rightAnchored);
      if (!frosted
         || rainBackdrop() == null
         || !this.glass(
            rainGlassShader(), left, top, width, height, 0.0F, 0.0F, 0.0F, 0.0F, color, coverage, false, false, Blur.texture(), 0.0F, null, -1, band
         )) {
         if (!frosted || !this.softHudBackdrop(left, top, width, height, 0.0F, 0.0F, 0.0F, 0.0F, color, false, false, band)) {
            if (frosted && Theme.frost() && Blur.ready()) {
               UI.Dispersion dispersion = Theme.hudDispersion() ? hudDispersionEffect(listHeight, false) : null;
               Shader shader = dispersion == null ? translucentHudShader() : null;
               if (shader == null) {
                  shader = frostShader;
               }

               if (this.glass(
                  shader,
                  left,
                  top,
                  width,
                  height,
                  0.0F,
                  0.0F,
                  0.0F,
                  0.0F,
                  color,
                  dispersion == null ? coverage : 0.76F,
                  false,
                  false,
                  Blur.texture(),
                  0.0F,
                  dispersion,
                  -1,
                  band
               )) {
                  return;
               }
            }

            if (steppedShader == null) {
               steppedShader = Shader.load("onyx_step", "onyx_shape");
            }

            if (!steppedShader.valid()) {
               this.roundedCorners(left, top, width, height, 0.0F, 0.0F, 0.0F, 0.0F, color, previousWidth > 0.0F, nextWidth > 0.0F);
            } else {
               int fill = this.applySurfaceAlpha(color);
               if (fill >>> 24 != 0) {
                  float outset = Math.max(0.0F, Math.max(previousWidth, nextWidth) - width);
                  float x0 = left - this.pixel * 2.0F - (rightAnchored ? outset : 0.0F);
                  float x1 = left + width + this.pixel * 2.0F + (rightAnchored ? 0.0F : outset);
                  float y0 = previousWidth == 0.0F ? top - this.pixel * 2.0F : top;
                  float y1 = nextWidth == 0.0F ? top + height + this.pixel * 2.0F : top + height;
                  float centerX = left + width / 2.0F;
                  float centerY = top + height / 2.0F;
                  GlStateManager.func_179090_x();
                  steppedShader.use();
                  band.upload(steppedShader);
                  steppedShader.uniform2f("uHalfExtents", width / 2.0F, height / 2.0F);
                  steppedShader.uniform1f("uPixel", this.pixel);
                  GL11.glBegin(7);
                  vertex(x0, y0, centerX, centerY, fill);
                  vertex(x0, y1, centerX, centerY, fill);
                  vertex(x1, y1, centerX, centerY, fill);
                  vertex(x1, y0, centerX, centerY, fill);
                  GL11.glEnd();
                  Shader.unbind();
                  GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
                  GlStateManager.func_179117_G();
               }
            }
         }
      }
   }

   public void outline(float x, float y, float w, float h, float radius, float thickness, int color) {
      if (!(thickness <= 0.0F)) {
         float r = Theme.radius(radius, w, h);
         this.shape(x, y, w, h, r, r, r, r, -thickness, 0.75F, color, color, color, color);
      }
   }

   public void image(ResourceLocation texture, float x, float y, float w, float h, float u0, float v0, float u1, float v1, int color) {
      this.image(texture, x, y, w, h, u0, v0, u1, v1, color, true);
   }

   public void imageNearest(ResourceLocation texture, float x, float y, float w, float h, float u0, float v0, float u1, float v1, int color) {
      this.image(texture, x, y, w, h, u0, v0, u1, v1, color, false);
   }

   private void image(ResourceLocation texture, float x, float y, float w, float h, float u0, float v0, float u1, float v1, int color, boolean smooth) {
      int c = this.applyAlpha(color);
      if (c >>> 24 != 0) {
         GlStateManager.func_179138_g(OpenGlHelper.field_77478_a);
         Minecraft.func_71410_x().func_110434_K().func_110577_a(texture);
         this.drawImage(x, y, w, h, u0, v0, u1, v1, c, smooth);
      }
   }

   private void drawImage(float x, float y, float w, float h, float u0, float v0, float u1, float v1, int c) {
      this.drawImage(x, y, w, h, u0, v0, u1, v1, c, true);
   }

   private void drawImage(float x, float y, float w, float h, float u0, float v0, float u1, float v1, int c, boolean smooth) {
      GlStateManager.func_179098_w();
      int previousMinFilter = GL11.glGetTexParameteri(3553, 10241);
      int previousMagFilter = GL11.glGetTexParameteri(3553, 10240);
      int filter = smooth ? 9729 : 9728;
      GL11.glTexParameteri(3553, 10241, filter);
      GL11.glTexParameteri(3553, 10240, filter);
      GL11.glColor4f((c >> 16 & 0xFF) / 255.0F, (c >> 8 & 0xFF) / 255.0F, (c & 0xFF) / 255.0F, (c >>> 24) / 255.0F);
      GL11.glBegin(7);
      GL11.glTexCoord2f(u0, v0);
      GL11.glVertex2f(x, y);
      GL11.glTexCoord2f(u0, v1);
      GL11.glVertex2f(x, y + h);
      GL11.glTexCoord2f(u1, v1);
      GL11.glVertex2f(x + w, y + h);
      GL11.glTexCoord2f(u1, v0);
      GL11.glVertex2f(x + w, y);
      GL11.glEnd();
      GL11.glTexParameteri(3553, 10241, previousMinFilter);
      GL11.glTexParameteri(3553, 10240, previousMagFilter);
      GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
      GlStateManager.func_179117_G();
      GlStateManager.func_179090_x();
   }

   public void imageRounded(ResourceLocation texture, float x, float y, float w, float h, float radius, int color) {
      if (texture != null && !(w <= 0.0F) && !(h <= 0.0F)) {
         int c = this.applyAlpha(color);
         if (c >>> 24 != 0) {
            GlStateManager.func_179138_g(OpenGlHelper.field_77478_a);
            Minecraft.func_71410_x().func_110434_K().func_110577_a(texture);
            this.drawRoundedImage(x, y, w, h, radius, 0.0F, 0.0F, 1.0F, 1.0F, c);
         }
      }
   }

   public void imageRounded(int texture, float x, float y, float w, float h, float radius, float u0, float v0, float u1, float v1, int color) {
      int c = this.applyAlpha(color);
      if (texture > 0 && !(w <= 0.0F) && !(h <= 0.0F) && c >>> 24 != 0) {
         GlStateManager.func_179138_g(OpenGlHelper.field_77478_a);
         GlStateManager.func_179144_i(texture);
         GL11.glTexParameteri(3553, 10242, 33071);
         GL11.glTexParameteri(3553, 10243, 33071);
         this.drawRoundedImage(x, y, w, h, radius, u0, v0, u1, v1, c);
      }
   }

   private void drawRoundedImage(float x, float y, float w, float h, float radius, float u0, float v0, float u1, float v1, int c) {
      Shader shader = imageShader;
      float r = Theme.radius(radius, w, h);
      if (shader != null && shader.valid() && !(r <= 0.01F)) {
         GlStateManager.func_179098_w();
         int previousMinFilter = GL11.glGetTexParameteri(3553, 10241);
         int previousMagFilter = GL11.glGetTexParameteri(3553, 10240);
         GL11.glTexParameteri(3553, 10241, 9729);
         GL11.glTexParameteri(3553, 10240, 9729);
         shader.use();
         shader.uniform1i("Sampler0", 0);
         shader.uniform2f("uHalfExtents", w / 2.0F, h / 2.0F);
         shader.uniform4f("uCornerRadii", r, r, r, r);
         shader.uniform1f("uPixel", this.pixel);
         GL11.glColor4f((c >> 16 & 0xFF) / 255.0F, (c >> 8 & 0xFF) / 255.0F, (c & 0xFF) / 255.0F, (c >>> 24) / 255.0F);
         float centerX = x + w / 2.0F;
         float centerY = y + h / 2.0F;
         GL11.glBegin(7);
         imageVertex(x, y, centerX, centerY, u0, v0);
         imageVertex(x, y + h, centerX, centerY, u0, v1);
         imageVertex(x + w, y + h, centerX, centerY, u1, v1);
         imageVertex(x + w, y, centerX, centerY, u1, v0);
         GL11.glEnd();
         GL11.glTexParameteri(3553, 10241, previousMinFilter);
         GL11.glTexParameteri(3553, 10240, previousMagFilter);
         Shader.unbind();
         GlStateManager.func_179090_x();
         GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
         GlStateManager.func_179117_G();
      } else {
         this.drawImage(x, y, w, h, u0, v0, u1, v1, c);
      }
   }

   private static void imageVertex(float x, float y, float centerX, float centerY, float u, float v) {
      GL13.glMultiTexCoord2f(33985, x - centerX, y - centerY);
      GL11.glTexCoord2f(u, v);
      GL11.glVertex2f(x, y);
   }

   public void gradient(float x, float y, float w, float h, int top, int bottom) {
      this.shape(x, y, w, h, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, top, bottom, bottom, top);
   }

   public void gradient4(float x, float y, float w, float h, float radius, int topLeft, int bottomLeft, int bottomRight, int topRight) {
      float r = Theme.radius(radius, w, h);
      this.shape(x, y, w, h, r, r, r, r, 0.0F, 0.0F, topLeft, bottomLeft, bottomRight, topRight);
   }

   public void circle(float centerX, float centerY, float radius, int color) {
      this.rounded(centerX - radius, centerY - radius, radius * 2.0F, radius * 2.0F, radius, color);
   }

   public void shadow(float x, float y, float w, float h, float radius, int elevation) {
   }

   public void softShadow(float x, float y, float w, float h, float radius, float spread, int color) {
      if (shapeShader != null && shapeShader.valid()) {
         float r = Theme.radius(radius, w, h);
         this.shape(x, y, w, h, r, r, r, r, spread, spread, color, color, color, color);
      }
   }

   public void frost(float x, float y, float w, float h, float radius, int tint) {
      this.frost(x, y, w, h, radius, tint, 0.88F);
   }

   public void frost(float x, float y, float w, float h, float radius, int tint, float coverage) {
      this.frostCorners(x, y, w, h, radius, radius, radius, radius, tint, coverage);
   }

   public void frostCorners(float x, float y, float w, float h, float topLeft, float topRight, float bottomRight, float bottomLeft, int tint, float coverage) {
      this.frostCorners(x, y, w, h, topLeft, topRight, bottomRight, bottomLeft, tint, coverage, false, false);
   }

   public void frostCorners(
      float x,
      float y,
      float w,
      float h,
      float topLeft,
      float topRight,
      float bottomRight,
      float bottomLeft,
      int tint,
      float coverage,
      boolean joinTop,
      boolean joinBottom
   ) {
      if (Blur.ready()) {
         if (!this.glass(x, y, w, h, topLeft, topRight, bottomRight, bottomLeft, tint, coverage, joinTop, joinBottom, Blur.texture(), 0.0F, null, -1)) {
            this.roundedCorners(x, y, w, h, topLeft, topRight, bottomRight, bottomLeft, tint, joinTop, joinBottom);
         }
      }
   }

   public boolean dispersionReady() {
      return Blur.ready() && Blur.texture() > 0 && frostShader.valid();
   }

   public void hudBackground(float x, float y, float w, float h, float radius, int surface, boolean frosted, float coverage) {
      if (!this.softHudBackdrop(x, y, w, h, radius, surface)) {
         if (!frosted || !this.hudRainGlass(x, y, w, h, radius, surface, coverage)) {
            this.overlayBackground(x, y, w, h, radius, surface, frosted, coverage);
         }
      }
   }

   public void liquidWave(float x, float y, float w, float h, float remaining, float phase, Scheme scheme, int accent, boolean fromRight, boolean frosted) {
      if (!(w <= 0.0F) && !(h <= 0.0F)) {
         float radius = Math.min(w, h) / 2.0F;
         float fraction = Material.clamp(remaining, 0.0F, 1.0F);
         int surface = scheme.surfaceContainerHigh;
         int fill = Material.mix(surface, accent, 0.58F);
         this.shadow(x, y, w, h, radius, 2);
         if (liquidWaveShader == null) {
            liquidWaveShader = Shader.load("onyx_liquid_wave", "onyx_frost");
         }

         if (!liquidWaveShader.valid()) {
            this.rounded(x, y, w, h, radius, surface);
            if (fraction > 0.0F) {
               float filledWidth = w * fraction;
               this.scissorPush(fromRight ? x + w - filledWidth : x, y, filledWidth, h);
               this.rounded(x, y, w, h, radius, fill);
               this.scissorPop();
            }
         } else {
            int softTexture = HudBlur.texture();
            boolean backdrop = softTexture > 0 || frosted && Theme.frost() && Blur.ready();
            RainGlassModule rain = backdrop && softTexture == 0 ? rainBackdrop() : null;
            Minecraft mc = Minecraft.func_71410_x();
            GlStateManager.func_179138_g(OpenGlHelper.field_77478_a);
            if (backdrop) {
               GlStateManager.func_179144_i(softTexture > 0 ? softTexture : Blur.texture());
            }

            liquidWaveShader.use();
            int previousSharpBinding = rain == null ? 0 : bindRainBackdrop(liquidWaveShader, rain);
            liquidWaveShader.uniform1i("Sampler0", 0);
            liquidWaveShader.uniform1i("uBackdrop", rain != null ? 2 : (backdrop ? 1 : 0));
            liquidWaveShader.uniform2f("uResolution", mc.field_71443_c, mc.field_71440_d);
            liquidWaveShader.uniformColor("uSurface", surface);
            liquidWaveShader.uniformColor("uHighlight", Material.mix(scheme.onSurface, accent, 0.25F));
            liquidWaveShader.uniform2f("uHalfExtents", w / 2.0F, h / 2.0F);
            liquidWaveShader.uniform1f("uRadius", radius);
            liquidWaveShader.uniform1f("uFraction", fraction);
            liquidWaveShader.uniform1f("uPhase", phase);
            liquidWaveShader.uniform1f("uDirection", fromRight ? -1.0F : 1.0F);
            float cx = x + w / 2.0F;
            float cy = y + h / 2.0F;
            float outset = Math.max(1.0F, this.pixel);
            int color = this.applyAlpha(fill);
            GL11.glBegin(7);
            vertex(x - outset, y - outset, cx, cy, color);
            vertex(x - outset, y + h + outset, cx, cy, color);
            vertex(x + w + outset, y + h + outset, cx, cy, color);
            vertex(x + w + outset, y - outset, cx, cy, color);
            GL11.glEnd();
            Shader.unbind();
            if (rain != null) {
               restoreSharpBinding(previousSharpBinding);
            }

            GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
            GlStateManager.func_179117_G();
         }
      }
   }

   public void overlayBackground(float x, float y, float w, float h, float radius, int surface, boolean frosted, float coverage) {
      if (!frosted || !Blur.ready() || !this.hudDispersion(x, y, w, h, radius, surface, Blur.texture(), 0.0F)) {
         this.hudFrostOverBacking(x, y, w, h, radius, surface, surface, frosted, coverage);
      }
   }

   public void hudFrostOverBacking(float x, float y, float w, float h, float radius, int tint, int backing, boolean frosted, float coverage) {
      boolean useFrost = frosted && Theme.frost();
      Shader shader = useFrost ? translucentHudShader() : null;
      if (shader == null || !this.glass(shader, x, y, w, h, radius, radius, radius, radius, tint, coverage, false, false, Blur.texture(), 0.0F, null, -1)) {
         this.rounded(x, y, w, h, radius, backing);
         if (useFrost) {
            this.frost(x, y, w, h, radius, tint, coverage);
         }
      }
   }

   public boolean hudFrost(float x, float y, float w, float h, float radius, int tint, float coverage) {
      return this.hudFrostCorners(x, y, w, h, radius, radius, radius, radius, tint, coverage, false, false);
   }

   public boolean hudFrostCorners(
      float x,
      float y,
      float w,
      float h,
      float topLeft,
      float topRight,
      float bottomRight,
      float bottomLeft,
      int tint,
      float coverage,
      boolean joinTop,
      boolean joinBottom
   ) {
      if (this.softHudBackdrop(x, y, w, h, topLeft, topRight, bottomRight, bottomLeft, tint, joinTop, joinBottom, null)) {
         return true;
      }

      if (!Theme.frost() || !Blur.ready()) {
         return false;
      }

      if (this.hudRainGlass(x, y, w, h, topLeft, topRight, bottomRight, bottomLeft, tint, coverage, joinTop, joinBottom)) {
         return true;
      }

      Shader shader = translucentHudShader();
      if (shader != null
         && this.glass(shader, x, y, w, h, topLeft, topRight, bottomRight, bottomLeft, tint, coverage, joinTop, joinBottom, Blur.texture(), 0.0F, null, -1)) {
         return true;
      }

      this.frostCorners(x, y, w, h, topLeft, topRight, bottomRight, bottomLeft, tint, coverage, joinTop, joinBottom);
      return true;
   }

   private static Shader translucentHudShader() {
      return Theme.translucentHudBlur() && !Theme.liquidGlass() && Blur.ready() ? hudFrostShader() : null;
   }

   private static Shader hudFrostShader() {
      if (hudFrostShader == null) {
         hudFrostShader = Shader.load("onyx_hud_frost", "onyx_frost");
      }

      return hudFrostShader.valid() ? hudFrostShader : null;
   }

   public boolean softHudBackdrop(float x, float y, float w, float h, float radius, int tint) {
      return this.softHudBackdrop(x, y, w, h, radius, radius, radius, radius, tint, false, false, null);
   }

   private boolean softHudBackdrop(
      float x,
      float y,
      float w,
      float h,
      float topLeft,
      float topRight,
      float bottomRight,
      float bottomLeft,
      int tint,
      boolean joinTop,
      boolean joinBottom,
      UI.SteppedBand band
   ) {
      int texture = HudBlur.texture();
      if (texture <= 0) {
         return false;
      }

      if (HudBlur.layered() && hudBloomShader == null) {
         hudBloomShader = Shader.load("onyx_hud_bloom", "onyx_frost");
      }

      Shader shader = HudBlur.layered() && hudBloomShader.valid() ? hudBloomShader : hudFrostShader();
      return shader != null
         && this.glass(shader, x, y, w, h, topLeft, topRight, bottomRight, bottomLeft, tint, 0.64F, joinTop, joinBottom, texture, 0.0F, null, -1, band);
   }

   public static boolean drawSoftHudBackdrop(float x, float y, float w, float h, float radius, int tint) {
      if (HudBlur.texture() > 0 && !(w <= 0.0F) && !(h <= 0.0F)) {
         if (vanillaHud == null) {
            vanillaHud = new UI();
         }

         vanillaHud.pixel = 1.0F / new ScaledResolution(Minecraft.func_71410_x()).func_78325_e();
         int program = GL11.glGetInteger(35725);
         int unit = GL11.glGetInteger(34016);
         GlStateManager.func_179138_g(OpenGlHelper.field_77478_a);
         int binding = GL11.glGetInteger(32873);
         boolean texturing = GL11.glIsEnabled(3553);
         GL11.glPushAttrib(24833);

         try {
            GL11.glEnable(3042);
            OpenGlHelper.func_148821_a(770, 771, 1, 771);
            GL11.glDisable(3008);
            GL11.glDisable(2929);
            GL11.glDepthMask(false);
            return vanillaHud.softHudBackdrop(x, y, w, h, radius, tint);
         } finally {
            if (texturing) {
               GlStateManager.func_179098_w();
            } else {
               GlStateManager.func_179090_x();
            }

            GlStateManager.func_179144_i(binding);
            GL11.glPopAttrib();
            GlStateManager.func_179117_G();
            GlStateManager.func_179138_g(unit);
            OpenGlHelper.func_153161_d(program);
         }
      } else {
         return false;
      }
   }

   public static void drawHudLabelBackdrop(FontRenderer font, String text, float x, float y, int alpha) {
      if (HudBlur.texture() > 0 && text != null && !text.isEmpty()) {
         drawSoftHudBackdrop(x - 3.0F, y - 2.0F, font.func_78256_a(text) + 6.0F, font.field_78288_b + 4.0F, 4.0F, alpha << 24 | 1381661);
      }
   }

   public boolean hudDispersion(float x, float y, float w, float h, float radius, int surface) {
      if (this.softHudBackdrop(x, y, w, h, radius, surface)) {
         return true;
      } else {
         return Theme.hudDispersion() && this.hudRainGlass(x, y, w, h, radius, surface, 0.76F)
            ? true
            : Blur.ready() && this.hudDispersion(x, y, w, h, radius, surface, Blur.texture(), 0.0F);
      }
   }

   public boolean hudRainGlass(float x, float y, float w, float h, float radius, int tint, float coverage) {
      return this.hudRainGlass(x, y, w, h, radius, radius, radius, radius, tint, coverage, false, false);
   }

   private boolean hudRainGlass(
      float x,
      float y,
      float w,
      float h,
      float topLeft,
      float topRight,
      float bottomRight,
      float bottomLeft,
      int tint,
      float coverage,
      boolean joinTop,
      boolean joinBottom
   ) {
      return this.softHudBackdrop(x, y, w, h, topLeft, topRight, bottomRight, bottomLeft, tint, joinTop, joinBottom, null)
         ? true
         : this.rainLayer(x, y, w, h, topLeft, topRight, bottomRight, bottomLeft, tint, coverage, joinTop, joinBottom);
   }

   public boolean rainLayer(float x, float y, float w, float h, float radius, int tint, float coverage) {
      return this.rainLayer(x, y, w, h, radius, radius, radius, radius, tint, coverage, false, false);
   }

   private boolean rainLayer(
      float x,
      float y,
      float w,
      float h,
      float topLeft,
      float topRight,
      float bottomRight,
      float bottomLeft,
      int tint,
      float coverage,
      boolean joinTop,
      boolean joinBottom
   ) {
      return rainBackdrop() == null
         ? false
         : this.glass(
            rainGlassShader(), x, y, w, h, topLeft, topRight, bottomRight, bottomLeft, tint, coverage, joinTop, joinBottom, Blur.texture(), 0.0F, null, -1
         );
   }

   private static Shader rainGlassShader() {
      if (rainGlassShader == null) {
         rainGlassShader = Shader.load("onyx_rain_glass", "onyx_frost");
      }

      return rainGlassShader;
   }

   private static RainGlassModule rainBackdrop() {
      return Theme.frost() && Blur.sharpTexture() > 0 ? RainGlassModule.active() : null;
   }

   private static int bindRainBackdrop(Shader shader, RainGlassModule rain) {
      GlStateManager.func_179138_g(OpenGlHelper.field_77476_b);
      int previousSharpBinding = GL11.glGetInteger(32873);
      GlStateManager.func_179144_i(Blur.sharpTexture());
      GlStateManager.func_179138_g(OpenGlHelper.field_77478_a);
      GlStateManager.func_179144_i(Blur.texture());
      shader.uniform1i("Sampler0", 0);
      shader.uniform1i("Sampler2", 1);
      Minecraft mc = Minecraft.func_71410_x();
      shader.uniform2f("uResolution", mc.field_71443_c, mc.field_71440_d);
      rain.upload(shader);
      return previousSharpBinding;
   }

   private static void restoreSharpBinding(int previousSharpBinding) {
      GlStateManager.func_179138_g(OpenGlHelper.field_77476_b);
      GlStateManager.func_179144_i(previousSharpBinding);
      GlStateManager.func_179138_g(OpenGlHelper.field_77478_a);
   }

   public boolean hudDispersion(float x, float y, float w, float h, float radius, int surface, int texture, float offset) {
      return this.hudDispersion(x, y, w, h, radius, surface, texture, offset, false);
   }

   public boolean hudClockDispersion(float diameter, int surface) {
      return Blur.ready() && this.hudDispersion(0.0F, 0.0F, diameter, diameter, 0.0F, surface, Blur.texture(), 0.0F, true);
   }

   private boolean hudDispersion(float x, float y, float w, float h, float radius, int surface, int texture, float offset, boolean clockFace) {
      return Theme.hudDispersion() && !(w <= 0.0F) && !(h <= 0.0F)
         ? this.glass(x, y, w, h, radius, radius, radius, radius, surface, 0.76F, false, false, texture, offset, hudDispersionEffect(h, clockFace), -1)
         : false;
   }

   private static UI.Dispersion hudDispersionEffect(float height, boolean clockFace) {
      return new UI.Dispersion(height, 1.0F, Theme.scheme().primary, Theme.hudHighlight(), null, false, true, clockFace);
   }

   public void dispersionGlass(float x, float y, float w, float h, float topRadius, float bottomRadius, UI.Dispersion effect, int rowIndex) {
      boolean joined = rowIndex >= 0 && effect.joinedRowWidths != null;
      if (!this.hudRainGlass(
         x,
         y,
         w,
         h,
         topRadius,
         topRadius,
         bottomRadius,
         bottomRadius,
         Theme.scheme().surface,
         0.55F,
         joined && effect.rowWidth(rowIndex - 1) > 0.0F,
         joined && effect.rowWidth(rowIndex + 1) > 0.0F
      )) {
         this.glass(x, y, w, h, topRadius, topRadius, bottomRadius, bottomRadius, -1, 0.39F, false, false, Blur.texture(), 0.0F, effect, rowIndex);
      }
   }

   public boolean glass(float x, float y, float w, float h, float radius, int texture, float offset, int tint, float coverage) {
      return this.glass(x, y, w, h, radius, radius, radius, radius, tint, coverage, false, false, texture, offset, null, -1);
   }

   private boolean glass(
      float x,
      float y,
      float w,
      float h,
      float topLeft,
      float topRight,
      float bottomRight,
      float bottomLeft,
      int tint,
      float coverage,
      boolean joinTop,
      boolean joinBottom,
      int texture,
      float offset,
      UI.Dispersion dispersion,
      int rowIndex
   ) {
      return this.glass(
         frostShader, x, y, w, h, topLeft, topRight, bottomRight, bottomLeft, tint, coverage, joinTop, joinBottom, texture, offset, dispersion, rowIndex
      );
   }

   private boolean glass(
      Shader shader,
      float x,
      float y,
      float w,
      float h,
      float topLeft,
      float topRight,
      float bottomRight,
      float bottomLeft,
      int tint,
      float coverage,
      boolean joinTop,
      boolean joinBottom,
      int texture,
      float offset,
      UI.Dispersion dispersion,
      int rowIndex
   ) {
      return this.glass(
         shader, x, y, w, h, topLeft, topRight, bottomRight, bottomLeft, tint, coverage, joinTop, joinBottom, texture, offset, dispersion, rowIndex, null
      );
   }

   private boolean glass(
      Shader shader,
      float x,
      float y,
      float w,
      float h,
      float topLeft,
      float topRight,
      float bottomRight,
      float bottomLeft,
      int tint,
      float coverage,
      boolean joinTop,
      boolean joinBottom,
      int texture,
      float offset,
      UI.Dispersion dispersion,
      int rowIndex,
      UI.SteppedBand band
   ) {
      if (shader.valid() && texture > 0) {
         int color = this.applyAlpha(tint);
         if (!(w <= 0.0F) && !(h <= 0.0F) && Material.alpha(color) != 0) {
            float tl = Theme.radius(topLeft, w, h);
            float tr = Theme.radius(topRight, w, h);
            float br = Theme.radius(bottomRight, w, h);
            float bl = Theme.radius(bottomLeft, w, h);
            Minecraft mc = Minecraft.func_71410_x();
            float topExtension = this.joinedEdgeExtension(joinTop);
            float bottomExtension = this.joinedEdgeExtension(joinBottom);
            RainGlassModule rain = shader == rainGlassShader ? rainBackdrop() : null;
            boolean layered = shader == hudBloomShader;
            GlStateManager.func_179138_g(OpenGlHelper.field_77478_a);
            GlStateManager.func_179144_i(texture);
            GlStateManager.func_179098_w();
            shader.use();
            int previousSharpBinding = rain == null ? 0 : bindRainBackdrop(shader, rain);
            int previousBloom = -1;
            if (layered) {
               int bloom = HudBlur.bloomTexture();
               if (bloom > 0) {
                  GlStateManager.func_179138_g(OpenGlHelper.field_77476_b);
                  previousBloom = GL11.glGetInteger(32873);
                  GlStateManager.func_179144_i(bloom);
                  GlStateManager.func_179138_g(OpenGlHelper.field_77478_a);
               }

               shader.uniform1i("uBloomMap", bloom > 0 ? 1 : 0);
               shader.uniform1f("uBloom", bloom > 0 ? Theme.hudBloomStrength() : 0.0F);
               shader.uniform1f("uShadow", Theme.hudShadowStrength());
            }

            shader.uniform1i("Sampler0", 0);
            shader.uniform2f("uHalfExtents", w / 2.0F, (h + topExtension + bottomExtension) / 2.0F);
            shader.uniform4f("uCornerRadii", tl, tr, br, bl);
            shader.uniform1f("uPixel", this.pixel);
            shader.uniform2f("uResolution", mc.field_71443_c, mc.field_71440_d);
            shader.uniform1f("uTint", Material.clamp(coverage, 0.0F, 1.0F));
            if (band == null) {
               shader.uniform1f("uBandDirection", 0.0F);
            } else {
               band.upload(shader);
            }

            if (shader == frostShader) {
               shader.uniform1f("uBackdropOffset", offset);
               shader.uniform1i("uLiquidGlass", Theme.liquidGlass() ? 1 : 0);
               shader.uniform2f("uJoinedEdges", joinTop ? 1.0F : 0.0F, joinBottom ? 1.0F : 0.0F);
            } else if (rain == null) {
               shader.uniform1f("uOpacity", Theme.hudBlurOpacity());
            }

            float centerX = x + w / 2.0F;
            float centerY = y + (h + bottomExtension - topExtension) / 2.0F;
            float halo = dispersion == null ? 0.0F : 12.0F * (float)Math.sqrt(dispersion.strength);
            if (layered) {
               halo = Math.min(20.0F, Math.max(8.0F, h * 0.72F));
            }

            float left = x - halo;
            float right = x + w + halo;
            float top = joinTop ? y : y - halo;
            float bottom = joinBottom ? y + h : y + h + halo;
            if (shader == frostShader) {
               shader.uniform1f("uDispersionHalo", halo);
            }

            if (dispersion != null) {
               float inverseHeight = 1.0F / dispersion.listHeight;
               frostShader.uniform2f("uDispersionGradient", centerY * inverseHeight, inverseHeight);
               frostShader.uniform1f("uDispersionStrength", dispersion.strength);
               frostShader.uniformColor("uDispersionFirst", dispersion.firstColor);
               frostShader.uniformColor("uDispersionSecond", dispersion.secondColor);
               frostShader.uniform1f("uDispersionSurfaceMix", dispersion.hudSurface ? 0.78F : 0.0F);
               frostShader.uniform1i("uDispersionClock", dispersion.clockFace ? 1 : 0);
               boolean stepped = rowIndex >= 0 && dispersion.joinedRowWidths != null;
               frostShader.uniform1f("uSteppedSide", stepped ? (dispersion.rightAnchored ? -1.0F : 1.0F) : 0.0F);
               if (stepped) {
                  float above2 = dispersion.rowWidth(rowIndex - 2);
                  float above = dispersion.rowWidth(rowIndex - 1);
                  float below = dispersion.rowWidth(rowIndex + 1);
                  float below2 = dispersion.rowWidth(rowIndex + 2);
                  frostShader.uniform4f("uNeighborWidths", above2, above, below, below2);
                  float extra = Math.max(w, Math.max(Math.max(above2, above), Math.max(below, below2))) - w;
                  if (dispersion.rightAnchored) {
                     left -= extra;
                  } else {
                     right += extra;
                  }

                  top = above > 0.0F ? y : top;
                  bottom = below > 0.0F ? y + h : bottom;
               }
            }

            if (band != null) {
               float padding = Math.max(halo, this.pixel * 2.0F);
               float extra = Math.max(0.0F, Math.max(band.previousWidth, band.nextWidth) - w);
               left = x - padding - (band.direction < 0.0F ? extra : 0.0F);
               right = x + w + padding + (band.direction > 0.0F ? extra : 0.0F);
               top = band.previousWidth > 0.0F ? y : y - padding;
               bottom = band.nextWidth > 0.0F ? y + h : y + h + padding;
            }

            GL11.glBegin(7);
            vertex(left, top, centerX, centerY, color);
            vertex(left, bottom, centerX, centerY, color);
            vertex(right, bottom, centerX, centerY, color);
            vertex(right, top, centerX, centerY, color);
            GL11.glEnd();
            Shader.unbind();
            if (rain != null) {
               restoreSharpBinding(previousSharpBinding);
            }

            if (previousBloom >= 0) {
               GlStateManager.func_179138_g(OpenGlHelper.field_77476_b);
               GlStateManager.func_179144_i(previousBloom);
               GlStateManager.func_179138_g(OpenGlHelper.field_77478_a);
            }

            GlStateManager.func_179090_x();
            GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
            GlStateManager.func_179117_G();
            return true;
         } else {
            return true;
         }
      } else {
         return false;
      }
   }

   private void shape(
      float x,
      float y,
      float w,
      float h,
      float radiusTopLeft,
      float radiusTopRight,
      float radiusBottomRight,
      float radiusBottomLeft,
      float softness,
      float expansion,
      int colorTopLeft,
      int colorBottomLeft,
      int colorBottomRight,
      int colorTopRight
   ) {
      this.shape(
         x,
         y,
         w,
         h,
         radiusTopLeft,
         radiusTopRight,
         radiusBottomRight,
         radiusBottomLeft,
         softness,
         expansion,
         colorTopLeft,
         colorBottomLeft,
         colorBottomRight,
         colorTopRight,
         false,
         false
      );
   }

   private void shape(
      float x,
      float y,
      float w,
      float h,
      float radiusTopLeft,
      float radiusTopRight,
      float radiusBottomRight,
      float radiusBottomLeft,
      float softness,
      float expansion,
      int colorTopLeft,
      int colorBottomLeft,
      int colorBottomRight,
      int colorTopRight,
      boolean joinTop,
      boolean joinBottom
   ) {
      if (!(w <= 0.0F) && !(h <= 0.0F)) {
         Shader shader = shapeShader;
         if (shader != null && shader.valid()) {
            int c0 = this.applySurfaceAlpha(colorTopLeft);
            int c1 = this.applySurfaceAlpha(colorBottomLeft);
            int c2 = this.applySurfaceAlpha(colorBottomRight);
            int c3 = this.applySurfaceAlpha(colorTopRight);
            if ((c0 | c1 | c2 | c3) != 0) {
               float topExtension = this.joinedEdgeExtension(joinTop);
               float bottomExtension = this.joinedEdgeExtension(joinBottom);
               float centerX = x + w / 2.0F;
               float centerY = y + (h + bottomExtension - topExtension) / 2.0F;
               GlStateManager.func_179090_x();
               shader.use();
               shader.uniform2f("uHalfExtents", w / 2.0F, (h + topExtension + bottomExtension) / 2.0F);
               shader.uniform4f("uCornerRadii", radiusTopLeft, radiusTopRight, radiusBottomRight, radiusBottomLeft);
               shader.uniform1f("uSoftness", softness);
               shader.uniform1f("uPixel", this.pixel);
               float x0 = x - expansion;
               float y0 = y - expansion;
               float x1 = x + w + expansion;
               float y1 = y + h + expansion;
               GL11.glBegin(7);
               vertex(x0, y0, centerX, centerY, c0);
               vertex(x0, y1, centerX, centerY, c1);
               vertex(x1, y1, centerX, centerY, c2);
               vertex(x1, y0, centerX, centerY, c3);
               GL11.glEnd();
               Shader.unbind();
               GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
               GlStateManager.func_179117_G();
            }
         } else {
            this.fallbackQuad(x, y, w, h, colorTopLeft);
         }
      }
   }

   private float joinedEdgeExtension(boolean joined) {
      return joined ? 2.0F * this.pixel : 0.0F;
   }

   private static void vertex(float x, float y, float centerX, float centerY, int color) {
      GL11.glColor4f((color >> 16 & 0xFF) / 255.0F, (color >> 8 & 0xFF) / 255.0F, (color & 0xFF) / 255.0F, (color >>> 24) / 255.0F);
      GL11.glTexCoord2f(x - centerX, y - centerY);
      GL11.glVertex2f(x, y);
   }

   private void fallbackQuad(float x, float y, float w, float h, int color) {
      int c = this.applySurfaceAlpha(color);
      if (c >>> 24 != 0) {
         GlStateManager.func_179090_x();
         GL11.glColor4f((c >> 16 & 0xFF) / 255.0F, (c >> 8 & 0xFF) / 255.0F, (c & 0xFF) / 255.0F, (c >>> 24) / 255.0F);
         GL11.glBegin(7);
         GL11.glVertex2f(x, y);
         GL11.glVertex2f(x, y + h);
         GL11.glVertex2f(x + w, y + h);
         GL11.glVertex2f(x + w, y);
         GL11.glEnd();
         GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
      }
   }

   public void text(Typeface.Style style, String text, float x, float y, int color, int align) {
      if (text != null && !text.isEmpty()) {
         if (text.indexOf(167) >= 0) {
            this.legacy(style, text, x, y, color, align, false);
         } else {
            float width = style.width(text);
            if (align == 1) {
               x -= width / 2.0F;
            } else if (align == 2) {
               x -= width;
            }

            this.draw(style, text, x, y + style.ascent() / 2.0F - 7.0F * style.scale(), color);
         }
      }
   }

   public void textTop(Typeface.Style style, String text, float x, float y, int color, int align) {
      if (text != null && !text.isEmpty()) {
         if (text.indexOf(167) >= 0) {
            this.legacy(style, text, x, y, color, align, true);
         } else {
            float width = style.width(text);
            if (align == 1) {
               x -= width / 2.0F;
            } else if (align == 2) {
               x -= width;
            }

            this.draw(style, text, x, y + style.ascent() - 7.0F * style.scale(), color);
         }
      }
   }

   private void legacy(Typeface.Style style, String text, float x, float y, int color, int align, boolean top) {
      List<LegacyText.Run> runs = LegacyText.parse(text, color);
      if (!runs.isEmpty()) {
         float total = 0.0F;

         for (LegacyText.Run run : runs) {
            total += style.width(run.text);
         }

         float cursor = align == 1 ? x - total / 2.0F : (align == 2 ? x - total : x);
         float shift = top ? style.ascent() / 2.0F : 0.0F;

         for (LegacyText.Run run : runs) {
            float runWidth = style.width(run.text);
            if (top) {
               this.textTop(style, run.text, cursor, y, run.color, 0);
            } else {
               this.text(style, run.text, cursor, y, run.color, 0);
            }

            if (run.strikethrough) {
               this.rect(cursor, y - 0.5F + shift, runWidth, 1.0F, run.color);
            }

            if (run.underline) {
               this.rect(cursor, y + style.ascent() * 0.5F + 1.0F + shift, runWidth, 1.0F, run.color);
            }

            cursor += runWidth;
         }
      }
   }

   public void textBaseline(Typeface.Style style, String text, float x, float baseline, int color, int align) {
      if (text != null && !text.isEmpty()) {
         float width = style.width(text);
         if (align == 1) {
            x -= width / 2.0F;
         } else if (align == 2) {
            x -= width;
         }

         this.draw(style, text, x, baseline, color);
      }
   }

   private void draw(Typeface.Style style, String text, float x, float baseline, int color) {
      int c = this.applyAlpha(color);
      if (c >>> 24 != 0) {
         GlStateManager.func_179094_E();
         GlStateManager.func_179109_b(x, baseline, 0.0F);
         float scale = style.scale();
         GlStateManager.func_179152_a(scale, scale, 1.0F);
         style.draw(text, c);
         GlStateManager.func_179121_F();
      }
   }

   public void icon(String codepoint, float x, float y, float size, int color) {
      TtfFont icons = Typeface.ICONS;
      float scale = size / 16.0F;
      float width = icons.width(codepoint) * scale;
      int c = this.applyAlpha(color);
      if (c >>> 24 != 0) {
         GlStateManager.func_179094_E();
         GlStateManager.func_179109_b(x - width / 2.0F, y + scale, 0.0F);
         GlStateManager.func_179152_a(scale, scale, 1.0F);
         icons.draw(codepoint, c);
         GlStateManager.func_179121_F();
      }
   }

   public float width(Typeface.Style style, String text) {
      return style.width(text);
   }

   public String truncate(Typeface.Style style, String text, float maxWidth) {
      if (text != null && !text.isEmpty()) {
         if (text.indexOf(167) >= 0) {
            return LegacyText.truncate(style, text, maxWidth);
         }

         if (style.width(text) <= maxWidth + 0.05F) {
            return text;
         }

         String ellipsis = "...";
         maxWidth -= style.width(ellipsis);
         int low = 0;
         int high = text.length();

         while (low < high) {
            int mid = (low + high + 1) / 2;
            if (style.width(text.substring(0, mid)) <= maxWidth) {
               low = mid;
            } else {
               high = mid - 1;
            }
         }

         return text.substring(0, low) + ellipsis;
      } else {
         return text;
      }
   }

   public List<String> wrap(Typeface.Style style, String text, float maxWidth, int maxLines) {
      List<String> lines = new ArrayList<>();
      StringBuilder current = new StringBuilder();

      for (String word : text.split(" ")) {
         if (!word.isEmpty()) {
            String candidate = current.length() == 0 ? word : current + " " + word;
            if (style.width(candidate) > maxWidth && current.length() > 0) {
               lines.add(current.toString());
               current.setLength(0);
               current.append(word);
               if (lines.size() == maxLines) {
                  current.setLength(0);
                  break;
               }
            } else {
               current.setLength(0);
               current.append(candidate);
            }
         }
      }

      if (lines.size() < maxLines && current.length() > 0) {
         lines.add(current.toString());
      }

      return lines;
   }

   private int applyAlpha(int color) {
      return Material.withAlpha(color, Material.alpha(color) / 255.0F * this.alpha);
   }

   public void surfaceAlpha(float value) {
      this.surfaceAlpha = Material.clamp(value, 0.0F, 1.0F);
   }

   private int applySurfaceAlpha(int color) {
      int c = this.applyAlpha(color);
      return this.surfaceAlpha >= 0.999F ? c : Material.withAlpha(c, Material.alpha(c) / 255.0F * this.surfaceAlpha);
   }

   public Scheme scheme() {
      return Theme.scheme();
   }

   public static final class Dispersion {
      private final float listHeight;
      private final float strength;
      private final int firstColor;
      private final int secondColor;
      private final float[] joinedRowWidths;
      private final boolean rightAnchored;
      private final boolean hudSurface;
      private final boolean clockFace;

      public Dispersion(float listHeight, float strength, int firstColor, int secondColor, float[] joinedRowWidths, boolean rightAnchored) {
         this(listHeight, strength, firstColor, secondColor, joinedRowWidths, rightAnchored, false, false);
      }

      private Dispersion(
         float listHeight,
         float strength,
         int firstColor,
         int secondColor,
         float[] joinedRowWidths,
         boolean rightAnchored,
         boolean hudSurface,
         boolean clockFace
      ) {
         this.listHeight = listHeight;
         this.strength = strength;
         this.firstColor = firstColor;
         this.secondColor = secondColor;
         this.joinedRowWidths = joinedRowWidths;
         this.rightAnchored = rightAnchored;
         this.hudSurface = hudSurface;
         this.clockFace = clockFace;
      }

      private float rowWidth(int index) {
         return index >= 0 && index < this.joinedRowWidths.length ? this.joinedRowWidths[index] : 0.0F;
      }
   }

   private static final class SteppedBand {
      private final float previousWidth;
      private final float nextWidth;
      private final float radius;
      private final float direction;

      private SteppedBand(float previousWidth, float nextWidth, float radius, boolean rightAnchored) {
         this.previousWidth = previousWidth;
         this.nextWidth = nextWidth;
         this.radius = radius;
         this.direction = rightAnchored ? -1.0F : 1.0F;
      }

      private void upload(Shader shader) {
         shader.uniform1f("uBandDirection", this.direction);
         shader.uniform3f("uBandShape", this.previousWidth, this.nextWidth, this.radius);
      }
   }
}
