package xyz.daikirai.via.modern;

import xyz.daikirai.mixin.via.client.PlayerControllerMPOffhandAccessor;
import com.viaversion.viaversion.api.Via;
import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.data.entity.EntityTracker;
import com.viaversion.viaversion.api.minecraft.item.Item;
import com.viaversion.viaversion.api.minecraft.item.StructuredItem;
import com.viaversion.viaversion.api.protocol.ProtocolPathEntry;
import com.viaversion.viaversion.api.protocol.packet.State;
import com.viaversion.viaversion.api.protocol.version.ProtocolVersion;
import com.viaversion.viaversion.api.type.Types;
import com.viaversion.viaversion.protocols.v26_2to26_3.packet.ServerboundPackets26_3;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.Channel;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.ISound;
import net.minecraft.client.audio.SoundHandler;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.multiplayer.PlayerControllerMP;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.entity.player.PlayerCapabilities;
import net.minecraft.init.Blocks;
import net.minecraft.init.Bootstrap;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.network.EnumPacketDirection;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.Packet;
import net.minecraft.network.PacketBuffer;
import net.minecraft.network.play.client.*;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
import sun.misc.Unsafe;
import java.io.*;
import java.lang.reflect.*;
import java.security.Permission;
import java.util.*;
import java.util.zip.ZipFile;

/** Actual native click/hold bytecode, compiled Mixin bodies and real 47 -> 777 channel replay. */
public final class ViaSpearAttackCheck implements Opcodes {
    private static final String TEST="xyz/daikirai/via/modern/ViaSpearAttackCheck";
    private static final String MC="net/minecraft/client/Minecraft";
    private static final String REPLAY="xyz/daikirai/via/modern/SpearClickNativeReplay";
    private static final String MIXIN="xyz/daikirai/mixin/via/client/MixinMinecraftAttackVia";
    private static int assertions,animations;
    public static boolean spectator,using;
    public static Sounds sounds;
    public static final int[] switchMap=new int[MovingObjectPosition.MovingObjectType.values().length];
    private static final int[] oracleTicks=new int[7];
    static { switchMap[MovingObjectPosition.MovingObjectType.ENTITY.ordinal()]=1;switchMap[MovingObjectPosition.MovingObjectType.BLOCK.ordinal()]=2;switchMap[MovingObjectPosition.MovingObjectType.MISS.ordinal()]=3; }
    private static Object fixture;
    private static Method queue;
    private static EmbeddedChannel channel;
    private static final List<Packet<?>> nativePackets=new ArrayList<Packet<?>>();

    public static void main(String[] args) {
        int exit=0;
        try { run(args); } catch(Throwable failure) { failure.printStackTrace();exit=1; }
        System.exit(exit);
    }
    private static void run(String[] args)throws Exception {
        System.setSecurityManager(new SecurityManager(){
            @Override public void checkPermission(Permission p){}
            @Override public void checkConnect(String h,int p){throw new SecurityException("Offline spear replay forbids sockets");}
            @Override public void checkListen(int p){throw new SecurityException("Offline spear replay forbids listening");}
        });
        official(new File(args[1]));
        set(Bootstrap.class,null,"alreadyRegistered",true);net.minecraft.block.Block.registerBlocks();net.minecraft.item.Item.registerItems();
        ViaClient.load(new File(args[0]),"spear-attack-replay");require(ViaClient.ready(),"Real Via bootstrap: "+ViaClient.problem());
        Class<?> f=Class.forName("xyz.daikirai.via.modern.ViaMovementOrderCheck$Fixture");
        Constructor<?> ctor=f.getDeclaredConstructor();ctor.setAccessible(true);fixture=ctor.newInstance();
        queue=f.getDeclaredMethod("queueNative",ByteBuf.class);queue.setAccessible(true);
        Method close=f.getDeclaredMethod("close");close.setAccessible(true);
        channel=(EmbeddedChannel)get(f,fixture,"channel");UserConnection user=(UserConnection)get(f,fixture,"user");
        Class<?> mcType=controllerReplay();Minecraft mc=(Minecraft)unsafe().allocateInstance(mcType);
        Controller controller=(Controller)unsafe().allocateInstance(Controller.class);
        Handler handler=(Handler)unsafe().allocateInstance(Handler.class);Manager manager=(Manager)unsafe().allocateInstance(Manager.class);
        manager.current=channel;handler.manager=manager;
        EntityPlayerSP player=(EntityPlayerSP)unsafe().allocateInstance(playerReplay());
        player.inventory=new InventoryPlayer(player);player.capabilities=new PlayerCapabilities();
        set(EntityPlayerSP.class,player,"sendQueue",handler);set(Minecraft.class,mc,"mcThread",Thread.currentThread());
        World world=(World)unsafe().allocateInstance(World.class);player.worldObj=world;
        mc.thePlayer=player;mc.theWorld=world;mc.playerController=controller;
        sounds=(Sounds)unsafe().allocateInstance(Sounds.class);
        Object previous=get(Minecraft.class,null,"theMinecraft");set(Minecraft.class,null,"theMinecraft",mc);
        try {
            Method click=mcType.getMethod("clickMouse"),hold=mcType.getMethod("sendClickBlockToController",boolean.class);
            Field delay=mcType.getField("leftClickCounter");
            List<ItemStack> spears=spears(user);
            Class<?> baselineType=baselineReplay();Minecraft baseline=(Minecraft)unsafe().allocateInstance(baselineType);
            baseline.thePlayer=player;baseline.theWorld=world;baseline.playerController=controller;
            baseline.objectMouseOver=new MovingObjectPosition(new Vec3(.5,64.5,.5),EnumFacing.UP,new BlockPos(0,64,0));
            player.inventory.mainInventory[0]=spears.get(0);nativePackets.clear();animations=0;
            baselineType.getMethod("clickMouse").invoke(baseline);baselineType.getMethod("sendClickBlockToController",boolean.class).invoke(baseline,true);
            require(controller.starts==1&&controller.damage==1,"Unpatched native spear carrier wrongly reaches bed START and held-damage branches");
            require(animations==1&&nativePackets.size()==1&&nativePackets.get(0) instanceof C0APacketAnimation,"Unpatched click also dispatches the legacy swing which becomes PUNCH");
            channel.runPendingTasks();ViaNativeAttackOrder.finishAttack(user);channel.runPendingTasks();drain();
            controller.starts=0;controller.damage=0;
            for(int material=0;material<spears.size();material++) {
                player.inventory.mainInventory[0]=spears.get(material);
                require(ViaSpearAttack.attackTicks(spears.get(material))==oracleTicks[material],"Minimum attack charge uses official float speed division for material="+material);
                for(int target=0;target<3;target++) {
                    player.ticksExisted+=100;animations=0;nativePackets.clear();sounds.count=0;delay.setInt(mc,0);
                    mc.objectMouseOver=target==0?new MovingObjectPosition(new Vec3(.5,64.5,.5),EnumFacing.UP,new BlockPos(0,64,0)):
                            target==1?new MovingObjectPosition(player,new Vec3(0,64,0)):new MovingObjectPosition(MovingObjectPosition.MovingObjectType.MISS,new Vec3(0,65,0),EnumFacing.DOWN,new BlockPos(0,65,0));
                    int syncs=controller.syncs;click.invoke(mc);
                    takeStab("material="+material+" target="+target);
                    require(controller.syncs==syncs+1,"Selected main slot is synchronized before every stab");
                    require(animations==1&&nativePackets.isEmpty(),"Spear has one local animation and no native attack/dig/animation packet");
                    require(sounds.count==1,"Spear attack predicts one official attack sound");
                    require(!ViaNativeInteractionSwing.clientOnly(player),"Local-only swing scope finishes immediately");
                    require(controller.starts==0&&controller.damage==0&&controller.attacks==0,"Native target dispatch never mines bed or attacks one entity");
                    for(int tick=0;tick<30;tick++)hold.invoke(mc,true);
                    require(channel.readOutbound()==null&&controller.damage==0,"Held spear never continues mining or emits packets");
                    click.invoke(mc);require(channel.readOutbound()==null&&animations==1,"Duplicate click in same tick cannot stab or animate twice");
                    int ticks=ViaSpearAttack.attackTicks(player.getHeldItem());player.ticksExisted+=ticks-1;click.invoke(mc);
                    require(channel.readOutbound()==null&&animations==1,"Spear waits through the tick before its native attack period");
                    player.ticksExisted++;click.invoke(mc);takeStab("cooldown boundary");require(animations==2,"Spear resumes exactly at its attack period");
                    delay.setInt(mc,4);player.ticksExisted+=100;click.invoke(mc);
                    require(channel.readOutbound()==null&&animations==2,"Existing native click-delay guard still runs before spear interception");
                    hold.invoke(mc,false);require(delay.getInt(mc)==0,"Released attack clears native miss delay before spear early return");
                }
            }
            spectator=true;player.ticksExisted+=100;click.invoke(mc);require(channel.readOutbound()==null,"Spectator spear produces no stab");spectator=false;
            using=true;click.invoke(mc);require(channel.readOutbound()==null,"Using item suppresses spear stab");using=false;
            ItemStack spear=spears.get(0);player.inventory.mainInventory[0]=new ItemStack(Items.iron_sword);
            require(!ViaSpearAttack.holding(player)&&!ViaSpearAttack.click(player),"Ordinary swords keep native click ownership");
            mc.objectMouseOver=new MovingObjectPosition(new Vec3(.5,64.5,.5),EnumFacing.UP,new BlockPos(0,64,0));
            delay.setInt(mc,0);click.invoke(mc);hold.invoke(mc,true);
            require(controller.starts==1&&controller.damage==1,"Ordinary sword still reaches real native bed click and hold branches");
            channel.runPendingTasks();drain();nativePackets.clear();
            player.inventory.mainInventory[0]=spear;
            for(ProtocolVersion target:new ProtocolVersion[]{ProtocolVersion.v1_8,ProtocolVersion.v1_21_11,ProtocolVersion.v26_2}) {
                user.getProtocolInfo().setServerProtocolVersion(target);
                require(!ViaSpearAttack.holding(player)&&!ViaSpearAttack.click(player),"Other protocols retain native ownership: "+target);
                ViaSpearAttack.send(user);require(channel.readOutbound()==null,"Other protocols never receive a fabricated STAB");
            }
            user.getProtocolInfo().setServerProtocolVersion(ProtocolVersion.v26_3);
            user.getProtocolInfo().setClientState(State.CONFIGURATION);
            require(!ViaSpearAttack.holding(player),"Configuration state never owns gameplay input");user.getProtocolInfo().setClientState(State.PLAY);
            ItemStack wrong=new ItemStack(Items.apple);wrong.setTagCompound(spear.getTagCompound());player.inventory.mainInventory[0]=wrong;
            require(!ViaSpearAttack.holding(player)&&!ViaSpearAttack.click(player),"Marker on wrong native carrier cannot intercept input");
            require(((List<?>)get(f,fixture,"nativeFailures")).isEmpty(),"Real native writes have no unexpected codec failures");
            System.out.println("ASSUMPTION native click/hold and compiled Mixin bodies execute against headless world/controller sinks; native swing's superclass animation is counted, compiled native swing packet redirect is executed. Real session selectors, item rewriters, STAB helper and channel encoders are used. No game or server was launched.");
            System.out.println("PASS ViaSpearAttackCheck ("+assertions+" assertions; 7 full-chain spear identities; official oracle; real wire STAB; no sockets)");
        } finally {set(Minecraft.class,null,"theMinecraft",previous);close.invoke(fixture);}
    }

    private static List<ItemStack> spears(UserConnection user)throws Exception {
        List<ProtocolPathEntry> path=Via.getManager().getProtocolManager().getProtocolPath(ProtocolVersion.v1_8,ProtocolVersion.v26_3);
        for(EntityTracker tracker:user.getEntityTrackers())tracker.setInstaBuild(true);
        List<ItemStack> result=new ArrayList<ItemStack>();
        for(String material:new String[]{"wooden","stone","copper","iron","golden","diamond","netherite"}) {
            int id=path.get(path.size()-1).protocol().getMappingData().getFullItemMappings().id("minecraft:"+material+"_spear");
            require(id>=0,"Official registry resolves "+material+" spear");Item item=new StructuredItem(id,1);
            for(int i=path.size()-1;i>=0;i--)if(path.get(i).protocol().getItemRewriter()!=null)item=path.get(i).protocol().getItemRewriter().handleItemToClient(user,item);
            ByteBuf data=Unpooled.buffer();try{Types.ITEM1_8.write(data,item);ItemStack stack=new PacketBuffer(data).readItemStackFromBuffer();require(ViaModernItemUsePhysics.isSpear(stack),"Full chain identifies "+material+" spear");result.add(stack);}finally{data.release();}
        }
        return result;
    }
    private static void takeStab(String label)throws Exception {
        channel.runPendingTasks();Object value=channel.readOutbound();require(value instanceof ByteBuf,"Expected STAB: "+label);
        ByteBuf buffer=(ByteBuf)value;try {
            require(Types.VAR_INT.readPrimitive(buffer)==ServerboundPackets26_3.PLAYER_ACTION.getId(),"Exact registered 26.3 PLAYER_ACTION id");
            require(Types.VAR_INT.readPrimitive(buffer)==8,"Spear action is STAB, never START/STOP_DESTROY_BLOCK");
            require(buffer.readLong()==0L&&buffer.readUnsignedByte()==0&&Types.VAR_INT.readPrimitive(buffer)==0,"Official origin/DOWN/sequence-zero payload");
            require(!buffer.isReadable(),"STAB has no illegal trailing payload");
        }finally{buffer.release();}
        require(channel.readOutbound()==null,"No extra PUNCH, ATTACK or mining packet follows STAB");
    }
    private static void drain(){Object value;while((value=channel.readOutbound())!=null)((ByteBuf)value).release();}

    private static void official(File jar)throws Exception {
        try(ZipFile zip=new ZipFile(jar)) {
            ClassNode mc=read(zip.getInputStream(zip.getEntry(MC+".class")));
            MethodNode start=method(mc,"startAttack"),hold=method(mc,"continueAttack");
            MethodInsnNode stab=call(start,"piercingAttack");
            require(stab!=null&&next(stab).getOpcode()==ICONST_1&&next(next(stab)).getOpcode()==IRETURN,"Official startAttack returns before target switch after piercing attack");
            FieldInsnNode piercing=null;for(AbstractInsnNode n:hold.instructions.toArray())if(n instanceof FieldInsnNode&&((FieldInsnNode)n).name.equals("PIERCING_WEAPON"))piercing=(FieldInsnNode)n;
            require(piercing!=null&&hold.instructions.indexOf(piercing)<hold.instructions.indexOf(call(hold,"continueDestroyBlock")),"Official held piercing check precedes block damage");
            MethodNode attack=method(read(zip.getInputStream(zip.getEntry("net/minecraft/client/multiplayer/MultiPlayerGameMode.class"))),"piercingAttack");
            require(call(attack,"ensureHasSentCarriedItem")!=null&&call(attack,"onAttack")!=null&&call(attack,"makeSound")!=null,"Official stab syncs slot, resets attack charge and plays attack sound");
            boolean action=false;for(AbstractInsnNode n:attack.instructions.toArray())if(n instanceof FieldInsnNode&&((FieldInsnNode)n).name.equals("STAB"))action=true;
            require(action&&call(attack,"startDestroyBlock")==null&&call(attack,"attack")==null,"Official spear uses STAB without mining or entity attack dispatch");
            MethodNode items=method(read(zip.getInputStream(zip.getEntry("net/minecraft/world/item/Items.class"))),"<clinit>");
            float[] periods={.65F,.75F,.85F,.95F,.95F,1.05F,1.15F};int index=0;
            for(AbstractInsnNode n:items.instructions.toArray())if(n instanceof MethodInsnNode&&((MethodInsnNode)n).name.equals("spear")) {
                AbstractInsnNode p=n;for(int i=0;i<9;i++)p=previous(p);
                require(p instanceof LdcInsnNode&&Float.valueOf(periods[index]).equals(((LdcInsnNode)p).cst),"Official material stab period "+index);
                // Properties.spear stores float(1/period)-4 as the additive speed modifier.
                // Player tests ticker / float(20D / totalSpeed), so copper needs tick 18.
                float delay=(float)(20D/(double)(1F/periods[index]));
                int ticks=0;while((float)ticks/delay<1F)ticks++;
                oracleTicks[index]=ticks;index++;
            }
            require(index==7,"All seven official spear prototypes checked");
        }
    }

    private static Class<?> controllerReplay()throws Exception {
        ClassNode node=fresh(REPLAY,MC);node.fields.add(new FieldNode(ACC_PUBLIC,"leftClickCounter","I",null,null));
        ClassNode nativeMc=read(MC),mixin=read(MIXIN);
        for(String name:new String[]{"clickMouse","sendClickBlockToController"}) {
            MethodNode m=method(nativeMc,name);m.access=ACC_PUBLIC;remap(m,MC,REPLAY);
            for(AbstractInsnNode n:m.instructions.toArray())if(n instanceof FieldInsnNode) {
                FieldInsnNode field=(FieldInsnNode)n;
                if(field.owner.equals(REPLAY)&&!field.name.equals("leftClickCounter"))field.owner=MC;
                if(field.name.startsWith("$SwitchMap$")){field.owner=TEST;field.name="switchMap";}
            }
            if(name.equals("clickMouse")) {
                MethodInsnNode swing=call(m,"swingItem");require(swing!=null,"Native click has actual swing insertion point");
                m.instructions.insertBefore(previous(previous(swing)),callback("boop$modernSpearAttack",false));
            } else m.instructions.insert(callback("boop$modernSpearHold",true));
            node.methods.add(m);
        }
        for(String name:new String[]{"boop$modernSpearAttack","boop$modernSpearHold"}) {
            MethodNode m=method(mixin,name);AnnotationNode inject=annotation(m.visibleAnnotations,"/Inject;");
            require(Boolean.TRUE.equals(value(inject,"cancellable")),"Compiled spear hook is cancellable: "+name);
            AnnotationNode at=(AnnotationNode)((List<?>)value(inject,"at")).get(0);
            require(name.endsWith("Attack")?String.valueOf(value(at,"target")).endsWith("EntityPlayerSP;swingItem()V"):"HEAD".equals(value(at,"value")),"Compiled injection selects exact native site");
            m.visibleAnnotations=null;m.invisibleAnnotations=null;remap(m,MIXIN,REPLAY);node.methods.add(m);
        }
        MethodNode sound=new MethodNode(ACC_PUBLIC,"getSoundHandler","()Lnet/minecraft/client/audio/SoundHandler;",null,null);
        sound.instructions.add(new FieldInsnNode(GETSTATIC,TEST,"sounds","L"+TEST+"$Sounds;"));sound.instructions.add(new InsnNode(ARETURN));node.methods.add(sound);
        return define(node);
    }
    private static Class<?> baselineReplay()throws Exception {
        String name=REPLAY+"Baseline";ClassNode node=fresh(name,MC);node.fields.add(new FieldNode(ACC_PUBLIC,"leftClickCounter","I",null,null));
        ClassNode source=read(MC);
        for(String method:new String[]{"clickMouse","sendClickBlockToController"}) {
            MethodNode m=method(source,method);m.access=ACC_PUBLIC;
            for(AbstractInsnNode n:m.instructions.toArray())if(n instanceof FieldInsnNode) {
                FieldInsnNode f=(FieldInsnNode)n;
                if(f.owner.equals(MC)&&f.name.equals("leftClickCounter"))f.owner=name;
                if(f.name.startsWith("$SwitchMap$")){f.owner=TEST;f.name="switchMap";}
            }
            node.methods.add(m);
        }
        return define(node);
    }
    private static InsnList callback(String handler,boolean hold) {
        String cb="org/spongepowered/asm/mixin/injection/callback/CallbackInfo";int local=hold?2:1;InsnList out=new InsnList();
        out.add(new TypeInsnNode(NEW,cb));out.add(new InsnNode(DUP));out.add(new LdcInsnNode(handler));out.add(new InsnNode(ICONST_1));out.add(new MethodInsnNode(INVOKESPECIAL,cb,"<init>","(Ljava/lang/String;Z)V",false));out.add(new VarInsnNode(ASTORE,local));
        out.add(new VarInsnNode(ALOAD,0));if(hold)out.add(new VarInsnNode(ILOAD,1));out.add(new VarInsnNode(ALOAD,local));out.add(new MethodInsnNode(INVOKESPECIAL,REPLAY,handler,hold?"(ZL"+cb+";)V":"(L"+cb+";)V",false));
        out.add(new VarInsnNode(ALOAD,local));out.add(new MethodInsnNode(INVOKEVIRTUAL,cb,"isCancelled","()Z",false));LabelNode next=new LabelNode();out.add(new JumpInsnNode(IFEQ,next));out.add(new InsnNode(RETURN));out.add(next);return out;
    }
    private static Class<?> playerReplay()throws Exception {
        String name="xyz/daikirai/via/modern/SpearNativeSwingReplay";ClassNode node=fresh(name,"net/minecraft/client/entity/EntityPlayerSP");
        MethodNode swing=method(read("net/minecraft/client/entity/EntityPlayerSP"),"swingItem");
        MethodNode dispatch=method(read("xyz/daikirai/mixin/via/client/MixinEntityPlayerSPInteractionVia"),"boop$sendNativeSwing");
        remap(dispatch,"xyz/daikirai/mixin/via/client/MixinEntityPlayerSPInteractionVia",name);dispatch.visibleAnnotations=null;dispatch.invisibleAnnotations=null;node.methods.add(dispatch);
        for(AbstractInsnNode n:swing.instructions.toArray())if(n instanceof MethodInsnNode) {
            MethodInsnNode call=(MethodInsnNode)n;
            if(call.getOpcode()==INVOKESPECIAL&&call.name.equals("swingItem")){call.setOpcode(INVOKESTATIC);call.owner=TEST;call.name="animate";call.desc="(Lnet/minecraft/client/entity/EntityPlayerSP;)V";}
            else if(call.name.equals("addToSendQueue")) {
                InsnList out=new InsnList();out.add(new VarInsnNode(ASTORE,2));out.add(new VarInsnNode(ASTORE,1));out.add(new VarInsnNode(ALOAD,0));out.add(new VarInsnNode(ALOAD,1));out.add(new VarInsnNode(ALOAD,2));out.add(new MethodInsnNode(INVOKESPECIAL,name,dispatch.name,dispatch.desc,false));swing.instructions.insertBefore(n,out);swing.instructions.remove(n);
            }
        }
        node.methods.add(swing);
        for(String method:new String[]{"isSpectator","isUsingItem"}) {MethodNode m=new MethodNode(ACC_PUBLIC,method,"()Z",null,null);m.instructions.add(new FieldInsnNode(GETSTATIC,TEST,method.equals("isSpectator")?"spectator":"using","Z"));m.instructions.add(new InsnNode(IRETURN));node.methods.add(m);}
        return define(node);
    }
    public static void animate(EntityPlayerSP player){animations++;}
    public static final class World extends WorldClient {public World(){super(null,null,0,null,null);}@Override public IBlockState getBlockState(BlockPos pos){return Blocks.bed.getDefaultState();}}
    public static final class Controller extends PlayerControllerMP implements PlayerControllerMPOffhandAccessor {
        int syncs,starts,damage,attacks;public Controller(){super(null,null);}
        @Override public void boop$syncOffhandMainSlot(){syncs++;}
        @Override public boolean clickBlock(BlockPos p,EnumFacing f){starts++;return true;}
        @Override public boolean onPlayerDamageBlock(BlockPos p,EnumFacing f){damage++;return false;}
        @Override public void attackEntity(EntityPlayer p,Entity e){attacks++;}
        @Override public boolean isNotCreative(){return true;}
        @Override public void resetBlockRemoving(){}
    }
    public static final class Sounds extends SoundHandler {int count;public Sounds(){super(null,null);}@Override public void playSound(ISound sound){count++;}}
    public static final class Handler extends NetHandlerPlayClient {
        Manager manager;public Handler(){super(null,null,null,null);}@Override public NetworkManager getNetworkManager(){return manager;}
        @Override public void addToSendQueue(Packet packet){try {nativePackets.add(packet);ByteBuf data=Unpooled.buffer();int id=packet instanceof C0APacketAnimation?0x0A:packet instanceof C02PacketUseEntity?2:packet instanceof C07PacketPlayerDigging?7:9;Types.VAR_INT.writePrimitive(data,id);packet.writePacketData(new PacketBuffer(data));queue.invoke(fixture,data);}catch(Exception e){throw new RuntimeException(e);}}
    }
    public static final class Manager extends NetworkManager {Channel current;public Manager(){super(EnumPacketDirection.CLIENTBOUND);}@Override public Channel channel(){return current;}}
    private static ClassNode fresh(String name,String parent){ClassNode n=new ClassNode();n.version=V1_8;n.access=ACC_PUBLIC|ACC_SUPER;n.name=name;n.superName=parent;return n;}
    private static void remap(MethodNode m,String from,String to){for(AbstractInsnNode n:m.instructions.toArray()){if(n instanceof FieldInsnNode&&((FieldInsnNode)n).owner.equals(from))((FieldInsnNode)n).owner=to;if(n instanceof MethodInsnNode&&((MethodInsnNode)n).owner.equals(from))((MethodInsnNode)n).owner=to;if(n instanceof TypeInsnNode&&((TypeInsnNode)n).desc.equals(from))((TypeInsnNode)n).desc=to;}}
    private static Class<?> define(ClassNode n){ClassWriter w=new ClassWriter(ClassWriter.COMPUTE_MAXS|ClassWriter.COMPUTE_FRAMES);n.accept(w);return new ClassLoader(ViaSpearAttackCheck.class.getClassLoader()){Class<?> make(byte[] bytes){return defineClass(null,bytes,0,bytes.length);}}.make(w.toByteArray());}
    private static ClassNode read(String name)throws Exception{return read(ViaSpearAttackCheck.class.getClassLoader().getResourceAsStream(name+".class"));}
    private static ClassNode read(InputStream in)throws Exception{if(in==null)throw new AssertionError("Missing bytecode");try{ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] part=new byte[8192];int count;while((count=in.read(part))!=-1)out.write(part,0,count);byte[] bytes=out.toByteArray();if((bytes[7]&255)>52){bytes[6]=0;bytes[7]=52;}ClassNode node=new ClassNode();new ClassReader(bytes).accept(node,ClassReader.SKIP_FRAMES);return node;}finally{in.close();}}
    private static MethodNode method(ClassNode owner,String name){for(Object v:owner.methods)if(((MethodNode)v).name.equals(name))return (MethodNode)v;throw new AssertionError("Missing "+name);}
    private static MethodInsnNode call(MethodNode method,String name){for(AbstractInsnNode n:method.instructions.toArray())if(n instanceof MethodInsnNode&&((MethodInsnNode)n).name.equals(name))return (MethodInsnNode)n;return null;}
    private static AbstractInsnNode next(AbstractInsnNode n){do{n=n.getNext();}while(n!=null&&n.getOpcode()<0);return n;}
    private static AbstractInsnNode previous(AbstractInsnNode n){do{n=n.getPrevious();}while(n!=null&&n.getOpcode()<0);return n;}
    private static AnnotationNode annotation(List<?> annotations,String suffix){if(annotations!=null)for(Object v:annotations)if(((AnnotationNode)v).desc.endsWith(suffix))return (AnnotationNode)v;throw new AssertionError("Missing injection annotation");}
    private static Object value(AnnotationNode a,String name){for(int i=0;i<a.values.size();i+=2)if(name.equals(a.values.get(i)))return a.values.get(i+1);return null;}
    private static Object get(Class<?> c,Object o,String n)throws Exception{Field f=c.getDeclaredField(n);f.setAccessible(true);return f.get(o);}
    private static void set(Class<?> c,Object o,String n,Object v)throws Exception{Field f=c.getDeclaredField(n);f.setAccessible(true);f.set(o,v);}
    private static Unsafe unsafe()throws Exception{Field f=Unsafe.class.getDeclaredField("theUnsafe");f.setAccessible(true);return (Unsafe)f.get(null);}
    private static void require(boolean ok,String message){assertions++;if(!ok)throw new AssertionError(message);}
}
