package xyz.daikirai.client;

import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.RenderPlayer;
import net.minecraft.entity.player.EnumPlayerModelParts;
import net.minecraft.util.MathHelper;
import net.minecraft.util.ResourceLocation;
import xyz.daikirai.module.SettingsModule;
import xyz.daikirai.util.RotationManager;

public final class CapeLayer {
   private CapeLayer() {
   }

   public static void render(RenderPlayer renderPlayer, AbstractClientPlayer player, float partialTicks) {
      if (player.func_152122_n() && !player.func_82150_aj()) {
         ResourceLocation rl = null;
         if (player.func_175144_cb() && SettingsModule.cape != SettingsModule.Cape.None) {
            rl = SettingsModule.cape.texture;
         }

         if (rl != null || player.func_175148_a(EnumPlayerModelParts.CAPE) && (rl = player.func_110303_q()) != null) {
            draw(rl, renderPlayer, player, partialTicks);
         }
      }
   }

   public static void draw(ResourceLocation rl, RenderPlayer renderPlayer, AbstractClientPlayer p, float f) {
      GlStateManager.func_179131_c(1.0F, 1.0F, 1.0F, 1.0F);
      renderPlayer.func_110776_a(rl);
      GlStateManager.func_179094_E();
      if (renderPlayer.func_177087_b().field_78091_s) {
         GlStateManager.func_179152_a(0.5F, 0.5F, 0.5F);
         GlStateManager.func_179109_b(0.0F, 1.5F, 0.0F);
      }

      boolean sneaking = p.func_70093_af();
      if (sneaking) {
         GlStateManager.func_179109_b(0.0F, 0.145F, 0.11F);
      } else {
         GlStateManager.func_179109_b(0.0F, 0.0F, 0.125F);
      }

      GlStateManager.func_179140_f();
      double d = p.field_71091_bM + (p.field_71094_bP - p.field_71091_bM) * f - (p.field_70169_q + (p.field_70165_t - p.field_70169_q) * f);
      double d2 = p.field_71096_bN + (p.field_71095_bQ - p.field_71096_bN) * f - (p.field_70167_r + (p.field_70163_u - p.field_70167_r) * f);
      double d3 = p.field_71097_bO + (p.field_71085_bR - p.field_71097_bO) * f - (p.field_70166_s + (p.field_70161_v - p.field_70166_s) * f);
      float yaw = RotationManager.rotating ? p.field_70761_aq : p.field_70760_ar + (p.field_70761_aq - p.field_70760_ar) * f;
      float var20;
      double d4 = MathHelper.func_76126_a(var20 = yaw * (float) (Math.PI / 180.0));
      double d5 = -MathHelper.func_76134_b(var20);
      float f3 = MathHelper.func_76131_a((float)d2 * 10.0F, -6.0F, 32.0F);
      float f4 = (float)(d * d4 + d3 * d5) * 100.0F;
      float f5 = (float)(d * d5 - d3 * d4) * 100.0F;
      if (f4 < 0.0F) {
         f4 = 0.0F;
      } else if (f4 > 165.0F) {
         f4 = 165.0F;
      }

      float f6 = p.field_71107_bF + (p.field_71109_bG - p.field_71107_bF) * f;
      f3 += MathHelper.func_76126_a((p.field_70141_P + (p.field_70140_Q - p.field_70141_P) * f) * 6.0F) * 32.0F * f6;
      if (sneaking) {
         f3 += 25.0F;
      }

      GlStateManager.func_179114_b(6.0F + f4 / 2.0F + f3, 1.0F, 0.0F, 0.0F);
      GlStateManager.func_179114_b(f5 / 2.0F, 0.0F, 0.0F, 1.0F);
      GlStateManager.func_179114_b(-f5 / 2.0F, 0.0F, 1.0F, 0.0F);
      GlStateManager.func_179114_b(180.0F, 0.0F, 1.0F, 0.0F);
      renderPlayer.func_177087_b().func_178728_c(0.0625F);
      GlStateManager.func_179145_e();
      GlStateManager.func_179121_F();
   }
}
