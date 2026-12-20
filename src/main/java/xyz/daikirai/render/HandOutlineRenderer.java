package xyz.daikirai.render;

import java.nio.ByteBuffer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.ItemRenderer;
import net.minecraft.client.renderer.OpenGlHelper;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL14;
import xyz.daikirai.gui.onyx.render.Shader;
import xyz.daikirai.module.render.HandOutlineModule;

public final class HandOutlineRenderer {
   private static boolean capturing;
   private final HandOutlineRenderer.Target[] targets = new HandOutlineRenderer.Target[8];
   private Shader mask;
   private Shader expand;
   private Shader smooth;
   private Shader aurora;
   private Shader blit;
   private Shader trail;
   private boolean failed;
   private boolean trailPrimed;
   private int trailIndex;
   private long started;
   private long retryAt;

   public static boolean capturing() {
      return capturing;
   }

   public void reset() {
      this.failed = false;
      this.retryAt = 0L;
      this.started = System.nanoTime();
      this.trailPrimed = false;
   }

   public void dispose() {
      if (this.targets[0] != null) {
         int framebuffer = GL11.glGetInteger(36006);
         int active = GL11.glGetInteger(34016);
         GlStateManager.func_179138_g(OpenGlHelper.field_77478_a);
         int texture = GL11.glGetInteger(32873);

         for (int i = 0; i < this.targets.length; i++) {
            if (this.targets[i] != null) {
               this.targets[i].delete();
            }

            this.targets[i] = null;
         }

         GlStateManager.func_179144_i(texture);
         GlStateManager.func_179138_g(active);
         OpenGlHelper.func_153171_g(OpenGlHelper.field_153198_e, framebuffer);
      }
   }

   public void render(ItemRenderer itemRenderer, float partial, HandOutlineModule module) {
      Minecraft mc = Minecraft.func_71410_x();
      if (!capturing
         && (!this.failed || System.nanoTime() >= this.retryAt)
         && OpenGlHelper.field_148824_g
         && OpenGlHelper.field_148823_f
         && mc.field_71443_c > 0
         && mc.field_71440_d > 0) {
         this.failed = false;

         try (HandState state = new HandState()) {
            if (this.mask == null || !this.mask.valid()) {
               this.mask = Shader.load("onyx_hand_mask");
            }

            if (this.expand == null || !this.expand.valid()) {
               this.expand = Shader.load("onyx_hand_expand", "onyx_post");
            }

            if (this.smooth == null || !this.smooth.valid()) {
               this.smooth = Shader.load("onyx_hand_smooth", "onyx_post");
            }

            if (this.aurora == null || !this.aurora.valid()) {
               this.aurora = Shader.load("onyx_hand_aurora", "onyx_post");
            }

            if (this.blit == null || !this.blit.valid()) {
               this.blit = Shader.load("onyx_hand_blit", "onyx_post");
            }

            if (this.trail == null || !this.trail.valid()) {
               this.trail = Shader.load("onyx_hand_trail", "onyx_post");
            }

            if (this.mask.valid() && this.expand.valid() && this.smooth.valid() && this.aurora.valid() && this.blit.valid() && this.trail.valid()) {
               int width = Math.max(1, Math.round(mc.field_71443_c * 0.5F));
               int height = Math.max(1, Math.round(mc.field_71440_d * 0.5F));

               for (int i = 0; i < this.targets.length; i++) {
                  HandOutlineRenderer.Target target = this.targets[i];
                  if (target == null) {
                     this.targets[i] = new HandOutlineRenderer.Target(width, height, i == 0);
                     this.trailPrimed = false;
                  } else if (target.framebufferWidth != width || target.framebufferHeight != height) {
                     target.delete();
                     this.targets[i] = null;
                     this.targets[i] = new HandOutlineRenderer.Target(width, height, i == 0);
                     this.trailPrimed = false;
                  }
               }

               GL11.glDisable(3089);
               GL11.glDisable(2960);
               GL11.glColorMask(true, true, true, true);
               GL11.glDisable(3058);
               GlStateManager.func_179143_c(515);
               GL11.glDepthFunc(515);
               GlStateManager.func_179092_a(516, 0.1F);
               bind(this.targets[0], width, height);
               GL11.glClearColor(0.0F, 0.0F, 0.0F, 0.0F);
               GL11.glClearDepth(1.0);
               GL11.glDepthMask(true);
               GL11.glClear(16640);
               this.mask.use();
               this.mask.uniform1i("Sampler0", 0);
               this.mask.uniform4f("uColor", 1.0F, 1.0F, 1.0F, 1.0F);
               GlStateManager.func_179084_k();
               GlStateManager.func_179126_j();
               GlStateManager.func_179132_a(true);
               GlStateManager.func_179128_n(5888);
               GlStateManager.func_179094_E();
               capturing = true;

               try {
                  itemRenderer.func_78440_a(partial);
               } finally {
                  capturing = false;
                  GlStateManager.func_179121_F();
               }

               this.postprocess(state.framebuffer, state.viewport, width, height, module);
            } else {
               this.failed = true;
               this.retryAt = System.nanoTime() + 5000000000L;
            }
         } catch (Throwable error) {
            this.failed = true;
            this.retryAt = System.nanoTime() + 5000000000L;
            this.dispose();
            System.err.println("[onyx] hand outline disabled after render failure: " + error);
         }
      }
   }

   private void postprocess(int scene, int[] viewport, int width, int height, HandOutlineModule m) {
      GL11.glPushAttrib(1048575);
      GL11.glMatrixMode(5889);
      GL11.glPushMatrix();
      GL11.glLoadIdentity();
      GL11.glOrtho(0.0, 1.0, 0.0, 1.0, -1.0, 1.0);
      GL11.glMatrixMode(5888);
      GL11.glPushMatrix();
      GL11.glLoadIdentity();

      try {
         OpenGlHelper.func_77473_a(OpenGlHelper.field_77478_a);
         GL11.glEnable(3553);
         GL11.glDisable(2929);
         GL11.glDepthMask(false);
         GL11.glDisable(3008);
         GL11.glDisable(2896);
         GL11.glDisable(2912);
         GL11.glDisable(2884);
         GL11.glDisable(3089);
         GL11.glDisable(3042);
         GL11.glDisable(2960);
         GL11.glDisable(32925);
         GL11.glDisable(3058);
         GL14.glBlendEquation(32774);
         GL11.glColorMask(true, true, true, true);
         float ratio = (float)width / Minecraft.func_71410_x().field_71443_c;

         for (int axis = 0; axis < 2; axis++) {
            bind(this.targets[axis + 1], width, height);
            this.expand.use();
            this.expand.uniform1i("Sampler0", 0);
            this.expand.uniform2f("uSourceSize", width, height);
            this.expand.uniform2f("uDirection", axis == 0 ? 1.0F : 0.0F, axis == 0 ? 0.0F : 1.0F);
            this.expand.uniform1f("uPadding", (float)m.padding.getInput() * ratio);
            draw(this.targets[axis].framebufferTexture);
         }

         for (int axis = 0; axis < 2; axis++) {
            bind(this.targets[axis + 3], width, height);
            this.smooth.use();
            this.smooth.uniform1i("Sampler0", 0);
            this.smooth.uniform2f("uSourceSize", width, height);
            this.smooth.uniform2f("uDirection", axis == 0 ? 1.0F : 0.0F, axis == 0 ? 0.0F : 1.0F);
            this.smooth.uniform1f("uRadius", (float)m.smoothing.getInput() * ratio);
            draw(this.targets[axis + 2].framebufferTexture);
         }

         bind(this.targets[5], width, height);
         this.aurora.use();
         this.aurora.uniform1i("Sampler0", 0);
         this.aurora.uniform2f("uMaskSize", width, height);
         this.aurora.uniform2f("uOutSize", viewport[2], viewport[3]);
         color(this.aurora, "uColorPrimary", m.primary.color(), (float)m.alpha.getInput() / 100.0F);
         color(this.aurora, "uColorSecondary", m.secondary.color(), (float)m.fill.getInput() / 100.0F);
         this.aurora
            .uniform4f(
               "uMotion",
               (float)((System.nanoTime() - this.started) / 1.0E9 % 3600.0),
               (float)m.speed.getInput(),
               2.0F,
               Math.min(8.0F, (float)m.outline.getInput() * ratio)
            );
         this.aurora.uniform4f("uOptions", (float)m.glow.getInput() / 100.0F, m.outlineOnly.isToggled() ? 1.0F : 0.0F, 0.0F, 0.0F);
         draw(this.targets[4].framebufferTexture);
         int source = this.targets[5].framebufferTexture;
         boolean trail = m.trail.isToggled();
         if (trail) {
            source = this.accumulate(width, height, m);
         } else {
            this.trailPrimed = false;
         }

         OpenGlHelper.func_153171_g(OpenGlHelper.field_153198_e, scene);
         GL11.glViewport(viewport[0], viewport[1], viewport[2], viewport[3]);
         GL11.glEnable(3042);
         if (trail) {
            OpenGlHelper.func_148821_a(1, 771, 0, 1);
         } else {
            OpenGlHelper.func_148821_a(770, 771, 0, 1);
         }

         this.blit.use();
         this.blit.uniform1i("Sampler0", 0);
         draw(source);
      } finally {
         GL11.glMatrixMode(5888);
         GL11.glPopMatrix();
         GL11.glMatrixMode(5889);
         GL11.glPopMatrix();
         OpenGlHelper.func_153171_g(OpenGlHelper.field_153198_e, this.targets[0].framebufferObject);
         GL11.glPopAttrib();
      }
   }

   private int accumulate(int width, int height, HandOutlineModule m) {
      int front = 6 + this.trailIndex;
      int back = 6 + (this.trailIndex ^ 1);
      OpenGlHelper.func_153171_g(OpenGlHelper.field_153198_e, this.targets[front].framebufferObject);
      GL11.glViewport(0, 0, width, height);
      GL11.glClearColor(0.0F, 0.0F, 0.0F, 0.0F);
      GL11.glClear(16384);
      GL11.glEnable(3042);
      GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
      OpenGlHelper.func_148821_a(1, 1, 1, 1);
      this.trail.use();
      this.trail.uniform1i("Sampler0", 0);
      float fade = (float)(m.trailFade.getInput() / 100.0);
      if (this.trailPrimed) {
         this.trail.uniform4f("uTint", fade, fade, fade, fade);
         this.trail.uniform1f("uPremultiply", 0.0F);
         draw(this.targets[back].framebufferTexture);
      } else {
         this.trailPrimed = true;
      }

      float gain = Math.max(0.0F, (1.0F - fade) * (float)(m.trailIntensity.getInput() / 100.0));
      this.trail.uniform4f("uTint", 1.0F, 1.0F, 1.0F, gain);
      this.trail.uniform1f("uPremultiply", 1.0F);
      draw(this.targets[5].framebufferTexture);
      GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
      this.trailIndex ^= 1;
      return this.targets[front].framebufferTexture;
   }

   private static void color(Shader shader, String uniform, int rgb, float alpha) {
      shader.uniform4f(uniform, (rgb >> 16 & 0xFF) / 255.0F, (rgb >> 8 & 0xFF) / 255.0F, (rgb & 0xFF) / 255.0F, alpha);
   }

   private static void bind(HandOutlineRenderer.Target target, int width, int height) {
      OpenGlHelper.func_153171_g(OpenGlHelper.field_153198_e, target.framebufferObject);
      GL11.glViewport(0, 0, width, height);
   }

   private static void draw(int texture) {
      GL11.glBindTexture(3553, texture);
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

   private static final class Target {
      final int framebufferWidth;
      final int framebufferHeight;
      int framebufferObject = -1;
      int framebufferTexture = -1;
      int depthBuffer = -1;

      Target(int width, int height, boolean depth) {
         this.framebufferWidth = width;
         this.framebufferHeight = height;

         try {
            this.framebufferObject = OpenGlHelper.func_153165_e();
            this.framebufferTexture = GlStateManager.func_179146_y();
            GlStateManager.func_179144_i(this.framebufferTexture);
            GL11.glTexParameteri(3553, 10241, 9729);
            GL11.glTexParameteri(3553, 10240, 9729);
            GL11.glTexParameteri(3553, 10242, 33071);
            GL11.glTexParameteri(3553, 10243, 33071);
            GL11.glTexImage2D(3553, 0, 32856, width, height, 0, 6408, 5121, (ByteBuffer)null);
            OpenGlHelper.func_153171_g(OpenGlHelper.field_153198_e, this.framebufferObject);
            OpenGlHelper.func_153188_a(OpenGlHelper.field_153198_e, OpenGlHelper.field_153200_g, 3553, this.framebufferTexture, 0);
            if (depth) {
               this.depthBuffer = OpenGlHelper.func_153185_f();
               OpenGlHelper.func_153176_h(OpenGlHelper.field_153199_f, this.depthBuffer);
               OpenGlHelper.func_153186_a(OpenGlHelper.field_153199_f, 33190, width, height);
               OpenGlHelper.func_153190_b(OpenGlHelper.field_153198_e, OpenGlHelper.field_153201_h, OpenGlHelper.field_153199_f, this.depthBuffer);
            }

            int status = OpenGlHelper.func_153167_i(OpenGlHelper.field_153198_e);
            if (status != OpenGlHelper.field_153202_i) {
               throw new IllegalStateException("Hand Outline framebuffer status 0x" + Integer.toHexString(status));
            }
         } catch (Throwable error) {
            this.delete();
            throw error;
         }
      }

      void delete() {
         if (this.depthBuffer >= 0) {
            OpenGlHelper.func_153184_g(this.depthBuffer);
         }

         if (this.framebufferObject >= 0) {
            OpenGlHelper.func_153174_h(this.framebufferObject);
         }

         if (this.framebufferTexture >= 0) {
            GlStateManager.func_179150_h(this.framebufferTexture);
         }

         this.depthBuffer = this.framebufferObject = this.framebufferTexture = -1;
      }
   }
}
