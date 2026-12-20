package xyz.daikirai.mixin.via.client;

import net.minecraft.block.Block;
import net.minecraft.client.renderer.BlockModelRenderer;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.world.IBlockAccess;
import org.spongepowered.asm.mixin.Dynamic;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import xyz.daikirai.via.modern.ViaModernBlockRenderCatalog;

@Mixin(BlockModelRenderer.class)
public abstract class MixinBlockModelRendererOptifineVia {
   @Redirect(
      method = "renderModelSmooth(Lnet/minecraft/world/IBlockAccess;Lnet/minecraft/client/resources/model/IBakedModel;Lnet/minecraft/block/state/IBlockState;Lnet/minecraft/util/BlockPos;Lnet/minecraft/client/renderer/WorldRenderer;Z)Z",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/block/Block;shouldSideBeRendered(Lnet/minecraft/world/IBlockAccess;Lnet/minecraft/util/BlockPos;Lnet/minecraft/util/EnumFacing;)Z",
         remap = true
      ),
      remap = false,
      require = 0,
      expect = 0,
      allow = 1
   )
   @Dynamic("OptiFine M5 BlockModelRenderer.renderModelSmooth")
   private boolean boop$sourceOptifineAmbientFace(Block block, IBlockAccess world, BlockPos neighbour, EnumFacing direction) {
      return ViaModernBlockRenderCatalog.shouldRenderFace(block, world, neighbour, direction);
   }

   @Redirect(
      method = "renderModelFlat(Lnet/minecraft/world/IBlockAccess;Lnet/minecraft/client/resources/model/IBakedModel;Lnet/minecraft/block/state/IBlockState;Lnet/minecraft/util/BlockPos;Lnet/minecraft/client/renderer/WorldRenderer;Z)Z",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/block/Block;shouldSideBeRendered(Lnet/minecraft/world/IBlockAccess;Lnet/minecraft/util/BlockPos;Lnet/minecraft/util/EnumFacing;)Z",
         remap = true
      ),
      remap = false,
      require = 0,
      expect = 0,
      allow = 1
   )
   @Dynamic("OptiFine M5 BlockModelRenderer.renderModelFlat")
   private boolean boop$sourceOptifineFlatFace(Block block, IBlockAccess world, BlockPos neighbour, EnumFacing direction) {
      return ViaModernBlockRenderCatalog.shouldRenderFace(block, world, neighbour, direction);
   }
}
