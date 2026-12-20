package xyz.daikirai.render;

import java.nio.Buffer;
import java.nio.FloatBuffer;
import java.util.ArrayDeque;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.util.Vec3;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import xyz.daikirai.gui.onyx.render.Shader;
import xyz.daikirai.module.render.ProjectileEffectsModule;

public final class ProjectileEffectsRenderer {
   private final FloatBuffer modelView = BufferUtils.createFloatBuffer(16);
   private Shader ribbon;
   private Shader flare;
   private Shader marker;
   private Vec3 camera;
   private Vec3 right;
   private Vec3 up;
   private Vec3 look;

   public void begin() {
      if (this.ribbon == null) {
         this.ribbon = Shader.load("gemini_trajectory_ribbon", "gemini_projectile");
         this.flare = Shader.load("gemini_projectile_flare", "gemini_projectile");
         this.marker = Shader.load("gemini_trajectory_landing", "gemini_projectile");
      }

      RenderManager manager = Minecraft.func_71410_x().func_175598_ae();
      this.camera = new Vec3(manager.field_78730_l, manager.field_78731_m, manager.field_78728_n);
      ((Buffer)this.modelView).clear();
      GL11.glGetFloat(2982, this.modelView);
      this.right = new Vec3(this.modelView.get(0), this.modelView.get(4), this.modelView.get(8)).func_72432_b();
      this.up = new Vec3(this.modelView.get(1), this.modelView.get(5), this.modelView.get(9)).func_72432_b();
      this.look = this.right.func_72431_c(this.up);
      GL11.glBlendFunc(770, 1);
   }

   public void trail(ArrayDeque<ProjectileEffectsModule.Point> points, Vec3 head, int id, int rgb, double now, double lifetime, double width, boolean sparks) {
      int count = points.size();
      if (count >= 2) {
         if (width > 0.0 && this.ribbon.valid()) {
            this.ribbon.use();
            this.strip(points, head, rgb, now, lifetime, width * 3.65, 0.297);
            this.strip(points, head, rgb, now, lifetime, width, 1.0);
         }

         if (sparks) {
            int index = 0;

            for (ProjectileEffectsModule.Point point : points) {
               if (index % 6 == Math.floorMod(id, 6) && index < count - 1) {
                  double flicker = 0.65 + 0.35 * Math.sin(now * 12.0 + index * 2.17);
                  this.flare(point.position, 0.095 * flicker, rgb, opacity(point, now, lifetime, index, count), now + index);
               }

               index++;
            }
         }
      }
   }

   private static double opacity(ProjectileEffectsModule.Point point, double now, double lifetime, int index, int count) {
      return Math.max(0.0, 1.0 - (now - point.time) / lifetime) * (index + 1) / count * 0.88;
   }

   private void strip(ArrayDeque<ProjectileEffectsModule.Point> points, Vec3 head, int rgb, double now, double lifetime, double width, double intensity) {
      int count = points.size();
      int index = 0;
      Vec3 previous = null;
      double previousAlpha = 0.0;
      double phase = now * 0.55 % 4096.0;
      GL11.glBegin(7);

      for (ProjectileEffectsModule.Point point : points) {
         Vec3 current = (head != null && index == count - 1 ? head : point.position).func_178788_d(this.camera);
         double alpha = opacity(point, now, lifetime, index, count) * intensity;
         if (previous != null && previous.func_72436_e(current) > 1.0E-10) {
            Vec3 side = current.func_178788_d(previous).func_72431_c(this.look).func_72432_b();
            if (side.func_72433_c() < 0.001) {
               side = this.right;
            }

            double t0 = (index - 1.0) / (count - 1);
            double t1 = (double)index / (count - 1);
            double w0 = width * (0.22 + 0.78 * t0);
            double w1 = width * (0.22 + 0.78 * t1);
            WorldRenderState.color(rgb, previousAlpha);
            edge(previous, side, -w0, t0 * 5.0 - phase, -1.0);
            edge(previous, side, w0, t0 * 5.0 - phase, 1.0);
            WorldRenderState.color(rgb, alpha);
            edge(current, side, w1, t1 * 5.0 - phase, 1.0);
            edge(current, side, -w1, t1 * 5.0 - phase, -1.0);
         }

         previous = current;
         previousAlpha = alpha;
         index++;
      }

      GL11.glEnd();
   }

   private static void edge(Vec3 center, Vec3 side, double width, double u, double v) {
      GL11.glTexCoord2d(u, v);
      GL11.glVertex3d(
         center.field_72450_a + side.field_72450_a * width,
         center.field_72448_b + side.field_72448_b * width,
         center.field_72449_c + side.field_72449_c * width
      );
   }

   public void flare(Vec3 position, double size, int rgb, double alpha, double time) {
      this.billboard(this.flare, position, size, rgb, alpha, time, 0);
   }

   public void impact(Vec3 position, double size, int rgb, double alpha, double time) {
      this.billboard(this.marker, position, size, rgb, alpha, time, 2);
      this.flare(position, size * 0.72, rgb, alpha * 0.75, time);
   }

   private void billboard(Shader shader, Vec3 position, double size, int rgb, double alpha, double time, int style) {
      if (shader.valid() && !(alpha <= 0.0)) {
         Vec3 center = position.func_178788_d(this.camera);
         double cos = Math.cos(time * 0.28) * size;
         double sin = Math.sin(time * 0.28) * size;
         Vec3 horizontal = this.combine(cos, sin);
         Vec3 vertical = this.combine(-sin, cos);
         Vec3 bottom = center.func_178788_d(vertical);
         Vec3 top = center.func_178787_e(vertical);
         shader.use();
         WorldRenderState.color(rgb, alpha);
         GL11.glBegin(7);
         edge(bottom, horizontal, -1.0, style, 0.0);
         edge(top, horizontal, -1.0, style, 1.0);
         edge(top, horizontal, 1.0, style + 0.999, 1.0);
         edge(bottom, horizontal, 1.0, style + 0.999, 0.0);
         GL11.glEnd();
      }
   }

   private Vec3 combine(double x, double y) {
      return new Vec3(
         this.right.field_72450_a * x + this.up.field_72450_a * y,
         this.right.field_72448_b * x + this.up.field_72448_b * y,
         this.right.field_72449_c * x + this.up.field_72449_c * y
      );
   }
}
