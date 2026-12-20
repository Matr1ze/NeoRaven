package xyz.daikirai.mixin.via.client;

import net.minecraft.util.MovementInput;
import net.minecraft.util.MovementInputFromOptions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.daikirai.via.modern.ViaHooks;

@Mixin(MovementInputFromOptions.class)
public abstract class MixinMovementInputFromOptionsVia extends MovementInput {
   @Unique
   private boolean boop$previousSneak;

   @Inject(method = "updatePlayerMoveState", at = @At("HEAD"), require = 1)
   private void boop$rememberPreviousSneak(CallbackInfo callback) {
      this.boop$previousSneak = this.field_78899_d;
   }

   @Redirect(
      method = "updatePlayerMoveState",
      at = @At(value = "FIELD", target = "Lnet/minecraft/util/MovementInputFromOptions;sneak:Z", opcode = 180, ordinal = 0),
      require = 1
   )
   private boolean boop$modernSneakSlowdown(MovementInputFromOptions input) {
      return ViaHooks.nativeSneakSlowdown(this, this.boop$previousSneak, input.field_78899_d);
   }
}
