package xyz.daikirai.mixin.via.client;

import com.viaversion.viaversion.api.minecraft.Vector3d;
import xyz.daikirai.via.modern.ViaModernParticleBridge;
import xyz.daikirai.via.modern.ViaModernVelocityProtocol;
import xyz.daikirai.via.modern.ViaWindChargeExplosionProtocol;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.entity.Entity;
import net.minecraft.network.play.server.S12PacketEntityVelocity;
import net.minecraft.network.play.server.S27PacketExplosion;
import net.minecraft.network.play.server.S2APacketParticles;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Apply modern source data only after packet listeners and the native thread guard. */
@Mixin(NetHandlerPlayClient.class)
public abstract class MixinNetHandlerModernVia {
    @Inject(method = "handleParticles", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/network/PacketThreadUtil;checkThreadAndEnqueue(Lnet/minecraft/network/Packet;Lnet/minecraft/network/INetHandler;Lnet/minecraft/util/IThreadListener;)V",
            shift = At.Shift.AFTER), cancellable = true, require = 1)
    private void neoraven$modernParticles(S2APacketParticles packet, CallbackInfo callback) {
        if (ViaModernParticleBridge.handle(packet)) callback.cancel();
    }

    @Redirect(method = "handleEntityVelocity", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/entity/Entity;setVelocity(DDD)V"), require = 1)
    private void neoraven$exactModernVelocity(Entity entity, double x, double y, double z,
                                               S12PacketEntityVelocity packet) {
        Vector3d modern = ViaModernVelocityProtocol.movement(packet);
        if (modern == null) entity.setVelocity(x, y, z);
        else entity.setVelocity(modern.x(), modern.y(), modern.z());
    }

    @Inject(method = "handleExplosion", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/network/PacketThreadUtil;checkThreadAndEnqueue(Lnet/minecraft/network/Packet;Lnet/minecraft/network/INetHandler;Lnet/minecraft/util/IThreadListener;)V",
            shift = At.Shift.AFTER), cancellable = true, require = 1)
    private void neoraven$modernWindExplosion(S27PacketExplosion packet, CallbackInfo callback) {
        if (ViaWindChargeExplosionProtocol.handle(packet)) callback.cancel();
    }
}
