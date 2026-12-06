package xyz.daikirai.mixin.via.client;

import net.minecraft.client.renderer.chunk.RenderChunk;
import org.spongepowered.asm.mixin.Dynamic;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import xyz.daikirai.via.modern.ViaModernWorldProtocol;

/**
 * OptiFine M5 replaces the interface query with these section-empty helpers. They do not exist in
 * vanilla/Forge's RenderChunk, so this mixin is only applied when OptiFine is present (see OptifineMixinPlugin).
 */
@Mixin(RenderChunk.class)
public abstract class MixinRenderChunkOptifineVia {
    @Dynamic("OptiFine M5 adds these section-empty helpers after the compile-time Forge class")
    @SuppressWarnings("target")
    @Inject(method={"isChunkRegionEmpty()Z", "isChunkRegionEmpty(Lnet/minecraft/util/BlockPos;)Z"},
            at=@At("RETURN"),cancellable=true,remap=false,require=0)
    private void boop$sourceOptifineSection(CallbackInfoReturnable<Boolean> callback) {
        if(callback.getReturnValue()&&ViaModernWorldProtocol.hasRenderableSection(((RenderChunk)(Object)this).getPosition()))callback.setReturnValue(false);
    }
}
