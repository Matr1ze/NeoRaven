package xyz.daikirai.mixin.via.client;
import xyz.daikirai.via.modern.ViaModernEntityProtocol;
import xyz.daikirai.via.modern.ViaModernEntityRenderer;
import xyz.daikirai.via.modern.ViaWindChargeRenderer;
import xyz.daikirai.via.modern.ViaModernMobRenderer;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Mixin(RenderManager.class)
public abstract class MixinRenderManagerModernEntityVia {
    @Unique private Render boop$windCharge;
    @Unique private final java.util.Map<String,Render> boop$modernEntities=new java.util.HashMap<String,Render>();
    @Inject(method="getEntityRenderObject",at=@At("RETURN"),cancellable=true,require=1)
    private void boop$sourceEntityRenderer(Entity entity,CallbackInfoReturnable<Render> callback){
        ViaModernEntityProtocol.Visual visual=ViaModernEntityProtocol.visual(entity);
        if(visual==null)return;
        if(visual.kind.equals("wind_charge")||visual.kind.equals("breeze_wind_charge")){
            if(boop$windCharge==null)boop$windCharge=new ViaWindChargeRenderer((RenderManager)(Object)this);
            callback.setReturnValue(boop$windCharge);
        }else{
            if(!boop$modernEntities.containsKey(visual.kind)) {
                Render renderer=entity instanceof EntityLivingBase
                        ? ViaModernMobRenderer.create((RenderManager)(Object)this,visual.kind)
                        : ViaModernEntityRenderer.create((RenderManager)(Object)this,visual.kind);
                boop$modernEntities.put(visual.kind,renderer);
            }
            Render renderer=boop$modernEntities.get(visual.kind);if(renderer!=null)callback.setReturnValue(renderer);
        }
    }
}
