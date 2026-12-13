package xyz.daikirai.mixin.via.client;

import xyz.daikirai.via.modern.ViaOffhandState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Keep the native using-item machinery on the selected hand without touching main inventory. */
@Mixin(EntityPlayer.class)
public abstract class MixinEntityPlayerOffhandVia {
    @Inject(method="clearItemInUse", at=@At("HEAD"), require=1, expect=1, allow=1)
    private void boop$clearOffhandHandState(CallbackInfo callback) {
        ViaOffhandState.released((EntityPlayer)(Object)this);
    }
    @Redirect(method="onUpdate", at=@At(value="INVOKE", target="Lnet/minecraft/entity/player/InventoryPlayer;getCurrentItem()Lnet/minecraft/item/ItemStack;", ordinal=0), require=1, expect=1, allow=1)
    private ItemStack boop$activeOffhandStack(InventoryPlayer inventory) {
        EntityPlayer player = (EntityPlayer)(Object)this;
        return ViaOffhandState.using(player) ? ViaOffhandState.get(player) : inventory.getCurrentItem();
    }

    @Inject(method="onItemUseFinish", at=@At("HEAD"), cancellable=true, require=1, expect=1, allow=1)
    private void boop$serverFinishesOffhand(CallbackInfo callback) {
        EntityPlayer player = (EntityPlayer)(Object)this;
        if (!ViaOffhandState.using(player)) return;
        ViaOffhandState.stop(player);
        callback.cancel();
    }
}
