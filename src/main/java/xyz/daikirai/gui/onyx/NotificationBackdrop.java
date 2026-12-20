package xyz.daikirai.gui.onyx;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.shader.Framebuffer;
import org.lwjgl.opengl.Display;
import org.lwjgl.opengl.GL11;
import xyz.daikirai.gui.onyx.render.Blur;
import xyz.daikirai.gui.onyx.render.Shader;
import xyz.daikirai.gui.onyx.render.UI;

final class NotificationBackdrop {
   private static Shader blur;
   private Framebuffer background;
   private Framebuffer horizontal;
   private Framebuffer blurred;
   private boolean ready;
   private int updates;

   static void warmup() {
      if (blur == null) {
         blur = Shader.load("box_blur");
      }
   }

   boolean ready() {
      return this.ready;
   }

   boolean resize() {
      if (!Display.isVisible()) {
         return false;
      }

      Minecraft mc = Minecraft.func_71410_x();
      if (this.background != null && this.background.field_147621_c == mc.field_71443_c && this.background.field_147618_d == mc.field_71440_d) {
         return false;
      }

      this.dispose();
      warmup();
      if (!OpenGlHelper.func_148822_b()) {
         return true;
      }

      this.background = this.target(mc.field_71443_c, mc.field_71440_d);
      this.horizontal = this.target(Math.max(1, mc.field_71443_c / 2), Math.max(1, mc.field_71440_d / 2));
      this.blurred = this.target(this.horizontal.field_147621_c, this.horizontal.field_147618_d);
      mc.func_147110_a().func_147610_a(true);
      return true;
   }

   private Framebuffer target(int width, int height) {
      Framebuffer result = new Framebuffer(width, height, false);
      result.func_147607_a(9729);
      GlStateManager.func_179144_i(result.field_147617_g);
      GL11.glTexParameteri(3553, 10242, 33071);
      GL11.glTexParameteri(3553, 10243, 33071);
      GlStateManager.func_179144_i(0);
      return result;
   }

   void capture(Runnable draw) {
      if (this.background != null && Display.isVisible()) {
         Minecraft mc = Minecraft.func_71410_x();

         try {
            this.background.func_147610_a(true);
            mc.field_71460_t.func_78478_c();
            draw.run();
            if (blur.valid()) {
               this.pass(this.background, this.horizontal, 1.0F, 0.0F);
               this.pass(this.horizontal, this.blurred, 0.0F, 1.0F);

               for (int round = 0; round < 2; round++) {
                  this.pass(this.blurred, this.horizontal, 1.0F, 0.0F);
                  this.pass(this.horizontal, this.blurred, 0.0F, 1.0F);
               }
            }

            this.updates++;
            this.ready = true;
         } finally {
            mc.func_147110_a().func_147610_a(true);
            mc.field_71460_t.func_78478_c();
            GlStateManager.func_179131_c(1.0F, 1.0F, 1.0F, 1.0F);
         }
      }
   }

   private void pass(Framebuffer source, Framebuffer target, float dx, float dy) {
      target.func_147610_a(true);
      GlStateManager.func_179128_n(5889);
      GlStateManager.func_179096_D();
      GL11.glOrtho(0.0, 1.0, 0.0, 1.0, -1.0, 1.0);
      GlStateManager.func_179128_n(5888);
      GlStateManager.func_179096_D();
      GlStateManager.func_179084_k();
      GlStateManager.func_179118_c();
      GlStateManager.func_179097_i();
      boolean culling = GL11.glIsEnabled(2884);
      GlStateManager.func_179129_p();
      GlStateManager.func_179138_g(OpenGlHelper.field_77478_a);
      GlStateManager.func_179098_w();
      GlStateManager.func_179144_i(source.field_147617_g);
      blur.use();
      blur.uniform1i("Sampler0", 0);
      blur.uniform2f("uResolution", source.field_147621_c, source.field_147618_d);
      blur.uniform2f("uBlurDir", dx, dy);
      blur.uniform1f("uRadius", Blur.samplingRadius());
      GlStateManager.func_179131_c(1.0F, 1.0F, 1.0F, 1.0F);
      quad(0.0F, 0.0F, 1.0F, 1.0F, false);
      Shader.unbind();
      if (culling) {
         GlStateManager.func_179089_o();
      }
   }

   void draw(UI ui, float width, float height, int tint, float offset) {
      if (this.ready) {
         GlStateManager.func_179138_g(OpenGlHelper.field_77478_a);
         GlStateManager.func_179098_w();
         GlStateManager.func_179144_i(this.background.field_147617_g);
         GlStateManager.func_179131_c(1.0F, 1.0F, 1.0F, 1.0F);
         GlStateManager.func_179084_k();
         quad(0.0F, 0.0F, width, height, true);
         GlStateManager.func_179147_l();
         GlStateManager.func_179120_a(770, 771, 1, 771);
         GlStateManager.func_179090_x();
         this.glass(ui, 0.0F, 0.0F, width, height, 0.0F, tint, offset);
      }
   }

   boolean glass(UI ui, float x, float y, float width, float height, float radius, int tint, float offset) {
      return this.ready && blur.valid() && ui.glass(x, y, width, height, radius, this.blurred.field_147617_g, offset, tint, 0.55F);
   }

   boolean dispersion(UI ui, float x, float y, float width, float height, float radius, int tint, float offset) {
      return this.ready && blur.valid() && ui.hudDispersion(x, y, width, height, radius, tint, this.blurred.field_147617_g, offset);
   }

   private static void quad(float x, float y, float w, float h, boolean flip) {
      GL11.glBegin(7);
      GL11.glTexCoord2f(0.0F, flip ? 1.0F : 0.0F);
      GL11.glVertex2f(x, y);
      GL11.glTexCoord2f(0.0F, flip ? 0.0F : 1.0F);
      GL11.glVertex2f(x, y + h);
      GL11.glTexCoord2f(1.0F, flip ? 0.0F : 1.0F);
      GL11.glVertex2f(x + w, y + h);
      GL11.glTexCoord2f(1.0F, flip ? 1.0F : 0.0F);
      GL11.glVertex2f(x + w, y);
      GL11.glEnd();
   }

   void dispose() {
      if (this.background != null) {
         this.background.func_147608_a();
      }

      if (this.horizontal != null) {
         this.horizontal.func_147608_a();
      }

      if (this.blurred != null) {
         this.blurred.func_147608_a();
      }

      this.background = this.horizontal = this.blurred = null;
      this.ready = false;
   }
}
