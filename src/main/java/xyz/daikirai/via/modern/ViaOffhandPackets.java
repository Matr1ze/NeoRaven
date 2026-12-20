package xyz.daikirai.via.modern;

import com.viaversion.viarewind.protocol.v1_9to1_8.Protocol1_9To1_8;
import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.minecraft.BlockPosition;
import com.viaversion.viaversion.api.protocol.packet.PacketWrapper;
import com.viaversion.viaversion.api.type.Types;
import com.viaversion.viaversion.protocols.v1_8to1_9.packet.ServerboundPackets1_9;

public final class ViaOffhandPackets {
   private ViaOffhandPackets() {
   }

   public static void swap(UserConnection user) {
      if (ViaNativePlayerState.usesModernCollisionShapes(user)) {
         PacketWrapper packet = PacketWrapper.create(ServerboundPackets1_9.PLAYER_ACTION, user);
         packet.write(Types.VAR_INT, 6);
         packet.write(Types.BLOCK_POSITION1_8, new BlockPosition(0, 0, 0));
         packet.write(Types.UNSIGNED_BYTE, (short)0);
         packet.sendToServer(Protocol1_9To1_8.class);
      }
   }

   public static void use(UserConnection user, float yaw, float pitch) {
      if (ViaNativePlayerState.usesModernCollisionShapes(user)) {
         ViaNativePlayerState.captureRotation(user, yaw, pitch);
         PacketWrapper packet = PacketWrapper.create(ServerboundPackets1_9.USE_ITEM, user);
         packet.write(Types.VAR_INT, 1);
         packet.sendToServer(Protocol1_9To1_8.class);
      }
   }

   public static void useOnBlock(UserConnection user, BlockPosition pos, int face, float x, float y, float z) {
      if (ViaNativePlayerState.usesModernCollisionShapes(user)) {
         PacketWrapper packet = PacketWrapper.create(ServerboundPackets1_9.USE_ITEM_ON, user);
         packet.write(Types.BLOCK_POSITION1_8, pos);
         packet.write(Types.VAR_INT, face);
         packet.write(Types.VAR_INT, 1);
         packet.write(Types.UNSIGNED_BYTE, cursor(x));
         packet.write(Types.UNSIGNED_BYTE, cursor(y));
         packet.write(Types.UNSIGNED_BYTE, cursor(z));
         packet.sendToServer(Protocol1_9To1_8.class);
      }
   }

   private static short cursor(float value) {
      return (short)Math.max(0, Math.min(16, (int)(value * 16.0F)));
   }

   public static void swing(UserConnection user) {
      if (ViaNativePlayerState.usesModernCollisionShapes(user)) {
         PacketWrapper packet = PacketWrapper.create(ServerboundPackets1_9.SWING, user);
         packet.write(Types.VAR_INT, 1);
         packet.sendToServer(Protocol1_9To1_8.class);
      }
   }

   public static void interact(UserConnection user, int id, float x, float y, float z) {
      if (ViaNativePlayerState.usesModernCollisionShapes(user)) {
         PacketWrapper at = PacketWrapper.create(ServerboundPackets1_9.INTERACT, user);
         at.write(Types.VAR_INT, id);
         at.write(Types.VAR_INT, 2);
         at.write(Types.FLOAT, x);
         at.write(Types.FLOAT, y);
         at.write(Types.FLOAT, z);
         at.write(Types.VAR_INT, 1);
         at.sendToServer(Protocol1_9To1_8.class);
         if (!ViaNativePlayerState.usesModernInteractionPackets(user)) {
            PacketWrapper packet = PacketWrapper.create(ServerboundPackets1_9.INTERACT, user);
            packet.write(Types.VAR_INT, id);
            packet.write(Types.VAR_INT, 0);
            packet.write(Types.VAR_INT, 1);
            packet.sendToServer(Protocol1_9To1_8.class);
         }
      }
   }
}
