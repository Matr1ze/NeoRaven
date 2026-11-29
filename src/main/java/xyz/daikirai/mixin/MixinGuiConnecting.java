package xyz.daikirai.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.multiplayer.GuiConnecting;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.resources.I18n;
import net.minecraft.network.NetworkManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.daikirai.gui.onyx.LoadingOverlay;
import xyz.daikirai.gui.onyx.Text;

/**
 * Replaces the "Connecting to the server..." dirt screen with the client's loading overlay.
 *
 * <p>The vanilla button still handles clicks and the vanilla screen owns the connection.</p>
 */
@Mixin(GuiConnecting.class)
public class MixinGuiConnecting {

    @Shadow
    private NetworkManager networkManager;

    @Inject(method = "drawScreen", at = @At("HEAD"), cancellable = true)
    private void clickgui$loadingOverlay(int mouseX, int mouseY, float partialTicks, CallbackInfo ci) {
        Minecraft mc = Minecraft.getMinecraft();
        ScaledResolution resolution = new ScaledResolution(mc);
        ServerData server = mc.getCurrentServerData();
        String title = I18n.format(this.networkManager == null ? "connect.connecting" : "connect.authorizing");
        // The address, like vanilla: the name is useless when the address was typed in directly
        // ("Direct Connect"), and the address is the thing the player is waiting on.
        String subtitle = server == null ? "" : Text.strip(server.serverIP == null ? server.serverName : server.serverIP);
        LoadingOverlay.renderConnecting(resolution.getScaledWidth(), resolution.getScaledHeight(), title, subtitle,
                mouseX, mouseY);
        ci.cancel();
    }
}
