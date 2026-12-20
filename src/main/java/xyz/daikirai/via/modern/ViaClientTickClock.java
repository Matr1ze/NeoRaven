package xyz.daikirai.via.modern;

import com.viaversion.viabackwards.protocol.v1_21_2to1_21.storage.PlayerStorage;
import com.viaversion.viaversion.api.connection.ProtocolInfo;
import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.protocol.packet.State;
import com.viaversion.viaversion.api.protocol.version.ProtocolVersion;
import io.netty.buffer.ByteBuf;

final class ViaClientTickClock {
   private ViaClientTickClock() {
   }

   static boolean isNativeMovement(UserConnection connection, ByteBuf packet) {
      ProtocolInfo info = connection.getProtocolInfo();
      if (connection.isClientSide()
         && connection.shouldTransformPacket()
         && ProtocolVersion.v1_8.equals(info.protocolVersion())
         && info.serverProtocolVersion() != null
         && !info.serverProtocolVersion().olderThan(ProtocolVersion.v1_21_2)
         && info.getClientState() == State.PLAY
         && info.getServerState() == State.PLAY
         && packet.isReadable()) {
         int id = packet.getUnsignedByte(packet.readerIndex());
         return id >= 3 && id <= 6;
      } else {
         return false;
      }
   }

   static void movementTranslated(UserConnection connection) {
      PlayerStorage player = connection.get(PlayerStorage.class);
      if (player != null) {
         if (!player.endTick()) {
            player.endTick();
         }
      }
   }
}
