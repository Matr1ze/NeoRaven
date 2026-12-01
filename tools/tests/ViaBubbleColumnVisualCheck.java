package xyz.daikirai.via.modern;

import com.google.gson.*;
import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.protocol.packet.State;
import com.viaversion.viaversion.api.protocol.version.ProtocolVersion;
import com.viaversion.viaversion.connection.UserConnectionImpl;
import io.netty.channel.ChannelDuplexHandler;
import io.netty.channel.embedded.EmbeddedChannel;
import java.io.*;
import java.lang.reflect.*;
import java.security.Permission;
import java.util.*;
import net.minecraft.block.Block;
import net.minecraft.block.BlockLiquid;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.particle.EntityFX;
import net.minecraft.init.Blocks;
import net.minecraft.init.Bootstrap;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.world.World;
import net.minecraft.world.WorldProvider;
import net.minecraft.world.chunk.IChunkProvider;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
import sun.misc.Unsafe;

/** Real version gates, storage and native-water particle lifetime; no rendering or sockets. */
public final class ViaBubbleColumnVisualCheck {
    private static int assertions, up, down, water;
    private static ViaSession session;
    private static final Map<BlockPos,Integer> SOURCE = new HashMap<BlockPos,Integer>();
    private static final BlockPos POS = new BlockPos(2, 63, -4);
    private static final Random ALWAYS = new Random() {
        @Override public int nextInt(int bound) { return 0; }
        @Override public double nextDouble() { return .5D; }
    };

    public static void main(String[] args) {
        int exit = 0;
        try {
            System.setSecurityManager(new SecurityManager() {
                @Override public void checkPermission(Permission p) { }
                @Override public void checkConnect(String host, int port) { throw new SecurityException("No sockets"); }
                @Override public void checkListen(int port) { throw new SecurityException("No sockets"); }
            });
            ViaClient.load(new File(args[0]), "bubble-column-visual-check");
            require(ViaClient.ready(), "Offline production Via initialization succeeds");
            Field registered = Bootstrap.class.getDeclaredField("alreadyRegistered");
            registered.setAccessible(true); registered.setBoolean(null, true); Block.registerBlocks();
            try (InputStream in = ViaBubbleColumnVisualCheck.class.getResourceAsStream("/assets/boop/via/blockstates-26.3.json")) {
                JsonArray states = new JsonParser().parse(new InputStreamReader(in, "UTF-8")).getAsJsonArray();
                for (int i=0;i<states.size();i++) {
                    JsonArray row=states.get(i).getAsJsonArray(); String name=row.get(0).getAsString();
                    if (name.equals("bubble_column")) { if(row.get(1).getAsJsonObject().get("drag").getAsBoolean())down=i;else up=i; }
                    if (name.equals("water") && row.get(1).getAsJsonObject().get("level").getAsInt()==0)water=i;
                }
            }
            require(up>0 && down>0 && water>0, "Exact source identities loaded");
            Method fixed = new ProductionLoader(false).loadClass("xyz.daikirai.via.modern.ViaModernBubbleColumns")
                    .getMethod("randomDisplay", World.class, BlockPos.class, Random.class);
            Method old = new ProductionLoader(true).loadClass("xyz.daikirai.via.modern.ViaModernBubbleColumns")
                    .getMethod("randomDisplay", World.class, BlockPos.class, Random.class);
            nativeDispatch();
            Grid grid=(Grid)unsafe().allocateInstance(Grid.class); grid.events=new ArrayList<Event>();
            Unsafe unsafe=unsafe(); unsafe.putObject(grid,unsafe.objectFieldOffset(World.class.getDeclaredField("provider")),WorldProvider.getProviderForDimension(0));
            unsafe.putObject(grid,unsafe.objectFieldOffset(World.class.getDeclaredField("rand")),new Random(1L));
            Field remote=World.class.getDeclaredField("isRemote");remote.setAccessible(true);remote.setBoolean(grid,true);
            for (ProtocolVersion version:new ProtocolVersion[]{ProtocolVersion.v1_13,ProtocolVersion.v1_21_5,ProtocolVersion.v26_2,ProtocolVersion.v26_3}) {
                EmbeddedChannel channel=new EmbeddedChannel(new ChannelDuplexHandler());
                UserConnectionImpl user=new UserConnectionImpl(channel,true);
                user.getProtocolInfo().setProtocolVersion(ProtocolVersion.v1_8);
                user.getProtocolInfo().setServerProtocolVersion(version);
                user.getProtocolInfo().setClientState(State.PLAY);user.getProtocolInfo().setServerState(State.PLAY);
                session=new ViaSession(version,user);
                boolean exact=ProtocolVersion.v26_3.equals(version);
                try {
                    for (boolean drag:new boolean[]{false,true}) {
                        SOURCE.clear();ViaBubbleColumnProtocol.storage(user).clear();grid.events.clear();
                        if(exact)SOURCE.put(POS,drag?down:up);
                        else ViaBubbleColumnProtocol.storage(user).set(POS.getX(),POS.getY(),POS.getZ(),(byte)(drag?3:2));
                        old.invoke(null,grid,POS,ALWAYS);
                        require(grid.events.size()==(exact?1:0), "Old gate reproduces missing pre-26.3 bubbles: "+version+" drag="+drag);
                        grid.events.clear();fixed.invoke(null,grid,POS,ALWAYS);
                        require(grid.events.size()==1, "Fixed production emits soul/magma bubble using correct cache: "+version+" drag="+drag);
                        Event event=grid.events.get(0);
                        require(event.kind==EnumParticleTypes.WATER_BUBBLE, "Native WATER_BUBBLE factory remains selected");
                        require(event.y>=POS.getY() && event.y<POS.getY()+1D, "Bubble originates inside translated water cell");
                        require(event.dy==(drag?-.06D:.06D), "Source drag direction reaches native emitter");
                        nativeWaterLifetime(grid,event);
                    }
                    SOURCE.clear();SOURCE.put(POS,water);ViaBubbleColumnProtocol.storage(user).set(POS.getX(),POS.getY(),POS.getZ(),(byte)1);
                    grid.events.clear();fixed.invoke(null,grid,POS,ALWAYS);require(grid.events.isEmpty(),"Ordinary water emits no column bubbles: "+version);
                    SOURCE.clear();ViaBubbleColumnProtocol.storage(user).clear();
                    grid.events.clear();fixed.invoke(null,grid,POS,ALWAYS);require(grid.events.isEmpty(),"Removed column emits no stale bubbles: "+version);
                    if(exact)SOURCE.put(POS,up);else ViaBubbleColumnProtocol.storage(user).set(POS.getX(),POS.getY(),POS.getZ(),(byte)2);
                    user.getProtocolInfo().setClientState(State.CONFIGURATION);
                    fixed.invoke(null,grid,POS,ALWAYS);require(grid.events.isEmpty(),"Non-PLAY session emits none: "+version);
                } finally { session=null; channel.finish(); Object packet; while((packet=channel.readInbound())!=null) io.netty.util.ReferenceCountUtil.release(packet); while((packet=channel.readOutbound())!=null) io.netty.util.ReferenceCountUtil.release(packet); }
            }
            grid.events.clear();fixed.invoke(null,grid,POS,ALWAYS);require(grid.events.isEmpty(),"No active session leaves native world unchanged");
            System.out.println("PASS ViaBubbleColumnVisualCheck ("+assertions+" assertions; real version gates/storage, old-gate reproduction, both directions and native WATER_BUBBLE lifetime; no OpenGL/sockets)");
        } catch (Throwable failure) { failure.printStackTrace(); exit=1; }
        System.exit(exit);
    }

    private static void nativeDispatch() throws Exception {
        for(Block block:new Block[]{Blocks.water,Blocks.flowing_water})
            require(block.getClass().getMethod("randomDisplayTick",World.class,BlockPos.class,IBlockState.class,Random.class).getDeclaringClass()==BlockLiquid.class,
                    "Both actual native water blocks dispatch to the existing liquid hook");
        ClassNode mixin=read("xyz/daikirai/mixin/via/block/MixinBlockLiquidBubbleVia");int calls=0;
        for(MethodNode method:mixin.methods)for(AbstractInsnNode n:method.instructions.toArray())if(n instanceof MethodInsnNode) {
            MethodInsnNode call=(MethodInsnNode)n;
            if(call.owner.equals("xyz/daikirai/via/modern/ViaModernBubbleColumns")&&call.name.equals("randomDisplay"))calls++;
        }
        require(calls==1,"Existing native liquid mixin calls production particle emitter once");
    }
    private static void nativeWaterLifetime(Grid grid,Event event)throws Exception {
        Class<?> nativeBubble=Class.forName("net.minecraft.client.particle.EntityBubbleFX");
        Constructor<?> ctor=nativeBubble.getDeclaredConstructor(World.class,double.class,double.class,double.class,double.class,double.class,double.class);
        ctor.setAccessible(true);EntityFX bubble=(EntityFX)ctor.newInstance(grid,event.x,event.y,event.z,0D,event.dy,0D);
        bubble.noClip=true;require(!bubble.isDead,"Real native particle constructs alive in water");
        bubble.onUpdate();require(!bubble.isDead,"Real native WATER_BUBBLE survives translated water on its first update");
    }
    public static final class Fixture {
        public static ViaSession currentSession(){return session;}
        public static boolean active(UserConnection user){return ViaBubbleColumnProtocol.active(user);}
        public static int at(BlockPos pos){return ViaBubbleColumnProtocol.storage(session.user).get(pos.getX(),pos.getY(),pos.getZ());}
        public static int state(BlockPos pos){Integer state=SOURCE.get(pos);return state==null?-1:state;}
    }
    public static final class Grid extends World {
        List<Event> events;
        private Grid(){super(null,null,null,null,true);}
        @Override protected IChunkProvider createChunkProvider(){return null;}
        @Override protected int getRenderDistanceChunks(){return 8;}
        @Override public IBlockState getBlockState(BlockPos pos){return Blocks.water.getDefaultState();}
        @Override public void spawnParticle(EnumParticleTypes kind,double x,double y,double z,double dx,double dy,double dz,int...args){events.add(new Event(kind,x,y,z,dy));}
    }
    private static final class Event {
        final EnumParticleTypes kind;final double x,y,z,dy;
        Event(EnumParticleTypes k,double x,double y,double z,double dy){kind=k;this.x=x;this.y=y;this.z=z;this.dy=dy;}
    }
    /** Redirects only live-client world/session lookup; real protocol storage and gates remain in use. */
    private static final class ProductionLoader extends ClassLoader {
        final boolean oldGate;
        ProductionLoader(boolean old){super(ViaBubbleColumnVisualCheck.class.getClassLoader());oldGate=old;}
        @Override protected Class<?> loadClass(String name,boolean resolve)throws ClassNotFoundException {
            if(!name.startsWith("xyz.daikirai.via.modern.ViaModernBubbleColumns"))return super.loadClass(name,resolve);
            Class<?> loaded=findLoadedClass(name);if(loaded!=null)return loaded;
            try {
                ClassNode node=read(name.replace('.','/'));
                for(MethodNode method:node.methods)for(AbstractInsnNode n:method.instructions.toArray())if(n instanceof MethodInsnNode) {
                    MethodInsnNode call=(MethodInsnNode)n;
                    if(call.owner.equals("xyz/daikirai/via/modern/ViaClient")&&call.name.equals("currentSession")
                            ||call.owner.equals("xyz/daikirai/via/modern/ViaModernWorldProtocol")&&call.name.equals("state")
                            ||call.owner.equals("xyz/daikirai/via/modern/ViaBubbleColumnProtocol")&&(call.name.equals("at")||call.name.equals("active")))
                        call.owner=Fixture.class.getName().replace('.','/');
                    if(oldGate&&method.name.equals("randomDisplay")&&call.owner.equals("xyz/daikirai/via/modern/ViaNativePlayerState")&&call.name.equals("usesModernTerrainPhysics"))
                        call.name="usesModernCollisionShapes";
                }
                ClassWriter writer=new ClassWriter(0);node.accept(writer);byte[] bytes=writer.toByteArray();
                loaded=defineClass(name,bytes,0,bytes.length);if(resolve)resolveClass(loaded);return loaded;
            }catch(Exception failure){throw new ClassNotFoundException(name,failure);}
        }
    }
    private static ClassNode read(String name)throws Exception {
        try(InputStream in=ViaBubbleColumnVisualCheck.class.getClassLoader().getResourceAsStream(name+".class")) {
            if(in==null)throw new AssertionError("Missing class "+name);ClassNode node=new ClassNode();new ClassReader(in).accept(node,0);return node;
        }
    }
    private static Unsafe unsafe()throws Exception {Field f=Unsafe.class.getDeclaredField("theUnsafe");f.setAccessible(true);return (Unsafe)f.get(null);}
    private static void require(boolean condition,String message){assertions++;if(!condition)throw new AssertionError(message);}
}
