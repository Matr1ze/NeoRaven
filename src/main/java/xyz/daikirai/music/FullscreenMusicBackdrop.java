package xyz.daikirai.music;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import javax.imageio.ImageIO;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.texture.DynamicTexture;
import org.lwjgl.opengl.GL11;
import xyz.daikirai.gui.onyx.material.Material;
import xyz.daikirai.gui.onyx.render.Anim;
import xyz.daikirai.gui.onyx.render.Ease;
import xyz.daikirai.gui.onyx.render.Shader;
import xyz.daikirai.gui.onyx.render.UI;

final class FullscreenMusicBackdrop implements AutoCloseable {
   private static final int SIZE = 128;
   private static final int RADIUS = 38;
   private static final float[] KERNEL = gaussianKernel();
   private static final float[] LINEAR = linearChannels();
   private static Shader shader;
   private final Anim fade = new Anim(1.0F);
   private String requested = "";
   private CompletableFuture<BufferedImage> pending;
   private DynamicTexture current;
   private DynamicTexture previous;
   private boolean submitted;
   private float waitingMs;
   private float drift;

   void draw(UI ui, float width, float height, String url, int seed, boolean tintArtwork, boolean moving, boolean playing, float delta) {
      ui.gradient4(0.0F, 0.0F, width, height, 0.0F, Material.mix(-15461861, seed, 0.14F), -15658984, -16184816, -15396069);
      if (shader == null) {
         shader = Shader.load("onyx_music_ambient", "onyx_clouds");
      }

      if (shader.valid()) {
         this.update(url, delta);
         if (this.current != null || this.previous != null) {
            if (moving && playing) {
               this.drift += delta / 1000.0F;
            }

            float aspect = width / Math.max(1.0F, height);
            float breathing = 0.79F + 0.034F * (float)Math.sin(this.drift * 0.27F);
            float cropX = breathing * Math.min(1.0F, aspect);
            float cropY = breathing * Math.min(1.0F, 1.0F / aspect);
            float centerX = 0.5F + 0.042F * (float)Math.sin(this.drift * 0.29F);
            float centerY = 0.5F + 0.046F * (float)Math.sin(this.drift * 0.21F);
            GlStateManager.func_179138_g(OpenGlHelper.field_77478_a);
            GlStateManager.func_179098_w();
            shader.use();
            shader.uniform1i("Sampler0", 0);
            shader.uniform1f("uSaturation", tintArtwork ? 0.83F : 0.0F);
            shader.uniform2f("uCrop", cropX, cropY);
            shader.uniform2f("uCenter", centerX, centerY);

            try {
               float blend = this.fade.value();
               if (this.previous != null) {
                  drawLayer(this.previous, width, height, this.current != null ? 1.0F : 1.0F - blend);
               }

               if (this.current != null) {
                  drawLayer(this.current, width, height, blend);
               }
            } finally {
               Shader.unbind();
               GlStateManager.func_179090_x();
            }
         }
      }
   }

   private void update(String url, float delta) {
      if (!this.requested.equals(url)) {
         if (this.pending != null) {
            this.pending.cancel(false);
         }

         this.pending = null;
         this.submitted = false;
         this.requested = url;
         this.waitingMs = 0.0F;
         if (url.isEmpty()) {
            this.crossfade(null);
         }
      }

      if (!url.isEmpty() && !this.submitted) {
         byte[] encoded = CoverCache.encodedCover(url);
         if (encoded != null) {
            this.submitted = true;
            this.pending = CompletableFuture.supplyAsync(() -> filter(encoded));
         }
      }

      if (this.pending != null && this.pending.isDone()) {
         BufferedImage filtered;
         try {
            filtered = this.pending.join();
         } catch (CompletionException failure) {
            filtered = null;
         }

         this.pending = null;
         this.crossfade(filtered == null ? null : upload(filtered));
      } else if (!url.isEmpty() && (!this.submitted || this.pending != null)) {
         this.waitingMs += delta;
         if (this.waitingMs >= 1150.0F && this.current != null) {
            this.crossfade(null);
         }
      }

      this.fade.update(delta);
      if (this.fade.isDone() && this.previous != null) {
         this.previous.func_147631_c();
         this.previous = null;
      }
   }

   private void crossfade(DynamicTexture replacement) {
      if (replacement != this.current) {
         if (this.previous != null) {
            this.previous.func_147631_c();
         }

         this.previous = this.current;
         this.current = replacement;
         this.fade.set(0.0F);
         this.fade.to(1.0F, this.previous == null ? 450.0F : 760.0F, Ease.STANDARD);
      }
   }

   private static DynamicTexture upload(BufferedImage image) {
      GlStateManager.func_179138_g(OpenGlHelper.field_77478_a);
      DynamicTexture texture = new DynamicTexture(image);
      GlStateManager.func_179144_i(texture.func_110552_b());
      GL11.glTexParameteri(3553, 10241, 9729);
      GL11.glTexParameteri(3553, 10240, 9729);
      GL11.glTexParameteri(3553, 10242, 33071);
      GL11.glTexParameteri(3553, 10243, 33071);
      return texture;
   }

   private static void drawLayer(DynamicTexture texture, float width, float height, float opacity) {
      GlStateManager.func_179144_i(texture.func_110552_b());
      shader.uniform1f("uOpacity", opacity);
      GL11.glBegin(7);
      GL11.glTexCoord2f(0.0F, 0.0F);
      GL11.glVertex2f(0.0F, 0.0F);
      GL11.glTexCoord2f(0.0F, 1.0F);
      GL11.glVertex2f(0.0F, height);
      GL11.glTexCoord2f(1.0F, 1.0F);
      GL11.glVertex2f(width, height);
      GL11.glTexCoord2f(1.0F, 0.0F);
      GL11.glVertex2f(width, 0.0F);
      GL11.glEnd();
   }

   private static BufferedImage filter(byte[] encoded) {
      BufferedImage source;
      try {
         source = ImageIO.read(new ByteArrayInputStream(encoded));
      } catch (IOException unreadable) {
         return null;
      }

      if (source == null) {
         return null;
      }

      BufferedImage image = new BufferedImage(128, 128, 1);
      double scale = 128.0 / Math.min(source.getWidth(), source.getHeight());
      int width = (int)Math.ceil(source.getWidth() * scale);
      int height = (int)Math.ceil(source.getHeight() * scale);
      Graphics2D graphics = image.createGraphics();

      try {
         graphics.setColor(new Color(1381147));
         graphics.fillRect(0, 0, 128, 128);
         graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
         graphics.drawImage(source, (128 - width) / 2, (128 - height) / 2, width, height, null);
      } finally {
         graphics.dispose();
      }

      int[] pixels = image.getRGB(0, 0, 128, 128, null, 0, 128);
      float[] horizontal = new float[pixels.length * 3];

      for (int y = 0; y < 128; y++) {
         for (int x = 0; x < 128; x++) {
            int output = 3 * (y * 128 + x);

            for (int k = -38; k <= 38; k++) {
               int rgb = pixels[y * 128 + edge(x + k)];
               float weight = KERNEL[k + 38];
               horizontal[output] += LINEAR[rgb >> 16 & 0xFF] * weight;
               horizontal[output + 1] = horizontal[output + 1] + LINEAR[rgb >> 8 & 0xFF] * weight;
               horizontal[output + 2] = horizontal[output + 2] + LINEAR[rgb & 0xFF] * weight;
            }
         }
      }

      for (int y = 0; y < 128; y++) {
         for (int x = 0; x < 128; x++) {
            float red = 0.0F;
            float green = 0.0F;
            float blue = 0.0F;

            for (int k = -38; k <= 38; k++) {
               int input = 3 * (edge(y + k) * 128 + x);
               float weight = KERNEL[k + 38];
               red += horizontal[input] * weight;
               green += horizontal[input + 1] * weight;
               blue += horizontal[input + 2] * weight;
            }

            pixels[y * 128 + x] = 0xFF000000 | displayChannel(red) << 16 | displayChannel(green) << 8 | displayChannel(blue);
         }
      }

      image.setRGB(0, 0, 128, 128, pixels, 0, 128);
      return image;
   }

   private static int edge(int p) {
      return Math.max(0, Math.min(127, p));
   }

   private static int displayChannel(float linear) {
      float srgb = linear <= 0.0031308F ? 12.92F * linear : 1.055F * (float)Math.pow(linear, 0.4166666666666667) - 0.055F;
      return Math.min(255, Math.round(srgb * 255.0F));
   }

   private static float[] linearChannels() {
      float[] channels = new float[256];

      for (int i = 0; i < channels.length; i++) {
         float s = i / 255.0F;
         channels[i] = s <= 0.04045F ? s / 12.92F : (float)Math.pow((s + 0.055F) / 1.055F, 2.4);
      }

      return channels;
   }

   private static float[] gaussianKernel() {
      float[] weights = new float[77];
      float sum = 0.0F;

      for (int i = -38; i <= 38; i++) {
         float weight = (float)Math.exp(-0.5 * (i / 15.0) * (i / 15.0));
         weights[i + 38] = weight;
         sum += weight;
      }

      for (int i = 0; i < weights.length; i++) {
         weights[i] /= sum;
      }

      return weights;
   }

   @Override
   public void close() {
      if (this.pending != null) {
         this.pending.cancel(false);
      }

      if (this.previous != null) {
         this.previous.func_147631_c();
      }

      if (this.current != null) {
         this.current.func_147631_c();
      }

      this.pending = null;
      this.previous = this.current = null;
      this.requested = "";
      this.submitted = false;
   }
}
