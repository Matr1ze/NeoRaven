package xyz.daikirai.mixin;

import net.minecraft.client.renderer.chunk.RenderChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.daikirai.render.ChunkLoadAnimator;

@Mixin(RenderChunk.class)
public abstract class MixinRenderChunkAnimation {
    // Forge/OptiFine variants use either BlockPos or three coordinates. No arguments are needed.
    @Inject(method = "setPosition", at = @At("RETURN"))
    private void clickgui$positioned(CallbackInfo ci) {
        ChunkLoadAnimator.positioned((RenderChunk) (Object) this);
    }
}
