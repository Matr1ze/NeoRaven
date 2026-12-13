package xyz.daikirai.mixin.via.entity;

import xyz.daikirai.via.modern.ViaHooks;
import xyz.daikirai.via.modern.ViaModernFluidMovement;
import xyz.daikirai.via.modern.ViaModernWaterState;
import xyz.daikirai.via.modern.ViaModernBubbleColumns;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.enchantment.EnchantmentHelper;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Local translated 26.3 water travel and ladder/vine movement; leaves native travel intact. */
@Mixin(EntityLivingBase.class)
public abstract class MixinEntityLivingBaseFluidVia {
    @Shadow protected boolean isJumping;
    @Unique private boolean boop$modernFluidTravel;
    @Unique private boolean boop$waterFalling;

    // Legacy moveEntity checks water again from updateFallState after moving into it.
    // Modern Entity.baseTick already sampled the tick's fluid state/current before travel;
    // rescanning here applies a current early and changes swimming/pose during the move.
    @Redirect(method = "updateFallState", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/entity/EntityLivingBase;handleWaterMovement()Z"),
            require = 1, expect = 1, allow = 1)
    private boolean boop$keepPreTravelWaterState(EntityLivingBase entity) {
        return ViaHooks.nativeModernTerrainPhysics(entity) || ViaModernBubbleColumns.inColumn(entity) ? entity.isInWater() : entity.handleWaterMovement();
    }

    @Inject(method = "isOnLadder", at = @At("HEAD"), cancellable = true,
            require = 1, expect = 1, allow = 1)
    private void boop$modernClimbable(CallbackInfoReturnable<Boolean> callback) {
        EntityLivingBase entity = (EntityLivingBase) (Object) this;
        if (ViaHooks.nativeModernTerrainPhysics(entity)) callback.setReturnValue(ViaModernWaterState.onClimbable(entity));
    }

    @Inject(method = "moveEntityWithHeading", at = @At("HEAD"), require = 1, expect = 1, allow = 1)
    private void boop$captureFluidTravel(float strafe, float forward, CallbackInfo callback) {
        EntityLivingBase entity = (EntityLivingBase) (Object) this;
        boop$modernFluidTravel = ViaHooks.nativeModernTerrainPhysics(entity) || ViaModernBubbleColumns.inColumn(entity);
        boop$waterFalling = entity.motionY <= 0.0D;
    }

    @ModifyVariable(method = "moveEntityWithHeading", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/entity/EntityLivingBase;moveFlying(FFF)V", ordinal = 2), index = 5,
            require = 1, expect = 1, allow = 1)
    private float boop$waterSprintDrag(float original) {
        if (!boop$modernFluidTravel) return original;
        EntityLivingBase entity = (EntityLivingBase) (Object) this;
        return ViaModernFluidMovement.waterDrag(entity.isSprinting(), EnchantmentHelper.getDepthStriderModifier(entity), entity.onGround);
    }

    @Redirect(method = "moveEntityWithHeading", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/entity/EntityLivingBase;moveFlying(FFF)V", ordinal = 2),
            require = 1, expect = 1, allow = 1)
    private void boop$waterAcceleration(EntityLivingBase entity, float strafe, float forward, float original) {
        float acceleration = boop$modernFluidTravel ? ViaModernFluidMovement.waterAcceleration(
                entity.getAIMoveSpeed(), EnchantmentHelper.getDepthStriderModifier(entity), entity.onGround) : original;
        entity.moveFlying(strafe, forward, acceleration);
    }

    // The first .02D is lava gravity; only the second occurrence belongs to water.
    @ModifyConstant(method = "moveEntityWithHeading", constant = @Constant(doubleValue = 0.02D, ordinal = 1),
            require = 1, expect = 1, allow = 1)
    private double boop$deferWaterGravity(double original) { return boop$modernFluidTravel ? 0.0D : original; }

    // Native PUTFIELD #11 is immediately after the water drag and water gravity subtraction.
    @Redirect(method = "moveEntityWithHeading", at = @At(value = "FIELD",
            target = "Lnet/minecraft/entity/EntityLivingBase;motionY:D", opcode = Opcodes.PUTFIELD, ordinal = 11),
            require = 1, expect = 1, allow = 1)
    private void boop$waterGravity(EntityLivingBase entity, double value) {
        entity.motionY = boop$modernFluidTravel
                ? ViaModernFluidMovement.fallingAfterWaterDrag(value, boop$waterFalling, entity.isSprinting()) : value;
    }

    @Redirect(method = "moveEntityWithHeading", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/entity/EntityLivingBase;moveEntity(DDD)V", ordinal = 2),
            require = 1, expect = 1, allow = 1)
    private void boop$waterClimbAfterMove(EntityLivingBase entity, double x, double y, double z) {
        entity.moveEntity(x, y, z);
        if (boop$modernFluidTravel && entity.isCollidedHorizontally && entity.isOnLadder()) entity.motionY = 0.2D;
    }

    @Redirect(method = "moveEntityWithHeading", at = @At(value = "FIELD",
            target = "Lnet/minecraft/entity/EntityLivingBase;isCollidedHorizontally:Z", opcode = Opcodes.GETFIELD, ordinal = 0),
            require = 1, expect = 1, allow = 1)
    private boolean boop$jumpCanClimb(EntityLivingBase entity) {
        return entity.isCollidedHorizontally || (boop$modernFluidTravel && isJumping);
    }

    @ModifyConstant(method = "moveEntityWithHeading", constant = @Constant(doubleValue = -0.15D),
            require = 2, expect = 2, allow = 2)
    private double boop$climbingDownLimit(double original) {
        return boop$modernFluidTravel ? ViaModernFluidMovement.climbMinimum() : original;
    }

    // Since 1.21.2 LivingEntity.aiStep applies inside-block effects AFTER complete travel.
    @Inject(method = "onLivingUpdate", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/entity/EntityLivingBase;moveEntityWithHeading(FF)V", shift = At.Shift.AFTER),
            require = 1, expect = 1, allow = 1)
    private void boop$modernBubbleColumns(CallbackInfo callback) {
        ViaModernBubbleColumns.afterTravel((EntityLivingBase) (Object) this);
    }

    // 1.13 through 1.21.1 instead apply the impulse inside Entity.move, before water drag/gravity.
    @Inject(method = "moveEntityWithHeading", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/entity/EntityLivingBase;moveEntity(DDD)V", shift = At.Shift.AFTER),
            require = 3, expect = 3, allow = 3)
    private void boop$legacyBubbleColumns(float strafe, float forward, CallbackInfo callback) {
        ViaModernBubbleColumns.afterMove((EntityLivingBase) (Object) this);
    }

    @Redirect(method = "onLivingUpdate", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/entity/EntityLivingBase;isInWater()Z"), require = 1, expect = 1, allow = 1)
    private boolean boop$shallowWaterJump(EntityLivingBase entity) {
        boolean water = entity.isInWater();
        if (!water || !(ViaHooks.nativeModernTerrainPhysics(entity) || ViaModernBubbleColumns.inColumn(entity))) return water;
        return ViaModernFluidMovement.liquidJump(entity.onGround, ViaModernWaterState.depth(entity));
    }
}
