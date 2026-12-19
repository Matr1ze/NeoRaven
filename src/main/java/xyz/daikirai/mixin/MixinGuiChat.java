package xyz.daikirai.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.daikirai.gui.ChatInput;
import xyz.daikirai.gui.ChatPanel;
import xyz.daikirai.module.ChatCommandsModule;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.render.ChatModule;

/** Leave editing, command history, IME and component actions on the original GuiChat. */
@Mixin(GuiChat.class)
public abstract class MixinGuiChat extends GuiScreen {
    @Shadow protected GuiTextField inputField;

    @Inject(method = "initGui", at = @At("RETURN"))
    private void clickgui$layoutInput(CallbackInfo ci) {
        ChatModule settings = ChatModule.get();
        if (settings == null) return;
        inputField.xPosition = Math.round(ChatPanel.LEFT + 5);
        inputField.yPosition = height - fontRendererObj.FONT_HEIGHT - 8;
        inputField.width = settings.width(width) - 10;
        inputField.height = fontRendererObj.FONT_HEIGHT + 3;
        inputField.setSelectionPos(inputField.getSelectionEnd());
    }

    @Inject(method = "autocompletePlayerNames", at = @At("HEAD"), cancellable = true)
    private void clickgui$localCommands(CallbackInfo ci) {
        if (ChatModule.get() != null && ModuleManager.chatCommands.isEnabled()
                && inputField.getText().startsWith(ChatCommandsModule.prefix)) ci.cancel();
    }

    @Redirect(method = "drawScreen", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiChat;drawRect(IIIII)V", ordinal = 0))
    private void clickgui$inputBackdrop(int left, int top, int right, int bottom, int color) {
        if (ChatModule.get() == null) drawRect(left, top, right, bottom, color);
    }

    @Redirect(method = "drawScreen", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiTextField;drawTextBox()V"))
    private void clickgui$input(GuiTextField field) {
        if (ChatModule.get() == null) field.drawTextBox();
        else ChatInput.draw(field, field.width + 10, height, fontRendererObj.FONT_HEIGHT, Minecraft.getSystemTime());
    }

    @Redirect(method = "mouseClicked", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiTextField;mouseClicked(III)V"))
    private void clickgui$clickInput(GuiTextField field, int x, int y, int button) {
        if (ChatModule.get() != null) {
            x = ChatInput.unscale(x, ChatPanel.LEFT + (field.width + 10) / 2F);
            y = ChatInput.unscale(y, height - ChatPanel.LEFT - (fontRendererObj.FONT_HEIGHT + 7.5F) / 2);
        }
        field.mouseClicked(x, y, button);
    }
}
