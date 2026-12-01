package xyz.daikirai.via.modern;

import com.google.gson.JsonObject;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;

/** Renders modern projectiles and other non-living entities from the same exported model catalog. */
public final class ViaModernEntityRenderer extends Render<Entity> {
    private final ViaModernEntityCatalog.Geometry model;
    private final ResourceLocation texture;

    private ViaModernEntityRenderer(RenderManager manager, JsonObject definition) throws Exception {
        super(manager);
        model = new ViaModernEntityCatalog.Geometry(definition);
        model.isChild = false;
        texture = ViaModernEntityCatalog.texture(definition.get("texture").getAsString());
        shadowSize = 0.0F;
    }

    public static ViaModernEntityRenderer create(RenderManager manager, String kind) {
        try {
            JsonObject definition = ViaModernEntityCatalog.definition(kind);
            return definition == null ? null : new ViaModernEntityRenderer(manager, definition);
        } catch (Exception failure) {
            ViaClient.LOGGER.warn("Modern entity visual keeps native fallback for {}: {}", kind, failure.toString());
            return null;
        }
    }

    @Override
    protected ResourceLocation getEntityTexture(Entity entity) {
        return texture;
    }

    @Override
    protected boolean canRenderName(Entity entity) {
        return false;
    }

    @Override
    protected void renderName(Entity entity, double x, double y, double z) {
        // Modern entities use the source model only; their downgraded carrier's custom
        // name must not be rendered as a second, floating label.
    }

    @Override
    public void doRender(Entity entity, double x, double y, double z, float yaw, float partialTicks) {
        GlStateManager.pushMatrix();
        try {
            GlStateManager.translate(x, y, z);
            GlStateManager.rotate(180.0F - yaw, 0.0F, 1.0F, 0.0F);
            GlStateManager.rotate(-entity.rotationPitch, 1.0F, 0.0F, 0.0F);
            GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
            bindTexture(texture);
            model.render(entity, 0.0F, 0.0F, entity.ticksExisted + partialTicks,
                    yaw, entity.rotationPitch, 1.0F / 16.0F);
        } finally {
            GlStateManager.popMatrix();
        }
    }
}
