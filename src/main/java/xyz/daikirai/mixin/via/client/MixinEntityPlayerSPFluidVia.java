package xyz.daikirai.mixin.via.client;

import net.minecraft.client.entity.EntityPlayerSP;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.daikirai.via.modern.ViaHooks;
import xyz.daikirai.via.modern.ViaModernBubbleColumns;
import xyz.daikirai.via.modern.ViaModernSwimmingState;

@Mixin(EntityPlayerSP.class)
public abstract class MixinEntityPlayerSPFluidVia {
   @Redirect(
      method = "onLivingUpdate",
      at = @At(value = "FIELD", target = "Lnet/minecraft/client/entity/EntityPlayerSP;onGround:Z", opcode = 180, ordinal = 0),
      require = 1,
      expect = 1,
      allow = 1
   )
   private boolean boop$waterDoubleTapGround(EntityPlayerSP player) {
      return ViaModernSwimmingState.doubleTapGround(player);
   }

   @Inject(method = "onLivingUpdate", at = @At("HEAD"), require = 1, expect = 1, allow = 1)
   private void boop$prepareSwimmingInput(CallbackInfo callback) {
      ViaModernSwimmingState.prepareInput((EntityPlayerSP)(Object)this);
   }

   @Redirect(
      method = "onLivingUpdate",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/client/entity/EntityPlayerSP;setSprinting(Z)V", ordinal = 0),
      require = 1,
      expect = 1,
      allow = 1
   )
   private void boop$noLegacySwimSprintTimeout(EntityPlayerSP player, boolean sprinting) {
      if (!ViaModernSwimmingState.swimming(player)) {
         player.func_70031_b(sprinting);
      }
   }

   @Redirect(
      method = "onLivingUpdate",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/client/entity/EntityPlayerSP;setSprinting(Z)V", ordinal = 1),
      require = 1,
      expect = 1,
      allow = 1
   )
   private void boop$waterDoubleTapSprint(EntityPlayerSP player, boolean sprinting) {
      if (ViaModernSwimmingState.allowSprintStart(player)) {
         player.func_70031_b(sprinting);
      }
   }

   @Redirect(
      method = "onLivingUpdate",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/client/entity/EntityPlayerSP;setSprinting(Z)V", ordinal = 2),
      require = 1,
      expect = 1,
      allow = 1
   )
   private void boop$waterKeySprint(EntityPlayerSP player, boolean sprinting) {
      if (ViaModernSwimmingState.allowSprintStart(player)) {
         player.func_70031_b(sprinting);
      }
   }

   @Redirect(
      method = "onLivingUpdate",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/client/entity/EntityPlayerSP;setSprinting(Z)V", ordinal = 3),
      require = 1,
      expect = 1,
      allow = 1
   )
   private void boop$waterSprintStop(EntityPlayerSP player, boolean sprinting) {
      if (!ViaModernSwimmingState.swimming(player) || ViaModernSwimmingState.shouldStopSwimSprinting(player)) {
         player.func_70031_b(sprinting);
      }
   }

   @Inject(
      method = "onLivingUpdate",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/client/entity/AbstractClientPlayer;onLivingUpdate()V"),
      require = 1,
      expect = 1,
      allow = 1
   )
   private void boop$descendInWater(CallbackInfo callback) {
      EntityPlayerSP player = (EntityPlayerSP)(Object)this;
      if (ViaModernSwimmingState.swimming(player) && ViaModernSwimmingState.shouldStopSwimSprinting(player)) {
         player.func_70031_b(false);
      }

      if ((ViaHooks.nativeModernTerrainPhysics(player) || ViaModernBubbleColumns.inColumn(player))
         && player.func_70090_H()
         && player.field_71158_b.field_78899_d) {
         player.field_70181_x += -0.04F;
      }
   }
}
