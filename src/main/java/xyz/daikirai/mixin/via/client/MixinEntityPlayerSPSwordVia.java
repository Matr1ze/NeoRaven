package xyz.daikirai.mixin.via.client;

import xyz.daikirai.via.modern.ViaCosmeticSwordController;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.multiplayer.PlayerControllerMP;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Preserves the native sword pose and blocking slowdown on its local-only compatibility path. */
@Mixin(value = EntityPlayerSP.class, priority = 500)
public abstract class MixinEntityPlayerSPSwordVia {
    @Unique private boolean boop$cosmeticWalkCaptured;
    @Unique private float boop$cosmeticWalkStrafe;
    @Unique private float boop$cosmeticWalkForward;

    @Inject(method = "onLivingUpdate", at = @At("HEAD"), require = 1, expect = 1, allow = 1)
    private void boop$resetCosmeticWalk(CallbackInfo callback) { boop$cosmeticWalkCaptured = false; }

    @Inject(method = "onLivingUpdate", at = @At(value = "FIELD",
            target = "Lnet/minecraft/util/MovementInput;moveStrafe:F", opcode = Opcodes.GETFIELD, ordinal = 0),
            require = 1, expect = 1, allow = 1)
    private void boop$captureCosmeticWalk(CallbackInfo callback) {
        EntityPlayerSP player = (EntityPlayerSP) (Object) this;
        if (!boop$cosmeticUse(player)) return;
        boop$cosmeticWalkCaptured = true;
        boop$cosmeticWalkStrafe = player.movementInput.moveStrafe;
        boop$cosmeticWalkForward = player.movementInput.moveForward;
        // Native isUsingItem remains true, so native start-sprint checks remain closed this tick.
        player.setSprinting(false);
    }

    @Inject(method = "onLivingUpdate", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/entity/AbstractClientPlayer;onLivingUpdate()V"),
            require = 1, expect = 1, allow = 1)
    private void boop$walkBeforeTravel(CallbackInfo callback) {
        EntityPlayerSP player = (EntityPlayerSP) (Object) this;
        if (!boop$cosmeticWalkCaptured || !boop$cosmeticUse(player)) return;
        // Apply native blocking slowdown once to the saved input after LivingUpdateEvent listeners.
        // Do not compound the native .2 cut or preserve a listener's NoSlow-adjusted value.
        player.movementInput.moveStrafe = boop$cosmeticWalkStrafe * 0.2F;
        player.movementInput.moveForward = boop$cosmeticWalkForward * 0.2F;
        player.setSprinting(false);
    }

    @Unique
    private static boolean boop$cosmeticUse(EntityPlayerSP player) {
        PlayerControllerMP controller = Minecraft.getMinecraft().playerController;
        return controller instanceof ViaCosmeticSwordController
                && ((ViaCosmeticSwordController) controller).boop$isCosmeticSwordUse(player);
    }
}
