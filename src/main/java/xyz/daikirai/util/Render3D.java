package xyz.daikirai.util;

import java.awt.Color;
import java.lang.reflect.Method;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ActiveRenderInfo;
import net.minecraft.client.renderer.EntityRenderer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderGlobal;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.Vec3;
import net.minecraftforge.fml.relauncher.ReflectionHelper;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.Display;
import org.lwjgl.opengl.GL11;
import org.lwjgl.util.glu.Project;
import xyz.daikirai.module.render.ExtendCameraModule;
import xyz.daikirai.module.setting.ButtonSetting;

public final class Render3D {
   private static final Minecraft mc = Minecraft.func_71410_x();
   public static final Frustum frustum = new Frustum();
   public static final double[] cameraPos = new double[3];
   private static final FloatBuffer modelView = BufferUtils.createFloatBuffer(16);
   private static final FloatBuffer projection = BufferUtils.createFloatBuffer(16);
   private static final IntBuffer viewport = BufferUtils.createIntBuffer(16);
   private static final FloatBuffer screen = BufferUtils.createFloatBuffer(3);
   private static Method setupCameraTransform;

   private Render3D() {
   }

   public static boolean showSelf(ButtonSetting setting) {
      return setting.isToggled()
         && mc.field_71439_g != null
         && mc.field_71439_g.func_70089_S()
         && mc.field_71474_y.field_74320_O != 0
         && !mc.field_71439_g.func_70608_bn();
   }

   public static void updateFrustum(float f) {
      Entity entity = mc.func_175606_aa();
      if (entity != null) {
         double d = entity.field_70142_S + (entity.field_70165_t - entity.field_70142_S) * f;
         double d2 = entity.field_70137_T + (entity.field_70163_u - entity.field_70137_T) * f;
         double d3 = entity.field_70136_U + (entity.field_70161_v - entity.field_70136_U) * f;
         frustum.func_78547_a(d, d2, d3);
      }
   }

   public static boolean isVisible(AxisAlignedBB bb) {
      return frustum.func_78546_a(bb);
   }

   public static boolean isVisible(Entity e) {
      return isVisible(e.func_174813_aQ());
   }

   public static boolean isVisible(double x, double y, double z, double x2, double y2, double z2) {
      return frustum.func_78548_b(x, y, z, x2, y2, z2);
   }

   public static float cameraYaw() {
      return (float)Math.atan2(ActiveRenderInfo.func_178807_f(), ActiveRenderInfo.func_178808_b());
   }

   public static float cameraPitch() {
      return (float)Math.acos(ActiveRenderInfo.func_178809_c());
   }

   public static void updateCameraPos() {
      RenderManager rm = mc.func_175598_ae();
      double d = rm.field_78730_l;
      double d2 = rm.field_78731_m + mc.field_71439_g.func_70047_e();
      double d3 = rm.field_78728_n;
      if (mc.field_71474_y.field_74320_O != 0) {
         float f = cameraYaw();
         float f2 = cameraPitch();
         double d4 = ExtendCameraModule.distance();
         double d5 = Math.cos(f2) * d4;
         d -= -Math.sin(f) * d5;
         d2 -= -Math.sin(f2) * d4;
         d3 -= Math.cos(f) * d5;
      }

      cameraPos[0] = d;
      cameraPos[1] = d2;
      cameraPos[2] = d3;
   }

   public static boolean setupCamera(float f) {
      try {
         if (setupCameraTransform == null) {
            setupCameraTransform = ReflectionHelper.findMethod(
               EntityRenderer.class, mc.field_71460_t, new String[]{"setupCameraTransform", "func_78479_a"}, new Class[]{float.class, int.class}
            );
         }

         setupCameraTransform.invoke(mc.field_71460_t, f, 0);
         return true;
      } catch (Exception ignored) {
         return false;
      }
   }

   public static void setupOverlay() {
      GlStateManager.func_179128_n(5889);
      GlStateManager.func_179096_D();
      GlStateManager.func_179130_a(0.0, RenderUtils.scaledWidthD, RenderUtils.scaledHeightD, 0.0, 1000.0, 3000.0);
      GlStateManager.func_179128_n(5888);
      GlStateManager.func_179096_D();
      GlStateManager.func_179109_b(0.0F, 0.0F, -2000.0F);
   }

   public static Vec3 project(double d, double d2, double d3, int scale, float f) {
      RenderManager rm = mc.func_175598_ae();
      d -= rm.field_78730_l;
      d2 -= rm.field_78731_m;
      d3 -= rm.field_78728_n;
      if (f != -1.0F) {
         setupCamera(f);
      }

      GL11.glGetFloat(2982, modelView);
      GL11.glGetFloat(2983, projection);
      GL11.glGetInteger(2978, viewport);
      Vec3 vec3 = null;
      if (Project.gluProject((float)d, (float)d2, (float)d3, modelView, projection, viewport, screen)) {
         vec3 = new Vec3(screen.get(0) / scale, (Display.getHeight() - screen.get(1)) / scale, screen.get(2));
      }

      setupOverlay();
      return vec3;
   }

   public static void filledBox(AxisAlignedBB a, float r, float g, float b, float alpha) {
      Tessellator t = Tessellator.func_178181_a();
      WorldRenderer w = t.func_178180_c();
      w.func_181668_a(7, DefaultVertexFormats.field_181706_f);
      double[][] v = new double[][]{
         {a.field_72340_a, a.field_72338_b, a.field_72339_c},
         {a.field_72340_a, a.field_72337_e, a.field_72339_c},
         {a.field_72336_d, a.field_72337_e, a.field_72339_c},
         {a.field_72336_d, a.field_72338_b, a.field_72339_c},
         {a.field_72340_a, a.field_72338_b, a.field_72334_f},
         {a.field_72336_d, a.field_72338_b, a.field_72334_f},
         {a.field_72336_d, a.field_72337_e, a.field_72334_f},
         {a.field_72340_a, a.field_72337_e, a.field_72334_f},
         {a.field_72340_a, a.field_72338_b, a.field_72339_c},
         {a.field_72340_a, a.field_72338_b, a.field_72334_f},
         {a.field_72340_a, a.field_72337_e, a.field_72334_f},
         {a.field_72340_a, a.field_72337_e, a.field_72339_c},
         {a.field_72336_d, a.field_72338_b, a.field_72339_c},
         {a.field_72336_d, a.field_72337_e, a.field_72339_c},
         {a.field_72336_d, a.field_72337_e, a.field_72334_f},
         {a.field_72336_d, a.field_72338_b, a.field_72334_f},
         {a.field_72340_a, a.field_72338_b, a.field_72339_c},
         {a.field_72336_d, a.field_72338_b, a.field_72339_c},
         {a.field_72336_d, a.field_72338_b, a.field_72334_f},
         {a.field_72340_a, a.field_72338_b, a.field_72334_f},
         {a.field_72340_a, a.field_72337_e, a.field_72339_c},
         {a.field_72340_a, a.field_72337_e, a.field_72334_f},
         {a.field_72336_d, a.field_72337_e, a.field_72334_f},
         {a.field_72336_d, a.field_72337_e, a.field_72339_c}
      };

      for (double[] p : v) {
         w.func_181662_b(p[0], p[1], p[2]).func_181666_a(r, g, b, alpha).func_181675_d();
      }

      t.func_78381_a();
   }

   public static void entityBox(Entity entity, int n, int n2, float f) {
      if (entity instanceof EntityLivingBase) {
         RenderManager rm = mc.func_175598_ae();
         double d4 = entity.field_70142_S + (entity.field_70165_t - entity.field_70142_S) * f - rm.field_78730_l;
         double d5 = entity.field_70137_T + (entity.field_70163_u - entity.field_70137_T) * f - rm.field_78731_m;
         double d6 = entity.field_70136_U + (entity.field_70161_v - entity.field_70136_U) * f - rm.field_78728_n;
         GlStateManager.func_179094_E();
         if (n == 3) {
            GL11.glTranslated(d4, d5 - 0.2, d6);
            GL11.glRotated(-rm.field_78735_i, 0.0, 1.0, 0.0);
            GlStateManager.func_179097_i();
            GL11.glScalef(0.03F, 0.03F, 0.03F);
            float f2 = 0.5F;
            RenderUtils.beginRect();
            RenderUtils.rawRect(-20.0F - f2, 75.0F, 20.0F + f2, 75.0F + f2, -15987700);
            RenderUtils.rawRect(-20.0F - f2, -1.0F - f2, 20.0F + f2, -1.0F, -15987700);
            RenderUtils.rawRect(-20.0F - f2, -1.0F, -20.0F, 75.0F, -15987700);
            RenderUtils.rawRect(20.0F + f2, -1.0F, 20.0F, 75.0F, -15987700);
            RenderUtils.endRect();
            f2 = 1.5F;
            if (n2 == 0) {
               int n4 = RenderUtils.rainbow(2L, 0L);
               int n5 = RenderUtils.rainbow(2L, 1000L);
               RenderUtils.gradientRect(-20.0F, -1.0F + f2, -20.0F + f2, 75.0F - f2, n4, n5);
               RenderUtils.gradientRect(20.0F, -1.0F + f2, 20.0F - f2, 75.0F - f2, n4, n5);
               RenderUtils.rect(-20.0F, 75.0F, 20.0F, 75.0F - f2, n4);
               RenderUtils.rect(-20.0F, -1.0F, 20.0F, -1.0F + f2, n5);
            } else {
               RenderUtils.rect(-20.0F, 75.0F, 20.0F, 75.0F - f2, n2);
               RenderUtils.rect(-20.0F, -1.0F, 20.0F, -1.0F + f2, n2);
               RenderUtils.rect(-20.0F, -1.0F + f2, -20.0F + f2, 75.0F - f2, n2);
               RenderUtils.rect(20.0F, -1.0F + f2, 20.0F - f2, 75.0F - f2, n2);
            }

            GlStateManager.func_179126_j();
         } else if (n == 4) {
            healthBar((EntityLivingBase)entity, d4, d5, d6);
         } else if (n == 6) {
            ring(d4, d5, d6, 0.7, 45, 1.5, n2, n2 == 0);
         } else {
            if (n2 == 0) {
               n2 = RenderUtils.rainbow(2L, 0L);
            }

            float a = (n2 >> 24 & 0xFF) / 255.0F;
            float r = (n2 >> 16 & 0xFF) / 255.0F;
            float g = (n2 >> 8 & 0xFF) / 255.0F;
            float b = (n2 & 0xFF) / 255.0F;
            if (n == 5) {
               GL11.glTranslated(d4, d5 - 0.2, d6);
               GL11.glRotated(-rm.field_78735_i, 0.0, 1.0, 0.0);
               GlStateManager.func_179097_i();
               GL11.glScalef(0.03F, 0.03F, 0.03F);
               circle(0.0, 95.0, 10.0, 3, Color.black.getRGB());

               for (int i = 0; i < 6; i++) {
                  circle(0.0, 95 + (10 - i), 3.0, 4, Color.black.getRGB());
               }

               for (int i = 0; i < 7; i++) {
                  circle(0.0, 95 + (10 - i), 2.0, 4, n2);
               }

               circle(0.0, 95.0, 8.0, 3, n2);
               GlStateManager.func_179126_j();
            } else {
               AxisAlignedBB bb = entity.func_174813_aQ().func_72314_b(0.1, 0.1, 0.1);
               AxisAlignedBB bb2 = new AxisAlignedBB(
                  bb.field_72340_a - entity.field_70165_t + d4,
                  bb.field_72338_b - entity.field_70163_u + d5,
                  bb.field_72339_c - entity.field_70161_v + d6,
                  bb.field_72336_d - entity.field_70165_t + d4,
                  bb.field_72337_e - entity.field_70163_u + d5,
                  bb.field_72334_f - entity.field_70161_v + d6
               );
               GL11.glBlendFunc(770, 771);
               GL11.glEnable(3042);
               GL11.glDisable(3553);
               GL11.glDisable(2929);
               GL11.glDepthMask(false);
               if (n == 1) {
                  GlStateManager.func_179131_c(r, g, b, a);
                  GL11.glEnable(2848);
                  GL11.glLineWidth(2.0F);
                  RenderGlobal.func_181561_a(bb2);
                  GL11.glDisable(2848);
               } else if (n == 2) {
                  filledBox(bb2, r, g, b, 0.37F);
               }

               RenderUtils.resetColor();
               GL11.glEnable(3553);
               GL11.glEnable(2929);
               GL11.glDepthMask(true);
               GL11.glDisable(3042);
            }
         }

         GlStateManager.func_179121_F();
      }
   }

   public static float barHeight(EntityLivingBase e) {
      return !(e.field_70131_O < 1.1) && !e.func_70631_g_() ? 70.0F : 40.0F;
   }

   public static void healthBar(EntityLivingBase e, double d, double d2, double d3) {
      GL11.glTranslated(d, d2 - 0.1, d3);
      GL11.glRotated(-mc.func_175598_ae().field_78735_i, 0.0, 1.0, 0.0);
      GlStateManager.func_179097_i();
      GL11.glScalef(0.03F, 0.03F, 0.03F);
      double d4 = e.func_110143_aJ() / e.func_110138_aP();
      if (d4 > 1.0) {
         d4 = 1.0;
      }

      float f = barHeight(e);
      float f2 = (float)(f * d4);
      int n = 21;
      if (e.func_70631_g_()) {
         n -= 5;
      }

      RenderUtils.beginRect();
      RenderUtils.rawRect(n, -1.0F, n + 4, f + 1.0F, -15987700);
      RenderUtils.rawRect(n + 1, f2, n + 3, f, -11974327);
      RenderUtils.rawRect(n + 1, 0.0F, n + 3, f2, Strings.healthColor(d4));
      RenderUtils.endRect();
      GlStateManager.func_179126_j();
   }

   public static void shadedBox(EntityLivingBase e, int n, float f) {
      RenderManager rm = mc.func_175598_ae();
      double d = e.field_70142_S + (e.field_70165_t - e.field_70142_S) * f - rm.field_78730_l;
      double d2 = e.field_70137_T + (e.field_70163_u - e.field_70137_T) * f - rm.field_78731_m;
      double d3 = e.field_70136_U + (e.field_70161_v - e.field_70136_U) * f - rm.field_78728_n;
      AxisAlignedBB bb = e.func_174813_aQ().func_72314_b(0.1, 0.1, 0.1);
      AxisAlignedBB bb3 = new AxisAlignedBB(
         bb.field_72340_a - e.field_70165_t + d,
         bb.field_72338_b - e.field_70163_u + d2,
         bb.field_72339_c - e.field_70161_v + d3,
         bb.field_72336_d - e.field_70165_t + d,
         bb.field_72337_e - e.field_70163_u + d2,
         bb.field_72334_f - e.field_70161_v + d3
      );
      GL11.glBlendFunc(770, 771);
      GL11.glEnable(3042);
      GL11.glDisable(3553);
      GL11.glDisable(2929);
      GL11.glDepthMask(false);
      float a = (n >> 24 & 0xFF) / 255.0F;
      float r = (n >> 16 & 0xFF) / 255.0F;
      float g = (n >> 8 & 0xFF) / 255.0F;
      float b = (n & 0xFF) / 255.0F;
      filledBox(bb3, r, g, b, a);
      RenderUtils.resetColor();
      GL11.glEnable(3553);
      GL11.glEnable(2929);
      GL11.glDepthMask(true);
      GL11.glDisable(3042);
   }

   public static void tracer(Entity e, float width, int n, float f) {
      RenderManager rm = mc.func_175598_ae();
      double d = e.field_70142_S + (e.field_70165_t - e.field_70142_S) * f - rm.field_78730_l;
      double d2 = e.func_70047_e() - 0.4 + e.field_70137_T + (e.field_70163_u - e.field_70137_T) * f - rm.field_78731_m;
      double d3 = e.field_70136_U + (e.field_70161_v - e.field_70136_U) * f - rm.field_78728_n;
      float a = (n >> 24 & 0xFF) / 255.0F;
      float r = (n >> 16 & 0xFF) / 255.0F;
      float g = (n >> 8 & 0xFF) / 255.0F;
      float b = (n & 0xFF) / 255.0F;
      GL11.glEnable(3042);
      GL11.glEnable(2848);
      GL11.glDisable(2929);
      GL11.glDisable(3553);
      GL11.glBlendFunc(770, 771);
      GL11.glLineWidth(width);
      GlStateManager.func_179131_c(r, g, b, a);
      GL11.glBegin(2);
      GL11.glVertex3d(0.0, mc.field_71439_g.func_70047_e(), 0.0);
      GL11.glVertex3d(d, d2, d3);
      GL11.glEnd();
      RenderUtils.resetColor();
      GL11.glEnable(3553);
      GL11.glEnable(2929);
      GL11.glDisable(2848);
      GL11.glDisable(3042);
   }

   public static void ring(double d, double d2, double d3, double d4, int n, double d5, int n2, boolean rainbow) {
      if (n >= 3) {
         float a = (n2 >> 24 & 0xFF) / 255.0F;
         float r = (n2 >> 16 & 0xFF) / 255.0F;
         float g = (n2 >> 8 & 0xFF) / 255.0F;
         float b = (n2 & 0xFF) / 255.0F;
         mc.field_71460_t.func_175072_h();
         GL11.glDisable(3553);
         GL11.glEnable(3042);
         GL11.glBlendFunc(770, 771);
         GL11.glDisable(2929);
         GL11.glEnable(2848);
         GL11.glDepthMask(false);
         GL11.glLineWidth((float)d5);
         if (!rainbow) {
            GlStateManager.func_179131_c(r, g, b, a);
         }

         GL11.glBegin(1);
         long l = 0L;
         long l2 = 15000L / n;
         long l3 = l2 / 2L;

         for (int i = 0; i < n * 2; i++) {
            if (rainbow) {
               if (i % 2 != 0) {
                  if (i == 47) {
                     l = l3;
                  }

                  l += l2;
               }

               int c = RenderUtils.rainbow(2L, l);
               GlStateManager.func_179124_c((c >> 16 & 0xFF) / 255.0F, (c >> 8 & 0xFF) / 255.0F, (c & 0xFF) / 255.0F);
            }

            double d7 = (Math.PI * 2) * i / n + Math.toRadians(180.0);
            GL11.glVertex3d(d + Math.cos(d7) * d4, d2, d3 + Math.sin(d7) * d4);
         }

         GL11.glEnd();
         RenderUtils.resetColor();
         GL11.glDepthMask(true);
         GL11.glDisable(2848);
         GL11.glEnable(2929);
         GL11.glDisable(3042);
         GL11.glEnable(3553);
         mc.field_71460_t.func_180436_i();
      }
   }

   public static void circle(double d, double d2, double d3, int n, int n2) {
      if (n >= 3) {
         float a = (n2 >> 24 & 0xFF) / 255.0F;
         float r = (n2 >> 16 & 0xFF) / 255.0F;
         float g = (n2 >> 8 & 0xFF) / 255.0F;
         float b = (n2 & 0xFF) / 255.0F;
         Tessellator t = Tessellator.func_178181_a();
         WorldRenderer w = t.func_178180_c();
         GlStateManager.func_179147_l();
         GlStateManager.func_179090_x();
         GlStateManager.func_179120_a(770, 771, 1, 0);
         GlStateManager.func_179131_c(r, g, b, a);
         double d4 = Math.toRadians(180.0);
         w.func_181668_a(6, DefaultVertexFormats.field_181705_e);

         for (int i = 0; i < n; i++) {
            double d5 = (Math.PI * 2) * i / n + d4;
            w.func_181662_b(d + Math.sin(d5) * d3, d2 + Math.cos(d5) * d3, 0.0).func_181675_d();
         }

         t.func_78381_a();
         RenderUtils.resetColor();
         GlStateManager.func_179098_w();
         GlStateManager.func_179084_k();
      }
   }

   public static void beam(double d, double d2, double d3, double d4, double d5, int n, float f) {
      RenderManager rm = mc.func_175598_ae();
      d -= rm.field_78730_l;
      d2 -= rm.field_78731_m;
      d3 -= rm.field_78728_n;
      Tessellator t = Tessellator.func_178181_a();
      WorldRenderer w = t.func_178180_c();
      GlStateManager.func_179090_x();
      GlStateManager.func_179147_l();
      GlStateManager.func_179129_p();
      GlStateManager.func_179132_a(false);
      GlStateManager.func_179120_a(770, 771, 1, 0);
      float r = (n >> 16 & 0xFF) / 255.0F;
      float g = (n >> 8 & 0xFF) / 255.0F;
      float b = (n & 0xFF) / 255.0F;
      double d6 = 0.0;
      double d7 = d4;
      double d8 = d + 0.5 - d5;
      double d9 = d + 0.5 + d5;
      double d10 = d3 + 0.5 - d5;
      double d11 = d3 + 0.5 + d5;
      w.func_181668_a(7, DefaultVertexFormats.field_181706_f);
      w.func_181662_b(d8, d2 + d7, d10).func_181666_a(r, g, b, f).func_181675_d();
      w.func_181662_b(d8, d2 + d6, d10).func_181666_a(r, g, b, f).func_181675_d();
      w.func_181662_b(d9, d2 + d6, d10).func_181666_a(r, g, b, f).func_181675_d();
      w.func_181662_b(d9, d2 + d7, d10).func_181666_a(r, g, b, f).func_181675_d();
      w.func_181662_b(d9, d2 + d7, d11).func_181666_a(r, g, b, f).func_181675_d();
      w.func_181662_b(d9, d2 + d6, d11).func_181666_a(r, g, b, f).func_181675_d();
      w.func_181662_b(d8, d2 + d6, d11).func_181666_a(r, g, b, f).func_181675_d();
      w.func_181662_b(d8, d2 + d7, d11).func_181666_a(r, g, b, f).func_181675_d();
      w.func_181662_b(d8, d2 + d7, d11).func_181666_a(r, g, b, f).func_181675_d();
      w.func_181662_b(d8, d2 + d6, d11).func_181666_a(r, g, b, f).func_181675_d();
      w.func_181662_b(d8, d2 + d6, d10).func_181666_a(r, g, b, f).func_181675_d();
      w.func_181662_b(d8, d2 + d7, d10).func_181666_a(r, g, b, f).func_181675_d();
      w.func_181662_b(d9, d2 + d7, d10).func_181666_a(r, g, b, f).func_181675_d();
      w.func_181662_b(d9, d2 + d6, d10).func_181666_a(r, g, b, f).func_181675_d();
      w.func_181662_b(d9, d2 + d6, d11).func_181666_a(r, g, b, f).func_181675_d();
      w.func_181662_b(d9, d2 + d7, d11).func_181666_a(r, g, b, f).func_181675_d();
      t.func_78381_a();
      GlStateManager.func_179132_a(true);
      GlStateManager.func_179089_o();
      GlStateManager.func_179084_k();
      GlStateManager.func_179098_w();
   }

   public static void blockBox(int n, int n2, int n3, float f, float f2, float f3, float f4, float f5, float f6, int n4, boolean outline, boolean shade) {
      RenderManager rm = mc.func_175598_ae();
      double d = n - rm.field_78730_l;
      double d2 = n2 - rm.field_78731_m;
      double d3 = n3 - rm.field_78728_n;
      GL11.glBlendFunc(770, 771);
      GL11.glEnable(3042);
      GL11.glDisable(3553);
      GL11.glDisable(2929);
      GL11.glDepthMask(false);
      float a = (n4 >> 24 & 0xFF) / 255.0F;
      float r = (n4 >> 16 & 0xFF) / 255.0F;
      float g = (n4 >> 8 & 0xFF) / 255.0F;
      float b = (n4 & 0xFF) / 255.0F;
      AxisAlignedBB bb = new AxisAlignedBB(d + f, d2 + f2, d3 + f3, d + f4, d2 + f5, d3 + f6);
      if (outline) {
         GlStateManager.func_179131_c(r, g, b, a);
         GL11.glEnable(2848);
         GL11.glLineWidth(2.0F);
         RenderGlobal.func_181561_a(bb);
         GL11.glDisable(2848);
      }

      if (shade) {
         filledBox(bb, r, g, b, 0.42F);
      }

      RenderUtils.resetColor();
      GL11.glEnable(3553);
      GL11.glEnable(2929);
      GL11.glDepthMask(true);
      GL11.glDisable(3042);
   }

   public static void block(BlockPos pos, int n, boolean outline, boolean shade) {
      blockBox(pos.func_177958_n(), pos.func_177956_o(), pos.func_177952_p(), 0.0F, 0.0F, 0.0F, 1.0F, 1.0F, 1.0F, n, outline, shade);
   }

   public static void face(BlockPos pos, EnumFacing facing, int n, boolean outline, boolean shade) {
      float f = 0.0F;
      float f2 = 0.0F;
      float f3 = 0.0F;
      float f4 = 1.0F;
      float f5 = 1.0F;
      float f6 = 1.0F;
      switch (facing.ordinal() + 1) {
         case 1:
            f5 = 0.0F;
            break;
         case 2:
            f2 = 1.0F;
            break;
         case 3:
            f6 = 0.0F;
            break;
         case 4:
            f3 = 1.0F;
            break;
         case 5:
            f4 = 0.0F;
            break;
         case 6:
            f = 1.0F;
      }

      blockBox(pos.func_177958_n(), pos.func_177956_o(), pos.func_177952_p(), f, f2, f3, f4, f5, f6, n, outline, shade);
   }

   public static void color(int n) {
      RenderUtils.setColor(n);
   }
}
