package xyz.daikirai.mixin.via.client;

import xyz.daikirai.via.modern.ViaHooks;
import xyz.daikirai.via.modern.ViaTerrainSupport;
import net.minecraft.client.entity.EntityPlayerSP;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Keep modern run sprinting when a wall only grazes the resolved movement direction. */
@Mixin(EntityPlayerSP.class)
public abstract class MixinEntityPlayerSPCollisionVia {
    @Redirect(method = "onLivingUpdate", at = @At(value = "FIELD",
            target = "Lnet/minecraft/client/entity/EntityPlayerSP;isCollidedHorizontally:Z",
            opcode = Opcodes.GETFIELD), require = 1, expect = 1, allow = 1)
    private boolean boop$blockingHorizontalCollision(EntityPlayerSP player) {
        return player.isCollidedHorizontally && (!ViaHooks.nativeModernTerrainPhysics(player)
                || !ViaTerrainSupport.minorHorizontalCollision(player));
    }
}
