package xyz.daikirai.mixin;

import net.minecraft.client.renderer.ChunkRenderContainer;
import net.minecraft.client.renderer.chunk.RenderChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.daikirai.render.ChunkLoadAnimator;

@Mixin(ChunkRenderContainer.class)
public abstract class MixinChunkRenderContainerAnimation {
    @Inject(method = "preRenderChunk", at = @At("RETURN"))
    private void clickgui$animateChunk(RenderChunk chunk, CallbackInfo ci) {
        ChunkLoadAnimator.render(chunk);
    }
}
