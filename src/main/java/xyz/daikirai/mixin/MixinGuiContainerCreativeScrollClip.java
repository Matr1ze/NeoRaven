package xyz.daikirai.mixin;

import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.gui.inventory.GuiContainerCreative;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import xyz.daikirai.gui.onyx.render.UI;

@Mixin(GuiContainer.class)
public abstract class MixinGuiContainerCreativeScrollClip {
   @Shadow
   protected int field_147009_r;
   @Unique
   private boolean clickgui$catalogClip;

   @Shadow
   private void func_146977_a(Slot slot) {
      throw new AssertionError();
   }

   @Redirect(
      method = "drawScreen",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/inventory/GuiContainer;drawSlot(Lnet/minecraft/inventory/Slot;)V")
   )
   private void clickgui$drawClippedCatalog(GuiContainer gui, Slot slot) {
      boolean catalog = this.clickgui$isCatalogSlot(slot);
      if (catalog && !this.clickgui$catalogClip) {
         UI.pushVanillaClip(8.0F, 17.0F, 170.0F, 107.0F);
         this.clickgui$catalogClip = true;
      } else if (!catalog && this.clickgui$catalogClip) {
         UI.popVanillaClip();
         this.clickgui$catalogClip = false;
      }

      if (!catalog || slot.field_75221_f < 107 && slot.field_75221_f + 16 > 17) {
         this.func_146977_a(slot);
      }
   }

   @Inject(method = "isMouseOverSlot", at = @At("HEAD"), cancellable = true)
   private void clickgui$onlyHitVisibleCatalog(Slot slot, int mouseX, int mouseY, CallbackInfoReturnable<Boolean> cir) {
      int y = mouseY - this.field_147009_r;
      if (this.clickgui$isCatalogSlot(slot) && (y < 17 || y >= 107 || slot.field_75221_f >= 107)) {
         cir.setReturnValue(false);
      }
   }

   @Unique
   private boolean clickgui$isCatalogSlot(Slot slot) {
      Object screen = this;
      return screen instanceof GuiContainerCreative
         && slot.field_75222_d < 54
         && ((GuiContainerCreative)screen).func_147056_g() != CreativeTabs.field_78036_m.func_78021_a();
   }
}
