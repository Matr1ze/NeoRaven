package xyz.daikirai.via.modern;

import com.viaversion.viabackwards.protocol.v1_21_2to1_21.Protocol1_21_2To1_21;
import com.viaversion.viabackwards.protocol.v1_21_2to1_21.storage.PlayerStorage;
import com.viaversion.viabackwards.protocol.v1_21_2to1_21.storage.BackwardsStorables1_21_2;
import com.viaversion.viabackwards.protocol.v1_21_2to1_21.task.PlayerPacketsTickTask;
import com.viaversion.viaversion.api.Via;
import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.type.Types;
import com.viaversion.viaversion.exception.CancelCodecException;
import com.viaversion.viaversion.protocols.v26_2to26_3.packet.ClientboundPackets26_3;
import com.viaversion.viaversion.protocols.v26_2to26_3.packet.ServerboundPackets26_3;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.embedded.EmbeddedChannel;
import java.io.File;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.Permission;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.PacketBuffer;
import net.minecraft.network.play.client.C03PacketPlayer;
import net.minecraft.network.play.client.C0CPacketInput;
import net.minecraft.network.play.server.S08PacketPlayerPosLook;
import net.minecraft.network.play.server.S1BPacketEntityAttach;

/** Normal mount/correction/dismount wire compatibility; does not simulate a server anti-cheat. */
public final class ViaLobbyLaunchPacketCheck {
    private static int assertions;
    private static final class Fixture implements AutoCloseable {
        final Object shared;
        final EmbeddedChannel channel;
        final UserConnection user;
        Fixture() throws Exception {
            Class<?> type=Class.forName("xyz.daikirai.via.modern.ViaMovementOrderCheck$Fixture");
            Constructor<?> constructor=type.getDeclaredConstructor();constructor.setAccessible(true);
            shared=constructor.newInstance();
            Field c=type.getDeclaredField("channel"),u=type.getDeclaredField("user");
            c.setAccessible(true);u.setAccessible(true);
            channel=(EmbeddedChannel)c.get(shared);user=(UserConnection)u.get(shared);
        }
        public void close() throws Exception {
            Method close=shared.getClass().getDeclaredMethod("close");close.setAccessible(true);close.invoke(shared);
        }
    }

    public static void main(String[] args) {
        int exit=0;
        try {
            System.setSecurityManager(new SecurityManager(){
                public void checkPermission(Permission p){}
                public void checkConnect(String host,int port){throw new SecurityException("No sockets");}
                public void checkListen(int port){throw new SecurityException("No listeners");}
                public void checkAccept(String host,int port){throw new SecurityException("No accepts");}
            });
            File config=new File(args[0]);config.mkdirs();
            Files.write(new File(config,"viaversion.yml").toPath(),"checkforupdates: false\ncheck-for-updates: false\n".getBytes(StandardCharsets.UTF_8));
            ViaClient.load(config,"lobby-launch-wire-check");
            require(ViaClient.ready(),"Actual Via bootstrap: "+ViaClient.problem());
            ViaClient.setDebug(false);
            nativePacketContracts();
            for(boolean dismountFirst:new boolean[]{false,true})mountedCorrection(dismountFirst);
            System.out.println("PASS ViaLobbyLaunchPacketCheck ("+assertions+" assertions; native 1.8 packet readers/writers and actual 47-to-777 passenger/teleport/input chain; no sockets/OpenGL)");
        } catch(Throwable failure){failure.printStackTrace();exit=1;}
        finally {System.exit(exit);}
    }

    private static void nativePacketContracts() throws Exception {
        ByteBuf mount=Unpooled.buffer();
        try {
            mount.writeInt(1).writeInt(321).writeByte(0);
            S1BPacketEntityAttach packet=new S1BPacketEntityAttach();
            packet.readPacketData(new PacketBuffer(mount));
            require(!mount.isReadable(),"Native 1.8 attach reader consumes complete mount payload");
        } finally {mount.release();}
        ByteBuf input=Unpooled.buffer();
        try {
            C0CPacketInput sent=new C0CPacketInput(.25F,.75F,true,false);
            sent.writePacketData(new PacketBuffer(input));
            require(input.readableBytes()==9,"Native mounted input retains two floats and one flags byte");
            C0CPacketInput received=new C0CPacketInput();received.readPacketData(new PacketBuffer(input));
            require(!input.isReadable(),"Native input reader consumes the complete mounted packet");
        } finally {input.release();}
        ByteBuf correction=Unpooled.buffer();
        try {
            correction.writeDouble(8).writeDouble(70).writeDouble(9).writeFloat(43).writeFloat(-21).writeByte(0);
            S08PacketPlayerPosLook packet=new S08PacketPlayerPosLook();packet.readPacketData(new PacketBuffer(correction));
            require(!correction.isReadable(),"Native S08 has no modern teleport confirmation id");
            C03PacketPlayer.C06PacketPlayerPosLook reply=new C03PacketPlayer.C06PacketPlayerPosLook(packet.getX(),packet.getY(),packet.getZ(),packet.getYaw(),packet.getPitch(),false);
            reply.writePacketData(new PacketBuffer(correction));
            require(correction.readableBytes()==33,"Native S08 reply remains a 33-byte C06 body");
            C03PacketPlayer.C06PacketPlayerPosLook reader=new C03PacketPlayer.C06PacketPlayerPosLook();reader.readPacketData(new PacketBuffer(correction));
            require(!correction.isReadable(),"Native C06 reader consumes the complete applied correction reply");
        } finally {correction.release();}
        System.out.println("Native 1.8: attach/input/S08/C06 payload contracts PASS; no modern acceptance invented");
    }

    private static void mountedCorrection(boolean dismountFirst) throws Exception {
        try(Fixture fixture=new Fixture()) {
            passengers(fixture,true);
            require(vehicle(fixture),"Real SET_PASSENGERS establishes modern client vehicle storage");
            sendLookAndInput(fixture);
            List<String> before=drain(fixture);
            System.out.println("Mounted native look/input -> "+before);
            require(!containsPosition(before),"Mounted native look/input never becomes an on-foot position");
            if(dismountFirst)passengers(fixture,false);
            S08PacketPlayerPosLook nativeTeleport=teleport(fixture,dismountFirst?701:700,8D,70D,9D,43F,-21F);
            require(fixture.channel.readOutbound()==null,"Receiving real correction does not fabricate its acknowledgement");
            ByteBuf reply=Unpooled.buffer();Types.VAR_INT.writePrimitive(reply,6);
            new C03PacketPlayer.C06PacketPlayerPosLook(nativeTeleport.getX(),nativeTeleport.getY(),nativeTeleport.getZ(),nativeTeleport.getYaw(),nativeTeleport.getPitch(),false).writePacketData(new PacketBuffer(reply));
            send(fixture,reply);
            List<String> acknowledgement=drain(fixture);
            System.out.println("Correction "+(dismountFirst?"after dismount":"while mounted")+" -> "+acknowledgement);
            require(acknowledgement.size()==1&&acknowledgement.get(0).startsWith("ACCEPT_TELEPORTATION"),"Exactly one matching applied native C06 becomes the real modern acceptance");
            tick(fixture);
            System.out.println("Actual mounted/foot tick -> "+drain(fixture));
            if(!dismountFirst)passengers(fixture,false);
            require(!vehicle(fixture),"Real dismount clears modern client vehicle storage");
            ByteBuf move=Unpooled.buffer();Types.VAR_INT.writePrimitive(move,6);
            new C03PacketPlayer.C06PacketPlayerPosLook(8.125D,70.25D,9.125D,43F,-21F,false).writePacketData(new PacketBuffer(move));
            send(fixture,move);
            List<String> after=drain(fixture);
            System.out.println("Dismounted native move -> "+after);
            require(after.size()==1&&after.get(0).startsWith("MOVE_PLAYER_POS_ROT"),"First normal dismounted movement remains one actual modern player move");
        }
    }

    private static boolean vehicle(Fixture fixture) {
        Protocol1_21_2To1_21 protocol=Via.getManager().getProtocolManager().getProtocol(Protocol1_21_2To1_21.class);
        BackwardsStorables1_21_2 storables=fixture.user.storables(protocol);
        return storables.clientVehicleStorage()!=null;
    }

    private static void passengers(Fixture fixture,boolean mounted) throws Exception {
        ByteBuf packet=Unpooled.buffer();Types.VAR_INT.writePrimitive(packet,ClientboundPackets26_3.SET_PASSENGERS.getId());
        Types.VAR_INT.writePrimitive(packet,321);Types.VAR_INT_ARRAY_PRIMITIVE.write(packet,mounted?new int[]{1}:new int[0]);
        fixture.channel.writeInbound(packet);fixture.channel.runPendingTasks();
        int count=0;Object next;
        while((next=fixture.channel.readInbound())!=null) {
            require(next instanceof ByteBuf,"Native attach is actual codec bytes");ByteBuf nativePacket=(ByteBuf)next;
            try {
                int id=Types.VAR_INT.readPrimitive(nativePacket);
                require(id==0x1b,"Actual modern passengers become native S1B, got "+id);
                S1BPacketEntityAttach attach=new S1BPacketEntityAttach();attach.readPacketData(new PacketBuffer(nativePacket));
                require(!nativePacket.isReadable(),"Native S1B consumes whole translated passenger payload");count++;
            } finally {nativePacket.release();}
        }
        require(count==1,"Each actual mount or dismount has exactly one native attach packet");
    }

    private static void sendLookAndInput(Fixture fixture) throws Exception {
        ByteBuf look=Unpooled.buffer();Types.VAR_INT.writePrimitive(look,5);
        new C03PacketPlayer.C05PacketPlayerLook(43F,-21F,false).writePacketData(new PacketBuffer(look));send(fixture,look);
        ByteBuf input=Unpooled.buffer();Types.VAR_INT.writePrimitive(input,0x0c);
        new C0CPacketInput(.25F,.75F,false,false).writePacketData(new PacketBuffer(input));send(fixture,input);
    }

    private static S08PacketPlayerPosLook teleport(Fixture fixture,int id,double x,double y,double z,float yaw,float pitch) throws Exception {
        ByteBuf packet=Unpooled.buffer();Types.VAR_INT.writePrimitive(packet,ClientboundPackets26_3.PLAYER_POSITION.getId());
        Types.VAR_INT.writePrimitive(packet,id);packet.writeDouble(x).writeDouble(y).writeDouble(z).writeDouble(0).writeDouble(0).writeDouble(0).writeFloat(yaw).writeFloat(pitch).writeInt(0);
        fixture.channel.writeInbound(packet);fixture.channel.runPendingTasks();
        S08PacketPlayerPosLook result=null;Object next;
        while((next=fixture.channel.readInbound())!=null) {
            ByteBuf nativePacket=(ByteBuf)next;
            try {
                int kind=Types.VAR_INT.readPrimitive(nativePacket);
                if(kind==8) {require(result==null,"Exactly one native S08 per real correction");result=new S08PacketPlayerPosLook();result.readPacketData(new PacketBuffer(nativePacket));}
                else if(kind==0x12) {net.minecraft.network.play.server.S12PacketEntityVelocity velocity=new net.minecraft.network.play.server.S12PacketEntityVelocity();velocity.readPacketData(new PacketBuffer(nativePacket));}
                else throw new AssertionError("Unexpected correction effect "+kind);
                require(!nativePacket.isReadable(),"Native correction effect parser consumes whole packet");
            } finally {nativePacket.release();}
        }
        require(result!=null,"Actual modern correction reaches native S08 handler contract");return result;
    }

    private static void send(Fixture fixture,ByteBuf packet) throws Exception {
        try {fixture.channel.writeOutbound(packet);}
        catch(Exception failure){if(!(failure instanceof CancelCodecException))throw failure;}
        fixture.channel.runPendingTasks();
    }

    private static void tick(Fixture fixture) {
        PlayerStorage player=fixture.user.get(PlayerStorage.class);
        if(!ViaNativePlayerState.finishTick(fixture.user,player))new PlayerPacketsTickTask().run(fixture.user,player);
        fixture.channel.runPendingTasks();
    }

    private static List<String> drain(Fixture fixture) throws Exception {
        List<String> result=new ArrayList<String>();Object next;
        while((next=fixture.channel.readOutbound())!=null) {
            require(next instanceof ByteBuf,"Wire output is actual codec bytes");ByteBuf packet=(ByteBuf)next;
            try {
                int id=Types.VAR_INT.readPrimitive(packet);ServerboundPackets26_3 type=null;
                for(ServerboundPackets26_3 candidate:ServerboundPackets26_3.values())if(candidate.getId()==id)type=candidate;
                require(type!=null,"Known actual modern packet id "+id);String name=type.name();
                if(name.equals("ACCEPT_TELEPORTATION")) {int teleport=Types.VAR_INT.readPrimitive(packet);require(teleport==700||teleport==701,"Acceptance is tied to the actual injected correction id");double x=packet.readDouble(),y=packet.readDouble(),z=packet.readDouble();float yaw=packet.readFloat(),pitch=packet.readFloat();require(x==8&&y==70&&z==9&&yaw==43&&pitch==-21,"Acceptance uses actual native-applied server correction values");}
                else if(name.equals("MOVE_PLAYER_POS_ROT")){packet.readDouble();packet.readDouble();packet.readDouble();packet.readFloat();packet.readFloat();packet.readByte();}
                else if(name.equals("MOVE_PLAYER_POS")){packet.readDouble();packet.readDouble();packet.readDouble();packet.readByte();}
                else if(name.equals("MOVE_PLAYER_ROT")){packet.readFloat();packet.readFloat();packet.readByte();}
                else if(name.equals("MOVE_PLAYER_STATUS_ONLY")||name.equals("PLAYER_INPUT"))packet.readByte();
                else if(name.equals("MOVE_VEHICLE")){packet.readDouble();packet.readDouble();packet.readDouble();packet.readFloat();packet.readFloat();packet.readBoolean();}
                else if(!name.equals("CLIENT_TICK_END"))throw new AssertionError("Unexpected actual lobby movement packet "+name);
                require(!packet.isReadable(),"Exact modern "+name+" reader consumes payload; trailing="+packet.readableBytes());result.add(name);
            } finally {packet.release();}
        }
        return result;
    }

    private static boolean containsPosition(List<String> packets){for(String name:packets)if(name.startsWith("MOVE_PLAYER_POS"))return true;return false;}
    private static void require(boolean condition,String message){assertions++;if(!condition)throw new AssertionError(message);}
}
