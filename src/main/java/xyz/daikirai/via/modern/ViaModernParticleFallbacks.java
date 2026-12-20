package xyz.daikirai.via.modern;

import com.viaversion.viaversion.api.data.ParticleMappings;
import com.viaversion.viaversion.api.minecraft.Particle;

final class ViaModernParticleFallbacks {
   private static final String POOF = "minecraft:poof";

   private ViaModernParticleFallbacks() {
   }

   static String rewriteUnmapped(ParticleMappings mappings, Particle particle) {
      if (mappings != null && particle != null) {
         int sourceId = particle.id();
         int mappedId = mappings.getNewId(sourceId);
         if (mappedId >= 0 && mappings.mappedIdentifier(mappedId) != null) {
            return null;
         }

         String source = mappings.identifier(sourceId);
         String fallback = fallback(source);
         int fallbackId = mappings.id(fallback);
         if (fallbackId < 0 || mappings.getNewId(fallbackId) < 0) {
            fallback = "minecraft:poof";
            fallbackId = mappings.id(fallback);
         }

         if (fallbackId < 0) {
            return null;
         }

         particle.setId(fallbackId);
         particle.getArguments().clear();
         return fallback;
      } else {
         return null;
      }
   }

   static String fallback(String identifier) {
      if (identifier == null) {
         return "minecraft:poof";
      } else {
         String name = identifier.startsWith("minecraft:") ? identifier.substring(10) : identifier;
         if (name.contains("bubble") || name.contains("water") || name.contains("nautilus") || name.contains("dolphin")) {
            return "minecraft:bubble";
         } else if (name.contains("smoke") || name.contains("ash") || name.contains("spore") || name.contains("ink") || name.contains("soul")) {
            return "minecraft:smoke";
         } else if (name.contains("flame") || name.contains("fire")) {
            return "minecraft:flame";
         } else if (name.contains("lava")) {
            return "minecraft:lava";
         } else if (name.contains("heart")) {
            return "minecraft:heart";
         } else if (name.contains("villager") || name.contains("raid")) {
            return "minecraft:happy_villager";
         } else if (name.contains("portal") || name.contains("sculk") || name.contains("vibration") || name.contains("trial") || name.contains("vault")) {
            return "minecraft:portal";
         } else if (name.contains("crit") || name.contains("spark") || name.contains("sweep") || name.contains("attack")) {
            return "minecraft:crit";
         } else if (name.contains("note")) {
            return "minecraft:note";
         } else if (name.contains("witch") || name.contains("omen") || name.contains("ominous")) {
            return "minecraft:witch";
         } else if (name.contains("cloud") || name.contains("sneeze") || name.contains("wind") || name.contains("gust") || name.contains("leaf")) {
            return "minecraft:cloud";
         } else if (name.contains("block") || name.contains("dust") || name.contains("item")) {
            return "minecraft:poof";
         } else if (name.contains("explosion") || name.contains("flash") || name.contains("poof")) {
            return "minecraft:poof";
         } else {
            return name.contains("totem") ? "minecraft:portal" : "minecraft:poof";
         }
      }
   }
}
