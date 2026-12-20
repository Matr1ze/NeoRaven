package xyz.daikirai.render;

import java.io.IOException;
import java.io.InputStream;
import java.nio.Buffer;
import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.util.List;
import javax.imageio.ImageIO;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.TextureUtil;
import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.Vec3;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import xyz.daikirai.gui.onyx.render.Shader;
import xyz.daikirai.gui.onyx.render.TtfFont;
import xyz.daikirai.module.render.JumpCirclesModule;

public final class JumpCircleRenderer {
   private static final Minecraft MC = Minecraft.func_71410_x();
   private static final ResourceLocation RING = new ResourceLocation("onyx", "textures/effect/jump_circle.png");
   private final FloatBuffer model = BufferUtils.createFloatBuffer(16);
   private final FloatBuffer projection = BufferUtils.createFloatBuffer(16);
   private TtfFont font;
   private Shader glass;
   private int scene = -1;
   private int sceneWidth;
   private int sceneHeight;
   private boolean failed;
   private boolean ringLoaded;
   private static final int TILE_RADIUS = 6;
   private static final float TILE_TRAVEL = 0.64F;

   public void reset() {
      this.failed = false;
   }

   public void dispose() {
      if (this.scene != -1) {
         TextureUtil.func_147942_a(this.scene);
      }

      this.scene = -1;
      this.sceneWidth = this.sceneHeight = 0;
   }

   public void render(List<JumpCirclesModule.Circle> circles, JumpCirclesModule settings, float partialTicks, long now) {
      Entity view = MC.func_175606_aa();
      if (view != null) {
         Vec3 origin = new Vec3(
            view.field_70169_q + (view.field_70165_t - view.field_70169_q) * partialTicks,
            view.field_70167_r + (view.field_70163_u - view.field_70167_r) * partialTicks,
            view.field_70166_s + (view.field_70161_v - view.field_70166_s) * partialTicks
         );
         this.renderAt(circles, settings, origin, now, MC.func_147110_a().field_147621_c, MC.func_147110_a().field_147618_d);
      }
   }

   public void renderAt(List<JumpCirclesModule.Circle> circles, JumpCirclesModule settings, Vec3 origin, long now, int width, int height) {
      if (!this.failed && !circles.isEmpty()) {
         int activeTexture = GL11.glGetInteger(34016);
         GlStateManager.func_179138_g(OpenGlHelper.field_77478_a);
         int texture = GL11.glGetInteger(32873);
         int program = OpenGlHelper.field_148824_g ? GL11.glGetInteger(35725) : 0;
         GL11.glPushAttrib(1048575);

         try {
            Shader.unbind();
            OpenGlHelper.func_77473_a(OpenGlHelper.field_77476_b);
            GL11.glDisable(3553);
            OpenGlHelper.func_77473_a(OpenGlHelper.field_77478_a);
            GL11.glEnable(3553);
            GL11.glDisable(2896);
            GL11.glDisable(2912);
            GL11.glDisable(3008);
            GL11.glDisable(2884);
            GL11.glDepthMask(false);
            GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
            if (settings.distortion() && (settings.blur() > 0.0F || settings.warp() > 0.0F)) {
               this.distort(circles, settings, origin, now, width, height);
            }

            GL11.glEnable(3042);
            GL11.glBlendFunc(770, 1);
            if (settings.throughWalls()) {
               GL11.glDisable(2929);
            } else {
               GL11.glEnable(2929);
            }

            if (!settings.landingMode()) {
               this.bindRing();
               GL11.glBegin(7);

               for (JumpCirclesModule.Circle circle : circles) {
                  float size = circle.radius(settings.radius(), now, settings.lifetime()) / 0.49F;
                  tint(settings, circle, now);
                  Vec3 p = circle.position.func_178788_d(origin);
                  vertex(p, -size, -size, 0.0F, 0.0F);
                  vertex(p, -size, size, 0.0F, 1.0F);
                  vertex(p, size, size, 1.0F, 1.0F);
                  vertex(p, size, -size, 1.0F, 0.0F);
               }

               GL11.glEnd();
               if (settings.textMode()) {
                  this.text(circles, settings, origin, now);
               }

               return;
            }

            GL11.glDisable(3553);
            if (settings.tileWave()) {
               GL11.glBlendFunc(770, 771);
            }

            int color = settings.color();

            for (JumpCirclesModule.Circle circle : circles) {
               float age = circle.progress(now, settings.lifetime());
               Vec3 center = circle.position.func_178788_d(origin);
               if (settings.tileWave()) {
                  tiles(center, age, settings, color);
               } else {
                  wave(center, age, settings, color, false);
                  if (age > 0.16F) {
                     wave(center, (age - 0.16F) / 0.84F, settings, color, true);
                  }
               }
            }
         } catch (Exception error) {
            this.failed = true;
            System.err.println("[onyx] JumpCircles renderer disabled after failure: " + error);
            error.printStackTrace();
            return;
         } finally {
            GlStateManager.func_179144_i(texture);
            if (OpenGlHelper.field_148824_g) {
               OpenGlHelper.func_153161_d(program);
            }

            GL11.glPopAttrib();
            GlStateManager.func_179138_g(activeTexture);
         }
      }
   }

   private static float expansion(float age) {
      return 1.0F - (float)Math.pow(1.0F - age, 4.0);
   }

   private static void tiles(Vec3 center, float age, JumpCirclesModule settings, int color) {
      double pitch = settings.radius() / 6.5;
      double floor = center.field_72448_b + 0.022;
      float opacity = settings.opacity();
      GL11.glBegin(7);

      for (int row = -6; row <= 6; row++) {
         for (int column = -6; column <= 6; column++) {
            float distance = (float)Math.sqrt(row * row + column * column) / 6.0F;
            float phase = (age - distance * 0.64F) / 0.36F;
            if (!(distance > 1.0F) && !(phase <= 0.0F) && !(phase >= 1.0F)) {
               float flash = Math.min(1.0F, phase * 8.0F) * (1.0F - phase);
               double half = pitch * (0.38 + 0.09 * flash);
               double tileX = center.field_72450_a + column * pitch;
               double tileZ = center.field_72449_c + row * pitch;
               GL11.glColor4ub((byte)(color >> 16), (byte)(color >> 8), (byte)color, (byte)Math.round(255.0F * opacity * flash * 0.32F));
               square(tileX, floor, tileZ, pitch * 0.49);
               GL11.glColor4ub((byte)(color >> 16), (byte)(color >> 8), (byte)color, (byte)Math.round(255.0F * opacity * flash));
               square(tileX, floor, tileZ, half);
               float glint = Math.max(0.0F, 1.0F - Math.abs(phase - 0.125F) * 12.0F);
               if (glint > 0.0F) {
                  GL11.glColor4f(1.0F, 1.0F, 1.0F, opacity * glint * 0.8F);
                  square(tileX, floor, tileZ, half * 0.25);
               }
            }
         }
      }

      GL11.glEnd();
   }

   private static void square(double centerX, double floor, double centerZ, double half) {
      GL11.glVertex3d(centerX - half, floor, centerZ - half);
      GL11.glVertex3d(centerX - half, floor, centerZ + half);
      GL11.glVertex3d(centerX + half, floor, centerZ + half);
      GL11.glVertex3d(centerX + half, floor, centerZ - half);
   }

   private static void wave(Vec3 center, float age, JumpCirclesModule settings, int color, boolean outer) {
      double radius = settings.radius() * expansion(age) * (outer ? 1.0 : 0.52);
      double height = outer ? radius * 0.24 * Math.sin(Math.PI * Math.sqrt(age)) : 0.0;
      float light = settings.opacity() * Math.min(1.0F, age * 22.0F) * (1.0F - age * age);
      double[] widths = new double[]{-0.055, -0.009, 0.0, 0.009, 0.055};
      float[] glow = new float[]{0.0F, 0.48F, 1.0F, 0.48F, 0.0F};

      for (int band = outer ? -1 : 0; band < widths.length - 1; band++) {
         GL11.glBegin(8);

         for (int segment = 0; segment <= 96; segment++) {
            double angle = segment * Math.PI / 48.0;
            double ripple = 1.0 + 0.035 * Math.sin(3.0 * angle + age * 4.0F) + 0.018 * Math.cos(5.0 * angle - age * 3.0F);
            double crest = height * (0.84 + 0.16 * Math.sin(angle * 4.0 + age * 3.0F));

            for (int side = 0; side < 2; side++) {
               double reach = radius * (ripple + (band < 0 ? -0.04 * (1 - side) : widths[band + side]));
               float alpha = light * (band < 0 ? side * 0.34F : glow[band + side]);
               GL11.glColor4f((color >> 16 & 0xFF) / 255.0F, (color >> 8 & 0xFF) / 255.0F, (color & 0xFF) / 255.0F, alpha);
               GL11.glVertex3d(
                  center.field_72450_a + reach * Math.cos(angle),
                  center.field_72448_b + 0.022 + crest * (band < 0 ? side : 1),
                  center.field_72449_c + reach * Math.sin(angle)
               );
            }
         }

         GL11.glEnd();
      }
   }

   private void bindRing() throws IOException {
      if (!this.ringLoaded) {
         try (InputStream in = JumpCircleRenderer.class.getResourceAsStream("/assets/onyx/textures/effect/jump_circle.png")) {
            if (in == null) {
               throw new IOException("Missing Onyx jump circle texture");
            }

            MC.func_110434_K().func_110579_a(RING, new DynamicTexture(ImageIO.read(in)));
         }

         this.ringLoaded = true;
      }

      MC.func_110434_K().func_110577_a(RING);
      GL11.glTexParameteri(3553, 10241, 9729);
      GL11.glTexParameteri(3553, 10240, 9729);
      GL11.glTexParameteri(3553, 10242, 33071);
      GL11.glTexParameteri(3553, 10243, 33071);
   }

   private static void tint(JumpCirclesModule settings, JumpCirclesModule.Circle circle, long now) {
      int color = settings.color();
      GL11.glColor4f(
         (color >> 16 & 0xFF) / 255.0F,
         (color >> 8 & 0xFF) / 255.0F,
         (color & 0xFF) / 255.0F,
         settings.opacity() * (1.0F - circle.progress(now, settings.lifetime()))
      );
   }

   private static void vertex(Vec3 p, double x, double z, float u, float v) {
      GL11.glTexCoord2f(u, v);
      GL11.glVertex3d(p.field_72450_a + x, p.field_72448_b + 0.015, p.field_72449_c + z);
   }

   private void text(List<JumpCirclesModule.Circle> circles, JumpCirclesModule settings, Vec3 origin, long now) {
      String text = settings.text().trim();
      float textRadius = settings.radius() - settings.textSize() * 1.35F;
      if (!text.isEmpty() && !(textRadius <= 0.0F)) {
         if (this.font == null) {
            this.font = TtfFont.load("/assets/onyx/font/ttf/googlesansflex_36pt-bold.ttf", 36.0F);
         }

         text = text + "  ";
         TtfFont.Glyph[] glyphs = new TtfFont.Glyph[text.length()];

         for (int i = 0; i < text.length(); i++) {
            glyphs[i] = this.font.glyph(text.charAt(i));
         }

         float baseScale = settings.textSize() / this.font.ascent();
         float width = this.font.width(text) * baseScale;
         if (!(width <= 0.0F)) {
            float circumference = (float)((Math.PI * 2) * textRadius);
            int repeats = Math.max(1, Math.round(circumference / width));
            float spacing = circumference / (repeats * width);
            this.font.bind();

            for (JumpCirclesModule.Circle circle : circles) {
               float growth = circle.radius(settings.radius(), now, settings.lifetime()) / settings.radius();
               if (!(growth <= 0.0F)) {
                  float scale = baseScale * growth;
                  float radius = textRadius * growth;
                  double spin = Math.toRadians(settings.spin() * (float)(now - circle.time) / 1000.0);
                  Vec3 position = circle.position.func_178788_d(origin);
                  tint(settings, circle, now);
                  float caret = 0.0F;
                  GL11.glBegin(7);

                  for (int repeat = 0; repeat < repeats; repeat++) {
                     for (TtfFont.Glyph glyph : glyphs) {
                        if (!glyph.isEmpty()) {
                           float halfWidth = glyph.width * scale / 2.0F;
                           double angle = spin + (caret + (glyph.bearingX * scale + halfWidth) * spacing) / radius;
                           double cosine = Math.cos(angle);
                           double sine = Math.sin(angle);
                           float top = radius - glyph.bearingY * scale;
                           float bottom = top - glyph.height * scale;
                           glyphVertex(position, cosine, sine, top, -halfWidth, glyph.u0, glyph.v0);
                           glyphVertex(position, cosine, sine, bottom, -halfWidth, glyph.u0, glyph.v1);
                           glyphVertex(position, cosine, sine, bottom, halfWidth, glyph.u1, glyph.v1);
                           glyphVertex(position, cosine, sine, top, halfWidth, glyph.u1, glyph.v0);
                        }

                        caret += glyph.advance * scale * spacing;
                     }
                  }

                  GL11.glEnd();
               }
            }
         }
      }
   }

   private static void glyphVertex(Vec3 p, double cosine, double sine, double radial, double tangent, float u, float v) {
      vertex(p, radial * cosine - tangent * sine, radial * sine + tangent * cosine, u, v);
   }

   private Vec3 inverseDirection(float x, float y, float z) {
      return new Vec3(
         this.model.get(0) * x + this.model.get(1) * y + this.model.get(2) * z,
         this.model.get(4) * x + this.model.get(5) * y + this.model.get(6) * z,
         this.model.get(8) * x + this.model.get(9) * y + this.model.get(10) * z
      );
   }

   private void distort(List<JumpCirclesModule.Circle> circles, JumpCirclesModule settings, Vec3 origin, long now, int width, int height) {
      if (OpenGlHelper.field_148824_g && OpenGlHelper.func_148822_b()) {
         if (this.glass == null) {
            this.glass = Shader.load("onyx_jump_glass");
         }

         if (this.glass.valid()) {
            ((Buffer)this.model).clear();
            ((Buffer)this.projection).clear();
            GL11.glGetFloat(2982, this.model);
            GL11.glGetFloat(2983, this.projection);
            float px = Math.abs(this.projection.get(0));
            float py = Math.abs(this.projection.get(5));
            if (!(px <= 0.0F) && !(py <= 0.0F)) {
               Vec3 camera = origin.func_178787_e(this.inverseDirection(-this.model.get(12), -this.model.get(13), -this.model.get(14)));
               Vec3 forward = this.inverseDirection(0.0F, 0.0F, -1.0F);
               Vec3 right = this.inverseDirection(1.0F, 0.0F, 0.0F);
               Vec3 up = right.func_72431_c(forward);
               if (width > 0 && height > 0) {
                  if (this.scene == -1) {
                     this.scene = TextureUtil.func_110996_a();
                  }

                  GlStateManager.func_179144_i(this.scene);
                  if (this.sceneWidth != width || this.sceneHeight != height) {
                     GL11.glTexImage2D(3553, 0, 32856, width, height, 0, 6408, 5121, (ByteBuffer)null);
                     GL11.glTexParameteri(3553, 10241, 9729);
                     GL11.glTexParameteri(3553, 10240, 9729);
                     GL11.glTexParameteri(3553, 10242, 33071);
                     GL11.glTexParameteri(3553, 10243, 33071);
                     this.sceneWidth = width;
                     this.sceneHeight = height;
                  }

                  GL11.glCopyTexSubImage2D(3553, 0, 0, 0, 0, 0, width, height);
                  this.glass.use();

                  try {
                     this.glass.uniform1i("Sampler0", 0);
                     this.glass.uniform2f("uResolution", width, height);
                     this.glass.uniform1f("uBlur", settings.blur() * 0.12F);
                     this.glass.uniform1f("uWarp", settings.warp() * 0.16F);
                     this.basis("uForward", forward);
                     this.basis("uRight", right);
                     this.basis("uUp", up);
                     this.glass.uniform2f("uTanHalf", 1.0F / px, 1.0F / py);
                     int count = 0;

                     for (int i = circles.size() - 1; i >= 0 && count < 8; i--) {
                        JumpCirclesModule.Circle circle = circles.get(i);
                        float radius = circle.radius(settings.radius(), now, settings.lifetime());
                        float fade = 1.0F - circle.progress(now, settings.lifetime());
                        if (settings.shockwave()) {
                           float age = 1.0F - fade;
                           float outer = expansion(Math.max(0.0F, (age - 0.16F) / 0.84F));
                           radius = settings.radius() * Math.max(expansion(age) * 0.52F, outer) * 1.12F;
                           fade *= settings.opacity();
                        } else if (settings.tileWave()) {
                           float age = 1.0F - fade;
                           radius = settings.radius() * Math.min(1.0F, age / 0.64F + 0.08F);
                           fade = settings.opacity() * Math.min(1.0F, age * 20.0F) * Math.min(1.0F, fade / 0.36F);
                        }

                        Vec3 center = circle.position.func_178788_d(camera);
                        if (!(radius < 0.05F) && !(fade <= 0.0F) && !(center.func_72430_b(forward) + radius < 0.06)) {
                           float apparentSize = Math.min((float)(radius * py * 0.5 / Math.max(center.func_72433_c(), 0.1)), 0.3F);
                           this.glass
                              .uniform4f("uLensA[" + count + "]", (float)center.field_72450_a, (float)center.field_72448_b, (float)center.field_72449_c, radius);
                           this.glass.uniform4f("uLensB[" + count + "]", fade, apparentSize, 0.0F, 0.0F);
                           count++;
                        }
                     }

                     this.glass.uniform1i("uCount", count);
                     if (count > 0) {
                        postprocess();
                     }
                  } finally {
                     Shader.unbind();
                  }
               }
            }
         }
      }
   }

   private void basis(String uniform, Vec3 vector) {
      this.glass.uniform3f(uniform, (float)vector.field_72450_a, (float)vector.field_72448_b, (float)vector.field_72449_c);
   }

   private static void postprocess() {
      int matrixMode = GL11.glGetInteger(2976);
      GL11.glMatrixMode(5889);
      GL11.glPushMatrix();
      GL11.glLoadIdentity();
      GL11.glMatrixMode(5888);
      GL11.glPushMatrix();
      GL11.glLoadIdentity();
      boolean depth = GL11.glIsEnabled(2929);
      boolean blend = GL11.glIsEnabled(3042);

      try {
         GL11.glDisable(2929);
         GL11.glDisable(3042);
         GL11.glBegin(7);
         GL11.glTexCoord2f(0.0F, 0.0F);
         GL11.glVertex2f(-1.0F, -1.0F);
         GL11.glTexCoord2f(1.0F, 0.0F);
         GL11.glVertex2f(1.0F, -1.0F);
         GL11.glTexCoord2f(1.0F, 1.0F);
         GL11.glVertex2f(1.0F, 1.0F);
         GL11.glTexCoord2f(0.0F, 1.0F);
         GL11.glVertex2f(-1.0F, 1.0F);
         GL11.glEnd();
      } finally {
         if (depth) {
            GL11.glEnable(2929);
         }

         if (blend) {
            GL11.glEnable(3042);
         }

         GL11.glPopMatrix();
         GL11.glMatrixMode(5889);
         GL11.glPopMatrix();
         GL11.glMatrixMode(matrixMode);
      }
   }
}
