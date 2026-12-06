package xyz.daikirai.mixin.via.client;

import xyz.daikirai.via.modern.ViaModernBlockRenderCatalog;
import net.minecraft.block.Block;
import net.minecraft.client.renderer.BlockModelRenderer;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.world.IBlockAccess;
import org.spongepowered.asm.mixin.Dynamic;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * OptiFine M5 moves the actual face query out of both vanilla wrappers. These methods only exist in
 * OptiFine's BlockModelRenderer, and Mixin fails the whole class when a target method name is missing,
 * so this mixin is only applied when OptiFine is present (see OptifineMixinPlugin).
 */
@Mixin(BlockModelRenderer.class)
public abstract class MixinBlockModelRendererOptifineVia {
    @Dynamic("OptiFine M5 BlockModelRenderer.renderModelSmooth")
    @SuppressWarnings("target")
    @Redirect(method="renderModelSmooth(Lnet/minecraft/world/IBlockAccess;Lnet/minecraft/client/resources/model/IBakedModel;Lnet/minecraft/block/state/IBlockState;Lnet/minecraft/util/BlockPos;Lnet/minecraft/client/renderer/WorldRenderer;Z)Z",
            at=@At(value="INVOKE",target="Lnet/minecraft/block/Block;shouldSideBeRendered(Lnet/minecraft/world/IBlockAccess;Lnet/minecraft/util/BlockPos;Lnet/minecraft/util/EnumFacing;)Z",remap=true),
            remap=false,require=0,expect=0,allow=1)
    private boolean boop$sourceOptifineAmbientFace(Block block,IBlockAccess world,BlockPos neighbour,EnumFacing direction) {
        return ViaModernBlockRenderCatalog.shouldRenderFace(block,world,neighbour,direction);
    }

    @Dynamic("OptiFine M5 BlockModelRenderer.renderModelFlat")
    @SuppressWarnings("target")
    @Redirect(method="renderModelFlat(Lnet/minecraft/world/IBlockAccess;Lnet/minecraft/client/resources/model/IBakedModel;Lnet/minecraft/block/state/IBlockState;Lnet/minecraft/util/BlockPos;Lnet/minecraft/client/renderer/WorldRenderer;Z)Z",
            at=@At(value="INVOKE",target="Lnet/minecraft/block/Block;shouldSideBeRendered(Lnet/minecraft/world/IBlockAccess;Lnet/minecraft/util/BlockPos;Lnet/minecraft/util/EnumFacing;)Z",remap=true),
            remap=false,require=0,expect=0,allow=1)
    private boolean boop$sourceOptifineFlatFace(Block block,IBlockAccess world,BlockPos neighbour,EnumFacing direction) {
        return ViaModernBlockRenderCatalog.shouldRenderFace(block,world,neighbour,direction);
    }
}
