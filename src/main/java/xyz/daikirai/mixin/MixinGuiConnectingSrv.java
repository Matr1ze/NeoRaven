package xyz.daikirai.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.multiplayer.GuiConnecting;
import net.minecraft.client.multiplayer.ServerAddress;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.WorldClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import xyz.daikirai.client.ServerSrv;

/** Displays the connection screen while the SRV lookup runs. */
@Mixin(GuiConnecting.class)
public class MixinGuiConnectingSrv {

    @Shadow
    private void connect(String ip, int port) {
    }

    @Redirect(method = "<init>(Lnet/minecraft/client/gui/GuiScreen;Lnet/minecraft/client/Minecraft;Lnet/minecraft/client/multiplayer/ServerData;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ServerAddress;fromString(Ljava/lang/String;)Lnet/minecraft/client/multiplayer/ServerAddress;"))
    private ServerAddress onyx$parseAddress(String address) {
        return ServerSrv.parseForConnect(address);
    }

    @Redirect(method = {
            "<init>(Lnet/minecraft/client/gui/GuiScreen;Lnet/minecraft/client/Minecraft;Lnet/minecraft/client/multiplayer/ServerData;)V",
            "<init>(Lnet/minecraft/client/gui/GuiScreen;Lnet/minecraft/client/Minecraft;Ljava/lang/String;I)V"
    }, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Minecraft;loadWorld(Lnet/minecraft/client/multiplayer/WorldClient;)V"))
    private void onyx$unloadForConnection(Minecraft mc, WorldClient world) {
        if (mc.theWorld != null || mc.getIntegratedServer() != null) {
            mc.loadWorld(world);
        }
    }

    @Redirect(method = "<init>(Lnet/minecraft/client/gui/GuiScreen;Lnet/minecraft/client/Minecraft;Lnet/minecraft/client/multiplayer/ServerData;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/GuiConnecting;connect(Ljava/lang/String;I)V"))
    private void onyx$connectServer(GuiConnecting screen, String host, int port, GuiScreen parent,
                                    Minecraft mc, ServerData server) {
        if (!server.isOnLAN() && ServerSrv.usesSrv(server.serverIP)) {
            onyx$resolveAndConnect(screen, host, port);
        } else {
            connect(host, port);
        }
    }

    @Redirect(method = "<init>(Lnet/minecraft/client/gui/GuiScreen;Lnet/minecraft/client/Minecraft;Ljava/lang/String;I)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/GuiConnecting;connect(Ljava/lang/String;I)V"))
    private void onyx$resolveAndConnect(GuiConnecting screen, String host, int port) {
        if (port != 25565 || !ServerSrv.usesSrv(host)) {
            connect(host, port);
            return;
        }
        Minecraft mc = Minecraft.getMinecraft();
        Thread worker = new Thread(() -> {
            String[] address = ServerSrv.resolve(host, port);
            mc.addScheduledTask(() -> {
                if (mc.currentScreen == screen) {
                    connect(address[0], Integer.parseInt(address[1]));
                }
            });
        }, "NeoRaven SRV Resolver");
        worker.setDaemon(true);
        worker.start();
    }
}
