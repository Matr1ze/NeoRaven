package xyz.daikirai.mixin.via.inventory;

import net.minecraft.inventory.Container;
import net.minecraft.inventory.IInventory;
import net.minecraft.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import xyz.daikirai.via.modern.ViaOffhandInventory;

@Mixin(Container.class)
public abstract class MixinContainerOffhandVia {
   @Redirect(
      method = "slotClick",
      at = @At(value = "FIELD", target = "Lnet/minecraft/inventory/Slot;inventory:Lnet/minecraft/inventory/IInventory;", opcode = 180),
      require = 2,
      expect = 2,
      allow = 2
   )
   private IInventory boop$offhandOwner(Slot slot) {
      return ViaOffhandInventory.ownerInventory(slot);
   }
}
