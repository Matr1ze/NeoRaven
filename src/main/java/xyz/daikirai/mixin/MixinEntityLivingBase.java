package xyz.daikirai.mixin;

import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import xyz.daikirai.hook.Hooks;
import net.minecraft.entity.EntityLivingBase;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EntityLivingBase.class)
public abstract class MixinEntityLivingBase {

    @Inject(method = "jump", at = @At("HEAD"), cancellable = true)
    private void clickgui$onJump(CallbackInfo ci) {
        if (Hooks.onJump((EntityLivingBase) (Object) this)) {
            ci.cancel();
        }
    }

    /**
     * Block Animation "Slow animation down": a vanilla swing is 6 ticks (0.3 s), which is over before
     * the blade has moved once it is held out in the block pose. Only the local player is slowed;
     * the length is purely visual, so nothing on the wire changes.
     */
    @Inject(method = "getArmSwingAnimationEnd", at = @At("HEAD"), cancellable = true, require = 1)
    private void neoraven$slowerSwing(CallbackInfoReturnable<Integer> cir) {
        xyz.daikirai.module.render.BlockAnimationModule module =
                xyz.daikirai.module.render.BlockAnimationModule.active();
        if (module == null || !module.slowDown()) return;
        if ((Object) this != Minecraft.getMinecraft().thePlayer) return;
        cir.setReturnValue(Integer.valueOf(module.slowTicks()));
    }
}
