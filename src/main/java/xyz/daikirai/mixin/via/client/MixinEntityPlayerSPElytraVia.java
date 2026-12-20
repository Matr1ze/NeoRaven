package xyz.daikirai.mixin.via.client;

import net.minecraft.client.entity.EntityPlayerSP;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.daikirai.via.modern.ViaElytraState;

@Mixin(EntityPlayerSP.class)
public abstract class MixinEntityPlayerSPElytraVia {
   @Unique
   private boolean boop$previousElytraJump;
   @Unique
   private boolean boop$previousCreativeFlight;

   @Inject(
      method = "onLivingUpdate",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/util/MovementInput;updatePlayerMoveState()V", shift = At.Shift.BEFORE),
      require = 1
   )
   private void boop$captureElytraJump(CallbackInfo callback) {
      EntityPlayerSP player = (EntityPlayerSP)(Object)this;
      this.boop$previousElytraJump = player.field_71158_b.field_78901_c;
      this.boop$previousCreativeFlight = player.field_71075_bZ.field_75100_b;
   }

   @Inject(method = "onLivingUpdate", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/entity/AbstractClientPlayer;onLivingUpdate()V"), require = 1)
   private void boop$startFallFlying(CallbackInfo callback) {
      EntityPlayerSP player = (EntityPlayerSP)(Object)this;
      if (this.boop$previousCreativeFlight == player.field_71075_bZ.field_75100_b) {
         ViaElytraState.input(player, this.boop$previousElytraJump);
      }
   }
}
