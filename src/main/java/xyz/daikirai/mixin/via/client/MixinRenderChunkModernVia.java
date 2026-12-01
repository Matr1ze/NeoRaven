package xyz.daikirai.mixin.via.client;

import xyz.daikirai.via.modern.ViaModernBlockVisuals;
import xyz.daikirai.via.modern.ViaModernBlockRenderCatalog;
import xyz.daikirai.via.modern.ViaModernSpecialBlockVisuals;
import xyz.daikirai.via.modern.ViaModernWorldProtocol;
import java.util.Iterator;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.renderer.chunk.RenderChunk;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumWorldBlockLayer;
import net.minecraft.world.IBlockAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Dynamic;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Lets source geometry reach the dispatcher when ViaBackwards used an air proxy. */
@Mixin(RenderChunk.class)
public abstract class MixinRenderChunkModernVia {
    @Unique private BlockPos boop$sourceRenderPosition;
    @Unique private int boop$sourceRenderState=-1;

    // Both vanilla/Forge's MutableBlockPos and OptiFine's BlockPosM use this iterator.
    // Capturing here avoids depending on their different chunk-cache types or locals.
    @Redirect(method="rebuildChunk(FFFLnet/minecraft/client/renderer/chunk/ChunkCompileTaskGenerator;)V",
            at=@At(value="INVOKE",target="Ljava/util/Iterator;next()Ljava/lang/Object;",remap=false),
            require=1,expect=1,allow=1)
    private Object boop$captureSourceRenderPosition(Iterator<?> iterator) {
        Object next=iterator.next();
        boop$sourceRenderPosition=next instanceof BlockPos?(BlockPos)next:null;
        boop$sourceRenderState=ViaModernWorldProtocol.state(boop$sourceRenderPosition);
        return next;
    }

    @Redirect(method="rebuildChunk(FFFLnet/minecraft/client/renderer/chunk/ChunkCompileTaskGenerator;)V",
            at=@At(value="INVOKE",target="Lnet/minecraft/block/Block;getRenderType()I"),
            require=1,expect=1,allow=1)
    private int boop$renderSourceAirProxy(Block block) {
        return ViaModernBlockVisuals.renderType(block,boop$sourceRenderPosition);
    }

    @Redirect(method="rebuildChunk(FFFLnet/minecraft/client/renderer/chunk/ChunkCompileTaskGenerator;)V",
            at=@At(value="INVOKE",target="Lnet/minecraft/world/IBlockAccess;extendedLevelsInChunkCache()Z"),require=0,allow=1)
    private boolean boop$sourceSectionIsNotEmpty(IBlockAccess cache) {
        return cache.extendedLevelsInChunkCache()&&!ViaModernWorldProtocol.hasRenderableSection(((RenderChunk)(Object)this).getPosition());
    }

    // OptiFine M5 replaces the interface query with this private helper.
    @Dynamic("OptiFine M5 adds these section-empty helpers after the compile-time Forge class")
    @SuppressWarnings("target")
    @Inject(method={"isChunkRegionEmpty()Z", "isChunkRegionEmpty(Lnet/minecraft/util/BlockPos;)Z"},
            at=@At("RETURN"),cancellable=true,remap=false,require=0)
    private void boop$sourceOptifineSection(CallbackInfoReturnable<Boolean> callback) {
        if(callback.getReturnValue()&&ViaModernWorldProtocol.hasRenderableSection(((RenderChunk)(Object)this).getPosition()))callback.setReturnValue(false);
    }

    @Redirect(method="rebuildChunk(FFFLnet/minecraft/client/renderer/chunk/ChunkCompileTaskGenerator;)V",
            at=@At(value="INVOKE",target="Lnet/minecraft/block/Block;isOpaqueCube()Z"),require=1,expect=1,allow=1)
    private boolean boop$sourceChunkOcclusion(Block block) {
        return ViaModernBlockRenderCatalog.opaque(boop$sourceRenderState,block.isOpaqueCube());
    }

    // Forge admits each layer through canRenderInLayer, while vanilla/OptiFine query getBlockLayer.
    @Redirect(method="rebuildChunk(FFFLnet/minecraft/client/renderer/chunk/ChunkCompileTaskGenerator;)V",
            at=@At(value="INVOKE",target="Lnet/minecraft/block/Block;canRenderInLayer(Lnet/minecraft/util/EnumWorldBlockLayer;)Z",remap=false),require=0,allow=1)
    private boolean boop$sourceForgeLayer(Block block,EnumWorldBlockLayer layer) {
        if(!ViaModernBlockVisuals.hasModel(boop$sourceRenderState))return block.canRenderInLayer(layer);
        return layer==ViaModernBlockRenderCatalog.renderLayer(boop$sourceRenderState,block.getBlockLayer())
                ||ViaModernBlockVisuals.renderFluidOverlayThisPass(boop$sourceRenderState,layer);
    }

    // OptiFine M5 replaces the Forge method call with Reflector.callBoolean.
    @Redirect(method="rebuildChunk(FFFLnet/minecraft/client/renderer/chunk/ChunkCompileTaskGenerator;)V",
            at=@At(value="INVOKE",target="Lnet/optifine/reflect/Reflector;callBoolean(Ljava/lang/Object;Lnet/optifine/reflect/ReflectorMethod;[Ljava/lang/Object;)Z",remap=false),
            remap=false,require=0,allow=1)
    private boolean boop$sourceOptifineLayer(Object target,@Coerce Object reflectorMethod,Object[] arguments) {
        if(!(target instanceof Block)||arguments==null||arguments.length!=1||!(arguments[0] instanceof EnumWorldBlockLayer))return false;
        Block block=(Block)target;EnumWorldBlockLayer layer=(EnumWorldBlockLayer)arguments[0];
        if(!ViaModernBlockVisuals.hasModel(boop$sourceRenderState))return block.canRenderInLayer(layer);
        return layer==ViaModernBlockRenderCatalog.renderLayer(boop$sourceRenderState,block.getBlockLayer())
                ||ViaModernBlockVisuals.renderFluidOverlayThisPass(boop$sourceRenderState,layer);
    }

    @Redirect(method="rebuildChunk(FFFLnet/minecraft/client/renderer/chunk/ChunkCompileTaskGenerator;)V",
            at=@At(value="INVOKE",target="Lnet/minecraft/block/Block;getBlockLayer()Lnet/minecraft/util/EnumWorldBlockLayer;"),require=0,allow=1)
    private EnumWorldBlockLayer boop$sourceNativeLayer(Block block) {
        return ViaModernBlockVisuals.hasModel(boop$sourceRenderState)?ViaModernBlockRenderCatalog.renderLayer(boop$sourceRenderState,block.getBlockLayer()):block.getBlockLayer();
    }

    @Redirect(method="rebuildChunk(FFFLnet/minecraft/client/renderer/chunk/ChunkCompileTaskGenerator;)V",
            at=@At(value="INVOKE",target="Lnet/minecraft/block/Block;hasTileEntity(Lnet/minecraft/block/state/IBlockState;)Z",remap=false),require=0,allow=1)
    private boolean boop$sourceForgeTileRenderer(Block block,IBlockState state) {
        return !ViaModernSpecialBlockVisuals.replacesNativeRenderer(boop$sourceRenderState)&&block.hasTileEntity(state);
    }

    @Redirect(method="rebuildChunk(FFFLnet/minecraft/client/renderer/chunk/ChunkCompileTaskGenerator;)V",
            at=@At(value="INVOKE",target="Lnet/minecraft/block/Block;hasTileEntity()Z"),require=0,allow=1)
    private boolean boop$sourceNativeTileRenderer(Block block) {
        return !ViaModernSpecialBlockVisuals.replacesNativeRenderer(boop$sourceRenderState)&&block.hasTileEntity();
    }

    // OptiFine M5 replaces both native/Forge calls with its reflection bridge.
    @Redirect(method="rebuildChunk(FFFLnet/minecraft/client/renderer/chunk/ChunkCompileTaskGenerator;)V",
            at=@At(value="INVOKE",target="Lnet/optifine/reflect/ReflectorForge;blockHasTileEntity(Lnet/minecraft/block/state/IBlockState;)Z",remap=false),require=0,allow=1)
    private boolean boop$sourceOptifineTileRenderer(IBlockState state) {
        return !ViaModernSpecialBlockVisuals.replacesNativeRenderer(boop$sourceRenderState)&&state.getBlock().hasTileEntity(state);
    }
}
