package xyz.daikirai.via.modern;

import boop.boop.event.events.SlowDownEvent;
import boop.boop.event.events.TickEvent;
import boop.boop.event.events.WorldEvent;
import com.mojang.authlib.GameProfile;
import com.viaversion.viabackwards.utils.VelocityUtil;
import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.minecraft.Vector3d;
import com.viaversion.viaversion.api.protocol.packet.State;
import com.viaversion.viaversion.api.protocol.version.ProtocolVersion;
import com.viaversion.viaversion.api.type.Types;
import com.viaversion.viaversion.connection.UserConnectionImpl;
import com.viaversion.viaversion.protocols.v26_2to26_3.packet.ClientboundPackets26_3;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.embedded.EmbeddedChannel;
import me.bush.eventbus.annotation.EventListener;
import me.bush.eventbus.bus.EventBus;
import me.bush.eventbus.event.Event;
import net.minecraft.client.entity.EntityOtherPlayerMP;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.EnumCreatureAttribute;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.attributes.IAttribute;
import net.minecraft.entity.ai.attributes.IAttributeInstance;
import net.minecraft.entity.ai.attributes.ModifiableAttributeInstance;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Bootstrap;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.EnumConnectionState;
import net.minecraft.network.EnumPacketDirection;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.play.server.S12PacketEntityVelocity;
import net.minecraft.stats.StatBase;
import net.minecraft.util.DamageSource;
import net.minecraft.util.MessageDeserializer;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
import sun.misc.Unsafe;

import java.io.File;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.lang.reflect.*;
import java.security.Permission;
import java.util.*;
import java.util.zip.ZipFile;

/** Actual legacy attack-bytecode replay plus the complete 26.3 -> native velocity pipeline. */
public final class ViaModernCombatCheck implements Opcodes {
    private static int assertions;
    private static final String SELECTOR = "xyz/daikirai/via/modern/ViaModernCombatCheck$Probe";

    public static void main(String[] args) throws Exception {
        System.setSecurityManager(new SecurityManager() {
            @Override public void checkPermission(Permission p) { }
            @Override public void checkConnect(String h,int p) { throw new SecurityException("No sockets"); }
            @Override public void checkListen(int p) { throw new SecurityException("No sockets"); }
        });
        int exit=0;
        try {
            Field boot=Bootstrap.class.getDeclaredField("alreadyRegistered");boot.setAccessible(true);boot.setBoolean(null,true);
            net.minecraft.block.Block.registerBlocks();net.minecraft.item.Item.registerItems();
            official(new File(args[0]));
            attacks();
            ViaClient.load(new File(args[1]),"modern-combat-replay");
            require(ViaClient.ready(),"Real Via loaded: "+ViaClient.problem());
            velocities();
            System.out.println("PASS ViaModernCombatCheck ("+assertions+" assertions; automatic Hypixel/26.3/SKYBLOCK, official 26.3 client oracle, actual legacy attack and full motion codec; no sockets opened)");
        } catch(Throwable failure) { failure.printStackTrace();exit=1; }
        System.exit(exit);
    }

    private static void official(File jar) throws Exception {
        try(ZipFile zip=new ZipFile(jar)) {
            ClassNode entity=read(zip.getInputStream(zip.getEntry("net/minecraft/world/entity/Entity.class")));
            MethodNode hurt=method(entity,"hurtClient");
            List<AbstractInsnNode> body=new ArrayList<AbstractInsnNode>();
            for(AbstractInsnNode i:hurt.instructions.toArray())if(i.getOpcode()>=0)body.add(i);
            require(body.size()==2&&body.get(0).getOpcode()==ICONST_0&&body.get(1).getOpcode()==IRETURN,"Official Entity.hurtClient returns false");
            require(calls(method(entity,"hurtOrSimulate"),"hurtClient")==1,"Official local damage simulation dispatches hurtClient");
            for(String name:new String[]{"net/minecraft/world/entity/LivingEntity","net/minecraft/world/entity/player/Player"}) {
                ClassNode n=read(zip.getInputStream(zip.getEntry(name+".class")));
                for(Object v:n.methods)require(!((MethodNode)v).name.equals("hurtClient"),name+" inherits the false client result");
            }
            ClassNode player=read(zip.getInputStream(zip.getEntry("net/minecraft/world/entity/player/Player.class")));
            require(calls(method(player,"attack"),"hurtOrSimulate")==1,"Official attack uses client damage simulation");
            ClassNode listener=read(zip.getInputStream(zip.getEntry("net/minecraft/client/multiplayer/ClientPacketListener.class")));
            require(calls(method(listener,"handleSetEntityMotion"),"lerpMotion")==1,"Official entity motion dispatches lerpMotion");
            MethodNode motion=method(entity,"lerpMotion");
            require(calls(motion,"setDeltaMovement")==1&&calls(motion,"push")==0,"Official entity motion replaces the vector instead of adding it");
        }
    }

    private static void attacks() throws Exception {
        String generated="xyz/daikirai/via/modern/ModernCombatAttackReplay";
        ClassNode replay=fresh(generated,"xyz/daikirai/via/modern/ViaModernCombatCheck$Player");
        ClassNode module=read("boop/boop/module/modules/combat/AttackReduce");
        moduleGate(module);
        MethodNode slowdown=copy(method(module,"onModernAttack"));
        for(AbstractInsnNode i:slowdown.instructions.toArray()) {
            if(i instanceof MethodInsnNode) {
                MethodInsnNode c=(MethodInsnNode)i;
                if(c.owner.equals(module.name)&&c.name.equals("isActive")
                        ||c.owner.equals("boop/boop/module/modules/movement/KeepSprint")
                        ||c.owner.equals("net/minecraft/enchantment/EnchantmentHelper")) c.owner=SELECTOR;
            } else if(i instanceof FieldInsnNode) {
                FieldInsnNode f=(FieldInsnNode)i;
                if(f.owner.equals("boop/boop/Boop")&&f.name.equals("eventBus")) f.owner=SELECTOR;
            }
        }
        replay.methods.add(slowdown);
        ClassNode mixin=read("xyz/daikirai/mixin/via/entity/MixinEntityPlayerKeepSprint");
        MethodNode redirect=method(mixin,"boop$modernClientDamage");
        require((flatten(redirect.invisibleAnnotations)+flatten(redirect.visibleAnnotations)).contains("attackEntityFrom"),"Production redirect targets the actual native damage call");
        redirect.access=ACC_PUBLIC;redirect.visibleAnnotations=redirect.invisibleAnnotations=null;
        for(AbstractInsnNode i:redirect.instructions.toArray())if(i instanceof MethodInsnNode) {
            MethodInsnNode c=(MethodInsnNode)i;
            if(c.owner.equals("xyz/daikirai/via/modern/ViaHooks"))c.owner=SELECTOR;
            if(c.owner.equals(module.name)&&c.name.equals(slowdown.name))c.owner=generated;
        }
        replay.methods.add(redirect);
        MethodNode attack=copy(method(read("net/minecraft/entity/player/EntityPlayer"),"attackTargetEntityWithCurrentItem"));
        for(AbstractInsnNode i:attack.instructions.toArray())if(i instanceof MethodInsnNode) {
            MethodInsnNode c=(MethodInsnNode)i;
            if(c.owner.equals("net/minecraftforge/common/ForgeHooks")||c.owner.equals("net/minecraft/enchantment/EnchantmentHelper"))c.owner=SELECTOR;
            if(c.name.equals("attackEntityFrom")) {
                InsnList s=new InsnList();s.add(new VarInsnNode(FSTORE,25));s.add(new VarInsnNode(ASTORE,24));s.add(new VarInsnNode(ASTORE,23));
                s.add(new VarInsnNode(ALOAD,0));s.add(new VarInsnNode(ALOAD,23));s.add(new VarInsnNode(ALOAD,24));s.add(new VarInsnNode(FLOAD,25));
                s.add(new MethodInsnNode(INVOKEVIRTUAL,generated,redirect.name,redirect.desc,false));attack.instructions.insertBefore(i,s);attack.instructions.remove(i);
            }
        }
        replay.methods.add(attack);Class<?> runtime=define(replay);
        Player player=(Player)unsafe().allocateInstance(runtime);
        player.attribute=new net.minecraft.entity.ai.attributes.ServersideAttributeMap().registerAttribute(SharedMonsterAttributes.attackDamage);player.attribute.setBaseValue(8D);
        player.held=new ItemStack(Items.diamond_sword);NBTTagCompound nbt=new NBTTagCompound();nbt.setInteger("VB|Protocol1_16To1_15_2|id",606);player.held.setTagCompound(nbt);
        Target target=(Target)unsafe().allocateInstance(Target.class);
        SlowdownListener listener=new SlowdownListener();
        Probe.eventBus.subscribe(listener);
        // Run the actual 1.8 attack body with the production redirect and production module helper.
        // Sprint and Knockback are separate gates: strafing/backwards enchanted hits slow as well.
        for(boolean modern:new boolean[]{false,true})for(boolean enabled:new boolean[]{false,true})
                for(boolean sprint:new boolean[]{false,true})for(int knockback:new int[]{0,1})
                for(double x:new double[]{-.31D,0D,.31D})for(double z:new double[]{-.27D,0D,.27D}) {
            Probe.modern=modern;Probe.attackReduce=enabled;Probe.owns=false;Probe.knockback=knockback;
            Probe.events=0;Probe.currentPlayer=player;
            player.sprint=sprint;player.resets=0;player.motionX=x;player.motionY=.15;player.motionZ=z;
            target.hits=target.pushes=0;target.motionX=target.motionY=target.motionZ=0D;
            player.attackTargetEntityWithCurrentItem(target);
            boolean qualifying=sprint||knockback>0;
            boolean reduced=qualifying&&(!modern||enabled);
            require(player.motionX==(reduced?x*.6D:x)&&player.motionZ==(reduced?z*.6D:z),"Toggle restores exactly one legacy .6 multiplier, including sideways/backwards hits");
            require(player.motionY==.15D,"Attack does not change local vertical velocity");
            require(player.sprint==(sprint&&!reduced),"Only a qualifying reduced hit resets local sprint");
            require(player.resets==(reduced?1:0),"Sprint reset happens exactly once per qualifying hit");
            require(target.hits==(modern?0:1)&&target.pushes==(!modern&&qualifying?1:0),"Attack Reduce leaves modern target damage/knockback server-owned and legacy target prediction intact");
            require(Probe.events==(modern&&enabled&&qualifying?1:0),"One slowdown event is posted only for an enabled qualifying modern hit");
        }
        // A real event-bus listener represents KeepSprint owning the final multiplier and sprint.
        // Deliberately include 0, vanilla, partial and full retention to expose a second multiply.
        for(float scale:new float[]{0F,.6F,.85F,1F})for(boolean keepSprint:new boolean[]{false,true})
                for(boolean sprint:new boolean[]{false,true}) {
            Probe.modern=true;Probe.attackReduce=true;Probe.owns=true;Probe.knockback=1;
            Probe.listenerScale=scale;Probe.listenerSprint=keepSprint;Probe.events=0;
            player.sprint=sprint;player.resets=0;player.motionX=-.37D;player.motionY=-.12D;player.motionZ=.29D;
            target.hits=target.pushes=0;
            player.attackTargetEntityWithCurrentItem(target);
            require(player.motionX==-.37D*scale&&player.motionZ==.29D*scale,"KeepSprint listener owns the sole final multiplier without a leading vanilla .6");
            require(player.motionY==-.12D,"KeepSprint compatibility never scales vertical motion");
            require(player.sprint==(sprint&&keepSprint),"SlowDownEvent sprint decision is respected without starting an unwanted sprint");
            require(player.resets==(keepSprint?0:1),"KeepSprint may preserve sprint or request exactly one reset");
            require(Probe.events==1,"KeepSprint receives exactly one slowdown event");
            require(target.hits==0&&target.pushes==0,"KeepSprint compatibility does not restore modern target prediction");
        }
        // Failed/filtered local attack attempts must never become a slowdown opportunity.
        Probe.modern=true;Probe.attackReduce=true;Probe.owns=false;Probe.knockback=1;
        for(int rejected=0;rejected<3;rejected++) {
            Probe.allowAttack=rejected!=0;target.unattackable=rejected==1;target.alreadyHit=rejected==2;
            player.sprint=true;player.resets=0;player.motionX=.3D;player.motionY=.2D;player.motionZ=-.2D;
            target.hits=target.pushes=0;Probe.events=0;
            player.attackTargetEntityWithCurrentItem(target);
            require(player.motionX==.3D&&player.motionZ==-.2D&&player.motionY==.2D&&player.sprint,"Rejected attack leaves local movement and sprint alone");
            require(target.hits==0&&target.pushes==0&&Probe.events==0&&player.resets==0,"Rejected attack never calls target damage, event listeners or sprint reset");
        }
        Probe.allowAttack=true;target.unattackable=target.alreadyHit=false;
        Probe.attackReduce=false;Probe.owns=false;Probe.eventBus.unsubscribe(listener);
    }

    /** Execute production detection and persistent listener bytecode without starting Minecraft. */
    private static void moduleGate(ClassNode module) throws Exception {
        require(!(flatten(module.visibleAnnotations)+flatten(module.invisibleAnnotations)).contains("DefaultEnabled"),"Attack Reduce begins disabled before environment detection");
        String generated="xyz/daikirai/via/modern/AttackReduceGateReplay";
        ClassNode gate=fresh(generated,"xyz/daikirai/via/modern/ViaModernCombatCheck$LifecycleFixture");
        String watcherName=generated+"$AutoActivation";
        gate.fields.add(new FieldNode(ACC_PUBLIC|ACC_STATIC,"INSTANCE","L"+generated+";",null,null));
        gate.fields.add(new FieldNode(ACC_PUBLIC,"autoActivation","L"+watcherName+";",null,null));
        gate.fields.add(new FieldNode(ACC_PUBLIC,"autoActivationRegistered","Z",null,null));
        gate.fields.add(new FieldNode(ACC_PRIVATE|ACC_STATIC,"SKYBLOCK_TITLE","Ljava/util/regex/Pattern;",null,null));
        for(Object value:module.methods) {
            MethodNode source=(MethodNode)value;
            if(source.name.equals("isActive")||source.name.equals("initialize")||source.name.equals("shouldAutoEnable")
                    ||source.name.equals("<clinit>")||source.name.startsWith("access$"))
                gate.methods.add(remapModuleMethod(copy(source),module.name,generated));
        }
        MethodNode environment=new MethodNode(ACC_PRIVATE,"matchesCurrentEnvironment","()Z",null,null);
        environment.instructions.add(new VarInsnNode(ALOAD,0));
        environment.instructions.add(new FieldInsnNode(GETFIELD,generated,"environment","Z"));
        environment.instructions.add(new InsnNode(IRETURN));gate.methods.add(environment);
        ClassNode watcher=read(module.name+"$AutoActivation");watcher.name=watcherName;
        watcher.outerClass=null;watcher.outerMethod=null;watcher.outerMethodDesc=null;watcher.innerClasses.clear();
        require((watcher.access&ACC_PUBLIC)!=0,"AutoActivation is publicly accessible to the default LambdaHandler");
        for(Object value:watcher.fields){FieldNode f=(FieldNode)value;f.desc=f.desc.replace(module.name,generated);}
        List<MethodNode> rewritten=new ArrayList<MethodNode>();
        for(Object value:watcher.methods)rewritten.add(remapModuleMethod(copy((MethodNode)value),module.name,generated));
        watcher.methods.clear();watcher.methods.addAll(rewritten);
        // EventBus's lambda factory must see both generated classes from its own loader.
        Class<?> runtime=defineInContext(gate);
        Class<?> watcherClass=defineInContext(watcher);
        Method predicate=runtime.getMethod("shouldAutoEnable",String.class,boolean.class,boolean.class,String.class);
        for(String version:new String[]{null,"","Auto","26.2","26.3.1","26.3"})
                for(boolean session:new boolean[]{false,true})for(boolean hypixel:new boolean[]{false,true})
                for(String title:new String[]{null,"","BED WARS","SKYBLOCK","§a§lSKYBLOCK","[SkyBlock]","NOTSKYBLOCK","SKYBLOCKISH","SKYBLOCK 2"}) {
            boolean titleMatches="SKYBLOCK".equals(title)||"§a§lSKYBLOCK".equals(title)||"[SkyBlock]".equals(title)||"SKYBLOCK 2".equals(title);
            boolean expected="26.3".equals(version)&&session&&hypixel&&titleMatches;
            require(Boolean.valueOf(expected).equals(predicate.invoke(null,version,session,hypixel,title)),"Automatic Hypixel/26.3/SKYBLOCK predicate requires all four exact conditions and an isolated title token");
        }
        Method check=runtime.getMethod("isActive");
        require(Boolean.FALSE.equals(check.invoke(null)),"Uninitialized Attack Reduce is inactive");
        LifecycleFixture instance=(LifecycleFixture)unsafe().allocateInstance(runtime);
        runtime.getField("INSTANCE").set(null,instance);
        for(boolean enabled:new boolean[]{false,true})for(boolean matches:new boolean[]{false,true}) {
            instance.enabled=enabled;instance.environment=matches;
            require(Boolean.valueOf(enabled&&matches).equals(check.invoke(null)),"isActive immediately rejects a stale enabled flag after environment changes");
        }
        Object listener=watcherClass.getConstructor(runtime).newInstance(instance);
        runtime.getField("autoActivation").set(instance,listener);
        instance.enabled=false;instance.environment=false;
        Method initialize=runtime.getMethod("initialize");initialize.invoke(instance);initialize.invoke(instance);
        require(runtime.getField("autoActivationRegistered").getBoolean(instance),"Initialize registers the permanent automatic watcher");
        require(instance.initializations==2,"Module initialization still invokes the base lifecycle");
        Probe.eventBus.post(new TickEvent());
        require(!instance.enabled&&instance.transitions==0,"Disabled watcher stays subscribed and leaves an unmatched environment disabled");
        instance.environment=true;Probe.eventBus.post(new TickEvent());
        require(instance.enabled&&instance.transitions==1,"Matching automatic Hypixel/26.3/SKYBLOCK environment enables the module through the real default EventBus");
        Probe.eventBus.post(new TickEvent());
        require(instance.enabled&&instance.transitions==1,"Unchanged environment does not repeatedly toggle the module");
        // Independently represent loss of sidebar, changed Via selection and disconnected session.
        for(String lost:new String[]{"sidebar removed","Via version changed","session disconnected"}) {
            instance.environment=false;
            require(Boolean.FALSE.equals(check.invoke(null)),lost+" is rejected before the next automatic tick");
            Probe.eventBus.post(new TickEvent());
            require(!instance.enabled,lost+" automatically closes the module");
            instance.environment=true;Probe.eventBus.post(new TickEvent());
            require(instance.enabled,lost+" can recover because disabling the module did not unsubscribe its watcher");
        }
        int beforeWorld=instance.transitions;
        // loadWorld fires before swapping the old state; even a still-matching old world must clear.
        Probe.eventBus.post(new WorldEvent(null));
        require(!instance.enabled&&instance.transitions==beforeWorld+1,"WorldEvent disables immediately even while the previous world's environment still matches");
        Probe.eventBus.post(new WorldEvent(null));
        require(instance.transitions==beforeWorld+1,"Repeated WorldEvent does not retoggle an already disabled module");
        instance.environment=false;Probe.eventBus.post(new TickEvent());
        require(!instance.enabled,"World teardown remains disabled when the session has gone away");
        instance.environment=true;Probe.eventBus.post(new TickEvent());
        require(instance.enabled,"A later matched world automatically re-enables after WorldEvent cleanup");
        require(instance.saves==0,"Automatic state transitions never write the user's profile");
        Probe.eventBus.unsubscribe(listener);instance.enabled=false;instance.environment=false;
    }

    private static MethodNode remapModuleMethod(MethodNode method,String original,String generated) {
        method.desc=method.desc.replace(original,generated);
        for(AbstractInsnNode i:method.instructions.toArray()) {
            if(i instanceof FieldInsnNode) {
                FieldInsnNode f=(FieldInsnNode)i;f.owner=f.owner.replace(original,generated);f.desc=f.desc.replace(original,generated);
                if(f.owner.equals("boop/boop/Boop")&&f.name.equals("eventBus"))f.owner=SELECTOR;
            } else if(i instanceof MethodInsnNode) {
                MethodInsnNode c=(MethodInsnNode)i;c.owner=c.owner.replace(original,generated);c.desc=c.desc.replace(original,generated);
                if(c.owner.equals("boop/boop/module/Module"))c.owner="xyz/daikirai/via/modern/ViaModernCombatCheck$LifecycleFixture";
            } else if(i instanceof TypeInsnNode) {
                TypeInsnNode t=(TypeInsnNode)i;t.desc=t.desc.replace(original,generated);
            }
        }
        return method;
    }

    private static Class<?> defineInContext(ClassNode node)throws Exception {
        ClassWriter writer=new ClassWriter(ClassWriter.COMPUTE_FRAMES|ClassWriter.COMPUTE_MAXS);node.accept(writer);
        byte[] bytes=writer.toByteArray();
        try {
            Method define=java.lang.invoke.MethodHandles.Lookup.class.getMethod("defineClass",byte[].class);
            return (Class<?>)define.invoke(java.lang.invoke.MethodHandles.lookup(),new Object[]{bytes});
        } catch(NoSuchMethodException java8) {
            Method define=ClassLoader.class.getDeclaredMethod("defineClass",String.class,byte[].class,int.class,int.class);
            define.setAccessible(true);
            return (Class<?>)define.invoke(ViaModernCombatCheck.class.getClassLoader(),node.name.replace('/','.'),bytes,0,bytes.length);
        }
    }

    public static class LifecycleFixture {
        public boolean enabled,environment;public int transitions,saves,initializations;
        public void initialize(){initializations++;}
        public boolean isEnabled(){return enabled;}
        public void setEnableNoSave(boolean active){enabled=active;transitions++;if(!active)Probe.eventBus.unsubscribe(this);}
        public void save(){saves++;throw new AssertionError("Automatic watcher tried to save the user's profile");}
    }
    private static void velocities() throws Exception {
        Class<?> f=Class.forName("xyz.daikirai.via.modern.ViaMovementOrderCheck$Fixture");
        Constructor<?> ctor=f.getDeclaredConstructor();ctor.setAccessible(true);Object fixture=ctor.newInstance();
        Field cf=f.getDeclaredField("channel"),uf=f.getDeclaredField("user");cf.setAccessible(true);uf.setAccessible(true);
        EmbeddedChannel channel=(EmbeddedChannel)cf.get(fixture);UserConnection user=(UserConnection)uf.get(fixture);
        Method close=f.getDeclaredMethod("close");close.setAccessible(true);
        try {
            channel.attr(NetworkManager.attrKeyConnectionState).set(EnumConnectionState.PLAY);
            channel.pipeline().addLast("native-packet-decoder",new MessageDeserializer(EnumPacketDirection.CLIENTBOUND));
            List<S12PacketEntityVelocity> packets=new ArrayList<S12PacketEntityVelocity>();
            List<Vector3d> expected=new ArrayList<Vector3d>();
            for(int i=0;i<24;i++) {
                ByteBuf wire=Unpooled.buffer();Types.VAR_INT.writePrimitive(wire,ClientboundPackets26_3.SET_ENTITY_MOTION.getId());
                Types.VAR_INT.writePrimitive(wire,1+i%2);
                Vector3d input=new Vector3d(i%3==0?8.123456789:(i-.5)*.019173,i%4==0?-6.789123456:.41999999809265137,-.2987654321-i*.000001);
                Types.MOVEMENT_VECTOR.write(wire,input);
                ViaModernVelocityProtocol.Motion source=ViaModernVelocityProtocol.capture(user,wire);expected.add(source.movement);
                require(wire.readerIndex()==0,"Capturing exact movement leaves original frame untouched");
                channel.writeInbound(wire);channel.runPendingTasks();Object nativePacket=channel.readInbound();
                require(nativePacket instanceof S12PacketEntityVelocity,"Actual Via plus native decoder emits a native velocity Packet");
                S12PacketEntityVelocity packet=(S12PacketEntityVelocity)nativePacket;packets.add(packet);
                require(packet.getEntityID()==1+i%2,"Entity id remains attached to each precise packet");
                equal(ViaModernVelocityProtocol.movement(packet,user),source.movement,"Complete codec retains exact decoded 26.3 vector");
                require(packet.getMotionX()==VelocityUtil.toLegacyVelocity(source.movement.x()),"Existing packet listeners still see original legacy-compatible shorts");
                require(channel.readInbound()==null,"One motion packet produces one native packet");
                require(wire.refCnt()==0,"Consumed source frame released");
            }
            // Dropped packets and reordered buffered packets cannot borrow a later packet's vector.
            for(int i=packets.size()-1;i>=0;i--)if(i%3!=0)equal(ViaModernVelocityProtocol.movement(packets.get(i),user),expected.get(i),"Reverse replay and cancellation preserve packet ownership");
            require(ViaModernVelocityProtocol.movement(packets.get(1),new UserConnectionImpl(new EmbeddedChannel(new io.netty.channel.ChannelDuplexHandler()),true))==null,"Different connection rejects stale precise data");
            Field x=S12PacketEntityVelocity.class.getDeclaredField("motionX");x.setAccessible(true);x.setInt(packets.get(2),1234);
            require(ViaModernVelocityProtocol.movement(packets.get(2),user)==null,"A packet listener's changed legacy vector supersedes precise data");
            application(packets.get(4),user,expected.get(4));
            S12PacketEntityVelocity changed=packets.get(2);
            application(changed,user,new Vector3d(changed.getMotionX()/8000D,changed.getMotionY()/8000D,changed.getMotionZ()/8000D));
            S12PacketEntityVelocity nativePacket=new S12PacketEntityVelocity();
            x.setInt(nativePacket,-32736);
            Field y=S12PacketEntityVelocity.class.getDeclaredField("motionY");y.setAccessible(true);y.setInt(nativePacket,32767);
            Field z=S12PacketEntityVelocity.class.getDeclaredField("motionZ");z.setAccessible(true);z.setInt(nativePacket,-1);
            application(nativePacket,user,new Vector3d(-32736/8000D,32767/8000D,-1/8000D));
            UserConnectionImpl legacy=new UserConnectionImpl(new EmbeddedChannel(new io.netty.channel.ChannelDuplexHandler()),true);legacy.getProtocolInfo().setProtocolVersion(ProtocolVersion.v1_8);legacy.getProtocolInfo().setServerProtocolVersion(ProtocolVersion.v1_8);legacy.getProtocolInfo().setClientState(State.PLAY);legacy.getProtocolInfo().setServerState(State.PLAY);
            ByteBuf wire=Unpooled.buffer();Types.VAR_INT.writePrimitive(wire,0x12);
            require(ViaModernVelocityProtocol.capture(legacy,wire)==null,"Native legacy connections never capture modern movement");wire.release();legacy.getChannel().close();
        } finally { close.invoke(fixture); }
    }

    private static void application(S12PacketEntityVelocity packet,UserConnection user,Vector3d expected) throws Exception {
        ClassNode n=fresh("xyz/daikirai/via/modern/ModernCombatVelocityReplay","java/lang/Object");
        MethodNode m=copy(method(read("xyz/daikirai/mixin/via/client/MixinNetHandlerPlayClient"),"boop$applyVelocity"));m.access=ACC_PUBLIC;
        for(AbstractInsnNode i:m.instructions.toArray()) {
            if(i instanceof MethodInsnNode) {
                MethodInsnNode c=(MethodInsnNode)i;
                if(c.owner.equals("xyz/daikirai/via/modern/ViaModernVelocityProtocol")||c.owner.equals("boop/boop/module/modules/combat/Velocity")||c.owner.equals("boop/boop/module/modules/network/KnockbackOptimization"))c.owner=SELECTOR;
            }
        }
        n.methods.add(m);Class<?> runtime=define(n);Object handler=unsafe().allocateInstance(runtime);
        Probe.user=user;Probe.applied=null;
        runtime.getMethod(m.name,Entity.class,double.class,double.class,double.class,S12PacketEntityVelocity.class).invoke(handler,null,packet.getMotionX()/8000D,packet.getMotionY()/8000D,packet.getMotionZ()/8000D,packet);
        equal(Probe.applied,expected,"Actual compiled NetHandler application preserves native decode or packet-owned exact motion");
    }

    public static final class Probe {
        static boolean modern;static int knockback;static UserConnection user;static Vector3d applied;
        static boolean attackReduce,owns,listenerSprint;static boolean allowAttack=true;
        static int events;static float listenerScale;static Player currentPlayer;
        public static final EventBus eventBus=new EventBus();
        public static Object nativeInteractionSessionIdentity(EntityPlayer player){return modern?Probe.class:null;}
        public static boolean isActive(){return attackReduce;}
        public static boolean ownsSlowdown(){return owns;}
        public static boolean onPlayerAttackTarget(EntityPlayer p,Entity e){return allowAttack;}
        public static int getKnockbackModifier(EntityLivingBase p){return knockback;}
        public static float getModifierForCreature(ItemStack s,EnumCreatureAttribute c){return 0F;}
        public static int getFireAspectModifier(EntityLivingBase p){return 0;}
        public static void applyThornEnchantments(EntityLivingBase p,Entity e){}
        public static void applyArthropodEnchantments(EntityLivingBase p,Entity e){}
        public static Vector3d movement(S12PacketEntityVelocity p){return ViaModernVelocityProtocol.movement(p,user);}
        public static void applyIncomingVelocity(Entity e,double x,double y,double z,S12PacketEntityVelocity p){applied=new Vector3d(x,y,z);}
    }
    public static final class SlowdownListener {
        @EventListener
        public void onSlowdown(SlowDownEvent event) {
            Probe.events++;
            if(!Probe.owns)return;
            Probe.currentPlayer.motionX*=Probe.listenerScale;
            Probe.currentPlayer.motionZ*=Probe.listenerScale;
            event.setSlowdown(Probe.listenerScale);
            event.setSprint(Probe.listenerSprint);
        }
    }
    public static class Player extends EntityPlayer {
        boolean sprint;int resets;ItemStack held;IAttributeInstance attribute;
        public Player(){super(null,new GameProfile(new UUID(0,1),"combatReplay"));}
        @Override public boolean isSpectator(){return false;}
        @Override public IAttributeInstance getEntityAttribute(IAttribute a){return attribute;}
        @Override public boolean isSprinting(){return sprint;}
        @Override public void setSprinting(boolean b){sprint=b;if(!b)resets++;}
        @Override public ItemStack getHeldItem(){return held;}
        @Override public ItemStack getCurrentEquippedItem(){return null;}
        @Override public boolean isOnLadder(){return false;}
        @Override public boolean isInWater(){return false;}
        @Override public void addStat(StatBase s,int n){}
        @Override public void addExhaustion(float n){}
        @Override public void setLastAttacker(Entity e){}
    }
    public static class Target extends EntityOtherPlayerMP {
        int hits,pushes;boolean unattackable,alreadyHit;
        public Target(){super(null,new GameProfile(new UUID(0,2),"targetReplay"));}
        @Override public boolean canAttackWithItem(){return !unattackable;}
        @Override public boolean hitByEntity(Entity e){return alreadyHit;}
        @Override public boolean attackEntityFrom(DamageSource s,float f){hits++;return true;}
        @Override public void addVelocity(double x,double y,double z){pushes++;motionX+=x;motionY+=y;motionZ+=z;}
    }

    private static void equal(Vector3d a,Vector3d b,String s){require(a!=null&&Double.doubleToLongBits(a.x())==Double.doubleToLongBits(b.x())&&Double.doubleToLongBits(a.y())==Double.doubleToLongBits(b.y())&&Double.doubleToLongBits(a.z())==Double.doubleToLongBits(b.z()),s);}
    private static ClassNode read(String name)throws Exception{return read(ViaModernCombatCheck.class.getClassLoader().getResourceAsStream(name+".class"));}
    private static ClassNode read(InputStream in)throws Exception{if(in==null)throw new AssertionError("Missing bytecode");try{ClassNode n=new ClassNode();ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] buffer=new byte[8192];int length;while((length=in.read(buffer))!=-1)out.write(buffer,0,length);byte[] bytes=out.toByteArray();if((bytes[7]&255)>52){bytes[6]=0;bytes[7]=52;}new ClassReader(bytes).accept(n,ClassReader.SKIP_FRAMES);return n;}finally{in.close();}}
    private static MethodNode method(ClassNode n,String name){for(Object v:n.methods)if(((MethodNode)v).name.equals(name))return (MethodNode)v;throw new AssertionError(name);}
    private static MethodNode copy(MethodNode m){MethodNode n=new MethodNode(m.access,m.name,m.desc,m.signature,null);m.accept(n);return n;}
    private static int calls(MethodNode m,String name){int n=0;for(AbstractInsnNode i:m.instructions.toArray())if(i instanceof MethodInsnNode&&((MethodInsnNode)i).name.equals(name))n++;return n;}
    private static ClassNode fresh(String name,String parent){ClassNode n=new ClassNode();n.version=V1_8;n.access=ACC_PUBLIC|ACC_SUPER;n.name=name;n.superName=parent;return n;}
    private static Class<?> define(ClassNode n){ClassWriter w=new ClassWriter(ClassWriter.COMPUTE_FRAMES|ClassWriter.COMPUTE_MAXS);n.accept(w);return new ClassLoader(ViaModernCombatCheck.class.getClassLoader()){Class<?> make(byte[] b){return defineClass(null,b,0,b.length);}}.make(w.toByteArray());}
    private static Unsafe unsafe()throws Exception{Field f=Unsafe.class.getDeclaredField("theUnsafe");f.setAccessible(true);return (Unsafe)f.get(null);}
    private static String flatten(Object x){if(x==null)return "";if(x instanceof AnnotationNode)return flatten(((AnnotationNode)x).values);if(x instanceof List){StringBuilder b=new StringBuilder();for(Object v:(List<?>)x)b.append(flatten(v));return b.toString();}return String.valueOf(x);}
    private static void require(boolean ok,String msg){assertions++;if(!ok)throw new AssertionError(msg);}
}
