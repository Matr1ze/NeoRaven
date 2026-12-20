package xyz.daikirai.gui.onyx.render;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Path2D.Double;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.nio.Buffer;
import java.nio.ByteBuffer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL14;
import xyz.daikirai.gui.onyx.material.Material;

public final class M3ShapeMorphProgress implements AutoCloseable {
   private final ShapeMorphGeometry geometry = new ShapeMorphGeometry();
   private final Double track = new Double();
   private final Double active = new Double();
   private final BufferedImage glowMask = new BufferedImage(96, 96, 3);
   private final BufferedImage glow = new BufferedImage(96, 96, 3);
   private final Graphics2D glowGraphics = this.glowMask.createGraphics();
   private final int[] maskPixels = ((DataBufferInt)this.glowMask.getRaster().getDataBuffer()).getData();
   private final int[] glowPixels = ((DataBufferInt)this.glow.getRaster().getDataBuffer()).getData();
   private final float[] blurScratch = new float[9216];
   private final float[] kernel = gaussian();
   private final BasicStroke stroke = new BasicStroke(5.2F, 1, 1);
   private long lastNanos;
   private long lastUploadNanos = Long.MIN_VALUE;
   private int color;
   private int texture;
   private int texturePixels;
   private int uploads;
   private boolean dirty = true;
   private float softBurstFraction = -1.0F;
   private float softBurstReveal;
   private BufferedImage image;
   private Graphics2D graphics;
   private int[] pixels;
   private ByteBuffer upload;

   public void draw(UI ui, float centerX, float centerY, float size, int primary) {
      long now = System.nanoTime();
      if (!(this.softBurstFraction >= 0.0F) && this.lastNanos != 0L && now - this.lastNanos <= 500000000L) {
         this.geometry.advance((now - this.lastNanos) / 1.0E9);
      } else {
         this.geometry.reset();
         this.dirty = true;
      }

      this.softBurstFraction = -1.0F;
      this.lastNanos = now;
      this.drawTexture(ui, centerX, centerY, size, primary, now);
   }

   public void drawSoftBurst(UI ui, float centerX, float centerY, float size, int primary, float fraction, float reveal) {
      if (this.softBurstFraction < 0.0F) {
         this.geometry.softBurst();
      }

      float rounded = Math.round(Material.clamp(fraction, 0.0F, 1.0F) * 1024.0F) / 1024.0F;
      if (rounded != this.softBurstFraction || reveal != this.softBurstReveal) {
         this.softBurstFraction = rounded;
         this.softBurstReveal = reveal;
         this.dirty = true;
      }

      this.drawTexture(ui, centerX, centerY, size, primary, System.nanoTime());
   }

   private void drawTexture(UI ui, float centerX, float centerY, float size, int primary, long now) {
      int ink = Material.withAlpha(primary, Material.alpha(primary) / 255.0F * ui.alpha());
      if (ink != this.color) {
         this.color = ink;
         this.dirty = true;
      }

      float extent = size * 1.5F;
      float x = centerX - extent / 2.0F;
      float y = centerY - extent / 2.0F;
      size = extent;
      int side = Math.min(2048, Math.max(1, (int)Math.ceil(size * new ScaledResolution(Minecraft.func_71410_x()).func_78325_e() * 2.0F)));
      Shader.unbind();
      int previousActive = GL11.glGetInteger(34016);
      GL11.glPushAttrib(1048575);
      GL11.glPushClientAttrib(1);

      try {
         int units = GL11.glGetInteger(34018);

         for (int unit = 1; unit < units; unit++) {
            GL13.glActiveTexture(33984 + unit);
            GL11.glDisable(3553);
         }

         GL13.glActiveTexture(33984);
         GL11.glEnable(3553);
         GL11.glDisable(2929);
         GL11.glDepthMask(false);
         GL11.glDisable(2896);
         GL11.glDisable(2912);
         GL11.glDisable(3008);
         GL11.glDisable(2884);
         GL11.glDisable(3058);
         GL11.glEnable(3042);
         GL14.glBlendEquation(32774);
         GL14.glBlendFuncSeparate(1, 771, 1, 771);
         GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
         GL11.glTexEnvi(8960, 8704, 8448);
         if (this.texture == 0) {
            this.texture = GL11.glGenTextures();
            this.dirty = true;
         }

         GL11.glBindTexture(3553, this.texture);
         if (this.image == null || this.texturePixels != side) {
            this.allocate(side);
         }

         if (this.dirty || this.lastUploadNanos == Long.MIN_VALUE || this.softBurstFraction < 0.0F && now - this.lastUploadNanos >= 16666667L) {
            this.raster();
            GL11.glPixelStorei(3317, 1);
            GL11.glPixelStorei(3314, 0);
            GL11.glPixelStorei(3315, 0);
            GL11.glPixelStorei(3316, 0);
            GL11.glTexSubImage2D(3553, 0, 0, 0, side, side, 6408, 5121, this.upload);
            this.lastUploadNanos = now;
            this.dirty = false;
         }

         GL11.glBegin(7);
         GL11.glTexCoord2f(0.0F, 0.0F);
         GL11.glVertex2f(x, y);
         GL11.glTexCoord2f(0.0F, 1.0F);
         GL11.glVertex2f(x, y + size);
         GL11.glTexCoord2f(1.0F, 1.0F);
         GL11.glVertex2f(x + size, y + size);
         GL11.glTexCoord2f(1.0F, 0.0F);
         GL11.glVertex2f(x + size, y);
         GL11.glEnd();
      } finally {
         GL11.glPopClientAttrib();
         GL11.glPopAttrib();
         GL13.glActiveTexture(previousActive);
      }
   }

   private void allocate(int side) {
      if (this.graphics != null) {
         this.graphics.dispose();
      }

      this.texturePixels = side;
      this.lastUploadNanos = Long.MIN_VALUE;
      this.image = new BufferedImage(side, side, 3);
      this.graphics = this.image.createGraphics();
      this.graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
      this.graphics.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
      this.pixels = ((DataBufferInt)this.image.getRaster().getDataBuffer()).getData();
      this.upload = BufferUtils.createByteBuffer(side * side * 4);
      GL11.glTexParameteri(3553, 10241, 9729);
      GL11.glTexParameteri(3553, 10240, 9729);
      GL11.glTexParameteri(3553, 10242, 33071);
      GL11.glTexParameteri(3553, 10243, 33071);
      GL11.glTexImage2D(3553, 0, 32856, side, side, 0, 6408, 5121, (ByteBuffer)null);
      this.dirty = true;
   }

   private void rasterGlow() {
      this.glowGraphics.setComposite(AlphaComposite.Clear);
      this.glowGraphics.fillRect(0, 0, 96, 96);
      this.glowGraphics.setComposite(AlphaComposite.SrcOver);
      this.glowGraphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
      this.glowGraphics.setStroke(this.stroke);
      this.glowGraphics.setColor(Color.WHITE);
      this.glowGraphics.draw(this.active);

      for (int y = 0; y < 96; y++) {
         for (int x = 0; x < 96; x++) {
            float alpha = 0.0F;

            for (int k = -6; k <= 6; k++) {
               if (x + k >= 0 && x + k < 96) {
                  alpha += (this.maskPixels[y * 96 + x + k] >>> 24) * this.kernel[k + 6];
               }
            }

            this.blurScratch[y * 96 + x] = alpha;
         }
      }

      int red = this.color >>> 16 & 0xFF;
      int green = this.color >>> 8 & 0xFF;
      int blue = this.color & 0xFF;

      for (int y = 0; y < 96; y++) {
         for (int x = 0; x < 96; x++) {
            float alpha = 0.0F;

            for (int k = -6; k <= 6; k++) {
               if (y + k >= 0 && y + k < 96) {
                  alpha += this.blurScratch[(y + k) * 96 + x] * this.kernel[k + 6];
               }
            }

            int a = Math.round(alpha * 0.38F * (this.color >>> 24) / 255.0F);
            this.glowPixels[y * 96 + x] = a << 24 | red * a / 255 << 16 | green * a / 255 << 8 | blue * a / 255;
         }
      }
   }

   private void raster() {
      boolean softBurst = this.softBurstFraction >= 0.0F;
      if (softBurst) {
         this.geometry.progress(this.track, this.softBurstReveal, 48.0, 48.0, 32.0);
         this.geometry.progress(this.active, Math.min(this.softBurstFraction, this.softBurstReveal), 48.0, 48.0, 32.0);
      } else {
         this.geometry.track(this.track, 48.0, 48.0, 32.0);
         this.geometry.active(this.active, 48.0, 48.0, 32.0);
         this.rasterGlow();
      }

      this.graphics.setComposite(AlphaComposite.Clear);
      this.graphics.fillRect(0, 0, this.texturePixels, this.texturePixels);
      this.graphics.setComposite(AlphaComposite.SrcOver);
      Graphics2D g = (Graphics2D)this.graphics.create();

      try {
         g.scale(this.texturePixels / 96.0, this.texturePixels / 96.0);
         g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
         g.setStroke(this.stroke);
         g.setColor(new Color(this.color & 16777215 | Math.round((this.color >>> 24) * (softBurst ? 0.22F : 0.13F)) << 24, true));
         g.draw(this.track);
         if (!softBurst) {
            g.drawImage(this.glow, 0, 0, null);
         }

         g.setColor(new Color(this.color, true));
         g.draw(this.active);
      } finally {
         g.dispose();
      }

      ((Buffer)this.upload).clear();

      for (int p : this.pixels) {
         this.upload.put((byte)(p >>> 16)).put((byte)(p >>> 8)).put((byte)p).put((byte)(p >>> 24));
      }

      ((Buffer)this.upload).flip();
      this.uploads++;
   }

   private static float[] gaussian() {
      float[] weights = new float[13];
      float sum = 0.0F;

      for (int i = -6; i <= 6; i++) {
         weights[i + 6] = (float)Math.exp(-i * i / 8.0);
         sum += weights[i + 6];
      }

      for (int i = 0; i < weights.length; i++) {
         weights[i] /= sum;
      }

      return weights;
   }

   @Override
   public void close() {
      if (this.texture != 0) {
         GL11.glDeleteTextures(this.texture);
         this.texture = 0;
      }

      if (this.graphics != null) {
         this.graphics.dispose();
      }

      this.graphics = null;
      this.image = null;
      this.pixels = null;
      this.upload = null;
      this.texturePixels = 0;
      this.lastNanos = 0L;
      this.softBurstFraction = -1.0F;
      this.dirty = true;
   }
}
