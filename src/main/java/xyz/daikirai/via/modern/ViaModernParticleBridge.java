package xyz.daikirai.via.modern;

import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.data.ParticleMappings;
import com.viaversion.viaversion.api.minecraft.Particle;
import com.viaversion.viaversion.api.protocol.Protocol;
import com.viaversion.viaversion.api.type.Types;
import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.EntityFX;
import net.minecraft.network.play.server.S2APacketParticles;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * Keeps a small set of modern-only particles alive across the 26.3 -> 1.8 packet edge.
 *
 * <p>The old client cannot decode a modern particle id.  The protocol observer therefore puts
 * the source event in a per-connection queue and changes only the wire marker to the harmless
 * barrier particle.  The client packet handler consumes that marker and creates a local particle
 * with the modern source kind.  This keeps the source visual independent from Via's old-particle
 * fallback table while leaving ordinary particles on the normal translation path.</p>
 */
public final class ViaModernParticleBridge {
    /** A particle shared by 26.3 and 1.8, paired with an impossible count as a private marker. */
    static final String MARKER = "minecraft:cloud";
    static final int MARKER_COUNT = Integer.MIN_VALUE;

    private ViaModernParticleBridge() { }

    /** Reads the rest of LEVEL_PARTICLES and captures selected modern-only kinds. */
    static boolean observe(UserConnection user, Protocol protocol, ParticleMappings mappings,
                           com.viaversion.viaversion.api.protocol.packet.PacketWrapper wrapper,
                           Particle particle) throws Exception {
        // 26.3 added a second flag and replaced the old single speed value with
        // three per-axis speeds. Count is still encoded as a VarInt, and the
        // packet now ends with a randomization-mode enum. Consume every source
        // field before Via's next protocol stage sees the wrapper.
        boolean overrideLimiter = wrapper.passthrough(Types.BOOLEAN);
        boolean alwaysShow = wrapper.passthrough(Types.BOOLEAN);
        double x = wrapper.passthrough(Types.DOUBLE);
        double y = wrapper.passthrough(Types.DOUBLE);
        double z = wrapper.passthrough(Types.DOUBLE);
        float spreadX = wrapper.passthrough(Types.FLOAT);
        float spreadY = wrapper.passthrough(Types.FLOAT);
        float spreadZ = wrapper.passthrough(Types.FLOAT);
        float maxSpeedX = wrapper.passthrough(Types.FLOAT);
        float maxSpeedY = wrapper.passthrough(Types.FLOAT);
        float maxSpeedZ = wrapper.passthrough(Types.FLOAT);
        int count = wrapper.passthrough(Types.VAR_INT);
        int randomizationType = wrapper.passthrough(Types.VAR_INT);

        String source = mappings == null ? null : mappings.identifier(particle.id());
        if (!isModernOnly(source)) return false;

        int marker = mappings == null ? -1 : mappings.id(MARKER);
        if (marker < 0 || mappings.getNewId(marker) < 0) return false;
        enqueue(user, new Event(source, x, y, z, spreadX, spreadY, spreadZ,
                maxSpeedX, maxSpeedY, maxSpeedZ, count, overrideLimiter, alwaysShow,
                randomizationType, copyArguments(particle)));
        particle.setId(marker);
        particle.getArguments().clear();
        // Barrier is not a particle in the modern registry. Use a common no-argument
        // particle and reserve an impossible count so ordinary clouds cannot consume
        // the queued event before the marked packet reaches the client.
        wrapper.set(Types.VAR_INT, 0, MARKER_COUNT);
        return true;
    }

    private static List<Object> copyArguments(Particle particle) {
        List<Object> values = new ArrayList<Object>();
        if (particle != null && particle.getArguments() != null) values.addAll(particle.getArguments());
        return values;
    }

    /** Modern ids whose visuals were introduced after the legacy client. */
    static boolean isModernOnly(String identifier) {
        if (identifier == null) return false;
        String name = identifier.startsWith("minecraft:") ? identifier.substring(10) : identifier;
        return name.equals("gust") || name.equals("small_gust") || name.equals("gust_emitter")
                || name.equals("gust_emitter_large") || name.equals("gust_emitter_small")
                || name.equals("wind") || name.equals("sculk_charge") || name.equals("sculk_charge_pop")
                || name.equals("shriek") || name.equals("sonic_boom")
                || name.equals("trial_spawner_detection") || name.equals("trial_spawner_detection_ominous")
                || name.equals("ominous_spawning") || name.equals("infested")
                || name.equals("leaf_litter") || name.equals("scrape") || name.equals("wax_on")
                || name.equals("wax_off") || name.equals("electric_spark") || name.equals("glow")
                || name.equals("cherry_leaves") || name.equals("pale_oak_leaves")
                || name.equals("red_poplar_leaves") || name.equals("orange_poplar_leaves")
                || name.equals("yellow_poplar_leaves") || name.equals("tinted_leaves")
                || name.equals("noxious_gas") || name.equals("sulfur_bubbles")
                || name.equals("geyser_base") || name.equals("geyser_plume")
                || name.equals("geyser_poof") || name.equals("sulfur_cube_goo")
                || name.equals("vault_connection") || name.equals("trial_omen");
    }

    private static void enqueue(UserConnection user, Event event) {
        if (user == null || event == null) return;
        ViaModernEntityProtocol.storage(user).modernParticles.offer(event);
    }

    /** Called on the Minecraft thread before vanilla handles S2A. */
    public static boolean handle(S2APacketParticles packet) {
        if (packet == null || packet.getParticleType() != EnumParticleTypes.CLOUD
                || packet.getParticleCount() != MARKER_COUNT) return false;
        ViaSession session = ViaClient.currentSession();
        UserConnection user = session == null
                || !ViaNativePlayerState.usesModernCollisionShapes(session.user) ? null : session.user;
        if (user == null) return false;
        Event event = ViaModernEntityProtocol.storage(user).modernParticles.poll();
        if (event == null) return false;
        Minecraft minecraft = Minecraft.getMinecraft();
        World world = minecraft == null ? null : minecraft.theWorld;
        if (world == null || minecraft.effectRenderer == null) return true;
        int amount = event.count <= 0 ? 1 : Math.min(event.count, 128);
        for (int index = 0; index < amount; index++) {
            boolean batch = event.count > 0;
            double x, y, z, vx, vy, vz;
            if (!batch) {
                // Vanilla's count-zero form is the directed-particle form: the
                // spread vector multiplied by per-axis max speed is the velocity.
                x = event.x; y = event.y; z = event.z;
                vx = event.spreadX * event.maxSpeedX;
                vy = event.spreadY * event.maxSpeedY;
                vz = event.spreadZ * event.maxSpeedZ;
            } else if (event.randomizationType == 1 || event.randomizationType == 2) {
                // ALTERNATIVE uses uniform position offsets and fixed speed;
                // ALTERNATIVE_WITH_SPEED also scales each axis speed uniformly.
                x = event.x + world.rand.nextDouble() * event.spreadX;
                y = event.y + world.rand.nextDouble() * event.spreadY;
                z = event.z + world.rand.nextDouble() * event.spreadZ;
                double speedX = event.maxSpeedX;
                double speedY = event.maxSpeedY;
                double speedZ = event.maxSpeedZ;
                if (event.randomizationType == 2) {
                    speedX *= world.rand.nextDouble();
                    speedY *= world.rand.nextDouble();
                    speedZ *= world.rand.nextDouble();
                }
                vx = speedX; vy = speedY; vz = speedZ;
            } else {
                // DEFAULT keeps the vanilla Gaussian spread and Gaussian motion.
                x = event.x + world.rand.nextGaussian() * event.spreadX;
                y = event.y + world.rand.nextGaussian() * event.spreadY;
                z = event.z + world.rand.nextGaussian() * event.spreadZ;
                vx = world.rand.nextGaussian() * event.maxSpeedX;
                vy = world.rand.nextGaussian() * event.maxSpeedY;
                vz = world.rand.nextGaussian() * event.maxSpeedZ;
            }
            EntityFX particle = new ViaModernParticle(world, event.source, x, y, z, vx, vy, vz, event.arguments);
            minecraft.effectRenderer.addEffect(particle);
        }
        return true;
    }

    static void clear(UserConnection user) {
        if (user == null) return;
        ViaModernEntityProtocol.storage(user).modernParticles.clear();
    }

    static final class Event {
        final String source;
        final double x, y, z;
        final float spreadX, spreadY, spreadZ, maxSpeedX, maxSpeedY, maxSpeedZ;
        final int count;
        final boolean overrideLimiter, alwaysShow;
        final int randomizationType;
        final List<Object> arguments;
        Event(String source, double x, double y, double z, float spreadX, float spreadY,
              float spreadZ, float maxSpeedX, float maxSpeedY, float maxSpeedZ, int count,
              boolean overrideLimiter, boolean alwaysShow, int randomizationType,
              List<Object> arguments) {
            this.source = source; this.x = x; this.y = y; this.z = z;
            this.spreadX = spreadX; this.spreadY = spreadY; this.spreadZ = spreadZ;
            this.maxSpeedX = maxSpeedX; this.maxSpeedY = maxSpeedY; this.maxSpeedZ = maxSpeedZ;
            this.count = count; this.overrideLimiter = overrideLimiter;
            this.alwaysShow = alwaysShow; this.randomizationType = randomizationType;
            this.arguments = arguments;
        }
    }
}
