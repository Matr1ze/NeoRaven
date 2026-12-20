package xyz.daikirai.mixin.via.client;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import xyz.daikirai.via.modern.ViaModernEntityProtocol;
import xyz.daikirai.via.modern.ViaModernEntityRenderer;
import xyz.daikirai.via.modern.ViaModernMobRenderer;
import xyz.daikirai.via.modern.ViaWindChargeRenderer;

@Mixin(RenderManager.class)
public abstract class MixinRenderManagerModernEntityVia {
   @Unique
   private Render boop$windCharge;
   @Unique
   private final Map<String, Render> boop$modernEntities = new HashMap<>();

   @Inject(method = "getEntityRenderObject", at = @At("RETURN"), cancellable = true, require = 1)
   private void boop$sourceEntityRenderer(Entity entity, CallbackInfoReturnable<Render> callback) {
      ViaModernEntityProtocol.Visual visual = ViaModernEntityProtocol.visual(entity);
      if (visual != null) {
         if (!visual.kind.equals("wind_charge") && !visual.kind.equals("breeze_wind_charge")) {
            if (!this.boop$modernEntities.containsKey(visual.kind)) {
               Render renderer = (Render)(entity instanceof EntityLivingBase
                  ? ViaModernMobRenderer.create((RenderManager)(Object)this, visual.kind)
                  : ViaModernEntityRenderer.create((RenderManager)(Object)this, visual.kind));
               this.boop$modernEntities.put(visual.kind, renderer);
            }

            Render renderer = this.boop$modernEntities.get(visual.kind);
            if (renderer != null) {
               callback.setReturnValue(renderer);
            }
         } else {
            if (this.boop$windCharge == null) {
               this.boop$windCharge = new ViaWindChargeRenderer((RenderManager)(Object)this);
            }

            callback.setReturnValue(this.boop$windCharge);
         }
      }
   }
}
