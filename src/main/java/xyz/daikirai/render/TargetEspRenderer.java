package xyz.daikirai.render;

import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;
import javax.imageio.ImageIO;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ActiveRenderInfo;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;

public final class TargetEspRenderer {
   private static final int SHARDS = 18;
   private static final float SHARD_STEP = 20.0F;
   private static final float[] FACE_SHADE = new float[]{1.0F, 0.8F, 0.6F, 0.9F, 0.7F, 0.5F, 0.4F, 0.6F};
   private static final float[][] CORNER = new float[][]{
      {0.0F, 1.5F, 0.0F}, {0.0F, -1.5F, 0.0F}, {1.0F, 0.0F, 0.0F}, {-1.0F, 0.0F, 0.0F}, {0.0F, 0.0F, 1.0F}, {0.0F, 0.0F, -1.0F}
   };
   private static final int[][] FACE = new int[][]{{0, 4, 2}, {0, 3, 4}, {0, 5, 3}, {0, 2, 5}, {1, 2, 4}, {1, 4, 3}, {1, 3, 5}, {1, 5, 2}};
   private static final float STRIKE_LIFE = 260.0F;
   private static final float STRIKE_GAP = 80.0F;
   private static final int RING_POINTS = 160;
   private static final int TRAIL_SEGMENTS = 24;
   private static final float TRAIL_SPAN = 130.0F;
   private static final ResourceLocation BLOOM = new ResourceLocation("onyx", "textures/effect/target_bloom.png");
   private static final Minecraft mc = Minecraft.func_71410_x();
   private final float[] strikeAge = new float[18];
   private final float[] strikeLife = new float[18];
   private int strikeCursor;
   private boolean bloomLoaded;
   private boolean failed;

   public void reset() {
      this.failed = false;
      Arrays.fill(this.strikeAge, 0.0F);
      Arrays.fill(this.strikeLife, 0.0F);
      this.strikeCursor = 0;
   }

   public void tick(float delta) {
      float step = Math.max(0.0F, delta);

      for (int i = 0; i < 18; i++) {
         if (!(this.strikeLife[i] <= 0.0F)) {
            this.strikeAge[i] = this.strikeAge[i] + step;
            if (this.strikeAge[i] >= this.strikeLife[i]) {
               this.strikeLife[i] = 0.0F;
            }
         }
      }
   }

   public void strike(int count, float speed) {
      float inverse = 1.0F / Math.max(speed, 0.1F);
      int shards = Math.max(1, Math.min(18, count));
      int gap = Math.max(1, 18 / shards);

      for (int i = 0; i < shards; i++) {
         int slot = this.freeSlot((this.strikeCursor + i * gap) % 18);
         this.strikeAge[slot] = -i * 80.0F * inverse;
         this.strikeLife[slot] = 260.0F * inverse;
      }

      this.strikeCursor = (this.strikeCursor + 7) % 18;
   }

   private int freeSlot(int from) {
      for (int i = 0; i < 18; i++) {
         int slot = (from + i) % 18;
         if (this.strikeLife[slot] <= 0.0F) {
            return slot;
         }
      }

      return from;
   }

   private float strike(int index) {
      if (this.strikeLife[index] <= 0.0F) {
         return 0.0F;
      } else {
         float progress = this.strikeAge[index] / this.strikeLife[index];
         if (!(progress <= 0.0F) && !(progress >= 1.0F)) {
            return progress < 0.3F ? smooth(progress / 0.3F) : 1.0F - smooth((progress - 0.3F) / 0.7F);
         } else {
            return 0.0F;
         }
      }
   }

   private static float smooth(float value) {
      return value * value * (3.0F - 2.0F * value);
   }

   public void renderRing(EntityLivingBase target, float partial, float fade, float phase, float size, float glow, int rgb) {
      if (!this.failed && !(fade <= 0.0F)) {
         RenderManager manager = mc.func_175598_ae();
         double x = target.field_70142_S + (target.field_70165_t - target.field_70142_S) * partial - manager.field_78730_l;
         double y = target.field_70137_T + (target.field_70163_u - target.field_70137_T) * partial - manager.field_78731_m;
         double z = target.field_70136_U + (target.field_70161_v - target.field_70136_U) * partial - manager.field_78728_n;
         float height = target.field_70131_O;
         float radius = (target.field_70130_N * 0.86F + 0.18F) * size * (0.72F + 0.28F * fade);
         int activeTexture = GL11.glGetInteger(34016);
         GlStateManager.func_179138_g(OpenGlHelper.field_77478_a);
         int texture = GL11.glGetInteger(32873);
         GL11.glPushAttrib(1048575);

         try {
            OpenGlHelper.func_77473_a(OpenGlHelper.field_77476_b);
            GL11.glDisable(3553);
            OpenGlHelper.func_77473_a(OpenGlHelper.field_77478_a);
            GL11.glDisable(3553);
            GL11.glEnable(3042);
            GL11.glBlendFunc(770, 1);
            GL11.glDisable(2896);
            GL11.glDisable(2912);
            GL11.glDisable(3008);
            GL11.glDisable(2884);
            GL11.glDisable(2929);
            GL11.glDepthMask(false);
            GL11.glShadeModel(7425);
            GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
            this.trail(x, y, z, height, radius, phase, fade, glow, rgb);
            this.halo(x, y, z, height, phase, radius, fade, glow, rgb);
            this.hoop(x, y, z, height, phase, radius, fade, glow, rgb);
         } catch (Throwable error) {
            this.failed = true;
            System.err.println("[onyx] TargetESP ring disabled after a render failure: " + error);
         } finally {
            GlStateManager.func_179144_i(texture);
            GL11.glPopAttrib();
            GlStateManager.func_179138_g(activeTexture);
         }
      }
   }

   private void trail(double x, double y, double z, float height, float radius, float phase, float fade, float glow, int rgb) {
      float strength = clamp(fade * (0.28F + 0.32F * glow));

      for (int segment = 0; segment < 24; segment++) {
         float top = phase - 130.0F * segment / 24.0F;
         float bottom = phase - 130.0F * (segment + 1) / 24.0F;
         float fadeTop = fadeAt(segment);
         float fadeBottom = fadeAt(segment + 1);
         if (!(fadeTop <= 0.001F) || !(fadeBottom <= 0.001F)) {
            double topY = y + height * wave(top);
            double bottomY = y + height * wave(bottom);
            GL11.glBegin(5);

            for (int i = 0; i <= 160; i++) {
               double angle = Math.toRadians(i * 360.0 / 160.0);
               double px = x + Math.cos(angle) * radius;
               double pz = z + Math.sin(angle) * radius;
               float ripple = ripple(i, phase);
               color(rgb, strength * fadeTop * ripple);
               GL11.glVertex3d(px, topY, pz);
               color(rgb, strength * fadeBottom * ripple);
               GL11.glVertex3d(px, bottomY, pz);
            }

            GL11.glEnd();
         }
      }
   }

   private void halo(double x, double y, double z, float height, float phase, float radius, float fade, float glow, int rgb) {
      double ringY = y + height * wave(phase);

      for (int layer = 0; layer < 2; layer++) {
         float inner = layer == 0 ? 0.94F : 0.74F;
         float outer = layer == 0 ? 1.06F : 1.26F;
         float alpha = clamp(fade * glow * (layer == 0 ? 0.16F : 0.07F));
         if (!(alpha <= 0.001F)) {
            GL11.glBegin(5);

            for (int i = 0; i <= 160; i++) {
               double angle = Math.toRadians(i * 360.0 / 160.0);
               double cos = Math.cos(angle);
               double sin = Math.sin(angle);
               color(rgb, alpha);
               GL11.glVertex3d(x + cos * radius * inner, ringY, z + sin * radius * inner);
               color(rgb, 0.0F);
               GL11.glVertex3d(x + cos * radius * outer, ringY, z + sin * radius * outer);
            }

            GL11.glEnd();
         }
      }
   }

   private void hoop(double x, double y, double z, float height, float phase, float radius, float fade, float glow, int rgb) {
      double ringY = y + height * wave(phase);
      float alpha = clamp(fade * 0.92F);
      GL11.glEnable(2848);
      GL11.glHint(3154, 4354);
      GL11.glLineWidth(1.4F + glow);
      GL11.glBegin(3);

      for (int i = 0; i <= 160; i++) {
         double angle = Math.toRadians(i * 360.0 / 160.0);
         color(rgb, alpha * (0.72F + 0.28F * ripple(i, phase)));
         GL11.glVertex3d(x + Math.cos(angle) * radius, ringY, z + Math.sin(angle) * radius);
      }

      GL11.glEnd();
      GL11.glLineWidth(1.0F);
      GL11.glDisable(2848);
   }

   private static double wave(float phase) {
      return (Math.sin(Math.toRadians(phase)) + 1.0) * 0.5;
   }

   private static float fadeAt(int segment) {
      if (segment >= 24) {
         return 0.0F;
      }

      float t = 1.0F - segment / 24.0F;
      return t * t * t * 0.55F;
   }

   private static float ripple(int index, float phase) {
      double slow = Math.sin(Math.toRadians(index * 3.0 + phase * 1.3));
      double fast = Math.sin(Math.toRadians(index * 7.0 - phase * 0.6));
      return (float)(0.4 + 0.6 * (0.5 + 0.5 * slow) * (0.65 + 0.35 * fast));
   }

   private static void color(int rgb, float alpha) {
      GL11.glColor4f(channel(rgb, 16), channel(rgb, 8), channel(rgb, 0), clamp(alpha));
   }

   public void render(EntityLivingBase target, float partial, float fade, double seconds, float radius, float crystal, float glow, int rgb, double startOffset) {
      if (!this.failed && !(fade <= 0.0F)) {
         RenderManager manager = mc.func_175598_ae();
         double x = target.field_70142_S + (target.field_70165_t - target.field_70142_S) * partial - manager.field_78730_l;
         double y = target.field_70137_T + (target.field_70163_u - target.field_70137_T) * partial - manager.field_78731_m;
         double z = target.field_70136_U + (target.field_70161_v - target.field_70136_U) * partial - manager.field_78728_n;
         double centreY = y + target.field_70131_O * 0.5;
         float height = target.field_70131_O;
         int activeTexture = GL11.glGetInteger(34016);
         GlStateManager.func_179138_g(OpenGlHelper.field_77478_a);
         int texture = GL11.glGetInteger(32873);
         GL11.glPushAttrib(1048575);

         try {
            OpenGlHelper.func_77473_a(OpenGlHelper.field_77476_b);
            GL11.glDisable(3553);
            OpenGlHelper.func_77473_a(OpenGlHelper.field_77478_a);
            GL11.glEnable(3042);
            GL11.glBlendFunc(770, 1);
            GL11.glDisable(2896);
            GL11.glDisable(2912);
            GL11.glDisable(3008);
            GL11.glDisable(2884);
            GL11.glDisable(2929);
            GL11.glDepthMask(false);
            GL11.glShadeModel(7425);
            GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
            this.shards(x, y, z, centreY, height, seconds, radius, crystal, fade, rgb, startOffset);
            if (glow > 0.001F) {
               this.halos(x, y, z, centreY, height, seconds, radius, crystal, glow, fade, rgb, startOffset);
            }
         } catch (Throwable error) {
            this.failed = true;
            System.err.println("[onyx] TargetESP crystals disabled after a render failure: " + error);
         } finally {
            GlStateManager.func_179144_i(texture);
            GL11.glPopAttrib();
            GlStateManager.func_179138_g(activeTexture);
         }
      }
   }

   private void shards(
      double x, double y, double z, double centreY, float height, double seconds, float radius, float crystal, float fade, int rgb, double startOffset
   ) {
      float spin = (float)(seconds * 120.0);
      float alpha = fade * 0.92F;
      GL11.glDisable(3553);
      GL11.glEnable(2929);
      GL11.glEnable(2884);
      GL11.glCullFace(1029);
      GL11.glBlendFunc(770, 771);
      GL11.glBegin(4);

      for (int i = 0; i < 18; i++) {
         float strike = this.strike(i);
         double angle = Math.toRadians(i * 20.0F + spin);
         double px = x + Math.cos(angle) * radius;
         double pz = z + Math.sin(angle) * radius;
         double py = y + startOffset + spread(i, height);
         double pull = strike * 0.55;
         double cx = px + (x - px) * pull;
         double cy = py + (centreY - py) * pull;
         double cz = pz + (z - pz) * pull;
         float dx = (float)(x - px);
         float dy = (float)(centreY - py);
         float dz = (float)(z - pz);
         float length = Math.max(1.0E-4F, (float)Math.sqrt(dx * dx + dy * dy + dz * dz));
         float[] up = new float[]{dx / length, dy / length, dz / length};
         float[] right = perpendicular(up);
         float[] forward = cross(right, up);
         float scale = 0.1F * crystal * (1.0F + strike * 0.5F);
         float brightness = 1.0F + strike * 0.6F;
         int base = strike <= 0.0F ? rgb : blend(rgb, -1, strike * 0.45F);

         for (int face = 0; face < FACE.length; face++) {
            float shade = FACE_SHADE[face] * brightness;
            GL11.glColor4f(Math.min(1.0F, channel(base, 16) * shade), Math.min(1.0F, channel(base, 8) * shade), Math.min(1.0F, channel(base, 0) * shade), alpha);
            int[] corners = FACE[face];

            for (int corner : corners) {
               float[] local = CORNER[corner];
               GL11.glVertex3d(
                  cx + (right[0] * local[0] + up[0] * local[1] + forward[0] * local[2]) * scale,
                  cy + (right[1] * local[0] + up[1] * local[1] + forward[1] * local[2]) * scale,
                  cz + (right[2] * local[0] + up[2] * local[1] + forward[2] * local[2]) * scale
               );
            }
         }
      }

      GL11.glEnd();
      GL11.glDisable(2884);
      GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
   }

   private void halos(
      double x,
      double y,
      double z,
      double centreY,
      float height,
      double seconds,
      float radius,
      float crystal,
      float glow,
      float fade,
      int rgb,
      double startOffset
   ) throws IOException {
      this.bindBloom();
      GL11.glEnable(3553);
      GL11.glDisable(2929);
      GL11.glBlendFunc(770, 1);
      float rightX = ActiveRenderInfo.func_178808_b();
      float upXZ = ActiveRenderInfo.func_178809_c();
      float rightZ = ActiveRenderInfo.func_178803_d();
      float rightYZ = ActiveRenderInfo.func_178805_e();
      float rightXY = ActiveRenderInfo.func_178807_f();
      float spin = (float)(seconds * 120.0);
      float halo = clamp(fade * 0.16F * glow);
      int colour = rgb;
      GL11.glBegin(7);

      for (int i = 0; i < 18; i++) {
         float strike = this.strike(i);
         double angle = Math.toRadians(i * 20.0F + spin);
         double px = x + Math.cos(angle) * radius;
         double pz = z + Math.sin(angle) * radius;
         double py = y + startOffset + spread(i, height);
         double pull = strike * 0.55;
         double cx = px + (x - px) * pull;
         double cy = py + (centreY - py) * pull;
         double cz = pz + (z - pz) * pull;
         float grow = 1.0F + strike * 0.8F;
         float alpha = clamp(halo * (1.0F + strike * 0.7F));
         if (!(alpha <= 0.001F)) {
            GL11.glColor4f(channel(colour, 16), channel(colour, 8), channel(colour, 0), alpha);
            quad(cx, cy, cz, 0.55F * crystal * grow, rightX, upXZ, rightZ, rightYZ, rightXY);
            GL11.glColor4f(channel(colour, 16), channel(colour, 8), channel(colour, 0), alpha * 0.6F);
            quad(cx, cy, cz, 0.24F * crystal * grow, rightX, upXZ, rightZ, rightYZ, rightXY);
         }
      }

      GL11.glEnd();
      GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
      GL11.glDisable(3553);
   }

   private static void quad(double x, double y, double z, float half, float rightX, float upXZ, float rightZ, float rightYZ, float rightXY) {
      vertex(x - rightX * half - rightYZ * half, y - upXZ * half, z - rightZ * half - rightXY * half, 0.0F, 0.0F);
      vertex(x - rightX * half + rightYZ * half, y + upXZ * half, z - rightZ * half + rightXY * half, 0.0F, 1.0F);
      vertex(x + rightX * half + rightYZ * half, y + upXZ * half, z + rightZ * half + rightXY * half, 1.0F, 1.0F);
      vertex(x + rightX * half - rightYZ * half, y - upXZ * half, z + rightZ * half - rightXY * half, 1.0F, 0.0F);
   }

   private static void vertex(double x, double y, double z, float u, float v) {
      GL11.glTexCoord2f(u, v);
      GL11.glVertex3d(x, y, z);
   }

   private static double spread(int index, float height) {
      return 0.1 + height * 0.95 * Math.abs(Math.sin(Math.toRadians(index * 20.0F)));
   }

   private void bindBloom() throws IOException {
      if (!this.bloomLoaded) {
         try (InputStream in = TargetEspRenderer.class.getResourceAsStream("/assets/onyx/textures/effect/target_bloom.png")) {
            if (in == null) {
               throw new IOException("Missing Onyx target bloom texture");
            }

            mc.func_110434_K().func_110579_a(BLOOM, new DynamicTexture(ImageIO.read(in)));
         }

         this.bloomLoaded = true;
      }

      mc.func_110434_K().func_110577_a(BLOOM);
      GL11.glTexParameteri(3553, 10241, 9729);
      GL11.glTexParameteri(3553, 10240, 9729);
      GL11.glTexParameteri(3553, 10242, 33071);
      GL11.glTexParameteri(3553, 10243, 33071);
   }

   private static float[] perpendicular(float[] up) {
      float ax = Math.abs(up[1]) < 0.9F ? 0.0F : 1.0F;
      float ay = Math.abs(up[1]) < 0.9F ? 1.0F : 0.0F;
      float[] right = cross(up, new float[]{ax, ay, 0.0F});
      return normalize(right);
   }

   private static float[] cross(float[] a, float[] b) {
      return new float[]{a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]};
   }

   private static float[] normalize(float[] v) {
      float length = (float)Math.sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2]);
      return length < 1.0E-4F ? new float[]{1.0F, 0.0F, 0.0F} : new float[]{v[0] / length, v[1] / length, v[2] / length};
   }

   private static float channel(int rgb, int shift) {
      return (rgb >> shift & 0xFF) / 255.0F;
   }

   private static int blend(int from, int to, float amount) {
      float t = clamp(amount);
      int r = Math.round((from >> 16 & 0xFF) + ((to >> 16 & 0xFF) - (from >> 16 & 0xFF)) * t);
      int g = Math.round((from >> 8 & 0xFF) + ((to >> 8 & 0xFF) - (from >> 8 & 0xFF)) * t);
      int b = Math.round((from & 0xFF) + ((to & 0xFF) - (from & 0xFF)) * t);
      return r << 16 | g << 8 | b;
   }

   private static float clamp(float value) {
      return Math.max(0.0F, Math.min(1.0F, value));
   }
}
