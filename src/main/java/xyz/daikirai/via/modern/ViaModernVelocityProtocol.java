package xyz.daikirai.via.modern;

import com.viaversion.viabackwards.utils.VelocityUtil;
import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.minecraft.Vector3d;
import com.viaversion.viaversion.api.type.Types;
import com.viaversion.viaversion.protocols.v26_2to26_3.packet.ClientboundPackets26_3;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.PacketBuffer;
import net.minecraft.network.play.server.S12PacketEntityVelocity;

/** Retains the server's 26.3 movement vector through Via's lossy legacy-short conversion. */
public final class ViaModernVelocityProtocol {
    private ViaModernVelocityProtocol() { }

    /** Read a duplicate of this frame only: cancelled frames cannot leave a pending vector behind. */
    static Motion capture(UserConnection user, ByteBuf input) throws Exception {
        if (!ViaNativePlayerState.usesModernInteractionPackets(user)) return null;
        ByteBuf frame = input.duplicate();
        if (Types.VAR_INT.readPrimitive(frame) != ClientboundPackets26_3.SET_ENTITY_MOTION.getId()) return null;
        int entity = Types.VAR_INT.readPrimitive(frame);
        Vector3d movement = Types.MOVEMENT_VECTOR.read(frame);
        if (frame.isReadable()) return null;
        return new Motion(user, entity, movement);
    }

    /**
     * Replace just the decoded S12 frame with its native Packet object. MessageDeserializer's
     * ByteToMessageDecoder forwards objects unchanged, so no private bytes or extra packets are
     * needed. The normal NetworkManager listeners and main-thread scheduling still handle it.
     */
    static Object preserve(Motion motion, ByteBuf translated) throws Exception {
        if (motion == null) return translated;
        ByteBuf frame = translated.duplicate();
        if (Types.VAR_INT.readPrimitive(frame) != 0x12) return translated;
        MotionPacket packet = new MotionPacket(motion);
        packet.readPacketData(new PacketBuffer(frame));
        if (frame.isReadable() || !packet.matches()) return translated;
        translated.release();
        return packet;
    }

    /** Returns null after a reconnect or if an existing packet listener changes the legacy vector. */
    public static Vector3d movement(S12PacketEntityVelocity packet) {
        return movement(packet, ViaOffhandBridge.connection());
    }

    static Vector3d movement(S12PacketEntityVelocity packet, UserConnection current) {
        if (!(packet instanceof MotionPacket)) return null;
        MotionPacket exact = (MotionPacket) packet;
        return exact.motion.user == current && exact.matches() ? exact.motion.movement : null;
    }

    static final class Motion {
        final UserConnection user;
        final int entity;
        final Vector3d movement;
        Motion(UserConnection user, int entity, Vector3d movement) {
            this.user = user; this.entity = entity; this.movement = movement;
        }
    }

    /** Packet-owned metadata follows buffering, cancellation and scheduling of that exact packet. */
    private static final class MotionPacket extends S12PacketEntityVelocity {
        final Motion motion;
        MotionPacket(Motion motion) { this.motion = motion; }
        boolean matches() {
            return getEntityID() == motion.entity
                    && getMotionX() == VelocityUtil.toLegacyVelocity(motion.movement.x())
                    && getMotionY() == VelocityUtil.toLegacyVelocity(motion.movement.y())
                    && getMotionZ() == VelocityUtil.toLegacyVelocity(motion.movement.z());
        }
    }
}
