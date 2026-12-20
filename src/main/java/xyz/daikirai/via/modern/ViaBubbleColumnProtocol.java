package xyz.daikirai.via.modern;

import com.viaversion.viabackwards.protocol.v1_13to1_12_2.Protocol1_13To1_12_2;
import com.viaversion.viaversion.api.Via;
import com.viaversion.viaversion.api.connection.StorableObject;
import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.data.MappingDataLoader;
import com.viaversion.viaversion.api.minecraft.BlockChangeRecord;
import com.viaversion.viaversion.api.minecraft.BlockPosition;
import com.viaversion.viaversion.api.minecraft.ChunkPosition;
import com.viaversion.viaversion.api.minecraft.ClientWorld;
import com.viaversion.viaversion.api.minecraft.chunks.Chunk;
import com.viaversion.viaversion.api.minecraft.chunks.ChunkSection;
import com.viaversion.viaversion.api.minecraft.chunks.DataPalette;
import com.viaversion.viaversion.api.minecraft.chunks.PaletteType;
import com.viaversion.viaversion.api.protocol.AbstractProtocol;
import com.viaversion.viaversion.api.protocol.packet.State;
import com.viaversion.viaversion.api.protocol.packet.mapping.PacketMapping;
import com.viaversion.viaversion.api.protocol.packet.mapping.PacketMappings;
import com.viaversion.viaversion.api.protocol.remapper.PacketHandler;
import com.viaversion.viaversion.api.protocol.version.ProtocolVersion;
import com.viaversion.viaversion.api.type.Types;
import com.viaversion.viaversion.api.type.types.chunk.ChunkType1_13;
import com.viaversion.viaversion.protocols.v1_12_2to1_13.data.BlockStates1_13;
import com.viaversion.viaversion.protocols.v1_12_2to1_13.packet.ClientboundPackets1_13;
import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.Map;
import java.util.Map.Entry;
import net.minecraft.util.BlockPos;

public final class ViaBubbleColumnProtocol {
   private static boolean installed;
   private static byte[] kinds = new byte[0];

   private ViaBubbleColumnProtocol() {
   }

   static void install() throws ReflectiveOperationException {
      if (!installed) {
         Map<Integer, Byte> classified = new HashMap<>();
         BlockStates1_13.forEach(MappingDataLoader.INSTANCE.loadNBT("blockstates-1.13.nbt"), (name, id) -> {
            Byte var10000 = classified.put(id, classify(name));
         });
         int max = 0;

         for (Integer id : classified.keySet()) {
            max = Math.max(max, id);
         }

         byte[] table = new byte[max + 1];

         for (Entry<Integer, Byte> e : classified.entrySet()) {
            table[e.getKey()] = e.getValue();
         }

         kinds = table;
         Protocol1_13To1_12_2 protocol = Via.getManager().getProtocolManager().getProtocol(Protocol1_13To1_12_2.class);
         if (protocol == null) {
            throw new IllegalStateException("Missing common bubble-column protocol layer");
         }

         Field field = AbstractProtocol.class.getDeclaredField("clientboundMappings");
         field.setAccessible(true);
         PacketMappings mappings = (PacketMappings)field.get(protocol);
         observe(mappings, ClientboundPackets1_13.BLOCK_UPDATE, wrapper -> {
            BlockPosition pos = wrapper.passthrough(Types.BLOCK_POSITION1_8);
            storage(wrapper.user()).set(pos.x(), pos.y(), pos.z(), kind(wrapper.passthrough(Types.VAR_INT)));
         });
         observe(mappings, ClientboundPackets1_13.CHUNK_BLOCKS_UPDATE, wrapper -> {
            int x = wrapper.passthrough(Types.INT);
            int z = wrapper.passthrough(Types.INT);

            for (BlockChangeRecord change : wrapper.passthrough(Types.BLOCK_CHANGE_ARRAY)) {
               storage(wrapper.user()).set((x << 4) + change.getSectionX(), change.getY(), (z << 4) + change.getSectionZ(), kind(change.getBlockId()));
            }
         });
         observe(mappings, ClientboundPackets1_13.LEVEL_CHUNK, wrapper -> {
            ChunkType1_13 type = ChunkType1_13.forEnvironment(wrapper.user().<ClientWorld>getClientWorld(Protocol1_13To1_12_2.class).getEnvironment());
            storage(wrapper.user()).chunk(wrapper.passthrough(type));
         });
         observe(
            mappings,
            ClientboundPackets1_13.FORGET_LEVEL_CHUNK,
            wrapper -> storage(wrapper.user()).unload(wrapper.passthrough(Types.INT), wrapper.passthrough(Types.INT))
         );
         observe(mappings, ClientboundPackets1_13.LOGIN, wrapper -> storage(wrapper.user()).clear());
         observe(mappings, ClientboundPackets1_13.RESPAWN, wrapper -> storage(wrapper.user()).clear());
         installed = true;
      }
   }

   private static void observe(PacketMappings mappings, ClientboundPackets1_13 packet, PacketHandler observer) {
      PacketMapping mapping = mappings.mappedPacket(State.PLAY, packet.getId());
      if (mapping == null) {
         throw new IllegalStateException("Missing bubble-column mapping " + packet);
      }

      PacketHandler original = mapping.handler();
      mapping.setHandler(wrapper -> {
         if (active(wrapper.user()) && !ViaNativePlayerState.usesModernTerrainPhysics(wrapper.user())) {
            observer.handle(wrapper);
            wrapper.resetReader();
         }

         if (original != null) {
            original.handle(wrapper);
         }
      });
   }

   static boolean active(UserConnection user) {
      return user != null && user.isClientSide() && user.shouldTransformPacket()
         ? ProtocolVersion.v1_8.equals(user.getProtocolInfo().protocolVersion())
            && user.getProtocolInfo().serverProtocolVersion() != null
            && user.getProtocolInfo().serverProtocolVersion().newerThanOrEqualTo(ProtocolVersion.v1_13)
            && user.getProtocolInfo().getClientState() == State.PLAY
            && user.getProtocolInfo().getServerState() == State.PLAY
         : false;
   }

   static boolean effectsAfterTravel(UserConnection user) {
      return user != null
         && user.getProtocolInfo().serverProtocolVersion() != null
         && user.getProtocolInfo().serverProtocolVersion().newerThanOrEqualTo(ProtocolVersion.v1_21_2);
   }

   static double inset(UserConnection user) {
      ProtocolVersion version = user == null ? null : user.getProtocolInfo().serverProtocolVersion();
      if (version != null && version.newerThanOrEqualTo(ProtocolVersion.v1_21_2)) {
         return 1.0E-5F;
      } else {
         return version != null && version.newerThanOrEqualTo(ProtocolVersion.v1_19_3) ? 1.0E-7 : 0.001;
      }
   }

   static boolean openSurfacePredicate(UserConnection user) {
      return user != null
         && user.getProtocolInfo().serverProtocolVersion() != null
         && user.getProtocolInfo().serverProtocolVersion().newerThanOrEqualTo(ProtocolVersion.v1_21_5);
   }

   static byte classify(String state) {
      String name = state.indexOf(91) < 0 ? state : state.substring(0, state.indexOf(91));
      if (name.startsWith("minecraft:")) {
         name = name.substring(10);
      }

      if (name.equals("bubble_column")) {
         return (byte)(state.contains("drag=true") ? 3 : 2);
      } else {
         return !state.contains("waterlogged=true")
               && !name.equals("water")
               && !name.equals("lava")
               && !name.equals("kelp")
               && !name.equals("kelp_plant")
               && !name.equals("seagrass")
               && !name.equals("tall_seagrass")
            ? (byte)(!name.equals("air") && !name.equals("cave_air") && !name.equals("void_air") ? 4 : 0)
            : 1;
      }
   }

   static byte kind(int source) {
      byte[] table = kinds;
      return source >= 0 && source < table.length ? table[source] : 0;
   }

   static ViaBubbleColumnProtocol.Storage storage(UserConnection user) {
      synchronized (user) {
         ViaBubbleColumnProtocol.Storage s = user.get(ViaBubbleColumnProtocol.Storage.class);
         if (s == null) {
            s = new ViaBubbleColumnProtocol.Storage();
            user.put(s);
         }

         return s;
      }
   }

   static int at(BlockPos pos) {
      ViaSession session = ViaClient.currentSession();
      ViaBubbleColumnProtocol.Storage s = session == null ? null : session.user.get(ViaBubbleColumnProtocol.Storage.class);
      return s == null ? 0 : s.get(pos.func_177958_n(), pos.func_177956_o(), pos.func_177952_p());
   }

   static final class Storage implements StorableObject {
      private final Map<Long, byte[][]> chunks = new HashMap<>();

      synchronized void clear() {
         this.chunks.clear();
      }

      synchronized void unload(int x, int z) {
         this.chunks.remove(ChunkPosition.chunkKey(x, z));
      }

      synchronized int get(int x, int y, int z) {
         byte[][] chunk = this.chunks.get(ChunkPosition.chunkKey(x >> 4, z >> 4));
         return y >= 0 && y < 256 && chunk != null && chunk[y >> 4] != null ? chunk[y >> 4][ChunkSection.index(x & 15, y & 15, z & 15)] : 0;
      }

      synchronized void set(int x, int y, int z, byte kind) {
         if (y >= 0 && y < 256) {
            long key = ChunkPosition.chunkKey(x >> 4, z >> 4);
            byte[][] chunk = this.chunks.get(key);
            if (chunk == null) {
               if (kind == 0) {
                  return;
               }

               chunk = new byte[16][];
               this.chunks.put(key, chunk);
            }

            if (chunk[y >> 4] == null) {
               if (kind == 0) {
                  return;
               }

               chunk[y >> 4] = new byte[4096];
            }

            chunk[y >> 4][ChunkSection.index(x & 15, y & 15, z & 15)] = kind;
         }
      }

      synchronized void chunk(Chunk incoming) {
         long key = ChunkPosition.chunkKey(incoming.getX(), incoming.getZ());
         byte[][] chunk = incoming.isFullChunk() ? new byte[16][] : this.chunks.get(key);
         if (chunk == null) {
            chunk = new byte[16][];
         }

         ChunkSection[] sections = incoming.getSections();

         for (int y = 0; y < sections.length && y < 16; y++) {
            if (sections[y] != null) {
               DataPalette palette = sections[y].palette(PaletteType.BLOCKS);
               byte[] section = null;

               for (int i = 0; i < 4096; i++) {
                  byte value = ViaBubbleColumnProtocol.kind(palette.idAt(i));
                  if (value != 0) {
                     if (section == null) {
                        section = new byte[4096];
                     }

                     section[i] = value;
                  }
               }

               chunk[y] = section;
            }
         }

         this.chunks.put(key, chunk);
      }
   }
}
