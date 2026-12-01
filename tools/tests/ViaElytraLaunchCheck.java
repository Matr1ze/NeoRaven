package xyz.daikirai.via.modern;

import com.viaversion.viaversion.api.connection.UserConnection;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.channel.ChannelDuplexHandler;
import java.io.*;
import java.lang.reflect.*;
import java.util.*;
import java.util.zip.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.PlayerCapabilities;
import net.minecraft.init.Blocks;
import net.minecraft.init.Bootstrap;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.MovementInput;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
import sun.misc.Unsafe;

/** Exact official jump-edge selection compared with compiled production input and native mixin handlers. */
public final class ViaElytraLaunchCheck implements Opcodes {
    private static final String PREFIX="xyz/daikirai/via/modern/";
    private static final String SELF=PREFIX+"ViaElytraLaunchCheck";
    private static final String PROBE=SELF+"$Probe";
    private static final String BODY=SELF+"$OracleBody";
    private static int assertions;

    public static void main(String[] args) throws Exception {
        Field boot=Bootstrap.class.getDeclaredField("alreadyRegistered");boot.setAccessible(true);boot.setBoolean(null,true);
        net.minecraft.block.Block.registerBlocks();net.minecraft.item.Item.registerItems();
        Loader loader=new Loader();Class<?> state=state(loader);
        Class<?> nativePlayer=player(loader,state.getName().replace('.','/'));
        Method oracle=oracle(loader,args[0]);
        Probe.mc=(Minecraft)unsafe().allocateInstance(Minecraft.class);
        Probe.mc.theWorld=(WorldClient)unsafe().allocateInstance(WorldClient.class);
        final EmbeddedChannel channel=new EmbeddedChannel(new ChannelDuplexHandler());
        Probe.user=(UserConnection)Proxy.newProxyInstance(UserConnection.class.getClassLoader(),new Class<?>[]{UserConnection.class},
                (proxy,method,arguments)->{if(method.getName().equals("getChannel"))return channel;throw new AssertionError("Unexpected user dependency: "+method);});
        Player player=(Player)unsafe().allocateInstance(nativePlayer);
        player.worldObj=Probe.mc.theWorld;Probe.mc.thePlayer=player;
        player.capabilities=new PlayerCapabilities();player.movementInput=new MovementInput();player.setEntityId(1);
        player.chest=new ItemStack(Items.leather_chestplate);NBTTagCompound tag=new NBTTagCompound();
        tag.setInteger("VR|Protocol1_9To1_8|id",443);player.chest.setTagCompound(tag);
        Method capture=nativePlayer.getMethod("boop$captureElytraJump",org.spongepowered.asm.mixin.injection.callback.CallbackInfo.class);
        Method input=nativePlayer.getMethod("boop$startFallFlying",org.spongepowered.asm.mixin.injection.callback.CallbackInfo.class);
        Method flags=state.getMethod("flags",EntityPlayerSP.class,int.class,int.class);
        Method flying=state.getMethod("flying",EntityPlayer.class);
        int cases=0;
        try {
            for(int mask=0;mask<256;mask++)for(double height:new double[]{0D,1.0E-7D,.001D,.03D,.42D}) {
                boolean previous=(mask&1)!=0,jump=(mask&2)!=0,toggled=(mask&4)!=0;
                player.onGround=(mask&8)!=0;player.ladder=(mask&16)!=0;player.water=(mask&32)!=0;
                player.lava=(mask&64)!=0;Probe.levitation=(mask&128)!=0;player.posY=height;
                player.capabilities.isFlying=false;player.movementInput.jump=previous;
                flags.invoke(null,player,1,0);Probe.packets=0;
                capture.invoke(player,new Object[]{null});
                // Only survival/normal movement is under test; a toggled-on creative state is excluded by both paths.
                player.capabilities.isFlying=toggled;player.movementInput.jump=jump;
                input.invoke(player,new Object[]{null});channel.runPendingTasks();
                OracleBody expected=new OracleBody();expected.input.keyPresses.jump=jump;expected.ladder=player.ladder;
                expected.canStart=!player.onGround&&!player.water&&!player.lava&&!Probe.levitation;
                boolean started=(Boolean)oracle.invoke(null,expected,previous,toggled);
                require((Boolean)flying.invoke(null,player)==started,"Official/native jump decision mask="+mask+" height="+height);
                require(Probe.packets==(started?1:0),"Exactly one queued command per actual jump edge");
                cases++;
            }
            player.onGround=false;player.ladder=player.water=player.lava=Probe.levitation=false;
            player.capabilities.isFlying=false;player.movementInput.jump=false;flags.invoke(null,player,1,0);
            capture.invoke(player,new Object[]{null});player.movementInput.jump=true;input.invoke(player,new Object[]{null});
            require((Boolean)flying.invoke(null,player),"Low launch predicts the flag before travel");
            flags.invoke(null,player,1,0);
            require(!(Boolean)flying.invoke(null,player),"Server rejection immediately overrides a predicted launch");
            channel.runPendingTasks();
        } finally { channel.finish(); }
        System.out.println("PASS ViaElytraLaunchCheck ("+assertions+" assertions; "+cases+" exact official 26.3 jump-edge cases; compiled production handlers; no sockets/OpenGL)");
    }

    private static Class<?> state(Loader loader) throws Exception {
        String source=PREFIX+"ViaElytraState",name=PREFIX+"ElytraLaunchStateReplay";
        ClassNode node=read(source);node.name=name;
        for(Object value:node.methods)for(AbstractInsnNode insn:((MethodNode)value).instructions.toArray()) {
            if(insn instanceof FieldInsnNode){FieldInsnNode f=(FieldInsnNode)insn;if(f.owner.equals(source))f.owner=name;}
            if(insn instanceof MethodInsnNode){MethodInsnNode call=(MethodInsnNode)insn;
                if(call.owner.equals(source))call.owner=call.name.equals("startPacket")?PROBE:name;
                if(call.owner.equals("net/minecraft/client/Minecraft")&&call.name.equals("getMinecraft")
                        ||call.owner.equals(PREFIX+"ViaOffhandBridge")&&(call.name.equals("sessionIdentity")||call.name.equals("connection"))
                        ||call.owner.equals(PREFIX+"ViaModernEntityProtocol")&&call.name.equals("hasFlightEffect"))call.owner=PROBE;
            }
            if(insn instanceof InvokeDynamicInsnNode){InvokeDynamicInsnNode indy=(InvokeDynamicInsnNode)insn;
                for(int i=0;i<indy.bsmArgs.length;i++)if(indy.bsmArgs[i] instanceof Handle){Handle handle=(Handle)indy.bsmArgs[i];
                    if(handle.getOwner().equals(source))indy.bsmArgs[i]=new Handle(handle.getTag(),name,handle.getName(),handle.getDesc());
                }
            }
        }
        return loader.define(bytes(node));
    }

    private static Class<?> player(Loader loader,String state) throws Exception {
        String source="xyz/daikirai/mixin/via/client/MixinEntityPlayerSPElytraVia",name=PREFIX+"ElytraLaunchPlayerReplay";
        ClassNode node=read(source);node.name=name;node.superName=SELF+"$Player";node.access=ACC_PUBLIC|ACC_SUPER;
        node.visibleAnnotations=null;node.invisibleAnnotations=null;
        Iterator<?> iterator=node.methods.iterator();while(iterator.hasNext())if(((MethodNode)iterator.next()).name.equals("<init>"))iterator.remove();
        for(Object value:node.methods){MethodNode method=(MethodNode)value;method.access=ACC_PUBLIC;
            for(AbstractInsnNode insn:method.instructions.toArray()){
                if(insn instanceof FieldInsnNode){FieldInsnNode field=(FieldInsnNode)insn;if(field.owner.equals(source))field.owner=name;}
                if(insn instanceof MethodInsnNode){MethodInsnNode call=(MethodInsnNode)insn;if(call.owner.equals(PREFIX+"ViaElytraState"))call.owner=state;}
            }
        }
        return loader.define(bytes(node));
    }

    private static Method oracle(Loader loader,String path) throws Exception {
        ClassNode local;
        try(ZipFile zip=new ZipFile(path);InputStream in=zip.getInputStream(zip.getEntry("net/minecraft/client/player/LocalPlayer.class"))){local=parse(in);}
        MethodNode ai=method(local,"aiStep");MethodInsnNode startCall=null;
        for(AbstractInsnNode insn:ai.instructions.toArray())if(insn instanceof MethodInsnNode&&((MethodInsnNode)insn).name.equals("tryToStartFallFlying"))startCall=(MethodInsnNode)insn;
        require(startCall!=null,"Locate actual official launch call");
        AbstractInsnNode jump=startCall;
        while(jump!=null&&!(jump instanceof MethodInsnNode&&((MethodInsnNode)jump).name.equals("jump")))jump=jump.getPrevious();
        require(jump!=null,"Locate preceding current-jump test");
        AbstractInsnNode begin=jump.getPrevious().getPrevious().getPrevious();
        String name=PREFIX+"ElytraLaunchOfficialOracle";
        ClassWriter writer=new ClassWriter(ClassWriter.COMPUTE_FRAMES|ClassWriter.COMPUTE_MAXS);writer.visit(V1_8,ACC_PUBLIC,name,null,"java/lang/Object",null);
        MethodVisitor code=writer.visitMethod(ACC_PUBLIC|ACC_STATIC,"start","(L"+BODY+";ZZ)Z",null,null);code.visitCode();
        Label failure=new Label();
        for(AbstractInsnNode insn=begin;;insn=insn.getNext()){
            if(insn instanceof JumpInsnNode)code.visitJumpInsn(insn.getOpcode(),failure);
            else if(insn instanceof VarInsnNode){VarInsnNode v=(VarInsnNode)insn;code.visitVarInsn(v.getOpcode(),v.var==6?2:v.var);}
            else if(insn instanceof FieldInsnNode){FieldInsnNode f=(FieldInsnNode)insn;
                if(f.name.equals("input"))code.visitFieldInsn(f.getOpcode(),BODY,f.name,"L"+SELF+"$InputBox;");
                else if(f.name.equals("keyPresses"))code.visitFieldInsn(f.getOpcode(),SELF+"$InputBox",f.name,"L"+SELF+"$InputState;");
                else throw new AssertionError("Unexpected field in official launch span: "+f.name);
            }
            else if(insn instanceof MethodInsnNode){MethodInsnNode call=(MethodInsnNode)insn;
                code.visitMethodInsn(call.getOpcode(),call.name.equals("jump")?SELF+"$InputState":BODY,call.name,call.desc,false);
            }
            else if(insn.getOpcode()>=0)insn.accept(code);
            if(insn==startCall)break;
        }
        code.visitInsn(IRETURN);code.visitLabel(failure);code.visitInsn(ICONST_0);code.visitInsn(IRETURN);code.visitMaxs(0,0);code.visitEnd();writer.visitEnd();
        return loader.define(writer.toByteArray()).getMethod("start",OracleBody.class,boolean.class,boolean.class);
    }

    public static final class Probe {
        static Minecraft mc;static UserConnection user;static boolean levitation;static int packets;
        public static Minecraft getMinecraft(){return mc;}
        public static Object sessionIdentity(){return Probe.class;}
        public static UserConnection connection(){return user;}
        public static boolean hasFlightEffect(UserConnection user,int entity,int mask,Object world){return mask==1&&levitation;}
        public static void startPacket(UserConnection user,int entity){packets++;}
    }
    public static class Player extends EntityPlayerSP {
        ItemStack chest;boolean water,lava,ladder;
        private Player(){super(null,null,null,null);}
        @Override public ItemStack getCurrentArmor(int slot){return chest;}
        @Override public boolean isInWater(){return water;}
        @Override public boolean isInLava(){return lava;}
        @Override public boolean isOnLadder(){return ladder;}
    }
    public static final class InputBox {public InputState keyPresses=new InputState();}
    public static final class InputState {boolean jump;public boolean jump(){return jump;}}
    public static final class OracleBody {
        public InputBox input=new InputBox();boolean ladder,canStart;
        public boolean onClimbable(){return ladder;}
        public boolean tryToStartFallFlying(){return canStart;}
    }
    private static ClassNode read(String path) throws Exception {try(InputStream in=ViaElytraLaunchCheck.class.getClassLoader().getResourceAsStream(path+".class")){return parse(in);}}
    private static ClassNode parse(InputStream in) throws Exception {
        ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1)out.write(b,0,n);
        byte[] bytes=out.toByteArray();bytes[6]=0;bytes[7]=52;ClassNode node=new ClassNode();new ClassReader(bytes).accept(node,ClassReader.SKIP_DEBUG|ClassReader.SKIP_FRAMES);return node;
    }
    private static MethodNode method(ClassNode node,String name){for(Object value:node.methods)if(((MethodNode)value).name.equals(name))return(MethodNode)value;throw new AssertionError(name);}
    private static byte[] bytes(ClassNode node){ClassWriter writer=new ClassWriter(ClassWriter.COMPUTE_FRAMES|ClassWriter.COMPUTE_MAXS);node.accept(writer);return writer.toByteArray();}
    private static final class Loader extends ClassLoader {Class<?> define(byte[] bytes){return defineClass(null,bytes,0,bytes.length);}}
    private static Unsafe unsafe() throws Exception {Field f=Unsafe.class.getDeclaredField("theUnsafe");f.setAccessible(true);return(Unsafe)f.get(null);}
    private static void require(boolean value,String message){assertions++;if(!value)throw new AssertionError(message);}
}
