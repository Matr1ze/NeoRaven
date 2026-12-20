package xyz.daikirai.mixin.via.client;

import net.minecraft.block.BlockLiquid;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.renderer.BlockRendererDispatcher;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.IBakedModel;
import net.minecraft.client.resources.model.SimpleBakedModel.Builder;
import net.minecraft.init.Blocks;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumWorldBlockLayer;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.WorldType;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraftforge.client.MinecraftForgeClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import xyz.daikirai.via.modern.ViaModernBlockRenderCatalog;
import xyz.daikirai.via.modern.ViaModernBlockVisuals;
import xyz.daikirai.via.modern.ViaModernWorldProtocol;

@Mixin(BlockRendererDispatcher.class)
public abstract class MixinBlockRendererDispatcherModernVia {
   private static final ThreadLocal<Boolean> BOOP_FLUID_RENDER = ThreadLocal.withInitial(() -> Boolean.FALSE);

   @Inject(method = "renderBlockDamage", at = @At("HEAD"), cancellable = true, require = 1)
   private void boop$sourceBlockDamage(IBlockState state, BlockPos pos, TextureAtlasSprite sprite, IBlockAccess world, CallbackInfo callback) {
      IBakedModel model = ViaModernBlockVisuals.model(pos);
      if (model != null) {
         IBakedModel damage = new Builder(model, sprite).func_177645_b();
         ((BlockRendererDispatcher)(Object)this).func_175019_b().func_178259_a(world, damage, state, pos, Tessellator.func_178181_a().func_178180_c());
         callback.cancel();
      } else if (ViaModernBlockRenderCatalog.invisible(ViaModernWorldProtocol.state(pos))) {
         callback.cancel();
      }
   }

   @Inject(method = "getModelFromBlockState", at = @At("RETURN"), cancellable = true, require = 1)
   private void boop$sourceBlockModel(IBlockState state, IBlockAccess world, BlockPos pos, CallbackInfoReturnable<IBakedModel> callback) {
      IBakedModel model = ViaModernBlockVisuals.model(pos);
      if (model != null) {
         callback.setReturnValue(model);
      }
   }

   @Inject(
      method = "renderBlock(Lnet/minecraft/block/state/IBlockState;Lnet/minecraft/util/BlockPos;Lnet/minecraft/world/IBlockAccess;Lnet/minecraft/client/renderer/WorldRenderer;)Z",
      at = @At("HEAD"),
      cancellable = true,
      require = 1,
      expect = 1,
      allow = 1
   )
   private void boop$renderSourceBlock(IBlockState state, BlockPos pos, IBlockAccess world, WorldRenderer buffer, CallbackInfoReturnable<Boolean> callback) {
      if (!BOOP_FLUID_RENDER.get()) {
         IBakedModel model = ViaModernBlockVisuals.model(pos);
         if (model != null) {
            EnumWorldBlockLayer layer = MinecraftForgeClient.getRenderLayer();
            boolean rendered = false;
            if (ViaModernBlockVisuals.renderSourceModelThisPass(ViaModernWorldProtocol.state(pos), layer)) {
               rendered = ((BlockRendererDispatcher)(Object)this).func_175019_b().func_178267_a(world, model, state, pos, buffer, true) || rendered;
            }

            if (ViaModernBlockVisuals.renderFluidOverlayThisPass(ViaModernWorldProtocol.state(pos), layer)) {
               rendered = boop$renderFluidOverlay((BlockRendererDispatcher)(Object)this, pos, world, buffer) || rendered;
            }

            callback.setReturnValue(rendered);
         }
      }
   }

   private static boolean boop$renderFluidOverlay(BlockRendererDispatcher dispatcher, BlockPos pos, IBlockAccess world, WorldRenderer buffer) {
      try {
         BOOP_FLUID_RENDER.set(Boolean.TRUE);
         IBlockState water = Blocks.field_150355_j.func_176223_P().func_177226_a(BlockLiquid.field_176367_b, 0);
         return dispatcher.func_175018_a(water, pos, new MixinBlockRendererDispatcherModernVia.BoopFluidAccess(world, pos), buffer);
      } finally {
         BOOP_FLUID_RENDER.set(Boolean.FALSE);
      }
   }

   private static final class BoopFluidAccess implements IBlockAccess {
      private final IBlockAccess delegate;
      private final BlockPos target;

      BoopFluidAccess(IBlockAccess delegate, BlockPos target) {
         this.delegate = delegate;
         this.target = target;
      }

      private boolean virtual(BlockPos pos) {
         int source = ViaModernWorldProtocol.state(pos);
         return pos.equals(this.target) || ViaModernBlockVisuals.hasFluidOverlay(source);
      }

      public TileEntity func_175625_s(BlockPos pos) {
         return this.delegate.func_175625_s(pos);
      }

      public int func_175626_b(BlockPos pos, int light) {
         return this.delegate.func_175626_b(pos, light);
      }

      public IBlockState func_180495_p(BlockPos pos) {
         return this.virtual(pos) ? Blocks.field_150355_j.func_176223_P().func_177226_a(BlockLiquid.field_176367_b, 0) : this.delegate.func_180495_p(pos);
      }

      public boolean func_175623_d(BlockPos pos) {
         return this.virtual(pos) ? false : this.delegate.func_175623_d(pos);
      }

      public BiomeGenBase func_180494_b(BlockPos pos) {
         return this.delegate.func_180494_b(pos);
      }

      public boolean func_72806_N() {
         return this.delegate.func_72806_N();
      }

      public int func_175627_a(BlockPos pos, EnumFacing face) {
         return this.delegate.func_175627_a(pos, face);
      }

      public WorldType func_175624_G() {
         return this.delegate.func_175624_G();
      }

      public boolean isSideSolid(BlockPos pos, EnumFacing face, boolean _default) {
         return this.virtual(pos) ? false : this.delegate.isSideSolid(pos, face, _default);
      }
   }
}
