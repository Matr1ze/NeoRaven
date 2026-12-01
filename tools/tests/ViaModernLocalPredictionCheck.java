package xyz.daikirai.via.modern;

import java.lang.reflect.Field;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.init.Bootstrap;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.entity.Entity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.chunk.IChunkProvider;
import sun.misc.Unsafe;

/** Replays native placement, breaking and denial against the compiled source cache. */
public final class ViaModernLocalPredictionCheck {
    private static int assertions;
    public static void main(String[] args)throws Exception{
        Field boot=Bootstrap.class.getDeclaredField("alreadyRegistered");boot.setAccessible(true);boot.setBoolean(null,true);
        Block.registerBlocks();Item.registerItems();
        Grid world=(Grid)unsafe().allocateInstance(Grid.class);world.blocks=new HashMap<BlockPos,IBlockState>();world.dirty=new ArrayList<BlockPos>();
        ViaModernWorldProtocol.Storage source=new ViaModernWorldProtocol.Storage();
        world.source=source;
        BlockPos target=new BlockPos(0,64,0),neighbor=target.east(),upper=target.up(2);
        source.set(0,64,0,100);source.set(1,64,0,101);
        world.blocks.put(target,Blocks.stone.getDefaultState());world.blocks.put(neighbor,Blocks.stone.getDefaultState());
        ViaModernWorldProtocol.Prediction removed=new ViaModernWorldProtocol.Prediction(world,target,source);
        world.blocks.remove(target);removed.apply();
        require(source.get(0,64,0)==0,"Broken native block publishes source air instead of stale source geometry");
        require(source.get(1,64,0)==101,"Unchanged neighbor retains its confirmed modern geometry");
        require(world.dirty.equals(Collections.singletonList(target.add(-1,-1,-1))),"Only locally changed source range is rebuilt");
        source.set(0,64,0,0);world.dirty.clear();
        ViaModernWorldProtocol.Prediction placed=new ViaModernWorldProtocol.Prediction(world,target,source);
        world.blocks.put(target,Blocks.stone.getDefaultState());placed.apply();
        require(source.get(0,64,0)==-1,"Known source air cannot hide native predicted placement");
        require(world.dirty.size()==1,"Placement invalidates the previously empty render section");
        source.set(0,64,0,102);
        require(source.get(0,64,0)==102,"Authoritative source confirmation replaces prediction fallback");
        ViaModernWorldProtocol.Prediction stale=new ViaModernWorldProtocol.Prediction(world,target,source);
        world.blocks.remove(target);source.set(0,64,0,103);stale.apply();
        require(source.get(0,64,0)==103,"Prediction cannot discard a newer correction received during use");
        source.set(0,66,0,0);
        ViaModernWorldProtocol.Prediction door=new ViaModernWorldProtocol.Prediction(world,target,source);
        world.blocks.put(upper,Blocks.oak_door.getDefaultState());door.apply();
        require(source.get(0,66,0)==-1,"Placement on top of the clicked cell includes the upper door half");
        source.set(0,64,0,104);world.blocks.put(target,Blocks.stone.getDefaultState());world.dirty.clear();
        ViaModernWorldProtocol.Prediction reconfirmed=new ViaModernWorldProtocol.Prediction(world,target,source);
        world.blocks.remove(target);
        runPacket(()->source.set(0,64,0,104));
        reconfirmed.apply();
        require(source.get(0,64,0)==104,"A Netty-style same-value server confirmation survives native prediction");
        require(world.dirty.isEmpty(),"Preserved server confirmation does not request a fallback rebuild");
        world.blocks.put(target,Blocks.stone.getDefaultState());
        ViaModernWorldProtocol.Prediction duringApply=new ViaModernWorldProtocol.Prediction(world,target,source);
        world.blocks.remove(target);world.onRead=()->runPacket(()->source.set(0,64,0,104));
        duringApply.apply();
        require(source.get(0,64,0)==104,"A same-value packet arriving during native comparison remains authoritative");
        world.blocks.put(target,Blocks.stone.getDefaultState());
        ViaModernWorldProtocol.Prediction previousWorld=new ViaModernWorldProtocol.Prediction(world,target,source);
        world.blocks.remove(target);world.onRead=()->runPacket(()->{source.clear();source.set(0,64,0,104);});
        previousWorld.apply();
        require(source.get(0,64,0)==104,"A clear and same-value new-world update during apply cannot be discarded");
        world.onRead=()->runPacket(()->source.set(0,64,0,104));
        ViaModernWorldProtocol.Prediction duringCapture=new ViaModernWorldProtocol.Prediction(world,target,source);
        world.blocks.put(target,Blocks.stone.getDefaultState());duringCapture.apply();
        require(source.get(0,64,0)==104,"A packet during native capture supersedes the initial immutable source snapshot");
        source.clear();world.blocks.clear();world.dirty.clear();
        source.set(0,64,0,0);source.set(1,64,0,0);source.set(0,66,0,0);
        ViaModernWorldProtocol.Snapshot inFlight=source.snapshot(target);
        ViaModernWorldProtocol.Prediction multiple=new ViaModernWorldProtocol.Prediction(world,target,source);
        world.blocks.put(target,Blocks.stone.getDefaultState());world.blocks.put(neighbor,Blocks.stone.getDefaultState());world.blocks.put(upper,Blocks.oak_door.getDefaultState());
        multiple.apply();
        require(source.get(0,64,0)==-1&&source.get(1,64,0)==-1&&source.get(0,66,0)==-1,"Multiple changed native cells in one section all relinquish stale source data");
        require(world.dirty.size()==3,"Every changed native cell requests its render rebuild");
        require(inFlight.get(target)==0&&inFlight.get(neighbor)==0&&inFlight.get(upper)==0,"Multi-cell prediction preserves an in-flight render snapshot");
        source.set(0,64,0,100);world.dirty.clear();
        ViaModernWorldProtocol.Prediction independent=new ViaModernWorldProtocol.Prediction(world,target,source);
        runPacket(()->source.set(0,80,0,200));world.blocks.remove(target);independent.apply();
        require(source.get(0,64,0)==0&&source.get(0,80,0)==200,"An unrelated section packet leaves local air prediction effective");
        require(world.dirty.size()==1,"An unrelated section packet does not suppress the changed cell render rebuild");
        require(ViaModernItemModels.modelLocation(new ItemStack(Blocks.farmland)).toString().equals("minecraft:farmland#inventory"),"Unmarked native farmland item has its shipped inventory model");
        require(ViaModernItemModels.modelLocation(new ItemStack(Blocks.dirt))==null,"Ordinary native block items retain their registered model");
        ItemStack glowstone=new ItemStack(Blocks.glowstone);
        require(ViaModernWorldProtocol.shouldSuppressGlowstonePlacement(glowstone,25178),"Native glowstone suppresses local placement prediction on an uncharged respawn anchor");
        require(ViaModernWorldProtocol.shouldSuppressGlowstonePlacement(glowstone,25182),"Native glowstone suppresses local placement prediction on a fully charged respawn anchor");
        require(!ViaModernWorldProtocol.shouldSuppressGlowstonePlacement(glowstone,25177)
                &&!ViaModernWorldProtocol.shouldSuppressGlowstonePlacement(glowstone,25183),"Neighboring source states retain ordinary glowstone placement");
        require(!ViaModernWorldProtocol.shouldSuppressGlowstonePlacement(new ItemStack(Blocks.glowstone),-1),"Unknown and legacy source states retain ordinary glowstone placement");
        glowstone.setTagInfo("VB|Protocol1_16To1_15_2|id",new net.minecraft.nbt.NBTTagInt(999));
        require(!ViaModernWorldProtocol.shouldSuppressGlowstonePlacement(glowstone,25180),"Translated glowstone identity is excluded from native-anchor prediction suppression");
        System.out.println("PASS ViaModernLocalPredictionCheck ("+assertions+" assertions; compiled native prediction/cache behavior, actual ItemBlock identity; no server or OpenGL)");
    }
    public static final class Grid extends World {
        Map<BlockPos,IBlockState> blocks;List<BlockPos> dirty;ViaModernWorldProtocol.Storage source;Runnable onRead;
        private Grid(){super(null,null,null,null,true);}
        protected IChunkProvider createChunkProvider(){return null;}
        protected int getRenderDistanceChunks(){return 8;}
        public IBlockState getBlockState(BlockPos pos){
            if(Thread.holdsLock(source))throw new AssertionError("Native world reads must not hold the cache monitor");
            Runnable callback=onRead;onRead=null;if(callback!=null)callback.run();
            IBlockState s=blocks.get(pos);return s==null?Blocks.air.getDefaultState():s;
        }
        public void markBlockRangeForRenderUpdate(BlockPos a,BlockPos b){
            if(Thread.holdsLock(source))throw new AssertionError("Render callbacks must not hold the cache monitor");
            dirty.add(a);
        }
        public boolean canBlockBePlaced(Block block,BlockPos pos,boolean ignoreCollision,EnumFacing face,Entity entity,ItemStack stack){
            return getBlockState(pos).getBlock()==Blocks.air;
        }
        public boolean setBlockState(BlockPos pos,IBlockState state,int flags){blocks.put(pos,state);return true;}
        public void playSoundEffect(double x,double y,double z,String name,float volume,float pitch){}
    }
    private static void runPacket(Runnable mutation){
        final AtomicReference<Throwable> failure=new AtomicReference<Throwable>();
        Thread packet=new Thread(()->{try{mutation.run();}catch(Throwable error){failure.set(error);}},"test-prediction-packet");
        packet.setDaemon(true);packet.start();
        try{packet.join(5000);}catch(InterruptedException error){throw new AssertionError(error);}
        require(!packet.isAlive(),"Packet mutation can complete during a world callback without cache-lock deadlock");
        require(failure.get()==null,"Packet mutation completes successfully: "+failure.get());
    }
    private static Unsafe unsafe()throws Exception{Field f=Unsafe.class.getDeclaredField("theUnsafe");f.setAccessible(true);return (Unsafe)f.get(null);}
    private static void require(boolean value,String message){assertions++;if(!value)throw new AssertionError(message);}
}
