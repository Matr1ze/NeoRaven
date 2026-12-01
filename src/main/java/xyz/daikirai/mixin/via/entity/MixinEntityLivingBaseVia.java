package xyz.daikirai.mixin.via.entity;

import xyz.daikirai.via.modern.ViaHooks;
import xyz.daikirai.via.modern.ViaModernMovementPhysics;
import net.minecraft.entity.EntityLivingBase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Keeps the local native movement cutoff consistent with the selected translated protocol. */
@Mixin(EntityLivingBase.class)
public abstract class MixinEntityLivingBaseVia {
    @Unique
    private int boop$movementPhysicsMode;

    @Inject(method = "onLivingUpdate", at = @At(value = "INVOKE", target = "Ljava/lang/Math;abs(D)D", ordinal = 0),
            require = 1, expect = 1, allow = 1)
    private void boop$filterModernMotion(CallbackInfo callback) {
        EntityLivingBase entity = (EntityLivingBase) (Object) this;
        boop$movementPhysicsMode = ViaHooks.nativeMovementPhysicsMode(entity);
        if (boop$movementPhysicsMode != ViaModernMovementPhysics.MODERN_HORIZONTAL_VECTOR) return;
        if (ViaModernMovementPhysics.stopHorizontal(entity.motionX, entity.motionZ)) {
            entity.motionX = 0.0D;
            entity.motionZ = 0.0D;
        }
        entity.motionY = ViaModernMovementPhysics.stopVertical(entity.motionY);
    }

    @ModifyConstant(method = "onLivingUpdate", constant = @Constant(doubleValue = 0.005D),
            require = 3, expect = 3, allow = 3)
    private double boop$modernMotionThreshold(double original) {
        return ViaModernMovementPhysics.threshold(boop$movementPhysicsMode, original);
    }
}
