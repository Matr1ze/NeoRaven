package xyz.daikirai.via.modern;

import com.google.gson.JsonObject;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;

public final class ViaModernEntityRenderer extends Render<Entity> {
   private final ViaModernEntityCatalog.Geometry model;
   private final ResourceLocation texture;

   private ViaModernEntityRenderer(RenderManager manager, JsonObject definition) throws Exception {
      super(manager);
      this.model = new ViaModernEntityCatalog.Geometry(definition);
      this.model.field_78091_s = false;
      this.texture = ViaModernEntityCatalog.texture(definition.get("texture").getAsString());
      this.field_76989_e = 0.0F;
   }

   public static ViaModernEntityRenderer create(RenderManager manager, String kind) {
      try {
         JsonObject definition = ViaModernEntityCatalog.definition(kind);
         return definition == null ? null : new ViaModernEntityRenderer(manager, definition);
      } catch (Exception failure) {
         ViaClient.LOGGER.warn("Modern entity visual keeps native fallback for {}: {}", new Object[]{kind, failure.toString()});
         return null;
      }
   }

   protected ResourceLocation func_110775_a(Entity entity) {
      return this.texture;
   }

   protected boolean func_177070_b(Entity entity) {
      return false;
   }

   protected void func_177067_a(Entity entity, double x, double y, double z) {
   }

   public void func_76986_a(Entity entity, double x, double y, double z, float yaw, float partialTicks) {
      GlStateManager.func_179094_E();

      try {
         GlStateManager.func_179137_b(x, y, z);
         GlStateManager.func_179114_b(180.0F - yaw, 0.0F, 1.0F, 0.0F);
         GlStateManager.func_179114_b(-entity.field_70125_A, 1.0F, 0.0F, 0.0F);
         GlStateManager.func_179131_c(1.0F, 1.0F, 1.0F, 1.0F);
         this.func_110776_a(this.texture);
         this.model.func_78088_a(entity, 0.0F, 0.0F, entity.field_70173_aa + partialTicks, yaw, entity.field_70125_A, 0.0625F);
      } finally {
         GlStateManager.func_179121_F();
      }
   }
}
