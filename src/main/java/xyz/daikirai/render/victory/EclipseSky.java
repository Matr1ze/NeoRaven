package xyz.daikirai.render.victory;

import java.nio.Buffer;
import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.util.Random;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.texture.ITextureObject;
import net.minecraft.util.Vec3;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.util.vector.Matrix4f;
import xyz.daikirai.gui.onyx.render.Shader;
import xyz.daikirai.render.WorldRenderState;

final class EclipseSky {
   static final double DURATION = 37.0;
   private static final double SWEEP_END = 0.88;
   private static final double SKY_TILT = -51.0;
   private static final double SKY_COS = Math.cos(Math.toRadians(-51.0));
   private static final double SKY_SIN = Math.sin(Math.toRadians(-51.0));
   private static final int SEGMENTS = 128;
   private static Shader tint;
   private int sceneTexture;
   private int width;
   private int height;
   private int depthTexture;
   private int depthWidth;
   private int depthHeight;
   private static final double[] COS = new double[129];
   private static final double[] SIN = new double[129];
   private final FloatBuffer view = BufferUtils.createFloatBuffer(16);
   private final Matrix4f projection = new Matrix4f();
   private final Matrix4f model = new Matrix4f();
   private final Matrix4f inverse = new Matrix4f();
   private Vec3 origin;
   private final long start;
   private float yaw;
   private final EclipseSky.Fragment[] belt = new EclipseSky.Fragment[1380];
   private final GiantPlayer giant = new GiantPlayer();

   EclipseSky(long now, float yaw, Vec3 origin) {
      this.start = now;
      this.yaw = yaw;
      this.origin = origin;
      Random random = new Random(176L);

      for (int i = 0; i < this.belt.length; i++) {
         this.belt[i] = new EclipseSky.Fragment(random);
      }
   }

   void move(Vec3 anchor, float turn) {
      this.origin = anchor;
      this.yaw += turn;
   }

   boolean finished(long now) {
      return (now - this.start) * 1.0E-9 >= 37.0;
   }

   void dispose() {
      if (this.sceneTexture != 0) {
         GL11.glDeleteTextures(this.sceneTexture);
      }

      this.sceneTexture = 0;
      this.releaseDepth();
   }

   void render(long now, boolean showGiant) {
      double time = (now - this.start) * 1.0E-9;
      if (!(time < 0.0) && !(time >= 37.0)) {
         double alpha = 1.0 - VictoryScene.smooth(35.85, 37.0, time);
         double rise = VictoryScene.smooth(0.42, 1.67, time);
         double beat = (time - 0.325) * 95.0 / 60.0;
         double pulse = Math.exp(-5.0 * (beat - Math.floor(beat)));
         Minecraft mc = Minecraft.func_71410_x();
         ITextureObject skin = showGiant ? mc.func_110434_K().func_110581_b(mc.field_71439_g.func_110306_p()) : null;

         try (WorldRenderState ignored = new WorldRenderState(false)) {
            GL11.glDepthRange(1.0, 1.0);
            GL11.glDepthFunc(516);
            this.tintWorld(mc, time, alpha);
            ((Buffer)this.view).clear();
            GL11.glGetFloat(2982, this.view);
            this.view.put(12, 0.0F).put(13, 0.0F).put(14, 0.0F);
            ((Buffer)this.view).rewind();
            GL11.glLoadMatrix(this.view);
            GL11.glDepthFunc(515);
            GL11.glRotated(-this.yaw, 0.0, 1.0, 0.0);
            GL11.glRotated(-51.0, 1.0, 0.0, 0.0);
            double radius = (0.82 + 0.008 * pulse) * rise;
            if (time > 0.23) {
               dome(radius, alpha, pulse, time);
            }

            if (rise > 0.0) {
               GL11.glBegin(7);

               for (EclipseSky.Fragment rock : this.belt) {
                  rock.draw(time, radius, alpha * rise);
               }

               GL11.glEnd();
            }

            if (showGiant && time > 0.95) {
               this.giant.render(skin, time, pulse, alpha * VictoryScene.smooth(0.95, 2.24, time));
            }
         }
      }
   }

   private void tintWorld(Minecraft mc, double time, double alpha) {
      if (tint == null) {
         tint = Shader.load("onyx_victory_red", "onyx_hud_blur");
      }

      if (!tint.valid()) {
         tintWithoutShader(time, alpha);
      } else {
         int w = mc.field_71443_c;
         int h = mc.field_71440_d;
         boolean sweeping = time < 0.88;
         if (!sweeping) {
            this.releaseDepth();
         }

         boolean useDepth = sweeping && this.copyDepth(w, h);
         if (this.sceneTexture == 0) {
            this.sceneTexture = newTexture();
         }

         GL11.glBindTexture(3553, this.sceneTexture);
         if (this.width == w && this.height == h) {
            GL11.glCopyTexSubImage2D(3553, 0, 0, 0, 0, 0, w, h);
         } else {
            this.width = w;
            this.height = h;
            GL11.glCopyTexImage2D(3553, 0, 32856, 0, 0, w, h, 0);
         }

         tint.use();
         tint.uniform1i("SceneSampler", 0);
         tint.uniform1i("DepthSampler", 1);
         tint.uniform1f("uStrength", (float)alpha);
         tint.uniform1f("uTime", (float)Math.min(time, 0.88));
         tint.uniform1f("uUseDepth", useDepth ? 1.0F : 0.0F);
         if (useDepth) {
            RenderManager camera = mc.func_175598_ae();
            tint.uniform3f(
               "uOffset",
               (float)(camera.field_78730_l - this.origin.field_72450_a),
               (float)(camera.field_78731_m - this.origin.field_72448_b),
               (float)(camera.field_78728_n - this.origin.field_72449_c)
            );
            tint.uniform4f("uInverse0", this.inverse.m00, this.inverse.m01, this.inverse.m02, this.inverse.m03);
            tint.uniform4f("uInverse1", this.inverse.m10, this.inverse.m11, this.inverse.m12, this.inverse.m13);
            tint.uniform4f("uInverse2", this.inverse.m20, this.inverse.m21, this.inverse.m22, this.inverse.m23);
            tint.uniform4f("uInverse3", this.inverse.m30, this.inverse.m31, this.inverse.m32, this.inverse.m33);
         }

         GL11.glDisable(3042);
         GL11.glRectf(-1.0F, -1.0F, 1.0F, 1.0F);
         GL11.glEnable(3042);
         Shader.unbind();
      }
   }

   private boolean copyDepth(int w, int h) {
      ((Buffer)this.view).clear();
      GL11.glGetFloat(2982, this.view);
      this.model.load(this.view);
      ((Buffer)this.view).clear();
      GL11.glGetFloat(2983, this.view);
      this.projection.load(this.view);
      Matrix4f.mul(this.projection, this.model, this.inverse);
      if (Matrix4f.invert(this.inverse, this.inverse) == null) {
         return false;
      }

      OpenGlHelper.func_77473_a(OpenGlHelper.field_77478_a + 1);
      if (this.depthTexture == 0) {
         this.depthTexture = newTexture();
      }

      GL11.glBindTexture(3553, this.depthTexture);
      if (w != this.depthWidth || h != this.depthHeight) {
         this.depthWidth = w;
         this.depthHeight = h;
         GL11.glTexImage2D(3553, 0, 33190, w, h, 0, 6402, 5126, (ByteBuffer)null);
      }

      GL11.glCopyTexSubImage2D(3553, 0, 0, 0, 0, 0, w, h);
      OpenGlHelper.func_77473_a(OpenGlHelper.field_77478_a);
      return true;
   }

   private void releaseDepth() {
      if (this.depthTexture != 0) {
         GL11.glDeleteTextures(this.depthTexture);
         this.depthTexture = this.depthWidth = this.depthHeight = 0;
      }
   }

   private static int newTexture() {
      int texture = GL11.glGenTextures();
      GL11.glBindTexture(3553, texture);
      GL11.glTexParameteri(3553, 10241, 9728);
      GL11.glTexParameteri(3553, 10240, 9728);
      GL11.glTexParameteri(3553, 10242, 33071);
      GL11.glTexParameteri(3553, 10243, 33071);
      return texture;
   }

   private static void tintWithoutShader(double time, double alpha) {
      double top = Math.min(1.0, -1.0 + 2.24 * time / 0.88);
      double base = Math.max(-1.0, Math.min(1.0, -1.24 + 2.24 * time / 0.88));
      GL11.glMatrixMode(5889);
      GL11.glPushMatrix();
      GL11.glLoadIdentity();
      GL11.glMatrixMode(5888);
      GL11.glPushMatrix();
      GL11.glLoadIdentity();
      GL11.glBlendFunc(0, 768);
      tintStrip(base, top, WorldRenderState.mix(16777215, 16720688, alpha), 1.0, 16777215, 1.0);
      GL11.glBlendFunc(770, 771);
      tintStrip(base, top, 14681869, 0.14 * alpha, 14681869, 0.0);
      GL11.glPopMatrix();
      GL11.glMatrixMode(5889);
      GL11.glPopMatrix();
      GL11.glMatrixMode(5888);
   }

   private static void tintStrip(double base, double top, int rgb, double alpha, int clear, double clearAlpha) {
      WorldRenderState.color(rgb, alpha);
      GL11.glRectd(-1.0, -1.0, 1.0, base);
      GL11.glBegin(7);
      GL11.glVertex2d(-1.0, base);
      GL11.glVertex2d(1.0, base);
      WorldRenderState.color(clear, clearAlpha);
      GL11.glVertex2d(1.0, top);
      GL11.glVertex2d(-1.0, top);
      GL11.glEnd();
   }

   private static void dome(double radius, double alpha, double pulse, double time) {
      double flash = 1.0 - VictoryScene.smooth(0.23, 0.72, time);
      int red = WorldRenderState.mix(16190244, 16733792, flash * 0.84 + pulse * 0.12);
      int rim = WorldRenderState.mix(16717865, 16751481, 0.15 + pulse * 0.22);
      double edge = Math.max(0.002, radius);
      GL11.glBegin(7);
      band(0.0, edge * 0.55, 197127, 786694, alpha, time);
      band(edge * 0.55, edge * 0.8, 786694, 3145993, alpha, time);
      band(edge * 0.8, edge * 0.95, 3145993, 7471115, alpha, time);
      band(edge * 0.95, edge, 7471115, 10551312, alpha, time);
      band(edge, edge + 0.009, 10551312, rim, alpha, time);
      band(edge + 0.009, edge + 0.09, rim, red, alpha, time);
      band(edge + 0.09, 1.62, red, 13239321, alpha, time);
      band(1.62, 2.3, 13239321, 9896730, alpha, time);
      band(2.3, Math.PI, 9896730, 5832984, alpha, time);
      GL11.glEnd();
   }

   private static void band(double a, double b, int inner, int outer, double alpha, double time) {
      int steps = time < 0.88 ? Math.max(1, (int)Math.ceil((b - a) / 0.12)) : 1;
      double r = Math.sin(a);
      double z = Math.cos(a);
      int shade = inner;

      for (int step = 1; step <= steps; step++) {
         double part = (double)step / steps;
         double angle = a + (b - a) * part;
         double nextR = Math.sin(angle);
         double nextZ = Math.cos(angle);
         int nextShade = WorldRenderState.mix(inner, outer, part);

         for (int i = 0; i < 128; i++) {
            skyVertex(i, r, z, shade, alpha, time);
            skyVertex(i + 1, r, z, shade, alpha, time);
            skyVertex(i + 1, nextR, nextZ, nextShade, alpha, time);
            skyVertex(i, nextR, nextZ, nextShade, alpha, time);
         }

         r = nextR;
         z = nextZ;
         shade = nextShade;
      }
   }

   private static void skyVertex(int segment, double r, double z, int shade, double alpha, double time) {
      double y = SIN[segment] * r;
      WorldRenderState.color(shade, alpha * skyCoverage(time, y, z));
      GL11.glVertex3d(COS[segment] * r * 16.0, y * 16.0, z * 16.0);
   }

   private static double skyCoverage(double time, double y, double z) {
      if (time >= 0.88) {
         return 1.0;
      }

      double elevation = y * SKY_COS - z * SKY_SIN;
      double arrival = 0.23 + 0.52 * Math.max(0.0, elevation);
      return VictoryScene.smooth(arrival, arrival + 0.13, time);
   }

   static {
      for (int i = 0; i <= 128; i++) {
         COS[i] = Math.cos((Math.PI * 2) * i / 128.0);
         SIN[i] = Math.sin((Math.PI * 2) * i / 128.0);
      }
   }

   private static final class Fragment {
      private final double angle;
      private final double offset;
      private final double speed;
      private final double spin;
      private final double size;
      private final double aspect;
      private final int shade;

      Fragment(Random random) {
         this.angle = random.nextDouble() * 2.0 * Math.PI;
         this.offset = random.nextGaussian() * 0.047 + 0.075;
         this.speed = 0.052 + random.nextDouble() * 0.045;
         this.spin = random.nextDouble() * 1.5 - 0.75;
         this.size = 0.0015 + 0.017 * Math.pow(random.nextDouble(), 6.0);
         this.aspect = 0.36 + random.nextDouble() * 0.55;
         this.shade = WorldRenderState.mix(1574161, 9111062, random.nextDouble());
      }

      void draw(double time, double radius, double alpha) {
         double a = this.angle + time * this.speed;
         double distance = radius + this.offset + 0.023 * Math.sin(a * 3.0 + time * 0.18);
         double x = Math.cos(a) * Math.sin(distance);
         double y = Math.sin(a) * Math.sin(distance);
         double z = Math.cos(distance);
         alpha *= EclipseSky.skyCoverage(time, y, z);
         if (!(alpha <= 0.0)) {
            double tilt = this.angle * 7.0 + time * this.spin;
            double u = Math.cos(tilt) * this.size;
            double v = Math.sin(tilt) * this.size;
            double dx = -v * this.aspect;
            double dy = u * this.aspect;
            double depth = this.size * (0.52 + 0.29 * Math.sin(tilt));
            WorldRenderState.color(this.shade, alpha * 0.86);
            GL11.glVertex3d(x - u, y - v, z);
            GL11.glVertex3d(x + dx, y + dy, z);
            GL11.glVertex3d(x + u, y + v, z);
            GL11.glVertex3d(x - dx, y - dy, z);
            WorldRenderState.color(1443086, alpha * 0.91);
            GL11.glVertex3d(x - u, y - v, z);
            GL11.glVertex3d(x - dx, y - dy, z);
            GL11.glVertex3d(x - dx - depth, y - dy - depth, z);
            GL11.glVertex3d(x - u - depth, y - v - depth, z);
            WorldRenderState.color(4851217, alpha * 0.9);
            GL11.glVertex3d(x - dx, y - dy, z);
            GL11.glVertex3d(x + u, y + v, z);
            GL11.glVertex3d(x + u - depth, y + v - depth, z);
            GL11.glVertex3d(x - dx - depth, y - dy - depth, z);
         }
      }
   }
}
