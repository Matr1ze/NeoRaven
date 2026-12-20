package xyz.daikirai.mixin.via.client;

import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.RenderPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.daikirai.via.modern.ViaElytraState;
import xyz.daikirai.via.modern.ViaSwimmingAnimation;
import xyz.daikirai.via.modern.ViaSwimmingVisuals;

@Mixin(RenderPlayer.class)
public abstract class MixinRenderPlayerSwimmingVia {
   @Inject(method = "rotateCorpse(Lnet/minecraft/client/entity/AbstractClientPlayer;FFF)V", at = @At("RETURN"), require = 1, expect = 1, allow = 1)
   private void boop$swimmingBody(AbstractClientPlayer player, float age, float yaw, float partial, CallbackInfo callback) {
      if (!ViaElytraState.flying(player)) {
         float amount = ViaSwimmingVisuals.amount(player, partial);
         if (!(amount <= 0.0F)) {
            float pitch = ViaSwimmingAnimation.lerp(partial, player.field_70127_C, player.field_70125_A);
            GlStateManager.func_179114_b(ViaSwimmingAnimation.bodyPitch(amount, pitch, player.func_70090_H()), 1.0F, 0.0F, 0.0F);
            if (ViaSwimmingVisuals.swimmingPose(player)) {
               GlStateManager.func_179109_b(0.0F, -1.0F, 0.3F);
            }
         }
      }
   }

   @Inject(method = "setModelVisibilities", at = @At("RETURN"), require = 1, expect = 1, allow = 1)
   private void boop$swimmingIsNotCrouching(AbstractClientPlayer player, CallbackInfo callback) {
      if (ViaSwimmingVisuals.swimmingPose(player)) {
         ((RenderPlayer)(Object)this).func_177087_b().field_78117_n = false;
      }
   }
}
