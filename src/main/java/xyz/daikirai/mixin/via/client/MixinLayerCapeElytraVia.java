package xyz.daikirai.mixin.via.client;

import xyz.daikirai.via.modern.ViaElytraState;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.layers.LayerCape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LayerCape.class)
public abstract class MixinLayerCapeElytraVia {
    @Inject(method = "doRenderLayer(Lnet/minecraft/client/entity/AbstractClientPlayer;FFFFFFF)V", at = @At("HEAD"), cancellable = true, require = 1)
    private void neoraven$hideCapeUnderElytra(AbstractClientPlayer player, float limbSwing,
            float limbSwingAmount, float partialTicks, float age, float yaw, float pitch,
            float scale, CallbackInfo callback) {
        if (ViaElytraState.isElytra(player.getCurrentArmor(2))) callback.cancel();
    }
}
