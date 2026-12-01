package xyz.daikirai.via.modern;

import com.viaversion.viabackwards.protocol.v1_13to1_12_2.Protocol1_13To1_12_2;
import com.viaversion.viaversion.api.Via;
import com.viaversion.viaversion.api.connection.StorableObject;
import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.data.MappingDataLoader;
import com.viaversion.viaversion.api.minecraft.BlockChangeRecord;
import com.viaversion.viaversion.api.minecraft.BlockPosition;
import com.viaversion.viaversion.api.minecraft.ChunkPosition;
import com.viaversion.viaversion.api.minecraft.chunks.*;
import com.viaversion.viaversion.api.protocol.AbstractProtocol;
import com.viaversion.viaversion.api.protocol.packet.State;
import com.viaversion.viaversion.api.protocol.packet.mapping.*;
import com.viaversion.viaversion.api.protocol.remapper.PacketHandler;
import com.viaversion.viaversion.api.protocol.version.ProtocolVersion;
import com.viaversion.viaversion.api.type.Types;
import com.viaversion.viaversion.api.type.types.chunk.ChunkType1_13;
import com.viaversion.viaversion.protocols.v1_12_2to1_13.data.BlockStates1_13;
import com.viaversion.viaversion.protocols.v1_12_2to1_13.packet.ClientboundPackets1_13;
import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.util.BlockPos;

/** One shared 1.13 boundary preserves column direction for every newer server, before it becomes water. */
public final class ViaBubbleColumnProtocol {
    private static boolean installed;
    private static byte[] kinds = new byte[0];
    private ViaBubbleColumnProtocol() { }

    static void install() throws ReflectiveOperationException {
        if (installed) return;
        final Map<Integer,Byte> classified = new HashMap<Integer,Byte>();
        BlockStates1_13.forEach(MappingDataLoader.INSTANCE.loadNBT("blockstates-1.13.nbt"), (name,id) -> classified.put(id,classify(name)));
        int max = 0; for (Integer id : classified.keySet()) max = Math.max(max,id);
        byte[] table = new byte[max+1]; for (Map.Entry<Integer,Byte> e : classified.entrySet()) table[e.getKey()] = e.getValue();
        kinds = table;
        Protocol1_13To1_12_2 protocol = Via.getManager().getProtocolManager().getProtocol(Protocol1_13To1_12_2.class);
        if (protocol == null) throw new IllegalStateException("Missing common bubble-column protocol layer");
        Field field = AbstractProtocol.class.getDeclaredField("clientboundMappings"); field.setAccessible(true);
        PacketMappings mappings = (PacketMappings) field.get(protocol);
        observe(mappings,ClientboundPackets1_13.BLOCK_UPDATE,wrapper -> {
            BlockPosition pos = wrapper.passthrough(Types.BLOCK_POSITION1_8);
            storage(wrapper.user()).set(pos.x(),pos.y(),pos.z(),kind(wrapper.passthrough(Types.VAR_INT)));
        });
        observe(mappings,ClientboundPackets1_13.CHUNK_BLOCKS_UPDATE,wrapper -> {
            int x = wrapper.passthrough(Types.INT), z = wrapper.passthrough(Types.INT);
            for (BlockChangeRecord change : wrapper.passthrough(Types.BLOCK_CHANGE_ARRAY))
                storage(wrapper.user()).set((x<<4)+change.getSectionX(),change.getY(),(z<<4)+change.getSectionZ(),kind(change.getBlockId()));
        });
        observe(mappings,ClientboundPackets1_13.LEVEL_CHUNK,wrapper -> {
            ChunkType1_13 type = ChunkType1_13.forEnvironment(wrapper.user().getClientWorld(Protocol1_13To1_12_2.class).getEnvironment());
            storage(wrapper.user()).chunk(wrapper.passthrough(type));
        });
        observe(mappings,ClientboundPackets1_13.FORGET_LEVEL_CHUNK,wrapper -> storage(wrapper.user()).unload(wrapper.passthrough(Types.INT),wrapper.passthrough(Types.INT)));
        observe(mappings,ClientboundPackets1_13.LOGIN,wrapper -> storage(wrapper.user()).clear());
        observe(mappings,ClientboundPackets1_13.RESPAWN,wrapper -> storage(wrapper.user()).clear());
        installed = true;
    }

    private static void observe(PacketMappings mappings,ClientboundPackets1_13 packet,PacketHandler observer) {
        PacketMapping mapping = mappings.mappedPacket(State.PLAY,packet.getId());
        if (mapping == null) throw new IllegalStateException("Missing bubble-column mapping "+packet);
        PacketHandler original = mapping.handler();
        mapping.setHandler(wrapper -> {
            // 26.3 already has a complete, exact source-state cache. Never keep a second physics view.
            if (active(wrapper.user()) && !ViaNativePlayerState.usesModernTerrainPhysics(wrapper.user())) {
                observer.handle(wrapper); wrapper.resetReader();
            }
            if (original != null) original.handle(wrapper);
        });
    }

    static boolean active(UserConnection user) {
        if (user == null || !user.isClientSide() || !user.shouldTransformPacket()) return false;
        return ProtocolVersion.v1_8.equals(user.getProtocolInfo().protocolVersion())
                && user.getProtocolInfo().serverProtocolVersion() != null
                && user.getProtocolInfo().serverProtocolVersion().newerThanOrEqualTo(ProtocolVersion.v1_13)
                && user.getProtocolInfo().getClientState() == State.PLAY && user.getProtocolInfo().getServerState() == State.PLAY;
    }

    /** Official 1.21.1 still checks inside blocks during Entity.move; 1.21.2 moved effects after travel. */
    static boolean effectsAfterTravel(UserConnection user) {
        return user != null && user.getProtocolInfo().serverProtocolVersion() != null
                && user.getProtocolInfo().serverProtocolVersion().newerThanOrEqualTo(ProtocolVersion.v1_21_2);
    }

    static double inset(UserConnection user) {
        ProtocolVersion version=user==null?null:user.getProtocolInfo().serverProtocolVersion();
        if(version!=null && version.newerThanOrEqualTo(ProtocolVersion.v1_21_2))return (double)1.0E-5F;
        return version!=null && version.newerThanOrEqualTo(ProtocolVersion.v1_19_3)?1.0E-7D:0.001D;
    }

    static boolean openSurfacePredicate(UserConnection user) {
        return user!=null && user.getProtocolInfo().serverProtocolVersion()!=null
                && user.getProtocolInfo().serverProtocolVersion().newerThanOrEqualTo(ProtocolVersion.v1_21_5);
    }

    static byte classify(String state) {
        String name=state.indexOf('[')<0?state:state.substring(0,state.indexOf('['));
        if (name.startsWith("minecraft:")) name=name.substring(10);
        if (name.equals("bubble_column")) return (byte)(state.contains("drag=true")?3:2);
        if(state.contains("waterlogged=true") || name.equals("water") || name.equals("lava")
                || name.equals("kelp") || name.equals("kelp_plant") || name.equals("seagrass") || name.equals("tall_seagrass"))return 1;
        return (byte)(name.equals("air")||name.equals("cave_air")||name.equals("void_air")?0:4);
    }
    static byte kind(int source) { byte[] table=kinds;return source>=0 && source<table.length?table[source]:0; }
    static Storage storage(UserConnection user) { synchronized(user) {Storage s=user.get(Storage.class);if(s==null){s=new Storage();user.put(s);}return s;} }
    static int at(BlockPos pos) {
        ViaSession session=ViaClient.currentSession();
        Storage s=session==null?null:session.user.get(Storage.class);
        return s==null?0:s.get(pos.getX(),pos.getY(),pos.getZ());
    }

    /** One byte per nonempty section cell: air, fluid, two column directions, and other source blocks. */
    static final class Storage implements StorableObject {
        private final Map<Long,byte[][]> chunks = new HashMap<Long,byte[][]>();
        synchronized void clear(){chunks.clear();}
        synchronized void unload(int x,int z){chunks.remove(ChunkPosition.chunkKey(x,z));}
        synchronized int get(int x,int y,int z){
            byte[][] chunk=chunks.get(ChunkPosition.chunkKey(x>>4,z>>4));
            return y<0 || y>=256 || chunk==null || chunk[y>>4]==null?0:chunk[y>>4][ChunkSection.index(x&15,y&15,z&15)];
        }
        synchronized void set(int x,int y,int z,byte kind){
            if(y<0 || y>=256)return;
            long key=ChunkPosition.chunkKey(x>>4,z>>4);byte[][] chunk=chunks.get(key);
            if(chunk==null){if(kind==0)return;chunk=new byte[16][];chunks.put(key,chunk);}
            if(chunk[y>>4]==null){if(kind==0)return;chunk[y>>4]=new byte[4096];}
            chunk[y>>4][ChunkSection.index(x&15,y&15,z&15)]=kind;
        }
        synchronized void chunk(Chunk incoming){
            long key=ChunkPosition.chunkKey(incoming.getX(),incoming.getZ());
            byte[][] chunk=incoming.isFullChunk()?new byte[16][]:chunks.get(key);
            if(chunk==null)chunk=new byte[16][];
            ChunkSection[] sections=incoming.getSections();
            for(int y=0;y<sections.length && y<16;y++)if(sections[y]!=null){
                DataPalette palette=sections[y].palette(PaletteType.BLOCKS);byte[] section=null;
                for(int i=0;i<4096;i++){byte value=kind(palette.idAt(i));if(value!=0){if(section==null)section=new byte[4096];section[i]=value;}}
                chunk[y]=section;
            }
            chunks.put(key,chunk);
        }
    }
}
