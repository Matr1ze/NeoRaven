package xyz.daikirai.via.modern;

import com.viaversion.viabackwards.protocol.v26_3to26_2.Protocol26_3To26_2;
import com.viaversion.viaversion.api.Via;
import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.minecraft.Holder;
import com.viaversion.viaversion.api.minecraft.Particle;
import com.viaversion.viaversion.api.minecraft.SoundEvent;
import com.viaversion.viaversion.api.minecraft.Vector3d;
import com.viaversion.viaversion.api.protocol.packet.State;
import com.viaversion.viaversion.api.protocol.AbstractProtocol;
import com.viaversion.viaversion.api.protocol.packet.mapping.PacketMapping;
import com.viaversion.viaversion.api.protocol.packet.mapping.PacketMappings;
import com.viaversion.viaversion.api.protocol.remapper.PacketHandler;
import com.viaversion.viarewind.protocol.v1_9to1_8.Protocol1_9To1_8;
import com.viaversion.viaversion.protocols.v1_8to1_9.packet.ClientboundPackets1_9;
import java.lang.reflect.Field;
import com.viaversion.viaversion.api.type.Types;
import com.viaversion.viaversion.protocols.v26_2to26_3.packet.ClientboundPackets26_3;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.network.PacketBuffer;
import net.minecraft.network.play.server.S27PacketExplosion;
import net.minecraft.util.BlockPos;

/** Retains one wind explosion's sound and exact push on its native packet, never a cross-packet queue. */
public final class ViaWindChargeExplosionProtocol {
    private static final ThreadLocal<Source> DECODING = new ThreadLocal<Source>();
    private static boolean installed;

    private ViaWindChargeExplosionProtocol() { }

    static void install() throws ReflectiveOperationException {
        if (installed) return;
        Protocol1_9To1_8 legacy = Via.getManager().getProtocolManager().getProtocol(Protocol1_9To1_8.class);
        Field field = AbstractProtocol.class.getDeclaredField("clientboundMappings"); field.setAccessible(true);
        PacketMappings mappings = (PacketMappings)field.get(legacy);
        for (ClientboundPackets1_9 type : new ClientboundPackets1_9[]{ClientboundPackets1_9.SOUND, ClientboundPackets1_9.CUSTOM_SOUND}) {
            PacketMapping mapping = mappings.mappedPacket(State.PLAY, type.getId());
            if (mapping == null) throw new IllegalStateException("Missing wind-burst sound mapping " + type);
            final PacketHandler original = mapping.handler();
            mapping.setHandler(wrapper -> {
                Source source = DECODING.get();
                // Via can emit a separate legacy sound while transforming this EXPLODE.
                // This context exists only during that one source frame's synchronous decode;
                // independent SOUND packets and ordinary explosions never see it.
                if (source != null && source.user == wrapper.user()) { wrapper.cancel(); return; }
                if (original != null) original.handle(wrapper);
            });
        }
        installed = true;
    }

    static Source currentDecode() { return DECODING.get(); }
    static void beginDecode(Source source) { if (source == null) DECODING.remove(); else DECODING.set(source); }
    static void endDecode(Source previous) { beginDecode(previous); }

    static Source capture(UserConnection user, ByteBuf input) throws Exception {
        if (!ViaNativePlayerState.usesModernTerrainPhysics(user)
                || user.getProtocolInfo().getServerState() != State.PLAY) return null;
        ByteBuf frame = input.duplicate();
        if (Types.VAR_INT.readPrimitive(frame) != ClientboundPackets26_3.EXPLODE.getId()) return null;
        Protocol26_3To26_2 protocol = Via.getManager().getProtocolManager().getProtocol(Protocol26_3To26_2.class);
        double x = frame.readDouble(), y = frame.readDouble(), z = frame.readDouble();
        frame.readFloat(); // Radius controls block debris, not wind sound volume.
        frame.readInt(); // Number of affected positions controls optional block-debris effects only.
        Vector3d push = frame.readBoolean() ? new Vector3d(frame.readDouble(), frame.readDouble(), frame.readDouble()) : null;
        Particle particle = protocol.getParticleRewriter().particleType().read(frame);
        Holder<SoundEvent> sound = Types.SOUND_EVENT.read(frame);
        String name = ViaModernSoundProtocol.normalize(sound.hasId()
                ? protocol.getMappingData().getFullSoundMappings().identifier(sound.id()) : sound.value().identifier());
        if (!isWindBurst(name)) return null;
        // Official WindCharge/BreezeWindCharge.explode pass WeightedList.of(), even when
        // ServerExplosion reports nonzero trigger-block positions. With no debris samples,
        // that block-count metadata creates no extra client effects. Preserve custom debris.
        if (Types.VAR_INT.readPrimitive(frame) != 0) return null;
        boolean playSound = frame.readBoolean();
        if (frame.isReadable()) return null;
        String particleName = protocol.getMappingData().getParticleMappings().identifier(particle.id());
        return new Source(user, name, x, y, z, push, particleName, playSound);
    }

    static boolean isWindBurst(String name) {
        name = ViaModernSoundProtocol.normalize(name);
        return "entity.wind_charge.wind_burst".equals(name) || "entity.breeze.wind_burst".equals(name);
    }

    static Object preserve(Source source, ByteBuf translated) throws Exception {
        if (source == null) return translated;
        ByteBuf frame = translated.duplicate();
        if (Types.VAR_INT.readPrimitive(frame) != 0x27) return translated;
        WindPacket packet = new WindPacket(source);
        packet.readPacketData(new PacketBuffer(frame));
        if (frame.isReadable()) return translated;
        packet.snapshot();
        translated.release();
        return packet;
    }

    static Source source(S27PacketExplosion packet, UserConnection current) {
        if (!(packet instanceof WindPacket)) return null;
        WindPacket wind = (WindPacket) packet;
        return wind.source.user == current && wind.matchesShape() ? wind.source : null;
    }

    /** Called after PacketThreadUtil and deferred-velocity flushing, with receive listeners finished. */
    public static boolean handle(S27PacketExplosion packet) {
        Source source = source(packet, ViaOffhandBridge.connection());
        if (source == null) return false;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.theWorld == null || mc.thePlayer == null) return false;
        applyImpulse(source, packet, mc.thePlayer);
        // Keep sound independent of particle creation, as on the modern client.
        if (source.playSound) ViaModernSoundProtocol.windBurst(source.user, source.name, source.x, source.y, source.z);
        if (mc.effectRenderer != null && source.particle != null)
            mc.effectRenderer.addEffect(new ViaModernParticle(mc.theWorld, source.particle, source.x, source.y, source.z, 1, 0, 0));
        return true; // S27's unconditional random.explode must not also run.
    }

    static void applyImpulse(Source source, S27PacketExplosion packet, EntityPlayer player) {
        if (player == null) return;
        WindPacket wind = (WindPacket) packet;
        if (!wind.matchesImpulse()) {
            // Receive listeners may scale/clear S27 motion. Keep its original wind sound,
            // but respect their current float vector instead of restoring server motion.
            player.motionX += packet.func_149149_c();
            player.motionY += packet.func_149144_d();
            player.motionZ += packet.func_149147_e();
        } else if (source.push != null) {
            player.motionX += source.push.x();
            player.motionY += source.push.y();
            player.motionZ += source.push.z();
        }
    }

    static final class Source {
        final UserConnection user;
        final String name, particle;
        final double x, y, z;
        final Vector3d push;
        final boolean playSound;
        Source(UserConnection user, String name, double x, double y, double z, Vector3d push, String particle, boolean playSound) {
            this.user = user; this.name = name; this.x = x; this.y = y; this.z = z;
            this.push = push; this.particle = particle; this.playSound = playSound;
        }
    }

    private static final class WindPacket extends S27PacketExplosion {
        final Source source;
        private double x, y, z;
        private float strength, pushX, pushY, pushZ;
        private List<BlockPos> blocks;
        WindPacket(Source source) { this.source = source; }
        void snapshot() {
            x = getX(); y = getY(); z = getZ(); strength = getStrength();
            pushX = func_149149_c(); pushY = func_149144_d(); pushZ = func_149147_e();
            blocks = new ArrayList<BlockPos>(getAffectedBlockPositions());
        }
        boolean matchesShape() {
            return Double.compare(x, getX()) == 0 && Double.compare(y, getY()) == 0 && Double.compare(z, getZ()) == 0
                    && Float.compare(strength, getStrength()) == 0 && blocks.equals(getAffectedBlockPositions());
        }
        boolean matchesImpulse() {
            return Float.compare(pushX, func_149149_c()) == 0 && Float.compare(pushY, func_149144_d()) == 0
                    && Float.compare(pushZ, func_149147_e()) == 0;
        }
    }
}
