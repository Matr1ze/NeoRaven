package xyz.daikirai.render;

import java.lang.ref.WeakReference;
import java.nio.Buffer;
import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import java.util.Arrays;
import java.util.function.Predicate;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.shader.Framebuffer;
import net.minecraft.entity.Entity;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.util.vector.Matrix4f;
import xyz.daikirai.gui.onyx.render.Shader;
import xyz.daikirai.util.Render3D;

public final class MoonEntityLights {
   private static final int LIMIT = 8;
   private static final int SIDE = 20;
   private static final int SLICE = 400;
   private final MoonLightVolume[] fields = new MoonLightVolume[8];
   private final Entity[] nearest = new Entity[8];
   private final double[] distances = new double[8];
   private final float[] positions = new float[24];
   private final IntBuffer viewport = BufferUtils.createIntBuffer(16);
   private final FloatBuffer matrix = BufferUtils.createFloatBuffer(16);
   private final Matrix4f projection = new Matrix4f();
   private final Matrix4f view = new Matrix4f();
   private final Matrix4f inverse = new Matrix4f();
   private WeakReference<World> world = new WeakReference<>(null);
   private Shader shader;
   private int scene;
   private int depth;
   private int atlas;
   private int width;
   private int height;
   private boolean failed;

   public boolean allocated() {
      return this.atlas != 0 || this.world.get() != null;
   }

   public void release() {
      if (this.scene != 0) {
         GL11.glDeleteTextures(this.scene);
      }

      if (this.depth != 0) {
         GL11.glDeleteTextures(this.depth);
      }

      if (this.atlas != 0) {
         GL11.glDeleteTextures(this.atlas);
      }

      this.scene = this.depth = this.atlas = this.width = this.height = 0;
      Arrays.fill(this.fields, null);
      this.world.clear();
      this.failed = false;
   }

   private int collect(Minecraft mc, Predicate<Entity> filter, float radius) {
      int count = 0;
      RenderManager rm = mc.func_175598_ae();

      for (Entity e : mc.field_71441_e.field_72996_f) {
         if (filter.test(e)) {
            double d = e.func_70092_e(rm.field_78730_l, rm.field_78731_m, rm.field_78728_n);
            if (!(d > 2304.0)
               && (count != 8 || !(d >= this.distances[7]))
               && (e == mc.field_71439_g || Render3D.isVisible(e.func_174813_aQ().func_72314_b(radius, radius, radius)))) {
               int index;
               for (index = Math.min(count, 7); index > 0 && this.distances[index - 1] > d; index--) {
                  this.nearest[index] = this.nearest[index - 1];
                  this.distances[index] = this.distances[index - 1];
               }

               this.nearest[index] = e;
               this.distances[index] = d;
               count = Math.min(8, count + 1);
            }
         }
      }

      return count;
   }

   public void render(float partial, Predicate<Entity> filter, int rgb, float radius, float strength) {
      Minecraft mc = Minecraft.func_71410_x();
      if (!this.failed && !mc.field_71474_y.field_74337_g) {
         Framebuffer fb = mc.func_147110_a();
         int w = mc.field_71443_c;
         int h = mc.field_71440_d;
         if (fb != null
            && fb.field_147616_f > 0
            && GL11.glGetInteger(36006) == fb.field_147616_f
            && GL11.glGetInteger(32937) <= 1
            && GL11.glGetInteger(3414) != 0) {
            GL11.glGetInteger(2978, this.viewport);
            if (this.viewport.get(0) == 0 && this.viewport.get(1) == 0 && this.viewport.get(2) == w && this.viewport.get(3) == h) {
               if (this.world.get() != mc.field_71441_e) {
                  Arrays.fill(this.fields, null);
                  this.world = new WeakReference<>(mc.field_71441_e);
               }

               radius = MathHelper.func_76131_a(radius, 2.0F, 8.0F);
               int count = this.collect(mc, filter, radius);
               if (count != 0) {
                  RenderManager rm = mc.func_175598_ae();
                  int sky = mc.field_71441_e.func_72967_a(partial);
                  boolean lit = false;

                  for (int i = 0; i < count; i++) {
                     Entity e = this.nearest[i];
                     this.nearest[i] = null;
                     double x = e.field_70142_S + (e.field_70165_t - e.field_70142_S) * partial;
                     double y = e.field_70137_T + (e.field_70163_u - e.field_70137_T) * partial + e.field_70131_O * 0.5;
                     double z = e.field_70136_U + (e.field_70161_v - e.field_70136_U) * partial;
                     this.positions[3 * i] = (float)(x - rm.field_78730_l);
                     this.positions[3 * i + 1] = (float)(y - rm.field_78731_m);
                     this.positions[3 * i + 2] = (float)(z - rm.field_78728_n);
                     if (this.fields[i] == null) {
                        this.fields[i] = new MoonLightVolume();
                     }

                     this.fields[i].update(mc.field_71441_e, x, y, z, radius, sky);
                     lit |= this.fields[i].lit;
                  }

                  if (lit) {
                     if (this.shader == null) {
                        this.shader = Shader.load("moon_entity_light", "onyx_hud_blur");
                     }

                     if (this.shader.valid()) {
                        GL11.glGetFloat(2983, (FloatBuffer)((Buffer)this.matrix).clear());
                        this.projection.load(this.matrix);
                        GL11.glGetFloat(2982, (FloatBuffer)((Buffer)this.matrix).clear());
                        this.view.load(this.matrix);
                        Matrix4f.mul(this.projection, this.view, this.inverse);
                        if (Matrix4f.invert(this.inverse, this.inverse) != null) {
                           try (WorldRenderState ignored = new WorldRenderState(true)) {
                              GL11.glDisable(3042);
                              int old0 = GL11.glGetInteger(32873);
                              OpenGlHelper.func_77473_a(OpenGlHelper.field_77478_a + 1);
                              int old1 = GL11.glGetInteger(32873);
                              OpenGlHelper.func_77473_a(OpenGlHelper.field_77478_a + 2);
                              int old2 = GL11.glGetInteger(32873);

                              try {
                                 this.draw(w, h, count, rm, rgb, radius, strength);
                              } finally {
                                 bind(2, old2);
                                 bind(1, old1);
                                 bind(0, old0);
                              }
                           } catch (RuntimeException error) {
                              this.release();
                              this.failed = true;
                              System.err.println("[onyx] Moon dynamic lights disabled: " + error);
                           }
                        }
                     }
                  }
               }
            }
         }
      }
   }

   private static void bind(int unit, int id) {
      OpenGlHelper.func_77473_a(OpenGlHelper.field_77478_a + unit);
      GL11.glBindTexture(3553, id);
   }

   private static int texture(int unit) {
      int id = GL11.glGenTextures();
      bind(unit, id);
      GL11.glTexParameteri(3553, 10241, 9728);
      GL11.glTexParameteri(3553, 10240, 9728);
      GL11.glTexParameteri(3553, 10242, 33071);
      GL11.glTexParameteri(3553, 10243, 33071);
      return id;
   }

   private void draw(int w, int h, int count, RenderManager rm, int rgb, float radius, float strength) {
      if (this.atlas == 0) {
         this.scene = texture(0);
         this.depth = texture(1);
         this.atlas = texture(2);
         GL11.glTexImage2D(3553, 0, 32832, 400, 160, 0, 6409, 5121, (ByteBuffer)null);
      }

      bind(0, this.scene);
      if (this.width != w || this.height != h) {
         GL11.glTexImage2D(3553, 0, 32856, w, h, 0, 6408, 5121, (ByteBuffer)null);
         bind(1, this.depth);
         GL11.glTexImage2D(3553, 0, 33190, w, h, 0, 6402, 5126, (ByteBuffer)null);
         this.width = w;
         this.height = h;
         bind(0, this.scene);
      }

      GL11.glCopyTexSubImage2D(3553, 0, 0, 0, 0, 0, w, h);
      bind(1, this.depth);
      GL11.glCopyTexSubImage2D(3553, 0, 0, 0, 0, 0, w, h);
      bind(2, this.atlas);
      this.shader.use();
      this.shader.uniform1i("scene", 0);
      this.shader.uniform1i("depthMap", 1);
      this.shader.uniform1i("volumes", 2);
      this.shader.uniformColor("tint", rgb);
      this.shader.uniform1f("radius", radius);
      this.shader.uniform1f("strength", strength);
      this.shader
         .uniform3f(
            "origin",
            (float)(rm.field_78730_l - Math.floor(rm.field_78730_l)),
            (float)(rm.field_78731_m - Math.floor(rm.field_78731_m)),
            (float)(rm.field_78728_n - Math.floor(rm.field_78728_n))
         );
      this.shader.uniform4f("inv0", this.inverse.m00, this.inverse.m01, this.inverse.m02, this.inverse.m03);
      this.shader.uniform4f("inv1", this.inverse.m10, this.inverse.m11, this.inverse.m12, this.inverse.m13);
      this.shader.uniform4f("inv2", this.inverse.m20, this.inverse.m21, this.inverse.m22, this.inverse.m23);
      this.shader.uniform4f("inv3", this.inverse.m30, this.inverse.m31, this.inverse.m32, this.inverse.m33);
      int active = 0;

      for (int i = 0; i < count; i++) {
         MoonLightVolume field = this.fields[i];
         if (field.lit) {
            if (field.dirty) {
               GL11.glTexSubImage2D(3553, 0, 0, i * 20, 400, 20, 6409, 5121, field.pixels);
               field.dirty = false;
            }

            this.shader.uniform4f("lights[" + active++ + "]", this.positions[3 * i], this.positions[3 * i + 1], this.positions[3 * i + 2], i);
         }
      }

      this.shader.uniform1i("count", active);
      GL11.glRectf(-1.0F, -1.0F, 1.0F, 1.0F);
   }
}
