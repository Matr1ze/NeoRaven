package xyz.daikirai.mixin;

import java.io.IOException;
import net.minecraft.client.gui.GuiOptions;
import net.minecraft.client.gui.GuiScreen;
import org.lwjgl.input.Keyboard;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;
import xyz.daikirai.gui.onyx.menu.SettingsStyle;
import xyz.daikirai.gui.onyx.render.GuiOpenAnimation;

@Mixin(GuiScreen.class)
public abstract class MixinGuiScreen {
   @Shadow
   protected abstract void func_73869_a(char var1, int var2) throws IOException;

   @Inject(method = "handleKeyboardInput", at = @At("HEAD"), cancellable = true)
   private void onyx$committedText(CallbackInfo ci) throws IOException {
      char character = Keyboard.getEventCharacter();
      if (Keyboard.getEventKey() == 0 && character >= ' ' && character != 127) {
         this.func_73869_a(character, 0);
         ci.cancel();
      }
   }

   @Inject(method = "drawWorldBackground", at = @At("HEAD"), cancellable = true)
   private void onyx$separateBackground(int tint, CallbackInfo ci) {
      if (GuiOpenAnimation.skipsBackground((GuiScreen)(Object)this)) {
         ci.cancel();
      }
   }

   @ModifyArgs(method = "drawWorldBackground", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiScreen;drawGradientRect(IIIIII)V"))
   private void onyx$backgroundOpacity(Args args) {
      args.set(4, GuiOpenAnimation.backgroundColor(args.<Integer>get(4)));
      args.set(5, GuiOpenAnimation.backgroundColor(args.<Integer>get(5)));
   }

   @ModifyVariable(method = "handleMouseInput", at = @At("STORE"), ordinal = 0)
   private int onyx$mouseX(int x) {
      return GuiOpenAnimation.mouseX((GuiScreen)(Object)this, x);
   }

   @ModifyVariable(method = "handleMouseInput", at = @At("STORE"), ordinal = 1)
   private int onyx$mouseY(int y) {
      return GuiOpenAnimation.mouseY((GuiScreen)(Object)this, y);
   }

   @Inject(method = "mouseClicked(III)V", at = @At("HEAD"), cancellable = true)
   private void onyx$optionsStyleButton(int mouseX, int mouseY, int button, CallbackInfo ci) {
      GuiScreen screen = (GuiScreen)(Object)this;
      if (screen.getClass() == GuiOptions.class && SettingsStyle.clickOverVanilla(screen, mouseX, mouseY, button)) {
         ci.cancel();
      }
   }
}
