package xyz.daikirai.mixin.via.entity;

import net.minecraft.entity.EntityLivingBase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.daikirai.via.modern.ViaElytraState;

@Mixin(value = EntityLivingBase.class, priority = 1100)
public abstract class MixinEntityLivingElytraVia {
   @Inject(method = "moveEntityWithHeading", at = @At("HEAD"), cancellable = true, require = 1)
   private void boop$fallFlyingTravel(float strafe, float forward, CallbackInfo callback) {
      if (ViaElytraState.travel((EntityLivingBase)(Object)this)) {
         callback.cancel();
      }
   }

   @Inject(method = "onUpdate", at = @At("RETURN"), require = 1)
   private void boop$animateElytra(CallbackInfo callback) {
      ViaElytraState.animationTick((EntityLivingBase)(Object)this);
   }
}
