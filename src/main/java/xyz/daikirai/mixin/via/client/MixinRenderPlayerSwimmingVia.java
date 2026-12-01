package xyz.daikirai.mixin.via.client;

import xyz.daikirai.via.modern.ViaElytraState;
import xyz.daikirai.via.modern.ViaSwimmingAnimation;
import xyz.daikirai.via.modern.ViaSwimmingVisuals;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.RenderPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(RenderPlayer.class)
public abstract class MixinRenderPlayerSwimmingVia {
    @Inject(method = "rotateCorpse(Lnet/minecraft/client/entity/AbstractClientPlayer;FFF)V",
            at = @At("RETURN"), require = 1, expect = 1, allow = 1)
    private void boop$swimmingBody(AbstractClientPlayer player, float age, float yaw, float partial, CallbackInfo callback) {
        if (ViaElytraState.flying(player)) return;
        float amount = ViaSwimmingVisuals.amount(player, partial);
        if (amount <= 0F) return;
        float pitch = ViaSwimmingAnimation.lerp(partial, player.prevRotationPitch, player.rotationPitch);
        GlStateManager.rotate(ViaSwimmingAnimation.bodyPitch(amount, pitch, player.isInWater()), 1F, 0F, 0F);
        if (ViaSwimmingVisuals.swimmingPose(player)) GlStateManager.translate(0F, -1F, .3F);
    }
    @Inject(method = "setModelVisibilities", at = @At("RETURN"), require = 1, expect = 1, allow = 1)
    private void boop$swimmingIsNotCrouching(AbstractClientPlayer player, CallbackInfo callback) {
        if (ViaSwimmingVisuals.swimmingPose(player)) ((RenderPlayer)(Object)this).getMainModel().isSneak = false;
    }
}
