package xyz.daikirai.mixin.via.client;

import xyz.daikirai.via.modern.ViaModernWorldProtocol;
import net.minecraft.client.renderer.chunk.ChunkCompileTaskGenerator;
import net.minecraft.client.renderer.chunk.ChunkRenderWorker;
import net.minecraft.client.renderer.chunk.RenderChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Pair the source snapshot even if a cancelled or failed rebuild leaves via an exception. */
@Mixin(ChunkRenderWorker.class)
public abstract class MixinChunkRenderWorkerModernVia {
    @Redirect(method="processTask",at=@At(value="INVOKE",target="Lnet/minecraft/client/renderer/chunk/RenderChunk;rebuildChunk(FFFLnet/minecraft/client/renderer/chunk/ChunkCompileTaskGenerator;)V"),require=1,expect=1,allow=1)
    private void boop$rebuildSourceSnapshot(RenderChunk chunk,float x,float y,float z,ChunkCompileTaskGenerator task){
        ViaModernWorldProtocol.beginRender(chunk.getPosition());
        try{chunk.rebuildChunk(x,y,z,task);}finally{ViaModernWorldProtocol.endRender();}
    }
}
