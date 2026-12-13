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

import java.util.logging.Level;
import java.lang.ref.WeakReference;

/** Native controls which a proxy cannot recover from the 1.8 movement packet format. */
public final class ViaNativePlayerState implements StorableObject {
    private int lastInput;
    private boolean inputDirty;
    private WeakReference<Object> nativePlayerIdentity;

    private ViaNativePlayerState() { }

    public static boolean isModernConnection(UserConnection connection) {
        return isNativeConnectionAtLeast(connection, ProtocolVersion.v1_21_2);
    }

    public static boolean usesModernCollisionShapes(UserConnection connection) {
        return isNativeConnectionAtLeast(connection, ProtocolVersion.v1_9);
    }

    public static boolean usesModernSneakTiming(UserConnection connection) {
        return isNativeConnectionAtLeast(connection, ProtocolVersion.v1_14);
    }

    /** Terrain/fluid rules verified against the exact bundled official 26.3 client. */
    public static boolean usesModernTerrainPhysics(UserConnection connection) {
        return isNativeConnectionAtLeast(connection, ProtocolVersion.v26_3)
                && ProtocolVersion.v26_3.equals(connection.getProtocolInfo().serverProtocolVersion());
    }

    /** Interaction semantics checked against the exact 26.3 client, including cosmetic swings. */
    public static boolean usesModernInteractionPackets(UserConnection connection) {
        return isNativeConnectionAtLeast(connection, ProtocolVersion.v26_3)
                && ProtocolVersion.v26_3.equals(connection.getProtocolInfo().serverProtocolVersion());
    }

    public static int movementPhysicsMode(UserConnection connection) {
        if (!isNativeConnectionAtLeast(connection, ProtocolVersion.v1_9)) return 0;
        return connection.getProtocolInfo().serverProtocolVersion()
                .newerThanOrEqualTo(ProtocolVersion.v1_21_5) ? 2 : 1;
    }

    private static boolean isNativeConnectionAtLeast(UserConnection connection, ProtocolVersion minimum) {
        if (connection == null || !connection.isClientSide() || !connection.shouldTransformPacket()) return false;
        ProtocolInfo info = connection.getProtocolInfo();
        return ProtocolVersion.v1_8.equals(info.protocolVersion())
                && info.serverProtocolVersion() != null
                && info.serverProtocolVersion().newerThanOrEqualTo(minimum)
                && info.getClientState() == State.PLAY && info.getServerState() == State.PLAY;
    }

    /** 1.8 checks before incrementing its reminder counter, whereas modern clients pre-increment. */
    public static int reminderTicks(UserConnection connection, int original) {
        return isModernConnection(connection) ? 19 : original;
    }

    /** Match the modern position-report threshold without changing simulated motion or coordinates. */
    public static double positionThreshold(UserConnection connection, double original) {
        return isModernConnection(connection) ? 4.0E-8D : original;
    }

    /** Runs on this connection's event loop, before the native tick submits its movement. */
    public static void captureInput(UserConnection connection, int flags) {
        if (!isModernConnection(connection) || connection.get(PlayerStorage.class) == null) return;
        ViaNativePlayerState state = state(connection);
        flags &= 0x7F;
        if (flags == state.lastInput && !state.inputDirty) return;
        PacketWrapper packet = PacketWrapper.create(ServerboundPackets1_21_2.PLAYER_INPUT, connection);
        packet.write(Types.BYTE, (byte) flags);
        packet.sendToServer(Protocol1_21_2To1_21.class);
        state.lastInput = flags;
        state.inputDirty = false;
    }

    /** A respawn replaces the native player while retaining the network connection. */
    public static void captureInput(UserConnection connection, int flags, Object nativePlayer) {
        if (!isModernConnection(connection) || connection.get(PlayerStorage.class) == null) return;
        ViaNativePlayerState state = state(connection);
        if (nativePlayer != null && state.nativePlayerIdentity == null) {
            // Initial attachment can follow vehicle input; preserve its pending foot resync.
            state.nativePlayerIdentity = new WeakReference<Object>(nativePlayer);
        } else if (nativePlayer != null && state.nativePlayerIdentity.get() != nativePlayer) {
            state.nativePlayerIdentity = new WeakReference<Object>(nativePlayer);
            // The new server player starts with EMPTY input. Keep change-only semantics,
            // but do not deduplicate held keys against the previous player's last input.
            state.lastInput = 0;
            state.inputDirty = false;
        }
        captureInput(connection, flags);
    }

    /** Supplies the view angles absent from native C08 before Via constructs modern USE_ITEM. */
    public static void captureRotation(UserConnection connection, float yaw, float pitch) {
        if (!isModernConnection(connection)) return;
        PlayerRotationStorage rotation = connection.get(PlayerRotationStorage.class);
        if (rotation != null) rotation.setRotation(yaw, pitch);
    }

    /**
     * Uses the real controls above instead of ViaBackwards' displacement-based input guess.
     * Returning false retains the original task for other native versions and vehicle handling.
     */
    public static boolean finishTick(UserConnection connection, PlayerStorage player) {
        if (!isModernConnection(connection) || player == null) return false;
        Protocol1_21_2To1_21 protocol = Via.getManager().getProtocolManager().getProtocol(Protocol1_21_2To1_21.class);
        EntityTracker tracker = connection.getEntityTracker(protocol);
        if (tracker == null || !tracker.hasClientEntityId()) return true;
        BackwardsStorables1_21_2 storables = connection.storables(protocol);
        if (storables.clientVehicleStorage() != null) {
            // Vehicle input follows its existing translation. Reassert the real foot input on exit.
            state(connection).inputDirty = true;
            ViaMovementPacketGuard.vehicleTick(connection);
            return false;
        }
        // Never fall back to the position heuristic merely because this tick had no input change.
        // Its private previous-position fields are deliberately unused on this native path.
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
