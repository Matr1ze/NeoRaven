package xyz.daikirai.mixin.via.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.EntityRenderer;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import xyz.daikirai.via.modern.ViaHooks;

@Mixin(EntityRenderer.class)
public abstract class MixinEntityRendererInteractionVia {
   @Shadow
   private Minecraft field_78531_r;

   @Redirect(
      method = "getMouseOver",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/Entity;getCollisionBorderSize()F"),
      require = 1,
      expect = 1,
      allow = 1
   )
   private float boop$modernEntityPickRadius(Entity entity) {
      float original = entity.func_70111_Y();
      return original == 0.1F && ViaHooks.nativeModernInteractionPackets(this.field_78531_r.field_71439_g) ? 0.0F : original;
   }
}
