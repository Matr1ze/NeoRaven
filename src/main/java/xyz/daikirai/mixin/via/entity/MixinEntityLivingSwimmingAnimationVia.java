package xyz.daikirai.mixin.via.entity;

import xyz.daikirai.via.modern.ViaSwimmingVisuals;
import xyz.daikirai.via.modern.ViaModernWeaponRenderer;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EntityLivingBase.class)
public abstract class MixinEntityLivingSwimmingAnimationVia {
    // Vanilla/OptiFine return separately for Haste, Mining Fatigue and the default duration;
    // Forge's merged development class folds those branches into one return.
    @Inject(method = "getArmSwingAnimationEnd", at = @At("RETURN"), cancellable = true,
            require = 1, expect = 1, allow = 3)
    private void boop$modernSpearSwingDuration(CallbackInfoReturnable<Integer> callback) {
        if ((Object)this instanceof EntityPlayer)
            callback.setReturnValue(ViaModernWeaponRenderer.spearSwingDuration((EntityPlayer)(Object)this,
                    callback.getReturnValue()));
    }

    @Inject(method = "onUpdate", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/entity/Entity;onUpdate()V", shift = At.Shift.AFTER),
            require = 1, expect = 1, allow = 1)
    private void boop$tickSwimmingAnimation(CallbackInfo callback) {
        ViaSwimmingVisuals.tick((EntityLivingBase)(Object)this);
    }
}
