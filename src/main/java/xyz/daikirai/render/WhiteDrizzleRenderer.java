package xyz.daikirai.render;

import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.EntityRainFX;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.entity.Entity;
import net.minecraft.util.BlockPos;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;
import org.lwjgl.opengl.GL11;
import xyz.daikirai.module.render.RainReflectionsModule;

import java.util.Random;

/** Reuses the weather pass's translated, lightmapped buffer and its biome and roof tests. */
public final class WhiteDrizzleRenderer {
    private static final int RADIUS = 10;
    private static final int HEIGHT = 2 * RADIUS;
    private ResourceLocation texture;
    private double viewX, viewY, viewZ, time;
    private double windX, windZ, velocityX, velocityZ;
    private double opacity, length;
    private int count;
    private int blockX, blockZ, skyLight, blockLight;
    private boolean bound, hasColumn, pending;

    public static void splash(World world, double x, double y, double z) {
        if (Math.random() < .25) {
            Minecraft.getMinecraft().effectRenderer.addEffect(new Splash(world, x, y, z));
            RainReflectionsModule.splash(world, x, y, z);
        }
    }

    // Reuse random samples across frames. Each world column selects a stable slice.
    private static final class Strand {
        static final Strand[] SAMPLES = new Strand[4096];

        static {
            Random random = new Random(8753);
            for (int i = 0; i < SAMPLES.length; i++) SAMPLES[i] = new Strand(random);
        }

        final double x, z, speed, phase, size, brightness;

        Strand(Random random) {
            x = random.nextDouble();
            z = random.nextDouble();
            speed = 4.7 + 2.9 * random.nextDouble();
            phase = HEIGHT * random.nextDouble();
            size = .13 + .17 * random.nextDouble();
            brightness = .55 + .45 * random.nextDouble();
        }
    }

    private static final class Splash extends EntityRainFX {
        Splash(World world, double x, double y, double z) {
            super(world, x, y, z);
            setParticleTextureIndex(5);
            particleAlpha = .42F;
            particleScale = .34F;
            motionY *= .65;
        }
    }

    public WhiteDrizzleRenderer begin(float partialTicks, double density, double opacity,
                                      double length, double breeze) {
        Minecraft mc = Minecraft.getMinecraft();
        Entity view = mc.getRenderViewEntity();
        if (view == null || mc.theWorld == null) return null;
        float strength = mc.theWorld.getRainStrength(partialTicks);
        if (strength <= 0) return null;
        viewX = view.lastTickPosX + (view.posX - view.lastTickPosX) * partialTicks;
        viewY = view.lastTickPosY + (view.posY - view.lastTickPosY) * partialTicks + view.getEyeHeight();
        viewZ = view.lastTickPosZ + (view.posZ - view.lastTickPosZ) * partialTicks;
        time = (view.ticksExisted + (double) partialTicks) / 20;
        this.opacity = opacity * strength;
        this.length = length;
        count = (int) Math.round(30 * density);
        // The tip follows the breeze. Its instantaneous velocity determines the trail's slope.
        windX = .16 * breeze * Math.sin(2.1 * time);
        windZ = .14 * breeze * Math.sin(1.7 * time + 1);
        velocityX = .16 * breeze * 2.1 * Math.cos(2.1 * time);
        velocityZ = .14 * breeze * 1.7 * Math.cos(1.7 * time + 1);
        return this;
    }

    public void startBatch() {
        endBatch();
        hasColumn = false;
    }

    public void endBatch() {
        if (bound) {
            GlStateManager.alphaFunc(GL11.GL_GREATER, .1F);
            bound = false;
        }
    }

    public void column(BlockPos pos, int light) {
        blockX = pos.getX();
        blockZ = pos.getZ();
        skyLight = light >>> 16;
        // Catch a little light even under a dark sky, while still responding to torches.
        blockLight = Math.max(176, light & 65535);
        hasColumn = pending = true;
    }

    public boolean hasColumn() {
        return hasColumn;
    }

    public WorldRenderer vertex(WorldRenderer buffer, double bottom) {
        // The first rain vertex gives the clipped lower edge. Emit complete drops before
        // that vertex, then collapse the four original vertices to a zero-area quad.
        if (pending) {
            pending = false;
            if (!bound) {
                TextureManager textures = Minecraft.getMinecraft().getTextureManager();
                if (texture == null) texture = textures.getDynamicTextureLocation("drizzle", streak());
                textures.bindTexture(texture);
                GlStateManager.alphaFunc(GL11.GL_GREATER, .008F);
                bound = true;
            }
            drawColumn(buffer, bottom);
        }
        return buffer.pos(blockX, 0, blockZ);
    }

    private void drawColumn(WorldRenderer buffer, double bottom) {
        double dx = blockX + .5 - viewX;
        double dz = blockZ + .5 - viewZ;
        if (dx * dx + dz * dz > (RADIUS + 1) * (RADIUS + 1) || bottom > viewY + RADIUS) return;
        // Each column keeps the same strands as the player walks. Wrap in world space so
        // the camera only moves the invisible ends of the vertical interval.
        int seed = blockX * 73428767 ^ blockZ * 912931;
        for (int i = 0; i < count; i++) {
            Strand drop = Strand.SAMPLES[(seed + i) & (Strand.SAMPLES.length - 1)];
            double y = drop.phase - drop.speed * time;
            double size = length * drop.size;
            y -= HEIGHT * Math.floor((y - viewY) / HEIGHT + .5);
            if (y + size <= bottom) continue;
            // Ease out the drift at block edges so a gust cannot push rain under a roof.
            double driftX = 3 * drop.x * (1 - drop.x);
            double driftZ = 3 * drop.z * (1 - drop.z);
            double x = blockX + drop.x + windX * driftX;
            double z = blockZ + drop.z + windZ * driftZ;
            double rx = x - viewX;
            double rz = z - viewZ;
            double radial = Math.sqrt(rx * rx + rz * rz);
            if (radial < .7 || radial >= RADIUS) continue;
            double fade = Math.min(1, (radial - .7) / 1.5) * (1 - radial * radial / (RADIUS * RADIUS));
            fade *= Math.min(1, (RADIUS - Math.abs(y - viewY)) * .5);
            float alpha = (float) (opacity * fade * drop.brightness);
            if (alpha < .01F) continue;
            double width = (.009 + .0014 * radial) / radial;
            double wx = -rz * width;
            double wz = rx * width;
            double clipped = Math.max(0, bottom - y);
            double sx = velocityX * driftX / drop.speed;
            double sz = velocityZ * driftZ / drop.speed;
            double lowX = x - clipped * sx;
            double lowZ = z - clipped * sz;
            double highX = x - size * sx;
            double highZ = z - size * sz;
            double v = clipped / size;
            buffer.pos(lowX - wx, y + clipped, lowZ - wz).tex(0, v).color(1F, 1F, 1F, alpha).lightmap(skyLight, blockLight).endVertex();
            buffer.pos(lowX + wx, y + clipped, lowZ + wz).tex(1, v).color(1F, 1F, 1F, alpha).lightmap(skyLight, blockLight).endVertex();
            buffer.pos(highX + wx, y + size, highZ + wz).tex(1, 1).color(1F, 1F, 1F, alpha).lightmap(skyLight, blockLight).endVertex();
            buffer.pos(highX - wx, y + size, highZ - wz).tex(0, 1).color(1F, 1F, 1F, alpha).lightmap(skyLight, blockLight).endVertex();
        }
    }

    /** A small white sprite with a rounded tip, a tapered tail and feathered edges. */
    private static DynamicTexture streak() {
        DynamicTexture texture = new DynamicTexture(16, 64);
        int[] pixels = texture.getTextureData();
        for (int y = 0; y < 64; y++) {
            double t = y / 63.0;
            double alpha = Math.min(1, t * 10) * Math.pow(1 - t, .75);
            for (int x = 0; x < 16; x++) {
                double r = (x - 7.5) / (3.6 - 1.8 * t);
                int a = (int) Math.round(255 * alpha * Math.exp(-r * r));
                pixels[y * 16 + x] = (a << 24) | 0xffffff;
            }
        }
        texture.updateDynamicTexture();
        texture.setBlurMipmap(true, false);
        return texture;
    }
}
