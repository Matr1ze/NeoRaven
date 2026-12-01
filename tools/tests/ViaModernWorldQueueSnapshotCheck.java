package xyz.daikirai.via.modern;

import com.viaversion.viaversion.api.minecraft.BlockChangeRecord;
import com.viaversion.viaversion.api.minecraft.BlockChangeRecord1_16_2;
import com.viaversion.viaversion.api.minecraft.chunks.*;
import java.lang.reflect.Field;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/** Exercises the real enqueue APIs while subsequent Via handlers mutate their packet objects. */
public final class ViaModernWorldQueueSnapshotCheck {
    private static int assertions;
    private static final List<String> failures = new ArrayList<String>();

    public static void main(String[] args) throws Exception {
        run("queued chunk detaches palette and section array", new Check() {
            public void check() throws Exception { chunkMutation(); }
        });
        run("queued section detaches records and record array", new Check() {
            public void check() throws Exception { sectionMutation(); }
        });
        run("chunk/section/block FIFO and clear/unload epochs", new Check() {
            public void check() throws Exception { orderAndEpoch(); }
        });
        run("already-dequeued old-epoch operations cannot publish or unload", new Check() {
            public void check() throws Exception { staleOperations(); }
        });
        if (!failures.isEmpty()) throw new AssertionError(failures.toString());
        System.out.println("PASS ViaModernWorldQueueSnapshotCheck (" + assertions
                + " assertions; actual production enqueue APIs; delayed workers and mutable Via packet inputs; no sockets/OpenGL)");
    }

    private static void chunkMutation() throws Exception {
        ViaModernWorldProtocol.Storage cache = new ViaModernWorldProtocol.Storage();
        ChunkSection section = section(0);
        final DataPalette palette = section.palette(PaletteType.BLOCKS);
        palette.setIdAt(ChunkSection.index(3,4,5), 30000);
        palette.setIdAt(ChunkSection.index(4,4,5), 30001);
        ChunkSection[] sections = new ChunkSection[]{section, section(0), null};
        Chunk chunk = chunk(-2,3,sections);
        cache.set(-29,-28,53,123); // A full replacement must discard this absent section.
        Workers workers = new Workers();
        try {
            cache.enqueueChunk(chunk,-4);
            cache.enqueueBlock(-28,-60,53,30002);
            require(cache.get(-29,-60,53)==-1,"Enqueue does not publish while workers are blocked");
            // ViaBackwards replaces both palette entries and whole section arrays in place.
            palette.replaceIds(id -> id == 0 ? 1 : id - 29000);
            sections[0] = section(700);
            chunk.setSections(new ChunkSection[]{section(701)});
        } finally { workers.close(); }
        idle(cache);
        require(cache.get(-29,-60,53)==30000,"Chunk retains 26.3 state before downstream palette remapping");
        require(cache.get(-28,-60,53)==30002,"Later block update wins over its earlier queued chunk");
        require(cache.get(-30,-60,53)==0,"Palette-index zero retains actual source air");
        require(cache.get(-29,-44,53)==0,"Single-value air section is captured independently");
        require(cache.get(-29,-28,53)==-1,"Full replacement removes an absent stale section");
    }

    private static void sectionMutation() throws Exception {
        ViaModernWorldProtocol.Storage cache = new ViaModernWorldProtocol.Storage();
        BlockChangeRecord first = new BlockChangeRecord1_16_2(1,2,3,31000);
        BlockChangeRecord second = new BlockChangeRecord1_16_2(2,3,4,31001);
        BlockChangeRecord[] records = new BlockChangeRecord[]{first,second};
        Workers workers = new Workers();
        try {
            cache.enqueueSection(-2,-4,3,records);
            first.setBlockId(111);
            second.setBlockId(112);
            records[0] = new BlockChangeRecord1_16_2(4,5,6,113);
        } finally { workers.close(); }
        idle(cache);
        require(cache.get(-31,-62,51)==31000,"Section retains original first record state and coordinates");
        require(cache.get(-30,-61,52)==31001,"Section retains original second mutable record state");
        require(cache.get(-28,-59,54)==-1,"Replacing caller record array cannot invent source cells");
    }

    private static void orderAndEpoch() throws Exception {
        ViaModernWorldProtocol.Storage cache = new ViaModernWorldProtocol.Storage();
        Workers workers = new Workers();
        try {
            cache.enqueueChunk(chunk(0,0,new ChunkSection[]{section(32000)}),4);
            cache.enqueueSection(0,4,0,new BlockChangeRecord[]{new BlockChangeRecord1_16_2(0,0,0,32001)});
            cache.enqueueBlock(0,64,0,32002);
            cache.clear();
            cache.enqueueChunk(chunk(1,0,new ChunkSection[]{section(33000)}),4);
            cache.enqueueSection(1,4,0,new BlockChangeRecord[]{new BlockChangeRecord1_16_2(0,0,0,33001)});
            cache.enqueueBlock(16,64,0,33002);
            cache.enqueueChunk(chunk(2,0,new ChunkSection[]{section(34000)}),4);
            cache.enqueueUnload(2,0);
            cache.enqueueChunk(chunk(3,0,new ChunkSection[]{section(35000)}),4);
            cache.enqueueUnload(3,0);
            cache.enqueueChunk(chunk(3,0,new ChunkSection[]{section(35001)}),4);
        } finally { workers.close(); }
        idle(cache);
        require(cache.get(0,64,0)==-1,"Clear rejects every queued operation from the prior epoch");
        require(cache.get(16,64,0)==33002,"Chunk -> section -> block order preserves the latest scalar state");
        require(cache.get(17,64,0)==33000,"Latest scalar update preserves the rest of its captured chunk");
        require(cache.get(32,64,0)==-1,"Unload follows the queued chunk rather than racing before it");
        require(cache.get(48,64,0)==35001,"Reload following unload wins in original packet order");
    }

    private static void staleOperations() throws Exception {
        ViaModernWorldProtocol.Storage cache = new ViaModernWorldProtocol.Storage();
        long epoch=cache.epoch;
        Object[] operations = new Object[]{
            operation("ChunkOperation",new Class<?>[]{long.class,Chunk.class,int.class},new Object[]{epoch,chunk(0,0,new ChunkSection[]{section(111)}),4}),
            operation("BlockOperation",new Class<?>[]{long.class,int.class,int.class,int.class,int.class},new Object[]{epoch,0,64,0,112}),
            operation("SectionOperation",new Class<?>[]{long.class,int.class,int.class,int.class,BlockChangeRecord[].class},new Object[]{epoch,0,4,0,new BlockChangeRecord[]{new BlockChangeRecord1_16_2(0,0,0,113)}}),
            operation("UnloadOperation",new Class<?>[]{long.class,int.class,int.class},new Object[]{epoch,0,0})
        };
        cache.clear();cache.set(0,64,0,36000);
        for(Object operation:operations){
            Method apply=operation.getClass().getDeclaredMethod("apply",ViaModernWorldProtocol.Storage.class);
            apply.setAccessible(true);apply.invoke(operation,cache);
            require(cache.get(0,64,0)==36000,"Already-dequeued "+operation.getClass().getSimpleName()+" respects reset epoch");
        }
    }
    private static Object operation(String name,Class<?>[] types,Object[] arguments) throws Exception {
        Class<?> type=Class.forName("xyz.daikirai.via.modern.ViaModernWorldProtocol$"+name);
        Constructor<?> constructor=type.getDeclaredConstructor(types);constructor.setAccessible(true);
        return constructor.newInstance(arguments);
    }

    private static ChunkSection section(int id) {
        ChunkSection result = new ChunkSectionImpl();
        DataPalette palette = new DataPaletteImpl(4096,1);
        palette.addId(id);result.addPalette(PaletteType.BLOCKS,palette);
        return result;
    }
    private static Chunk chunk(int x,int z,ChunkSection[] sections) {
        return new Chunk1_21_5(x,z,sections,new Heightmap[0],Collections.emptyList());
    }
    static void idle(ViaModernWorldProtocol.Storage cache) throws Exception {
        Field scheduled = ViaModernWorldProtocol.Storage.class.getDeclaredField("drainScheduled");
        Field pending = ViaModernWorldProtocol.Storage.class.getDeclaredField("pending");
        scheduled.setAccessible(true);pending.setAccessible(true);
        long deadline = System.nanoTime()+TimeUnit.SECONDS.toNanos(10);
        while (((AtomicBoolean)scheduled.get(cache)).get()
                || !((java.util.Queue<?>)pending.get(cache)).isEmpty()) {
            if (System.nanoTime()>deadline) throw new AssertionError("Production worker failed to drain");
            Thread.sleep(1);
        }
    }
    private static final class Workers {
        private final CountDownLatch release = new CountDownLatch(1);
        Workers() throws Exception {
            Field field = ViaModernWorldProtocol.Storage.class.getDeclaredField("CHUNK_WORKERS");
            field.setAccessible(true);
            ThreadPoolExecutor pool = (ThreadPoolExecutor)field.get(null);
            final CountDownLatch started = new CountDownLatch(pool.getMaximumPoolSize());
            for (int i=0;i<pool.getMaximumPoolSize();i++) pool.execute(new Runnable() {
                public void run() {
                    started.countDown();
                    try { release.await(); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
                }
            });
            if (!started.await(10,TimeUnit.SECONDS)) {release.countDown();throw new AssertionError("Cannot delay production workers");}
        }
        void close() { release.countDown(); }
    }
    private interface Check { void check() throws Exception; }
    private static void run(String label,Check check) {
        try { check.check();System.out.println("PASS "+label); }
        catch (Throwable failure) { failures.add(label+": "+failure);System.out.println("FAIL "+label+": "+failure); }
    }
    private static void require(boolean value,String message) {
        assertions++;if(!value)throw new AssertionError(message);
    }
}
