package xyz.daikirai.mixin.via.entity;

import net.minecraft.entity.monster.EntitySkeleton;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;
import xyz.daikirai.via.modern.ViaModernEntityDimensions;

@Mixin(EntitySkeleton.class)
public abstract class MixinEntitySkeletonDimensionsVia {
   @ModifyArgs(
      method = {"onLivingUpdate", "setSkeletonType"},
      at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/monster/EntitySkeleton;setSize(FF)V"),
      require = 3,
      expect = 3,
      allow = 3
   )
   private void boop$modernSkeletonSize(Args args) {
      int profile = ViaModernEntityDimensions.skeletonProfile((EntitySkeleton)(Object)this);
      if (profile >= 0) {
         args.set(0, ViaModernEntityDimensions.skeletonWidth(profile));
         args.set(1, ViaModernEntityDimensions.skeletonHeight(profile));
      }
   }

   @Inject(method = "<init>", at = @At("RETURN"), require = 1, expect = 1, allow = 1)
   private void boop$initializeModernSkeletonSize(CallbackInfo callback) {
      this.boop$synchronizeModernSkeletonSize(callback);
   }

   @Inject(method = {"onLivingUpdate", "setSkeletonType"}, at = @At("TAIL"), require = 2, expect = 2, allow = 2)
   private void boop$synchronizeModernSkeletonSize(CallbackInfo callback) {
      EntitySkeleton skeleton = (EntitySkeleton)(Object)this;
      ViaModernEntityDimensions.synchronizeSkeleton(skeleton, ViaModernEntityDimensions.skeletonProfile(skeleton));
   }
}
