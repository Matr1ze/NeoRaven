package xyz.daikirai.via.modern;

import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.RenderPlayer;
import net.minecraft.client.renderer.entity.layers.LayerRenderer;
import net.minecraft.entity.player.EnumPlayerModelParts;
import net.minecraft.util.ResourceLocation;

public final class ViaElytraLayer implements LayerRenderer<AbstractClientPlayer> {
   private static final ResourceLocation TEXTURE = new ResourceLocation("textures/entity/equipment/wings/elytra.png");
   private final RenderPlayer renderer;
   private final ViaElytraLayer.Wings model = new ViaElytraLayer.Wings();

   public ViaElytraLayer(RenderPlayer renderer) {
      this.renderer = renderer;
   }

   public void doRenderLayer(AbstractClientPlayer player, float limb, float amount, float partial, float age, float yaw, float pitch, float scale) {
      if (ViaElytraState.isElytra(player.func_82169_q(2)) && !player.func_82150_aj()) {
         GlStateManager.func_179094_E();

         try {
            GlStateManager.func_179131_c(1.0F, 1.0F, 1.0F, 1.0F);
            ResourceLocation cape = player.func_175148_a(EnumPlayerModelParts.CAPE) ? player.func_110303_q() : null;
            this.renderer.func_110776_a(cape != null ? cape : TEXTURE);
            GlStateManager.func_179109_b(0.0F, 0.0F, 0.125F);
            ViaElytraAnimation animation = ViaElytraState.animation(player);
            float x = animation == null ? (float) (Math.PI / 12) : animation.wingX(partial);
            float y = animation == null ? 0.0F : animation.wingY(partial);
            float z = animation == null ? (float) (-Math.PI / 12) : animation.wingZ(partial);
            this.model.left.field_78797_d = player.func_70093_af() && !ViaElytraState.flying(player) ? 3.0F : 0.0F;
            this.model.right.field_78797_d = this.model.left.field_78797_d;
            this.model.left.field_78795_f = this.model.right.field_78795_f = x;
            this.model.left.field_78796_g = y;
            this.model.right.field_78796_g = -y;
            this.model.left.field_78808_h = z;
            this.model.right.field_78808_h = -z;
            this.model.left.func_78785_a(scale);
            this.model.right.func_78785_a(scale);
         } finally {
            GlStateManager.func_179121_F();
         }
      }
   }

   @Override
   public void func_177141_a(AbstractClientPlayer player, float limb, float amount, float partial, float age, float yaw, float pitch, float scale) {
      this.doRenderLayer(player, limb, amount, partial, age, yaw, pitch, scale);
   }

   public boolean func_177142_b() {
      return false;
   }

   private static final class Wings extends ModelBase {
      final ModelRenderer left;
      final ModelRenderer right;

      Wings() {
         this.field_78090_t = 64;
         this.field_78089_u = 32;
         this.left = new ModelRenderer(this, 22, 0);
         this.left.func_78790_a(-10.0F, 0.0F, 0.0F, 10, 20, 2, 1.0F);
         this.left.func_78793_a(5.0F, 0.0F, 0.0F);
         this.right = new ModelRenderer(this, 22, 0);
         this.right.field_78809_i = true;
         this.right.func_78790_a(0.0F, 0.0F, 0.0F, 10, 20, 2, 1.0F);
         this.right.func_78793_a(-5.0F, 0.0F, 0.0F);
      }
   }
}
