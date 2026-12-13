package xyz.daikirai.mixin.via.client;

import xyz.daikirai.via.modern.ViaHooks;
import xyz.daikirai.via.modern.ViaModernItemUsePhysics;
import xyz.daikirai.via.modern.ViaOffhandState;
import xyz.daikirai.via.modern.ViaOffhandBridge;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemBow;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Keeps a modern consumable active until its actual server completion notification. */
@Mixin(EntityPlayer.class)
public abstract class MixinEntityPlayerItemUseVia {
    @Shadow protected abstract void onItemUseFinish();
    @Shadow private ItemStack itemInUse;

    @Inject(method = "setItemInUse", at = @At("HEAD"), require = 1, expect = 1, allow = 1)
    private void boop$modernSpearUseSound(ItemStack stack, int duration, CallbackInfo callback) {
        EntityPlayer player = (EntityPlayer) (Object) this;
        if (!player.isUsingItem() && itemInUse != stack)
            xyz.daikirai.via.modern.ViaModernSoundProtocol.localUse(player, stack);
    }

    @Inject(method = "clearItemInUse", at = @At("HEAD"), require = 1, expect = 1, allow = 1)
    private void boop$modernStopUsingSound(CallbackInfo callback) {
        // Read before native clear. A repeated clear is silent, and an authoritative
        // same-item slot rebind writes itemInUse directly without ending the sound/use.
        xyz.daikirai.via.modern.ViaModernSoundProtocol.localStopUsing((EntityPlayer) (Object) this, itemInUse);
    }

    @Inject(method = "onUpdate", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/entity/player/InventoryPlayer;getCurrentItem()Lnet/minecraft/item/ItemStack;", ordinal = 0),
            require = 1, expect = 1, allow = 1)
    private void boop$keepModernUseOnSlotUpdate(CallbackInfo callback) {
        EntityPlayer player = (EntityPlayer) (Object) this;
        if (!boop$modernUseTarget(player)
                || ViaHooks.nativeCosmeticSwordBlock(player, player.getItemInUse())) return;
        ItemStack held = ViaOffhandState.using(player)
                ? ViaOffhandState.get(player) : player.inventory.getCurrentItem();
        if (ViaModernItemUsePhysics.sameSourceItem(player.getItemInUse(), held)) {
            // Only replace the reference; retain the real remaining count. Modern's
            // updatingUsingItem performs precisely this same-item (not same-stack) rebind.
            itemInUse = held;
        }
    }

    @Redirect(method = "onUpdate", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/entity/player/EntityPlayer;onItemUseFinish()V", ordinal = 0),
            require = 1, expect = 1, allow = 1)
    private void boop$awaitServerUseCompletion(EntityPlayer player) {
        // This is only the legacy <=0 timer fallback, not handleStatusUpdate(9), the
        // server-side completion call, explicit release, inventory replacement or death.
        if (boop$modernUseTarget(player)
                && ViaModernItemUsePhysics.awaitsServerCompletion(player.getItemInUse())) return;
        onItemUseFinish();
    }

    @Redirect(method = "stopUsingItem", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/item/ItemStack;onPlayerStoppedUsing(Lnet/minecraft/world/World;Lnet/minecraft/entity/player/EntityPlayer;I)V"),
            require = 1, expect = 1, allow = 1)
    private void boop$modernCrossbowRelease(ItemStack stack, World world, EntityPlayer player, int remaining) {
        // The real RELEASE_USE_ITEM packet was already sent by PlayerControllerMP.
        // Offhand actions never invoke a native start callback and remain server-owned.
        // In particular old bow release consumes main-inventory ammo and damages the
        // confirmed offhand stack even in a remote world. The native clear still follows.
        if (ViaOffhandState.using(player) && ViaOffhandBridge.active()
                || boop$modernUseTarget(player) && (ViaModernItemUsePhysics.isCrossbow(stack)
                    || ViaModernItemUsePhysics.isSpear(stack))) return;
        // Match the main-hand bow start path: modern prioritizes the confirmed offhand
        // arrow, while the old callback would consume native inventory ammo instead.
        if (player.getHeldItem() == stack && ViaHooks.nativeInteractionSessionIdentity(player) != null
                && stack.getItem() instanceof ItemBow
                && ViaModernItemUsePhysics.isHeldProjectile(ViaOffhandState.get(player), false)) return;
        stack.onPlayerStoppedUsing(world, player, remaining);
    }

    @Unique
    private static boolean boop$modernUseTarget(EntityPlayer player) {
        return ViaHooks.nativeInteractionSessionIdentity(player) != null
                || ViaOffhandState.using(player) && ViaOffhandBridge.active();
    }
}
