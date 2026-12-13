package xyz.daikirai.mixin.via.client;

import xyz.daikirai.via.modern.ViaHooks;
import xyz.daikirai.via.modern.ViaModernBubbleColumns;
import xyz.daikirai.via.modern.ViaModernSwimmingState;
import net.minecraft.client.entity.EntityPlayerSP;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EntityPlayerSP.class)
public abstract class MixinEntityPlayerSPFluidVia {
    @Redirect(method="onLivingUpdate",at=@At(value="FIELD",target="Lnet/minecraft/client/entity/EntityPlayerSP;onGround:Z",opcode=Opcodes.GETFIELD,ordinal=0),require=1,expect=1,allow=1)
    private boolean boop$waterDoubleTapGround(EntityPlayerSP player) {
        return ViaModernSwimmingState.doubleTapGround(player);
    }
    @Inject(method="onLivingUpdate",at=@At("HEAD"),require=1,expect=1,allow=1)
    private void boop$prepareSwimmingInput(CallbackInfo callback) {
        ViaModernSwimmingState.prepareInput((EntityPlayerSP)(Object)this);
    }

    @Redirect(method="onLivingUpdate",at=@At(value="INVOKE",target="Lnet/minecraft/client/entity/EntityPlayerSP;setSprinting(Z)V",ordinal=0),require=1,expect=1,allow=1)
    private void boop$noLegacySwimSprintTimeout(EntityPlayerSP player,boolean sprinting) {
        if (!ViaModernSwimmingState.swimming(player)) player.setSprinting(sprinting);
    }

    @Redirect(method="onLivingUpdate",at=@At(value="INVOKE",target="Lnet/minecraft/client/entity/EntityPlayerSP;setSprinting(Z)V",ordinal=1),require=1,expect=1,allow=1)
    private void boop$waterDoubleTapSprint(EntityPlayerSP player,boolean sprinting) {
        if (ViaModernSwimmingState.allowSprintStart(player)) player.setSprinting(sprinting);
    }

    @Redirect(method="onLivingUpdate",at=@At(value="INVOKE",target="Lnet/minecraft/client/entity/EntityPlayerSP;setSprinting(Z)V",ordinal=2),require=1,expect=1,allow=1)
    private void boop$waterKeySprint(EntityPlayerSP player,boolean sprinting) {
        if (ViaModernSwimmingState.allowSprintStart(player)) player.setSprinting(sprinting);
    }

    @Redirect(method="onLivingUpdate",at=@At(value="INVOKE",target="Lnet/minecraft/client/entity/EntityPlayerSP;setSprinting(Z)V",ordinal=3),require=1,expect=1,allow=1)
    private void boop$waterSprintStop(EntityPlayerSP player,boolean sprinting) {
        if (!ViaModernSwimmingState.swimming(player) || ViaModernSwimmingState.shouldStopSwimSprinting(player)) player.setSprinting(sprinting);
    }
    @Inject(method = "onLivingUpdate", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/entity/AbstractClientPlayer;onLivingUpdate()V"),
            require = 1, expect = 1, allow = 1)
    private void boop$descendInWater(CallbackInfo callback) {
        EntityPlayerSP player = (EntityPlayerSP) (Object) this;
        if (ViaModernSwimmingState.swimming(player) && ViaModernSwimmingState.shouldStopSwimSprinting(player)) player.setSprinting(false);
        if ((ViaHooks.nativeModernTerrainPhysics(player) || ViaModernBubbleColumns.inColumn(player)) && player.isInWater() && player.movementInput.sneak) {
            player.motionY += -0.03999999910593033D;
        }
    }
}
