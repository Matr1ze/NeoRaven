package xyz.daikirai.render;

import java.nio.Buffer;
import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GLAllocation;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.texture.TextureUtil;
import net.minecraft.client.shader.Framebuffer;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import xyz.daikirai.gui.onyx.render.Shader;
import xyz.daikirai.module.render.SkyboxModule;

public final class SkyboxRenderer {
   private static final float RADIUS = 16.0F;
   private static final int RINGS = 24;
   private static final int SEGMENTS = 48;
   private static final int FRAMEBUFFER_BINDING = 36006;
   private static final FloatBuffer MODELVIEW = BufferUtils.createFloatBuffer(16);
   private static Shader skyShader;
   private static Shader blitShader;
   private static boolean unavailable;
   private static int dome = -1;
   private static final long START = System.nanoTime();
   private static int framebuffer = -1;
   private static int texture = -1;
   private static int previousTexture;
   private static int width;
   private static int height;
   private static int frames;

   private SkyboxRenderer() {
   }

   public static int frames() {
      return frames;
   }

   public static void reset() {
      frames = 0;
   }

   public static boolean available() {
      return skyShader != null && skyShader.valid() && !unavailable;
   }

   private static float elapsed() {
      return (float)(System.nanoTime() - START) / 1.0E9F;
   }

   public static boolean render(float partialTicks) {
      SkyboxModule module = SkyboxModule.instance;
      if (module == null || !module.isEnabled()) {
         return false;
      }

      if (unavailable) {
         return false;
      }

      Minecraft mc = Minecraft.func_71410_x();
      if (mc.field_71441_e != null && mc.field_71439_g != null) {
         if (mc.field_71441_e.field_73011_w.func_177502_q() == -1) {
            return false;
         }

         if (skyShader == null) {
            skyShader = Shader.load("onyx_sky");
         }

         if (!skyShader.valid()) {
            unavailable = true;
            return false;
         }

         try {
            previousTexture = GL11.glGetInteger(32873);
            Framebuffer target = mc.func_147110_a();
            float resolution = module.resolution();
            if (resolution < 0.999F && target != null && OpenGlHelper.func_148822_b() && ensureTarget(target, resolution)) {
               renderScaled(module, target);
            } else {
               drawDome(module);
            }

            frames++;
            return true;
         } catch (Throwable t) {
            unavailable = true;
            release();
            System.err.println("[onyx] skybox unavailable: " + t);
            return false;
         }
      } else {
         return false;
      }
   }

   private static void drawDome(SkyboxModule module) {
      GlStateManager.func_179090_x();
      GlStateManager.func_179140_f();
      GlStateManager.func_179118_c();
      GlStateManager.func_179084_k();
      GlStateManager.func_179106_n();
      GlStateManager.func_179129_p();
      GlStateManager.func_179132_a(false);
      GL11.glPushMatrix();
      ((Buffer)MODELVIEW).clear();
      GL11.glGetFloat(2982, MODELVIEW);
      ((Buffer)MODELVIEW).rewind();
      MODELVIEW.put(12, 0.0F).put(13, 0.0F).put(14, 0.0F);
      ((Buffer)MODELVIEW).rewind();
      GL11.glLoadMatrix(MODELVIEW);
      int color = module.color();
      skyShader.use();
      skyShader.uniform4f("uColorModulator", (color >> 16 & 0xFF) / 255.0F, (color >> 8 & 0xFF) / 255.0F, (color & 0xFF) / 255.0F, elapsed());
      skyShader.uniform3f("uParams", module.octaves(), module.preset(), module.animationSpeed());
      skyShader.uniform4f("uKnobs", module.scale(), module.intensity(), module.strikeInterval(), module.strikeChance());
      skyShader.uniform1f("uStrikeGlow", module.strikeGlow());
      skyShader.uniform4f("uFogColor", 0.0F, 0.0F, 0.0F, 0.0F);
      if (dome == -1) {
         buildDome();
      }

      GL11.glCallList(dome);
      Shader.unbind();
      GL11.glPopMatrix();
      GlStateManager.func_179089_o();
      GlStateManager.func_179132_a(true);
      GlStateManager.func_179127_m();
      GlStateManager.func_179141_d();
      GlStateManager.func_179098_w();
      GlStateManager.func_179145_e();
      GlStateManager.func_179117_G();
      syncTextureUnit();
   }

   private static void syncTextureUnit() {
      GlStateManager.func_179138_g(OpenGlHelper.field_77478_a);
      GlStateManager.func_179090_x();
      GlStateManager.func_179098_w();
      if (previousTexture > 0) {
         GlStateManager.func_179144_i(previousTexture);
      }
   }

   private static void buildDome() {
      dome = GLAllocation.func_74526_a(1);
      GL11.glNewList(dome, 4864);
      GL11.glBegin(4);

      for (int ring = 0; ring < 24; ring++) {
         float theta0 = (float)(Math.PI * ring / 24.0 - (Math.PI / 2));
         float theta1 = (float)(Math.PI * (ring + 1) / 24.0 - (Math.PI / 2));
         float y0 = (float)Math.sin(theta0);
         float r0 = (float)Math.cos(theta0);
         float y1 = (float)Math.sin(theta1);
         float r1 = (float)Math.cos(theta1);

         for (int segment = 0; segment < 48; segment++) {
            float phi0 = (float)((Math.PI * 2) * segment / 48.0);
            float phi1 = (float)((Math.PI * 2) * (segment + 1) / 48.0);
            float c0 = (float)Math.cos(phi0);
            float s0 = (float)Math.sin(phi0);
            float c1 = (float)Math.cos(phi1);
            float s1 = (float)Math.sin(phi1);
            vertex(r0 * c0, y0, r0 * s0);
            vertex(r1 * c0, y1, r1 * s0);
            vertex(r1 * c1, y1, r1 * s1);
            vertex(r0 * c0, y0, r0 * s0);
            vertex(r1 * c1, y1, r1 * s1);
            vertex(r0 * c1, y0, r0 * s1);
         }
      }

      GL11.glEnd();
      GL11.glEndList();
   }

   private static void vertex(float x, float y, float z) {
      GL11.glVertex3f(x * 16.0F, y * 16.0F, z * 16.0F);
   }

   private static void renderScaled(SkyboxModule module, Framebuffer target) {
      int previous = GL11.glGetInteger(36006);
      OpenGlHelper.func_153171_g(OpenGlHelper.field_153198_e, framebuffer);
      GlStateManager.func_179083_b(0, 0, width, height);
      drawDome(module);
      OpenGlHelper.func_153171_g(OpenGlHelper.field_153198_e, target.field_147616_f);
      GlStateManager.func_179083_b(0, 0, target.field_147621_c, target.field_147618_d);
      blitSky();
      OpenGlHelper.func_153171_g(OpenGlHelper.field_153198_e, previous);
      GlStateManager.func_179083_b(0, 0, target.field_147621_c, target.field_147618_d);
   }

   private static void blitSky() {
      if (blitShader == null) {
         blitShader = Shader.load("onyx_hand_blit", "onyx_post");
      }

      if (blitShader.valid()) {
         GlStateManager.func_179128_n(5889);
         GlStateManager.func_179094_E();
         GlStateManager.func_179096_D();
         GL11.glOrtho(0.0, 1.0, 0.0, 1.0, -1.0, 1.0);
         GlStateManager.func_179128_n(5888);
         GlStateManager.func_179094_E();
         GlStateManager.func_179096_D();
         GlStateManager.func_179118_c();
         GlStateManager.func_179097_i();
         GlStateManager.func_179140_f();
         GlStateManager.func_179106_n();
         GlStateManager.func_179132_a(false);
         GlStateManager.func_179098_w();
         GlStateManager.func_179147_l();
         GlStateManager.func_179120_a(770, 771, 1, 771);
         GlStateManager.func_179138_g(OpenGlHelper.field_77478_a);
         GlStateManager.func_179144_i(texture);
         blitShader.use();
         blitShader.uniform1i("Sampler0", 0);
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
         Shader.unbind();
         GlStateManager.func_179128_n(5889);
         GlStateManager.func_179121_F();
         GlStateManager.func_179128_n(5888);
         GlStateManager.func_179121_F();
         GlStateManager.func_179132_a(true);
         GlStateManager.func_179126_j();
         GlStateManager.func_179141_d();
         GlStateManager.func_179127_m();
         GlStateManager.func_179117_G();
         syncTextureUnit();
      }
   }

   private static boolean ensureTarget(Framebuffer target, float resolution) {
      int targetWidth = Math.max(1, Math.round(target.field_147621_c * resolution));
      int targetHeight = Math.max(1, Math.round(target.field_147618_d * resolution));
      if (framebuffer != -1 && width == targetWidth && height == targetHeight) {
         return true;
      }

      release();
      int previous = GL11.glGetInteger(36006);

      try {
         texture = TextureUtil.func_110996_a();
         GlStateManager.func_179144_i(texture);
         GL11.glTexImage2D(3553, 0, 32856, targetWidth, targetHeight, 0, 6408, 5121, (ByteBuffer)null);
         GL11.glTexParameteri(3553, 10241, 9729);
         GL11.glTexParameteri(3553, 10240, 9729);
         GL11.glTexParameteri(3553, 10242, 33071);
         GL11.glTexParameteri(3553, 10243, 33071);
         int handle = OpenGlHelper.func_153165_e();
         if (handle == -1) {
            release();
            return false;
         } else {
            OpenGlHelper.func_153171_g(OpenGlHelper.field_153198_e, handle);
            OpenGlHelper.func_153188_a(OpenGlHelper.field_153198_e, OpenGlHelper.field_153200_g, 3553, texture, 0);
            int status = OpenGlHelper.func_153167_i(OpenGlHelper.field_153198_e);
            if (status != OpenGlHelper.field_153202_i) {
               OpenGlHelper.func_153174_h(handle);
               release();
               return false;
            } else {
               framebuffer = handle;
               width = targetWidth;
               height = targetHeight;
               return true;
            }
         }
      } finally {
         OpenGlHelper.func_153171_g(OpenGlHelper.field_153198_e, previous);
      }
   }

   private static void release() {
      if (framebuffer != -1) {
         OpenGlHelper.func_153174_h(framebuffer);
         framebuffer = -1;
      }

      if (texture != -1) {
         TextureUtil.func_147942_a(texture);
         texture = -1;
      }

      width = 0;
      height = 0;
   }
}
