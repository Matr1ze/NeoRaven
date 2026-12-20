package xyz.daikirai.mixin.via.client;

import net.minecraft.client.multiplayer.PlayerControllerMP;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.item.ItemStack;
import net.minecraft.network.Packet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import xyz.daikirai.via.modern.ViaInventoryBridge;

@Mixin(PlayerControllerMP.class)
public abstract class MixinPlayerControllerMPInventoryVia {
   @Unique
   private ViaInventoryBridge.Prediction boop$inventoryPrediction;

   @Inject(method = "windowClick", at = @At("HEAD"), require = 1)
   private void boop$startInventoryClick(int window, int slot, int button, int mode, EntityPlayer player, CallbackInfoReturnable<ItemStack> cir) {
      this.boop$inventoryPrediction = null;
   }

   @Redirect(
      method = "windowClick",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/inventory/Container;slotClick(IIILnet/minecraft/entity/player/EntityPlayer;)Lnet/minecraft/item/ItemStack;"
      ),
      require = 1
   )
   private ItemStack boop$captureInventoryClick(Container container, int slot, int button, int mode, EntityPlayer player) {
      if (!ViaInventoryBridge.active()) {
         return container.func_75144_a(slot, button, mode, player);
      }

      ItemStack[] before = ViaInventoryBridge.before(container);
      ItemStack result = ViaInventoryBridge.click(container, slot, button, mode, player);
      this.boop$inventoryPrediction = ViaInventoryBridge.after(container, player, before);
      return result;
   }

   @ModifyArg(
      method = "windowClick",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/client/network/NetHandlerPlayClient;addToSendQueue(Lnet/minecraft/network/Packet;)V"),
      index = 0,
      require = 1
   )
   private Packet<?> boop$attachInventoryPrediction(Packet<?> packet) {
      ViaInventoryBridge.attach(packet, this.boop$inventoryPrediction);
      this.boop$inventoryPrediction = null;
      return packet;
   }
}
