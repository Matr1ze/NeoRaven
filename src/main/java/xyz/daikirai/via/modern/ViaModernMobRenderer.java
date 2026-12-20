package xyz.daikirai.via.modern;

import com.google.gson.JsonObject;
import java.io.IOException;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.entity.RendererLivingEntity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.ResourceLocation;

public final class ViaModernMobRenderer extends RendererLivingEntity<EntityLivingBase> {
   private static final Set<String> LEGACY = new HashSet<>(
      Arrays.asList(
         "armor_stand",
         "bat",
         "blaze",
         "cave_spider",
         "chicken",
         "cow",
         "creeper",
         "ender_dragon",
         "enderman",
         "endermite",
         "ghast",
         "giant",
         "guardian",
         "elder_guardian",
         "horse",
         "donkey",
         "mule",
         "skeleton_horse",
         "zombie_horse",
         "iron_golem",
         "magma_cube",
         "mooshroom",
         "ocelot",
         "pig",
         "rabbit",
         "sheep",
         "silverfish",
         "skeleton",
         "slime",
         "snow_golem",
         "spider",
         "squid",
         "villager",
         "witch",
         "wither",
         "wither_skeleton",
         "wolf",
         "zombie",
         "zombie_villager",
         "zombified_piglin",
         "player"
      )
   );
   private final ResourceLocation texture;
   private final ResourceLocation babyTexture;

   private ViaModernMobRenderer(RenderManager manager, JsonObject definition) throws IOException {
      super(manager, new ViaModernEntityCatalog.Geometry(definition), 0.5F);
      this.texture = ViaModernEntityCatalog.texture(definition.get("texture").getAsString());
      this.babyTexture = definition.has("babyTexture") ? ViaModernEntityCatalog.texture(definition.get("babyTexture").getAsString()) : this.texture;
   }

   public static ViaModernMobRenderer create(RenderManager manager, String kind) {
      if (LEGACY.contains(kind)) {
         return null;
      }

      try {
         JsonObject definition = ViaModernEntityCatalog.definition(kind);
         return definition == null ? null : new ViaModernMobRenderer(manager, definition);
      } catch (Exception failure) {
         ViaClient.LOGGER.warn("Modern mob visual keeps native fallback for {}: {}", new Object[]{kind, failure.toString()});
         return null;
      }
   }

   protected ResourceLocation getEntityTexture(EntityLivingBase entity) {
      return entity.func_70631_g_() ? this.babyTexture : this.texture;
   }

   @Override
   protected ResourceLocation func_110775_a(EntityLivingBase entity) {
      return this.getEntityTexture(entity);
   }

   protected boolean func_177070_b(EntityLivingBase entity) {
      return false;
   }

   public void func_177067_a(EntityLivingBase entity, double x, double y, double z) {
   }
}
