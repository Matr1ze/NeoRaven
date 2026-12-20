package xyz.daikirai.util;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.shader.Framebuffer;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;

public class Blur {
   private static final Minecraft mc = Minecraft.func_71410_x();
   private static Blur instance;
   public Framebuffer first = new Framebuffer(1, 1, false);
   public List<Framebuffer> buffers = new ArrayList<>();
   public Shader up = new Shader(
      "#version 120\n\nuniform sampler2D inTexture, textureToCheck;\nuniform vec2 halfpixel, offset, iResolution;\nuniform int check;\n\nvoid main() {\n    vec2 uv = gl_FragCoord.xy / iResolution;\n    vec4 sum = texture2D(inTexture, uv + vec2(-halfpixel.x * 2.0, 0.0) * offset);\n    sum += texture2D(inTexture, uv + vec2(-halfpixel.x, halfpixel.y) * offset) * 2.0;\n    sum += texture2D(inTexture, uv + vec2(0.0, halfpixel.y * 2.0) * offset);\n    sum += texture2D(inTexture, uv + vec2(halfpixel.x, halfpixel.y) * offset) * 2.0;\n    sum += texture2D(inTexture, uv + vec2(halfpixel.x * 2.0, 0.0) * offset);\n    sum += texture2D(inTexture, uv + vec2(halfpixel.x, -halfpixel.y) * offset) * 2.0;\n    sum += texture2D(inTexture, uv + vec2(0.0, -halfpixel.y * 2.0) * offset);\n    sum += texture2D(inTexture, uv + vec2(-halfpixel.x, -halfpixel.y) * offset) * 2.0;\n    vec4 average = sum / 12.0;\n    gl_FragColor = vec4(average.rgb, mix(1.0, texture2D(textureToCheck, gl_TexCoord[0].st).a, check));\n}"
   );
   public Shader down = new Shader(
      "#version 120\n\nuniform sampler2D inTexture;\nuniform vec2 offset, halfpixel, iResolution;\n\nvoid main() {\n    vec2 uv = gl_FragCoord.xy / iResolution;\n    vec4 sum = texture2D(inTexture, uv) * 4.0;\n    sum += texture2D(inTexture, uv - halfpixel.xy * offset);\n    sum += texture2D(inTexture, uv + halfpixel.xy * offset);\n    sum += texture2D(inTexture, uv + vec2(halfpixel.x, -halfpixel.y) * offset);\n    sum += texture2D(inTexture, uv - vec2(halfpixel.x, -halfpixel.y) * offset);\n    gl_FragColor = vec4(sum.rgb * 0.125, 1.0);\n}"
   );
   public Framebuffer stencil = new Framebuffer(1, 1, true);
   public int iterations;

   public static Blur get() {
      if (instance == null) {
         instance = new Blur();
      }

      return instance;
   }

   public void setup(float n) {
      for (Framebuffer fb : this.buffers) {
         fb.func_147608_a();
      }

      this.buffers.clear();
      this.first = this.resize(null, false);
      this.buffers.add(this.first);

      for (int i = 1; i <= n; i++) {
         Framebuffer fb = new Framebuffer((int)(mc.field_71443_c / Math.pow(2.0, i)), (int)(mc.field_71440_d / Math.pow(2.0, i)), false);
         fb.func_147607_a(9729);
         GlStateManager.func_179144_i(fb.field_147617_g);
         GL11.glTexParameteri(3553, 10242, 33648);
         GL11.glTexParameteri(3553, 10243, 33648);
         GlStateManager.func_179144_i(0);
         this.buffers.add(fb);
      }
   }

   public Framebuffer resize(Framebuffer fb, boolean depth) {
      if (fb != null && fb.field_147621_c == mc.field_71443_c && fb.field_147618_d == mc.field_71440_d) {
         return fb;
      }

      if (fb != null) {
         fb.func_147608_a();
      }

      return new Framebuffer(mc.field_71443_c, mc.field_71440_d, depth);
   }

   public void pass(Framebuffer fb, int texture, Shader shader, float offset) {
      fb.func_147614_f();
      fb.func_147610_a(false);
      shader.use();
      GL11.glBindTexture(3553, texture);
      shader.uniformf("offset", offset, offset);
      shader.uniformi("inTexture", 0);
      shader.uniformi("check", 0);
      shader.uniformf("halfpixel", 1.0F / fb.field_147621_c, 1.0F / fb.field_147618_d);
      shader.uniformf("iResolution", fb.field_147621_c, fb.field_147618_d);
      RenderUtils.screenQuad();
      shader.stop();
   }

   public void startStencil() {
      this.stencil = this.resize(this.stencil, false);
      this.stencil.func_147614_f();
      this.stencil.func_147610_a(false);
   }

   public void render(int n, float offset) {
      this.stencil.func_147609_e();
      if (n > 0 && !(offset <= 0.0F)) {
         if (this.iterations != n || this.first.field_147621_c != mc.field_71443_c || this.first.field_147618_d != mc.field_71440_d) {
            this.setup(n);
            this.iterations = n;
         }

         this.pass(this.buffers.get(1), mc.func_147110_a().field_147617_g, this.down, offset);

         for (int i = 1; i < n; i++) {
            this.pass(this.buffers.get(i + 1), this.buffers.get(i).field_147617_g, this.down, offset);
         }

         for (int var5 = n; var5 > 1; var5--) {
            this.pass(this.buffers.get(var5 - 1), this.buffers.get(var5).field_147617_g, this.up, offset);
         }

         Framebuffer out = this.buffers.get(0);
         out.func_147614_f();
         out.func_147610_a(false);
         this.up.use();
         this.up.uniformf("offset", offset, offset);
         this.up.uniformi("inTexture", 0);
         this.up.uniformi("check", 1);
         this.up.uniformi("textureToCheck", 16);
         this.up.uniformf("halfpixel", 1.0F / out.field_147621_c, 1.0F / out.field_147618_d);
         this.up.uniformf("iResolution", out.field_147621_c, out.field_147618_d);
         GL13.glActiveTexture(34000);
         GL11.glBindTexture(3553, this.stencil.field_147617_g);
         GL13.glActiveTexture(33984);
         GL11.glBindTexture(3553, this.buffers.get(1).field_147617_g);
         RenderUtils.screenQuad();
         this.up.stop();
         mc.func_147110_a().func_147610_a(true);
         GL11.glBindTexture(3553, this.buffers.get(0).field_147617_g);
         GlStateManager.func_179141_d();
         GlStateManager.func_179092_a(516, 0.0F);
         GlStateManager.func_179147_l();
         GlStateManager.func_179112_b(770, 771);
         RenderUtils.screenQuad();
         GlStateManager.func_179144_i(0);
         GlStateManager.func_179084_k();
      } else {
         mc.func_147110_a().func_147610_a(true);
      }
   }
}
