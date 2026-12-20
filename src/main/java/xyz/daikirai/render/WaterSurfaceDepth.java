package xyz.daikirai.render;

import java.nio.ByteBuffer;
import java.util.Arrays;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.entity.RenderManager;
import org.lwjgl.opengl.GL11;

final class WaterSurfaceDepth {
   private int framebuffer;
   private boolean unavailable;
   private int[] spans = new int[0];
   private int size;

   void update(ByteBuffer columns, int side, int minX, int minZ) {
      this.size = 0;

      for (int z = 0; z < side; z++) {
         for (int x = 0; x < side; x++) {
            int index = 2 * (z * side + x);
            if ((columns.get(index + 1) & 255) == 128) {
               int start = x;

               int y;
               for (y = columns.get(index) & 255; x + 1 < side && (columns.get(index + 3) & 255) == 128 && (columns.get(index + 2) & 255) == y; index += 2) {
                  x++;
               }

               if (this.size == this.spans.length) {
                  this.spans = Arrays.copyOf(this.spans, this.size * 2 + 256);
               }

               this.spans[this.size++] = minX + start;
               this.spans[this.size++] = minX + x + 1;
               this.spans[this.size++] = y;
               this.spans[this.size++] = minZ + z;
            }
         }
      }
   }

   void draw(int depth, RenderManager origin) {
      if (this.size != 0 && !this.unavailable) {
         if (this.framebuffer == 0) {
            this.framebuffer = OpenGlHelper.func_153165_e();
            OpenGlHelper.func_153171_g(OpenGlHelper.field_153198_e, this.framebuffer);
            GL11.glDrawBuffer(0);
            GL11.glReadBuffer(0);
            OpenGlHelper.func_153188_a(OpenGlHelper.field_153198_e, 36096, 3553, depth, 0);
            if (OpenGlHelper.func_153167_i(OpenGlHelper.field_153198_e) != OpenGlHelper.field_153202_i) {
               this.unavailable = true;
               return;
            }
         } else {
            OpenGlHelper.func_153171_g(OpenGlHelper.field_153198_e, this.framebuffer);
         }

         GL11.glPushAttrib(256);
         GL11.glEnable(2929);
         GL11.glDepthFunc(513);
         GL11.glDepthMask(true);
         GL11.glBegin(7);

         for (int i = 0; i < this.size; i += 4) {
            double left = this.spans[i] - origin.field_78730_l;
            double right = this.spans[i + 1] - origin.field_78730_l;
            double y = this.spans[i + 2] + 0.8888888888888888 - origin.field_78731_m;
            double z = this.spans[i + 3] - origin.field_78728_n;
            GL11.glVertex3d(left, y, z);
            GL11.glVertex3d(right, y, z);
            GL11.glVertex3d(right, y, z + 1.0);
            GL11.glVertex3d(left, y, z + 1.0);
         }

         GL11.glEnd();
         GL11.glPopAttrib();
      }
   }

   void dispose() {
      if (this.framebuffer > 0) {
         OpenGlHelper.func_153174_h(this.framebuffer);
      }

      this.framebuffer = 0;
      this.unavailable = false;
   }
}
