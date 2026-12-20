package xyz.daikirai.gui.onyx.render;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.texture.TextureUtil;
import net.minecraft.client.shader.Framebuffer;
import net.minecraftforge.client.event.RenderGameOverlayEvent.ElementType;
import net.minecraftforge.client.event.RenderGameOverlayEvent.Pre;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent.Phase;
import net.minecraftforge.fml.common.gameevent.TickEvent.RenderTickEvent;
import org.lwjgl.opengl.Display;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL14;
import xyz.daikirai.gui.onyx.material.Theme;

public final class HudBlur {
   private static final int DOWN = 0;
   private static final int UP = 1;
   private static final int COPY = 2;
   private static final int HIGHLIGHTS = 3;
   private final HudBlur.Target[] levels = new HudBlur.Target[]{
      new HudBlur.Target(), new HudBlur.Target(), new HudBlur.Target(), new HudBlur.Target(), new HudBlur.Target(), new HudBlur.Target()
   };
   private final HudBlur.Target highlights = new HudBlur.Target();
   private final HudBlur.Target bloomScratch = new HudBlur.Target();
   private Shader shader;
   private boolean failed;
   private static int texture;
   private static int bloom;
   private static boolean layered;

   static int bloomTexture() {
      return bloom;
   }

   public static boolean layered() {
      return layered && Theme.hudBlurBloom() && texture > 0;
   }

   public static int texture() {
      return !Theme.softHudBlur() && !Theme.hudBlurBloom() ? 0 : texture;
   }

   @SubscribeEvent
   public void beginFrame(RenderTickEvent event) {
      if (event.phase == Phase.START) {
         bloom = 0;
         texture = 0;
         layered = false;
         if (!Theme.hudBlurBloom() && !Theme.softHudBlur()) {
            for (HudBlur.Target level : this.levels) {
               level.release();
            }
         } else {
            if (!Theme.hudBlurBloom() || Theme.hudBlurStrength() >= 0.2F) {
               this.levels[0].release();
            }

            if (!Theme.hudBlurBloom()) {
               this.levels[4].release();
               this.levels[5].release();
            }
         }

         if ((!Theme.hudBlurBloom() || Theme.hudBloomStrength() == 0.0F) && this.highlights.texture > 0) {
            this.highlights.release();
            this.bloomScratch.release();
         }
      }
   }

   @SubscribeEvent(priority = EventPriority.HIGHEST)
   public void capture(Pre event) {
      if (event.type == ElementType.ALL
         && texture() <= 0
         && !this.failed
         && (Theme.softHudBlur() || Theme.hudBlurBloom())
         && OpenGlHelper.func_148822_b()
         && Display.isVisible()) {
         Framebuffer scene = Minecraft.func_71410_x().func_147110_a();
         if (scene != null && scene.field_147617_g > 0) {
            if (this.shader == null) {
               this.shader = Shader.load("onyx_hud_blur", "onyx_hud_blur");
            }

            if (this.shader.valid()) {
               int framebuffer = GL11.glGetInteger(36006);
               int program = GL11.glGetInteger(35725);
               int unit = GL11.glGetInteger(34016);
               GlStateManager.func_179138_g(OpenGlHelper.field_77478_a);
               int binding = GL11.glGetInteger(32873);
               GL11.glPushAttrib(26624);

               try {
                  GL11.glDisable(3042);
                  GL11.glDisable(3008);
                  GL11.glDisable(2929);
                  GL11.glDisable(3089);
                  GL11.glDisable(2884);
                  GL11.glColorMask(true, true, true, true);
                  this.shader.use();
                  this.shader.uniform1i("Sampler0", 0);
                  layered = Theme.hudBlurBloom();
                  if (layered && Theme.hudBloomStrength() > 0.0F) {
                     this.highlights.resize(scene.field_147621_c / 4, scene.field_147618_d / 4);
                     this.bloomScratch.resize(scene.field_147621_c / 8, scene.field_147618_d / 8);
                     this.pass(scene.field_147617_g, scene.field_147622_a, scene.field_147620_b, this.highlights, 3);
                     this.pass(this.highlights, this.bloomScratch, 0);
                     this.pass(this.bloomScratch, this.highlights, 1);
                     bloom = this.highlights.texture;
                  }

                  float amount = layered ? Theme.hudBlurStrength() * (this.levels.length - 1) : 3.0F;
                  texture = this.pyramid(scene, amount);
               } catch (RuntimeException e) {
                  this.failed = true;
                  bloom = 0;
                  texture = 0;

                  for (HudBlur.Target level : this.levels) {
                     level.release();
                  }

                  this.highlights.release();
                  this.bloomScratch.release();
                  System.err.println("[onyx] HUD blur unavailable: " + e);
               } finally {
                  OpenGlHelper.func_153171_g(OpenGlHelper.field_153198_e, framebuffer);
                  GL11.glPopAttrib();
                  OpenGlHelper.func_153161_d(program);
                  GlStateManager.func_179144_i(binding);
                  GL11.glBindTexture(3553, binding);
                  GlStateManager.func_179138_g(unit);
               }
            }
         }
      }
   }

   private int pyramid(Framebuffer scene, float amount) {
      int deepest = (int)Math.ceil(amount);
      int output = amount < 1.0F ? 0 : 1;

      for (int i = output; i <= deepest; i++) {
         this.levels[i].resize(scene.field_147621_c >> i, scene.field_147618_d >> i);
         if (i <= 1) {
            this.pass(scene.field_147617_g, scene.field_147622_a, scene.field_147620_b, this.levels[i], i == 0 ? 2 : 0);
         } else {
            this.pass(this.levels[i - 1], this.levels[i], 0);
         }
      }

      float fraction = amount - (int)amount;

      for (int i = deepest; i > output; i--) {
         if (i == deepest && fraction > 0.0F) {
            GL11.glEnable(3042);
            GL14.glBlendColor(0.0F, 0.0F, 0.0F, fraction);
            GL11.glBlendFunc(32771, 32772);
         }

         this.pass(this.levels[i], this.levels[i - 1], i == 1 ? 2 : 1);
         GL11.glDisable(3042);
      }

      return this.levels[output].texture;
   }

   private void pass(HudBlur.Target source, HudBlur.Target target, int filter) {
      this.pass(source.texture, source.width, source.height, target, filter);
   }

   private void pass(int source, int width, int height, HudBlur.Target target, int filter) {
      OpenGlHelper.func_153171_g(OpenGlHelper.field_153198_e, target.framebuffer);
      GL11.glViewport(0, 0, target.width, target.height);
      GL11.glBindTexture(3553, source);
      this.shader.uniform2f("uTexel", 1.0F / width, 1.0F / height);
      this.shader.uniform1i("uFilter", filter);
      GL11.glBegin(7);
      GL11.glVertex2f(-1.0F, -1.0F);
      GL11.glVertex2f(1.0F, -1.0F);
      GL11.glVertex2f(1.0F, 1.0F);
      GL11.glVertex2f(-1.0F, 1.0F);
      GL11.glEnd();
   }

   private static final class Target {
      private int framebuffer;
      private int texture;
      private int width;
      private int height;

      private Target() {
      }

      private void resize(int w, int h) {
         w = Math.max(1, w);
         h = Math.max(1, h);
         if (this.texture <= 0 || w != this.width || h != this.height) {
            this.release();
            this.width = w;
            this.height = h;
            this.texture = Blur.createTexture(w, h);
            this.framebuffer = Blur.createFramebuffer(this.texture);
            if (this.framebuffer <= 0) {
               throw new IllegalStateException("could not create HUD blur target");
            }
         }
      }

      private void release() {
         if (this.framebuffer > 0) {
            OpenGlHelper.func_153174_h(this.framebuffer);
         }

         if (this.texture > 0) {
            TextureUtil.func_147942_a(this.texture);
         }

         this.framebuffer = this.texture = 0;
      }
   }
}
