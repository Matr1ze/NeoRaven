package xyz.daikirai.via.modern;

import java.io.*;
import java.lang.reflect.*;
import java.nio.file.*;
import java.security.Permission;
import java.util.*;
import com.viaversion.viabackwards.protocol.v26_3to26_2.Protocol26_3To26_2;
import com.viaversion.viaversion.api.Via;
import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.data.ParticleMappings;
import com.viaversion.viaversion.api.minecraft.chunks.*;
import com.viaversion.viaversion.api.minecraft.Particle;
import com.viaversion.viaversion.api.type.Types;
import com.viaversion.viaversion.protocols.v1_8to1_9.packet.ServerboundPackets1_8;
import com.viaversion.viaversion.protocols.v26_2to26_3.packet.*;
import io.netty.buffer.*;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.entity.player.PlayerCapabilities;
import net.minecraft.init.Bootstrap;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.PacketBuffer;
import net.minecraft.network.play.client.C14PacketTabComplete;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
import sun.misc.Unsafe;

/** Real native chat codecs, vanilla 26.3-generated entity packets, and landing-handler replay. */
public final class ViaModernExpansionCheck implements Opcodes {
    private static int assertions;
    public static void main(String[]args)throws Exception{
        System.setSecurityManager(new SecurityManager(){public void checkPermission(Permission p){}public void checkConnect(String h,int p){throw new SecurityException("No sockets");}public void checkListen(int p){throw new SecurityException("No sockets");}});
        int exit=0;
        try{
            Field boot=Bootstrap.class.getDeclaredField("alreadyRegistered");boot.setAccessible(true);boot.setBoolean(null,true);net.minecraft.block.Block.registerBlocks();net.minecraft.item.Item.registerItems();
            ViaClient.load(new File(args[0]),"modern-expansion-check");require(ViaClient.ready(),"Via ready: "+ViaClient.problem());particles();
            Class<?> fixture=Class.forName("xyz.daikirai.via.modern.ViaMovementOrderCheck$Fixture");Constructor<?> ctor=fixture.getDeclaredConstructor();ctor.setAccessible(true);Object replay=ctor.newInstance();
            Field uf=fixture.getDeclaredField("user"),cf=fixture.getDeclaredField("channel");uf.setAccessible(true);cf.setAccessible(true);Method close=fixture.getDeclaredMethod("close");close.setAccessible(true);
            try{UserConnection user=(UserConnection)uf.get(replay);EmbeddedChannel channel=(EmbeddedChannel)cf.get(replay);chat(channel);entities(user,channel,Paths.get(args[1]));world(user,channel,Paths.get(args[1]));flightEffects(user,channel);landing(user);}
            finally{close.invoke(replay);}
            boost();
            System.out.println("PASS ViaModernExpansionCheck ("+assertions+" assertions; actual native chat and vanilla 26.3 payloads; native landing replay; no sockets opened)");
        }catch(Throwable t){t.printStackTrace();exit=1;}System.exit(exit);
    }
    private static void particles(){
        Protocol26_3To26_2 protocol=Via.getManager().getProtocolManager().getProtocol(Protocol26_3To26_2.class);
        require(protocol!=null,"26.3 particle downgrade edge is registered");
        ParticleMappings mappings=protocol.getMappingData().getParticleMappings();require(mappings!=null,"26.3 particle registry is available");
        int checked=0;
        for(int id=0;id<mappings.size();id++){
            String source=mappings.identifier(id);if(source==null)continue;
            String fallback=ViaModernParticleFallbacks.fallback(source);int fallbackId=mappings.id(fallback);
            require(fallbackId>=0,"Legacy visual fallback exists for modern particle "+source+": "+fallback);
            int mapped=mappings.getNewId(fallbackId);
            require(mapped>=0&&mappings.mappedIdentifier(mapped)!=null,"Fallback crosses the 26.3-to-26.2 edge: "+fallback);
            checked++;
        }
        require(checked>50,"Modern particle registry fully enumerated");
        int sourceId=mappings.id("minecraft:gust");if(sourceId<0)sourceId=mappings.id("minecraft:leaf_litter");
        require(sourceId>=0,"New modern particle available for fallback fixture");
        int previous=mappings.getNewId(sourceId);Particle particle=new Particle(sourceId);particle.add(Types.INT,Integer.valueOf(0x123456));
        try{
            mappings.setNewId(sourceId,-1);
            String fallback=ViaModernParticleFallbacks.rewriteUnmapped(mappings,particle);
            require(fallback!=null&&particle.id()==mappings.id(fallback),"Unmapped modern particle is replaced before the downgrade handler");
            require(particle.getArguments().isEmpty(),"Payload-only data is removed when using a payload-free fallback");
        }finally{mappings.setNewId(sourceId,previous);}
    }
    private static void chat(EmbeddedChannel channel)throws Exception{
        for(String text:new String[]{"/he","/tell player ","/测试"}){
            ByteBuf b=Unpooled.buffer();PacketBuffer nativePacket=new PacketBuffer(b);nativePacket.writeVarIntToBuffer(ServerboundPackets1_8.COMMAND_SUGGESTION.getId());new C14PacketTabComplete(text,null).writePacketData(nativePacket);
            channel.writeOutbound(b);channel.runPendingTasks();Object out=channel.readOutbound();require(out instanceof ByteBuf,"Native tab completion produces modern packet");ByteBuf wire=(ByteBuf)out;
            try{require(Types.VAR_INT.readPrimitive(wire)==ServerboundPackets26_3.COMMAND_SUGGESTION.getId(),"Exact modern suggestion packet type");Types.VAR_INT.readPrimitive(wire);String input=Types.STRING.read(wire);require(input.equals(text)||input.equals(text.substring(1)),"Command input survives actual complete codec: "+input);require(!wire.isReadable(),"No spurious entity/action fields appended to command");}finally{wire.release();}
            require(channel.readOutbound()==null,"One suggestion request emits one packet");
        }
        ByteBuf command=Unpooled.buffer();PacketBuffer buf=new PacketBuffer(command);buf.writeVarIntToBuffer(ServerboundPackets1_8.PLAYER_COMMAND.getId());buf.writeVarIntToBuffer(1);buf.writeVarIntToBuffer(3);buf.writeVarIntToBuffer(0);
        channel.writeOutbound(command);channel.runPendingTasks();ByteBuf wire=(ByteBuf)channel.readOutbound();
        try{require(Types.VAR_INT.readPrimitive(wire)==ServerboundPackets26_3.PLAYER_COMMAND.getId(),"Native PLAYER_COMMAND mapping remains separate from tab completion");}finally{wire.release();}
    }
    private static void receive(EmbeddedChannel channel,Path fixtures,String file,ClientboundPackets26_3 type)throws Exception{
        ByteBuf packet=Unpooled.buffer();Types.VAR_INT.writePrimitive(packet,type.getId());packet.writeBytes(Files.readAllBytes(fixtures.resolve(file+".bin")));
        try{channel.writeInbound(packet);}catch(Exception e){boolean cancel=false;for(Throwable t=e;t!=null;t=t.getCause())if(t instanceof com.viaversion.viaversion.exception.CancelCodecException)cancel=true;if(!cancel)throw e;}
        channel.runPendingTasks();Object value;while((value=channel.readInbound())!=null)if(value instanceof ByteBuf)((ByteBuf)value).release();
    }
    private static void entities(UserConnection user,EmbeddedChannel channel,Path fixtures)throws Exception{
        receive(channel,fixtures,"wind_spawn",ClientboundPackets26_3.ADD_ENTITY);
        ViaModernEntityProtocol.Visual wind=ViaModernEntityProtocol.storage(user).entities.get(9001);
        require(wind!=null&&wind.kind.equals("wind_charge"),"Wind charge keeps true source identity before replacement");
        receive(channel,fixtures,"rocket_spawn",ClientboundPackets26_3.ADD_ENTITY);
        receive(channel,fixtures,"rocket_attach",ClientboundPackets26_3.SET_ENTITY_DATA);
        ViaModernEntityProtocol.Visual rocket=ViaModernEntityProtocol.storage(user).entities.get(9002);
        require(rocket!=null&&rocket.kind.equals("firework_rocket")&&rocket.attached==1,"Actual vanilla firework attachment metadata binds boost to correct entity");
        receive(channel,fixtures,"rocket_detach",ClientboundPackets26_3.SET_ENTITY_DATA);
        require(rocket.attached<0,"Absent optional attachment immediately detaches a firework");
        receive(channel,fixtures,"rocket_attach",ClientboundPackets26_3.SET_ENTITY_DATA);
        require(rocket.attached==1,"A subsequent attachment updates the existing firework visual");
        receive(channel,fixtures,"stop_gliding",ClientboundPackets26_3.SET_ENTITY_DATA);
        receive(channel,fixtures,"remove_entities",ClientboundPackets26_3.REMOVE_ENTITIES);
        require(!ViaModernEntityProtocol.storage(user).entities.containsKey(9001)&&!ViaModernEntityProtocol.storage(user).entities.containsKey(9002),"Removal clears rocket and projectile state");
    }
    private static void flightEffects(UserConnection user,EmbeddedChannel channel)throws Exception{
        Object world=new Object();ViaModernEntityProtocol.Storage state=ViaModernEntityProtocol.storage(user);
        while(state.pendingEffects.peek()!=null)state.applyEffect(state.pendingEffects.peek(),world);
        for(int effect:new int[]{24,27}) {
            ByteBuf packet=Unpooled.buffer();Types.VAR_INT.writePrimitive(packet,ClientboundPackets26_3.UPDATE_MOB_EFFECT.getId());
            Types.VAR_INT.writePrimitive(packet,1);Types.VAR_INT.writePrimitive(packet,effect);
            Types.VAR_INT.writePrimitive(packet,0);Types.VAR_INT.writePrimitive(packet,1200);packet.writeByte(0);
            receiveEffect(channel,packet);
            require(!ViaModernEntityProtocol.hasFlightEffect(user,1,effect==24?1:2,world),"Netty decoding cannot publish movement effects ahead of main-thread dispatch");
            ViaModernEntityProtocol.EffectUpdate update=state.pendingEffects.peek();require(update!=null,"Source packet enqueues immutable main-thread publication");state.applyEffect(update,world);
            require(ViaModernEntityProtocol.hasFlightEffect(user,1,effect==24?1:2,world),"Queued modern-only flight effect survives full downgrade: "+effect);
        }
        ByteBuf packet=Unpooled.buffer();Types.VAR_INT.writePrimitive(packet,ClientboundPackets26_3.REMOVE_MOB_EFFECT.getId());
        Types.VAR_INT.writePrimitive(packet,1);Types.VAR_INT.writePrimitive(packet,24);receiveEffect(channel,packet);
        require(ViaModernEntityProtocol.hasFlightEffect(user,1,1,world),"Removal also waits for main-thread publication");
        state.applyEffect(state.pendingEffects.peek(),world);
        require(!ViaModernEntityProtocol.hasFlightEffect(user,1,1,world)&&ViaModernEntityProtocol.hasFlightEffect(user,1,2,world),"Removing levitation preserves independent slow falling");
        Object otherWorld=new Object();require(!ViaModernEntityProtocol.hasFlightEffect(user,1,2,otherWorld),"Published effects cannot cross native world identity");
        ViaModernEntityProtocol.EffectUpdate stale=state.effect(1,24,true),reset=state.resetEffects();
        state.applyEffect(reset,world);state.applyEffect(stale,world);
        require(!ViaModernEntityProtocol.hasFlightEffect(user,1,3,world),"World epoch rejects old queued effects and clears published state");
        state.applyEffect(state.effect(1,27,true),otherWorld);
        require(ViaModernEntityProtocol.hasFlightEffect(user,1,2,otherWorld),"New generation binds effects after the native world change");
        state.applyEffect(state.resetEffects(),otherWorld);
    }
    private static void receiveEffect(EmbeddedChannel channel,ByteBuf packet)throws Exception{
        try{channel.writeInbound(packet);}catch(Exception e){boolean cancel=false;for(Throwable t=e;t!=null;t=t.getCause())if(t instanceof com.viaversion.viaversion.exception.CancelCodecException)cancel=true;if(!cancel)throw e;}
        channel.runPendingTasks();Object value;while((value=channel.readInbound())!=null)if(value instanceof ByteBuf)((ByteBuf)value).release();
    }
    private static void world(UserConnection user,EmbeddedChannel channel,Path fixtures)throws Exception{
        receive(channel,fixtures,"block_cherry",ClientboundPackets26_3.BLOCK_UPDATE);
        ViaModernWorldProtocol.Storage storage=ViaModernWorldProtocol.storage(user);
        int source=storage.get(12,64,-4);require(source>0&&source<35723,"Actual vanilla source block state captured before downgrade");
        storage.set(-17,-63,-31,35722);require(storage.get(-17,-63,-31)==35722,"Signed section coordinates and unsigned 16-bit state IDs preserved");
        storage.set(-17,-63,-31,0);require(storage.get(-17,-63,-31)==0,"Air update removes stale modern visual");
        ChunkSection section=new ChunkSectionImpl();DataPalette palette=new DataPaletteImpl(4096,2);palette.addId(0);section.addPalette(PaletteType.BLOCKS,palette);palette.setIdAt(ChunkSection.index(3,4,5),source);
        Chunk chunk=new Chunk1_21_5(-2,3,new ChunkSection[]{section},new Heightmap[0],Collections.emptyList());ViaModernWorldProtocol.capture(storage,chunk,-4);
        require(storage.get((-2<<4)+3,(-4<<4)+4,(3<<4)+5)==source,"Chunk palette copied at source world section Y");
        palette.setIdAt(ChunkSection.index(3,4,5),0);require(storage.get((-2<<4)+3,(-4<<4)+4,(3<<4)+5)==source,"Later Via palette mutation cannot overwrite captured source visuals");
    }
    private static void landing(UserConnection user)throws Exception{
        String source="xyz/daikirai/via/modern/ViaElytraState",name="xyz/daikirai/via/modern/ElytraLandingReplay";ClassNode node=new ClassNode();
        try(InputStream in=ViaModernExpansionCheck.class.getClassLoader().getResourceAsStream(source+".class")){new ClassReader(in).accept(node,ClassReader.SKIP_FRAMES);}
        node.name=name;
        for(Object o:node.fields)((FieldNode)o).access=ACC_PUBLIC|ACC_STATIC;
        for(Object o:node.methods){MethodNode method=(MethodNode)o;method.access=(method.access&ACC_STATIC)|ACC_PUBLIC;
            for(AbstractInsnNode i:method.instructions.toArray()){
                if(i instanceof FieldInsnNode&&((FieldInsnNode)i).owner.equals(source))((FieldInsnNode)i).owner=name;
                if(i instanceof MethodInsnNode){MethodInsnNode call=(MethodInsnNode)i;if(call.owner.equals(source))call.owner=name;
                    if(call.owner.equals("xyz/daikirai/via/modern/ViaModernEntityProtocol")&&call.name.equals("hasFlightEffect"))call.owner="xyz/daikirai/via/modern/ViaModernExpansionCheck$Probe";
                    if(call.owner.equals("net/minecraft/client/Minecraft")&&call.name.equals("getMinecraft")||call.owner.equals("xyz/daikirai/via/modern/ViaOffhandBridge")&&(call.name.equals("sessionIdentity")||call.name.equals("connection")))call.owner="xyz/daikirai/via/modern/ViaModernExpansionCheck$Probe";
                }
            }
        }
        ClassWriter writer=new ClassWriter(ClassWriter.COMPUTE_FRAMES|ClassWriter.COMPUTE_MAXS);node.accept(writer);Class<?> runtime=new Loader().define(writer.toByteArray());
        Probe.user=user;
        Probe.mc=(Minecraft)unsafe().allocateInstance(Minecraft.class);Probe.mc.theWorld=(WorldClient)unsafe().allocateInstance(WorldClient.class);
        Player player=(Player)unsafe().allocateInstance(Player.class);player.worldObj=Probe.mc.theWorld;player.capabilities=new PlayerCapabilities();player.setEntityId(1);player.floor=true;Probe.mc.thePlayer=player;
        Method flags=runtime.getMethod("flags",EntityPlayerSP.class,int.class,int.class),travel=runtime.getMethod("travel",net.minecraft.entity.EntityLivingBase.class),flying=runtime.getMethod("flying",net.minecraft.entity.player.EntityPlayer.class);
        flags.invoke(null,player,1,128);player.motionY=-.1;
        ((Map<Integer,Integer>)runtime.getField("PENDING").get(null)).put(1,20);
        Method tick=runtime.getMethod("tick");
        for(int i=0;i<60;i++)tick.invoke(null);
        require((Boolean)flying.invoke(null,player),"Delayed metadata does not invent a 20-tick end to vanilla-predicted flight");
        require((Boolean)travel.invoke(null,player)&&player.onGround,"Compiled native flight handler executes touchdown");
        require((Boolean)flying.invoke(null,player),"Touchdown retains server-controlled flight flag until metadata");
        require((Boolean)travel.invoke(null,player),"First grounded tick retains glide drag/pose before authoritative end");
        player.floor=false;player.motionX=.4D;player.motionY=-.12D;player.motionZ=.35D;
        for(int i=0;i<240;i++) {
            player.rotationPitch=(float)(Math.sin(i*.03D)*70D);player.rotationYaw=i*2.5F;
            ViaElytraPhysics.Vector expected=ViaElytraPhysics.movement(
                    new ViaElytraPhysics.Vector(player.motionX,player.motionY,player.motionZ),
                    ViaElytraPhysics.look(player.rotationPitch,player.rotationYaw),player.rotationPitch,.08D);
            double beforeX=player.posX,beforeY=player.posY,beforeZ=player.posZ;
            require((Boolean)travel.invoke(null,player),"Normal glide remains on flight integration");
            require(player.motionX==expected.x&&player.motionY==expected.y&&player.motionZ==expected.z,
                    "Native travel retains exact official glide velocity without a walking-drag pass");
            require(player.posX==beforeX+expected.x&&player.posY==beforeY+expected.y&&player.posZ==beforeZ+expected.z,
                    "Normal glide commits the official movement once per tick");
        }
        ViaModernEntityProtocol.storage(user).applyEffect(ViaModernEntityProtocol.storage(user).effect(1,27,true),player.worldObj);
        for(double vertical:new double[]{-.3D,0D,.3D}) {
            player.motionX=.45D;player.motionY=vertical;player.motionZ=-.25D;
            ViaElytraPhysics.Vector expected=ViaElytraPhysics.movement(new ViaElytraPhysics.Vector(player.motionX,vertical,player.motionZ),
                    ViaElytraPhysics.look(player.rotationPitch,player.rotationYaw),player.rotationPitch,vertical<=0D?.01D:.08D);
            travel.invoke(null,player);
            require(player.motionX==expected.x&&player.motionY==expected.y&&player.motionZ==expected.z,"Full native flight applies preserved slow-falling gravity only while descending");
        }
        ViaModernEntityProtocol.storage(user).applyEffect(ViaModernEntityProtocol.storage(user).effect(1,27,false),player.worldObj);
        require(terrainSpeedFactor(player,runtime)==1F,"Fall-flying bypasses honey/soul-sand speed factor before world block lookup");
        flags.invoke(null,player,1,0);require(!(Boolean)flying.invoke(null,player),"Authoritative landing immediately clears flight");
        player.capabilities.isFlying=true;
        require(ViaTerrainSupport.speedFactor(player)==1F,"Creative flight bypasses honey/soul-sand speed factor before world block lookup");
        player.capabilities.isFlying=false;
        player.chest=new ItemStack(net.minecraft.init.Items.leather_chestplate);NBTTagCompound tag=new NBTTagCompound();tag.setInteger("VR|Protocol1_9To1_8|id",443);player.chest.setTagCompound(tag);
        Method canStart=runtime.getMethod("canStart",EntityPlayerSP.class);
        require((Boolean)canStart.invoke(null,player),"Ordinary airborne usable wings can start");
        ViaModernEntityProtocol.storage(user).applyEffect(ViaModernEntityProtocol.storage(user).effect(1,24,true),player.worldObj);
        require(!(Boolean)canStart.invoke(null,player),"Preserved levitation prevents an invalid predicted start");
        ViaModernEntityProtocol.storage(user).applyEffect(ViaModernEntityProtocol.storage(user).effect(1,24,false),player.worldObj);
        require((Boolean)canStart.invoke(null,player),"Server effect removal restores ordinary flight start");
        ((Map<Integer,Integer>)runtime.getField("PENDING").get(null)).put(1,20);flags.invoke(null,player,1,0);
        require(!((Map<?,?>)runtime.getField("PENDING").get(null)).containsKey(1),"Server rejection overrides pending prediction immediately");
    }
    private static float terrainSpeedFactor(Player player,Class<?> flightRuntime)throws Exception {
        ClassNode source=new ClassNode();
        try(InputStream in=ViaModernExpansionCheck.class.getClassLoader().getResourceAsStream("xyz/daikirai/via/modern/ViaTerrainSupport.class")){new ClassReader(in).accept(source,ClassReader.SKIP_FRAMES);}
        MethodNode target=null;for(Object value:source.methods)if(((MethodNode)value).name.equals("speedFactor"))target=(MethodNode)value;
        require(target!=null,"Use compiled terrain speed-factor function");
        for(AbstractInsnNode i:target.instructions.toArray())if(i instanceof MethodInsnNode) {
            MethodInsnNode call=(MethodInsnNode)i;
            if(call.owner.equals("xyz/daikirai/via/modern/ViaElytraState"))call.owner=flightRuntime.getName().replace('.','/');
        }
        ClassWriter writer=new ClassWriter(ClassWriter.COMPUTE_FRAMES|ClassWriter.COMPUTE_MAXS);
        writer.visit(V1_8,ACC_PUBLIC,"xyz/daikirai/via/modern/ElytraTerrainReplay",null,"java/lang/Object",null);target.accept(writer);writer.visitEnd();
        return(Float)new Loader(flightRuntime.getClassLoader()).define(writer.toByteArray()).getMethod("speedFactor",net.minecraft.entity.Entity.class).invoke(null,player);
    }
    private static void boost(){
        ViaElytraPhysics.Vector boost=ViaModernEntityProtocol.rocketBoost(new ViaElytraPhysics.Vector(0,0,0),new ViaElytraPhysics.Vector(0,0,1));
        require(boost.x==0&&boost.y==0&&boost.z==.85D,"Vanilla attached-rocket initial boost");
        Random random=new Random(263);for(int i=0;i<1000;i++){
            ViaElytraPhysics.Vector m=new ViaElytraPhysics.Vector(random.nextDouble(),random.nextDouble(),random.nextDouble()),look=ViaElytraPhysics.look(random.nextFloat()*180-90,random.nextFloat()*360);
            ViaElytraPhysics.Vector actual=ViaModernEntityProtocol.rocketBoost(m,look);
            require(actual.x==m.x+(look.x*.1+(look.x*1.5-m.x)*.5)&&actual.y==m.y+(look.y*.1+(look.y*1.5-m.y)*.5)&&actual.z==m.z+(look.z*.1+(look.z*1.5-m.z)*.5),"Exact captured vanilla boost expression");
        }
    }
    public static final class Probe {static Minecraft mc;static UserConnection user;public static Minecraft getMinecraft(){return mc;}public static Object sessionIdentity(){return Probe.class;}public static UserConnection connection(){return user;}public static boolean hasFlightEffect(UserConnection user,int entity,int mask,Object world){return ViaModernEntityProtocol.hasFlightEffect(user,entity,mask,world);}}
    public static class Player extends ViaOffhandRenderCheck.Player {boolean floor;ItemStack chest;@Override public ItemStack getCurrentArmor(int slot){return chest;}@Override public boolean isInWater(){return false;}@Override public boolean isInLava(){return false;}@Override public boolean isOnLadder(){return false;}@Override public void moveEntity(double x,double y,double z){posX+=x;posY+=y;posZ+=z;onGround=floor;}}
    private static final class Loader extends ClassLoader {Loader(){super(ViaModernExpansionCheck.class.getClassLoader());}Loader(ClassLoader parent){super(parent);}Class<?> define(byte[] bytes){return defineClass(null,bytes,0,bytes.length);}}
    private static Unsafe unsafe()throws Exception{Field f=Unsafe.class.getDeclaredField("theUnsafe");f.setAccessible(true);return(Unsafe)f.get(null);}
    private static void require(boolean ok,String text){assertions++;if(!ok)throw new AssertionError(text);}
}
