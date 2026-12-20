package xyz.daikirai.mixin.via.entity;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import xyz.daikirai.via.modern.ViaModernSwimmingAccess;
import xyz.daikirai.via.modern.ViaModernSwimmingState;

@Mixin(EntityPlayer.class)
public abstract class MixinEntityPlayerSwimmingVia extends EntityLivingBase implements ViaModernSwimmingAccess {
   @Unique
   private final ViaModernSwimmingAccess.State boop$swimmingState = new ViaModernSwimmingAccess.State();

   protected MixinEntityPlayerSwimmingVia(World world) {
      super(world);
   }

   @Override
   public ViaModernSwimmingAccess.State boop$swimmingState() {
      return this.boop$swimmingState;
   }

   @Inject(method = "onUpdate", at = @At("HEAD"), require = 1, expect = 1, allow = 1)
   private void boop$beginSwimmingTick(CallbackInfo callback) {
      ViaModernSwimmingState.beginTick((EntityPlayer)(Object)this);
   }

   @Inject(method = "onUpdate", at = @At("RETURN"), require = 1)
   private void boop$fitSwimmingPose(CallbackInfo callback) {
      ViaModernSwimmingState.endTick((EntityPlayer)(Object)this);
   }

   @Inject(method = "moveEntityWithHeading", at = @At("HEAD"), require = 1, expect = 1, allow = 1)
   private void boop$steerSwimming(float strafe, float forward, CallbackInfo callback) {
      ViaModernSwimmingState.beforeTravel((EntityPlayer)(Object)this, this.field_70703_bu);
   }

   @Inject(method = "getEyeHeight", at = @At("HEAD"), cancellable = true, require = 1, expect = 1, allow = 1)
   private void boop$swimmingEyeHeight(CallbackInfoReturnable<Float> callback) {
      float eye = ViaModernSwimmingState.eyeHeight((EntityPlayer)(Object)this);
      if (!Float.isNaN(eye)) {
         callback.setReturnValue(eye);
      }
   }
}
