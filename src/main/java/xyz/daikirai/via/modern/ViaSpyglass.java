package xyz.daikirai.via.modern;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;

public final class ViaSpyglass {
   private static final ResourceLocation SCOPE = new ResourceLocation("boop:textures/modern/spyglass_scope.png");
   private static float scopeScale = 0.5F;
   private static long previousFrame;
   private static Object previousWorld;
   private static Object previousPlayer;

   private ViaSpyglass() {
   }

   public static boolean firstPerson(Minecraft mc) {
      return mc != null
         && mc.field_71441_e != null
         && mc.field_71439_g != null
         && mc.func_175606_aa() == mc.field_71439_g
         && mc.field_71474_y.field_74320_O == 0
         && !mc.field_71439_g.field_70128_L
         && !mc.field_71439_g.func_175149_v()
         && ViaOffhandBridge.active()
         && mc.field_71439_g.func_71039_bw()
         && ViaModernItemUsePhysics.isSpyglass(mc.field_71439_g.func_71011_bu())
         && ViaModernItemUsePhysics.sameSourceItem(
            mc.field_71439_g.func_71011_bu(),
            ViaOffhandState.using(mc.field_71439_g) ? ViaOffhandState.get(mc.field_71439_g) : mc.field_71439_g.func_70694_bm()
         );
   }

   public static void beginFrame(Minecraft mc) {
      long now = System.nanoTime();
      boolean reset = mc == null || previousWorld != mc.field_71441_e || previousPlayer != mc.field_71439_g;
      float delta = previousFrame != 0L && !reset ? (float)(now - previousFrame) / 5.0E7F : 0.0F;
      if (reset) {
         scopeScale = 0.5F;
      }

      if (mc != null) {
         previousWorld = mc.field_71441_e;
         previousPlayer = mc.field_71439_g;
      }

      previousFrame = now;
      scopeScale = animateScale(scopeScale, delta, firstPerson(mc));
   }

   static float animateScale(float scale, float deltaTicks, boolean scoping) {
      if (!scoping) {
         return 0.5F;
      }

      if (Float.isNaN(scale) || Float.isInfinite(scale)) {
         scale = 0.5F;
      }

      if (Float.isNaN(deltaTicks) || deltaTicks < 0.0F) {
         deltaTicks = 0.0F;
      }

      float fraction = Math.min(1.0F, 0.5F * deltaTicks);
      return scale + fraction * (1.125F - scale);
   }

   static int[] bounds(int width, int height, float scale) {
      int size = (int)(Math.min(width, height) * scale);
      int left = (width - size) / 2;
      int top = (height - size) / 2;
      return new int[]{left, top, left + size, top + size};
   }

   public static void render(ScaledResolution resolution) {
      Minecraft mc = Minecraft.func_71410_x();
      if (firstPerson(mc) && !mc.field_71474_y.field_74319_N) {
         int width = resolution.func_78326_a();
         int height = resolution.func_78328_b();
         int[] b = bounds(width, height, scopeScale);
         boolean depth = GL11.glIsEnabled(2929);
         boolean alpha = GL11.glIsEnabled(3008);
         boolean blend = GL11.glIsEnabled(3042);
         boolean mask = GL11.glGetBoolean(2930);
         int texture = GL11.glGetInteger(32873);
         int srcRgb = GL11.glGetInteger(32969);
         int dstRgb = GL11.glGetInteger(32968);
         int srcAlpha = GL11.glGetInteger(32971);
         int dstAlpha = GL11.glGetInteger(32970);

         try {
            GlStateManager.func_179097_i();
            GlStateManager.func_179132_a(false);
            GlStateManager.func_179118_c();
            GlStateManager.func_179147_l();
            GlStateManager.func_179120_a(770, 771, 1, 0);
            GlStateManager.func_179131_c(1.0F, 1.0F, 1.0F, 1.0F);
            mc.func_110434_K().func_110577_a(SCOPE);
            Tessellator tessellator = Tessellator.func_178181_a();
            WorldRenderer vertices = tessellator.func_178180_c();
            vertices.func_181668_a(7, DefaultVertexFormats.field_181707_g);
            vertices.func_181662_b(b[0], b[3], -90.0).func_181673_a(0.0, 1.0).func_181675_d();
            vertices.func_181662_b(b[2], b[3], -90.0).func_181673_a(1.0, 1.0).func_181675_d();
            vertices.func_181662_b(b[2], b[1], -90.0).func_181673_a(1.0, 0.0).func_181675_d();
            vertices.func_181662_b(b[0], b[1], -90.0).func_181673_a(0.0, 0.0).func_181675_d();
            tessellator.func_78381_a();
            if (b[1] > 0) {
               Gui.func_73734_a(0, 0, width, b[1], -16777216);
            }

            if (b[3] < height) {
               Gui.func_73734_a(0, b[3], width, height, -16777216);
            }

            if (b[0] > 0) {
               Gui.func_73734_a(0, Math.max(0, b[1]), b[0], Math.min(height, b[3]), -16777216);
            }

            if (b[2] < width) {
               Gui.func_73734_a(b[2], Math.max(0, b[1]), width, Math.min(height, b[3]), -16777216);
            }
         } finally {
            GlStateManager.func_179144_i(texture);
            GlStateManager.func_179120_a(srcRgb, dstRgb, srcAlpha, dstAlpha);
            if (depth) {
               GlStateManager.func_179126_j();
            } else {
               GlStateManager.func_179097_i();
            }

            if (alpha) {
               GlStateManager.func_179141_d();
            } else {
               GlStateManager.func_179118_c();
            }

            if (blend) {
               GlStateManager.func_179147_l();
            } else {
               GlStateManager.func_179084_k();
            }

            GlStateManager.func_179132_a(mask);
            GlStateManager.func_179131_c(1.0F, 1.0F, 1.0F, 1.0F);
         }
      }
   }
}
