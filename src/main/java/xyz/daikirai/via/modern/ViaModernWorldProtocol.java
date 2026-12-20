package xyz.daikirai.via.modern;

import com.viaversion.viabackwards.protocol.v26_3to26_2.Protocol26_3To26_2;
import com.viaversion.viaversion.api.Via;
import com.viaversion.viaversion.api.connection.StorableObject;
import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.data.entity.EntityTracker;
import com.viaversion.viaversion.api.minecraft.BlockChangeRecord;
import com.viaversion.viaversion.api.minecraft.BlockChangeRecord1_16_2;
import com.viaversion.viaversion.api.minecraft.BlockPosition;
import com.viaversion.viaversion.api.minecraft.ChunkPosition;
import com.viaversion.viaversion.api.minecraft.chunks.Chunk;
import com.viaversion.viaversion.api.minecraft.chunks.ChunkSection;
import com.viaversion.viaversion.api.minecraft.chunks.DataPalette;
import com.viaversion.viaversion.api.minecraft.chunks.PaletteType;
import com.viaversion.viaversion.api.protocol.AbstractProtocol;
import com.viaversion.viaversion.api.protocol.packet.State;
import com.viaversion.viaversion.api.protocol.packet.mapping.PacketMapping;
import com.viaversion.viaversion.api.protocol.packet.mapping.PacketMappings;
import com.viaversion.viaversion.api.protocol.remapper.PacketHandler;
import com.viaversion.viaversion.api.type.Type;
import com.viaversion.viaversion.api.type.Types;
import com.viaversion.viaversion.api.type.types.chunk.ChunkType26_1;
import com.viaversion.viaversion.protocols.v26_2to26_3.packet.ClientboundPackets26_3;
import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.atomic.AtomicBoolean;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.util.BlockPos;
import net.minecraft.world.World;

public final class ViaModernWorldProtocol {
   private static final int MAX_RENDER_RANGES_PER_TICK = 64;
   private static boolean installed;
   private static final ThreadLocal<ViaModernWorldProtocol.Snapshot> RENDER_SOURCE = new ThreadLocal<>();

   private ViaModernWorldProtocol() {
   }

   static void install() throws ReflectiveOperationException {
      if (!installed) {
         Protocol26_3To26_2 protocol = Via.getManager().getProtocolManager().getProtocol(Protocol26_3To26_2.class);
         Field field = AbstractProtocol.class.getDeclaredField("clientboundMappings");
         field.setAccessible(true);
         PacketMappings mappings = (PacketMappings)field.get(protocol);
         observe(mappings, ClientboundPackets26_3.LEVEL_CHUNK_WITH_LIGHT, wrapper -> {
            EntityTracker tracker = wrapper.user().getEntityTracker(Protocol26_3To26_2.class);
            int sections = tracker.currentWorldSectionHeight();
            if (sections > 0) {
               Type<Chunk> type = new ChunkType26_1(sections, bits(protocol.getMappingData().getBlockStateMappings().size()), bits(tracker.biomesSent()));
               Chunk chunk = wrapper.passthrough(type);
               storage(wrapper.user()).enqueueChunk(chunk, tracker.currentMinY() >> 4);
            }
         });
         observe(mappings, ClientboundPackets26_3.BLOCK_UPDATE, wrapper -> {
            BlockPosition pos = wrapper.passthrough(Types.BLOCK_POSITION1_14);
            storage(wrapper.user()).enqueueBlock(pos.x(), pos.y(), pos.z(), wrapper.passthrough(Types.VAR_INT));
         });
         observe(mappings, ClientboundPackets26_3.SECTION_BLOCKS_UPDATE, wrapper -> {
            long section = wrapper.passthrough(Types.LONG);
            int x = (int)(section >> 42);
            int y = (int)(section << 44 >> 44);
            int z = (int)(section << 22 >> 42);
            storage(wrapper.user()).enqueueSection(x, y, z, wrapper.passthrough(Types.VAR_LONG_BLOCK_CHANGE_ARRAY));
         });
         observe(mappings, ClientboundPackets26_3.FORGET_LEVEL_CHUNK, wrapper -> {
            ChunkPosition pos = wrapper.passthrough(Types.CHUNK_POSITION);
            storage(wrapper.user()).enqueueUnload(pos.chunkX(), pos.chunkZ());
         });
         observe(mappings, ClientboundPackets26_3.LOGIN, wrapper -> storage(wrapper.user()).clear());
         observe(mappings, ClientboundPackets26_3.RESPAWN, wrapper -> storage(wrapper.user()).clear());
         installed = true;
      }
   }

   private static int bits(int count) {
      return 32 - Integer.numberOfLeadingZeros(Math.max(1, count - 1));
   }

   private static void invalidate(ViaModernWorldProtocol.Storage source, int x1, int y1, int z1, int x2, int y2, int z2) {
      synchronized (source) {
         source.renderUpdates.add(x1, y1, z1, x2, y2, z2);
      }
   }

   static void flushRenderUpdates() {
      Minecraft mc = Minecraft.func_71410_x();
      if (mc != null && mc.field_71441_e != null) {
         ViaSession session = ViaClient.currentSession();
         if (session != null) {
            ViaModernWorldProtocol.Storage source = session.user.get(ViaModernWorldProtocol.Storage.class);
            if (source != null) {
               long epoch;
               List<int[]> ranges;
               synchronized (source) {
                  epoch = source.epoch;
                  ranges = source.renderUpdates.drain(64);
               }

               for (int[] range : ranges) {
                  if (source.epoch != epoch) {
                     return;
                  }

                  mc.field_71441_e.func_147458_c(range[0], range[1], range[2], range[3], range[4], range[5]);
               }
            }
         }
      }
   }

   private static ViaModernWorldProtocol.ChunkData decodeChunk(ViaModernWorldProtocol.PaletteSnapshot[] sections, int minSection) {
      ViaModernWorldProtocol.ChunkData data = new ViaModernWorldProtocol.ChunkData();

      for (int y = 0; y < sections.length; y++) {
         if (sections[y] != null) {
            data.sections.put(y + minSection, sections[y].decode());
         }
      }

      return data;
   }

   private static void observe(PacketMappings mappings, ClientboundPackets26_3 type, PacketHandler observer) {
      PacketMapping mapping = mappings.mappedPacket(State.PLAY, type.getId());
      if (mapping == null) {
         throw new IllegalStateException("Missing world mapping " + type);
      }

      PacketHandler original = mapping.handler();
      mapping.setHandler(wrapper -> {
         if (ViaNativePlayerState.usesModernCollisionShapes(wrapper.user())) {
            observer.handle(wrapper);
            wrapper.resetReader();
         }

         if (original != null) {
            original.handle(wrapper);
         }
      });
   }

   static ViaModernWorldProtocol.Storage storage(UserConnection user) {
      synchronized (user) {
         ViaModernWorldProtocol.Storage s = user.get(ViaModernWorldProtocol.Storage.class);
         if (s == null) {
            s = new ViaModernWorldProtocol.Storage();
            user.put(s);
         }

         return s;
      }
   }

   public static int state(BlockPos pos) {
      if (pos == null) {
         return -1;
      }

      ViaModernWorldProtocol.Snapshot snapshot = RENDER_SOURCE.get();
      if (snapshot != null) {
         return snapshot.get(pos);
      }

      if (!ViaOffhandBridge.active()) {
         return -1;
      }

      ViaSession session = ViaClient.currentSession();
      ViaModernWorldProtocol.Storage s = session == null ? null : session.user.get(ViaModernWorldProtocol.Storage.class);
      return s == null ? -1 : s.get(pos.func_177958_n(), pos.func_177956_o(), pos.func_177952_p());
   }

   public static boolean isRespawnAnchorState(int state) {
      return state >= 25178 && state <= 25182;
   }

   public static boolean shouldSuppressGlowstonePlacement(ItemStack stack, int sourceState) {
      return isRespawnAnchorState(sourceState)
         && stack != null
         && stack.field_77994_a > 0
         && stack.func_77973_b() instanceof ItemBlock
         && ((ItemBlock)stack.func_77973_b()).func_179223_d() == Blocks.field_150426_aN
         && !ViaModernItemUsePhysics.hasTranslatedIdentity(stack);
   }

   public static boolean hasRenderableSection(BlockPos pos) {
      if (pos == null) {
         return false;
      }

      ViaModernWorldProtocol.Snapshot snapshot = RENDER_SOURCE.get();
      if (snapshot != null) {
         return snapshot.hasRenderableSection(pos);
      }

      if (!ViaOffhandBridge.active()) {
         return false;
      }

      ViaSession session = ViaClient.currentSession();
      ViaModernWorldProtocol.Storage storage = session == null ? null : session.user.get(ViaModernWorldProtocol.Storage.class);
      if (storage == null) {
         return false;
      }

      ViaModernWorldProtocol.ChunkData chunk = storage.chunks.get(ChunkPosition.chunkKey(pos.func_177958_n() >> 4, pos.func_177952_p() >> 4));
      if (chunk == null) {
         return false;
      }

      short[] section = chunk.sections.get(pos.func_177956_o() >> 4);
      if (section == null) {
         return false;
      }

      for (short state : section) {
         if (ViaModernBlockVisuals.hasModel(state & 65535)) {
            return true;
         }
      }

      return false;
   }

   public static void beginRender(BlockPos origin) {
      RENDER_SOURCE.remove();
      if (origin != null && ViaOffhandBridge.active()) {
         ViaSession session = ViaClient.currentSession();
         ViaModernWorldProtocol.Storage source = session == null ? null : session.user.get(ViaModernWorldProtocol.Storage.class);
         if (source != null) {
            RENDER_SOURCE.set(source.snapshot(origin));
         }
      }
   }

   public static void endRender() {
      RENDER_SOURCE.remove();
   }

   public static ViaModernWorldProtocol.Prediction beginPrediction(World world, BlockPos origin) {
      return beginPrediction(world, origin, null);
   }

   public static ViaModernWorldProtocol.Prediction beginPrediction(World world, BlockPos origin, ItemStack placedItem) {
      if (world != null && origin != null && world.field_72995_K && ViaOffhandBridge.active()) {
         ViaSession session = ViaClient.currentSession();
         ViaModernWorldProtocol.Storage source = session == null ? null : session.user.get(ViaModernWorldProtocol.Storage.class);
         return source == null ? null : new ViaModernWorldProtocol.Prediction(world, origin, source, placedItem);
      } else {
         return null;
      }
   }

   public static void endPrediction(ViaModernWorldProtocol.Prediction prediction) {
      if (prediction != null) {
         Minecraft mc = Minecraft.func_71410_x();
         ViaSession session = ViaClient.currentSession();
         if (mc != null
            && mc.field_71441_e == prediction.world
            && session != null
            && session.user.get(ViaModernWorldProtocol.Storage.class) == prediction.source
            && prediction.source.epoch == prediction.epoch) {
            prediction.apply();
         }
      }
   }

   private static final class BlockOperation extends ViaModernWorldProtocol.PendingOperation {
      private final int x;
      private final int y;
      private final int z;
      private final int state;

      BlockOperation(long epoch, int x, int y, int z, int state) {
         super(epoch);
         this.x = x;
         this.y = y;
         this.z = z;
         this.state = state;
      }

      @Override
      void apply(ViaModernWorldProtocol.Storage storage) {
         synchronized (storage) {
            if (storage.current(this.operationEpoch)) {
               storage.set(this.x, this.y, this.z, this.state);
               ViaModernWorldProtocol.invalidate(storage, this.x - 1, this.y - 1, this.z - 1, this.x + 1, this.y + 1, this.z + 1);
            }
         }
      }
   }

   static final class ChunkData {
      final ConcurrentHashMap<Integer, short[]> sections = new ConcurrentHashMap<>();
   }

   private static final class ChunkOperation extends ViaModernWorldProtocol.PendingOperation {
      private final int x;
      private final int z;
      private final int minSection;
      private final ViaModernWorldProtocol.PaletteSnapshot[] sections;

      ChunkOperation(long epoch, Chunk chunk, int minSection) {
         super(epoch);
         this.x = chunk.getX();
         this.z = chunk.getZ();
         this.minSection = minSection;
         ChunkSection[] incoming = chunk.getSections();
         this.sections = new ViaModernWorldProtocol.PaletteSnapshot[incoming.length];

         for (int y = 0; y < incoming.length; y++) {
            if (incoming[y] != null) {
               this.sections[y] = new ViaModernWorldProtocol.PaletteSnapshot(incoming[y].palette(PaletteType.BLOCKS));
            }
         }
      }

      @Override
      void apply(ViaModernWorldProtocol.Storage storage) {
         if (storage.current(this.operationEpoch)) {
            ViaModernWorldProtocol.ChunkData data = ViaModernWorldProtocol.decodeChunk(this.sections, this.minSection);
            storage.replace(this.operationEpoch, this.x, this.z, data);
         }
      }
   }

   private static final class PaletteSnapshot {
      private final short[] ids;
      private final short[] indexes;

      PaletteSnapshot(DataPalette source) {
         this.ids = new short[source.size()];

         for (int i = 0; i < this.ids.length; i++) {
            this.ids[i] = (short)source.idByIndex(i);
         }

         this.indexes = this.ids.length == 1 ? null : new short[4096];
         if (this.indexes != null) {
            for (int i = 0; i < this.indexes.length; i++) {
               this.indexes[i] = (short)source.paletteIndexAt(i);
            }
         }
      }

      short[] decode() {
         short[] states = new short[4096];
         if (this.indexes == null) {
            Arrays.fill(states, this.ids[0]);
         } else {
            for (int i = 0; i < states.length; i++) {
               states[i] = this.ids[this.indexes[i] & 65535];
            }
         }

         return states;
      }
   }

   private abstract static class PendingOperation {
      final long operationEpoch;

      PendingOperation(long operationEpoch) {
         this.operationEpoch = operationEpoch;
      }

      abstract void apply(ViaModernWorldProtocol.Storage var1);
   }

   public static final class Prediction {
      final World world;
      final ViaModernWorldProtocol.Storage source;
      final long epoch;
      final ViaModernWorldProtocol.Snapshot sourceSnapshot;
      final int placedSource;
      final Block placedProxy;
      final BlockPos[] positions = new BlockPos[36];
      final IBlockState[] nativeStates = new IBlockState[36];

      Prediction(World world, BlockPos origin, ViaModernWorldProtocol.Storage source) {
         this(world, origin, source, null);
      }

      Prediction(World world, BlockPos origin, ViaModernWorldProtocol.Storage source, ItemStack placedItem) {
         this.world = world;
         this.source = source;
         this.sourceSnapshot = source.snapshot(origin);
         this.epoch = this.sourceSnapshot.epoch;
         int i = 0;
         this.placedSource = ViaModernItemModels.placementState(placedItem);
         this.placedProxy = this.placedSource < 0 ? null : ((ItemBlock)placedItem.func_77973_b()).func_179223_d();

         for (int x = -1; x <= 1; x++) {
            for (int y = -1; y <= 2; y++) {
               for (int z = -1; z <= 1; z++) {
                  BlockPos pos = origin.func_177982_a(x, y, z);
                  this.positions[i] = pos;
                  this.nativeStates[i++] = world.func_180495_p(pos);
               }
            }
         }
      }

      void apply() {
         BlockPos[] changed = new BlockPos[this.positions.length];
         int[] states = new int[this.positions.length];
         Arrays.fill(states, -1);

         for (int i = 0; i < this.positions.length; i++) {
            IBlockState after = this.world.func_180495_p(this.positions[i]);
            if (this.nativeStates[i] != after) {
               changed[i] = this.positions[i];
               if (after.func_177230_c() == Blocks.field_150350_a) {
                  states[i] = 0;
               } else if (this.placedSource >= 0 && after.func_177230_c() == this.placedProxy) {
                  states[i] = this.placedSource;
               }
            }
         }

         boolean[] predicted = this.source.predict(this.sourceSnapshot, changed, states);

         for (int i = 0; i < this.positions.length; i++) {
            if (predicted[i]) {
               this.world.func_175704_b(this.positions[i].func_177982_a(-1, -1, -1), this.positions[i].func_177982_a(1, 1, 1));
            }
         }
      }
   }

   private static final class SectionOperation extends ViaModernWorldProtocol.PendingOperation {
      private final int x;
      private final int y;
      private final int z;
      private final BlockChangeRecord[] updates;

      SectionOperation(long epoch, int x, int y, int z, BlockChangeRecord[] updates) {
         super(epoch);
         this.x = x;
         this.y = y;
         this.z = z;
         this.updates = new BlockChangeRecord[updates.length];

         for (int i = 0; i < updates.length; i++) {
            BlockChangeRecord update = updates[i];
            this.updates[i] = new BlockChangeRecord1_16_2(update.getSectionX(), update.getSectionY(), update.getSectionZ(), update.getBlockId());
         }
      }

      @Override
      void apply(ViaModernWorldProtocol.Storage storage) {
         synchronized (storage) {
            if (storage.current(this.operationEpoch)) {
               storage.setSection(this.x, this.y, this.z, this.updates);
               ViaModernWorldProtocol.invalidate(
                  storage, (this.x << 4) - 1, (this.y << 4) - 1, (this.z << 4) - 1, (this.x << 4) + 16, (this.y << 4) + 16, (this.z << 4) + 16
               );
            }
         }
      }
   }

   static final class Snapshot {
      final long epoch;
      final Map<Long, Map<Integer, short[]>> chunks = new HashMap<>();

      Snapshot(long epoch) {
         this.epoch = epoch;
      }

      short[] section(BlockPos pos) {
         Map<Integer, short[]> chunk = this.chunks.get(ChunkPosition.chunkKey(pos.func_177958_n() >> 4, pos.func_177952_p() >> 4));
         return chunk == null ? null : chunk.get(pos.func_177956_o() >> 4);
      }

      int get(BlockPos pos) {
         short[] section = this.section(pos);
         if (section == null) {
            return -1;
         }

         int state = section[ChunkSection.index(pos.func_177958_n() & 15, pos.func_177956_o() & 15, pos.func_177952_p() & 15)] & '\uffff';
         return state == 65535 ? -1 : state;
      }

      boolean hasRenderableSection(BlockPos pos) {
         Map<Integer, short[]> chunk = this.chunks.get(ChunkPosition.chunkKey(pos.func_177958_n() >> 4, pos.func_177952_p() >> 4));
         short[] section = chunk == null ? null : chunk.get(pos.func_177956_o() >> 4);
         if (section == null) {
            return false;
         }

         for (short state : section) {
            if (ViaModernBlockVisuals.hasModel(state & 65535)) {
               return true;
            }
         }

         return false;
      }
   }

   static final class Storage implements StorableObject {
      private static final ExecutorService CHUNK_WORKERS = Executors.newFixedThreadPool(
         Math.max(1, Math.min(2, Runtime.getRuntime().availableProcessors())), new ThreadFactory() {
            private int next;

            @Override
            public synchronized Thread newThread(Runnable runnable) {
               Thread thread = new Thread(runnable, "Boop-26.3-chunk-" + ++this.next);
               thread.setDaemon(true);
               thread.setPriority(4);
               return thread;
            }
         }
      );
      private final ConcurrentLinkedQueue<ViaModernWorldProtocol.PendingOperation> pending = new ConcurrentLinkedQueue<>();
      private final AtomicBoolean drainScheduled = new AtomicBoolean();
      final ConcurrentHashMap<Long, ViaModernWorldProtocol.ChunkData> chunks = new ConcurrentHashMap<>();
      final ViaRenderUpdateQueue renderUpdates = new ViaRenderUpdateQueue();
      volatile long epoch;

      synchronized void clear() {
         this.epoch++;
         this.pending.clear();
         this.chunks.clear();
         this.renderUpdates.clear();
      }

      void enqueueChunk(Chunk chunk, int minSection) {
         if (chunk != null) {
            this.enqueue(new ViaModernWorldProtocol.ChunkOperation(this.epoch, chunk, minSection));
         }
      }

      void enqueueBlock(int x, int y, int z, int state) {
         this.enqueue(new ViaModernWorldProtocol.BlockOperation(this.epoch, x, y, z, state));
      }

      void enqueueSection(int x, int y, int z, BlockChangeRecord[] updates) {
         if (updates != null) {
            this.enqueue(new ViaModernWorldProtocol.SectionOperation(this.epoch, x, y, z, updates));
         }
      }

      void enqueueUnload(int x, int z) {
         this.enqueue(new ViaModernWorldProtocol.UnloadOperation(this.epoch, x, z));
      }

      private void enqueue(ViaModernWorldProtocol.PendingOperation operation) {
         this.pending.offer(operation);
         this.scheduleDrain();
      }

      private void scheduleDrain() {
         if (this.drainScheduled.compareAndSet(false, true)) {
            CHUNK_WORKERS.execute(new Runnable() {
               @Override
               public void run() {
                  Storage.this.drainOneSlice();
               }
            });
         }
      }

      private void drainOneSlice() {
         try {
            ViaModernWorldProtocol.PendingOperation operation = this.pending.poll();
            if (operation != null) {
               operation.apply(this);
               if (!(operation instanceof ViaModernWorldProtocol.ChunkOperation)) {
                  for (int i = 0; i < 63; i++) {
                     operation = this.pending.poll();
                     if (operation == null) {
                        break;
                     }

                     if (operation instanceof ViaModernWorldProtocol.ChunkOperation) {
                        operation.apply(this);
                        break;
                     }

                     operation.apply(this);
                  }
               }
            }
         } finally {
            this.drainScheduled.set(false);
            if (!this.pending.isEmpty()) {
               this.scheduleDrain();
            }
         }
      }

      synchronized void unload(int x, int z) {
         this.chunks.remove(ChunkPosition.chunkKey(x, z));
      }

      synchronized void replace(int x, int z, ViaModernWorldProtocol.ChunkData data) {
         this.chunks.put(ChunkPosition.chunkKey(x, z), data);
      }

      synchronized boolean current(long operationEpoch) {
         return this.epoch == operationEpoch;
      }

      synchronized void replace(long operationEpoch, int x, int z, ViaModernWorldProtocol.ChunkData data) {
         if (this.epoch == operationEpoch) {
            this.chunks.put(ChunkPosition.chunkKey(x, z), data);
            ViaModernWorldProtocol.invalidate(this, (x << 4) - 1, 0, (z << 4) - 1, (x << 4) + 16, 255, (z << 4) + 16);
         }
      }

      int get(int x, int y, int z) {
         ViaModernWorldProtocol.ChunkData c = this.chunks.get(ChunkPosition.chunkKey(x >> 4, z >> 4));
         if (c == null) {
            return -1;
         }

         short[] s = c.sections.get(y >> 4);
         if (s == null) {
            return -1;
         }

         int state = s[ChunkSection.index(x & 15, y & 15, z & 15)] & '\uffff';
         return state == 65535 ? -1 : state;
      }

      synchronized ViaModernWorldProtocol.Snapshot snapshot(BlockPos origin) {
         ViaModernWorldProtocol.Snapshot result = new ViaModernWorldProtocol.Snapshot(this.epoch);
         int cx = origin.func_177958_n() >> 4;
         int cz = origin.func_177952_p() >> 4;
         int sy = origin.func_177956_o() >> 4;

         for (int x = cx - 1; x <= cx + 1; x++) {
            for (int z = cz - 1; z <= cz + 1; z++) {
               long key = ChunkPosition.chunkKey(x, z);
               ViaModernWorldProtocol.ChunkData chunk = this.chunks.get(key);
               if (chunk != null) {
                  Map<Integer, short[]> sections = new HashMap<>();

                  for (int y = sy - 1; y <= sy + 1; y++) {
                     short[] section = chunk.sections.get(y);
                     if (section != null) {
                        sections.put(y, section);
                     }
                  }

                  result.chunks.put(key, sections);
               }
            }
         }

         return result;
      }

      synchronized void setSection(int x, int y, int z, BlockChangeRecord[] updates) {
         ViaModernWorldProtocol.ChunkData chunk = this.chunks.computeIfAbsent(ChunkPosition.chunkKey(x, z), key -> new ViaModernWorldProtocol.ChunkData());
         short[] previous = chunk.sections.get(y);
         short[] section = previous == null ? new short[4096] : (short[])previous.clone();
         if (previous == null) {
            Arrays.fill(section, (short)-1);
         }

         for (BlockChangeRecord record : updates) {
            int state = record.getBlockId();
            if (state >= 0 && state < 65535) {
               section[ChunkSection.index(record.getSectionX(), record.getSectionY(), record.getSectionZ())] = (short)state;
            }
         }

         chunk.sections.put(y, section);
      }

      synchronized void set(int x, int y, int z, int state) {
         if (state >= 0 && state < 65535) {
            ViaModernWorldProtocol.ChunkData c = this.chunks
               .computeIfAbsent(ChunkPosition.chunkKey(x >> 4, z >> 4), key -> new ViaModernWorldProtocol.ChunkData());
            short[] section = c.sections.get(y >> 4);
            if (section == null) {
               section = new short[4096];
               Arrays.fill(section, (short)-1);
            } else {
               section = (short[])section.clone();
            }

            section[ChunkSection.index(x & 15, y & 15, z & 15)] = (short)state;
            c.sections.put(y >> 4, section);
         }
      }

      synchronized boolean[] forget(ViaModernWorldProtocol.Snapshot expected, BlockPos[] positions) {
         int[] unknown = new int[positions.length];
         Arrays.fill(unknown, -1);
         return this.predict(expected, positions, unknown);
      }

      synchronized boolean[] predict(ViaModernWorldProtocol.Snapshot expected, BlockPos[] positions, int[] states) {
         if (states.length != positions.length) {
            throw new IllegalArgumentException("Prediction lengths differ");
         }

         boolean[] forgotten = new boolean[positions.length];
         if (this.epoch != expected.epoch) {
            return forgotten;
         }

         Map<short[], short[]> replacements = new IdentityHashMap<>();

         for (int i = 0; i < positions.length; i++) {
            BlockPos pos = positions[i];
            if (pos != null) {
               short[] captured = expected.section(pos);
               if (captured != null) {
                  ViaModernWorldProtocol.ChunkData chunk = this.chunks.get(ChunkPosition.chunkKey(pos.func_177958_n() >> 4, pos.func_177952_p() >> 4));
                  if (chunk != null && chunk.sections.get(pos.func_177956_o() >> 4) == captured) {
                     int index = ChunkSection.index(pos.func_177958_n() & 15, pos.func_177956_o() & 15, pos.func_177952_p() & 15);
                     int predicted = states[i];
                     if (predicted >= -1 && predicted < 65535) {
                        int value = predicted < 0 ? 65535 : predicted;
                        if ((captured[index] & '\uffff') != value) {
                           short[] section = replacements.get(captured);
                           if (section == null) {
                              section = (short[])captured.clone();
                              replacements.put(captured, section);
                           }

                           section[index] = (short)value;
                           forgotten[i] = true;
                        }
                     }
                  }
               }
            }
         }

         for (int i = 0; i < positions.length; i++) {
            if (forgotten[i]) {
               BlockPos pos = positions[i];
               this.chunks.get(ChunkPosition.chunkKey(pos.func_177958_n() >> 4, pos.func_177952_p() >> 4))
                  .sections
                  .put(pos.func_177956_o() >> 4, replacements.get(expected.section(pos)));
            }
         }

         return forgotten;
      }
   }

   private static final class UnloadOperation extends ViaModernWorldProtocol.PendingOperation {
      private final int x;
      private final int z;

      UnloadOperation(long epoch, int x, int z) {
         super(epoch);
         this.x = x;
         this.z = z;
      }

      @Override
      void apply(ViaModernWorldProtocol.Storage storage) {
         synchronized (storage) {
            if (storage.current(this.operationEpoch)) {
               storage.unload(this.x, this.z);
            }
         }
      }
   }
}
