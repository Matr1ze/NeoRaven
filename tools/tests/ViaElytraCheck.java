package xyz.daikirai.via.modern;

import com.viaversion.viarewind.protocol.v1_9to1_8.Protocol1_9To1_8;
import com.viaversion.viaversion.api.Via;
import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.minecraft.entitydata.EntityData;
import com.viaversion.viaversion.api.minecraft.entitydata.types.EntityDataTypes1_9;
import com.viaversion.viaversion.api.minecraft.item.DataItem;
import com.viaversion.viaversion.api.protocol.packet.Direction;
import com.viaversion.viaversion.api.protocol.packet.PacketWrapper;
import com.viaversion.viaversion.api.protocol.packet.State;
import com.viaversion.viaversion.api.type.Types;
import com.viaversion.viaversion.exception.CancelException;
import com.viaversion.viaversion.protocols.v1_8to1_9.packet.ClientboundPackets1_9;
import com.viaversion.viaversion.protocols.v26_2to26_3.packet.ServerboundPackets26_3;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.embedded.EmbeddedChannel;
import java.io.*;
import java.lang.reflect.*;
import java.security.Permission;
import java.util.*;
import java.util.zip.*;
import net.minecraft.init.Bootstrap;
import net.minecraft.item.ItemStack;
import net.minecraft.network.PacketBuffer;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
import xyz.daikirai.via.modern.ViaElytraPhysics.Vector;

/** Executes actual official flight bytecode and the real Via 47->26.3 command/metadata codecs. */
public final class ViaElytraCheck implements Opcodes {
    private static int assertions;
    private static final String VECTOR=Vector.class.getName().replace('.','/');
    private static final String BODY=OracleBody.class.getName().replace('.','/');
    private static final String ORACLE="xyz/daikirai/via/modern/ElytraOfficialOracle";
    public static void main(String[] args) throws Exception {
        System.setSecurityManager(new SecurityManager() {
            @Override public void checkPermission(Permission p) { }
            @Override public void checkConnect(String h,int p) { throw new SecurityException("No sockets"); }
            @Override public void checkListen(int p) { throw new SecurityException("No sockets"); }
        });
        oracle(args[0]);
        rocketOracle(args[0]);
        Field boot=Bootstrap.class.getDeclaredField("alreadyRegistered");boot.setAccessible(true);boot.setBoolean(null,true);
        net.minecraft.block.Block.registerBlocks();net.minecraft.item.Item.registerItems();
        ViaClient.load(new File(args[1]),"elytra-check");require(ViaClient.ready(),"Via initializes");
        Class<?> fixture=Class.forName("xyz.daikirai.via.modern.ViaMovementOrderCheck$Fixture");
        Constructor<?> ctor=fixture.getDeclaredConstructor();ctor.setAccessible(true);Object replay=ctor.newInstance();
        Field uf=fixture.getDeclaredField("user"),cf=fixture.getDeclaredField("channel");uf.setAccessible(true);cf.setAccessible(true);
        Method close=fixture.getDeclaredMethod("close");close.setAccessible(true);
        try { protocol((UserConnection)uf.get(replay),(EmbeddedChannel)cf.get(replay)); }
        finally {close.invoke(replay);}
        System.out.println("PASS ViaElytraCheck ("+assertions+" assertions; no sockets opened)");System.exit(0);
    }
    private static void protocol(UserConnection user,EmbeddedChannel channel) throws Exception {
        channel.runPendingTasks();Object pending;while((pending=channel.readOutbound())!=null)if(pending instanceof ByteBuf)((ByteBuf)pending).release();
        ViaElytraState.startPacket(user,1);channel.runPendingTasks();
        ByteBuf wire=(ByteBuf)channel.readOutbound();require(wire!=null,"Fall-flying command reaches actual outbound wire");
        try {
            require(Types.VAR_INT.readPrimitive(wire)==ServerboundPackets26_3.PLAYER_COMMAND.getId(),"26.3 PLAYER_COMMAND packet id");
            require(Types.VAR_INT.readPrimitive(wire)==1,"Correct player id");
            int action=Types.VAR_INT.readPrimitive(wire);
            require(action==6,"26.3 reindexes START_FALL_FLYING to action 6; found "+action);
            require(Types.VAR_INT.readPrimitive(wire)==0 && !wire.isReadable(),"No extra command data");
        } finally {wire.release();}
        Protocol1_9To1_8 p=Via.getManager().getProtocolManager().getProtocol(Protocol1_9To1_8.class);
        ViaOffhandStorage storage=ViaOffhandProtocol.storage(user);while(storage.poll()!=null) { }
        for(int flags:new int[]{128,0,136,8}) {
            PacketWrapper meta=PacketWrapper.create(ClientboundPackets1_9.SET_ENTITY_DATA,user);
            meta.write(Types.VAR_INT,1);meta.write(Types.ENTITY_DATA_LIST1_9,new ArrayList<EntityData>(Arrays.asList(new EntityData(0,EntityDataTypes1_9.BYTE,(byte)flags))));
            meta.resetReader();try{p.transform(Direction.CLIENTBOUND,State.PLAY,meta);}catch(CancelException expected){require(meta.isCancelled(),"Original cancellation preserved");}
            ViaOffhandStorage.Update update=storage.poll();
            require(update!=null && update.kind==ViaOffhandStorage.ELYTRA_FLAGS && update.entityId==1 && update.value==flags,"Authoritative flight bit captured before Rewind rewrite");
        }
        for(int damage:new int[]{0,1,80,430,431,432}) {
            com.viaversion.viaversion.api.minecraft.item.Item item=p.getItemRewriter().handleItemToClient(user,new DataItem(443,(byte)1,(short)damage,null));
            ByteBuf buf=Unpooled.buffer();ItemStack stack;
            try{Types.ITEM1_8.write(buf,item);stack=new PacketBuffer(buf).readItemStackFromBuffer();}finally{buf.release();}
            require(ViaElytraState.isElytra(stack),"Real Rewind Elytra identity preserved at damage "+damage);
            require(ViaElytraState.usable(stack)==(damage<431),"Elytra uses real 432 durability, not leather proxy max");
        }
        require(!ViaElytraState.isElytra(new ItemStack(net.minecraft.init.Items.leather_chestplate)),"Ordinary leather chestplate is not wings");
    }
    private static void oracle(String path) throws Exception {
        ClassWriter out=new ClassWriter(ClassWriter.COMPUTE_FRAMES|ClassWriter.COMPUTE_MAXS);out.visit(V1_8,ACC_PUBLIC,ORACLE,null,BODY,null);
        List<MethodNode> methods=new ArrayList<MethodNode>();
        methods.add(method(official(path,"net/minecraft/world/entity/LivingEntity"),"updateFallFlyingMovement"));
        methods.add(method(official(path,"net/minecraft/world/entity/Entity"),"calculateViewVector"));
        for(MethodNode m:methods) {
            m.access=(m.access&ACC_STATIC)|ACC_PUBLIC;m.signature=null;m.desc=desc(m.desc);
            for(AbstractInsnNode i:m.instructions.toArray()) {
                if(i instanceof FieldInsnNode) {FieldInsnNode f=(FieldInsnNode)i;f.owner=f.owner.equals("net/minecraft/world/phys/Vec3")?VECTOR:ORACLE;f.desc=desc(f.desc);}
                else if(i instanceof MethodInsnNode) {
                    MethodInsnNode c=(MethodInsnNode)i;
                    if(c.owner.equals("net/minecraft/world/phys/Vec3")) c.owner=VECTOR;
                    else if(c.owner.equals("net/minecraft/util/Mth")) c.owner="xyz/daikirai/via/modern/ViaElytraPhysics";
                    else if(c.owner.startsWith("net/minecraft/")) c.owner=BODY;
                    c.desc=desc(c.desc);
                } else if(i instanceof TypeInsnNode && ((TypeInsnNode)i).desc.equals("net/minecraft/world/phys/Vec3")) ((TypeInsnNode)i).desc=VECTOR;
            }
            m.accept(out);
        }
        out.visitEnd();Class<?> oracle=new Loader().define(out.toByteArray());
        Field unsafe=sun.misc.Unsafe.class.getDeclaredField("theUnsafe");unsafe.setAccessible(true);
        OracleBody body=(OracleBody)((sun.misc.Unsafe)unsafe.get(null)).allocateInstance(oracle);
        Method travel=oracle.getMethod("updateFallFlyingMovement",Vector.class),view=oracle.getMethod("calculateViewVector",float.class,float.class);
        Random random=new Random(263L);
        for(int i=0;i<4000;i++) {
            body.pitch=random.nextFloat()*180F-90F;float yaw=random.nextFloat()*1440F-720F;
            body.look=(Vector)view.invoke(null,body.pitch,yaw);equal(body.look,ViaElytraPhysics.look(body.pitch,yaw),"Exact modern view lookup");
            Vector motion=new Vector(random.nextDouble()*6D-3D,random.nextDouble()*4D-2D,random.nextDouble()*6D-3D);
            body.gravity=i%2==0?.08D:.01D;
            Vector expected=(Vector)travel.invoke(body,motion);
            equal(expected,ViaElytraPhysics.movement(motion,body.look,body.pitch,body.gravity),"Actual official flight bytecode");
        }
    }
    /** Executes the untouched acceleration instructions taken from actual 26.3 rocket tick. */
    private static void rocketOracle(String path)throws Exception {
        MethodNode tick=method(official(path,"net/minecraft/world/entity/projectile/FireworkRocketEntity"),"tick");
        int look=-1,movement=-1;AbstractInsnNode start=null,end=null;
        for(AbstractInsnNode i:tick.instructions.toArray()) {
            if(i instanceof MethodInsnNode) {
                MethodInsnNode call=(MethodInsnNode)i;
                if(call.name.equals("getLookAngle"))look=((VarInsnNode)nextCode(i)).var;
                else if(look>=0 && movement<0 && call.name.equals("getDeltaMovement"))movement=((VarInsnNode)nextCode(i)).var;
                if(start!=null && call.owner.equals("net/minecraft/world/phys/Vec3") && call.name.equals("add")){end=i;break;}
            }
            if(movement>=0 && start==null && i instanceof VarInsnNode && i.getOpcode()==ALOAD && ((VarInsnNode)i).var==movement)start=i;
        }
        require(start!=null&&end!=null&&look>=0&&movement>=0,"Locate official rocket acceleration instruction span");
        String name="xyz/daikirai/via/modern/RocketOfficialOracle";
        ClassWriter out=new ClassWriter(ClassWriter.COMPUTE_FRAMES|ClassWriter.COMPUTE_MAXS);out.visit(V1_8,ACC_PUBLIC,name,null,"java/lang/Object",null);
        MethodVisitor code=out.visitMethod(ACC_PUBLIC|ACC_STATIC,"boost","(L"+VECTOR+";L"+VECTOR+";)L"+VECTOR+";",null,null);code.visitCode();
        for(AbstractInsnNode i=start;;i=i.getNext()) {
            if(i instanceof VarInsnNode) {
                VarInsnNode load=(VarInsnNode)i;
                require(load.getOpcode()==ALOAD&&(load.var==look||load.var==movement),"Rocket arithmetic only consumes its two actual vector locals");
                code.visitVarInsn(ALOAD,load.var==movement?0:1);
            } else if(i instanceof FieldInsnNode) {
                FieldInsnNode field=(FieldInsnNode)i;require(field.owner.equals("net/minecraft/world/phys/Vec3"),"Only actual Vec3 components in official span");
                code.visitFieldInsn(field.getOpcode(),VECTOR,field.name,field.desc);
            } else if(i instanceof MethodInsnNode) {
                MethodInsnNode call=(MethodInsnNode)i;require(call.owner.equals("net/minecraft/world/phys/Vec3"),"Only actual Vec3 addition in official span");
                code.visitMethodInsn(call.getOpcode(),VECTOR,call.name,desc(call.desc),false);
            } else if(i.getOpcode()>=0)i.accept(code);
            if(i==end)break;
        }
        code.visitInsn(ARETURN);code.visitMaxs(0,0);code.visitEnd();out.visitEnd();
        Method boost=new Loader().define(out.toByteArray()).getMethod("boost",Vector.class,Vector.class);
        Random random=new Random(263L);int oldGroupingFailures=0;
        for(int i=0;i<4000;i++) {
            Vector motion=new Vector(random.nextDouble()*6D-3D,random.nextDouble()*4D-2D,random.nextDouble()*6D-3D);
            Vector lookVector=ViaElytraPhysics.look(random.nextFloat()*180F-90F,random.nextFloat()*1440F-720F);
            Vector expected=(Vector)boost.invoke(null,motion,lookVector);
            equal(expected,ViaModernEntityProtocol.rocketBoost(motion,lookVector),"Exact original rocket tick bytecode");
            Vector old=new Vector(motion.x+lookVector.x*.1D+(lookVector.x*1.5D-motion.x)*.5D,
                    motion.y+lookVector.y*.1D+(lookVector.y*1.5D-motion.y)*.5D,
                    motion.z+lookVector.z*.1D+(lookVector.z*1.5D-motion.z)*.5D);
            if(Double.doubleToLongBits(expected.x)!=Double.doubleToLongBits(old.x)||Double.doubleToLongBits(expected.y)!=Double.doubleToLongBits(old.y)||Double.doubleToLongBits(expected.z)!=Double.doubleToLongBits(old.z))oldGroupingFailures++;
        }
        require(oldGroupingFailures>0,"Negative control detects old reassociation: "+oldGroupingFailures+" / 4000 vectors");
        System.out.println("NEGATIVE old rocket grouping mismatches="+oldGroupingFailures+" / 4000 official vectors");
    }
    private static AbstractInsnNode nextCode(AbstractInsnNode instruction){do{instruction=instruction.getNext();}while(instruction!=null&&instruction.getOpcode()<0);return instruction;}

    public static class OracleBody {
        public float pitch;public double gravity;public Vector look;
        public Vector getLookAngle(){return look;}public float getXRot(){return pitch;}public double getEffectiveGravity(){return gravity;}
    }
    private static String desc(String value){return value.replace("Lnet/minecraft/world/phys/Vec3;","L"+VECTOR+";");}
    private static ClassNode official(String path,String name)throws Exception{try(ZipFile zip=new ZipFile(path);InputStream input=zip.getInputStream(zip.getEntry(name+".class"))){ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] b=new byte[8192];int n;while((n=input.read(b))!=-1)out.write(b,0,n);byte[] data=out.toByteArray();data[6]=0;data[7]=52;ClassNode node=new ClassNode();new ClassReader(data).accept(node,ClassReader.SKIP_DEBUG|ClassReader.SKIP_FRAMES);return node;}}
    private static MethodNode method(ClassNode n,String name){for(Object v:n.methods)if(((MethodNode)v).name.equals(name))return (MethodNode)v;throw new AssertionError(name);}
    private static void equal(Vector a,Vector b,String why){require(Double.doubleToLongBits(a.x)==Double.doubleToLongBits(b.x)&&Double.doubleToLongBits(a.y)==Double.doubleToLongBits(b.y)&&Double.doubleToLongBits(a.z)==Double.doubleToLongBits(b.z),why+": "+a.x+","+a.y+","+a.z+" != "+b.x+","+b.y+","+b.z);}
    private static void require(boolean ok,String why){assertions++;if(!ok)throw new AssertionError(why);}
    private static final class Loader extends ClassLoader{Class<?> define(byte[] b){return defineClass(null,b,0,b.length);}}
}
