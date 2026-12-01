package xyz.daikirai.mixin.via.client;

import xyz.daikirai.via.modern.ViaSmithingProtocol;
import xyz.daikirai.via.modern.ViaSmithingScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.network.play.server.S2DPacketOpenWindow;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(NetHandlerPlayClient.class)
public abstract class MixinNetHandlerSmithingVia {
    @Inject(method="handleOpenWindow",at=@At(value="INVOKE",target="Lnet/minecraft/network/PacketThreadUtil;checkThreadAndEnqueue(Lnet/minecraft/network/Packet;Lnet/minecraft/network/INetHandler;Lnet/minecraft/util/IThreadListener;)V",shift=At.Shift.AFTER),cancellable=true,require=1,expect=1,allow=1)
    private void boop$openSmithing(S2DPacketOpenWindow packet, CallbackInfo callback) {
        if (!ViaSmithingProtocol.GUI_ID.equals(packet.getGuiId()) || packet.getSlotCount() != 4) return;
        Minecraft client = Minecraft.getMinecraft();
        if (client.thePlayer == null) return;
        ViaSmithingScreen screen = new ViaSmithingScreen(client.thePlayer.inventory, packet.getWindowTitle());
        client.displayGuiScreen(screen);
        client.thePlayer.openContainer = screen.inventorySlots;
        client.thePlayer.openContainer.windowId = packet.getWindowId();
        callback.cancel();
    }
}
