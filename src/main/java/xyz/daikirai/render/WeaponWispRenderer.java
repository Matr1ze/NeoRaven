package xyz.daikirai.render;

import java.awt.image.BufferedImage;
import java.nio.Buffer;
import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms.TransformType;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.resources.model.IBakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Vec3;
import net.minecraftforge.client.ForgeHooksClient;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL14;
import org.lwjgl.util.vector.Matrix4f;
import org.lwjgl.util.vector.Vector4f;
import xyz.daikirai.gui.onyx.render.Shader;

public final class WeaponWispRenderer {
   private final Matrix4f worldModel = new Matrix4f();
   private final Matrix4f worldProjection = new Matrix4f();
   private final Matrix4f inverseWorld = new Matrix4f();
   private final Matrix4f handModel = new Matrix4f();
   private final Matrix4f handProjection = new Matrix4f();
   private final Matrix4f combined = new Matrix4f();
   private final FloatBuffer matrix = BufferUtils.createFloatBuffer(16);
   private WispMotion.Point origin = new WispMotion.Point(0.0, 0.0, 0.0);
   private WispMotion.Point right = new WispMotion.Point(1.0, 0.0, 0.0);
   private WispMotion.Point up = new WispMotion.Point(0.0, 1.0, 0.0);
   private boolean worldValid;
   private boolean handValid;
   private DynamicTexture texture;

   public void resetView() {
      this.worldValid = this.handValid = false;
   }

   public void dispose() {
      if (this.texture != null) {
         this.texture.func_147631_c();
         this.texture = null;
      }

      this.resetView();
   }

   private void read(int name, Matrix4f target) {
      ((Buffer)this.matrix).clear();
      GL11.glGetFloat(name, this.matrix);
      ((Buffer)this.matrix).rewind();
      target.load(this.matrix);
   }

   public void captureWorld(float partial) {
      this.read(2982, this.worldModel);
      this.read(2983, this.worldProjection);
      Matrix4f.mul(this.worldProjection, this.worldModel, this.combined);
      this.worldValid = Matrix4f.invert(this.combined, this.inverseWorld) != null;
      Vec3 camera = WorldRenderState.camera(partial);
      this.origin = new WispMotion.Point(camera.field_72450_a, camera.field_72448_b, camera.field_72449_c);
      this.right = new WispMotion.Point(this.worldModel.m00, this.worldModel.m10, this.worldModel.m20).unit();
      this.up = new WispMotion.Point(this.worldModel.m01, this.worldModel.m11, this.worldModel.m21).unit();
   }

   public WispMotion.Point[] captureHand(double seconds, double speed, double radius) {
      this.read(2982, this.handModel);
      this.read(2983, this.handProjection);
      this.handValid = true;
      return this.mapHand(seconds, speed, radius, 0L);
   }

   public WispMotion.Point[] captureBlade(ItemStack stack, double seconds, double speed, double radius, long seed) {
      Minecraft mc = Minecraft.func_71410_x();
      this.read(2982, this.handModel);
      float scale = (float)Math.sqrt(
         this.handModel.m00 * this.handModel.m00 + this.handModel.m01 * this.handModel.m01 + this.handModel.m02 * this.handModel.m02
      );
      Matrix4f blade = new Matrix4f();
      GlStateManager.func_179094_E();

      try {
         if (mc.func_175599_af().func_175050_a(stack)) {
            GlStateManager.func_179152_a(2.0F, 2.0F, 2.0F);
         }

         IBakedModel model = mc.func_175599_af().func_175037_a().func_178089_a(stack);
         if (!model.func_177556_c()) {
            GlStateManager.func_179152_a(2.0F, 2.0F, 2.0F);
         }

         ModelResourceLocation variant = stack.func_77973_b().getModel(stack, mc.field_71439_g, mc.field_71439_g.func_71052_bv());
         if (variant != null) {
            model = mc.func_175599_af().func_175037_a().func_178083_a().func_174953_a(variant);
         }

         ForgeHooksClient.handleCameraTransforms(model, TransformType.FIRST_PERSON);
         GlStateManager.func_179152_a(0.5F, 0.5F, 0.5F);
         this.read(2982, blade);
      } finally {
         GlStateManager.func_179121_F();
      }

      this.handModel.setIdentity();
      this.handModel.m00 = this.handModel.m11 = this.handModel.m22 = scale;
      this.handModel.m30 = blade.m30;
      this.handModel.m31 = blade.m31;
      this.handModel.m32 = blade.m32;
      this.read(2983, this.handProjection);
      this.handValid = true;
      return this.mapHand(seconds, speed, radius, seed);
   }

   public WispMotion.Point[] mapHand(double seconds, double speed, double radius, long seed) {
      if (this.worldValid && this.handValid) {
         WispMotion.Point[] home = new WispMotion.Point[3];

         for (int i = 0; i < 3; i++) {
            WispMotion.Point p = WispMotion.weapon(i, seconds, speed, radius, seed);
            Vector4f eye = Matrix4f.transform(this.handModel, new Vector4f((float)p.x, (float)p.y, (float)p.z, 1.0F), null);
            Vector4f clip = Matrix4f.transform(this.handProjection, eye, null);
            Vector4f relative = Matrix4f.transform(this.inverseWorld, clip, null);
            if (Math.abs(relative.w) < 1.0E-8) {
               return null;
            }

            home[i] = new WispMotion.Point(
               this.origin.x + relative.x / relative.w, this.origin.y + relative.y / relative.w, this.origin.z + relative.z / relative.w
            );
         }

         return home;
      } else {
         return null;
      }
   }

   public void drawWorld(WispMotion motion, float partial, long now, double life, double size, int rgb, float alpha, boolean crossBody) {
      if (motion.points[0] != null && !(alpha <= 0.0F)) {
         List<WispMotion.Sample>[] trails = new List[3];

         for (int i = 0; i < 3; i++) {
            trails[i] = new ArrayList<>(motion.trails[i]);
            trails[i].add(new WispMotion.Sample(motion.points[i], now));
         }

         try (WeaponWispRenderer.State state = new WeaponWispRenderer.State(crossBody)) {
            this.bind();
            this.paint(motion.points, trails, this.origin, this.right, this.up, now, life, size, rgb, alpha);
         }
      }
   }

   public double handWorldSize(double size) {
      return this.handValid && this.worldValid ? size * 0.28 * Math.abs(this.handProjection.m00 / this.worldProjection.m00) : size;
   }

   public void drawHand(WispMotion motion, long now, double life, double size, int rgb, float alpha) {
      if (this.handValid && this.worldValid && motion.points[0] != null && !(alpha <= 0.0F)) {
         Matrix4f inverse = Matrix4f.invert(this.handProjection, null);
         if (inverse != null) {
            Matrix4f worldToHand = Matrix4f.mul(inverse, Matrix4f.mul(this.worldProjection, this.worldModel, null), null);
            WispMotion.Point[] heads = new WispMotion.Point[3];
            List<WispMotion.Sample>[] trails = new List[3];

            for (int i = 0; i < 3; i++) {
               trails[i] = new ArrayList<>(motion.trails[i].size() + 1);

               for (WispMotion.Sample sample : motion.trails[i]) {
                  trails[i].add(new WispMotion.Sample(this.handPoint(worldToHand, sample.point), sample.time));
               }

               heads[i] = this.handPoint(worldToHand, motion.points[i]);
               trails[i].add(new WispMotion.Sample(heads[i], now));
            }

            try (WeaponWispRenderer.State state = new WeaponWispRenderer.State(false)) {
               GL11.glLoadIdentity();
               this.bind();
               this.paint(
                  heads,
                  trails,
                  new WispMotion.Point(0.0, 0.0, 0.0),
                  new WispMotion.Point(1.0, 0.0, 0.0),
                  new WispMotion.Point(0.0, 1.0, 0.0),
                  now,
                  life,
                  size * 0.28,
                  rgb,
                  alpha
               );
            }
         }
      }
   }

   private WispMotion.Point handPoint(Matrix4f transform, WispMotion.Point point) {
      WispMotion.Point relative = point.minus(this.origin);
      Vector4f eye = Matrix4f.transform(transform, new Vector4f((float)relative.x, (float)relative.y, (float)relative.z, 1.0F), null);
      return new WispMotion.Point(eye.x / eye.w, eye.y / eye.w, eye.z / eye.w);
   }

   private void bind() {
      if (this.texture == null) {
         BufferedImage image = new BufferedImage(64, 64, 2);

         for (int y = 0; y < 64; y++) {
            for (int x = 0; x < 64; x++) {
               double dx = (x - 31.5) / 31.5;
               double dy = (y - 31.5) / 31.5;
               double r = dx * dx + dy * dy;
               double a = Math.max(0.0, (Math.exp(-r * 4.8) - Math.exp(-4.8)) / (1.0 - Math.exp(-4.8)));
               image.setRGB(x, y, Math.min(255, (int)Math.round(a * 255.0)) << 24 | 16777215);
            }
         }

         this.texture = new DynamicTexture(image);
      }

      GL11.glBindTexture(3553, this.texture.func_110552_b());
      GlStateManager.func_179144_i(this.texture.func_110552_b());
      GL11.glTexParameteri(3553, 10241, 9729);
      GL11.glTexParameteri(3553, 10240, 9729);
      GL11.glTexParameteri(3553, 10242, 33071);
      GL11.glTexParameteri(3553, 10243, 33071);
   }

   private void paint(
      WispMotion.Point[] heads,
      List<WispMotion.Sample>[] trails,
      WispMotion.Point origin,
      WispMotion.Point right,
      WispMotion.Point up,
      long now,
      double life,
      double size,
      int rgb,
      float alpha
   ) {
      WispMotion.Point view = right.cross(up).unit();
      int pale = WorldRenderState.mix(rgb, -1, 0.45);

      for (int i = 0; i < 3; i++) {
         ribbon(trails[i], origin, right, view, now, life, size * 2.4, rgb, alpha * 0.18);
         ribbon(trails[i], origin, right, view, now, life, size * 0.9, pale, alpha * 0.7);
         ribbon(trails[i], origin, right, view, now, life, size * 0.2, -1, alpha * 0.85);
      }

      for (WispMotion.Point head : heads) {
         quad(head, origin, right, up, size * 2.9, rgb, alpha * 0.58);
         quad(head, origin, right, up, size * 1.15, pale, alpha * 0.95);
         quad(head, origin, right, up, size * 0.48, -1, alpha);
      }
   }

   private static void ribbon(
      List<WispMotion.Sample> samples,
      WispMotion.Point origin,
      WispMotion.Point fallback,
      WispMotion.Point view,
      long now,
      double life,
      double width,
      int rgb,
      double alpha
   ) {
      if (samples.size() >= 2) {
         GL11.glBegin(5);

         for (int i = 0; i < samples.size(); i++) {
            WispMotion.Sample sample = samples.get(i);
            WispMotion.Point before = samples.get(Math.max(0, i - 1)).point;
            WispMotion.Point after = samples.get(Math.min(samples.size() - 1, i + 1)).point;
            double dx = after.x - before.x;
            double dy = after.y - before.y;
            double dz = after.z - before.z;
            double sx = view.y * dz - view.z * dy;
            double sy = view.z * dx - view.x * dz;
            double sz = view.x * dy - view.y * dx;
            double length = Math.sqrt(sx * sx + sy * sy + sz * sz);
            if (length < 1.0E-8) {
               sx = fallback.x;
               sy = fallback.y;
               sz = fallback.z;
               length = 1.0;
            }

            double remaining = Math.max(0.0, Math.min(1.0, 1.0 - (now - sample.time) / (life * 1.0E9)));
            double half = width * Math.pow(remaining, 0.8);
            double opacity = alpha * remaining * remaining;
            WorldRenderState.color(rgb, opacity);
            double x = sample.point.x - origin.x;
            double y = sample.point.y - origin.y;
            double z = sample.point.z - origin.z;
            vertex(x - sx / length * half, y - sy / length * half, z - sz / length * half, 0.0F, 0.5F);
            vertex(x + sx / length * half, y + sy / length * half, z + sz / length * half, 1.0F, 0.5F);
         }

         GL11.glEnd();
      }
   }

   private static void quad(WispMotion.Point p, WispMotion.Point origin, WispMotion.Point r, WispMotion.Point u, double size, int rgb, double alpha) {
      double x = p.x - origin.x;
      double y = p.y - origin.y;
      double z = p.z - origin.z;
      WorldRenderState.color(rgb, alpha);
      GL11.glBegin(7);
      vertex(x - r.x * size - u.x * size, y - r.y * size - u.y * size, z - r.z * size - u.z * size, 0.0F, 0.0F);
      vertex(x - r.x * size + u.x * size, y - r.y * size + u.y * size, z - r.z * size + u.z * size, 0.0F, 1.0F);
      vertex(x + r.x * size + u.x * size, y + r.y * size + u.y * size, z + r.z * size + u.z * size, 1.0F, 1.0F);
      vertex(x + r.x * size - u.x * size, y + r.y * size - u.y * size, z + r.z * size - u.z * size, 1.0F, 0.0F);
      GL11.glEnd();
   }

   private static void vertex(double x, double y, double z, float u, float v) {
      GL11.glTexCoord2f(u, v);
      GL11.glVertex3d(x, y, z);
   }

   private static final class State implements AutoCloseable {
      private final int active = GL11.glGetInteger(34016);
      private final int matrix = GL11.glGetInteger(2976);
      private final int program = OpenGlHelper.field_148824_g ? GL11.glGetInteger(35725) : 0;
      private final int src = GL11.glGetInteger(32969);
      private final int dst = GL11.glGetInteger(32968);
      private final int srcA = GL11.glGetInteger(32971);
      private final int dstA = GL11.glGetInteger(32970);
      private final int[] textures = new int[Math.max(1, Math.min(32, GL11.glGetInteger(34018)))];
      private final boolean[] enabled = new boolean[this.textures.length];
      private final FloatBuffer color = BufferUtils.createFloatBuffer(16);

      State(boolean crossBody) {
         GL11.glGetFloat(2816, this.color);
         GL11.glPushAttrib(1048575);

         for (int i = 0; i < this.textures.length; i++) {
            OpenGlHelper.func_77473_a(OpenGlHelper.field_77478_a + i);
            this.textures[i] = GL11.glGetInteger(32873);
            this.enabled[i] = GL11.glIsEnabled(3553);
            GL11.glDisable(3553);
         }

         active(OpenGlHelper.field_77478_a);
         GL11.glEnable(3553);
         GL11.glMatrixMode(5890);
         GL11.glPushMatrix();
         GL11.glLoadIdentity();
         GL11.glTexEnvi(8960, 8704, 8448);
         GL11.glMatrixMode(5888);
         GL11.glPushMatrix();
         Shader.unbind();

         for (int cap : new int[]{2912, 2896, 3008, 2884, 3058, 32826}) {
            GL11.glDisable(cap);
         }

         GL11.glEnable(3042);
         OpenGlHelper.func_148821_a(770, 1, 1, 1);
         GL14.glBlendEquation(32774);
         GL11.glDepthMask(false);
         GL11.glDepthFunc(515);
         if (crossBody) {
            GL11.glDisable(2929);
         } else {
            GL11.glEnable(2929);
         }

         GL11.glShadeModel(7425);
      }

      @Override
      public void close() {
         GL11.glMatrixMode(5888);
         GL11.glPopMatrix();
         active(OpenGlHelper.field_77478_a);
         GL11.glMatrixMode(5890);
         GL11.glPopMatrix();
         GlStateManager.func_179120_a(this.src, this.dst, this.srcA, this.dstA);
         GlStateManager.func_179117_G();
         GlStateManager.func_179131_c(this.color.get(0), this.color.get(1), this.color.get(2), this.color.get(3));

         for (int i = 0; i < this.textures.length; i++) {
            GlStateManager.func_179138_g(OpenGlHelper.field_77478_a + i);
            GL11.glBindTexture(3553, this.textures[i]);
            GlStateManager.func_179144_i(this.textures[i]);
            GlStateManager.func_179090_x();
            if (this.enabled[i]) {
               GlStateManager.func_179098_w();
            }
         }

         GL11.glPopAttrib();
         if (OpenGlHelper.field_148824_g) {
            OpenGlHelper.func_153161_d(this.program);
         }

         active(this.active);
         GL11.glMatrixMode(this.matrix);
      }

      private static void active(int unit) {
         GlStateManager.func_179138_g(unit == OpenGlHelper.field_77478_a ? OpenGlHelper.field_77476_b : OpenGlHelper.field_77478_a);
         GlStateManager.func_179138_g(unit);
      }
   }
}
