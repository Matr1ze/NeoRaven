package xyz.daikirai.render.furiah.render;

import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;

public final class RenderState {
   private static int depth;
   private static boolean throughWalls;

   private RenderState() {
   }

   public static void begin(boolean throughWalls) {
      if (depth++ <= 0) {
         RenderState.throughWalls = throughWalls;
         apply();
      }
   }

   public static void suspend() {
      if (depth > 0) {
         Vfx.flush();
         restore();
      }
   }

   public static void resume() {
      if (depth > 0) {
         apply();
      }
   }

   private static void apply() {
      GlStateManager.func_179138_g(OpenGlHelper.field_77476_b);
      GlStateManager.func_179090_x();
      GlStateManager.func_179138_g(OpenGlHelper.field_77478_a);
      GlStateManager.func_179140_f();
      GlStateManager.func_179106_n();
      GlStateManager.func_179118_c();
      GlStateManager.func_179147_l();
      GlStateManager.func_179098_w();
      GlStateManager.func_179126_j();
      GlStateManager.func_179143_c(throughWalls ? 519 : 515);
      GlStateManager.func_179129_p();
      GlStateManager.func_179103_j(7425);
      additive();
      Vfx.resetTextureBinding();
   }

   public static void end() {
      if (depth != 0 && --depth <= 0) {
         Vfx.flush();
         restore();
      }
   }

   private static void restore() {
      GlStateManager.func_179113_r();
      GlStateManager.func_179136_a(0.0F, 0.0F);
      GlStateManager.func_179132_a(true);
      GlStateManager.func_179143_c(515);
      GlStateManager.func_179126_j();
      GlStateManager.func_179089_o();
      GlStateManager.func_179120_a(770, 771, 1, 0);
      GlStateManager.func_179084_k();
      GlStateManager.func_179141_d();
      GlStateManager.func_179092_a(516, 0.1F);
      GlStateManager.func_179103_j(7424);
      GlStateManager.func_179098_w();
      GlStateManager.func_179117_G();
      GlStateManager.func_179131_c(1.0F, 1.0F, 1.0F, 1.0F);
   }

   public static void additive() {
      Vfx.flush();
      GlStateManager.func_179120_a(770, 1, 1, 771);
      GlStateManager.func_179132_a(false);
   }

   public static void translucent(boolean writeDepth) {
      Vfx.flush();
      GlStateManager.func_179120_a(770, 771, 1, 771);
      GlStateManager.func_179132_a(writeDepth && !throughWalls);
   }

   public static void decal(boolean on) {
      Vfx.flush();
      if (on) {
         GlStateManager.func_179088_q();
         GlStateManager.func_179136_a(-2.0F, -8.0F);
      } else {
         GlStateManager.func_179113_r();
         GlStateManager.func_179136_a(0.0F, 0.0F);
      }
   }
}
