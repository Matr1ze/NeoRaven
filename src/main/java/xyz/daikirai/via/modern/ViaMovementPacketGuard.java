package xyz.daikirai.via.modern;

import com.viaversion.viabackwards.protocol.v1_21_2to1_21.Protocol1_21_2To1_21;
import com.viaversion.viabackwards.protocol.v1_21_2to1_21.storage.BackwardsStorables1_21_2;
import com.viaversion.viaversion.api.Via;
import com.viaversion.viaversion.api.connection.StorableObject;
import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.protocol.version.ProtocolVersion;
import com.viaversion.viaversion.api.type.Types;
import com.viaversion.viaversion.protocols.v26_2to26_3.packet.ServerboundPackets26_3;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufAllocator;
import java.lang.ref.WeakReference;

final class ViaMovementPacketGuard implements StorableObject {
   private boolean sentPosition;
   private boolean deferred;
   private double x;
   private double y;
   private double z;
   private boolean deferredRotation;
   private float yaw;
   private float pitch;
   private WeakReference<Object> nativePlayer;
   private boolean nativeFlags;
   private boolean horizontalCollision;
   private int lastFlags;

   private ViaMovementPacketGuard() {
   }

   private static boolean applies(UserConnection user) {
      return ViaNativePlayerState.isModernConnection(user) && ProtocolVersion.v26_3.equals(user.getProtocolInfo().serverProtocolVersion());
   }

   static void captureNativeFlags(UserConnection user, Object player, boolean horizontalCollision) {
      if (applies(user) && player != null) {
         ViaMovementPacketGuard guard = user.get(ViaMovementPacketGuard.class);
         if (guard == null) {
            guard = new ViaMovementPacketGuard();
            user.put(guard);
         }

         if (guard.nativePlayer == null || guard.nativePlayer.get() != player) {
            guard.nativePlayer = new WeakReference<>(player);
            guard.lastFlags = 0;
            guard.discardDeferred();
         }

         guard.nativeFlags = true;
         guard.horizontalCollision = horizontalCollision;
      }
   }

   static ByteBuf outgoing(UserConnection user, ByteBuf packet, ByteBufAllocator allocator) throws Exception {
      ByteBuf result = positionGuard(user, packet, allocator);
      if (result != null && applies(user)) {
         ViaMovementPacketGuard guard = user.get(ViaMovementPacketGuard.class);
         if (guard != null && guard.nativeFlags) {
            Protocol1_21_2To1_21 protocol = Via.getManager().getProtocolManager().getProtocol(Protocol1_21_2To1_21.class);
            BackwardsStorables1_21_2 storables = user.storables(protocol);
            if (storables.clientVehicleStorage() != null) {
               return result;
            }

            ByteBuf input = result.duplicate();
            int id = Types.VAR_INT.readPrimitive(input);
            if (id != ServerboundPackets26_3.MOVE_PLAYER_POS.getId()
               && id != ServerboundPackets26_3.MOVE_PLAYER_POS_ROT.getId()
               && id != ServerboundPackets26_3.MOVE_PLAYER_ROT.getId()
               && id != ServerboundPackets26_3.MOVE_PLAYER_STATUS_ONLY.getId()) {
               return result;
            }

            int offset = result.writerIndex() - 1;
            int flags = result.getUnsignedByte(offset) & -3 | (guard.horizontalCollision ? 2 : 0);
            if (id == ServerboundPackets26_3.MOVE_PLAYER_STATUS_ONLY.getId() && flags == guard.lastFlags) {
               if (result != packet) {
                  result.release();
               }

               return null;
            } else {
               if (result.getUnsignedByte(offset) != flags) {
                  if (result == packet) {
                     result = allocator.buffer(packet.readableBytes());
                     result.writeBytes(packet, packet.readerIndex(), packet.readableBytes());
                  }

                  result.setByte(result.writerIndex() - 1, flags);
               }

               guard.lastFlags = flags;
               return result;
            }
         } else {
            return result;
         }
      } else {
         return result;
      }
   }

   private static ByteBuf positionGuard(UserConnection user, ByteBuf packet, ByteBufAllocator allocator) throws Exception {
      if (!applies(user)) {
         return packet;
      }

      ByteBuf input = packet.duplicate();
      int id = Types.VAR_INT.readPrimitive(input);
      ViaMovementPacketGuard guard = user.get(ViaMovementPacketGuard.class);
      if (id == ServerboundPackets26_3.ACCEPT_TELEPORTATION.getId()) {
         if (guard != null) {
            guard.discardDeferred();
         }

         return packet;
      } else {
         boolean position = id == ServerboundPackets26_3.MOVE_PLAYER_POS.getId() || id == ServerboundPackets26_3.MOVE_PLAYER_POS_ROT.getId();
         boolean rotation = id == ServerboundPackets26_3.MOVE_PLAYER_ROT.getId() || id == ServerboundPackets26_3.MOVE_PLAYER_POS_ROT.getId();
         if (!position && !rotation && id != ServerboundPackets26_3.MOVE_PLAYER_STATUS_ONLY.getId()) {
            return packet;
         }

         if (guard == null) {
            guard = new ViaMovementPacketGuard();
            user.put(guard);
         }

         if (guard.deferred) {
            Protocol1_21_2To1_21 protocol = Via.getManager().getProtocolManager().getProtocol(Protocol1_21_2To1_21.class);
            BackwardsStorables1_21_2 storables = user.storables(protocol);
            if (storables.clientVehicleStorage() != null) {
               guard.discardDeferred();
            }
         }

         if (position) {
            if (!guard.sentPosition) {
               ByteBuf result = packet;
               if (guard.deferred && guard.deferredRotation && !rotation) {
                  double x = input.readDouble();
                  double y = input.readDouble();
                  double z = input.readDouble();
                  byte flags = input.readByte();
                  result = allocator.buffer(34);

                  try {
                     Types.VAR_INT.writePrimitive(result, ServerboundPackets26_3.MOVE_PLAYER_POS_ROT.getId());
                     result.writeDouble(x).writeDouble(y).writeDouble(z);
                     result.writeFloat(guard.yaw).writeFloat(guard.pitch).writeByte(flags);
                  } catch (Exception | Error failure) {
                     result.release();
                     throw failure;
                  }
               }

               guard.sentPosition = true;
               guard.discardDeferred();
               return result;
            } else {
               guard.x = input.readDouble();
               guard.y = input.readDouble();
               guard.z = input.readDouble();
               if (rotation) {
                  guard.deferredRotation = true;
                  guard.yaw = input.readFloat();
                  guard.pitch = input.readFloat();
               }

               guard.deferred = true;
               return null;
            }
         } else if (!guard.sentPosition && guard.deferred) {
            float yaw = rotation ? input.readFloat() : guard.yaw;
            float pitch = rotation ? input.readFloat() : guard.pitch;
            byte flags = input.readByte();
            boolean includeRotation = rotation || guard.deferredRotation;
            ByteBuf replacement = allocator.buffer(34);

            try {
               Types.VAR_INT
                  .writePrimitive(replacement, (includeRotation ? ServerboundPackets26_3.MOVE_PLAYER_POS_ROT : ServerboundPackets26_3.MOVE_PLAYER_POS).getId());
               replacement.writeDouble(guard.x).writeDouble(guard.y).writeDouble(guard.z);
               if (includeRotation) {
                  replacement.writeFloat(yaw).writeFloat(pitch);
               }

               replacement.writeByte(flags);
            } catch (Exception | Error failure) {
               replacement.release();
               throw failure;
            }

            guard.sentPosition = true;
            guard.discardDeferred();
            return replacement;
         } else {
            if (rotation) {
               guard.deferredRotation = false;
            }

            return packet;
         }
      }
   }

   static void endTick(UserConnection user) {
      ViaMovementPacketGuard guard = user.get(ViaMovementPacketGuard.class);
      if (guard != null) {
         guard.sentPosition = false;
      }
   }

   static void vehicleTick(UserConnection user) {
      ViaMovementPacketGuard guard = user.get(ViaMovementPacketGuard.class);
      if (guard != null) {
         guard.discardDeferred();
         guard.sentPosition = false;
         guard.nativeFlags = false;
      }
   }

   private void discardDeferred() {
      this.deferred = false;
      this.deferredRotation = false;
   }

   static void incoming(UserConnection user, ByteBuf packet) {
      if (applies(user) && packet.isReadable()) {
         int id = packet.getUnsignedByte(packet.readerIndex());
         if (id == 7 || id == 8) {
            ViaMovementPacketGuard guard = user.get(ViaMovementPacketGuard.class);
            if (guard != null) {
               guard.discardDeferred();
               if (id == 7) {
                  guard.nativeFlags = false;
                  guard.lastFlags = 0;
                  guard.nativePlayer = null;
               }
            }
         }
      }
   }
}
