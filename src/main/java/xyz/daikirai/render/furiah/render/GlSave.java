package xyz.daikirai.render.furiah.render;

import java.nio.Buffer;
import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GLContext;

public final class GlSave {
   private static final int TEXTURE_UNITS = 4;
   private final IntBuffer viewport = BufferUtils.createIntBuffer(16);
   private final FloatBuffer color = BufferUtils.createFloatBuffer(16);
   private final FloatBuffer clearColor = BufferUtils.createFloatBuffer(16);
   private final ByteBuffer writeMask = BufferUtils.createByteBuffer(16);
   private final int[] textures = new int[4];
   private final boolean[] textureEnabled = new boolean[4];
   private int activeTexture;
   private int program;
   private int drawFramebuffer;
   private int readFramebuffer;
   private int matrixMode;
   private int depthFunc;
   private int alphaFunc;
   private int shadeModel;
   private int srcRgb;
   private int dstRgb;
   private int srcAlpha;
   private int dstAlpha;
   private float alphaRef;
   private float polygonFactor;
   private float polygonUnits;
   private boolean blend;
   private boolean depth;
   private boolean cull;
   private boolean alpha;
   private boolean lighting;
   private boolean fog;
   private boolean depthMask;
   private boolean polygonOffset;
   private boolean rescale;
   private boolean colorMaterial;

   public static int boundProgram() {
      return GLContext.getCapabilities().OpenGL20 ? GL11.glGetInteger(35725) : 0;
   }

   public void save() {
      this.program = boundProgram();
      this.activeTexture = GL11.glGetInteger(34016);
      if (OpenGlHelper.field_148823_f) {
         this.drawFramebuffer = GL11.glGetInteger(36006);
         this.readFramebuffer = GLContext.getCapabilities().OpenGL30 ? GL11.glGetInteger(36010) : this.drawFramebuffer;
      }

      this.matrixMode = GL11.glGetInteger(2976);
      ((Buffer)this.viewport).clear();
      ((Buffer)this.color).clear();
      ((Buffer)this.clearColor).clear();
      ((Buffer)this.writeMask).clear();
      GL11.glGetInteger(2978, this.viewport);
      GL11.glGetFloat(2816, this.color);
      GL11.glGetFloat(3106, this.clearColor);
      GL11.glGetBoolean(3107, this.writeMask);

      for (int unit = 0; unit < 4; unit++) {
         GlStateManager.func_179138_g(OpenGlHelper.field_77478_a + unit);
         this.textures[unit] = GL11.glGetInteger(32873);
         this.textureEnabled[unit] = GL11.glIsEnabled(3553);
      }

      GlStateManager.func_179138_g(this.activeTexture);
      this.blend = GL11.glIsEnabled(3042);
      this.depth = GL11.glIsEnabled(2929);
      this.cull = GL11.glIsEnabled(2884);
      this.alpha = GL11.glIsEnabled(3008);
      this.lighting = GL11.glIsEnabled(2896);
      this.fog = GL11.glIsEnabled(2912);
      this.rescale = GL11.glIsEnabled(32826);
      this.colorMaterial = GL11.glIsEnabled(2903);
      this.polygonOffset = GL11.glIsEnabled(32823);
      this.depthMask = GL11.glGetBoolean(2930);
      this.depthFunc = GL11.glGetInteger(2932);
      this.alphaFunc = GL11.glGetInteger(3009);
      this.alphaRef = GL11.glGetFloat(3010);
      this.polygonFactor = GL11.glGetFloat(32824);
      this.polygonUnits = GL11.glGetFloat(10752);
      this.shadeModel = GL11.glGetInteger(2900);
      this.srcRgb = GL11.glGetInteger(32969);
      this.dstRgb = GL11.glGetInteger(32968);
      this.srcAlpha = GL11.glGetInteger(32971);
      this.dstAlpha = GL11.glGetInteger(32970);
   }

   public void restore() {
      if (OpenGlHelper.field_148823_f && GL11.glGetInteger(36006) != this.drawFramebuffer) {
         OpenGlHelper.func_153171_g(OpenGlHelper.field_153198_e, this.drawFramebuffer);
      }

      if (OpenGlHelper.field_148823_f && GLContext.getCapabilities().OpenGL30 && GL11.glGetInteger(36010) != this.readFramebuffer) {
         GL30.glBindFramebuffer(36008, this.readFramebuffer);
      }

      if (GLContext.getCapabilities().OpenGL20) {
         GL20.glUseProgram(this.program);
      }

      for (int unit = 0; unit < 4; unit++) {
         GlStateManager.func_179138_g(OpenGlHelper.field_77478_a + unit);
         GlStateManager.func_179144_i(this.textures[unit]);
         if (this.textureEnabled[unit]) {
            GlStateManager.func_179098_w();
         } else {
            GlStateManager.func_179090_x();
         }
      }

      GlStateManager.func_179138_g(this.activeTexture);
      if (this.blend) {
         GlStateManager.func_179147_l();
      } else {
         GlStateManager.func_179084_k();
      }

      if (this.depth) {
         GlStateManager.func_179126_j();
      } else {
         GlStateManager.func_179097_i();
      }

      if (this.cull) {
         GlStateManager.func_179089_o();
      } else {
         GlStateManager.func_179129_p();
      }

      if (this.alpha) {
         GlStateManager.func_179141_d();
      } else {
         GlStateManager.func_179118_c();
      }

      if (this.lighting) {
         GlStateManager.func_179145_e();
      } else {
         GlStateManager.func_179140_f();
      }

      if (this.fog) {
         GlStateManager.func_179127_m();
      } else {
         GlStateManager.func_179106_n();
      }

      if (this.rescale) {
         GlStateManager.func_179091_B();
      } else {
         GlStateManager.func_179101_C();
      }

      if (this.colorMaterial) {
         GlStateManager.func_179142_g();
      } else {
         GlStateManager.func_179119_h();
      }

      if (this.polygonOffset) {
         GlStateManager.func_179088_q();
      } else {
         GlStateManager.func_179113_r();
      }

      GlStateManager.func_179092_a(this.alphaFunc, this.alphaRef);
      GlStateManager.func_179136_a(this.polygonFactor, this.polygonUnits);
      GlStateManager.func_179132_a(this.depthMask);
      GlStateManager.func_179143_c(this.depthFunc);
      GlStateManager.func_179120_a(this.srcRgb, this.dstRgb, this.srcAlpha, this.dstAlpha);
      GlStateManager.func_179103_j(this.shadeModel);
      GlStateManager.func_179135_a(this.writeMask.get(0) != 0, this.writeMask.get(1) != 0, this.writeMask.get(2) != 0, this.writeMask.get(3) != 0);
      GlStateManager.func_179082_a(this.clearColor.get(0), this.clearColor.get(1), this.clearColor.get(2), this.clearColor.get(3));
      GlStateManager.func_179117_G();
      GlStateManager.func_179131_c(this.color.get(0), this.color.get(1), this.color.get(2), this.color.get(3));
      GlStateManager.func_179083_b(this.viewport.get(0), this.viewport.get(1), this.viewport.get(2), this.viewport.get(3));
      GlStateManager.func_179128_n(this.matrixMode);
   }
}
