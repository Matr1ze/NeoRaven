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

/** Enforces 26.3's one position-bearing movement per real client tick. */
final class ViaMovementPacketGuard implements StorableObject {
    private boolean sentPosition;
    private boolean deferred;
    private double x, y, z;
    private boolean deferredRotation;
    private float yaw, pitch;
    private java.lang.ref.WeakReference<Object> nativePlayer;
    private boolean nativeFlags, horizontalCollision;
    private int lastFlags; // LocalPlayer starts lastOnGround/lastHorizontalCollision at false.

    private ViaMovementPacketGuard() { }

    private static boolean applies(UserConnection user) {
        return ViaNativePlayerState.isModernConnection(user)
                && ProtocolVersion.v26_3.equals(user.getProtocolInfo().serverProtocolVersion());
    }

    /**
     * Returns the borrowed original, a new owned replacement, or null to consume an extra move.
     * Only the final MOVE_PLAYER_* packets are counted: ACCEPT_TELEPORTATION embeds coordinates
     * in 26.3, but it is a separate acknowledgement and must never consume this allowance.
     */
    /** Main-thread values are copied into the connection event loop before its native C03. */
    static void captureNativeFlags(UserConnection user,Object player,boolean horizontalCollision) {
        if(!applies(user) || player==null)return;
        ViaMovementPacketGuard guard=user.get(ViaMovementPacketGuard.class);
        if(guard==null){guard=new ViaMovementPacketGuard();user.put(guard);}
        if(guard.nativePlayer==null || guard.nativePlayer.get()!=player) {
            guard.nativePlayer=new java.lang.ref.WeakReference<Object>(player);
            guard.lastFlags=0;
            guard.discardDeferred();
        }
        guard.nativeFlags=true;
        guard.horizontalCollision=horizontalCollision;
    }

    static ByteBuf outgoing(UserConnection user, ByteBuf packet, ByteBufAllocator allocator) throws Exception {
        ByteBuf result=positionGuard(user,packet,allocator);
        if(result==null || !applies(user))return result;
        ViaMovementPacketGuard guard=user.get(ViaMovementPacketGuard.class);
        if(guard==null || !guard.nativeFlags)return result;
        Protocol1_21_2To1_21 protocol=Via.getManager().getProtocolManager().getProtocol(Protocol1_21_2To1_21.class);
        BackwardsStorables1_21_2 storables=user.storables(protocol);
        // The first passenger Rot precedes END, where vehicleTick clears the foot snapshot.
        // Passenger sends neither consume nor update LocalPlayer's walking flag history.
        if(storables.clientVehicleStorage()!=null)return result;
        ByteBuf input=result.duplicate();
        int id=Types.VAR_INT.readPrimitive(input);
        if(id!=ServerboundPackets26_3.MOVE_PLAYER_POS.getId()
                && id!=ServerboundPackets26_3.MOVE_PLAYER_POS_ROT.getId()
                && id!=ServerboundPackets26_3.MOVE_PLAYER_ROT.getId()
                && id!=ServerboundPackets26_3.MOVE_PLAYER_STATUS_ONLY.getId())return result;
        int offset=result.writerIndex()-1;
        int flags=(result.getUnsignedByte(offset)&~2)|(guard.horizontalCollision?2:0);
        if(id==ServerboundPackets26_3.MOVE_PLAYER_STATUS_ONLY.getId() && flags==guard.lastFlags) {
            if(result!=packet)result.release();
            return null;
        }
        if(result.getUnsignedByte(offset)!=flags) {
            if(result==packet) {
                result=allocator.buffer(packet.readableBytes());
                result.writeBytes(packet,packet.readerIndex(),packet.readableBytes());
            }
            result.setByte(result.writerIndex()-1,flags);
        }
        guard.lastFlags=flags;
        return result;
    }

    private static ByteBuf positionGuard(UserConnection user, ByteBuf packet, ByteBufAllocator allocator) throws Exception {
        if (!applies(user)) return packet;
        ByteBuf input = packet.duplicate();
        int id = Types.VAR_INT.readPrimitive(input);
        ViaMovementPacketGuard guard = user.get(ViaMovementPacketGuard.class);
        if (id == ServerboundPackets26_3.ACCEPT_TELEPORTATION.getId()) {
            if (guard != null) guard.discardDeferred();
            return packet;
        }
        boolean position = id == ServerboundPackets26_3.MOVE_PLAYER_POS.getId()
                || id == ServerboundPackets26_3.MOVE_PLAYER_POS_ROT.getId();
        boolean rotation = id == ServerboundPackets26_3.MOVE_PLAYER_ROT.getId()
                || id == ServerboundPackets26_3.MOVE_PLAYER_POS_ROT.getId();
        if (!position && !rotation && id != ServerboundPackets26_3.MOVE_PLAYER_STATUS_ONLY.getId()) return packet;
        if (guard == null) {
            guard = new ViaMovementPacketGuard();
            user.put(guard);
        }
        if (guard.deferred) {
            Protocol1_21_2To1_21 protocol = Via.getManager().getProtocolManager().getProtocol(Protocol1_21_2To1_21.class);
            BackwardsStorables1_21_2 storables = user.storables(protocol);
            // Mounting is applied before movement, whereas finishTick runs afterwards.
            // Never upgrade the first vehicle tick with a held pre-mount foot position.
            if (storables.clientVehicleStorage() != null) guard.discardDeferred();
        }
        if (position) {
            if (!guard.sentPosition) {
                ByteBuf result = packet;
                if (guard.deferred && guard.deferredRotation && !rotation) {
                    // A new C04 supersedes held coordinates, but legacy lastReportedYaw has
                    // also advanced past a held C06. Its still-unsent look must survive.
                    double x = input.readDouble(), y = input.readDouble(), z = input.readDouble();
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
                guard.discardDeferred(); // A newer native position supersedes an older held one.
                return result;
            }
            // 26.3 rejects a second hasPosition() packet before CLIENT_TICK_END, even when
            // both coordinates are identical. Do not manufacture a tick to legalize it.
            guard.x = input.readDouble(); guard.y = input.readDouble(); guard.z = input.readDouble();
            if (rotation) {
                guard.deferredRotation = true;
                guard.yaw = input.readFloat(); guard.pitch = input.readFloat();
            }
            guard.deferred = true;
            return null;
        }
        if (guard.sentPosition || !guard.deferred) {
            // This look-only packet is going out now, so an older held look must not
            // overwrite it when its deferred position is carried into the next tick.
            if (rotation) guard.deferredRotation = false;
            return packet;
        }
        // Legacy lastReportedPos already advanced when the held packet was created. If the
        // next real tick is stationary it sends only status; carry the latest held position
        // on that tick instead of leaving the server stale until the 20-tick reminder.
        float yaw = rotation ? input.readFloat() : guard.yaw;
        float pitch = rotation ? input.readFloat() : guard.pitch;
        byte flags = input.readByte();
        boolean includeRotation = rotation || guard.deferredRotation;
        ByteBuf replacement = allocator.buffer(34);
        try {
            Types.VAR_INT.writePrimitive(replacement, (includeRotation
                    ? ServerboundPackets26_3.MOVE_PLAYER_POS_ROT : ServerboundPackets26_3.MOVE_PLAYER_POS).getId());
            replacement.writeDouble(guard.x).writeDouble(guard.y).writeDouble(guard.z);
            if (includeRotation) replacement.writeFloat(yaw).writeFloat(pitch);
            replacement.writeByte(flags);
        } catch (Exception | Error failure) {
            replacement.release();
            throw failure;
        }
        guard.sentPosition = true;
        guard.discardDeferred();
        return replacement;
    }

    /** The real platform tick hook calls this only after it sends CLIENT_TICK_END. */
    static void endTick(UserConnection user) {
        ViaMovementPacketGuard guard = user.get(ViaMovementPacketGuard.class);
        if (guard != null) guard.sentPosition = false;
    }

    static void vehicleTick(UserConnection user) {
        ViaMovementPacketGuard guard = user.get(ViaMovementPacketGuard.class);
        if (guard != null) {
            guard.discardDeferred();
            guard.sentPosition = false;
            guard.nativeFlags = false; // Passenger Rot packets do not update LocalPlayer's walking flags.
        }
    }

    private void discardDeferred() {
        deferred = false;
        deferredRotation = false;
    }

    /** Native S08 corrections invalidate movement held before the server repositioned us. */
    static void incoming(UserConnection user, ByteBuf packet) {
        if (!applies(user) || !packet.isReadable()) return;
        int id = packet.getUnsignedByte(packet.readerIndex());
        if (id != 0x07 && id != 0x08) return; // Native respawn or player correction.
        ViaMovementPacketGuard guard = user.get(ViaMovementPacketGuard.class);
        if (guard != null) {
            guard.discardDeferred();
            if(id==0x07){guard.nativeFlags=false;guard.lastFlags=0;guard.nativePlayer=null;}
        }
    }
}
