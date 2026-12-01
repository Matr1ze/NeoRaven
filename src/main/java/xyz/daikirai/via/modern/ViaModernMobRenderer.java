package xyz.daikirai.via.modern;

import com.google.gson.JsonObject;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.entity.RendererLivingEntity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.ResourceLocation;

/** Living-entity renderer for modern mobs whose source model differs from the 1.8 fallback. */
public final class ViaModernMobRenderer extends RendererLivingEntity<EntityLivingBase> {
    private static final Set<String> LEGACY=new HashSet<String>(Arrays.asList(
            "armor_stand","bat","blaze","cave_spider","chicken","cow","creeper","ender_dragon","enderman","endermite",
            "ghast","giant","guardian","elder_guardian","horse","donkey","mule","skeleton_horse","zombie_horse",
            "iron_golem","magma_cube","mooshroom","ocelot","pig","rabbit","sheep","silverfish","skeleton","slime",
            "snow_golem","spider","squid","villager","witch","wither","wither_skeleton","wolf","zombie","zombie_villager","zombified_piglin","player"));
    private final ResourceLocation texture,babyTexture;

    private ViaModernMobRenderer(RenderManager manager,JsonObject definition) throws java.io.IOException {
        super(manager,new ViaModernEntityCatalog.Geometry(definition),.5F);
        texture=ViaModernEntityCatalog.texture(definition.get("texture").getAsString());
        babyTexture=definition.has("babyTexture")
                ?ViaModernEntityCatalog.texture(definition.get("babyTexture").getAsString()):texture;
    }

    public static ViaModernMobRenderer create(RenderManager manager,String kind){
        if(LEGACY.contains(kind))return null;
        try{
            JsonObject definition=ViaModernEntityCatalog.definition(kind);
            return definition==null?null:new ViaModernMobRenderer(manager,definition);
        }catch(Exception failure){ViaClient.LOGGER.warn("Modern mob visual keeps native fallback for {}: {}",kind,failure.toString());return null;}
    }

    @Override protected ResourceLocation getEntityTexture(EntityLivingBase entity){return entity.isChild()?babyTexture:texture;}

    @Override protected boolean canRenderName(EntityLivingBase entity) {
        return false;
    }

    @Override public void renderName(EntityLivingBase entity, double x, double y, double z) {
        // The legacy carrier can retain a server custom name.  Modern entity visuals do not
        // render that carrier label, which otherwise floats above the replacement model.
    }
}
