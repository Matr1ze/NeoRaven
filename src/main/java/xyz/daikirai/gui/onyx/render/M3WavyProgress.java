package xyz.daikirai.gui.onyx.render;

import java.awt.AlphaComposite;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.nio.Buffer;
import java.nio.ByteBuffer;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL14;

public final class M3WavyProgress implements AutoCloseable {
   public static final float DEFAULT_SIZE = 48.0F;
   private final M3WavyShape shape = new M3WavyShape();
   private boolean indeterminate = true;
   private boolean motionEnabled = true;
   private int primary = -10006364;
   private int secondaryContainer = -1515784;
   private double progress;
   private double target;
   private double velocity;
   private double amplitudePlayhead;
   private boolean amplitudeOn;
   private long lastNanos = System.nanoTime();
   private long epochNanos = this.lastNanos;
   private long lastUploadNanos = Long.MIN_VALUE;
   private boolean dirty = true;
   private int texture;
   private int texturePixels;
   private BufferedImage image;
   private Graphics2D graphics;
   private int[] pixels;
   private ByteBuffer upload;

   public void setColors(int primaryArgb, int secondaryContainerArgb) {
      if (this.primary != primaryArgb || this.secondaryContainer != secondaryContainerArgb) {
         this.primary = primaryArgb;
         this.secondaryContainer = secondaryContainerArgb;
         this.dirty = true;
      }
   }

   public void setThickness(float value) {
      if (!Float.isFinite(value)) {
         throw new IllegalArgumentException("Thickness must be finite");
      }

      if (this.shape.setThickness(value)) {
         this.dirty = true;
      }
   }

   public void setIndeterminate(boolean value) {
      this.advance(System.nanoTime());
      if (this.indeterminate != value) {
         this.indeterminate = value;
         this.epochNanos = System.nanoTime();
         this.dirty = true;
      }
   }

   public boolean isIndeterminate() {
      return this.indeterminate;
   }

   public void setProgress(float value) {
      this.setProgress(value, true);
   }

   public void setProgress(float value, boolean animated) {
      if (!Float.isNaN(value) && !Float.isInfinite(value)) {
         if (this.indeterminate || this.target != M3WavyShape.clamp(value) || !animated) {
            this.advance(System.nanoTime());
            this.indeterminate = false;
            this.target = M3WavyShape.clamp(value);
            if (!animated || !this.motionEnabled) {
               this.progress = this.target;
               this.velocity = 0.0;
               this.amplitudeOn = this.progress >= 0.1 && this.progress <= 0.9;
               this.amplitudePlayhead = this.amplitudeOn ? 1.0 : 0.0;
            }

            this.dirty = true;
         }
      } else {
         throw new IllegalArgumentException("Progress must be finite");
      }
   }

   public void setMotionEnabled(boolean enabled) {
      this.advance(System.nanoTime());
      this.motionEnabled = enabled;
      this.epochNanos = System.nanoTime();
      if (!enabled) {
         this.progress = this.target;
         this.velocity = 0.0;
         this.amplitudeOn = this.progress >= 0.1 && this.progress <= 0.9;
         this.amplitudePlayhead = this.amplitudeOn ? 1.0 : 0.0;
      }

      this.dirty = true;
   }

   public void draw(float x, float y, int guiScaleFactor) {
      this.draw(x, y, 48.0F, guiScaleFactor);
   }

   public void draw(float x, float y, float size, int guiScaleFactor) {
      if (Float.isFinite(x) && Float.isFinite(y) && Float.isFinite(size) && !(size <= 0.0F) && guiScaleFactor >= 1) {
         long now = System.nanoTime();
         this.advance(now);
         int side = (int)Math.ceil((double)size * guiScaleFactor * 2.0);
         if (side >= 1 && side <= 2048) {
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

               boolean moving = this.motionEnabled
                  && (
                     this.indeterminate
                        || Math.abs(this.progress - this.target) > 1.0E-6
                        || Math.abs(this.velocity) > 1.0E-6
                        || this.amplitudePlayhead > 0.0 && this.amplitudePlayhead < 1.0
                  );
               if ((this.dirty || moving) && (this.lastUploadNanos == Long.MIN_VALUE || now - this.lastUploadNanos >= 16666667L)) {
                  this.raster(now);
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
         } else {
            throw new IllegalArgumentException("Raster side must be 1..2048 pixels");
         }
      } else {
         throw new IllegalArgumentException("Invalid GUI bounds/scale");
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

   private void raster(long now) {
      this.graphics.setComposite(AlphaComposite.Clear);
      this.graphics.fillRect(0, 0, this.texturePixels, this.texturePixels);
      this.graphics.setComposite(AlphaComposite.SrcOver);
      Graphics2D g = (Graphics2D)this.graphics.create();

      try {
         g.scale(this.texturePixels / 48.0, this.texturePixels / 48.0);
         double seconds = this.motionEnabled ? (now - this.epochNanos) / 1.0E9 : 0.0;
         double amplitude = this.amplitudeOn ? M3WavyShape.standard(this.amplitudePlayhead) : M3WavyShape.accelerate(this.amplitudePlayhead);
         this.shape.paint(g, seconds, this.progress, this.indeterminate, amplitude, this.primary, this.secondaryContainer);
      } finally {
         g.dispose();
      }

      ((Buffer)this.upload).clear();

      for (int p : this.pixels) {
         this.upload.put((byte)(p >>> 16)).put((byte)(p >>> 8)).put((byte)p).put((byte)(p >>> 24));
      }

      ((Buffer)this.upload).flip();
   }

   private void advance(long now) {
      double dt = Math.max(0.0, (now - this.lastNanos) / 1.0E9);
      this.lastNanos = now;
      if (this.motionEnabled && !this.indeterminate) {
         double before = this.progress;
         double oldAmplitude = this.amplitudePlayhead;
         double omega = Math.sqrt(50.0);
         double offset = this.progress - this.target;
         double c = this.velocity + omega * offset;
         double decay = Math.exp(-omega * dt);
         this.progress = this.target + (offset + c * dt) * decay;
         this.velocity = (this.velocity - omega * c * dt) * decay;
         if (Math.abs(this.progress - this.target) < 1.0E-7 && Math.abs(this.velocity) < 1.0E-7) {
            this.progress = this.target;
            this.velocity = 0.0;
         }

         this.progress = M3WavyShape.clamp(this.progress);
         this.amplitudeOn = this.progress >= 0.1 && this.progress <= 0.9;
         this.amplitudePlayhead = M3WavyShape.clamp(this.amplitudePlayhead + (this.amplitudeOn ? 1 : -1) * dt / 0.5);
         if (before != this.progress || oldAmplitude != this.amplitudePlayhead) {
            this.dirty = true;
         }
      }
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
      this.dirty = true;
   }
}
