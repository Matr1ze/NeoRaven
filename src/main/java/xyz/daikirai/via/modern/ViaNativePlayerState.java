package xyz.daikirai.via.modern;

import com.viaversion.viabackwards.protocol.v1_21_2to1_21.Protocol1_21_2To1_21;
import com.viaversion.viabackwards.protocol.v1_21_2to1_21.storage.BackwardsStorables1_21_2;
import com.viaversion.viabackwards.protocol.v1_21_2to1_21.storage.PlayerStorage;
import com.viaversion.viabackwards.protocol.v1_21to1_20_5.storage.PlayerRotationStorage;
import com.viaversion.viaversion.api.Via;
import com.viaversion.viaversion.api.connection.ProtocolInfo;
import com.viaversion.viaversion.api.connection.StorableObject;
import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.data.entity.EntityTracker;
import com.viaversion.viaversion.api.protocol.packet.PacketWrapper;
import com.viaversion.viaversion.api.protocol.packet.State;
import com.viaversion.viaversion.api.protocol.version.ProtocolVersion;
import com.viaversion.viaversion.api.type.Types;
import com.viaversion.viaversion.protocols.v1_21to1_21_2.packet.ServerboundPackets1_21_2;
import java.lang.ref.WeakReference;
import java.util.logging.Level;

public final class ViaNativePlayerState implements StorableObject {
   private int lastInput;
   private boolean inputDirty;
   private WeakReference<Object> nativePlayerIdentity;

   private ViaNativePlayerState() {
   }

   public static boolean isModernConnection(UserConnection connection) {
      return isNativeConnectionAtLeast(connection, ProtocolVersion.v1_21_2);
   }

   public static boolean usesModernCollisionShapes(UserConnection connection) {
      return isNativeConnectionAtLeast(connection, ProtocolVersion.v1_9);
   }

   public static boolean usesModernSneakTiming(UserConnection connection) {
      return isNativeConnectionAtLeast(connection, ProtocolVersion.v1_14);
   }

   public static boolean usesModernTerrainPhysics(UserConnection connection) {
      return isNativeConnectionAtLeast(connection, ProtocolVersion.v26_3) && ProtocolVersion.v26_3.equals(connection.getProtocolInfo().serverProtocolVersion());
   }

   public static boolean usesModernInteractionPackets(UserConnection connection) {
      return isNativeConnectionAtLeast(connection, ProtocolVersion.v26_3) && ProtocolVersion.v26_3.equals(connection.getProtocolInfo().serverProtocolVersion());
   }

   public static int movementPhysicsMode(UserConnection connection) {
      if (!isNativeConnectionAtLeast(connection, ProtocolVersion.v1_9)) {
         return 0;
      } else {
         return connection.getProtocolInfo().serverProtocolVersion().newerThanOrEqualTo(ProtocolVersion.v1_21_5) ? 2 : 1;
      }
   }

   private static boolean isNativeConnectionAtLeast(UserConnection connection, ProtocolVersion minimum) {
      if (connection != null && connection.isClientSide() && connection.shouldTransformPacket()) {
         ProtocolInfo info = connection.getProtocolInfo();
         return ProtocolVersion.v1_8.equals(info.protocolVersion())
            && info.serverProtocolVersion() != null
            && info.serverProtocolVersion().newerThanOrEqualTo(minimum)
            && info.getClientState() == State.PLAY
            && info.getServerState() == State.PLAY;
      } else {
         return false;
      }
   }

   public static int reminderTicks(UserConnection connection, int original) {
      return isModernConnection(connection) ? 19 : original;
   }

   public static double positionThreshold(UserConnection connection, double original) {
      return isModernConnection(connection) ? 4.0E-8 : original;
   }

   public static void captureInput(UserConnection connection, int flags) {
      if (isModernConnection(connection) && connection.get(PlayerStorage.class) != null) {
         ViaNativePlayerState state = state(connection);
         flags &= 127;
         if (flags != state.lastInput || state.inputDirty) {
            PacketWrapper packet = PacketWrapper.create(ServerboundPackets1_21_2.PLAYER_INPUT, connection);
            packet.write(Types.BYTE, (byte)flags);
            packet.sendToServer(Protocol1_21_2To1_21.class);
            state.lastInput = flags;
            state.inputDirty = false;
         }
      }
   }

   public static void captureInput(UserConnection connection, int flags, Object nativePlayer) {
      if (isModernConnection(connection) && connection.get(PlayerStorage.class) != null) {
         ViaNativePlayerState state = state(connection);
         if (nativePlayer != null && state.nativePlayerIdentity == null) {
            state.nativePlayerIdentity = new WeakReference<>(nativePlayer);
         } else if (nativePlayer != null && state.nativePlayerIdentity.get() != nativePlayer) {
            state.nativePlayerIdentity = new WeakReference<>(nativePlayer);
            state.lastInput = 0;
            state.inputDirty = false;
         }

         captureInput(connection, flags);
      }
   }

   public static void captureRotation(UserConnection connection, float yaw, float pitch) {
      if (isModernConnection(connection)) {
         PlayerRotationStorage rotation = connection.get(PlayerRotationStorage.class);
         if (rotation != null) {
            rotation.setRotation(yaw, pitch);
         }
      }
   }

   public static boolean finishTick(UserConnection connection, PlayerStorage player) {
      if (isModernConnection(connection) && player != null) {
         Protocol1_21_2To1_21 protocol = Via.getManager().getProtocolManager().getProtocol(Protocol1_21_2To1_21.class);
         EntityTracker tracker = connection.getEntityTracker(protocol);
         if (tracker != null && tracker.hasClientEntityId()) {
            BackwardsStorables1_21_2 storables = connection.storables(protocol);
            if (storables.clientVehicleStorage() != null) {
               state(connection).inputDirty = true;
               ViaMovementPacketGuard.vehicleTick(connection);
               return false;
            }

            try {
               if (player.endTick()) {
                  PacketWrapper packet = PacketWrapper.create(ServerboundPackets1_21_2.CLIENT_TICK_END, connection);
                  packet.sendToServer(Protocol1_21_2To1_21.class);
                  ViaMovementPacketGuard.endTick(connection);
               }
            } catch (Throwable failure) {
               Via.getPlatform().getLogger().log(Level.SEVERE, "Error while sending native client tick end packet.", failure);
            }

            return true;
         } else {
            return true;
         }
      } else {
         return false;
      }
   }

   private static ViaNativePlayerState state(UserConnection connection) {
      ViaNativePlayerState state = connection.get(ViaNativePlayerState.class);
      if (state == null) {
         state = new ViaNativePlayerState();
         connection.put(state);
      }

      return state;
   }
}
