package xyz.daikirai.gui.onyx.menu;

import java.nio.Buffer;
import java.nio.IntBuffer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.shader.Framebuffer;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import xyz.daikirai.gui.onyx.LoadingOverlay;
import xyz.daikirai.gui.onyx.render.UI;

final class ServerCardFrame {
   private static final int FRAMEBUFFER_BINDING = 36006;
   private static final IntBuffer VIEWPORT = BufferUtils.createIntBuffer(16);
   private Framebuffer loading;
   private int snapshot;
   private int sourceWidth;
   private int sourceHeight;

   void renderConnection(Minecraft mc, int width, int height, String title, String address) {
      if (OpenGlHelper.func_148822_b()) {
         int previous = GL11.glGetInteger(36006);
         ((Buffer)VIEWPORT).clear();
         GL11.glGetInteger(2978, VIEWPORT);

         try {
            if (this.loading == null) {
               this.loading = new Framebuffer(mc.field_71443_c, mc.field_71440_d, false);
            } else if (this.loading.field_147621_c != mc.field_71443_c || this.loading.field_147618_d != mc.field_71440_d) {
               this.loading.func_147613_a(mc.field_71443_c, mc.field_71440_d);
            }

            this.loading.func_147610_a(true);
            this.sourceWidth = width;
            this.sourceHeight = height;
            LoadingOverlay.renderConnecting(width, height, title, address, -1, -1);
         } finally {
            OpenGlHelper.func_153171_g(OpenGlHelper.field_153198_e, previous);
            GlStateManager.func_179083_b(VIEWPORT.get(0), VIEWPORT.get(1), VIEWPORT.get(2), VIEWPORT.get(3));
         }
      }
   }

   void capturePrevious(Minecraft mc) {
      if (mc.func_152345_ab() && mc.field_71443_c > 0 && mc.field_71440_d > 0) {
         ScaledResolution resolution = new ScaledResolution(mc);
         this.sourceWidth = resolution.func_78326_a();
         this.sourceHeight = resolution.func_78328_b();
         boolean useFramebuffer = OpenGlHelper.func_148822_b();
         int previousFramebuffer = useFramebuffer ? GL11.glGetInteger(36006) : 0;
         int previousUnit = GL11.glGetInteger(34016);
         GlStateManager.func_179138_g(OpenGlHelper.field_77478_a);
         int previousTexture = GL11.glGetInteger(32873);
         if (useFramebuffer) {
            mc.func_147110_a().func_147610_a(false);
         }

         int previousReadBuffer = GL11.glGetInteger(3074);

         try {
            GL11.glReadBuffer(useFramebuffer ? OpenGlHelper.field_153200_g : 1028);
            this.snapshot = GL11.glGenTextures();
            GlStateManager.func_179144_i(this.snapshot);
            GL11.glCopyTexImage2D(3553, 0, 32849, 0, 0, mc.field_71443_c, mc.field_71440_d, 0);
            if (GL11.glGetTexLevelParameteri(3553, 0, 4096) == 0) {
               GlStateManager.func_179150_h(this.snapshot);
               this.snapshot = 0;
            }
         } finally {
            GlStateManager.func_179144_i(previousTexture);
            GlStateManager.func_179138_g(previousUnit);
            GL11.glReadBuffer(previousReadBuffer);
            if (useFramebuffer) {
               OpenGlHelper.func_153171_g(OpenGlHelper.field_153198_e, previousFramebuffer);
            }
         }
      }
   }

   boolean draw(UI ui, float x, float y, float width, float height, float radius) {
      int texture = this.snapshot;
      if (texture == 0 && this.loading != null && OpenGlHelper.func_148822_b()) {
         texture = this.loading.field_147617_g;
      }

      if (texture <= 0) {
         return false;
      }

      float scale = Math.min(width / this.sourceWidth, height / this.sourceHeight);
      float side = Math.max(0.0F, (width / (this.sourceWidth * scale) - 1.0F) / 2.0F);
      float vertical = Math.max(0.0F, (height / (this.sourceHeight * scale) - 1.0F) / 2.0F);
      ui.imageRounded(texture, x, y, width, height, radius, -side, 1.0F + vertical, 1.0F + side, -vertical, -1);
      return true;
   }

   void release() {
      if (this.loading != null) {
         if (OpenGlHelper.func_148822_b()) {
            int previous = GL11.glGetInteger(36006);
            int released = this.loading.field_147616_f;
            this.loading.func_147608_a();
            if (previous != released) {
               OpenGlHelper.func_153171_g(OpenGlHelper.field_153198_e, previous);
            }
         } else {
            GlStateManager.func_179150_h(this.loading.field_147617_g);
            OpenGlHelper.func_153174_h(this.loading.field_147616_f);
         }

         this.loading = null;
      }

      if (this.snapshot != 0) {
         GlStateManager.func_179150_h(this.snapshot);
         this.snapshot = 0;
      }
   }
}
