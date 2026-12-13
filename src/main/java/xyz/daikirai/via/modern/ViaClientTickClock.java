package xyz.daikirai.via.modern;

import com.viaversion.viabackwards.protocol.v1_21_2to1_21.storage.PlayerStorage;
import com.viaversion.viaversion.api.connection.ProtocolInfo;
import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.protocol.packet.State;
import com.viaversion.viaversion.api.protocol.version.ProtocolVersion;
import io.netty.buffer.ByteBuf;

/** Makes the native client tick the single clock for modern client-tick-end packets. */
final class ViaClientTickClock {
    private ViaClientTickClock() { }

    static boolean isNativeMovement(UserConnection connection, ByteBuf packet) {
        ProtocolInfo info = connection.getProtocolInfo();
        if (!connection.isClientSide() || !connection.shouldTransformPacket()
                || !ProtocolVersion.v1_8.equals(info.protocolVersion())
                || info.serverProtocolVersion() == null
                || info.serverProtocolVersion().olderThan(ProtocolVersion.v1_21_2)
                || info.getClientState() != State.PLAY || info.getServerState() != State.PLAY
                || !packet.isReadable()) return false;
        int id = packet.getUnsignedByte(packet.readerIndex());
        return id >= 0x03 && id <= 0x06;
    }

    static void movementTranslated(UserConnection connection) {
        PlayerStorage player = connection.get(PlayerStorage.class);
        if (player == null) return;
        // Via infers an early tick boundary from consecutive movements when it has only a
        // wall clock. We have the real client tick, so leave closure to its END callback.
        // This also keeps a native teleport reply and normal movement in the same client
        // tick without inventing another simulation tick. No packet is dropped or sent here.
        if (!player.endTick()) player.endTick();
    }
}
