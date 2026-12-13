package xyz.daikirai.mixin.via.entity;

import xyz.daikirai.via.modern.ViaHooks;
import xyz.daikirai.via.modern.ViaTerrainSupport;
import net.minecraft.entity.EntityLivingBase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Apply the source block's jump multiplier before vanilla adds the jump-boost potion. */
@Mixin(EntityLivingBase.class)
public abstract class MixinEntityLivingJumpFactorVia {
    @Inject(method="getJumpUpwardsMotion",at=@At("RETURN"),cancellable=true,require=1,expect=1,allow=1)
    private void boop$sourceJumpFactor(CallbackInfoReturnable<Float> callback){
        EntityLivingBase entity=(EntityLivingBase)(Object)this;
        if(ViaHooks.nativeModernTerrainPhysics(entity))callback.setReturnValue(callback.getReturnValue()*ViaTerrainSupport.jumpFactor(entity));
    }
}
