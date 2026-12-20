package xyz.daikirai.render;

import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;

public final class HandState implements AutoCloseable {
   final int framebuffer = GL11.glGetInteger(36006);
   private final int renderbuffer = GL11.glGetInteger(36007);
   final int[] viewport = new int[4];
   private final int active = GL11.glGetInteger(34016);
   private final int matrix = GL11.glGetInteger(2976);
   private final int program = GL11.glGetInteger(35725);
   private final int[] textures = new int[2];
   private final boolean[] textured = new boolean[2];
   private final int[] units = new int[]{OpenGlHelper.field_77478_a, OpenGlHelper.field_77476_b};
   private final int[] flags = new int[]{3042, 3008, 2929, 2896, 2884, 2912, 32826, 2903};
   private final boolean[] enabled = new boolean[this.flags.length];
   private final boolean[] lights = new boolean[8];
   private final boolean depthMask = GL11.glGetBoolean(2930);
   private final int depthFunc = GL11.glGetInteger(2932);
   private final int alphaFunc = GL11.glGetInteger(3009);
   private final float alphaRef = GL11.glGetFloat(3010);
   private final int src = GL11.glGetInteger(32969);
   private final int dst = GL11.glGetInteger(32968);
   private final int srcA = GL11.glGetInteger(32971);
   private final int dstA = GL11.glGetInteger(32970);
   private final int shade = GL11.glGetInteger(2900);
   private final float[] color = floats(2816);
   private final float[] clear = floats(3106);
   private final double clearDepth = GL11.glGetDouble(2931);

   public HandState() {
      IntBuffer buffer = BufferUtils.createIntBuffer(16);
      GL11.glGetInteger(2978, buffer);

      for (int i = 0; i < 4; i++) {
         this.viewport[i] = buffer.get(i);
      }

      for (int i = 0; i < this.flags.length; i++) {
         this.enabled[i] = GL11.glIsEnabled(this.flags[i]);
      }

      for (int i = 0; i < this.lights.length; i++) {
         this.lights[i] = GL11.glIsEnabled(16384 + i);
      }

      for (int i = 0; i < this.units.length; i++) {
         GlStateManager.func_179138_g(this.units[i]);
         this.textures[i] = GL11.glGetInteger(32873);
         this.textured[i] = GL11.glIsEnabled(3553);
      }

      GlStateManager.func_179138_g(this.active);
      GL11.glPushAttrib(1048575);
      GlStateManager.func_179138_g(OpenGlHelper.field_77478_a);
   }

   @Override
   public void close() {
      for (int i = 0; i < this.flags.length; i++) {
         this.restore(i, this.enabled[i]);
      }

      for (int i = 0; i < this.lights.length; i++) {
         if (this.lights[i]) {
            GlStateManager.func_179085_a(i);
         } else {
            GlStateManager.func_179122_b(i);
         }
      }

      GlStateManager.func_179132_a(this.depthMask);
      GlStateManager.func_179143_c(this.depthFunc);
      GlStateManager.func_179092_a(this.alphaFunc, this.alphaRef);
      GlStateManager.func_179120_a(this.src, this.dst, this.srcA, this.dstA);
      GlStateManager.func_179103_j(this.shade);
      GlStateManager.func_179082_a(this.clear[0], this.clear[1], this.clear[2], this.clear[3]);
      GlStateManager.func_179151_a(this.clearDepth);
      GlStateManager.func_179117_G();
      GlStateManager.func_179131_c(this.color[0], this.color[1], this.color[2], this.color[3]);

      for (int i = 0; i < this.units.length; i++) {
         GlStateManager.func_179138_g(this.units[i]);
         GlStateManager.func_179144_i(this.textures[i]);
         if (this.textured[i]) {
            GlStateManager.func_179098_w();
         } else {
            GlStateManager.func_179090_x();
         }
      }

      GlStateManager.func_179138_g(this.active);
      OpenGlHelper.func_153171_g(OpenGlHelper.field_153198_e, this.framebuffer);
      OpenGlHelper.func_153176_h(OpenGlHelper.field_153199_f, this.renderbuffer);
      GL11.glPopAttrib();
      OpenGlHelper.func_153161_d(this.program);
      GlStateManager.func_179083_b(this.viewport[0], this.viewport[1], this.viewport[2], this.viewport[3]);
      GlStateManager.func_179128_n(this.matrix);
   }

   private void restore(int flag, boolean value) {
      switch (flag) {
         case 0:
            if (value) {
               GlStateManager.func_179147_l();
            } else {
               GlStateManager.func_179084_k();
            }
            break;
         case 1:
            if (value) {
               GlStateManager.func_179141_d();
            } else {
               GlStateManager.func_179118_c();
            }
            break;
         case 2:
            if (value) {
               GlStateManager.func_179126_j();
            } else {
               GlStateManager.func_179097_i();
            }
            break;
         case 3:
            if (value) {
               GlStateManager.func_179145_e();
            } else {
               GlStateManager.func_179140_f();
            }
            break;
         case 4:
            if (value) {
               GlStateManager.func_179089_o();
            } else {
               GlStateManager.func_179129_p();
            }
            break;
         case 5:
            if (value) {
               GlStateManager.func_179127_m();
            } else {
               GlStateManager.func_179106_n();
            }
            break;
         case 6:
            if (value) {
               GlStateManager.func_179091_B();
            } else {
               GlStateManager.func_179101_C();
            }
            break;
         case 7:
            if (value) {
               GlStateManager.func_179142_g();
            } else {
               GlStateManager.func_179119_h();
            }
      }
   }

   private static float[] floats(int name) {
      FloatBuffer buffer = BufferUtils.createFloatBuffer(16);
      GL11.glGetFloat(name, buffer);
      return new float[]{buffer.get(0), buffer.get(1), buffer.get(2), buffer.get(3)};
   }
}
