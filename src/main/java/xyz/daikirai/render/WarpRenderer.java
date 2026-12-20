package xyz.daikirai.render;

import java.nio.Buffer;
import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.shader.Framebuffer;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.util.vector.Matrix4f;
import xyz.daikirai.gui.onyx.render.Shader;
import xyz.daikirai.module.render.WarpTransitionModule;

public final class WarpRenderer {
   private final Minecraft mc = Minecraft.func_71410_x();
   private Shader composite;
   private boolean failed;
   private int scene = -1;
   private int depth = -1;
   private int width;
   private int height;
   private final Matrix4f inverse = new Matrix4f();
   private final Matrix4f live = new Matrix4f();
   private final float[] offset = new float[3];
   private final float[] player = new float[3];
   private final FloatBuffer matrixBuffer = BufferUtils.createFloatBuffer(16);
   private final IntBuffer viewportBuffer = BufferUtils.createIntBuffer(16);
   private final Matrix4f projection = new Matrix4f();
   private final Matrix4f view = new Matrix4f();

   public void reset() {
      this.failed = false;
   }

   public void dispose() {
      for (int texture : new int[]{this.scene, this.depth}) {
         if (texture != -1) {
            GL11.glDeleteTextures(texture);
         }
      }

      this.scene = this.depth = -1;
      this.width = this.height = 0;
   }

   public void render(WarpTransitionModule settings) {
      Framebuffer target = this.mc.func_147110_a();
      if (!this.failed && target != null && OpenGlHelper.field_148824_g && OpenGlHelper.func_148822_b()) {
         int previousFbo = GL11.glGetInteger(36006);
         if (previousFbo == target.field_147616_f) {
            this.cameraForward(this.live);
            if (Matrix4f.invert(this.live, this.inverse) != null) {
               this.anchor(settings, this.offset, this.player);
               int matrix = GL11.glGetInteger(2976);
               ((Buffer)this.viewportBuffer).clear();
               GL11.glGetInteger(2978, this.viewportBuffer);
               int vx = this.viewportBuffer.get(0);
               int vy = this.viewportBuffer.get(1);
               int vw = this.viewportBuffer.get(2);
               int vh = this.viewportBuffer.get(3);
               int[] previousTexture = saveTextures();

               try (WorldRenderState state = new WorldRenderState(true)) {
                  GL11.glMatrixMode(5889);
                  GL11.glPushMatrix();
                  GL11.glMatrixMode(5888);
                  GL11.glPushMatrix();

                  try {
                     if (this.composite == null) {
                        this.composite = Shader.load("onyx_warp", "onyx_fog_composite");
                     }

                     if (this.composite.valid()) {
                        OpenGlHelper.func_153171_g(OpenGlHelper.field_153198_e, target.field_147616_f);
                        this.ensure(target.field_147621_c, target.field_147618_d);
                        bind(0, this.scene);
                        GL11.glCopyTexSubImage2D(3553, 0, 0, 0, 0, 0, this.width, this.height);
                        bind(0, this.depth);
                        GL11.glCopyTexSubImage2D(3553, 0, 0, 0, 0, 0, this.width, this.height);
                        GL11.glMatrixMode(5889);
                        GL11.glLoadIdentity();
                        GL11.glOrtho(0.0, 1.0, 0.0, 1.0, -1.0, 1.0);
                        GL11.glMatrixMode(5888);
                        GL11.glLoadIdentity();
                        GL11.glDisable(3042);
                        GL11.glDisable(2929);
                        GL11.glEnable(3553);
                        GL11.glViewport(0, 0, target.field_147621_c, target.field_147618_d);
                        this.composite.use();
                        this.composite.uniform1i("SceneSampler", 0);
                        this.composite.uniform1i("DepthSampler", 1);
                        this.matrix("uInverse", this.inverse);
                        this.composite.uniform1f("uReproject", 0.0F);
                        this.composite.uniform3f("uOffset", this.offset[0], this.offset[1], this.offset[2]);
                        this.composite.uniform3f("uPlayer", this.player[0], this.player[1], this.player[2]);
                        this.composite.uniform4f("uState", settings.radius, settings.sceneMix, settings.fade, 0.0F);
                        this.composite.uniform1f("uMode", settings.mode);
                        this.composite.uniform1f("uMax", settings.far > 0.0F ? settings.far : 64.0F);
                        this.composite.uniform2f("uPixel", 1.0F / this.width, 1.0F / this.height);
                        bind(1, this.depth);
                        bind(0, this.scene);
                        GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
                        quad();
                        return;
                     }

                     this.failed = true;
                  } finally {
                     OpenGlHelper.func_153171_g(OpenGlHelper.field_153198_e, previousFbo);
                     GL11.glViewport(vx, vy, vw, vh);
                     GL11.glMatrixMode(5888);
                     GL11.glPopMatrix();
                     GL11.glMatrixMode(5889);
                     GL11.glPopMatrix();
                     GL11.glMatrixMode(matrix);
                     restoreTextures(previousTexture);
                  }
               } catch (RuntimeException error) {
                  this.failed = true;
                  this.dispose();
                  System.err.println("[onyx] Warp Transition disabled after render failure: " + error);
               }
            }
         }
      }
   }

   private void matrix(String name, Matrix4f m) {
      this.composite.uniform4f(name + "0", m.m00, m.m01, m.m02, m.m03);
      this.composite.uniform4f(name + "1", m.m10, m.m11, m.m12, m.m13);
      this.composite.uniform4f(name + "2", m.m20, m.m21, m.m22, m.m23);
      this.composite.uniform4f(name + "3", m.m30, m.m31, m.m32, m.m33);
   }

   public void black() {
      Framebuffer target = this.mc.func_147110_a();
      if (target != null) {
         int previousFbo = GL11.glGetInteger(36006);
         boolean fbo = OpenGlHelper.func_148822_b();
         int matrix = GL11.glGetInteger(2976);

         try (WorldRenderState state = new WorldRenderState(true)) {
            GL11.glMatrixMode(5889);
            GL11.glPushMatrix();
            GL11.glMatrixMode(5888);
            GL11.glPushMatrix();

            try {
               if (fbo) {
                  OpenGlHelper.func_153171_g(OpenGlHelper.field_153198_e, target.field_147616_f);
               }

               OpenGlHelper.func_153161_d(0);
               GL11.glMatrixMode(5889);
               GL11.glLoadIdentity();
               GL11.glOrtho(0.0, 1.0, 0.0, 1.0, -1.0, 1.0);
               GL11.glMatrixMode(5888);
               GL11.glLoadIdentity();
               GL11.glDisable(3042);
               GL11.glDisable(2929);
               GL11.glDisable(3553);
               GL11.glColor4f(0.0F, 0.0F, 0.0F, 1.0F);
               quad();
               GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
               GL11.glEnable(3553);
            } finally {
               if (fbo) {
                  OpenGlHelper.func_153171_g(OpenGlHelper.field_153198_e, previousFbo);
               }

               GL11.glMatrixMode(5888);
               GL11.glPopMatrix();
               GL11.glMatrixMode(5889);
               GL11.glPopMatrix();
               GL11.glMatrixMode(matrix);
            }
         } catch (RuntimeException error) {
            System.err.println("[onyx] Warp Transition black overlay failed: " + error);
         }
      }
   }

   private void cameraForward(Matrix4f out) {
      ((Buffer)this.matrixBuffer).clear();
      GL11.glGetFloat(2983, this.matrixBuffer);
      this.projection.load(this.matrixBuffer);
      ((Buffer)this.matrixBuffer).clear();
      GL11.glGetFloat(2982, this.matrixBuffer);
      this.view.load(this.matrixBuffer);
      Matrix4f.mul(this.projection, this.view, out);
   }

   private void anchor(WarpTransitionModule settings, float[] off, float[] pl) {
      double ax = Math.floor(settings.centerX);
      double ay = Math.floor(settings.centerY);
      double az = Math.floor(settings.centerZ);
      off[0] = (float)(this.mc.func_175598_ae().field_78730_l - ax);
      off[1] = (float)(this.mc.func_175598_ae().field_78731_m - ay);
      off[2] = (float)(this.mc.func_175598_ae().field_78728_n - az);
      pl[0] = (float)(settings.centerX - ax);
      pl[1] = (float)(settings.centerY - ay);
      pl[2] = (float)(settings.centerZ - az);
   }

   private static int[] saveTextures() {
      int[] previous = new int[2];

      for (int unit = 0; unit < previous.length; unit++) {
         GlStateManager.func_179138_g(OpenGlHelper.field_77478_a + unit);
         previous[unit] = GL11.glGetInteger(32873);
      }

      GlStateManager.func_179138_g(OpenGlHelper.field_77478_a);
      return previous;
   }

   private static void restoreTextures(int[] previous) {
      for (int unit = 0; unit < previous.length; unit++) {
         GlStateManager.func_179138_g(OpenGlHelper.field_77478_a + unit);
         GlStateManager.func_179144_i(previous[unit]);
      }

      GlStateManager.func_179138_g(OpenGlHelper.field_77478_a);
   }

   private void ensure(int w, int h) {
      if (this.width != w || this.height != h || this.scene == -1) {
         if (this.scene != -1) {
            GL11.glDeleteTextures(this.scene);
         }

         if (this.depth != -1) {
            GL11.glDeleteTextures(this.depth);
         }

         this.scene = texture(w, h, false);
         this.depth = texture(w, h, true);
         this.width = w;
         this.height = h;
      }
   }

   private static int texture(int width, int height, boolean depth) {
      int texture = GL11.glGenTextures();
      bind(0, texture);
      GL11.glTexImage2D(3553, 0, depth ? 33190 : 32856, width, height, 0, depth ? 6402 : 6408, depth ? 5126 : 5121, (ByteBuffer)null);
      int filter = depth ? 9728 : 9729;
      GL11.glTexParameteri(3553, 10241, filter);
      GL11.glTexParameteri(3553, 10240, filter);
      GL11.glTexParameteri(3553, 10242, 33071);
      GL11.glTexParameteri(3553, 10243, 33071);
      return texture;
   }

   private static void bind(int unit, int texture) {
      GlStateManager.func_179138_g(OpenGlHelper.field_77478_a + unit);
      GlStateManager.func_179144_i(texture);
   }

   private static void quad() {
      GL11.glBegin(7);
      GL11.glTexCoord2f(0.0F, 0.0F);
      GL11.glVertex2f(0.0F, 0.0F);
      GL11.glTexCoord2f(1.0F, 0.0F);
      GL11.glVertex2f(1.0F, 0.0F);
      GL11.glTexCoord2f(1.0F, 1.0F);
      GL11.glVertex2f(1.0F, 1.0F);
      GL11.glTexCoord2f(0.0F, 1.0F);
      GL11.glVertex2f(0.0F, 1.0F);
      GL11.glEnd();
   }
}
