package xyz.daikirai.mixin.via.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.multiplayer.PlayerControllerMP;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.daikirai.via.modern.ViaCosmeticSwordController;

@Mixin(value = EntityPlayerSP.class, priority = 500)
public abstract class MixinEntityPlayerSPSwordVia {
   @Unique
   private boolean boop$cosmeticWalkCaptured;
   @Unique
   private float boop$cosmeticWalkStrafe;
   @Unique
   private float boop$cosmeticWalkForward;

   @Inject(method = "onLivingUpdate", at = @At("HEAD"), require = 1, expect = 1, allow = 1)
   private void boop$resetCosmeticWalk(CallbackInfo callback) {
      this.boop$cosmeticWalkCaptured = false;
   }

   @Inject(
      method = "onLivingUpdate",
      at = @At(value = "FIELD", target = "Lnet/minecraft/util/MovementInput;moveStrafe:F", opcode = 180, ordinal = 0),
      require = 1,
      expect = 1,
      allow = 1
   )
   private void boop$captureCosmeticWalk(CallbackInfo callback) {
      EntityPlayerSP player = (EntityPlayerSP)(Object)this;
      if (boop$cosmeticUse(player)) {
         this.boop$cosmeticWalkCaptured = true;
         this.boop$cosmeticWalkStrafe = player.field_71158_b.field_78902_a;
         this.boop$cosmeticWalkForward = player.field_71158_b.field_78900_b;
         player.func_70031_b(false);
      }
   }

   @Inject(
      method = "onLivingUpdate",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/client/entity/AbstractClientPlayer;onLivingUpdate()V"),
      require = 1,
      expect = 1,
      allow = 1
   )
   private void boop$walkBeforeTravel(CallbackInfo callback) {
      EntityPlayerSP player = (EntityPlayerSP)(Object)this;
      if (this.boop$cosmeticWalkCaptured && boop$cosmeticUse(player)) {
         player.field_71158_b.field_78902_a = this.boop$cosmeticWalkStrafe * 0.2F;
         player.field_71158_b.field_78900_b = this.boop$cosmeticWalkForward * 0.2F;
         player.func_70031_b(false);
      }
   }

   @Unique
   private static boolean boop$cosmeticUse(EntityPlayerSP player) {
      PlayerControllerMP controller = Minecraft.func_71410_x().field_71442_b;
      return controller instanceof ViaCosmeticSwordController && ((ViaCosmeticSwordController)controller).boop$isCosmeticSwordUse(player);
   }
}
