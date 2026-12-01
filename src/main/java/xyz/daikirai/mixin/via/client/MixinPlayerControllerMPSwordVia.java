package xyz.daikirai.mixin.via.client;

import xyz.daikirai.via.modern.ViaCosmeticSwordController;
import xyz.daikirai.via.modern.ViaCosmeticSwordUseState;
import xyz.daikirai.via.modern.ViaHooks;
import net.minecraft.client.multiplayer.PlayerControllerMP;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.network.Packet;
import net.minecraft.network.play.client.C07PacketPlayerDigging;
import net.minecraft.network.play.client.C08PacketPlayerBlockPlacement;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Native sword blocking is a local pose on the explicitly selected modern compatibility path. */
@Mixin(PlayerControllerMP.class)
public abstract class MixinPlayerControllerMPSwordVia implements ViaCosmeticSwordController {
    @Unique private final ViaCosmeticSwordUseState boop$cosmeticSword = new ViaCosmeticSwordUseState();

    @Redirect(method = "sendUseItem", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/network/NetHandlerPlayClient;addToSendQueue(Lnet/minecraft/network/Packet;)V"),
            require = 1, expect = 1, allow = 1)
    private void boop$swordAirUse(NetHandlerPlayClient handler, Packet<?> packet,
                                   EntityPlayer player, World world, ItemStack stack) {
        boop$cosmeticSword.clear();
        if (packet instanceof C08PacketPlayerBlockPlacement && stack != null && player.getHeldItem() == stack
                && ((C08PacketPlayerBlockPlacement) packet).getPlacedBlockDirection() == 255
                && ((C08PacketPlayerBlockPlacement) packet).getStack() != null
                && ((C08PacketPlayerBlockPlacement) packet).getStack().getItem() == stack.getItem()
                && ViaHooks.nativeCosmeticSwordBlock(player, stack)) {
            Object identity = ViaHooks.nativeInteractionSessionIdentity(player);
            if (identity != null) {
                boop$cosmeticSword.begin(player, stack, identity);
                // Continue the native method, including ItemSword.useItemRightClick and item-in-use animation.
                return;
            }
        }
        handler.addToSendQueue(packet);
    }

    @Redirect(method = "onStoppedUsingItem", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/network/NetHandlerPlayClient;addToSendQueue(Lnet/minecraft/network/Packet;)V"),
            require = 1, expect = 1, allow = 1)
    private void boop$swordRelease(NetHandlerPlayClient handler, Packet<?> packet, EntityPlayer player) {
        boolean cosmetic = boop$cosmeticSword.finish(player, player.getItemInUse(),
                ViaHooks.nativeInteractionSessionIdentity(player));
        if (cosmetic && packet instanceof C07PacketPlayerDigging
                && ((C07PacketPlayerDigging) packet).getStatus() == C07PacketPlayerDigging.Action.RELEASE_USE_ITEM) return;
        handler.addToSendQueue(packet);
    }

    @Override
    public boolean boop$isCosmeticSwordUse(EntityPlayer player) {
        if (player == null) return false;
        return boop$cosmeticSword.active(player, player.getItemInUse(), ViaHooks.nativeInteractionSessionIdentity(player));
    }
}
