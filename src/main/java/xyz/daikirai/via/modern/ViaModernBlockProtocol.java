package xyz.daikirai.via.modern;

import com.viaversion.viabackwards.protocol.v1_16to1_15_2.Protocol1_16To1_15_2;
import com.viaversion.viarewind.protocol.v1_9to1_8.Protocol1_9To1_8;
import com.viaversion.viaversion.api.Via;
import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.minecraft.BlockChangeRecord;
import com.viaversion.viaversion.api.minecraft.BlockPosition;
import com.viaversion.viaversion.api.minecraft.ClientWorld;
import com.viaversion.viaversion.api.minecraft.chunks.Chunk;
import com.viaversion.viaversion.api.minecraft.chunks.ChunkSection;
import com.viaversion.viaversion.api.minecraft.chunks.DataPalette;
import com.viaversion.viaversion.api.minecraft.chunks.PaletteType;
import com.viaversion.viaversion.api.protocol.AbstractProtocol;
import com.viaversion.viaversion.api.protocol.packet.ClientboundPacketType;
import com.viaversion.viaversion.api.protocol.packet.State;
import com.viaversion.viaversion.api.protocol.packet.mapping.PacketMapping;
import com.viaversion.viaversion.api.protocol.packet.mapping.PacketMappings;
import com.viaversion.viaversion.api.protocol.remapper.PacketHandler;
import com.viaversion.viaversion.api.type.Types;
import com.viaversion.viaversion.api.type.types.chunk.ChunkType1_16;
import com.viaversion.viaversion.api.type.types.chunk.ChunkType1_8;
import com.viaversion.viaversion.protocols.v1_15_2to1_16.packet.ClientboundPackets1_16;
import com.viaversion.viaversion.protocols.v1_8to1_9.packet.ClientboundPackets1_9;
import java.lang.reflect.Field;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public final class ViaModernBlockProtocol {
   static final int SOUL_SOIL_1_16 = 4001;
   private static final ThreadLocal<ViaModernBlockProtocol.Decode> DECODING = new ThreadLocal<>();
   private static boolean installed;

   private ViaModernBlockProtocol() {
   }

   static void install() throws ReflectiveOperationException {
      if (!installed) {
         Protocol1_16To1_15_2 modern = Via.getManager().getProtocolManager().getProtocol(Protocol1_16To1_15_2.class);
         Protocol1_9To1_8 rewind = Via.getManager().getProtocolManager().getProtocol(Protocol1_9To1_8.class);
         if (modern != null && rewind != null) {
            PacketMappings before = mappings(modern);
            PacketMappings after = mappings(rewind);
            ClientboundPacketType[] source = new ClientboundPacketType[]{
               ClientboundPackets1_16.BLOCK_UPDATE, ClientboundPackets1_16.CHUNK_BLOCKS_UPDATE, ClientboundPackets1_16.LEVEL_CHUNK
            };
            ClientboundPacketType[] target = new ClientboundPacketType[]{
               ClientboundPackets1_9.BLOCK_UPDATE, ClientboundPackets1_9.CHUNK_BLOCKS_UPDATE, ClientboundPackets1_9.LEVEL_CHUNK
            };

            for (ClientboundPacketType type : source) {
               require(before, type);
            }

            for (ClientboundPacketType type : target) {
               require(after, type);
            }

            observe(before, source[0], true, wrapper -> {
               BlockPosition pos = wrapper.passthrough(Types.BLOCK_POSITION1_14);
               current(wrapper.user()).captureUpdate(pos, wrapper.passthrough(Types.VAR_INT));
            });
            observe(
               before,
               source[1],
               true,
               wrapper -> {
                  int x = wrapper.passthrough(Types.INT);
                  int z = wrapper.passthrough(Types.INT);

                  for (BlockChangeRecord record : wrapper.passthrough(Types.BLOCK_CHANGE_ARRAY)) {
                     current(wrapper.user())
                        .captureUpdate(new BlockPosition((x << 4) + record.getSectionX(), record.getY(), (z << 4) + record.getSectionZ()), record.getBlockId());
                  }
               }
            );
            observe(
               before,
               source[2],
               true,
               wrapper -> {
                  Chunk chunk = wrapper.passthrough(ChunkType1_16.TYPE);
                  ViaModernBlockProtocol.Decode decode = current(wrapper.user());
                  ChunkSection[] sections = chunk.getSections();

                  for (int y = 0; y < sections.length; y++) {
                     if (sections[y] != null) {
                        DataPalette palette = sections[y].palette(PaletteType.BLOCKS);
                        int sectionY = y;
                        palette.forEachMatchingCoordinate(
                           id -> id == 4001,
                           index -> decode.positions
                              .add(
                                 new BlockPosition(
                                    (chunk.getX() << 4) + ChunkSection.xFromIndex(index),
                                    (sectionY << 4) + ChunkSection.yFromIndex(index),
                                    (chunk.getZ() << 4) + ChunkSection.zFromIndex(index)
                                 )
                              )
                        );
                     }
                  }
               }
            );
            observe(after, target[0], false, wrapper -> {
               ViaModernBlockProtocol.Decode decode = current(wrapper.user());
               if (decode.isSoulUpdate(wrapper.get(Types.BLOCK_POSITION1_8, 0))) {
                  wrapper.set(Types.VAR_INT, 0, decode.nativeState);
               }
            });
            observe(after, target[1], false, wrapper -> {
               ViaModernBlockProtocol.Decode decode = current(wrapper.user());
               int x = wrapper.get(Types.INT, 0);
               int z = wrapper.get(Types.INT, 1);

               for (BlockChangeRecord record : wrapper.get(Types.BLOCK_CHANGE_ARRAY, 0)) {
                  if (decode.isSoulUpdate(new BlockPosition((x << 4) + record.getSectionX(), record.getY(), (z << 4) + record.getSectionZ()))) {
                     record.setBlockId(decode.nativeState);
                  }
               }
            });
            observe(after, target[2], false, wrapper -> {
               ViaModernBlockProtocol.Decode decode = current(wrapper.user());
               ChunkType1_8 typex = ChunkType1_8.forEnvironment(wrapper.user().<ClientWorld>getClientWorld(Protocol1_9To1_8.class).getEnvironment());
               Chunk chunk = wrapper.get(typex, 0);
               ChunkSection[] sections = chunk.getSections();

               for (BlockPosition pos : decode.positions) {
                  int section = pos.y() >> 4;
                  if (pos.x() >> 4 == chunk.getX() && pos.z() >> 4 == chunk.getZ() && section >= 0 && section < sections.length && sections[section] != null) {
                     sections[section].palette(PaletteType.BLOCKS).setIdAt(pos.x() & 15, pos.y() & 15, pos.z() & 15, decode.nativeState);
                  }
               }
            });
            installed = true;
         } else {
            throw new IllegalStateException("Missing soul-soil protocol layers");
         }
      }
   }

   static ViaModernBlockProtocol.Decode beginDecode(UserConnection user) {
      ViaModernBlockProtocol.Decode previous = DECODING.get();
      int nativeState = ViaModernBlocks.soulSoilStateId();
      if (nativeState > 0 && ViaNativePlayerState.usesModernTerrainPhysics(user)) {
         DECODING.set(new ViaModernBlockProtocol.Decode(user, nativeState));
      } else {
         DECODING.remove();
      }

      return previous;
   }

   static void endDecode(ViaModernBlockProtocol.Decode previous) {
      if (previous == null) {
         DECODING.remove();
      } else {
         DECODING.set(previous);
      }
   }

   private static ViaModernBlockProtocol.Decode current(UserConnection user) {
      ViaModernBlockProtocol.Decode decode = DECODING.get();
      return decode != null && decode.user == user ? decode : null;
   }

   private static PacketMappings mappings(AbstractProtocol<?, ?, ?, ?> protocol) throws ReflectiveOperationException {
      Field field = AbstractProtocol.class.getDeclaredField("clientboundMappings");
      field.setAccessible(true);
      return (PacketMappings)field.get(protocol);
   }

   private static PacketMapping require(PacketMappings mappings, ClientboundPacketType type) {
      PacketMapping mapping = mappings.mappedPacket(State.PLAY, type.getId());
      if (mapping == null) {
         throw new IllegalStateException("Missing block mapping for " + type);
      } else {
         return mapping;
      }
   }

   private static void observe(PacketMappings mappings, ClientboundPacketType type, boolean before, PacketHandler observer) {
      PacketMapping mapping = require(mappings, type);
      PacketHandler original = mapping.handler();
      mapping.setHandler(wrapper -> {
         if (before && current(wrapper.user()) != null) {
            observer.handle(wrapper);
            wrapper.resetReader();
         }

         if (original != null) {
            original.handle(wrapper);
         }

         ViaModernBlockProtocol.Decode decode = current(wrapper.user());
         if (!before && decode != null && (!decode.positions.isEmpty() || !decode.updates.isEmpty()) && !wrapper.isCancelled()) {
            observer.handle(wrapper);
         }
      });
   }

   static final class Decode {
      final UserConnection user;
      final int nativeState;
      final Set<BlockPosition> positions = new HashSet<>();
      final Map<BlockPosition, ArrayDeque<Boolean>> updates = new HashMap<>();

      Decode(UserConnection user, int nativeState) {
         this.user = user;
         this.nativeState = nativeState;
      }

      void captureUpdate(BlockPosition position, int state) {
         this.updates.computeIfAbsent(position, ignored -> new ArrayDeque<>()).add(state == 4001);
      }

      boolean isSoulUpdate(BlockPosition position) {
         ArrayDeque<Boolean> queue = this.updates.get(position);
         if (queue != null && !queue.isEmpty()) {
            boolean soul = queue.removeFirst();
            if (queue.isEmpty()) {
               this.updates.remove(position);
            }

            return soul;
         } else {
            return false;
         }
      }
   }
}
