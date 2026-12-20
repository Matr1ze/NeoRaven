package xyz.daikirai.mixin.via.inventory;

import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import xyz.daikirai.via.modern.ViaInventoryBridge;

@Mixin(ItemStack.class)
public abstract class MixinItemStackInventoryVia {
   @Inject(method = "getMaxStackSize", at = @At("RETURN"), cancellable = true, require = 1)
   private void boop$modernStackLimit(CallbackInfoReturnable<Integer> callback) {
      if (ViaInventoryBridge.active()) {
         callback.setReturnValue(ViaInventoryBridge.stackLimit((ItemStack)(Object)this, callback.getReturnValue()));
      }
   }
}
