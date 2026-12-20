package xyz.daikirai.mixin.via.entity;

import net.minecraft.entity.EntityLivingBase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.daikirai.via.modern.ViaHooks;
import xyz.daikirai.via.modern.ViaModernMovementPhysics;

@Mixin(EntityLivingBase.class)
public abstract class MixinEntityLivingBaseVia {
   @Unique
   private int boop$movementPhysicsMode;

   @Inject(method = "onLivingUpdate", at = @At(value = "INVOKE", target = "Ljava/lang/Math;abs(D)D", ordinal = 0), require = 1, expect = 1, allow = 1)
   private void boop$filterModernMotion(CallbackInfo callback) {
      EntityLivingBase entity = (EntityLivingBase)(Object)this;
      this.boop$movementPhysicsMode = ViaHooks.nativeMovementPhysicsMode(entity);
      if (this.boop$movementPhysicsMode == 2) {
         if (ViaModernMovementPhysics.stopHorizontal(entity.field_70159_w, entity.field_70179_y)) {
            entity.field_70159_w = 0.0;
            entity.field_70179_y = 0.0;
         }

         entity.field_70181_x = ViaModernMovementPhysics.stopVertical(entity.field_70181_x);
      }
   }

   @ModifyConstant(method = "onLivingUpdate", constant = @Constant(doubleValue = 0.005), require = 3, expect = 3, allow = 3)
   private double boop$modernMotionThreshold(double original) {
      return ViaModernMovementPhysics.threshold(this.boop$movementPhysicsMode, original);
   }
}
