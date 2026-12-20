package xyz.daikirai.render;

import java.nio.Buffer;
import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.util.MathHelper;
import net.minecraft.util.Vec3;
import net.minecraft.world.World;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.EXTBlendMinmax;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GLContext;
import org.lwjgl.util.vector.Matrix4f;
import xyz.daikirai.gui.onyx.render.Shader;

public final class FloatingFogRenderer {
   private static final int FRAMEBUFFER_BINDING = 36006;
   private static final int READ_FRAMEBUFFER_BINDING = 36010;
   private static final int READ_FRAMEBUFFER = 36008;
   private static final float CELL_XZ = 8.0F;
   private static final float CELL_Y = 4.5F;
   private static final int NOISE_PERIOD = 128;
   private static final double PARTICLE_CELL = 4.0;
   private final Minecraft mc = Minecraft.func_71410_x();
   private final FloatBuffer matrices = BufferUtils.createFloatBuffer(16);
   private final IntBuffer viewport = BufferUtils.createIntBuffer(16);
   private final Matrix4f projection = new Matrix4f();
   private final Matrix4f view = new Matrix4f();
   private final Matrix4f inverse = new Matrix4f();
   private final Matrix4f camera = new Matrix4f();
   private Shader volume;
   private Shader composite;
   private Shader mote;
   private int depthTexture;
   private int fogTexture;
   private int fogTarget;
   private int width;
   private int height;
   private boolean failed;
   private World world;
   private long previousFrame;
   private double drift;

   public void reset() {
      this.failed = false;
      this.previousFrame = 0L;
   }

   public void dispose() {
      if (this.fogTarget != 0) {
         OpenGlHelper.func_153174_h(this.fogTarget);
      }

      if (this.depthTexture != 0) {
         GL11.glDeleteTextures(this.depthTexture);
      }

      if (this.fogTexture != 0) {
         GL11.glDeleteTextures(this.fogTexture);
      }

      this.fogTarget = this.depthTexture = this.fogTexture = this.width = this.height = 0;
      this.world = null;
      this.previousFrame = 0L;
      this.drift = 0.0;
   }

   public void render(float partial, float density, float range, float speed, int color, boolean particles) {
      if (!this.failed && OpenGlHelper.field_148824_g && OpenGlHelper.field_148823_f) {
         if (!(density <= 0.0F) || particles) {
            GL11.glGetInteger(2978, this.viewport);
            int x = this.viewport.get(0);
            int y = this.viewport.get(1);
            int w = this.viewport.get(2);
            int h = this.viewport.get(3);
            if (w >= 2 && h >= 2 && GL11.glGetInteger(3414) != 0) {
               GL11.glGetFloat(2983, (FloatBuffer)((Buffer)this.matrices).clear());
               this.projection.load(this.matrices);
               GL11.glGetFloat(2982, (FloatBuffer)((Buffer)this.matrices).clear());
               this.view.load(this.matrices);
               if (Matrix4f.invert(this.view, this.camera) != null) {
                  Matrix4f.mul(this.projection, this.view, this.inverse);
                  if (Matrix4f.invert(this.inverse, this.inverse) != null) {
                     RenderManager origin = this.mc.func_175598_ae();
                     Vec3 player = WorldRenderState.position(this.mc.field_71439_g, partial);
                     if (this.world != this.mc.field_71441_e) {
                        this.world = this.mc.field_71441_e;
                        this.previousFrame = 0L;
                        this.drift = 0.0;
                     }

                     long now = System.nanoTime();
                     if (this.previousFrame != 0L) {
                        this.drift = this.drift + Math.min(0.1, (now - this.previousFrame) * 1.0E-9) * speed;
                     }

                     this.previousFrame = now;
                     boolean drawFog = density > 0.0F && GL11.glGetInteger(32937) <= 1;
                     int scene = GL11.glGetInteger(36006);
                     boolean splitFramebuffer = GLContext.getCapabilities().OpenGL30 || GLContext.getCapabilities().GL_ARB_framebuffer_object;
                     int read = splitFramebuffer ? GL11.glGetInteger(36010) : scene;

                     try (WorldRenderState state = new WorldRenderState(true)) {
                        int texture0 = GL11.glGetInteger(32873);
                        OpenGlHelper.func_77473_a(OpenGlHelper.field_77478_a + 1);
                        int texture1 = GL11.glGetInteger(32873);

                        try {
                           GL11.glDisable(3058);
                           GL11.glDisable(3089);
                           GL11.glDisable(2960);
                           GL11.glColorMask(true, true, true, true);
                           if (GLContext.getCapabilities().OpenGL14) {
                              GL14.glBlendEquation(32774);
                           } else if (GLContext.getCapabilities().GL_EXT_blend_minmax) {
                              EXTBlendMinmax.glBlendEquationEXT(32774);
                           }

                           if (drawFog) {
                              this.drawVolume(x, y, w, h, scene, origin, player, density, range, color);
                           }

                           if (particles) {
                              this.drawMotes(origin, player, range, color);
                           }
                        } finally {
                           OpenGlHelper.func_153171_g(OpenGlHelper.field_153198_e, scene);
                           if (splitFramebuffer && read != scene) {
                              OpenGlHelper.func_153171_g(36008, read);
                           }

                           bind(1, texture1);
                           bind(0, texture0);
                        }
                     } catch (RuntimeException error) {
                        this.failed = true;
                        this.dispose();
                        System.err.println("[onyx] Floating Fog disabled after render failure: " + error);
                     }
                  }
               }
            }
         }
      }
   }

   private void drawVolume(int x, int y, int w, int h, int scene, RenderManager origin, Vec3 player, float density, float range, int color) {
      if (this.volume == null || !this.volume.valid() || this.composite == null || !this.composite.valid()) {
         this.volume = Shader.load("onyx_floating_fog");
         this.composite = Shader.load("onyx_floating_fog_composite", "onyx_floating_fog");
         if (!this.volume.valid() || !this.composite.valid()) {
            throw new IllegalStateException("Floating Fog shader unavailable");
         }
      }

      this.ensureTargets(w, h);
      OpenGlHelper.func_153171_g(OpenGlHelper.field_153198_e, scene);
      bind(0, this.depthTexture);
      GL11.glCopyTexSubImage2D(3553, 0, 0, 0, x, y, w, h);
      int fogWidth = (w + 1) / 2;
      int fogHeight = (h + 1) / 2;
      OpenGlHelper.func_153171_g(OpenGlHelper.field_153198_e, this.fogTarget);
      GL11.glViewport(0, 0, fogWidth, fogHeight);
      GL11.glDisable(3042);
      this.volume.use();
      this.volume.uniform1i("DepthSampler", 0);
      this.volume.uniform4f("uInverse0", this.inverse.m00, this.inverse.m01, this.inverse.m02, this.inverse.m03);
      this.volume.uniform4f("uInverse1", this.inverse.m10, this.inverse.m11, this.inverse.m12, this.inverse.m13);
      this.volume.uniform4f("uInverse2", this.inverse.m20, this.inverse.m21, this.inverse.m22, this.inverse.m23);
      this.volume.uniform4f("uInverse3", this.inverse.m30, this.inverse.m31, this.inverse.m32, this.inverse.m33);
      this.volume.uniform3f("uEye", this.camera.m30, this.camera.m31, this.camera.m32);
      this.volume
         .uniform3f(
            "uPlayer",
            (float)(player.field_72450_a - origin.field_78730_l),
            (float)(player.field_72448_b + 1.0 - origin.field_78731_m),
            (float)(player.field_72449_c - origin.field_78728_n)
         );
      this.volume
         .uniform3f(
            "uNoiseOrigin",
            noiseOrigin(origin.field_78730_l - this.drift * 0.78, 8.0F),
            noiseOrigin(origin.field_78731_m - this.drift * 0.16, 4.5F),
            noiseOrigin(origin.field_78728_n + this.drift * 0.36, 8.0F)
         );
      this.volume.uniformColor("uColor", color);
      this.volume.uniform2f("uFog", density, range);
      quad();
      OpenGlHelper.func_153171_g(OpenGlHelper.field_153198_e, scene);
      GL11.glViewport(x, y, w, h);
      bind(1, this.fogTexture);
      this.composite.use();
      this.composite.uniform1i("DepthSampler", 0);
      this.composite.uniform1i("FogSampler", 1);
      this.composite.uniform2f("uFogSize", fogWidth, fogHeight);
      this.composite.uniform2f("uProjection", this.projection.m22, this.projection.m32);
      GL11.glEnable(3042);
      OpenGlHelper.func_148821_a(1, 771, 0, 1);
      quad();
   }

   private static float noiseOrigin(double position, float cellSize) {
      double cell = position / cellSize;
      return (float)(cell - 128.0 * Math.floor(cell / 128.0));
   }

   private void drawMotes(RenderManager origin, Vec3 player, float range, int color) {
      if (this.mote == null || !this.mote.valid()) {
         this.mote = Shader.load("onyx_floating_fog_mote");
         if (!this.mote.valid()) {
            throw new IllegalStateException("Floating Fog particle shader unavailable");
         }
      }

      double span = Math.min(range * 0.66, 36.0);
      double windX = this.drift * 1.08;
      double windY = this.drift * 0.24;
      double windZ = -this.drift * 0.5;
      double eyeX = origin.field_78730_l + this.camera.m30;
      double eyeY = origin.field_78731_m + this.camera.m31;
      double eyeZ = origin.field_78728_n + this.camera.m32;
      int minX = cell(eyeX - windX - span);
      int maxX = cell(eyeX - windX + span);
      int minY = cell(player.field_72448_b - windY - 13.0);
      int maxY = cell(player.field_72448_b - windY + 16.0);
      int minZ = cell(eyeZ - windZ - span);
      int maxZ = cell(eyeZ - windZ + span);
      GL11.glEnable(2929);
      GL11.glDepthFunc(515);
      GL11.glEnable(3042);
      OpenGlHelper.func_148821_a(770, 771, 0, 1);
      this.mote.use();
      this.mote.uniformColor("uColor", color);
      GL11.glBegin(7);

      for (int cy = minY; cy <= maxY; cy++) {
         for (int cz = minZ; cz <= maxZ; cz++) {
            for (int cx = minX; cx <= maxX; cx++) {
               long hash = seed(cx, cy, cz);
               double phase = fraction(hash, 30) * (Math.PI * 2) + this.drift * 0.56;
               double px = (cx + fraction(hash, 0)) * 4.0 + windX + 0.55 * Math.sin(phase);
               double py = (cy + fraction(hash, 10)) * 4.0 + windY + 0.35 * Math.cos(phase);
               double pz = (cz + fraction(hash, 20)) * 4.0 + windZ + 0.55 * Math.cos(phase);
               double dx = px - eyeX;
               double dy = py - eyeY;
               double dz = pz - eyeZ;
               double forward = -(this.view.m02 * dx + this.view.m12 * dy + this.view.m22 * dz);
               double distance2 = dx * dx + dy * dy + dz * dz;
               if (!(forward < 0.55) && !(distance2 >= span * span)) {
                  double side = this.view.m00 * dx + this.view.m10 * dy + this.view.m20 * dz;
                  double up = this.view.m01 * dx + this.view.m11 * dy + this.view.m21 * dz;
                  if (!(Math.abs(side * this.projection.m00) > forward + 0.24) && !(Math.abs(up * this.projection.m11) > forward + 0.24)) {
                     double distance = Math.sqrt(distance2);
                     double fade = smooth((distance - 0.75) / 2.5)
                        * smooth((span - distance) / 10.0)
                        * smooth((14.0 - Math.abs(py - player.field_72448_b - 1.0)) / 7.0);
                     float strength = (float)fraction(hash, 40);
                     float alpha = (float)(fade * (0.36 + 0.55 * strength));
                     if (!(alpha < 0.01F)) {
                        double size = 0.034 + 0.104 * strength * strength;
                        double tilt = phase * 0.38;
                        double a = Math.cos(tilt);
                        double b = Math.sin(tilt);
                        double rx = size * (this.camera.m00 * a + this.camera.m10 * b);
                        double ry = size * (this.camera.m01 * a + this.camera.m11 * b);
                        double rz = size * (this.camera.m02 * a + this.camera.m12 * b);
                        double ux = size * 0.6 * (this.camera.m10 * a - this.camera.m00 * b);
                        double uy = size * 0.6 * (this.camera.m11 * a - this.camera.m01 * b);
                        double uz = size * 0.6 * (this.camera.m12 * a - this.camera.m02 * b);
                        px -= origin.field_78730_l;
                        py -= origin.field_78731_m;
                        pz -= origin.field_78728_n;
                        GL11.glColor4f(1.0F, 1.0F, 1.0F, alpha);
                        vertex(0.0F, 0.0F, px - rx - ux, py - ry - uy, pz - rz - uz);
                        vertex(1.0F, 0.0F, px + rx - ux, py + ry - uy, pz + rz - uz);
                        vertex(1.0F, 1.0F, px + rx + ux, py + ry + uy, pz + rz + uz);
                        vertex(0.0F, 1.0F, px - rx + ux, py - ry + uy, pz - rz + uz);
                     }
                  }
               }
            }
         }
      }

      GL11.glEnd();
   }

   private static int cell(double value) {
      return MathHelper.func_76128_c(value / 4.0);
   }

   private static long seed(int x, int y, int z) {
      long hash = x * -7046029254386353131L ^ y * 7146057691288625177L ^ z * -7723592293110705685L;
      hash = (hash ^ hash >>> 30) * -4658895280553007687L;
      hash = (hash ^ hash >>> 27) * -7723592293110705685L;
      return hash ^ hash >>> 31;
   }

   private static double fraction(long hash, int shift) {
      return (hash >>> shift & 1023L) / 1024.0;
   }

   private static double smooth(double x) {
      double t = MathHelper.func_151237_a(x, 0.0, 1.0);
      return t * t * (3.0 - 2.0 * t);
   }

   private void ensureTargets(int w, int h) {
      if (this.width != w || this.height != h || this.fogTarget == 0) {
         if (this.fogTarget != 0) {
            OpenGlHelper.func_153174_h(this.fogTarget);
         }

         if (this.depthTexture != 0) {
            GL11.glDeleteTextures(this.depthTexture);
         }

         if (this.fogTexture != 0) {
            GL11.glDeleteTextures(this.fogTexture);
         }

         this.depthTexture = texture(w, h, 33190, 6402, 5125);
         this.fogTexture = texture((w + 1) / 2, (h + 1) / 2, 32856, 6408, 5121);
         this.fogTarget = OpenGlHelper.func_153165_e();
         OpenGlHelper.func_153171_g(OpenGlHelper.field_153198_e, this.fogTarget);
         OpenGlHelper.func_153188_a(OpenGlHelper.field_153198_e, OpenGlHelper.field_153200_g, 3553, this.fogTexture, 0);
         if (OpenGlHelper.func_153167_i(OpenGlHelper.field_153198_e) != OpenGlHelper.field_153202_i) {
            throw new IllegalStateException("Incomplete Floating Fog framebuffer");
         }

         this.width = w;
         this.height = h;
      }
   }

   private static int texture(int width, int height, int internal, int format, int type) {
      int id = GL11.glGenTextures();
      bind(0, id);
      GL11.glTexImage2D(3553, 0, internal, width, height, 0, format, type, (ByteBuffer)null);
      GL11.glTexParameteri(3553, 10241, 9728);
      GL11.glTexParameteri(3553, 10240, 9728);
      GL11.glTexParameteri(3553, 10242, 33071);
      GL11.glTexParameteri(3553, 10243, 33071);
      return id;
   }

   private static void bind(int unit, int texture) {
      OpenGlHelper.func_77473_a(OpenGlHelper.field_77478_a + unit);
      GL11.glBindTexture(3553, texture);
   }

   private static void quad() {
      GL11.glBegin(7);
      vertex(0.0F, 0.0F, -1.0, -1.0, 0.0);
      vertex(1.0F, 0.0F, 1.0, -1.0, 0.0);
      vertex(1.0F, 1.0F, 1.0, 1.0, 0.0);
      vertex(0.0F, 1.0F, -1.0, 1.0, 0.0);
      GL11.glEnd();
   }

   private static void vertex(float u, float v, double x, double y, double z) {
      GL11.glTexCoord2f(u, v);
      GL11.glVertex3d(x, y, z);
   }
}
