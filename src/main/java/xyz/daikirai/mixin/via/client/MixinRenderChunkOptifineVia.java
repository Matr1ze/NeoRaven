package xyz.daikirai.mixin.via.client;

import net.minecraft.client.renderer.chunk.RenderChunk;
import org.spongepowered.asm.mixin.Dynamic;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import xyz.daikirai.via.modern.ViaModernWorldProtocol;

@Mixin(RenderChunk.class)
public abstract class MixinRenderChunkOptifineVia {
   @Inject(
      method = {"isChunkRegionEmpty()Z", "isChunkRegionEmpty(Lnet/minecraft/util/BlockPos;)Z"},
      at = @At("RETURN"),
      cancellable = true,
      remap = false,
      require = 0
   )
   @Dynamic("OptiFine M5 adds these section-empty helpers after the compile-time Forge class")
   private void boop$sourceOptifineSection(CallbackInfoReturnable<Boolean> callback) {
      if (callback.getReturnValue() && ViaModernWorldProtocol.hasRenderableSection(((RenderChunk)(Object)this).func_178568_j())) {
         callback.setReturnValue(false);
      }
   }
}
