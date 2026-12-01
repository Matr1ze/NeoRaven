package xyz.daikirai.mixin.via.client;

import xyz.daikirai.via.modern.ViaHooks;
import xyz.daikirai.via.modern.ViaModernItemUsePhysics;
import xyz.daikirai.via.modern.ViaModernWorldProtocol;
import xyz.daikirai.via.modern.ViaOffhandState;
import xyz.daikirai.via.modern.ViaPearlCooldown;
import net.minecraft.client.multiplayer.PlayerControllerMP;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemBow;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Restores only the native use state missing from identified modern substitute items. */
@Mixin(PlayerControllerMP.class)
public abstract class MixinPlayerControllerMPItemUseVia {
    @Redirect(method = "onPlayerRightClick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/item/ItemStack;onItemUse(Lnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/world/World;Lnet/minecraft/util/BlockPos;Lnet/minecraft/util/EnumFacing;FFF)Z"),
            require = 2, expect = 2, allow = 2)
    private boolean boop$shieldIsNotBannerPlacement(ItemStack stack, EntityPlayer player, World world,
                                                   BlockPos pos, EnumFacing side, float x, float y, float z) {
        // Leave the preceding block activation and use-on packet intact. Returning PASS
        // lets Minecraft reach its ordinary air-use fallback, as a real shield does.
        if (ViaHooks.nativeInteractionSessionIdentity(player) != null) {
            if (ViaPearlCooldown.coolingDown(player, stack)) return false;
            if (ViaModernItemUsePhysics.isShield(stack)) return false;
            if (ViaModernWorldProtocol.shouldSuppressGlowstonePlacement(stack, ViaModernWorldProtocol.state(pos))) return false;
        }
        // The server handles 26.3 respawn-anchor activation from the C08 already sent above.
        // The old glowstone ItemBlock would otherwise predict a block beside its obsidian proxy.
        return stack.onItemUse(player, world, pos, side, x, y, z);
    }

    @Redirect(method = "sendUseItem", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/item/ItemStack;useItemRightClick(Lnet/minecraft/world/World;Lnet/minecraft/entity/player/EntityPlayer;)Lnet/minecraft/item/ItemStack;"),
            require = 1, expect = 1, allow = 1)
    private ItemStack boop$modernUseState(ItemStack stack, World world, EntityPlayer player) {
        // The enclosing method already sent USE_ITEM, as modern clients do even on cooldown.
        if (ViaPearlCooldown.coolingDown(player, stack)) return stack;
        if (player.getHeldItem() == stack && ViaHooks.nativeInteractionSessionIdentity(player) != null) {
            if (ViaModernItemUsePhysics.isSpyglass(stack)) {
                player.setItemInUse(stack, ViaModernItemUsePhysics.continuousUseDuration(stack));
                return stack;
            }
            // Rewind represents a shield with a banner, which otherwise sends USE_ITEM but
            // never sets the native player's item-in-use flag or applies any walking slowdown.
            if (ViaModernItemUsePhysics.isShield(stack) || ViaModernItemUsePhysics.isSpear(stack)) {
                player.setItemInUse(stack, 72000);
                return stack;
            }
            if (ViaModernItemUsePhysics.isCrossbow(stack)) {
                if (!ViaModernItemUsePhysics.isChargedCrossbow(stack)
                        && (player.capabilities.isCreativeMode || player.inventory.hasItem(Items.arrow)
                        || ViaModernItemUsePhysics.isHeldProjectile(ViaOffhandState.get(player), true))) {
                    player.setItemInUse(stack, 72000);
                }
                // Do not call the replacement bow: a charged crossbow fires on this use,
                // and charging must never invoke the bow's arrow-loose callback locally.
                return stack;
            }
            if (stack.getItem() instanceof ItemBow
                    && ViaModernItemUsePhysics.isHeldProjectile(ViaOffhandState.get(player), false)) {
                // The old bow only searches the 36 native inventory slots. The modern server
                // uses the real offhand ammunition; start its local draw without moving ammo.
                player.setItemInUse(stack, stack.getMaxItemUseDuration());
                return stack;
            }
        }
        // The native callback may consume the final projectile; capture its identity first.
        ViaPearlCooldown.predict(player, stack);
        return stack.useItemRightClick(world, player);
    }
}
