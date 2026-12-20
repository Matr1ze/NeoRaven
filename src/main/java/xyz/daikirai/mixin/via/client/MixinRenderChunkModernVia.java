package xyz.daikirai.mixin.via.client;

import java.util.Iterator;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.renderer.chunk.RenderChunk;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumWorldBlockLayer;
import net.minecraft.world.IBlockAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Redirect;
import xyz.daikirai.via.modern.ViaModernBlockRenderCatalog;
import xyz.daikirai.via.modern.ViaModernBlockVisuals;
import xyz.daikirai.via.modern.ViaModernSpecialBlockVisuals;
import xyz.daikirai.via.modern.ViaModernWorldProtocol;

@Mixin(RenderChunk.class)
public abstract class MixinRenderChunkModernVia {
   @Unique
   private BlockPos boop$sourceRenderPosition;
   @Unique
   private int boop$sourceRenderState = -1;

   @Redirect(
      method = "rebuildChunk(FFFLnet/minecraft/client/renderer/chunk/ChunkCompileTaskGenerator;)V",
      at = @At(value = "INVOKE", target = "Ljava/util/Iterator;next()Ljava/lang/Object;", remap = false),
      require = 1,
      expect = 1,
      allow = 1
   )
   private Object boop$captureSourceRenderPosition(Iterator<?> iterator) {
      Object next = iterator.next();
      this.boop$sourceRenderPosition = next instanceof BlockPos ? (BlockPos)next : null;
      this.boop$sourceRenderState = ViaModernWorldProtocol.state(this.boop$sourceRenderPosition);
      return next;
   }

   @Redirect(
      method = "rebuildChunk(FFFLnet/minecraft/client/renderer/chunk/ChunkCompileTaskGenerator;)V",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/block/Block;getRenderType()I"),
      require = 1,
      expect = 1,
      allow = 1
   )
   private int boop$renderSourceAirProxy(Block block) {
      return ViaModernBlockVisuals.renderType(block, this.boop$sourceRenderPosition);
   }

   @Redirect(
      method = "rebuildChunk(FFFLnet/minecraft/client/renderer/chunk/ChunkCompileTaskGenerator;)V",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/world/IBlockAccess;extendedLevelsInChunkCache()Z"),
      require = 0,
      allow = 1
   )
   private boolean boop$sourceSectionIsNotEmpty(IBlockAccess cache) {
      return cache.func_72806_N() && !ViaModernWorldProtocol.hasRenderableSection(((RenderChunk)(Object)this).func_178568_j());
   }

   @Redirect(
      method = "rebuildChunk(FFFLnet/minecraft/client/renderer/chunk/ChunkCompileTaskGenerator;)V",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/block/Block;isOpaqueCube()Z"),
      require = 1,
      expect = 1,
      allow = 1
   )
   private boolean boop$sourceChunkOcclusion(Block block) {
      return ViaModernBlockRenderCatalog.opaque(this.boop$sourceRenderState, block.func_149662_c());
   }

   @Redirect(
      method = "rebuildChunk(FFFLnet/minecraft/client/renderer/chunk/ChunkCompileTaskGenerator;)V",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/block/Block;canRenderInLayer(Lnet/minecraft/util/EnumWorldBlockLayer;)Z", remap = false),
      require = 0,
      allow = 1
   )
   private boolean boop$sourceForgeLayer(Block block, EnumWorldBlockLayer layer) {
      return !ViaModernBlockVisuals.hasModel(this.boop$sourceRenderState)
         ? block.canRenderInLayer(layer)
         : layer == ViaModernBlockRenderCatalog.renderLayer(this.boop$sourceRenderState, block.func_180664_k())
            || ViaModernBlockVisuals.renderFluidOverlayThisPass(this.boop$sourceRenderState, layer);
   }

   @Redirect(
      method = "rebuildChunk(FFFLnet/minecraft/client/renderer/chunk/ChunkCompileTaskGenerator;)V",
      at = @At(
         value = "INVOKE",
         target = "Lnet/optifine/reflect/Reflector;callBoolean(Ljava/lang/Object;Lnet/optifine/reflect/ReflectorMethod;[Ljava/lang/Object;)Z",
         remap = false
      ),
      remap = false,
      require = 0,
      allow = 1
   )
   private boolean boop$sourceOptifineLayer(Object target, @Coerce Object reflectorMethod, Object[] arguments) {
      if (target instanceof Block && arguments != null && arguments.length == 1 && arguments[0] instanceof EnumWorldBlockLayer) {
         Block block = (Block)target;
         EnumWorldBlockLayer layer = (EnumWorldBlockLayer)arguments[0];
         return !ViaModernBlockVisuals.hasModel(this.boop$sourceRenderState)
            ? block.canRenderInLayer(layer)
            : layer == ViaModernBlockRenderCatalog.renderLayer(this.boop$sourceRenderState, block.func_180664_k())
               || ViaModernBlockVisuals.renderFluidOverlayThisPass(this.boop$sourceRenderState, layer);
      } else {
         return false;
      }
   }

   @Redirect(
      method = "rebuildChunk(FFFLnet/minecraft/client/renderer/chunk/ChunkCompileTaskGenerator;)V",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/block/Block;getBlockLayer()Lnet/minecraft/util/EnumWorldBlockLayer;"),
      require = 0,
      allow = 1
   )
   private EnumWorldBlockLayer boop$sourceNativeLayer(Block block) {
      return ViaModernBlockVisuals.hasModel(this.boop$sourceRenderState)
         ? ViaModernBlockRenderCatalog.renderLayer(this.boop$sourceRenderState, block.func_180664_k())
         : block.func_180664_k();
   }

   @Redirect(
      method = "rebuildChunk(FFFLnet/minecraft/client/renderer/chunk/ChunkCompileTaskGenerator;)V",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/block/Block;hasTileEntity(Lnet/minecraft/block/state/IBlockState;)Z", remap = false),
      require = 0,
      allow = 1
   )
   private boolean boop$sourceForgeTileRenderer(Block block, IBlockState state) {
      return !ViaModernSpecialBlockVisuals.replacesNativeRenderer(this.boop$sourceRenderState) && block.hasTileEntity(state);
   }

   @Redirect(
      method = "rebuildChunk(FFFLnet/minecraft/client/renderer/chunk/ChunkCompileTaskGenerator;)V",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/block/Block;hasTileEntity()Z"),
      require = 0,
      allow = 1
   )
   private boolean boop$sourceNativeTileRenderer(Block block) {
      return !ViaModernSpecialBlockVisuals.replacesNativeRenderer(this.boop$sourceRenderState) && block.func_149716_u();
   }

   @Redirect(
      method = "rebuildChunk(FFFLnet/minecraft/client/renderer/chunk/ChunkCompileTaskGenerator;)V",
      at = @At(value = "INVOKE", target = "Lnet/optifine/reflect/ReflectorForge;blockHasTileEntity(Lnet/minecraft/block/state/IBlockState;)Z", remap = false),
      require = 0,
      allow = 1
   )
   private boolean boop$sourceOptifineTileRenderer(IBlockState state) {
      return !ViaModernSpecialBlockVisuals.replacesNativeRenderer(this.boop$sourceRenderState) && state.func_177230_c().hasTileEntity(state);
   }
}
