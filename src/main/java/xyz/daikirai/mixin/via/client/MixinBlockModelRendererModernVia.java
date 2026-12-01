package xyz.daikirai.mixin.via.client;

import xyz.daikirai.via.modern.ViaModernBlockRenderCatalog;
import net.minecraft.block.Block;
import net.minecraft.client.renderer.BlockModelRenderer;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.world.IBlockAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Dynamic;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Group;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Source occlusion unions prevent a solid legacy proxy from swallowing modern geometry. */
@Mixin(BlockModelRenderer.class)
public abstract class MixinBlockModelRendererModernVia {
    @Group(name="boop_source_ambient_face",min=1,max=1)
    @Redirect(method="renderModelAmbientOcclusion",at=@At(value="INVOKE",target="Lnet/minecraft/block/Block;shouldSideBeRendered(Lnet/minecraft/world/IBlockAccess;Lnet/minecraft/util/BlockPos;Lnet/minecraft/util/EnumFacing;)Z"),require=0,expect=0,allow=1)
    private boolean boop$sourceAmbientFace(Block block,IBlockAccess world,BlockPos neighbour,EnumFacing direction) {
        return ViaModernBlockRenderCatalog.shouldRenderFace(block,world,neighbour,direction);
    }

    @Group(name="boop_source_flat_face",min=1,max=1)
    @Redirect(method="renderModelStandard",at=@At(value="INVOKE",target="Lnet/minecraft/block/Block;shouldSideBeRendered(Lnet/minecraft/world/IBlockAccess;Lnet/minecraft/util/BlockPos;Lnet/minecraft/util/EnumFacing;)Z"),require=0,expect=0,allow=1)
    private boolean boop$sourceFlatFace(Block block,IBlockAccess world,BlockPos neighbour,EnumFacing direction) {
        return ViaModernBlockRenderCatalog.shouldRenderFace(block,world,neighbour,direction);
    }

    // OptiFine M5 moves the actual face query out of both vanilla wrappers.
    @Dynamic("OptiFine M5 BlockModelRenderer.renderModelSmooth")
    @SuppressWarnings("target")
    @Group(name="boop_source_ambient_face",min=1,max=1)
    @Redirect(method="renderModelSmooth(Lnet/minecraft/world/IBlockAccess;Lnet/minecraft/client/resources/model/IBakedModel;Lnet/minecraft/block/state/IBlockState;Lnet/minecraft/util/BlockPos;Lnet/minecraft/client/renderer/WorldRenderer;Z)Z",
            at=@At(value="INVOKE",target="Lnet/minecraft/block/Block;shouldSideBeRendered(Lnet/minecraft/world/IBlockAccess;Lnet/minecraft/util/BlockPos;Lnet/minecraft/util/EnumFacing;)Z",remap=true),
            remap=false,require=0,expect=0,allow=1)
    private boolean boop$sourceOptifineAmbientFace(Block block,IBlockAccess world,BlockPos neighbour,EnumFacing direction) {
        return ViaModernBlockRenderCatalog.shouldRenderFace(block,world,neighbour,direction);
    }

    @Dynamic("OptiFine M5 BlockModelRenderer.renderModelFlat")
    @SuppressWarnings("target")
    @Group(name="boop_source_flat_face",min=1,max=1)
    @Redirect(method="renderModelFlat(Lnet/minecraft/world/IBlockAccess;Lnet/minecraft/client/resources/model/IBakedModel;Lnet/minecraft/block/state/IBlockState;Lnet/minecraft/util/BlockPos;Lnet/minecraft/client/renderer/WorldRenderer;Z)Z",
            at=@At(value="INVOKE",target="Lnet/minecraft/block/Block;shouldSideBeRendered(Lnet/minecraft/world/IBlockAccess;Lnet/minecraft/util/BlockPos;Lnet/minecraft/util/EnumFacing;)Z",remap=true),
            remap=false,require=0,expect=0,allow=1)
    private boolean boop$sourceOptifineFlatFace(Block block,IBlockAccess world,BlockPos neighbour,EnumFacing direction) {
        return ViaModernBlockRenderCatalog.shouldRenderFace(block,world,neighbour,direction);
    }
}
