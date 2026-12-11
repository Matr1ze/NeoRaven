package xyz.daikirai.mixin;

import net.minecraft.client.gui.GuiOptions;
import net.minecraft.client.gui.GuiScreen;
import java.io.IOException;
import org.lwjgl.input.Keyboard;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Mixin;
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
    @Shadow protected abstract void keyTyped(char typedChar, int keyCode) throws IOException;

    /** LWJGL 2 may emit committed IME text as KEY_NONE on either key-state edge. */
    @Inject(method = "handleKeyboardInput", at = @At("HEAD"), cancellable = true)
    private void onyx$committedText(CallbackInfo ci) throws IOException {
        char character = Keyboard.getEventCharacter();
        if (Keyboard.getEventKey() == Keyboard.KEY_NONE
                && character >= 32 && character != 127) {
            keyTyped(character, Keyboard.KEY_NONE);
            ci.cancel();
        }
    }

    @Inject(method = "drawScreen(IIF)V", at = @At("RETURN"))
    private void neoraven$renderImeComposition(int mouseX, int mouseY, float partialTicks, CallbackInfo ci) {
        if (xyz.daikirai.module.client.ImeCompatibilityModule.instance != null
                && xyz.daikirai.module.client.ImeCompatibilityModule.instance.isEnabled()
                && xyz.daikirai.module.client.ImeCompatibilityModule.instance.renderImeInGame()) {
            xyz.daikirai.gui.onyx.render.ImeOverlay.render();
        }
    }

    @Inject(method = "drawWorldBackground", at = @At("HEAD"), cancellable = true)
    private void onyx$separateBackground(int tint, CallbackInfo ci) {
        if (GuiOpenAnimation.skipsBackground((GuiScreen) (Object) this)) ci.cancel();
    }

    @ModifyArgs(method = "drawWorldBackground", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiScreen;drawGradientRect(IIIIII)V"))
    private void onyx$backgroundOpacity(Args args) {
        args.set(4, GuiOpenAnimation.backgroundColor((Integer) args.get(4)));
        args.set(5, GuiOpenAnimation.backgroundColor((Integer) args.get(5)));
    }

    @ModifyVariable(method = "handleMouseInput", at = @At("STORE"), ordinal = 0)
    private int onyx$mouseX(int x) {
        return GuiOpenAnimation.mouseX((GuiScreen) (Object) this, x);
    }

    @ModifyVariable(method = "handleMouseInput", at = @At("STORE"), ordinal = 1)
    private int onyx$mouseY(int y) {
        return GuiOpenAnimation.mouseY((GuiScreen) (Object) this, y);
    }

    /**
     * The options-style button also has to be clickable on the vanilla options screen. That screen
     * does not override {@code mouseClicked} (it lets {@code GuiScreen} walk its button list), so
     * the hook lives here and filters by the exact target class.
     */
    @Inject(method = "mouseClicked(III)V", at = @At("HEAD"), cancellable = true)
    private void onyx$optionsStyleButton(int mouseX, int mouseY, int button, CallbackInfo ci) {
        GuiScreen screen = (GuiScreen) (Object) this;
        if (screen.getClass() == GuiOptions.class
                && SettingsStyle.clickOverVanilla(screen, mouseX, mouseY, button)) {
            ci.cancel();
        }
    }
}
