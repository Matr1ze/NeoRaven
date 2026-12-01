package xyz.daikirai.via.modern;

import java.io.InputStream;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.security.Permission;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.renderer.ItemRenderer;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemFood;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.*;
import sun.misc.Unsafe;

/** Executes production first-person handlers with recorded GL calls; never opens a display/socket. */
public final class ViaOffhandRenderCheck {
    private static final String MIXIN = "xyz/daikirai/mixin/via/client/MixinItemRendererOffhandVia";
    private static final String PROBE = "xyz/daikirai/via/modern/ViaOffhandRenderCheck$Probe";
    private static int assertions;
    private ViaOffhandRenderCheck() { }

    public static void main(String[] args) throws Exception {
        System.setSecurityManager(new SecurityManager() {
            @Override public void checkPermission(Permission permission) { }
            @Override public void checkConnect(String host, int port) { throw new SecurityException("No sockets"); }
            @Override public void checkListen(int port) { throw new SecurityException("No listeners"); }
            @Override public void checkAccept(String host, int port) { throw new SecurityException("No accept"); }
        });
        nativeAnchors();
        replay();
        System.out.println("PASS ViaOffhandRenderCheck (" + assertions + " assertions; no sockets opened)");
    }

    private static void nativeAnchors() throws Exception {
        ClassNode renderer = read("net/minecraft/client/renderer/ItemRenderer");
        require(returns(method(renderer,"updateEquippedItem")) == 2, "Forge equipment has an early return: offhand update must use one HEAD anchor");
        require(returns(method(renderer,"renderItemInFirstPerson")) == 1, "One first-person return hook");
        int countCalls=0;
        for(AbstractInsnNode insn:method(renderer,"renderItemInFirstPerson").instructions.toArray()) if(insn instanceof MethodInsnNode) {
            MethodInsnNode call=(MethodInsnNode)insn;
            if(call.owner.equals("net/minecraft/client/entity/AbstractClientPlayer")&&call.name.equals("getItemInUseCount")&&call.desc.equals("()I")) countCalls++;
        }
        require(countCalls==1,"Only main-hand render branch redirects use count; private food/bow helpers are untouched");
        for(String name:new String[]{"transformFirstPersonItem","performDrinking","doBlockTransformations","doBowTransformations"}) {
            require((method(renderer,name).access&Opcodes.ACC_PRIVATE)!=0,"Native render invoker resolves exact declared private method: "+name);
        }
        require(returns(method(read("net/minecraft/client/renderer/entity/layers/LayerHeldItem"),"doRenderLayer"))==2,
                "Left-hand layer must cover the empty main-hand early return as well as normal render");
        require(returns(method(read("net/minecraft/client/renderer/entity/RenderPlayer"),"setModelVisibilities"))==1,"Player left-arm pose has one native setup return");
        require(returns(method(read("net/minecraft/client/model/ModelBiped"),"setRotationAngles"))==1,"Left-arm use pose has one rotation return");
        require(returns(method(read("net/minecraft/client/gui/GuiIngame"),"renderTooltip"))==2,"HUD selects the completed native hotbar, excluding its non-player early return");
        MethodNode equip=method(read(MIXIN),"boop$updateOffhandEquip");
        AnnotationNode annotation=(AnnotationNode)equip.visibleAnnotations.get(0);
        AnnotationNode point=(AnnotationNode)((List<?>)value(annotation,"at")).get(0);
        require("HEAD".equals(value(point,"value")),"Equipment state advances once even when Forge skips main-hand re-equip animation");
    }

    private static void replay() throws Exception {
        ClassNode source=read(MIXIN);
        final String name="xyz/daikirai/via/modern/OffhandFirstPersonReplay";
        ClassNode target=new ClassNode(); target.version=Opcodes.V1_8; target.access=Opcodes.ACC_PUBLIC|Opcodes.ACC_SUPER;
        target.name=name; target.superName="xyz/daikirai/via/modern/ViaOffhandRenderCheck$Renderer";
        for(Object value:source.fields){FieldNode field=(FieldNode)value;field.access=Opcodes.ACC_PUBLIC;field.visibleAnnotations=field.invisibleAnnotations=null;target.fields.add(field);}
        for(Object value:source.methods){
            MethodNode body=(MethodNode)value;
            if(body.name.equals("<init>"))continue;
            body.access=(body.access&Opcodes.ACC_STATIC)|Opcodes.ACC_PUBLIC;
            body.visibleAnnotations=body.invisibleAnnotations=null;
            if(body.name.equals("boop$offhandTransform")||body.name.equals("boop$offhandDrink")||body.name.equals("boop$offhandBlock")||body.name.equals("boop$offhandBow")||body.name.startsWith("boop$shield")) {
                body.instructions.clear();
                int local=1;
                for(org.objectweb.asm.Type argument:org.objectweb.asm.Type.getArgumentTypes(body.desc)) {
                    body.instructions.add(new VarInsnNode(argument.getOpcode(Opcodes.ILOAD),local));local+=argument.getSize();
                }
                body.instructions.add(new MethodInsnNode(Opcodes.INVOKESTATIC,PROBE,body.name,body.desc,false));
                body.instructions.add(new InsnNode(Opcodes.RETURN));
            } else for(AbstractInsnNode insn:body.instructions.toArray()) {
                if(insn instanceof FrameNode||insn instanceof LineNumberNode){body.instructions.remove(insn);continue;}
                if(insn instanceof FieldInsnNode&&((FieldInsnNode)insn).owner.equals(MIXIN))((FieldInsnNode)insn).owner=name;
                if(insn instanceof MethodInsnNode){MethodInsnNode call=(MethodInsnNode)insn;
                    if(call.owner.equals(MIXIN))call.owner=name;
                    if(call.owner.equals("xyz/daikirai/via/modern/ViaOffhandBridge")||call.owner.equals("xyz/daikirai/via/modern/ViaOffhandState")
                            ||call.owner.equals("net/minecraft/client/renderer/GlStateManager")||call.owner.equals("net/minecraft/client/renderer/RenderHelper")
                            ||call.owner.equals("org/lwjgl/opengl/GL11")||call.owner.equals("xyz/daikirai/via/modern/ViaModernShieldRenderer"))call.owner=PROBE;
                }
            }
            target.methods.add(body);
        }
        ClassWriter writer=new ClassWriter(ClassWriter.COMPUTE_FRAMES|ClassWriter.COMPUTE_MAXS);target.accept(writer);
        Class<?> runtime=new Loader().define(writer.toByteArray());
        Object instance=unsafe().allocateInstance(runtime);
        Minecraft mc=(Minecraft)unsafe().allocateInstance(Minecraft.class);
        mc.gameSettings=(GameSettings)unsafe().allocateInstance(GameSettings.class);
        Player player=(Player)unsafe().allocateInstance(Player.class);mc.thePlayer=player;
        set(runtime,instance,"mc",mc);
        Method equip=runtime.getMethod("boop$updateOffhandEquip",org.spongepowered.asm.mixin.injection.callback.CallbackInfo.class);
        Method draw=runtime.getMethod("boop$renderOffhand",float.class,org.spongepowered.asm.mixin.injection.callback.CallbackInfo.class);
        Method use=runtime.getMethod("boop$mainHandUseCount",AbstractClientPlayer.class);
        ItemStack main=new ItemStack(new Item()),offhand=new ItemStack(new ItemFood(4,.3F,false));
        set(runtime,instance,"itemToRender",main);
        Probe.enabled=true;Probe.stack=offhand;
        for(int i=0;i<4;i++)equip.invoke(instance,new Object[]{null});
        equal(runtime.getField("boop$offhandEquipped").getFloat(instance),1F,"Confirmed offhand smoothly reaches equipped state");
        for(boolean using:new boolean[]{false,true})for(boolean culling:new boolean[]{false,true}) {
            Probe.reset();Probe.using=using;Probe.culling=culling;
            draw.invoke(instance,.5F,null);
            require(Probe.draws==1&&Probe.drawn==offhand,"Draws the confirmed offhand exactly once");
            require(Probe.leftScale,"First-person item is placed on mirrored left side");
            require(Probe.foodTransforms==(using?1:0),"Food animation only belongs to the using offhand");
            require(Probe.blockTransforms==0,"Food never takes shield/block pose");
            require(Probe.depth==0&&!Probe.rescale&&!Probe.lighting,"Native matrix and lighting are cleaned after render");
            require(Probe.culling==culling,"Render restores caller's culling state");
            require(runtime.getField("itemToRender").get(instance)==main,"Main-hand native render stack is restored");
            require((Integer)use.invoke(instance,player)==(using?0:32),"Offhand use never animates the main hand");
        }
        ItemStack replacement=offhand.copy();replacement.stackSize=3;Probe.stack=replacement;
        equip.invoke(instance,new Object[]{null});
        require(runtime.getField("boop$offhandToRender").get(instance)==replacement,"Server count refresh rebinds latest stack");
        equal(runtime.getField("boop$offhandEquipped").getFloat(instance),1F,"Count-only refresh does not re-equip every tick");
        ItemStack shield=new ItemStack(new Item());NBTTagCompound tag=new NBTTagCompound();tag.setInteger("VR|Protocol1_9To1_8|id",442);shield.setTagCompound(tag);
        Probe.stack=shield;for(int i=0;i<7;i++)equip.invoke(instance,new Object[]{null});
        Probe.reset();Probe.using=true;draw.invoke(instance,.5F,null);
        require(Probe.blockTransforms==0&&Probe.shieldTransforms==1&&Probe.foodTransforms==0,"Translated shield uses Unfair special renderer without legacy sword block transform");
        Probe.reset();Probe.fail=true;
        try{draw.invoke(instance,.5F,null);throw new AssertionError("Expected render failure");}
        catch(InvocationTargetException expected){require(expected.getCause() instanceof IllegalStateException,"Preserves render failure after cleanup");}
        require(Probe.depth==0&&!Probe.rescale&&!Probe.lighting&&runtime.getField("itemToRender").get(instance)==main,"Exceptional item render cannot corrupt matrix, light or main-hand item");
        Probe.reset();mc.gameSettings.thirdPersonView=1;draw.invoke(instance,.5F,null);require(Probe.draws==0,"First-person extra item is not drawn into third-person camera");
        mc.gameSettings.thirdPersonView=0;player.spectator=true;draw.invoke(instance,.5F,null);require(Probe.draws==0,"Spectators do not display held offhand");
        player.spectator=false;player.invisible=true;draw.invoke(instance,.5F,null);require(Probe.draws==1,"Invisibility preserves held offhand item, matching native held-item rendering");
        player.invisible=false;Probe.enabled=false;equip.invoke(instance,new Object[]{null});
        require(runtime.getField("boop$offhandToRender").get(instance)==null,"Leaving modern connection clears renderer's old stack");
        require((Integer)use.invoke(instance,player)==32,"Native nonmodern main-hand use remains intact");
        Probe.reset();draw.invoke(instance,.5F,null);require(Probe.draws==0,"Inactive protocol path never draws stale offhand");
    }

    public static final class Probe {
        static boolean enabled,using,culling,rescale,lighting,leftScale,fail;
        static int depth,draws,foodTransforms,blockTransforms,shieldTransforms;
        static ItemStack stack,drawn;
        static void reset(){depth=draws=foodTransforms=blockTransforms=shieldTransforms=0;rescale=lighting=leftScale=fail=false;drawn=null;}
        public static boolean active(){return enabled;}
        public static ItemStack get(EntityPlayer player){return stack;}
        public static boolean using(EntityPlayer player){return using;}
        public static float swingProgress(EntityPlayer player,float partial){return .5F;}
        public static void enableRescaleNormal(){rescale=true;}
        public static void disableRescaleNormal(){rescale=false;}
        public static void enableStandardItemLighting(){lighting=true;}
        public static void disableStandardItemLighting(){lighting=false;}
        public static void pushMatrix(){depth++;}
        public static void popMatrix(){depth--;}
        public static void enableCull(){culling=true;}
        public static void disableCull(){culling=false;}
        public static boolean glIsEnabled(int capability){return culling;}
        public static void scale(float x,float y,float z){leftScale=x<0&&y>0&&z>0;}
        public static void boop$offhandTransform(float equip,float swing){ }
        public static void boop$offhandDrink(AbstractClientPlayer player,float partial){foodTransforms++;}
        public static void boop$offhandBlock(){blockTransforms++;}
        public static void boop$offhandBow(float partial,AbstractClientPlayer player){ }
        public static void boop$shieldViewRotation(float pitch,float yaw){ }
        public static void boop$shieldLight(AbstractClientPlayer player){ }
        public static void boop$shieldPlayerRotation(EntityPlayerSP player,float partial){ }
        public static boolean isActivelyBlocking(EntityLivingBase player,ItemStack shield){return using;}
        public static void renderFirstPerson(EntityPlayer player,ItemStack shield,boolean left,boolean blocking,float equip,float swing){
            shieldTransforms++;draws++;drawn=shield;if(fail)throw new IllegalStateException("Synthetic shield render failure");
        }
    }
    public static class Renderer extends ItemRenderer {
        public Renderer(){super(null);}
        @Override public void renderItem(EntityLivingBase entity,ItemStack stack,ItemCameraTransforms.TransformType transform){
            Probe.draws++;Probe.drawn=stack;if(Probe.fail)throw new IllegalStateException("Synthetic item render failure");
        }
    }
    public static class Player extends EntityPlayerSP {
        boolean spectator,invisible;
        public Player(){super(null,null,null,null);}
        @Override public boolean isSpectator(){return spectator;}
        @Override public boolean isInvisible(){return invisible;}
        @Override public int getItemInUseCount(){return 32;}
        @Override public ItemStack getHeldItem(){return null;}
        @Override public ItemStack getItemInUse(){return null;}
    }
    private static final class Loader extends ClassLoader {Loader(){super(ViaOffhandRenderCheck.class.getClassLoader());}Class<?> define(byte[] bytes){return defineClass(null,bytes,0,bytes.length);}}
    private static void set(Class<?> type,Object instance,String name,Object value)throws Exception{type.getField(name).set(instance,value);}
    private static Unsafe unsafe()throws Exception{Field field=Unsafe.class.getDeclaredField("theUnsafe");field.setAccessible(true);return(Unsafe)field.get(null);}
    private static ClassNode read(String name)throws Exception{InputStream stream=ViaOffhandRenderCheck.class.getClassLoader().getResourceAsStream(name+".class");if(stream==null)throw new AssertionError(name);try{ClassNode node=new ClassNode();new ClassReader(stream).accept(node,0);return node;}finally{stream.close();}}
    private static MethodNode method(ClassNode owner,String name){for(Object value:owner.methods){MethodNode body=(MethodNode)value;if(body.name.equals(name))return body;}throw new AssertionError(owner.name+"."+name);}
    private static int returns(MethodNode method){int count=0;for(AbstractInsnNode insn:method.instructions.toArray())if(insn.getOpcode()==Opcodes.RETURN)count++;return count;}
    private static Object value(AnnotationNode annotation,String name){for(int i=0;i<annotation.values.size();i+=2)if(name.equals(annotation.values.get(i)))return annotation.values.get(i+1);return null;}
    private static void equal(float a,float b,String message){require(Math.abs(a-b)<1E-6F,message+": "+a+" != "+b);}
    private static void require(boolean value,String message){assertions++;if(!value)throw new AssertionError(message);}
}
