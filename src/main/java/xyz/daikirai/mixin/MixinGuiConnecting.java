package xyz.daikirai.mixin;

import net.minecraft.client.multiplayer.GuiConnecting;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiButton;
import org.lwjgl.input.Keyboard;
import net.minecraft.client.resources.I18n;
import net.minecraft.network.NetworkManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.daikirai.gui.onyx.menu.ConnectionDialog;
import xyz.daikirai.client.UiLanguage;

/**
 * Replaces the "Connecting to the server..." dirt screen with the client's loading overlay.
 *
 * <p>The vanilla button still handles clicks and the vanilla screen owns the connection.</p>
 */
@Mixin(GuiConnecting.class)
public abstract class MixinGuiConnecting extends GuiScreen {

    @Shadow
    private NetworkManager networkManager;

    @Inject(method = "initGui", at = @At("RETURN"))
    private void onyx$placeCancel(CallbackInfo ci) {
        for (GuiButton button : buttonList) {
            if (button.id == 0) ConnectionDialog.placeCancel(button, width, height);
        }
    }

    @Inject(method = "keyTyped", at = @At("HEAD"), cancellable = true)
    private void onyx$escape(char c, int key, CallbackInfo ci) throws java.io.IOException {
        if (key != Keyboard.KEY_ESCAPE) return;
        for (GuiButton button : buttonList) {
            if (button.id == 0 && button.enabled && button.visible) {
                actionPerformed(button);
                ci.cancel();
                return;
            }
        }
    }

    @Inject(method = "drawScreen", at = @At("HEAD"), cancellable = true)
    private void clickgui$loadingOverlay(int mouseX, int mouseY, float partialTicks, CallbackInfo ci) {
        String status = UiLanguage.isChinese()
                ? UiLanguage.text(networkManager == null ? "Connecting to server..." : "Logging in...")
                : I18n.format(networkManager == null ? "connect.connecting" : "connect.authorizing");
        ConnectionDialog.render(width, height, mouseX, mouseY, status, true);
        ci.cancel();
    }
}
