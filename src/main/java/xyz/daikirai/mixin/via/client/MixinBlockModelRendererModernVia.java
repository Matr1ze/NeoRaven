package xyz.daikirai.mixin.via.client;

import xyz.daikirai.via.modern.ViaModernBlockRenderCatalog;
import net.minecraft.block.Block;
import net.minecraft.client.renderer.BlockModelRenderer;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.world.IBlockAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Source occlusion unions prevent a solid legacy proxy from swallowing modern geometry.
 * OptiFine's own face queries are hooked in MixinBlockModelRendererOptifineVia.
 */
@Mixin(BlockModelRenderer.class)
public abstract class MixinBlockModelRendererModernVia {
    @Redirect(method="renderModelAmbientOcclusion",at=@At(value="INVOKE",target="Lnet/minecraft/block/Block;shouldSideBeRendered(Lnet/minecraft/world/IBlockAccess;Lnet/minecraft/util/BlockPos;Lnet/minecraft/util/EnumFacing;)Z"),require=0,expect=0,allow=1)
    private boolean boop$sourceAmbientFace(Block block,IBlockAccess world,BlockPos neighbour,EnumFacing direction) {
        return ViaModernBlockRenderCatalog.shouldRenderFace(block,world,neighbour,direction);
    }

    @Redirect(method="renderModelStandard",at=@At(value="INVOKE",target="Lnet/minecraft/block/Block;shouldSideBeRendered(Lnet/minecraft/world/IBlockAccess;Lnet/minecraft/util/BlockPos;Lnet/minecraft/util/EnumFacing;)Z"),require=0,expect=0,allow=1)
    private boolean boop$sourceFlatFace(Block block,IBlockAccess world,BlockPos neighbour,EnumFacing direction) {
        return ViaModernBlockRenderCatalog.shouldRenderFace(block,world,neighbour,direction);
    }
}
