package xyz.daikirai.via.modern;

import java.util.List;
import net.minecraft.client.particle.EntityFX;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.entity.Entity;
import net.minecraft.world.World;

/** 1.8 quad renderer driven by source particle identity and the original 26.3 sprite frames. */
final class ViaModernParticle extends EntityFX {
    private final String source;
    private final String name;
    private final float baseScale;
    private final int frameCount;
    private final boolean atlasTexture;
    private int startDelay;

    ViaModernParticle(World world, String source, double x, double y, double z,
                      double motionX, double motionY, double motionZ) {
        this(world, source, x, y, z, motionX, motionY, motionZ, null);
    }

    ViaModernParticle(World world, String source, double x, double y, double z,
                      double motionX, double motionY, double motionZ, List<Object> arguments) {
        super(world, x, y, z, motionX, motionY, motionZ);
        this.source = source == null ? "" : source;
        this.name = normalize(this.source);
        this.baseScale = scale(name);
        this.frameCount = ViaModernParticleTextures.frameCount(this.source);
        this.startDelay = name.equals("shriek") ? firstInt(arguments, 0) : 0;
        this.particleScale = baseScale;
        this.particleMaxAge = lifetime(name, world);
        this.particleGravity = gravity(name);
        this.noClip = true;
        net.minecraft.client.renderer.texture.TextureAtlasSprite sprite = frameCount > 0
                ? ViaModernParticleTextures.sprite(this.source, 0) : null;
        this.atlasTexture = sprite != null;
        if (atlasTexture) setParticleIcon(sprite);
        else {
            setParticleTextureIndex(textureIndex(name));
            colourFallback(name);
        }
        if (name.equals("shriek")) motionY = 0.1D;
    }

    /** EffectRenderer chooses the texture layer once when this particle is added. */
    @Override
    public int getFXLayer() {
        return atlasTexture ? 1 : 0;
    }

    private static String normalize(String source) {
        return source.startsWith("minecraft:") ? source.substring(10) : source;
    }

    private static int lifetime(String name, World world) {
        if (name.equals("gust")) return 12 + world.rand.nextInt(4);
        if (name.equals("small_gust") || name.equals("gust_emitter_small")) return 12 + world.rand.nextInt(4);
        if (name.equals("sonic_boom")) return 16;
        if (name.equals("shriek")) return 30;
        if (name.equals("trial_spawner_detection") || name.equals("trial_spawner_detection_ominous"))
            return 8 + world.rand.nextInt(8);
        if (isLeaf(name)) return 80 + world.rand.nextInt(40);
        if (name.equals("noxious_gas")) return 25 + world.rand.nextInt(16);
        if (name.equals("sulfur_bubbles")) return 40 + world.rand.nextInt(20);
        if (name.equals("geyser_plume")) return 20;
        if (name.equals("geyser_base") || name.equals("geyser_poof")) return 10;
        if (name.equals("sulfur_cube_goo")) return 20;
        if (name.equals("vault_connection") || name.equals("trial_omen")) return 30;
        if (name.equals("ominous_spawning")) return 30;
        if (name.equals("sculk_charge")) return 20;
        if (name.equals("sculk_charge_pop")) return 12;
        if (name.equals("infested")) return 8;
        return 14 + world.rand.nextInt(8);
    }

    private static float scale(String name) {
        if (name.equals("gust")) return 1.0F;
        if (name.equals("small_gust") || name.equals("gust_emitter_small")) return 0.15F;
        if (name.equals("sculk_charge")) return 1.5F;
        if (name.equals("sculk_charge_pop")) return 1.0F;
        if (name.equals("shriek")) return 0.85F;
        if (name.equals("sonic_boom")) return 1.5F;
        if (name.equals("trial_spawner_detection") || name.equals("trial_spawner_detection_ominous")) return 0.75F;
        if (isLeaf(name)) return 0.45F;
        if (name.equals("noxious_gas")) return 0.45F;
        if (name.equals("sulfur_bubbles")) return 0.35F;
        if (name.startsWith("geyser_")) return name.equals("geyser_plume") ? 0.65F : 0.4F;
        if (name.equals("sulfur_cube_goo")) return 0.65F;
        if (name.equals("vault_connection") || name.equals("trial_omen")) return 0.45F;
        if (name.equals("ominous_spawning")) return 0.65F;
        return 0.25F;
    }

    private static float gravity(String name) {
        if (name.equals("trial_spawner_detection") || name.equals("trial_spawner_detection_ominous")) return -0.1F;
        if (isLeaf(name)) return 0.035F;
        if (name.equals("noxious_gas") || name.equals("sulfur_bubbles") || name.equals("geyser_plume")) return -0.1F;
        if (name.equals("geyser_base") || name.equals("geyser_poof")) return -0.02F;
        if (name.equals("infested")) return 0.04F;
        return 0.0F;
    }

    private static int textureIndex(String name) {
        if (name.contains("gust") || name.equals("wind")) return 65;
        if (name.contains("sculk") || name.contains("shriek") || name.contains("sonic")
                || name.contains("trial") || name.contains("ominous")) return 49;
        return 33;
    }

    private static boolean isLeaf(String name) {
        return name.equals("leaf_litter") || name.equals("cherry_leaves") || name.equals("pale_oak_leaves")
                || name.equals("red_poplar_leaves") || name.equals("orange_poplar_leaves")
                || name.equals("yellow_poplar_leaves") || name.equals("tinted_leaves");
    }

    private static int firstInt(List<Object> values, int fallback) {
        if (values == null || values.isEmpty() || !(values.get(0) instanceof Number)) return fallback;
        return Math.max(0, Math.min(200, ((Number) values.get(0)).intValue()));
    }

    private void colourFallback(String name) {
        if (name.contains("gust") || name.equals("wind")) {
            particleRed = 0.68F; particleGreen = 0.92F; particleBlue = 1.0F;
        } else if (name.contains("sculk") || name.contains("shriek") || name.contains("sonic")
                || name.contains("trial") || name.contains("ominous")) {
            particleRed = 0.42F; particleGreen = 0.28F; particleBlue = 0.96F;
        } else {
            particleRed = 0.82F; particleGreen = 0.94F; particleBlue = 0.78F;
        }
        particleAlpha = 1.0F;
    }

    @Override
    public int getBrightnessForRender(float partialTicks) {
        // Gust, sonic-boom, shriek and glow sprites are full-bright on the modern client.
        return name.equals("gust") || name.equals("small_gust") || name.equals("sonic_boom")
                || name.equals("shriek") || name.equals("glow") || name.equals("wax_on")
                || name.equals("wax_off") || name.equals("scrape") || name.equals("electric_spark")
                || name.equals("vault_connection") || name.equals("trial_omen")
                ? 15728880 : super.getBrightnessForRender(partialTicks);
    }

    @Override
    public void onUpdate() {
        prevPosX = posX; prevPosY = posY; prevPosZ = posZ;
        if (startDelay > 0) {
            startDelay--;
            return;
        }
        if (particleAge++ >= particleMaxAge) { setDead(); return; }

        if (!name.equals("gust") && !name.equals("small_gust") && !name.equals("sonic_boom")) {
            moveEntity(motionX, motionY, motionZ);
        }
        float friction = name.equals("sculk_charge") || name.equals("sculk_charge_pop")
                || name.equals("glow") || name.equals("wax_on") || name.equals("wax_off")
                || name.equals("scrape") || name.equals("electric_spark")
                || name.equals("trial_spawner_detection") || name.equals("trial_spawner_detection_ominous")
                || name.equals("noxious_gas") || name.equals("sulfur_bubbles") || name.startsWith("geyser_")
                ? 0.96F : isLeaf(name) ? 0.99F : 0.94F;
        motionX *= friction; motionY *= friction; motionZ *= friction;
        if (particleGravity != 0.0F) motionY -= particleGravity * 0.04D;

        float life = (float) particleAge / (float) particleMaxAge;
        if (name.equals("sonic_boom") || name.equals("shriek")) {
            particleScale = baseScale * (0.25F + 0.75F * life);
            particleAlpha = Math.max(0.0F, 1.0F - life);
        } else if (name.equals("trial_spawner_detection") || name.equals("trial_spawner_detection_ominous")) {
            particleScale = baseScale * (0.2F + 0.8F * (1.0F - life));
            particleAlpha = 1.0F;
        } else if (isLeaf(name)) {
            particleScale = baseScale;
            particleAlpha = 1.0F;
        } else {
            particleScale = baseScale * (life < .18F ? life / .18F : 1.0F - Math.max(0.0F, life - .78F) / .22F);
            particleAlpha = name.equals("glow") || name.equals("wax_on") || name.equals("wax_off")
                    || name.equals("scrape") || name.equals("electric_spark")
                    ? Math.max(0.0F, 1.0F - life) : 1.0F;
        }
        if (atlasTexture) {
            int frame = Math.min(frameCount - 1, particleAge * frameCount / Math.max(1, particleMaxAge));
            net.minecraft.client.renderer.texture.TextureAtlasSprite sprite = ViaModernParticleTextures.sprite(source, frame);
            if (sprite != null) setParticleIcon(sprite);
        }
    }

    @Override
    public void renderParticle(WorldRenderer renderer, Entity camera, float partialTicks,
                               float rotationX, float rotationZ, float rotationYZ,
                               float rotationXY, float rotationXZ) {
        if (startDelay > 0) return;
        super.renderParticle(renderer, camera, partialTicks, rotationX, rotationZ,
                rotationYZ, rotationXY, rotationXZ);
    }
}
