package xyz.daikirai.gui.onyx.render;

import java.nio.ByteBuffer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.texture.TextureUtil;
import net.minecraft.client.shader.Framebuffer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent.Phase;
import net.minecraftforge.fml.common.gameevent.TickEvent.RenderTickEvent;
import org.lwjgl.opengl.Display;
import org.lwjgl.opengl.GL11;
import xyz.daikirai.gui.onyx.material.Theme;
import xyz.daikirai.module.render.RainGlassModule;

public final class Blur {
   private static final float[] QUAD = new float[]{0.0F, 0.0F, 1.0F, 0.0F, 1.0F, 1.0F, 0.0F, 1.0F};
   static final int FRAMEBUFFER_BINDING = 36006;
   private static Shader shader;
   private static boolean available = true;
   private static boolean prepared;
   private static long preparedAt;
   public static final float MAX_RADIUS = 8.0F;
   private static float radius = 8.0F;
   private static boolean newFrame = true;
   private static Object ticker;
   private static final long FRAME_WINDOW_NANOS = 4000000L;
   private static int framebufferA = -1;
   private static int framebufferB = -1;
   private static int textureA = -1;
   private static int textureB = -1;
   private static int sharpTexture = -1;
   private static int sharpWidth;
   private static int sharpHeight;
   private static int width;
   private static int height;

   public static void radius(float value) {
      radius = Math.max(0.0F, Math.min(8.0F, value));
   }

   public static float radius() {
      return radius;
   }

   public static float samplingRadius() {
      return Theme.liquidGlass() ? radius * 0.5F : radius;
   }

   private Blur() {
   }

   public static void install() {
      if (ticker == null) {
         ticker = new Object() {
            @SubscribeEvent(priority = EventPriority.LOWEST)
            public void onRenderTick(RenderTickEvent event) {
               if (event.phase == Phase.END) {
                  Blur.newFrame = true;
               }
            }
         };
         MinecraftForge.EVENT_BUS.register(ticker);
      }
   }

   public static void request() {
      prepared = false;
      newFrame = true;
   }

   public static boolean ready() {
      return prepared && textureB != -1;
   }

   public static int texture() {
      return textureB;
   }

   static int sharpTexture() {
      return ready() ? sharpTexture : -1;
   }

   public static void prepare() {
      prepare(2, 2);
   }

   public static void prepare(int rounds) {
      prepare(rounds, 2);
   }

   public static void prepare(int rounds, int divisor) {
      if (!available || !OpenGlHelper.func_148822_b()) {
         prepared = false;
      } else if (Display.isVisible()) {
         long now = System.nanoTime();
         if (ticker != null) {
            if (!newFrame) {
               return;
            }

            newFrame = false;
         } else if (prepared && now - preparedAt < 4000000L) {
            return;
         }

         prepared = false;
         if (shader == null) {
            shader = Shader.load("box_blur");
         }

         if (!shader.valid()) {
            available = false;
         } else {
            try {
               Minecraft mc = Minecraft.func_71410_x();
               Framebuffer framebuffer = mc.func_147110_a();
               if (framebuffer == null || framebuffer.field_147617_g <= 0) {
                  return;
               }

               int screenWidth = framebuffer.field_147621_c;
               int screenHeight = framebuffer.field_147618_d;
               int scale = Math.max(1, divisor);
               int targetWidth = Math.max(1, screenWidth / scale);
               int targetHeight = Math.max(1, screenHeight / scale);
               int previousFramebuffer = GL11.glGetInteger(36006);

               try {
                  GlStateManager.func_179138_g(OpenGlHelper.field_77478_a);
                  ensureTargets(targetWidth, targetHeight);
                  RainGlassModule rain = Theme.frost() ? RainGlassModule.active() : null;
                  if (rain != null && framebuffer.field_147616_f > 0) {
                     captureSharp(framebuffer, screenWidth, screenHeight);
                     rain.updateFrame(now);
                  } else {
                     releaseSharp();
                  }

                  pass(framebuffer.field_147617_g, framebufferA, screenWidth, screenHeight, 1.0F, 0.0F);
                  int total = Math.max(1, rounds);

                  for (int round = 0; round < total; round++) {
                     pass(textureA, framebufferB, targetWidth, targetHeight, 0.0F, 1.0F);
                     pass(textureB, framebufferA, targetWidth, targetHeight, 1.0F, 0.0F);
                  }

                  pass(textureA, framebufferB, targetWidth, targetHeight, 0.0F, 1.0F);
               } finally {
                  Shader.unbind();
                  OpenGlHelper.func_153171_g(OpenGlHelper.field_153198_e, previousFramebuffer);
                  GlStateManager.func_179083_b(0, 0, mc.field_71443_c, mc.field_71440_d);
                  mc.field_71460_t.func_78478_c();
                  GlStateManager.func_179126_j();
                  GlStateManager.func_179141_d();
                  GlStateManager.func_179147_l();
                  GlStateManager.func_179120_a(770, 771, 1, 771);
                  GlStateManager.func_179118_c();
                  GlStateManager.func_179097_i();
                  GlStateManager.func_179103_j(7425);
                  GlStateManager.func_179090_x();
                  GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
                  GlStateManager.func_179117_G();
               }

               prepared = true;
               preparedAt = now;
            } catch (Throwable t) {
               available = false;
               dispose();
               System.err.println("[onyx] liquid glass backdrop unavailable: " + t);
            }
         }
      }
   }

   private static void ensureTargets(int targetWidth, int targetHeight) {
      if (framebufferA == -1 || width != targetWidth || height != targetHeight) {
         dispose();
         textureA = createTexture(targetWidth, targetHeight);
         textureB = createTexture(targetWidth, targetHeight);
         framebufferA = createFramebuffer(textureA);
         framebufferB = createFramebuffer(textureB);
         if (framebufferA != -1 && framebufferB != -1) {
            width = targetWidth;
            height = targetHeight;
         } else {
            throw new IllegalStateException("could not create blur render targets");
         }
      }
   }

   static int createTexture(int w, int h) {
      int texture = TextureUtil.func_110996_a();
      GlStateManager.func_179144_i(texture);
      GL11.glTexImage2D(3553, 0, 32856, w, h, 0, 6408, 5121, (ByteBuffer)null);
      GL11.glTexParameteri(3553, 10241, 9729);
      GL11.glTexParameteri(3553, 10240, 9729);
      GL11.glTexParameteri(3553, 10242, 33071);
      GL11.glTexParameteri(3553, 10243, 33071);
      return texture;
   }

   private static void captureSharp(Framebuffer source, int width, int height) {
      if (sharpTexture == -1 || sharpWidth != width || sharpHeight != height) {
         releaseSharp();
         sharpTexture = createTexture(width, height);
         sharpWidth = width;
         sharpHeight = height;
      }

      OpenGlHelper.func_153171_g(OpenGlHelper.field_153198_e, source.field_147616_f);
      GlStateManager.func_179144_i(sharpTexture);
      GL11.glCopyTexSubImage2D(3553, 0, 0, 0, 0, 0, width, height);
   }

   private static void releaseSharp() {
      if (sharpTexture != -1) {
         TextureUtil.func_147942_a(sharpTexture);
         sharpTexture = -1;
      }
   }

   static int createFramebuffer(int texture) {
      int framebuffer = OpenGlHelper.func_153165_e();
      if (framebuffer == -1) {
         return -1;
      } else {
         OpenGlHelper.func_153171_g(OpenGlHelper.field_153198_e, framebuffer);
         OpenGlHelper.func_153188_a(OpenGlHelper.field_153198_e, OpenGlHelper.field_153200_g, 3553, texture, 0);
         int status = OpenGlHelper.func_153167_i(OpenGlHelper.field_153198_e);
         OpenGlHelper.func_153171_g(OpenGlHelper.field_153198_e, 0);
         if (status != OpenGlHelper.field_153202_i) {
            OpenGlHelper.func_153174_h(framebuffer);
            return -1;
         } else {
            return framebuffer;
         }
      }
   }

   private static void pass(int sourceTexture, int targetFramebuffer, int sourceWidth, int sourceHeight, float dirX, float dirY) {
      OpenGlHelper.func_153171_g(OpenGlHelper.field_153198_e, targetFramebuffer);
      GlStateManager.func_179083_b(0, 0, width, height);
      GlStateManager.func_179128_n(5889);
      GlStateManager.func_179096_D();
      GL11.glOrtho(0.0, 1.0, 0.0, 1.0, -1.0, 1.0);
      GlStateManager.func_179128_n(5888);
      GlStateManager.func_179096_D();
      GlStateManager.func_179084_k();
      GlStateManager.func_179118_c();
      GlStateManager.func_179097_i();
      GlStateManager.func_179098_w();
      GlStateManager.func_179144_i(sourceTexture);
      shader.use();
      shader.uniform1i("Sampler0", 0);
      shader.uniform2f("uResolution", sourceWidth, sourceHeight);
      shader.uniform2f("uBlurDir", dirX, dirY);
      shader.uniform1f("uRadius", samplingRadius());
      GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
      GL11.glBegin(7);

      for (int i = 0; i < QUAD.length; i += 2) {
         GL11.glTexCoord2f(QUAD[i], QUAD[i + 1]);
         GL11.glVertex2f(QUAD[i], QUAD[i + 1]);
      }

      GL11.glEnd();
      Shader.unbind();
   }

   private static void dispose() {
      releaseSharp();
      if (framebufferA != -1) {
         OpenGlHelper.func_153174_h(framebufferA);
         framebufferA = -1;
      }

      if (framebufferB != -1) {
         OpenGlHelper.func_153174_h(framebufferB);
         framebufferB = -1;
      }

      if (textureA != -1) {
         TextureUtil.func_147942_a(textureA);
         textureA = -1;
      }

      if (textureB != -1) {
         TextureUtil.func_147942_a(textureB);
         textureB = -1;
      }
   }
}
