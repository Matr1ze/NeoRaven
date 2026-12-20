package xyz.daikirai.gui.onyx.render;

import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.shader.Framebuffer;
import org.lwjgl.opengl.GL11;
import xyz.daikirai.util.RenderUtils;

public final class MoonGlow {
   private static Shader jump;
   private static Shader edge;
   private static Shader down;
   private static Shader up;
   private final Framebuffer[] buffers = new Framebuffer[7];

   public void release() {
      for (int i = 0; i < this.buffers.length; i++) {
         if (this.buffers[i] != null) {
            this.buffers[i].func_147608_a();
         }

         this.buffers[i] = null;
      }
   }

   private Framebuffer bind(int index, int w, int h) {
      Framebuffer fb = this.buffers[index];
      if (fb == null || fb.field_147621_c != w || fb.field_147618_d != h) {
         if (fb != null) {
            fb.func_147608_a();
         }

         this.buffers[index] = fb = new Framebuffer(w, h, false);
         fb.func_147607_a(index < 2 ? 9728 : 9729);
         GlStateManager.func_179144_i(fb.field_147617_g);
         GL11.glTexParameteri(3553, 10242, 33071);
         GL11.glTexParameteri(3553, 10243, 33071);
         GlStateManager.func_179097_i();
      }

      fb.func_147610_a(true);
      return fb;
   }

   private static void draw(int texture) {
      GlStateManager.func_179144_i(texture);
      RenderUtils.quad(-1.0, -1.0, 2.0, 2.0);
   }

   private static void restore(int output, int w, int h) {
      OpenGlHelper.func_153171_g(OpenGlHelper.field_153198_e, output);
      GlStateManager.func_179083_b(0, 0, w, h);
      GlStateManager.func_179147_l();
   }

   public boolean render(int mask, int w, int h, int rgb, int radius, int passes, float offset, float exposure, boolean cut) {
      if (jump == null) {
         jump = Shader.load("moon_glow_jump", "onyx_jump_glass");
         edge = Shader.load("moon_glow_edge", "onyx_jump_glass");
         down = Shader.load("clickgui_transition_blur", "box_blur");
         up = Shader.load("moon_glow_up", "onyx_jump_glass");
      }

      if (jump.valid() && edge.valid() && down.valid() && up.valid()) {
         int output = GL11.glGetInteger(36006);
         int mode = GL11.glGetInteger(2976);
         boolean dither = GL11.glIsEnabled(3024);
         GlStateManager.func_179138_g(OpenGlHelper.field_77476_b);
         int lightmap = GL11.glGetInteger(32873);
         GlStateManager.func_179144_i(mask);
         GlStateManager.func_179138_g(OpenGlHelper.field_77478_a);
         GlStateManager.func_179128_n(5889);
         GlStateManager.func_179094_E();
         GlStateManager.func_179096_D();
         GlStateManager.func_179130_a(-1.0, 1.0, 1.0, -1.0, -1.0, 1.0);
         GlStateManager.func_179128_n(5888);
         GlStateManager.func_179094_E();
         GlStateManager.func_179096_D();

         try {
            GL11.glDisable(3024);
            GlStateManager.func_179084_k();
            jump.use();
            jump.uniform1i("source", 0);
            jump.uniform2f("pixel", 1.0F / w, 1.0F / h);
            int src = mask;
            int next = 0;

            for (int step = Integer.highestOneBit(radius); step > 0; step >>= 1) {
               Framebuffer dest = this.bind(next, w, h);
               jump.uniform1i("first", src == mask ? 1 : 0);
               jump.uniform1f("stride", step);
               draw(src);
               src = dest.field_147617_g;
               next ^= 1;
            }

            edge.use();
            edge.uniform1i("source", 0);
            edge.uniform1f("radius", radius);
            Framebuffer rim = this.bind(next, w, h);
            draw(src);
            down.use();
            down.uniform1i("Sampler0", 0);
            Framebuffer half = this.bind(2, w / 2, h / 2);
            down.uniform2f("uStep", offset * 0.5F / half.field_147621_c, offset * 0.5F / half.field_147618_d);
            draw(rim.field_147617_g);
            src = half.field_147617_g;
            up.use();
            up.uniform1i("source", 0);
            up.uniform1i("mask", 1);
            up.uniform1i("cut", 0);
            up.uniform1f("exposure", 1.0F);
            up.uniform3f("tint", (rgb >> 16 & 0xFF) / 255.0F, (rgb >> 8 & 0xFF) / 255.0F, (rgb & 0xFF) / 255.0F);

            for (int i = passes - 1; i > 0; i--) {
               Framebuffer dest = this.bind(2 + i, Math.max(1, w >> i), Math.max(1, h >> i));
               up.uniform2f("delta", 0.5F * offset / dest.field_147621_c, 0.5F * offset / dest.field_147618_d);
               draw(src);
               src = dest.field_147617_g;
            }

            restore(output, w, h);
            up.uniform2f("delta", 0.5F * offset / w, 0.5F * offset / h);
            up.uniform1f("exposure", exposure);
            up.uniform1i("cut", cut ? 1 : 0);
            draw(src);
            return true;
         } finally {
            Shader.unbind();
            restore(output, w, h);
            GlStateManager.func_179144_i(0);
            GlStateManager.func_179138_g(OpenGlHelper.field_77476_b);
            GlStateManager.func_179144_i(lightmap);
            GlStateManager.func_179138_g(OpenGlHelper.field_77478_a);
            if (dither) {
               GL11.glEnable(3024);
            }

            GlStateManager.func_179121_F();
            GlStateManager.func_179128_n(5889);
            GlStateManager.func_179121_F();
            GlStateManager.func_179128_n(mode);
         }
      } else {
         return false;
      }
   }
}
