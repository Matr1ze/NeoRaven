package xyz.daikirai.mixin.via.client;

import xyz.daikirai.via.modern.ViaHooks;
import xyz.daikirai.via.modern.ViaSpearAttack;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Preserves modern spear input and each ordinary entity click's attack/swing order. */
@Mixin(Minecraft.class)
public abstract class MixinMinecraftAttackVia {
    @Shadow private int leftClickCounter;

    @Inject(method = "clickMouse", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/entity/EntityPlayerSP;swingItem()V"),
            cancellable = true, require = 1, expect = 1, allow = 1)
    private void boop$modernSpearAttack(CallbackInfo callback) {
        // Run inside the native click-delay guard, before its sword carrier can mine a block.
        if (ViaSpearAttack.click(((Minecraft) (Object) this).thePlayer)) callback.cancel();
    }

    @Inject(method = "sendClickBlockToController", at = @At("HEAD"),
            cancellable = true, require = 1, expect = 1, allow = 1)
    private void boop$modernSpearHold(boolean held, CallbackInfo callback) {
        if (!ViaSpearAttack.holding(((Minecraft) (Object) this).thePlayer)) return;
        if (!held) leftClickCounter = 0;
        // Modern continueAttack returns for piercing weapons before its block-damage path.
        callback.cancel();
    }

    @Inject(method = "clickMouse", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/multiplayer/PlayerControllerMP;attackEntity(Lnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/entity/Entity;)V",
            shift = At.Shift.AFTER), require = 1, expect = 1, allow = 1)
    private void boop$finishNativeEntityClick(CallbackInfo callback) {
        ViaHooks.onNativeAttack(((Minecraft) (Object) this).thePlayer);
    }
}
