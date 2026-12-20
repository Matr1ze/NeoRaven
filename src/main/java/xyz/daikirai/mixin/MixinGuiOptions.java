package xyz.daikirai.mixin;

import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiLockIconButton;
import net.minecraft.client.gui.GuiOptions;
import net.minecraft.client.gui.GuiScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.daikirai.gui.onyx.menu.SettingsStyle;
import xyz.daikirai.gui.onyx.render.VanillaButtons;

@Mixin(GuiOptions.class)
public abstract class MixinGuiOptions extends GuiScreen {
   @Shadow
   private GuiButton field_175357_i;
   @Shadow
   private GuiLockIconButton field_175356_r;

   @Inject(method = "initGui", at = @At("TAIL"))
   private void onyx$groupDifficulty(CallbackInfo ci) {
      if (this.field_175357_i != null
         && this.field_175356_r != null
         && this.field_146292_n.contains(this.field_175357_i)
         && this.field_146292_n.contains(this.field_175356_r)) {
         VanillaButtons.groupDifficulty(this.field_175357_i, this.field_175356_r);
      }
   }

   @Inject(method = "drawScreen(IIF)V", at = @At("TAIL"))
   private void onyx$drawStyleButton(int mouseX, int mouseY, float partialTicks, CallbackInfo ci) {
      SettingsStyle.drawOverVanilla((GuiOptions)(Object)this, mouseX, mouseY);
   }
}
