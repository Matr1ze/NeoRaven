package xyz.daikirai.mixin.via.entity;

import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.EntityLivingBase;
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
import xyz.daikirai.via.modern.ViaHooks;
import xyz.daikirai.via.modern.ViaModernBubbleColumns;
import xyz.daikirai.via.modern.ViaModernFluidMovement;
import xyz.daikirai.via.modern.ViaModernWaterState;

@Mixin(EntityLivingBase.class)
public abstract class MixinEntityLivingBaseFluidVia {
   @Shadow
   protected boolean field_70703_bu;
   @Unique
   private boolean boop$modernFluidTravel;
   @Unique
   private boolean boop$waterFalling;

   @Redirect(
      method = "updateFallState",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/EntityLivingBase;handleWaterMovement()Z"),
      require = 1,
      expect = 1,
      allow = 1
   )
   private boolean boop$keepPreTravelWaterState(EntityLivingBase entity) {
      return !ViaHooks.nativeModernTerrainPhysics(entity) && !ViaModernBubbleColumns.inColumn(entity) ? entity.func_70072_I() : entity.func_70090_H();
   }

   @Inject(method = "isOnLadder", at = @At("HEAD"), cancellable = true, require = 1, expect = 1, allow = 1)
   private void boop$modernClimbable(CallbackInfoReturnable<Boolean> callback) {
      EntityLivingBase entity = (EntityLivingBase)(Object)this;
      if (ViaHooks.nativeModernTerrainPhysics(entity)) {
         callback.setReturnValue(ViaModernWaterState.onClimbable(entity));
      }
   }

   @Inject(method = "moveEntityWithHeading", at = @At("HEAD"), require = 1, expect = 1, allow = 1)
   private void boop$captureFluidTravel(float strafe, float forward, CallbackInfo callback) {
      EntityLivingBase entity = (EntityLivingBase)(Object)this;
      this.boop$modernFluidTravel = ViaHooks.nativeModernTerrainPhysics(entity) || ViaModernBubbleColumns.inColumn(entity);
      this.boop$waterFalling = entity.field_70181_x <= 0.0;
   }

   @ModifyVariable(
      method = "moveEntityWithHeading",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/EntityLivingBase;moveFlying(FFF)V", ordinal = 2),
      index = 5,
      require = 1,
      expect = 1,
      allow = 1
   )
   private float boop$waterSprintDrag(float original) {
      if (!this.boop$modernFluidTravel) {
         return original;
      }

      EntityLivingBase entity = (EntityLivingBase)(Object)this;
      return ViaModernFluidMovement.waterDrag(entity.func_70051_ag(), EnchantmentHelper.func_180318_b(entity), entity.field_70122_E);
   }

   @Redirect(
      method = "moveEntityWithHeading",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/EntityLivingBase;moveFlying(FFF)V", ordinal = 2),
      require = 1,
      expect = 1,
      allow = 1
   )
   private void boop$waterAcceleration(EntityLivingBase entity, float strafe, float forward, float original) {
      float acceleration = this.boop$modernFluidTravel
         ? ViaModernFluidMovement.waterAcceleration(entity.func_70689_ay(), EnchantmentHelper.func_180318_b(entity), entity.field_70122_E)
         : original;
      entity.func_70060_a(strafe, forward, acceleration);
   }

   @ModifyConstant(method = "moveEntityWithHeading", constant = @Constant(doubleValue = 0.02, ordinal = 1), require = 1, expect = 1, allow = 1)
   private double boop$deferWaterGravity(double original) {
      return this.boop$modernFluidTravel ? 0.0 : original;
   }

   @Redirect(
      method = "moveEntityWithHeading",
      at = @At(value = "FIELD", target = "Lnet/minecraft/entity/EntityLivingBase;motionY:D", opcode = 181, ordinal = 11),
      require = 1,
      expect = 1,
      allow = 1
   )
   private void boop$waterGravity(EntityLivingBase entity, double value) {
      entity.field_70181_x = this.boop$modernFluidTravel
         ? ViaModernFluidMovement.fallingAfterWaterDrag(value, this.boop$waterFalling, entity.func_70051_ag())
         : value;
   }

   @Redirect(
      method = "moveEntityWithHeading",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/EntityLivingBase;moveEntity(DDD)V", ordinal = 2),
      require = 1,
      expect = 1,
      allow = 1
   )
   private void boop$waterClimbAfterMove(EntityLivingBase entity, double x, double y, double z) {
      entity.func_70091_d(x, y, z);
      if (this.boop$modernFluidTravel && entity.field_70123_F && entity.func_70617_f_()) {
         entity.field_70181_x = 0.2;
      }
   }

   @Redirect(
      method = "moveEntityWithHeading",
      at = @At(value = "FIELD", target = "Lnet/minecraft/entity/EntityLivingBase;isCollidedHorizontally:Z", opcode = 180, ordinal = 0),
      require = 1,
      expect = 1,
      allow = 1
   )
   private boolean boop$jumpCanClimb(EntityLivingBase entity) {
      return entity.field_70123_F || this.boop$modernFluidTravel && this.field_70703_bu;
   }

   @ModifyConstant(method = "moveEntityWithHeading", constant = @Constant(doubleValue = -0.15), require = 2, expect = 2, allow = 2)
   private double boop$climbingDownLimit(double original) {
      return this.boop$modernFluidTravel ? ViaModernFluidMovement.climbMinimum() : original;
   }

   @Inject(
      method = "onLivingUpdate",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/EntityLivingBase;moveEntityWithHeading(FF)V", shift = At.Shift.AFTER),
      require = 1,
      expect = 1,
      allow = 1
   )
   private void boop$modernBubbleColumns(CallbackInfo callback) {
      ViaModernBubbleColumns.afterTravel((EntityLivingBase)(Object)this);
   }

   @Inject(
      method = "moveEntityWithHeading",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/EntityLivingBase;moveEntity(DDD)V", shift = At.Shift.AFTER),
      require = 3,
      expect = 3,
      allow = 3
   )
   private void boop$legacyBubbleColumns(float strafe, float forward, CallbackInfo callback) {
      ViaModernBubbleColumns.afterMove((EntityLivingBase)(Object)this);
   }

   @Redirect(
      method = "onLivingUpdate",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/EntityLivingBase;isInWater()Z"),
      require = 1,
      expect = 1,
      allow = 1
   )
   private boolean boop$shallowWaterJump(EntityLivingBase entity) {
      boolean water = entity.func_70090_H();
      return water && (ViaHooks.nativeModernTerrainPhysics(entity) || ViaModernBubbleColumns.inColumn(entity))
         ? ViaModernFluidMovement.liquidJump(entity.field_70122_E, ViaModernWaterState.depth(entity))
         : water;
   }
}
