package xyz.daikirai.mixin.via.client;

import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.daikirai.via.modern.ViaHooks;
import xyz.daikirai.via.modern.ViaSpearAttack;

@Mixin(Minecraft.class)
public abstract class MixinMinecraftAttackVia {
   @Shadow
   private int field_71429_W;

   @Inject(
      method = "clickMouse",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/client/entity/EntityPlayerSP;swingItem()V"),
      cancellable = true,
      require = 1,
      expect = 1,
      allow = 1
   )
   private void boop$modernSpearAttack(CallbackInfo callback) {
      if (ViaSpearAttack.click(((Minecraft)(Object)this).field_71439_g)) {
         callback.cancel();
      }
   }

   @Inject(method = "sendClickBlockToController", at = @At("HEAD"), cancellable = true, require = 1, expect = 1, allow = 1)
   private void boop$modernSpearHold(boolean held, CallbackInfo callback) {
      if (ViaSpearAttack.holding(((Minecraft)(Object)this).field_71439_g)) {
         if (!held) {
            this.field_71429_W = 0;
         }

         callback.cancel();
      }
   }

   @Inject(
      method = "clickMouse",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/multiplayer/PlayerControllerMP;attackEntity(Lnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/entity/Entity;)V",
         shift = At.Shift.AFTER
      ),
      require = 1,
      expect = 1,
      allow = 1
   )
   private void boop$finishNativeEntityClick(CallbackInfo callback) {
      ViaHooks.onNativeAttack(((Minecraft)(Object)this).field_71439_g);
   }
}
