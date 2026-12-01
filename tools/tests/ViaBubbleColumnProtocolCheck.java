package xyz.daikirai.via.modern;

import com.viaversion.viabackwards.protocol.v1_13to1_12_2.Protocol1_13To1_12_2;
import com.viaversion.viaversion.api.Via;
import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.data.MappingDataLoader;
import com.viaversion.viaversion.api.minecraft.*;
import com.viaversion.viaversion.api.minecraft.chunks.*;
import com.viaversion.viaversion.api.protocol.Protocol;
import com.viaversion.viaversion.api.protocol.ProtocolPathEntry;
import com.viaversion.viaversion.api.protocol.packet.Direction;
import com.viaversion.viaversion.api.protocol.packet.State;
import com.viaversion.viaversion.api.protocol.packet.PacketWrapper;
import com.viaversion.viaversion.api.protocol.packet.PacketType;
import com.viaversion.viaversion.api.data.Mappings;
import com.viaversion.viaversion.api.protocol.version.ProtocolVersion;
import com.viaversion.viaversion.api.type.Types;
import com.viaversion.viaversion.api.type.types.chunk.ChunkType1_13;
import com.viaversion.viaversion.connection.UserConnectionImpl;
import com.viaversion.viaversion.protocol.ProtocolPipelineImpl;
import com.viaversion.viaversion.protocols.v1_12_2to1_13.data.BlockStates1_13;
import com.viaversion.viaversion.protocols.v1_12_2to1_13.packet.ClientboundPackets1_13;
import com.viaversion.nbt.tag.CompoundTag;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.ChannelDuplexHandler;
import io.netty.channel.embedded.EmbeddedChannel;
import java.io.File;
import java.security.Permission;
import java.util.ArrayList;
import java.util.List;
import java.util.HashMap;
import java.util.Map;

/** Real Via conversion paths verify every modern server reaches the same source-column observer. */
public final class ViaBubbleColumnProtocolCheck {
    private static int assertions, up, down, water;
    public static void main(String[] args) {
        int exit=0;
        try {
            System.setSecurityManager(new SecurityManager(){@Override public void checkPermission(Permission p){}@Override public void checkConnect(String h,int p){throw new SecurityException("No sockets");}@Override public void checkListen(int p){throw new SecurityException("No sockets");}});
            ViaClient.load(new File(args[0]),"bubble-column-protocol-replay");
            require(ViaClient.ready(),"Actual Via initializes offline: "+ViaClient.problem());
            java.lang.reflect.Field installed=ViaBubbleColumnProtocol.class.getDeclaredField("installed");installed.setAccessible(true);
            require(installed.getBoolean(null),"Production ViaClient.load automatically installs the bubble observer");
            ViaBubbleColumnProtocol.install();ViaBubbleColumnProtocol.install();
            BlockStates1_13.forEach(MappingDataLoader.INSTANCE.loadNBT("blockstates-1.13.nbt"),(name,id)->{
                if(name.equals("bubble_column[drag=true]"))down=id;
                if(name.equals("bubble_column[drag=false]"))up=id;
                if(name.equals("water[level=0]"))water=id;
            });
            require(up!=0&&down!=0&&water!=0,"Exact bundled 1.13 source identities located");
            require(ViaBubbleColumnProtocol.kind(up)==2&&ViaBubbleColumnProtocol.kind(down)==3&&ViaBubbleColumnProtocol.kind(water)==1,"Production catalog classifies both columns and water");
            for(ProtocolVersion version:new ProtocolVersion[]{ProtocolVersion.v1_13,ProtocolVersion.v1_16,ProtocolVersion.v1_19_1,ProtocolVersion.v1_19_3,ProtocolVersion.v1_20_5,ProtocolVersion.v1_21,ProtocolVersion.v1_21_2,ProtocolVersion.v1_21_4,ProtocolVersion.v1_21_5,ProtocolVersion.v26_2}) replay(version);
            sourceCaches();
            System.out.println("PASS ViaBubbleColumnProtocolCheck ("+assertions+" assertions; real shared 1.13 observer through 1.13/1.16/1.19.2/1.19.3/1.20.5/1.21.1/1.21.2/1.21.4/1.21.5/26.2 Via chains, no sockets)");
        }catch(Throwable t){t.printStackTrace();exit=1;}finally{System.exit(exit);}
    }

    @SuppressWarnings("rawtypes")
    private static void replay(ProtocolVersion version)throws Exception {
        EmbeddedChannel channel=new EmbeddedChannel(new ChannelDuplexHandler());UserConnectionImpl user=new UserConnectionImpl(channel,true);
        ProtocolPipelineImpl pipeline=new ProtocolPipelineImpl(user);
        user.getProtocolInfo().setProtocolVersion(ProtocolVersion.v1_8);user.getProtocolInfo().setServerProtocolVersion(version);
        user.getProtocolInfo().setClientState(State.PLAY);user.getProtocolInfo().setServerState(State.PLAY);
        List<Protocol> protocols=new ArrayList<Protocol>();
        List<ProtocolPathEntry> path=Via.getManager().getProtocolManager().getProtocolPath(ProtocolVersion.v1_8,version);
        for(ProtocolPathEntry e:path)protocols.add(e.protocol());
        pipeline.add(protocols);
        try {
            require(ViaBubbleColumnProtocol.active(user),"Column gate activates selected modern server "+version);
            require(ViaBubbleColumnProtocol.effectsAfterTravel(user)==version.newerThanOrEqualTo(ProtocolVersion.v1_21_2),"Effect phase follows verified 1.21.1/1.21.2 bytecode boundary");
            double expectedInset=version.newerThanOrEqualTo(ProtocolVersion.v1_21_2)?(double)1.0E-5F:version.newerThanOrEqualTo(ProtocolVersion.v1_19_3)?1.0E-7D:.001D;
            require(ViaBubbleColumnProtocol.inset(user)==expectedInset,"Inset gate matches exact checked-in official version constants");
            require(ViaBubbleColumnProtocol.openSurfacePredicate(user)==version.newerThanOrEqualTo(ProtocolVersion.v1_21_5),"Surface gate follows exact 1.21.4-isAir / 1.21.5-empty-shape+fluid boundary");
            fullChainBlock(user,path,version,up,2);
            fullChainBlock(user,path,version,down,3);
            // Additional source-boundary fixtures cover chunk/multi/lifecycle without unrelated dimension-registry setup.
            block(user,up);require(ViaBubbleColumnProtocol.storage(user).get(-31,64,50)==2,"Upward direction preserved for "+version);
            block(user,down);require(ViaBubbleColumnProtocol.storage(user).get(-31,64,50)==3,"Downward direction preserved for "+version);
            block(user,water);require(ViaBubbleColumnProtocol.storage(user).get(-31,64,50)==1,"Bubble removed by water update for "+version);
            block(user,0);require(ViaBubbleColumnProtocol.storage(user).get(-31,64,50)==0,"Bubble removed by air update for "+version);
            ByteBuf multi=Unpooled.buffer();Types.INT.writePrimitive(multi,-2);Types.INT.writePrimitive(multi,3);
            Types.BLOCK_CHANGE_ARRAY.write(multi,new BlockChangeRecord[]{new BlockChangeRecord1_8(1,64,2,up),new BlockChangeRecord1_8(2,64,2,down),new BlockChangeRecord1_8(1,64,2,0)});
            transform(user,ClientboundPackets1_13.CHUNK_BLOCKS_UPDATE,multi);
            require(ViaBubbleColumnProtocol.storage(user).get(-31,64,50)==0&&ViaBubbleColumnProtocol.storage(user).get(-30,64,50)==3,"Multi-block sequence retained for "+version);
            chunk(user,false);
            require(ViaBubbleColumnProtocol.storage(user).get(-31,66,50)==2 && ViaBubbleColumnProtocol.storage(user).get(-30,66,50)==3,"Real chunk packet preserves both directions for "+version);
            chunk(user,true);
            require(ViaBubbleColumnProtocol.storage(user).get(-31,66,50)==0,"Real full chunk reload clears removed source column for "+version);
            ByteBuf respawn=Unpooled.buffer();Types.INT.writePrimitive(respawn,0);Types.UNSIGNED_BYTE.write(respawn,(short)2);Types.UNSIGNED_BYTE.write(respawn,(short)0);Types.STRING.write(respawn,"default");
            transform(user,ClientboundPackets1_13.RESPAWN,respawn);
            require(ViaBubbleColumnProtocol.storage(user).get(-30,66,50)==0,"Real respawn packet clears cached columns for "+version);
            ViaBubbleColumnProtocol.storage(user).set(-30,64,50,(byte)2);
            ByteBuf unload=Unpooled.buffer();Types.INT.writePrimitive(unload,-2);Types.INT.writePrimitive(unload,3);transform(user,ClientboundPackets1_13.FORGET_LEVEL_CHUNK,unload);
            require(ViaBubbleColumnProtocol.storage(user).get(-30,64,50)==0,"Unloading removes columns for "+version);
            user.getProtocolInfo().setServerProtocolVersion(ProtocolVersion.v1_12_2);require(!ViaBubbleColumnProtocol.active(user),"Pre-bubble server remains inactive");
            user.getProtocolInfo().setServerProtocolVersion(version);user.getProtocolInfo().setClientState(State.LOGIN);require(!ViaBubbleColumnProtocol.active(user),"Pre-PLAY remains inactive");
        }finally{channel.finish();Object value;while((value=channel.readInbound())!=null)io.netty.util.ReferenceCountUtil.release(value);while((value=channel.readOutbound())!=null)io.netty.util.ReferenceCountUtil.release(value);}
    }

    private static void fullChainBlock(UserConnection user,List<ProtocolPathEntry> path,ProtocolVersion version,int state,int expected)throws Exception {
        int common=-1;for(int i=0;i<path.size();i++)if(path.get(i).protocol() instanceof Protocol1_13To1_12_2)common=i;
        require(common>=0,"Full protocol path passes the shared 1.13 block boundary "+version);
        int current=state;
        for(int i=common+1;i<path.size();i++) {
            Protocol protocol=path.get(i).protocol();
            if(protocol.getMappingData()==null||protocol.getMappingData().getBlockStateMappings()==null)continue;
            Mappings mapping=protocol.getMappingData().getBlockStateMappings();int newer=mapping.inverse().getNewId(current);
            require(newer>=0 && mapping.getNewId(newer)==current,"Column direction survives actual mapping "+protocol.getClass().getSimpleName());
            current=newer;
        }
        Protocol highest=path.get(path.size()-1).protocol();
        PacketType packetType=highest.getPacketTypesProvider().unmappedClientboundType(State.PLAY,"BLOCK_UPDATE");
        require(packetType!=null,"Selected source version exposes its block-update packet type");
        ByteBuf data=Unpooled.buffer();
        if(version.newerThanOrEqualTo(ProtocolVersion.v1_14))Types.BLOCK_POSITION1_14.write(data,new BlockPosition(-31,64,50));
        else Types.BLOCK_POSITION1_8.write(data,new BlockPosition(-31,64,50));
        Types.VAR_INT.writePrimitive(data,current);
        try {
            PacketWrapper packet=PacketWrapper.create(packetType,data,user);
            user.getProtocolInfo().getPipeline().transform(Direction.CLIENTBOUND,State.PLAY,packet);
            require(!packet.isCancelled(),"Entire selected server -> native 1.8 packet chain executes "+version);
            require(ViaBubbleColumnProtocol.storage(user).get(-31,64,50)==expected,"Entire chain retains actual server column direction "+version);
        }finally{data.release();}
    }

    private static void chunk(UserConnection user,boolean remove)throws Exception {
        user.getClientWorld(Protocol1_13To1_12_2.class).setEnvironment(0);
        ChunkSection[] sections=new ChunkSection[16];sections[4]=new ChunkSectionImpl(true);
        DataPalette palette=sections[4].palette(PaletteType.BLOCKS);palette.addId(0);
        palette.setIdAt(1,2,2,remove?0:up);palette.setIdAt(2,2,2,down);
        sections[4].getLight().setSkyLight(new byte[2048]);sections[4].setNonAirBlocksCount(remove?1:2);
        Chunk incoming=new BaseChunk(-2,3,true,false,1<<4,sections,new int[256],null,new ArrayList<CompoundTag>());
        ByteBuf data=Unpooled.buffer();ChunkType1_13.forEnvironment(Environment.NORMAL).write(data,incoming);
        transform(user,ClientboundPackets1_13.LEVEL_CHUNK,data);
    }

    private static void block(UserConnection user,int state)throws Exception {
        ByteBuf data=Unpooled.buffer();Types.BLOCK_POSITION1_8.write(data,new BlockPosition(-31,64,50));Types.VAR_INT.writePrimitive(data,state);
        transform(user,ClientboundPackets1_13.BLOCK_UPDATE,data);
    }
    private static void transform(UserConnection user,ClientboundPackets1_13 type,ByteBuf data)throws Exception {
        try {
            PacketWrapper packet=PacketWrapper.create(type,data,user);
            Protocol1_13To1_12_2 protocol=Via.getManager().getProtocolManager().getProtocol(Protocol1_13To1_12_2.class);
            protocol.transform(Direction.CLIENTBOUND,State.PLAY,packet);
            require(!packet.isCancelled(),"Original Via handler still executes normally: "+type);
        }finally{data.release();}
    }

    private static void sourceCaches(){
        ViaBubbleColumnProtocol.Storage s=new ViaBubbleColumnProtocol.Storage();
        s.set(-1,64,-1,(byte)2);s.set(16,80,16,(byte)3);
        require(s.get(-1,64,-1)==2&&s.get(16,80,16)==3,"Sparse storage preserves signed chunk coordinates");
        require(s.get(-1,-1,-1)==0&&s.get(-1,256,-1)==0,"Outside translated world height is empty");
        ChunkSection[] sections=new ChunkSection[16];sections[4]=new ChunkSectionImpl(false);sections[4].addPalette(PaletteType.BLOCKS,new DataPaletteImpl(4096,4));
        DataPalette p=sections[4].palette(PaletteType.BLOCKS);p.addId(0);p.addId(up);p.addId(down);p.addId(water);
        p.setIdAt(15,0,15,up);p.setIdAt(14,0,15,down);p.setIdAt(15,1,15,water);
        BaseChunk full=new BaseChunk(-1,-1,true,false,1<<4,sections,new int[256],null,new ArrayList<CompoundTag>());
        s.chunk(full);require(s.get(-1,64,-1)==2&&s.get(-2,64,-1)==3&&s.get(-1,65,-1)==1,"Full chunk classifies original palette coordinates");
        p.setIdAt(15,0,15,0);s.chunk(full);require(s.get(-1,64,-1)==0,"Full reload clears removed columns");
        ChunkSection[] partial=new ChunkSection[16];partial[5]=new ChunkSectionImpl(false);partial[5].addPalette(PaletteType.BLOCKS,new DataPaletteImpl(4096,1));partial[5].palette(PaletteType.BLOCKS).addId(0);
        s.chunk(new BaseChunk(-1,-1,false,false,1<<5,partial,null,null,new ArrayList<CompoundTag>()));
        require(s.get(-2,64,-1)==3,"Partial chunk keeps untouched source sections");
        s.unload(-1,-1);require(s.get(-2,64,-1)==0&&s.get(16,80,16)==3,"Unload is limited to its chunk");s.clear();require(s.get(16,80,16)==0,"Respawn/reset clear removes all columns");
        require(ViaBubbleColumnProtocol.classify("oak_sign[rotation=0,waterlogged=true]")==1,"Zero-collision waterlogged ceiling remains a fluid");
        require(ViaBubbleColumnProtocol.classify("oak_sign[rotation=0,waterlogged=false]")==4,"Dry sign remains a source non-air block");
    }
    private static void require(boolean ok,String message){assertions++;if(!ok)throw new AssertionError(message);}
}
