package xyz.daikirai.mixin;

import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiButton;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import xyz.daikirai.gui.onyx.render.VanillaButtons;

@Mixin(GuiButton.class)
public abstract class MixinGuiButton extends Gui {
   @Shadow
   protected boolean field_146123_n;

   @Redirect(method = "drawButton", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiButton;drawTexturedModalRect(IIIIII)V", ordinal = 0))
   private void onyx$buttonSurface(GuiButton button, int x, int y, int u, int v, int w, int h) {
      if (!VanillaButtons.textButton(button)) {
         button.func_73729_b(x, y, u, v, w, h);
      } else if (!VanillaButtons.sliderButton(button)) {
         VanillaButtons.surface(button, this.field_146123_n, false, this.field_73735_i);
      }
   }

   @Redirect(method = "drawButton", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiButton;drawTexturedModalRect(IIIIII)V", ordinal = 1))
   private void onyx$skipSecondTextureSlice(GuiButton button, int x, int y, int u, int v, int w, int h) {
      if (!VanillaButtons.textButton(button)) {
         button.func_73729_b(x, y, u, v, w, h);
      }
   }

   @Redirect(
      method = "drawButton",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/gui/GuiButton;drawCenteredString(Lnet/minecraft/client/gui/FontRenderer;Ljava/lang/String;III)V"
      )
   )
   private void onyx$buttonLabel(GuiButton button, FontRenderer font, String label, int x, int y, int color) {
      if (VanillaButtons.textButton(button)) {
         VanillaButtons.label(button, font, label, color, this.field_73735_i);
      } else {
         button.func_73732_a(font, label, x, y, color);
      }
   }
}
