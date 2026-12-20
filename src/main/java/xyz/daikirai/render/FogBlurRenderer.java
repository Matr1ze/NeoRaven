package xyz.daikirai.render;

import java.nio.Buffer;
import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.shader.Framebuffer;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.util.vector.Matrix4f;
import xyz.daikirai.gui.onyx.material.Theme;
import xyz.daikirai.gui.onyx.render.Shader;
import xyz.daikirai.module.render.FogBlurModule;

public final class FogBlurRenderer {
   private final Minecraft mc = Minecraft.func_71410_x();
   private Shader down;
   private Shader up;
   private Shader composite;
   private int half = -1;
   private int quarter = -1;
   private int depth = -1;
   private int halfFbo = -1;
   private int quarterFbo = -1;
   private int width;
   private int height;
   private boolean failed;
   private final FloatBuffer matrixBuffer = BufferUtils.createFloatBuffer(16);
   private final Matrix4f projection = new Matrix4f();
   private final Matrix4f view = new Matrix4f();
   private final Matrix4f inverse = new Matrix4f();

   public void reset() {
      this.failed = false;
   }

   public void dispose() {
      if (this.halfFbo != -1) {
         OpenGlHelper.func_153174_h(this.halfFbo);
      }

      if (this.quarterFbo != -1) {
         OpenGlHelper.func_153174_h(this.quarterFbo);
      }

      for (int texture : new int[]{this.half, this.quarter, this.depth}) {
         if (texture != -1) {
            GL11.glDeleteTextures(texture);
         }
      }

      this.half = this.quarter = this.depth = this.halfFbo = this.quarterFbo = -1;
      this.width = this.height = 0;
   }

   public void render(FogBlurModule settings, float partialTicks) {
      Framebuffer scene = this.mc.func_147110_a();
      if (!this.failed && OpenGlHelper.field_148824_g && OpenGlHelper.func_148822_b() && scene != null) {
         ((Buffer)this.matrixBuffer).clear();
         GL11.glGetFloat(2983, this.matrixBuffer);
         this.projection.load(this.matrixBuffer);
         ((Buffer)this.matrixBuffer).clear();
         GL11.glGetFloat(2982, this.matrixBuffer);
         this.view.load(this.matrixBuffer);
         Matrix4f.mul(this.projection, this.view, this.inverse);
         if (Matrix4f.invert(this.inverse, this.inverse) != null) {
            float playerX = (float)(
               this.mc.field_71439_g.field_70142_S
                  + (this.mc.field_71439_g.field_70165_t - this.mc.field_71439_g.field_70142_S) * partialTicks
                  - this.mc.func_175598_ae().field_78730_l
            );
            float playerZ = (float)(
               this.mc.field_71439_g.field_70136_U
                  + (this.mc.field_71439_g.field_70161_v - this.mc.field_71439_g.field_70136_U) * partialTicks
                  - this.mc.func_175598_ae().field_78728_n
            );
            int previousFbo = GL11.glGetInteger(36006);
            int matrix = GL11.glGetInteger(2976);
            int[] previousTexture = new int[3];

            try (WorldRenderState state = new WorldRenderState(true)) {
               for (int unit = 0; unit < previousTexture.length; unit++) {
                  GlStateManager.func_179138_g(OpenGlHelper.field_77478_a + unit);
                  previousTexture[unit] = GL11.glGetInteger(32873);
               }

               GlStateManager.func_179138_g(OpenGlHelper.field_77478_a);
               GL11.glMatrixMode(5889);
               GL11.glPushMatrix();

               try {
                  if (this.down == null) {
                     this.down = Shader.load("onyx_fog_down");
                     this.up = Shader.load("onyx_fog_up");
                     this.composite = Shader.load("onyx_fog_composite");
                  }

                  if (this.down.valid() && this.up.valid() && this.composite.valid()) {
                     this.ensure(scene.field_147621_c, scene.field_147618_d);
                     OpenGlHelper.func_153171_g(OpenGlHelper.field_153198_e, previousFbo);
                     bind(0, this.depth);
                     GL11.glCopyTexSubImage2D(3553, 0, 0, 0, 0, 0, this.width, this.height);
                     GL11.glLoadIdentity();
                     GL11.glOrtho(0.0, 1.0, 0.0, 1.0, -1.0, 1.0);
                     GL11.glMatrixMode(5888);
                     GL11.glLoadIdentity();
                     GL11.glDisable(3042);
                     GL11.glDisable(2929);
                     GL11.glEnable(3553);
                     int hw = Math.max(1, this.width / 2);
                     int hh = Math.max(1, this.height / 2);
                     int qw = Math.max(1, hw / 2);
                     int qh = Math.max(1, hh / 2);
                     pass(this.down, scene.field_147617_g, this.halfFbo, hw, hh, this.width, this.height);
                     pass(this.down, this.half, this.quarterFbo, qw, qh, hw, hh);
                     pass(this.up, this.quarter, this.halfFbo, hw, hh, qw, qh);
                     OpenGlHelper.func_153171_g(OpenGlHelper.field_153198_e, previousFbo);
                     GL11.glViewport(0, 0, this.width, this.height);
                     this.composite.use();
                     this.composite.uniform1i("BlurSampler", 1);
                     this.composite.uniform1i("DepthSampler", 2);
                     this.composite.uniform4f("uInverse0", this.inverse.m00, this.inverse.m01, this.inverse.m02, this.inverse.m03);
                     this.composite.uniform4f("uInverse1", this.inverse.m10, this.inverse.m11, this.inverse.m12, this.inverse.m13);
                     this.composite.uniform4f("uInverse2", this.inverse.m20, this.inverse.m21, this.inverse.m22, this.inverse.m23);
                     this.composite.uniform4f("uInverse3", this.inverse.m30, this.inverse.m31, this.inverse.m32, this.inverse.m33);
                     this.composite.uniform2f("uPlayer", playerX, playerZ);
                     this.composite
                        .uniform4f(
                           "uFog",
                           (float)settings.distance.getInput(),
                           (float)settings.fade.getInput(),
                           (float)settings.tint.getInput(),
                           settings.clientColor.isToggled() ? 1.0F : 0.0F
                        );
                     this.composite.uniformColor("uColor1", Theme.scheme().primary);
                     this.composite.uniformColor("uColor2", Theme.scheme().primary);
                     this.composite.uniformColor("uColor3", Theme.scheme().tertiary);
                     this.composite.uniformColor("uColor4", Theme.scheme().tertiary);
                     bind(1, this.half);
                     bind(2, this.depth);
                     GlStateManager.func_179138_g(OpenGlHelper.field_77478_a);
                     GL11.glEnable(3042);
                     OpenGlHelper.func_148821_a(770, 771, 1, 771);
                     quad();
                     return;
                  }

                  this.failed = true;
               } finally {
                  OpenGlHelper.func_153171_g(OpenGlHelper.field_153198_e, previousFbo);
                  GL11.glMatrixMode(5889);
                  GL11.glPopMatrix();
                  GL11.glMatrixMode(matrix);
                  restoreTextures(previousTexture);
               }
            } catch (RuntimeException error) {
               this.failed = true;
               this.dispose();
               System.err.println("[onyx] Fog Blur disabled after render failure: " + error);
            }
         }
      }
   }

   private static void restoreTextures(int[] previous) {
      for (int unit = 0; unit < previous.length; unit++) {
         GlStateManager.func_179138_g(OpenGlHelper.field_77478_a + unit);
         GlStateManager.func_179144_i(previous[unit]);
      }

      GlStateManager.func_179138_g(OpenGlHelper.field_77478_a);
   }

   private void ensure(int w, int h) {
      if (this.width != w || this.height != h || this.half == -1) {
         this.dispose();
         this.half = texture(Math.max(1, w / 2), Math.max(1, h / 2), false);
         this.quarter = texture(Math.max(1, w / 4), Math.max(1, h / 4), false);
         this.depth = texture(w, h, true);
         this.halfFbo = framebuffer(this.half);
         this.quarterFbo = framebuffer(this.quarter);
         this.width = w;
         this.height = h;
      }
   }

   private static int texture(int width, int height, boolean depth) {
      int texture = GL11.glGenTextures();
      bind(0, texture);
      GL11.glTexImage2D(3553, 0, depth ? 33190 : 32856, width, height, 0, depth ? 6402 : 6408, depth ? 5126 : 5121, (ByteBuffer)null);
      GL11.glTexParameteri(3553, 10241, 9729);
      GL11.glTexParameteri(3553, 10240, 9729);
      GL11.glTexParameteri(3553, 10242, 33071);
      GL11.glTexParameteri(3553, 10243, 33071);
      return texture;
   }

   private static int framebuffer(int texture) {
      int fbo = OpenGlHelper.func_153165_e();
      OpenGlHelper.func_153171_g(OpenGlHelper.field_153198_e, fbo);
      OpenGlHelper.func_153188_a(OpenGlHelper.field_153198_e, OpenGlHelper.field_153200_g, 3553, texture, 0);
      if (OpenGlHelper.func_153167_i(OpenGlHelper.field_153198_e) != OpenGlHelper.field_153202_i) {
         OpenGlHelper.func_153174_h(fbo);
         throw new IllegalStateException("Incomplete fog framebuffer");
      } else {
         return fbo;
      }
   }

   private static void bind(int unit, int texture) {
      GlStateManager.func_179138_g(OpenGlHelper.field_77478_a + unit);
      GlStateManager.func_179144_i(texture);
   }

   private static void pass(Shader shader, int texture, int fbo, int w, int h, int sourceW, int sourceH) {
      OpenGlHelper.func_153171_g(OpenGlHelper.field_153198_e, fbo);
      GL11.glViewport(0, 0, w, h);
      bind(0, texture);
      shader.use();
      shader.uniform1i("Sampler0", 0);
      shader.uniform2f("uSourceSize", sourceW, sourceH);
      quad();
   }

   private static void quad() {
      GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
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
