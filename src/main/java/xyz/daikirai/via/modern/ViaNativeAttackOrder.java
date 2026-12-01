package xyz.daikirai.via.modern;

import com.viaversion.viarewind.protocol.v1_9to1_8.storage.PlayerPositionTracker;
import com.viaversion.viaversion.api.connection.UserConnection;

/** Finishes the real native click by flushing, not duplicating, ViaRewind's queued animation. */
public final class ViaNativeAttackOrder {
    private ViaNativeAttackOrder() { }

    /** Runs on the connection event loop, after the native attack's own outbound write. */
    public static void finishAttack(UserConnection connection) {
        if (!ViaNativePlayerState.usesModernInteractionPackets(connection)) return;
        PlayerPositionTracker position = connection.get(PlayerPositionTracker.class);
        if (position != null) position.sendAnimations();
    }
}
