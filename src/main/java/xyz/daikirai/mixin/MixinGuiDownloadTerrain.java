package xyz.daikirai.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiDownloadTerrain;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.resources.I18n;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.daikirai.gui.onyx.LoadingOverlay;
import xyz.daikirai.gui.onyx.Text;
import xyz.daikirai.gui.onyx.WorldTransferScreen;

/**
 * Same loading overlay for the "Downloading terrain" screen that follows a successful login, so the
 * join sequence does not flash back to the vanilla dirt background after the connect screen.
 */
@Mixin(GuiDownloadTerrain.class)
public class MixinGuiDownloadTerrain {

    @Inject(method = "drawScreen", at = @At("HEAD"), cancellable = true)
    private void clickgui$loadingOverlay(int mouseX, int mouseY, float partialTicks, CallbackInfo ci) {
        // Warp Transition covers the screen: no terrain screen on top of its sweep.
        if (xyz.daikirai.module.render.WarpTransitionModule.hidesLoadingScreen()) {
            ci.cancel();
            return;
        }
        Minecraft mc = Minecraft.getMinecraft();
        // Only initial login shares the animated connection dialog.
        if (WorldTransferScreen.inTransfer()) return;
        ScaledResolution resolution = new ScaledResolution(mc);
        if (!mc.isIntegratedServerRunning()) {
            String status = xyz.daikirai.client.UiLanguage.isChinese()
                    ? xyz.daikirai.client.UiLanguage.text("Downloading terrain...")
                    : I18n.format("multiplayer.downloadingTerrain");
            xyz.daikirai.gui.onyx.menu.ConnectionDialog.render(resolution.getScaledWidth(),
                    resolution.getScaledHeight(), mouseX, mouseY, status, false);
            return;
        }
        ServerData server = mc.getCurrentServerData();
        LoadingOverlay.render(resolution.getScaledWidth(), resolution.getScaledHeight(),
                I18n.format("multiplayer.downloadingTerrain"),
                server == null ? "" : Text.strip(server.serverName));
    }

    @Redirect(method = "drawScreen", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiDownloadTerrain;drawBackground(I)V"))
    private void clickgui$ownBackdrop(GuiDownloadTerrain screen, int tint) {
        if (WorldTransferScreen.inTransfer()) screen.drawBackground(tint);
    }

    @Redirect(method = "drawScreen", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiDownloadTerrain;drawCenteredString(Lnet/minecraft/client/gui/FontRenderer;Ljava/lang/String;III)V"))
    private void clickgui$ownStatus(GuiDownloadTerrain screen, FontRenderer font, String text, int x, int y, int color) {
        if (WorldTransferScreen.inTransfer()) screen.drawCenteredString(font, text, x, y, color);
    }
}
