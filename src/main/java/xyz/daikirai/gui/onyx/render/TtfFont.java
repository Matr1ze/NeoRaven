package xyz.daikirai.gui.onyx.render;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.font.FontRenderContext;
import java.awt.font.GlyphVector;
import java.awt.font.LineMetrics;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.Buffer;
import java.nio.ByteBuffer;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;

public final class TtfFont {
   private static final int PADDING = 8;
   static final float DRAW_BASELINE = 7.0F;
   private static final int MIP_LEVELS = 4;
   private static final int CELL_ALIGNMENT = 8;
   private static final int SAMPLE_INSET = 4;
   private static final TtfFont.Glyph EMPTY = new TtfFont.Glyph(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F);
   private static final TtfFont.Glyph NO_ATLAS = new TtfFont.Glyph(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F);
   private final Map<Character, TtfFont.Glyph> glyphs = new HashMap<>();
   private final Map<Character, Float> advances = new HashMap<>();
   private final FontRenderContext renderContext = new FontRenderContext(null, true, true);
   private final Font font;
   private final float size;
   private final float scale;
   private final int atlasSize;
   private float ascent;
   private float descent;
   private int texture = -1;
   private int penX;
   private int penY;
   private int rowHeight;
   private boolean full;
   private static Shader digitBlurShader;

   private TtfFont(Font font, float size) {
      this(font, size, 4.0F, 0);
   }

   private TtfFont(Font font, float size, float supersample, int atlasForce) {
      this.size = size;
      float raster = Math.min(size * supersample, 192.0F);
      LineMetrics metrics = font.deriveFont(100.0F).getLineMetrics("Ayg", this.renderContext);
      float nominal = metrics.getAscent() + metrics.getDescent();
      float ratio = nominal <= 0.0F ? 1.0F : 100.0F / nominal;
      this.font = font.deriveFont(raster * ratio);
      this.scale = size / raster;
      int pad = (int)raster + 16;
      int heuristic = Math.max(512, Integer.highestOneBit(pad * 12 - 1) * 2);
      this.atlasSize = atlasForce > 0 ? atlasForce : Math.min(2048, heuristic);
      float capHeight = -this.pixelBounds('H').y * this.scale;
      float descender = (this.pixelBounds('p').y + this.pixelBounds('p').height) * this.scale;
      this.ascent = capHeight > 0.0F ? capHeight : size * 0.72F;
      this.descent = descender > 0.0F ? descender : size * 0.21F;
   }

   public static TtfFont load(String resource, float size) {
      try {
         InputStream in = TtfFont.class.getResourceAsStream(resource);
         if (in == null) {
            throw new IOException("Missing font " + resource);
         }

         try {
            return new TtfFont(Font.createFont(0, in), size);
         } finally {
            in.close();
         }
      } catch (Exception e) {
         System.err.println("[onyx] failed to load font '" + resource + "': " + e);
         return new TtfFont(new Font("SansSerif", 0, 1), size);
      }
   }

   public static TtfFont load(String resource, float size, float supersample, int atlasForce) {
      try {
         InputStream in = TtfFont.class.getResourceAsStream(resource);
         if (in == null) {
            return null;
         }

         try {
            return new TtfFont(Font.createFont(0, in), size, supersample, atlasForce);
         } finally {
            in.close();
         }
      } catch (Exception e) {
         System.err.println("[onyx] failed to load bundled font '" + resource + "': " + e);
         return null;
      }
   }

   public static TtfFont loadFile(File file, float size) {
      return loadFile(file, size, 4.0F, 0);
   }

   public static TtfFont loadFile(File file, float size, float supersample, int atlasForce) {
      try (InputStream in = new FileInputStream(file)) {
         return new TtfFont(Font.createFont(0, in), size, supersample, atlasForce);
      } catch (Exception e) {
         System.err.println("[onyx] failed to load system font " + file + ": " + e);
         return null;
      }
   }

   public float size() {
      return this.size;
   }

   public float ascent() {
      return this.ascent;
   }

   public float descent() {
      return this.descent;
   }

   public float lineHeight() {
      return this.ascent + this.descent;
   }

   public float width(String text) {
      float width = 0.0F;

      for (int i = 0; i < text.length(); i++) {
         width += this.advance(text.charAt(i));
      }

      return width;
   }

   public boolean has(char c) {
      return this.font.canDisplay(c);
   }

   public float advance(char c) {
      Float advance = this.advances.get(c);
      if (advance == null) {
         advance = this.font.canDisplay(c)
            ? this.font.createGlyphVector(this.renderContext, new char[]{c}).getGlyphMetrics(0).getAdvanceX() * this.scale
            : 0.0F;
         this.advances.put(c, advance);
      }

      return advance;
   }

   public TtfFont.Glyph glyph(char c) {
      TtfFont.Glyph glyph = this.glyphs.get(c);
      if (glyph == null) {
         glyph = this.createGlyph(c);
         this.glyphs.put(c, glyph);
      }

      return glyph;
   }

   public void bind() {
      GlStateManager.func_179138_g(OpenGlHelper.field_77478_a);
      OpenGlHelper.func_77473_a(OpenGlHelper.field_77478_a);
      boolean create = this.texture == -1;
      if (create) {
         this.texture = GlStateManager.func_179146_y();
      }

      GlStateManager.func_179144_i(this.texture);
      GL11.glBindTexture(3553, this.texture);
      if (create) {
         this.allocateTexture();
      }
   }

   private void bindForDraw() {
      this.bind();
      GlStateManager.func_179090_x();
      GlStateManager.func_179098_w();
   }

   private Rectangle pixelBounds(char c) {
      return this.font.createGlyphVector(this.renderContext, new char[]{c}).getPixelBounds(this.renderContext, 0.0F, 0.0F);
   }

   private TtfFont.Glyph createGlyph(char c) {
      if (!this.font.canDisplay(c)) {
         return EMPTY;
      }

      GlyphVector vector = this.font.createGlyphVector(this.renderContext, new char[]{c});
      float advance = this.advance(c);
      Rectangle bounds = vector.getPixelBounds(this.renderContext, 0.0F, 0.0F);
      if (bounds.width > 0 && bounds.height > 0) {
         int width = align(bounds.width + 16);
         int height = align(bounds.height + 16);
         if (width <= this.atlasSize && height <= this.atlasSize) {
            BufferedImage image = new BufferedImage(align(width), align(height), 2);
            Graphics2D graphics = image.createGraphics();
            graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            graphics.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            graphics.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
            graphics.setColor(Color.WHITE);
            graphics.setFont(this.font);
            graphics.drawGlyphVector(vector, 8 - bounds.x, 8 - bounds.y);
            graphics.dispose();
            int[] slot = this.allocate(width, height);
            if (slot == null) {
               return NO_ATLAS;
            }

            this.upload(image, slot[0], slot[1]);
            return new TtfFont.Glyph(
               (float)(slot[0] + 4) / this.atlasSize,
               (float)(slot[1] + 4) / this.atlasSize,
               (float)(slot[0] + width - 4) / this.atlasSize,
               (float)(slot[1] + height - 4) / this.atlasSize,
               (bounds.x - 8 + 4) * this.scale,
               (bounds.y - 8 + 4) * this.scale,
               (width - 8) * this.scale,
               (height - 8) * this.scale,
               advance
            );
         } else {
            return NO_ATLAS;
         }
      } else {
         return new TtfFont.Glyph(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, advance);
      }
   }

   private static int align(int value) {
      return value + 8 - 1 & -8;
   }

   private int[] allocate(int width, int height) {
      if (this.full) {
         return null;
      }

      if (this.penX + width > this.atlasSize) {
         this.penX = 0;
         this.penY = this.penY + this.rowHeight;
         this.rowHeight = 0;
      }

      if (this.penY + height > this.atlasSize) {
         this.full = true;
         System.err.println("[onyx] glyph atlas full at " + this.atlasSize + "px");
         return null;
      } else {
         int[] slot = new int[]{this.penX, this.penY};
         this.penX += width;
         this.rowHeight = Math.max(this.rowHeight, height);
         return slot;
      }
   }

   private void allocateTexture() {
      GL11.glTexParameteri(3553, 10241, 9987);
      GL11.glTexParameteri(3553, 10240, 9729);
      GL11.glTexParameteri(3553, 10242, 33071);
      GL11.glTexParameteri(3553, 10243, 33071);
      GL11.glTexParameteri(3553, 33085, 3);

      for (int level = 0; level < 4; level++) {
         int dimension = this.atlasSize >> level;
         GL11.glTexImage2D(3553, level, 6408, dimension, dimension, 0, 6408, 5121, (ByteBuffer)null);
      }
   }

   private void upload(BufferedImage image, int x, int y) {
      int[] pixels = ((DataBufferInt)image.getRaster().getDataBuffer()).getData();
      byte[] alpha = new byte[pixels.length];

      for (int i = 0; i < pixels.length; i++) {
         alpha[i] = (byte)(pixels[i] >>> 24);
      }

      this.bind();
      int alignment = GL11.glGetInteger(3317);
      int rowLength = GL11.glGetInteger(3314);
      int skipRows = GL11.glGetInteger(3315);
      int skipPixels = GL11.glGetInteger(3316);

      try {
         GL11.glPixelStorei(3317, 1);
         GL11.glPixelStorei(3314, 0);
         GL11.glPixelStorei(3315, 0);
         GL11.glPixelStorei(3316, 0);
         int w = image.getWidth();
         int h = image.getHeight();

         for (int level = 0; level < 4; level++) {
            this.uploadLevel(level, x >> level, y >> level, w, h, alpha);
            if (level < 3) {
               alpha = downsample(alpha, w, h, w >> 1, h >> 1);
               w >>= 1;
               h >>= 1;
            }
         }
      } finally {
         GL11.glPixelStorei(3317, alignment);
         GL11.glPixelStorei(3314, rowLength);
         GL11.glPixelStorei(3315, skipRows);
         GL11.glPixelStorei(3316, skipPixels);
      }
   }

   private void uploadLevel(int level, int x, int y, int width, int height, byte[] data) {
      ByteBuffer buffer = BufferUtils.createByteBuffer(width * height * 4);

      for (byte coverage : data) {
         buffer.put((byte)-1).put((byte)-1).put((byte)-1).put(coverage);
      }

      ((Buffer)buffer).flip();
      GL11.glTexSubImage2D(3553, level, x, y, width, height, 6408, 5121, buffer);
   }

   private static byte[] downsample(byte[] source, int width, int height, int targetWidth, int targetHeight) {
      byte[] result = new byte[targetWidth * targetHeight];

      for (int y = 0; y < targetHeight; y++) {
         int s0 = Math.min(y * 2, height - 1);
         int s1 = Math.min(y * 2 + 1, height - 1);

         for (int x = 0; x < targetWidth; x++) {
            int c0 = Math.min(x * 2, width - 1);
            int c1 = Math.min(x * 2 + 1, width - 1);
            int sum = (source[s0 * width + c0] & 255) + (source[s0 * width + c1] & 255) + (source[s1 * width + c0] & 255) + (source[s1 * width + c1] & 255);
            result[y * targetWidth + x] = (byte)(sum >> 2);
         }
      }

      return result;
   }

   public void draw(String text, int color) {
      this.draw(text, color, 7.0F);
   }

   void draw(String text, int color, float baseline) {
      if (text != null && !text.isEmpty() && color >>> 24 != 0) {
         try {
            for (int i = 0; i < text.length(); i++) {
               this.glyph(text.charAt(i));
            }

            if (this.texture == -1) {
               return;
            }

            this.bindForDraw();
            GL11.glColor4f((color >> 16 & 0xFF) / 255.0F, (color >> 8 & 0xFF) / 255.0F, (color & 0xFF) / 255.0F, (color >>> 24) / 255.0F);
            GL11.glBegin(7);
            float caret = 0.0F;

            for (int i = 0; i < text.length(); i++) {
               TtfFont.Glyph glyph = this.glyph(text.charAt(i));
               if (!glyph.isEmpty()) {
                  float x0 = caret + glyph.bearingX;
                  float y0 = baseline + glyph.bearingY;
                  float x1 = x0 + glyph.width;
                  float y1 = y0 + glyph.height;
                  GL11.glTexCoord2f(glyph.u0, glyph.v0);
                  GL11.glVertex2f(x0, y0);
                  GL11.glTexCoord2f(glyph.u0, glyph.v1);
                  GL11.glVertex2f(x0, y1);
                  GL11.glTexCoord2f(glyph.u1, glyph.v1);
                  GL11.glVertex2f(x1, y1);
                  GL11.glTexCoord2f(glyph.u1, glyph.v0);
                  GL11.glVertex2f(x1, y0);
               }

               caret += glyph.advance;
            }

            GL11.glEnd();
            GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
            GlStateManager.func_179117_G();
         } catch (Throwable t) {
            System.err.println("[onyx] font draw failed: " + t);
         }
      }
   }

   public void drawGlyph(char c, float x, float baseline, float factor, int color, boolean italic) {
      TtfFont.Glyph glyph = this.glyph(c);
      if (!glyph.isEmpty() && this.texture != -1) {
         this.bindForDraw();
         GlStateManager.func_179131_c((color >> 16 & 0xFF) / 255.0F, (color >> 8 & 0xFF) / 255.0F, (color & 0xFF) / 255.0F, (color >>> 24) / 255.0F);
         float x0 = x + glyph.bearingX * factor;
         float y0 = baseline + glyph.bearingY * factor;
         float x1 = x0 + glyph.width * factor;
         float y1 = y0 + glyph.height * factor;
         float topShear = italic ? (baseline - y0) * 0.2F : 0.0F;
         float bottomShear = italic ? (baseline - y1) * 0.2F : 0.0F;
         GL11.glBegin(7);
         GL11.glTexCoord2f(glyph.u0, glyph.v0);
         GL11.glVertex2f(x0 + topShear, y0);
         GL11.glTexCoord2f(glyph.u0, glyph.v1);
         GL11.glVertex2f(x0 + bottomShear, y1);
         GL11.glTexCoord2f(glyph.u1, glyph.v1);
         GL11.glVertex2f(x1 + bottomShear, y1);
         GL11.glTexCoord2f(glyph.u1, glyph.v0);
         GL11.glVertex2f(x1 + topShear, y0);
         GL11.glEnd();
         GlStateManager.func_179117_G();
      }
   }

   public void drawBlurredDigit(char digit, int color, float sigma) {
      TtfFont.Glyph g = this.glyph(digit);
      if (!g.isEmpty() && this.texture != -1 && color >>> 24 != 0) {
         if (digitBlurShader == null) {
            digitBlurShader = Shader.load("onyx_digit_blur", "onyx_image");
         }

         if (digitBlurShader.valid() && !(sigma <= 0.03F)) {
            int program = GL11.glGetInteger(35725);
            this.bindForDraw();
            float unit = 1.0F / (this.scale * this.atlasSize);
            float pad = sigma * 3.0F;
            float x0 = g.bearingX - pad;
            float y0 = 7.0F + g.bearingY - pad;
            float x1 = g.bearingX + g.width + pad;
            float y1 = 7.0F + g.bearingY + g.height + pad;

            try {
               digitBlurShader.use();
               digitBlurShader.uniform1i("uTexture", 0);
               digitBlurShader.uniform2f("uSigma", sigma * unit, sigma * unit);
               digitBlurShader.uniform4f("uBounds", g.u0, g.v0, g.u1, g.v1);
               GL11.glColor4f((color >> 16 & 0xFF) / 255.0F, (color >> 8 & 0xFF) / 255.0F, (color & 0xFF) / 255.0F, (color >>> 24) / 255.0F);
               GL11.glBegin(7);
               GL11.glTexCoord2f(g.u0 - pad * unit, g.v0 - pad * unit);
               GL11.glVertex2f(x0, y0);
               GL11.glTexCoord2f(g.u0 - pad * unit, g.v1 + pad * unit);
               GL11.glVertex2f(x0, y1);
               GL11.glTexCoord2f(g.u1 + pad * unit, g.v1 + pad * unit);
               GL11.glVertex2f(x1, y1);
               GL11.glTexCoord2f(g.u1 + pad * unit, g.v0 - pad * unit);
               GL11.glVertex2f(x1, y0);
               GL11.glEnd();
            } finally {
               OpenGlHelper.func_153161_d(program);
               GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
               GlStateManager.func_179117_G();
            }
         } else {
            this.draw(String.valueOf(digit), color);
         }
      }
   }

   public static final class Glyph {
      public final float u0;
      public final float v0;
      public final float u1;
      public final float v1;
      public final float bearingX;
      public final float bearingY;
      public final float width;
      public final float height;
      public final float advance;

      Glyph(float u0, float v0, float u1, float v1, float bearingX, float bearingY, float width, float height, float advance) {
         this.u0 = u0;
         this.v0 = v0;
         this.u1 = u1;
         this.v1 = v1;
         this.bearingX = bearingX;
         this.bearingY = bearingY;
         this.width = width;
         this.height = height;
         this.advance = advance;
      }

      public boolean isEmpty() {
         return this.width <= 0.0F || this.height <= 0.0F;
      }
   }
}
