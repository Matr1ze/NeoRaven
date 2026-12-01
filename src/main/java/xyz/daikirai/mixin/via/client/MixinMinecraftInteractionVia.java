package xyz.daikirai.mixin.via.client;

import xyz.daikirai.via.modern.ViaHooks;
import xyz.daikirai.via.modern.ViaNativeInteractionSwing;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** A successful 26.3 right-click animates locally; it does not perform a punch. */
@Mixin(Minecraft.class)
public abstract class MixinMinecraftInteractionVia {
    @Redirect(method = "rightClickMouse", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/entity/EntityPlayerSP;swingItem()V"),
            require = 1, expect = 1, allow = 1)
    private void boop$clientOnlyInteractionSwing(EntityPlayerSP player) {
        if (!ViaHooks.nativeModernInteractionPackets(player)) {
            player.swingItem();
            return;
        }
        Object previous = ViaNativeInteractionSwing.enter(player);
        try {
            player.swingItem();
        } finally {
            ViaNativeInteractionSwing.restore(previous);
        }
    }
}
