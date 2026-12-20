package xyz.daikirai.mixin.via.client;

import net.minecraft.client.entity.EntityPlayerSP;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import xyz.daikirai.via.modern.ViaHooks;
import xyz.daikirai.via.modern.ViaTerrainSupport;

@Mixin(EntityPlayerSP.class)
public abstract class MixinEntityPlayerSPCollisionVia {
   @Redirect(
      method = "onLivingUpdate",
      at = @At(value = "FIELD", target = "Lnet/minecraft/client/entity/EntityPlayerSP;isCollidedHorizontally:Z", opcode = 180),
      require = 1,
      expect = 1,
      allow = 1
   )
   private boolean boop$blockingHorizontalCollision(EntityPlayerSP player) {
      return player.field_70123_F && (!ViaHooks.nativeModernTerrainPhysics(player) || !ViaTerrainSupport.minorHorizontalCollision(player));
   }
}
