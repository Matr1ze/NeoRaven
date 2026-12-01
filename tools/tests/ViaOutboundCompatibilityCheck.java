package xyz.daikirai.via.modern;

import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.protocols.v26_2to26_3.packet.ServerboundPackets26_3;
import com.viaversion.viaversion.api.type.Types;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.embedded.EmbeddedChannel;
import java.io.File;
import java.lang.reflect.*;
import java.nio.file.*;
import java.security.Permission;
import java.util.Arrays;
import net.minecraft.network.Packet;
import net.minecraft.network.PacketBuffer;
import net.minecraft.network.play.client.*;
import net.minecraft.entity.player.PlayerCapabilities;
import sun.misc.Unsafe;

/** Real native packet writers through the complete 47->777 chain versus vanilla encoder bytes. */
public final class ViaOutboundCompatibilityCheck {
    private static int assertions;
    private static Path fixtures;
    public static void main(String[] args) throws Exception {
        System.setSecurityManager(new SecurityManager() {
            public void checkPermission(Permission p) { }
            public void checkConnect(String h,int p) { throw new SecurityException("No sockets"); }
            public void checkListen(int p) { throw new SecurityException("No sockets"); }
        });
        int exit=0;
        try {
            ViaClient.load(new File(args[0]),"outbound-codec-check");
            require(ViaClient.ready(), "Via initializes");
            fixtures=Paths.get(args[1]);
            Class<?> type=Class.forName("xyz.daikirai.via.modern.ViaMovementOrderCheck$Fixture");
            Constructor<?> ctor=type.getDeclaredConstructor(); ctor.setAccessible(true);
            Object instance=ctor.newInstance();
            Field uf=type.getDeclaredField("user"), cf=type.getDeclaredField("channel");
            uf.setAccessible(true);cf.setAccessible(true);
            UserConnection user=(UserConnection)uf.get(instance);
            EmbeddedChannel channel=(EmbeddedChannel)cf.get(instance);
            Method close=type.getDeclaredMethod("close");close.setAccessible(true);
            try {
                for(int slot=0;slot<9;slot++) {
                    send(channel,0x09,new C09PacketHeldItemChange(slot));
                    expected(channel,ServerboundPackets26_3.SET_CARRIED_ITEM,"carried-"+slot);
                    empty(channel);
                }
                for(boolean flying:new boolean[]{false,true}) {
                    PlayerCapabilities a=new PlayerCapabilities();
                    a.isFlying=flying; a.allowFlying=true; a.disableDamage=true; a.isCreativeMode=true;
                    send(channel,0x13,new C13PacketPlayerAbilities(a));
                    expected(channel,ServerboundPackets26_3.PLAYER_ABILITIES,"abilities-"+flying);
                    empty(channel);
                }
                for(int action=0;action<2;action++) {
                    send(channel,0x16,new C16PacketClientStatus(C16PacketClientStatus.EnumState.values()[action]));
                    expected(channel,ServerboundPackets26_3.CLIENT_COMMAND,"command-"+action);
                    empty(channel);
                }
                // Both actual vanilla server menu counters are modulo 100.
                for(int window:new int[]{0,1,42,99,100}) {
                    send(channel,0x0D,new C0DPacketCloseWindow(window));
                    expected(channel,ServerboundPackets26_3.CONTAINER_CLOSE,"close-"+window);
                    empty(channel);
                }
                ViaOffhandRenderCheck.Player entity=(ViaOffhandRenderCheck.Player)unsafe().allocateInstance(ViaOffhandRenderCheck.Player.class);
                for(int id:new int[]{1,127,128,300,16384}) {
                    entity.setEntityId(id);
                    // Native 1.8 swings first; Rewind queues that animation. The finish hook
                    // must emit ATTACK then PUNCH, exactly as the modern client does.
                    send(channel,0x0A,new C0APacketAnimation());
                    empty(channel);
                    send(channel,0x02,new C02PacketUseEntity(entity,C02PacketUseEntity.Action.ATTACK));
                    ViaNativeAttackOrder.finishAttack(user);channel.runPendingTasks();
                    expected(channel,ServerboundPackets26_3.ATTACK,"attack-"+id);
                    expected(channel,ServerboundPackets26_3.PUNCH,"punch");
                    empty(channel);
                }
            } finally { close.invoke(instance); }
            System.out.println("PASS ViaOutboundCompatibilityCheck ("+assertions+" assertions; 24 exact official 26.3 fixture payloads; native writers, full codec chain and ATTACK/PUNCH order; no sockets)");
        } catch(Throwable t) {t.printStackTrace();exit=1;}
        System.exit(exit);
    }
    private static void send(EmbeddedChannel channel,int id,Packet<?> packet) throws Exception {
        ByteBuf raw=Unpooled.buffer();PacketBuffer buffer=new PacketBuffer(raw);
        buffer.writeVarIntToBuffer(id);packet.writePacketData(buffer);
        try { channel.writeOutbound(raw); }
        catch (Exception failure) {
            boolean cancellation=false;
            for(Throwable t=failure;t!=null;t=t.getCause())
                if(t instanceof com.viaversion.viaversion.exception.CancelCodecException)cancellation=true;
            if(!cancellation)throw failure;
        }
        channel.runPendingTasks();
    }
    private static void expected(EmbeddedChannel channel,ServerboundPackets26_3 type,String file) throws Exception {
        Object out=channel.readOutbound();require(out instanceof ByteBuf,"Output present for "+file);
        ByteBuf raw=(ByteBuf)out;
        try {
            require(Types.VAR_INT.readPrimitive(raw)==type.getId(),"Exact modern packet ID: "+file);
            byte[] actual=new byte[raw.readableBytes()];raw.readBytes(actual);
            require(Arrays.equals(actual,Files.readAllBytes(fixtures.resolve(file+".bin"))),"Exact official encoder bytes: "+file);
        } finally {raw.release();}
    }
    private static void empty(EmbeddedChannel channel) {require(channel.readOutbound()==null,"No duplicate/unexpected outbound packet");}
    private static Unsafe unsafe() throws Exception {Field f=Unsafe.class.getDeclaredField("theUnsafe");f.setAccessible(true);return(Unsafe)f.get(null);}
    private static void require(boolean ok,String message) {assertions++;if(!ok)throw new AssertionError(message);}
}
