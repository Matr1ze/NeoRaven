package xyz.daikirai.via.modern;

import com.google.gson.*;
import com.viaversion.viaversion.api.minecraft.chunks.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicReference;
import net.minecraft.util.BlockPos;

/** Source registry IDs must survive downgrade, section replacement, and partial updates. */
public final class ViaModernWorldCacheCheck {
    private static int assertions;
    public static void main(String[] args) throws Exception {
        ViaModernWorldProtocol.Storage cache=new ViaModernWorldProtocol.Storage();
        require(cache.get(0,0,0)==-1,"Unloaded positions are unknown");
        cache.set(-17,-63,-31,35722);
        require(cache.get(-17,-63,-31)==35722,"Unsigned state and signed coordinates");
        require(cache.get(-18,-63,-31)==-1,"A partial section must not invent state 65535 or air");
        cache.set(-17,-63,-31,0);
        require(cache.get(-17,-63,-31)==0,"Air clears a former source state");
        for(int invalid:new int[]{-1,65535,65536,Integer.MAX_VALUE}) {
            cache.set(-17,-63,-31,invalid);
            require(cache.get(-17,-63,-31)==0,"Invalid state cannot overwrite known air");
        }
        cache.set(0,255,0,65534);
        require(cache.get(0,255,0)==65534,"Highest representable non-sentinel source state");
        JsonArray registry;
        try(Reader reader=new InputStreamReader(ViaModernWorldCacheCheck.class.getResourceAsStream("/assets/boop/via/blockstates-26.3.json"),"UTF-8")) {
            registry=new JsonParser().parse(reader).getAsJsonArray();
        }
        for(int id=0;id<registry.size();id++) {
            if(registry.get(id).isJsonNull())continue;
            int x=(id&31)-16,y=((id>>10)&31)-16,z=((id>>5)&31)-16;
            cache.set(x,y,z,id);
            require(cache.get(x,y,z)==id,"Exact official state ID "+id);
        }
        ChunkSection section=new ChunkSectionImpl();
        DataPalette palette=new DataPaletteImpl(4096,2);palette.addId(0);section.addPalette(PaletteType.BLOCKS,palette);
        palette.setIdAt(ChunkSection.index(3,4,5),30000);
        Chunk chunk=new Chunk1_21_5(-2,3,new ChunkSection[]{section},new Heightmap[0],Collections.emptyList());
        capture(cache,chunk,-4);
        require(cache.get(-29,-60,53)==30000,"Chunk uses actual minimum section Y");
        palette.setIdAt(ChunkSection.index(3,4,5),0);
        require(cache.get(-29,-60,53)==30000,"Subsequent palette downgrade cannot mutate captured IDs");
        require(cache.get(-30,-60,53)==0,"Full chunks preserve known air");
        capture(cache,new Chunk1_21_5(-2,3,new ChunkSection[1],new Heightmap[0],Collections.emptyList()),-4);
        require(cache.get(-29,-60,53)==-1,"New full chunk replaces stale sections");
        cache.set(0,64,0,100);cache.set(16,64,0,101);cache.set(0,80,0,102);cache.set(1000,64,1000,103);
        ViaModernWorldProtocol.Snapshot before=cache.snapshot(new net.minecraft.util.BlockPos(0,64,0));
        require(before.get(new net.minecraft.util.BlockPos(0,64,0))==100,"Snapshot keeps own section");
        require(before.get(new net.minecraft.util.BlockPos(16,64,0))==101,"Snapshot includes face neighbour chunk");
        require(before.get(new net.minecraft.util.BlockPos(0,80,0))==102,"Snapshot includes above section");
        require(before.get(new net.minecraft.util.BlockPos(1000,64,1000))==-1,"Snapshot excludes distant world chunks");
        cache.set(0,64,0,200);
        require(before.get(new net.minecraft.util.BlockPos(0,64,0))==100,"Copy-on-write update cannot mutate an in-flight rebuild");
        require(cache.get(0,64,0)==200,"Current source still advances immediately");
        cache.setSection(0,4,0,new com.viaversion.viaversion.api.minecraft.BlockChangeRecord[]{new com.viaversion.viaversion.api.minecraft.BlockChangeRecord1_16_2(0,0,0,300),new com.viaversion.viaversion.api.minecraft.BlockChangeRecord1_16_2(1,1,1,301)});
        require(cache.get(0,64,0)==300&&cache.get(1,65,1)==301,"Section packet publishes all source changes as one immutable array");
        require(before.get(new net.minecraft.util.BlockPos(0,64,0))==100,"Section update also preserves in-flight source view");
        ViaModernWorldProtocol.Snapshot stale=cache.snapshot(new BlockPos(0,64,0));
        cache.set(0,64,0,300);
        require(!forget(cache,stale,new BlockPos(0,64,0)),"Prediction cannot discard a server re-confirmation of the same state");
        require(cache.get(0,64,0)==300,"New server source survives stale prediction");
        ViaModernWorldProtocol.Snapshot predicted=cache.snapshot(new BlockPos(0,64,0));
        require(forget(cache,predicted,new BlockPos(0,64,0)),"A locally changed native cell relinquishes its old confirmed source model");
        require(cache.get(0,64,0)==-1,"Predicted placement or breaking uses native geometry until confirmation");
        require(cache.get(1,65,1)==301,"Prediction leaves neighboring confirmed cells untouched");
        require(predicted.get(new net.minecraft.util.BlockPos(0,64,0))==300,"Prediction never mutates an in-flight render snapshot");
        require(!forget(cache,cache.snapshot(new BlockPos(0,64,0)),new BlockPos(0,64,0)),"Repeated prediction cannot invent unknown source states");
        cache.set(0,64,0,302);
        require(cache.get(0,64,0)==302,"Authoritative denial or acceptance replaces the predicted fallback");
        cache.unload(0,0);
        require(before.get(new net.minecraft.util.BlockPos(0,64,0))==100,"Unloading cannot expose native proxy halfway through rebuild");
        require(cache.get(0,64,0)==-1,"Unload remains visible to the next rebuild");
        require(cache.get(16,64,0)==101,"Unload affects only its own chunk");
        long epoch=cache.epoch;cache.clear();
        require(cache.epoch!=epoch&&cache.chunks.isEmpty(),"Respawn discards cache and invalidates queued render tasks");
        checkPredictionTokens();
        checkAtomicSnapshots();
        System.out.println("PASS ViaModernWorldCacheCheck ("+assertions+" assertions; all "+registry.size()+" official source state IDs; no sockets or OpenGL)");
    }
    private static void checkPredictionTokens(){
        ViaModernWorldProtocol.Storage cache=new ViaModernWorldProtocol.Storage();
        BlockPos target=new BlockPos(0,64,0),neighbor=target.east(),otherSection=target.up(16);
        cache.set(0,64,0,100);cache.set(1,64,0,101);
        ViaModernWorldProtocol.Snapshot batch=cache.snapshot(target);
        boolean[] forgotten=cache.forget(batch,new BlockPos[]{target,neighbor});
        require(forgotten[0]&&forgotten[1],"All changed cells in one captured section are invalidated together");
        require(cache.get(0,64,0)==-1&&cache.get(1,64,0)==-1,"Batch publishes both native fallbacks");
        require(batch.get(target)==100&&batch.get(neighbor)==101,"Batched prediction keeps both in-flight render cells immutable");
        cache.set(0,64,0,100);
        ViaModernWorldProtocol.Snapshot independent=cache.snapshot(target);
        cache.set(otherSection.getX(),otherSection.getY(),otherSection.getZ(),200);
        require(forget(cache,independent,target),"An unrelated section update cannot block local prediction");
        require(cache.get(0,80,0)==200,"Prediction retains an unrelated section update");
        cache.set(0,64,0,100);
        ViaModernWorldProtocol.Snapshot sectionConfirmation=cache.snapshot(target);
        cache.setSection(0,4,0,new com.viaversion.viaversion.api.minecraft.BlockChangeRecord[]{new com.viaversion.viaversion.api.minecraft.BlockChangeRecord1_16_2(0,0,0,100)});
        require(!forget(cache,sectionConfirmation,target)&&cache.get(0,64,0)==100,"Same-value section packet supersedes the captured prediction token");
        ViaModernWorldProtocol.Snapshot fullConfirmation=cache.snapshot(target);
        ChunkSection section=new ChunkSectionImpl();
        DataPalette palette=new DataPaletteImpl(4096,2);palette.addId(0);section.addPalette(PaletteType.BLOCKS,palette);
        palette.setIdAt(ChunkSection.index(0,0,0),100);
        capture(cache,new Chunk1_21_5(0,0,new ChunkSection[]{section},new Heightmap[0],Collections.emptyList()),4);
        require(!forget(cache,fullConfirmation,target)&&cache.get(0,64,0)==100,"Same-value full chunk supersedes the captured prediction token");
        require(fullConfirmation.get(target)==100&&fullConfirmation.get(otherSection)==200,"Full chunk replacement preserves the complete prior snapshot");
        ViaModernWorldProtocol.Snapshot beforeUnload=cache.snapshot(target);
        cache.unload(0,0);cache.set(0,64,0,100);
        require(!forget(cache,beforeUnload,target)&&cache.get(0,64,0)==100,"Unload and same-value reload cannot reuse the captured token");
        require(beforeUnload.get(target)==100,"Unload and reload retain the original in-flight snapshot");
        ViaModernWorldProtocol.Snapshot beforeClear=cache.snapshot(target);
        ViaModernWorldProtocol.ChunkData reused=cache.chunks.get(com.viaversion.viaversion.api.minecraft.ChunkPosition.chunkKey(0,0));
        cache.clear();cache.replace(0,0,reused);
        require(!forget(cache,beforeClear,target)&&cache.get(0,64,0)==100,"Clear rejects the old epoch even if its exact immutable section token is reused");
        require(beforeClear.get(target)==100,"Clear retains a render snapshot from the previous epoch");
    }
    private static void checkAtomicSnapshots()throws Exception{
        final ViaModernWorldProtocol.Storage cache=new ViaModernWorldProtocol.Storage();
        final BlockPos a=new BlockPos(0,64,0),b=a.up(16),c=a.east(16);
        final AtomicReference<Throwable> failure=new AtomicReference<Throwable>();
        final CountDownLatch start=new CountDownLatch(1);
        Thread packets=new Thread(()->{
            try{
                start.await();
                for(int state=1;state<=300;state++){
                    cache.clear();
                    ChunkSection[] sections=new ChunkSection[2];
                    for(int i=0;i<sections.length;i++){
                        sections[i]=new ChunkSectionImpl();DataPalette palette=new DataPaletteImpl(4096,1);
                        palette.addId(state);sections[i].addPalette(PaletteType.BLOCKS,palette);
                    }
                    capture(cache,new Chunk1_21_5(0,0,sections,new Heightmap[0],Collections.emptyList()),4);
                    capture(cache,new Chunk1_21_5(1,0,sections,new Heightmap[0],Collections.emptyList()),4);
                    if((state&7)==0)cache.unload(0,0);else if((state&7)==1)cache.unload(1,0);
                }
            }catch(Throwable error){failure.set(error);}
        },"test-world-packets");
        packets.setDaemon(true);packets.start();start.countDown();
        int snapshots=0;long deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(10);
        do{
            ViaModernWorldProtocol.Snapshot view=cache.snapshot(a);
            if(view.get(a)!=view.get(b))throw new AssertionError("Concurrent full chunk publication, unload and clear cannot expose mixed section snapshots");
            for(BlockPos pos:new BlockPos[]{a,b,c})if(view.get(pos)!=-1&&view.get(pos)!=view.epoch)
                throw new AssertionError("A snapshot must capture one clear epoch across neighboring chunks");
            snapshots++;
        }while((packets.isAlive()||snapshots<300)&&System.nanoTime()<deadline);
        packets.join(1000);
        require(!packets.isAlive()&&snapshots>=300,"Concurrent packet publication completes while coherent source snapshots are captured");
        require(failure.get()==null,"Concurrent packet writer completed successfully: "+failure.get());
    }
    private static boolean forget(ViaModernWorldProtocol.Storage cache,ViaModernWorldProtocol.Snapshot snapshot,BlockPos pos){return cache.forget(snapshot,new BlockPos[]{pos})[0];}
    private static void capture(ViaModernWorldProtocol.Storage cache,Chunk chunk,int minSection){
        cache.enqueueChunk(chunk,minSection);
        try{ViaModernWorldQueueSnapshotCheck.idle(cache);}
        catch(Exception failure){throw new AssertionError("Queued source capture did not finish",failure);}
    }
    private static void require(boolean value,String message){assertions++;if(!value)throw new AssertionError(message);}
}
