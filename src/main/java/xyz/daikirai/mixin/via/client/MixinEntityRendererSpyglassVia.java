package xyz.daikirai.mixin.via.client;

import xyz.daikirai.via.modern.ViaSpyglass;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.renderer.EntityRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EntityRenderer.class)
public abstract class MixinEntityRendererSpyglassVia {
    @Shadow private Minecraft mc;

    @Inject(method = "updateCameraAndRender", at = @At("HEAD"), require = 1)
    private void boop$spyglassFrame(float partialTicks, long finishTimeNano, CallbackInfo callback) {
        ViaSpyglass.beginFrame(mc);
    }

    @Redirect(method = "updateFovModifierHand", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/entity/AbstractClientPlayer;getFovModifier()F"),
            require = 1, expect = 1, allow = 1)
    private float boop$spyglassFov(AbstractClientPlayer player) {
        // Replace the movement modifier, rather than multiplying sprint/flying FOV again.
        // The existing native tick interpolation and world-only FOV application stay intact.
        return ViaSpyglass.firstPerson(mc) ? .1F : player.getFovModifier();
    }

    @ModifyConstant(method = "updateCameraAndRender", constant = @Constant(floatValue = 8F),
            require = 1, expect = 1, allow = 1)
    private float boop$spyglassSensitivity(float original) {
        // Modern's smooth-camera branch takes precedence. Do not change the saved setting
        // or redirect setAngles, which is already owned by the freelook camera bridge.
        return ViaSpyglass.firstPerson(mc) && !mc.gameSettings.smoothCamera ? 1F : original;
    }
}
