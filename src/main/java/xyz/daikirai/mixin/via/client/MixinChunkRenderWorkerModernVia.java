package xyz.daikirai.mixin.via.client;

import net.minecraft.client.renderer.chunk.ChunkCompileTaskGenerator;
import net.minecraft.client.renderer.chunk.ChunkRenderWorker;
import net.minecraft.client.renderer.chunk.RenderChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import xyz.daikirai.via.modern.ViaModernWorldProtocol;

@Mixin(ChunkRenderWorker.class)
public abstract class MixinChunkRenderWorkerModernVia {
   @Redirect(
      method = "processTask",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/renderer/chunk/RenderChunk;rebuildChunk(FFFLnet/minecraft/client/renderer/chunk/ChunkCompileTaskGenerator;)V"
      ),
      require = 1,
      expect = 1,
      allow = 1
   )
   private void boop$rebuildSourceSnapshot(RenderChunk chunk, float x, float y, float z, ChunkCompileTaskGenerator task) {
      ViaModernWorldProtocol.beginRender(chunk.func_178568_j());

      try {
         chunk.func_178581_b(x, y, z, task);
      } finally {
         ViaModernWorldProtocol.endRender();
      }
   }
}
