package xyz.daikirai.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiButtonLanguage;
import net.minecraft.client.gui.GuiLockIconButton;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.daikirai.gui.onyx.render.VanillaButtons;

@Mixin(
   value = {GuiButtonLanguage.class, GuiLockIconButton.class},
   targets = {"net.minecraft.client.gui.GuiScreenBook$NextPageButton", "net.minecraft.client.gui.GuiMerchant$MerchantButton"}
)
public abstract class MixinGuiIconButtons extends GuiButton {
   protected MixinGuiIconButtons() {
      super(0, 0, 0, "");
   }

   @Inject(method = "drawButton", at = @At("HEAD"), cancellable = true)
   private void onyx$drawIconButton(Minecraft mc, int mouseX, int mouseY, CallbackInfo ci) {
      ci.cancel();
      if (this.field_146125_m) {
         this.field_146123_n = mouseX >= this.field_146128_h
            && mouseY >= this.field_146129_i
            && mouseX < this.field_146128_h + this.field_146120_f
            && mouseY < this.field_146129_i + this.field_146121_g;
         GuiButton button = this;
         String glyph;
         if (button instanceof GuiButtonLanguage) {
            glyph = "\ue894";
         } else if (button instanceof GuiLockIconButton) {
            glyph = ((GuiLockIconButton)button).func_175230_c() ? "\ue897" : "\ue898";
         } else {
            glyph = this.field_146127_k == 1 ? "\ue5cc" : "\ue5cb";
         }

         VanillaButtons.icon(button, this.field_146123_n, glyph, this.field_73735_i);
      }
   }
}
