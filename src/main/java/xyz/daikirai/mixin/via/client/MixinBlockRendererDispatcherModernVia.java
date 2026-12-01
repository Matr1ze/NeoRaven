package xyz.daikirai.mixin.via.client;
import xyz.daikirai.via.modern.ViaModernBlockVisuals;
import xyz.daikirai.via.modern.ViaModernBlockRenderCatalog;
import xyz.daikirai.via.modern.ViaModernWorldProtocol;
import net.minecraft.block.state.IBlockState;
import net.minecraft.block.BlockLiquid;
import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.client.renderer.BlockRendererDispatcher;
import net.minecraftforge.client.MinecraftForgeClient;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.WorldType;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.SimpleBakedModel;
import net.minecraft.client.resources.model.IBakedModel;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumWorldBlockLayer;
import net.minecraft.world.IBlockAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(BlockRendererDispatcher.class)
public abstract class MixinBlockRendererDispatcherModernVia {
    private static final ThreadLocal<Boolean> BOOP_FLUID_RENDER=ThreadLocal.withInitial(()->Boolean.FALSE);
    /** The native damage path queries BlockModelShapes directly, bypassing getModelFromBlockState. */
    @Inject(method="renderBlockDamage",at=@At("HEAD"),cancellable=true,require=1)
    private void boop$sourceBlockDamage(IBlockState state,BlockPos pos,TextureAtlasSprite sprite,IBlockAccess world,CallbackInfo callback){
        IBakedModel model=ViaModernBlockVisuals.model(pos);
        if(model!=null){
            IBakedModel damage=new SimpleBakedModel.Builder(model,sprite).makeBakedModel();
            ((BlockRendererDispatcher)(Object)this).getBlockModelRenderer().renderModel(world,damage,state,pos,Tessellator.getInstance().getWorldRenderer());
            callback.cancel();
        }else if(ViaModernBlockRenderCatalog.invisible(ViaModernWorldProtocol.state(pos)))callback.cancel();
    }
    @Inject(method="getModelFromBlockState",at=@At("RETURN"),cancellable=true,require=1)
    private void boop$sourceBlockModel(IBlockState state,IBlockAccess world,BlockPos pos,CallbackInfoReturnable<IBakedModel> callback){IBakedModel model=ViaModernBlockVisuals.model(pos);if(model!=null)callback.setReturnValue(model);}
    @Inject(method="renderBlock(Lnet/minecraft/block/state/IBlockState;Lnet/minecraft/util/BlockPos;Lnet/minecraft/world/IBlockAccess;Lnet/minecraft/client/renderer/WorldRenderer;)Z",at=@At("HEAD"),cancellable=true,require=1,expect=1,allow=1)
    private void boop$renderSourceBlock(IBlockState state,BlockPos pos,IBlockAccess world,WorldRenderer buffer,CallbackInfoReturnable<Boolean> callback){
        if(BOOP_FLUID_RENDER.get())return;
        IBakedModel model=ViaModernBlockVisuals.model(pos);
        if(model==null)return;
        EnumWorldBlockLayer layer=MinecraftForgeClient.getRenderLayer();
        boolean rendered=false;
        if(ViaModernBlockVisuals.renderSourceModelThisPass(ViaModernWorldProtocol.state(pos),layer))
            rendered=((BlockRendererDispatcher)(Object)this).getBlockModelRenderer().renderModel(world,model,state,pos,buffer,true)||rendered;
        if(ViaModernBlockVisuals.renderFluidOverlayThisPass(ViaModernWorldProtocol.state(pos),layer))
            rendered=boop$renderFluidOverlay((BlockRendererDispatcher)(Object)this,pos,world,buffer)||rendered;
        callback.setReturnValue(rendered);
    }

    private static boolean boop$renderFluidOverlay(BlockRendererDispatcher dispatcher,BlockPos pos,IBlockAccess world,WorldRenderer buffer){
        try {
            BOOP_FLUID_RENDER.set(Boolean.TRUE);
            IBlockState water=Blocks.water.getDefaultState().withProperty(BlockLiquid.LEVEL,Integer.valueOf(0));
            return dispatcher.renderBlock(water,pos,new BoopFluidAccess(world,pos),buffer);
        } finally { BOOP_FLUID_RENDER.set(Boolean.FALSE); }
    }

    /** Supplies a virtual source-water cell for a plant/kelp proxy that ViaBackwards mapped to air. */
    private static final class BoopFluidAccess implements IBlockAccess {
        private final IBlockAccess delegate; private final BlockPos target;
        BoopFluidAccess(IBlockAccess delegate,BlockPos target){this.delegate=delegate;this.target=target;}
        private boolean virtual(BlockPos pos){int source=ViaModernWorldProtocol.state(pos);return pos.equals(target)||ViaModernBlockVisuals.hasFluidOverlay(source);}
        public TileEntity getTileEntity(BlockPos pos){return delegate.getTileEntity(pos);}
        public int getCombinedLight(BlockPos pos,int light){return delegate.getCombinedLight(pos,light);}
        public IBlockState getBlockState(BlockPos pos){return virtual(pos)?Blocks.water.getDefaultState().withProperty(BlockLiquid.LEVEL,Integer.valueOf(0)):delegate.getBlockState(pos);}
        public boolean isAirBlock(BlockPos pos){return virtual(pos)?false:delegate.isAirBlock(pos);}
        public BiomeGenBase getBiomeGenForCoords(BlockPos pos){return delegate.getBiomeGenForCoords(pos);}
        public boolean extendedLevelsInChunkCache(){return delegate.extendedLevelsInChunkCache();}
        public int getStrongPower(BlockPos pos,net.minecraft.util.EnumFacing face){return delegate.getStrongPower(pos,face);}
        public WorldType getWorldType(){return delegate.getWorldType();}
        public boolean isSideSolid(BlockPos pos,net.minecraft.util.EnumFacing face,boolean _default){return virtual(pos)?false:delegate.isSideSolid(pos,face,_default);}
    }
}
