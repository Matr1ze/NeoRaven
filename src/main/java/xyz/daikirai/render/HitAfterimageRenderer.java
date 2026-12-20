package xyz.daikirai.render;

import java.lang.reflect.Method;
import java.nio.FloatBuffer;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RendererLivingEntity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.MathHelper;
import net.minecraft.util.Vec3;
import net.minecraftforge.fml.relauncher.ReflectionHelper;
import org.apache.logging.log4j.LogManager;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import xyz.daikirai.gui.onyx.render.Shader;

public final class HitAfterimageRenderer {
   private static final float[] SCALES = new float[]{1.03F, 1.08F, 1.14F, 1.21F, 1.29F, 1.39F, 1.51F, 1.64F, 1.78F, 1.95F};
   private static final float[] ALPHAS = new float[]{0.3F, 0.255F, 0.215F, 0.18F, 0.15F, 0.125F, 0.103F, 0.084F, 0.066F, 0.05F};
   private static final Method PRE_RENDER = ReflectionHelper.findMethod(
      RendererLivingEntity.class, null, new String[]{"preRenderCallback", "func_77041_b"}, new Class[]{EntityLivingBase.class, float.class}
   );
   private final Set<Class<?>> failed = new HashSet<>();

   public void render(List<HitAfterimageSnapshot> images, float partial, long now, long lifetime, int rgb, float opacity) {
      if (!images.isEmpty() && !(opacity <= 0.0F)) {
         Minecraft mc = Minecraft.func_71410_x();
         Vec3 camera = WorldRenderState.camera(partial);
         this.renderAt(images, now, lifetime, rgb, opacity, camera);
      }
   }

   public void renderAt(List<HitAfterimageSnapshot> images, long now, long lifetime, int rgb, float opacity, Vec3 camera) {
      if (!images.isEmpty() && !(opacity <= 0.0F)) {
         Minecraft mc = Minecraft.func_71410_x();

         try (HitAfterimageRenderer.State state = new HitAfterimageRenderer.State()) {
            for (HitAfterimageSnapshot image : images) {
               if (!image.localPlayer || mc.field_71474_y.field_74320_O != 0) {
                  float alpha = image.alpha(now, lifetime) * opacity;
                  if (!(alpha <= 0.001F)) {
                     Render<?> render = mc.func_175598_ae().func_78713_a(image.entity);
                     if (render instanceof RendererLivingEntity && !this.failed.contains(render.getClass())) {
                        ModelBase model = ((RendererLivingEntity)render).func_177087_b();
                        if (model != null) {
                           try {
                              this.draw(image, camera, render, model, rgb, alpha);
                           } catch (Exception error) {
                              this.failed.add(render.getClass());
                              LogManager.getLogger("NeoRaven").warn("Hit Afterimage: unsupported renderer " + render.getClass().getName(), error);
                           }
                        }
                     }
                  }
               }
            }
         }
      }
   }

   private void draw(HitAfterimageSnapshot image, Vec3 camera, Render<?> render, ModelBase model, int rgb, float alpha) throws Exception {
      float swing = model.field_78095_p;
      boolean riding = model.field_78093_q;
      boolean child = model.field_78091_s;
      ModelBiped biped = model instanceof ModelBiped ? (ModelBiped)model : null;
      boolean sneak = biped != null && biped.field_78117_n;
      boolean bow = biped != null && biped.field_78118_o;
      model.field_78095_p = image.swing;
      model.field_78093_q = image.riding;
      model.field_78091_s = image.child;
      if (biped != null) {
         biped.field_78117_n = image.sneaking;
         biped.field_78118_o = false;
      }

      try {
         GL11.glColorMask(false, false, false, false);
         GL11.glDepthMask(true);
         GL11.glDisable(2884);
         this.pass(image, camera, render, model, 1.0F);
         GL11.glColorMask(true, true, true, true);
         GL11.glDepthMask(false);
         GL11.glEnable(2884);
         GL11.glCullFace(1029);
         WorldRenderState.color(rgb, alpha * 0.22F);
         this.pass(image, camera, render, model, 1.0F);
         GL11.glCullFace(1028);

         for (int i = 0; i < SCALES.length; i++) {
            float jitter = MathHelper.func_76126_a((image.entity.func_145782_y() + i) * 12.9898F) * 0.5F;
            WorldRenderState.color(rgb, alpha * ALPHAS[i] * (0.85F + 0.15F * (jitter + 1.0F)));
            this.pass(image, camera, render, model, SCALES[i]);
         }
      } finally {
         GL11.glColorMask(true, true, true, true);
         model.field_78095_p = swing;
         model.field_78093_q = riding;
         model.field_78091_s = child;
         if (biped != null) {
            biped.field_78117_n = sneak;
            biped.field_78118_o = bow;
         }
      }
   }

   private void pass(HitAfterimageSnapshot image, Vec3 camera, Render<?> render, ModelBase model, float scale) throws Exception {
      GlStateManager.func_179094_E();

      try {
         GlStateManager.func_179137_b(image.x - camera.field_72450_a, image.y - camera.field_72448_b, image.z - camera.field_72449_c);
         GlStateManager.func_179114_b(180.0F - image.bodyYaw, 0.0F, 1.0F, 0.0F);
         GlStateManager.func_179152_a(-1.0F, -1.0F, 1.0F);
         PRE_RENDER.invoke(render, image.entity, 0.0F);
         GlStateManager.func_179109_b(0.0F, -1.5078125F, 0.0F);
         GlStateManager.func_179152_a(scale, scale, scale);
         model.func_78088_a(image.entity, image.limbSwing, image.limbAmount, image.age, image.headYaw - image.bodyYaw, image.pitch, 0.0625F);
      } finally {
         GlStateManager.func_179121_F();
      }
   }

   private static final class State implements AutoCloseable {
      private final int active = GL11.glGetInteger(34016);
      private final int matrix = GL11.glGetInteger(2976);
      private final int program = OpenGlHelper.field_148824_g ? GL11.glGetInteger(35725) : 0;
      private final int src = GL11.glGetInteger(32969);
      private final int dst = GL11.glGetInteger(32968);
      private final int srcAlpha = GL11.glGetInteger(32971);
      private final int dstAlpha = GL11.glGetInteger(32970);
      private final int[] textures = new int[Math.max(1, Math.min(32, GL11.glGetInteger(34018)))];
      private final boolean[] enabled = new boolean[this.textures.length];
      private final FloatBuffer color = BufferUtils.createFloatBuffer(16);

      State() {
         GL11.glGetFloat(2816, this.color);
         GL11.glPushAttrib(1048575);

         for (int unit = 0; unit < this.textures.length; unit++) {
            OpenGlHelper.func_77473_a(OpenGlHelper.field_77478_a + unit);
            this.textures[unit] = GL11.glGetInteger(32873);
            this.enabled[unit] = GL11.glIsEnabled(3553);
            GL11.glDisable(3553);
         }

         activeTexture(OpenGlHelper.field_77478_a);
         GL11.glMatrixMode(5888);
         GlStateManager.func_179094_E();
         Shader.unbind();

         for (int cap : new int[]{2896, 2912, 3008, 2903, 3058, 32826}) {
            GL11.glDisable(cap);
         }

         GL11.glEnable(3042);
         OpenGlHelper.func_148821_a(770, 771, 1, 0);
         GL11.glEnable(2929);
         GL11.glDepthFunc(515);
      }

      @Override
      public void close() {
         GL11.glMatrixMode(5888);
         GlStateManager.func_179121_F();
         GlStateManager.func_179120_a(this.src, this.dst, this.srcAlpha, this.dstAlpha);
         GlStateManager.func_179117_G();
         GlStateManager.func_179131_c(this.color.get(0), this.color.get(1), this.color.get(2), this.color.get(3));

         for (int unit = 0; unit < this.textures.length; unit++) {
            GlStateManager.func_179138_g(OpenGlHelper.field_77478_a + unit);
            GL11.glBindTexture(3553, this.textures[unit]);
            GlStateManager.func_179144_i(this.textures[unit]);
            GlStateManager.func_179090_x();
            if (this.enabled[unit]) {
               GlStateManager.func_179098_w();
            }
         }

         GL11.glPopAttrib();
         if (OpenGlHelper.field_148824_g) {
            OpenGlHelper.func_153161_d(this.program);
         }

         activeTexture(this.active);
         GL11.glMatrixMode(this.matrix);
      }

      private static void activeTexture(int unit) {
         GlStateManager.func_179138_g(unit == OpenGlHelper.field_77478_a ? OpenGlHelper.field_77476_b : OpenGlHelper.field_77478_a);
         GlStateManager.func_179138_g(unit);
      }
   }
}
