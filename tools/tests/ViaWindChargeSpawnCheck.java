package xyz.daikirai.via.modern;

import com.viaversion.viaversion.api.Via;
import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.protocol.packet.Direction;
import com.viaversion.viaversion.api.protocol.Protocol;
import com.viaversion.viaversion.api.protocol.ProtocolPathEntry;
import com.viaversion.viaversion.api.protocol.packet.PacketType;
import com.viaversion.viaversion.api.protocol.packet.provider.PacketTypeMap;
import com.viaversion.viaversion.api.protocol.version.ProtocolVersion;
import java.util.ArrayList;
import java.util.List;
import com.viaversion.viaversion.api.protocol.packet.PacketWrapper;
import com.viaversion.viaversion.api.protocol.packet.State;
import com.viaversion.viaversion.api.type.Types;
import com.viaversion.viarewind.protocol.v1_9to1_8.Protocol1_9To1_8;
import com.viaversion.viaversion.protocols.v1_8to1_9.packet.ClientboundPackets1_9;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import net.minecraft.network.PacketBuffer;
import net.minecraft.network.play.server.S0EPacketSpawnObject;
import java.io.File;
import java.lang.reflect.*;
import java.security.Permission;
import java.util.UUID;

/** Exercises Rewind's final spawn boundary, including the actual 1.8 S0E decoder. */
public final class ViaWindChargeSpawnCheck {
    private static int assertions;
    public static void main(String[] args) {
        int exit=0;
        try {
            System.setSecurityManager(new SecurityManager() {
                @Override public void checkPermission(Permission p) { }
                @Override public void checkConnect(String host,int port) { throw new SecurityException("No sockets"); }
                @Override public void checkListen(int port) { throw new SecurityException("No listeners"); }
            });
            ViaClient.load(new File(args[0]),"wind-charge-native-spawn-check");
            require(ViaClient.ready(),"Via bootstrap: "+ViaClient.problem());
            Class<?> fixture=Class.forName("xyz.daikirai.via.modern.ViaMovementOrderCheck$Fixture");
            Constructor<?> ctor=fixture.getDeclaredConstructor();ctor.setAccessible(true);
            Object replay=ctor.newInstance();
            try {
                Field uf=fixture.getDeclaredField("user");uf.setAccessible(true);
                UserConnection user=(UserConnection)uf.get(replay);
                for(String kind:new String[]{"wind_charge","breeze_wind_charge","shulker_bullet"}) {
                    ViaModernEntityProtocol.storage(user).entities.put(9001,new ViaModernEntityProtocol.Visual(kind));
                    for(int data:new int[]{0,1}) spawn(user,kind,67,data,kind.equals("shulker_bullet")?67:61);
                }
                ViaModernEntityProtocol.storage(user).entities.remove(9001);
                spawn(user,"untracked snowball",61,0,61);
                spawn(user,"untracked shulker",67,1,67);
                for(ProtocolVersion target:new ProtocolVersion[]{ProtocolVersion.v1_20_5,ProtocolVersion.v1_21_5})
                    for(String kind:new String[]{"wind_charge","breeze_wind_charge"}) fullChain(user,target,kind);
            } finally {
                Method close=fixture.getDeclaredMethod("close");close.setAccessible(true);close.invoke(replay);
            }
            System.out.println("PASS ViaWindChargeSpawnCheck ("+assertions+" assertions; actual Rewind final boundary and native S0E decoder; no sockets)");
        } catch(Throwable failure) { failure.printStackTrace();exit=1; }
        System.exit(exit);
    }
    private static void spawn(UserConnection user,String kind,int type,int data,int expected)throws Exception {
        ByteBuf source=Unpooled.buffer(),nativeBytes=Unpooled.buffer();
        try {
            Types.VAR_INT.writePrimitive(source,9001);Types.UUID.write(source,new UUID(0,9001));
            source.writeByte(type).writeDouble(10.25D).writeDouble(64.5D).writeDouble(-8.75D);
            source.writeByte(13).writeByte(27).writeInt(data).writeShort(800).writeShort(-400).writeShort(1600);
            PacketWrapper wrapper=PacketWrapper.create(ClientboundPackets1_9.ADD_ENTITY,source,user);
            Via.getManager().getProtocolManager().getProtocol(Protocol1_9To1_8.class).transform(Direction.CLIENTBOUND,State.PLAY,wrapper);
            require(!wrapper.isCancelled(),kind+" must reach the native spawn handler");
            wrapper.writeToBuffer(nativeBytes);
            require(Types.VAR_INT.readPrimitive(nativeBytes)==0x0e,"Native S0E packet ID");
            S0EPacketSpawnObject packet=new S0EPacketSpawnObject();packet.readPacketData(new PacketBuffer(nativeBytes));
            require(!nativeBytes.isReadable(),"Native decoder consumes the complete spawn payload");
            require(packet.getEntityID()==9001,"Entity ID retained for later authoritative movement/removal");
            require(packet.getX()==328&&packet.getY()==2064&&packet.getZ()==-280,"Native fixed point position retained");
            System.out.println(kind+" data="+data+" -> native object type="+packet.getType());
            require(packet.getType()==expected,"Native handler must create a supported wind carrier; expected="+expected+" actual="+packet.getType());
        } finally {source.release();nativeBytes.release();}
    }
    @SuppressWarnings({"rawtypes","unchecked"})
    private static void fullChain(UserConnection user,ProtocolVersion target,String kind)throws Exception {
        List<ProtocolPathEntry> path=Via.getManager().getProtocolManager().getProtocolPath(ProtocolVersion.v1_8,target);
        require(path!=null&&!path.isEmpty(),"Full downgrade path exists for "+target);
        List<Protocol> protocols=new ArrayList<Protocol>();
        for(int i=path.size()-1;i>=0;i--)protocols.add(path.get(i).protocol());
        Protocol sourceProtocol=protocols.get(0);
        PacketTypeMap types=(PacketTypeMap)sourceProtocol.getPacketTypesProvider().unmappedClientboundPacketTypes().get(State.PLAY);
        PacketType type=types.typeByName("ADD_ENTITY");
        int sourceId=sourceProtocol.getMappingData().getEntityMappings().id("minecraft:"+kind);
        require(type!=null&&sourceId>=0,"Real source spawn registry contains "+kind+" in "+target);
        user.getProtocolInfo().setServerProtocolVersion(target);
        ViaModernEntityProtocol.storage(user).entities.remove(9100);
        ByteBuf source=Unpooled.buffer(),nativeBytes=Unpooled.buffer();
        try {
            Types.VAR_INT.writePrimitive(source,9100);Types.UUID.write(source,new UUID(0,9100));
            Types.VAR_INT.writePrimitive(source,sourceId);
            source.writeDouble(10.25D).writeDouble(64.5D).writeDouble(-8.75D).writeByte(13).writeByte(27).writeByte(41);
            Types.VAR_INT.writePrimitive(source,1);
            source.writeShort(800).writeShort(-400).writeShort(1600);
            PacketWrapper wrapper=PacketWrapper.create(type,source,user);
            wrapper.apply(Direction.CLIENTBOUND,State.PLAY,protocols);
            require(!wrapper.isCancelled(),"Full chain delivers wind spawn to native client");
            wrapper.writeToBuffer(nativeBytes);
            require(Types.VAR_INT.readPrimitive(nativeBytes)==0x0e,"Full chain emits native S0E");
            S0EPacketSpawnObject packet=new S0EPacketSpawnObject();packet.readPacketData(new PacketBuffer(nativeBytes));
            require(!nativeBytes.isReadable(),"Full chain native payload is completely consumed");
            require(packet.getEntityID()==9100&&packet.getType()==61,"Full chain uses a native supported carrier with authoritative entity ID");
            ViaModernEntityProtocol.Visual visual=ViaModernEntityProtocol.storage(user).entities.get(9100);
            require(visual!=null&&visual.kind.equals(kind),"Full chain keeps original wind identity for renderer selection");
            System.out.println("FULL CHAIN "+target+" "+kind+" -> native object type="+packet.getType()+", render identity="+visual.kind);
        } finally {source.release();nativeBytes.release();}
    }
    private static void require(boolean ok,String message){assertions++;if(!ok)throw new AssertionError(message);}
}
