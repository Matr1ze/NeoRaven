package xyz.daikirai.render;

import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.world.World;
import xyz.daikirai.gui.onyx.render.Shader;

/** Simulation runs on client ticks, independent of frame rate and the server's time of day. */
public final class RainSurface {
    private static final int STEPS = 12;
    private static final int DROPS = 8;
    private static final String[] RING_NAMES = new String[STEPS + DROPS];
    private static final String[] AMPLITUDE_NAMES = new String[STEPS + DROPS];
    static {
        for (int i = 0; i < RING_NAMES.length; i++) {
            RING_NAMES[i] = "uRing[" + i + "]";
            AMPLITUDE_NAMES[i] = "uAmplitude[" + i + "]";
        }
    }
    private final Map<EntityPlayer, Footfall> players = new WeakHashMap<>();
    private final Ring[] rings = new Ring[STEPS + DROPS];
    private int stepIndex, dropIndex, tick;
    private float wetness;
    private World world;

    private static final class Footfall {
        double x, z, distance;
        boolean grounded;

        Footfall(EntityPlayer player) {
            x = player.posX;
            z = player.posZ;
            grounded = player.onGround;
        }
    }

    private static final class Ring {
        final double x, y, z;
        final int start;
        final float radius;

        Ring(double x, double y, double z, int start, float radius) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.start = start;
            this.radius = radius;
        }
    }

    public void clear() {
        if (world == null) return;
        world = null;
        players.clear();
        java.util.Arrays.fill(rings, null);
        wetness = 0;
    }

    public boolean wet() {
        return wetness > .001F;
    }

    public void tick(World current) {
        float rain = current.getRainStrength(1);
        if (current != world) {
            clear();
            world = current;
            wetness = rain;
        }
        tick++;
        wetness = rain > wetness ? Math.min(rain, wetness + .008F) : Math.max(rain, wetness - .0025F);
        if (!wet()) {
            if (!players.isEmpty()) players.clear();
            return;
        }
        Entity camera = Minecraft.getMinecraft().getRenderViewEntity();
        if (camera == null) return;
        for (EntityPlayer player : world.playerEntities) {
            if (player.isSpectator() || player.isInvisible() || player.getDistanceSqToEntity(camera) > 32 * 32) {
                players.remove(player);
                continue;
            }
            Footfall foot = players.computeIfAbsent(player, Footfall::new);
            double dx = player.posX - foot.x;
            double dz = player.posZ - foot.z;
            double stride = Math.sqrt(dx * dx + dz * dz);
            if (!player.onGround || stride > 2) {
                foot.distance = 0;
            } else {
                foot.distance += stride;
                if (!foot.grounded || foot.distance >= 1.45) {
                    float radius = !foot.grounded ? 1.65F : player.isSprinting() ? 1.1F : .82F;
                    rings[stepIndex] = new Ring(player.posX, player.posY, player.posZ, tick, radius);
                    stepIndex = (stepIndex + 1) % STEPS;
                    foot.distance = 0;
                }
            }
            foot.x = player.posX;
            foot.z = player.posZ;
            foot.grounded = player.onGround;
        }
    }

    public void splash(World source, double x, double y, double z) {
        if (source != world || !wet() || Math.random() >= .03) return;
        rings[STEPS + dropIndex] = new Ring(x, y, z, tick, .38F);
        dropIndex = (dropIndex + 1) % DROPS;
    }

    void upload(Shader shader, double eyeX, double eyeY, double eyeZ, float partial) {
        int count = 0;
        for (Ring ring : rings) {
            if (ring == null) continue;
            float age = (tick - ring.start + partial) / (ring.radius < .5F ? 10 : 18);
            if (age < 0 || age >= 1) continue;
            shader.uniform4f(RING_NAMES[count], (float) (ring.x - eyeX), (float) (ring.y - eyeY),
                    (float) (ring.z - eyeZ), ring.radius * age);
            shader.uniform1f(AMPLITUDE_NAMES[count], ring.radius * (1 - age) * (1 - age));
            count++;
        }
        shader.uniform1i("uRingCount", count);
        shader.uniform1f("uWetness", wetness);
    }
}
