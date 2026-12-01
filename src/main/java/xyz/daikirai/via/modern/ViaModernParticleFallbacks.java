package xyz.daikirai.via.modern;

import com.viaversion.viaversion.api.data.ParticleMappings;
import com.viaversion.viaversion.api.minecraft.Particle;

/** Keeps newly-added server particle ids visible when an older protocol has no direct mapping. */
final class ViaModernParticleFallbacks {
    private static final String POOF = "minecraft:poof";

    private ViaModernParticleFallbacks() { }

    /**
     * Replaces only particles that the current downgrade edge cannot represent. Existing
     * ViaVersion mappings and their block/item payload rewrites remain authoritative.
     */
    static String rewriteUnmapped(ParticleMappings mappings, Particle particle) {
        if (mappings == null || particle == null) return null;
        int sourceId = particle.id();
        int mappedId = mappings.getNewId(sourceId);
        if (mappedId >= 0 && mappings.mappedIdentifier(mappedId) != null) return null;

        String source = mappings.identifier(sourceId);
        String fallback = fallback(source);
        int fallbackId = mappings.id(fallback);
        if (fallbackId < 0 || mappings.getNewId(fallbackId) < 0) {
            fallback = POOF;
            fallbackId = mappings.id(fallback);
        }
        if (fallbackId < 0) return null;

        particle.setId(fallbackId);
        // The selected fallbacks are all payload-free. Drop source-only data instead of
        // leaving bytes that the older protocol would interpret as the next packet field.
        particle.getArguments().clear();
        return fallback;
    }

    static String fallback(String identifier) {
        if (identifier == null) return POOF;
        String name = identifier.startsWith("minecraft:") ? identifier.substring(10) : identifier;
        if (name.contains("bubble") || name.contains("water") || name.contains("nautilus")
                || name.contains("dolphin")) return "minecraft:bubble";
        if (name.contains("smoke") || name.contains("ash") || name.contains("spore")
                || name.contains("ink") || name.contains("soul")) return "minecraft:smoke";
        if (name.contains("flame") || name.contains("fire")) return "minecraft:flame";
        if (name.contains("lava")) return "minecraft:lava";
        if (name.contains("heart")) return "minecraft:heart";
        if (name.contains("villager") || name.contains("raid")) return "minecraft:happy_villager";
        if (name.contains("portal") || name.contains("sculk") || name.contains("vibration")
                || name.contains("trial") || name.contains("vault")) return "minecraft:portal";
        if (name.contains("crit") || name.contains("spark") || name.contains("sweep")
                || name.contains("attack")) return "minecraft:crit";
        if (name.contains("note")) return "minecraft:note";
        if (name.contains("witch") || name.contains("omen") || name.contains("ominous")) return "minecraft:witch";
        if (name.contains("cloud") || name.contains("sneeze") || name.contains("wind")
                || name.contains("gust") || name.contains("leaf")) return "minecraft:cloud";
        if (name.contains("block") || name.contains("dust") || name.contains("item")) return POOF;
        if (name.contains("explosion") || name.contains("flash") || name.contains("poof")) return POOF;
        if (name.contains("totem")) return "minecraft:portal";
        return POOF;
    }
}
