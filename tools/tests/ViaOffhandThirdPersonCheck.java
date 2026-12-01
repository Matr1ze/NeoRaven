package xyz.daikirai.via.modern;

import java.io.InputStream;
import java.lang.reflect.*;
import java.security.Permission;
import java.util.*;
import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.entity.EntityOtherPlayerMP;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.model.*;
import net.minecraft.client.renderer.ItemRenderer;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.*;
import net.minecraft.init.Blocks;
import net.minecraft.init.Bootstrap;
import net.minecraft.item.*;
import net.minecraft.nbt.NBTTagCompound;
import xyz.daikirai.mixin.via.client.ModelPlayerOffhandAccessor;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import sun.misc.Unsafe;

/** Actual native setup + production left-hand pose/layer handlers, with recorded GL and server-state selectors. */
public final class ViaOffhandThirdPersonCheck implements Opcodes {
    private static final String SELF=ViaOffhandThirdPersonCheck.class.getName().replace('.','/'),PROBE=SELF+"$Probe";
    private static final Map<EntityPlayer,View> views=new IdentityHashMap<EntityPlayer,View>();
    private static int assertions;
    private ViaOffhandThirdPersonCheck(){ }
    public static void main(String[] args)throws Exception{
        System.setSecurityManager(new SecurityManager(){@Override public void checkPermission(Permission p){ }@Override public void checkConnect(String h,int p){throw new SecurityException("No sockets");}@Override public void checkListen(int p){throw new SecurityException("No listeners");}@Override public void checkAccept(String h,int p){throw new SecurityException("No accept");}});
        Field registered=Bootstrap.class.getDeclaredField("alreadyRegistered");registered.setAccessible(true);registered.setBoolean(null,true);Block.registerBlocks();
        poseReplay();layerReplay();
        System.out.println("Actual native RenderPlayer.setModelVisibilities executed with the production return handler; actual left layer, shield pose and slim-arm cleanup replayed with GL calls recorded, no display opened.");
        System.out.println("PASS ViaOffhandThirdPersonCheck ("+assertions+" assertions; no sockets opened)");
    }

    private static void poseReplay()throws Exception{
        String mixin="xyz/daikirai/mixin/via/client/MixinRenderPlayerOffhandVia",name=SELF+"$PoseReplay";ClassNode n=fresh(name,"java/lang/Object");constructor(n);n.fields.add(new FieldNode(ACC_PUBLIC,"model","Lnet/minecraft/client/model/ModelPlayer;",null,null));
        MethodNode getter=new MethodNode(ACC_PUBLIC,"getMainModel","()Lnet/minecraft/client/model/ModelPlayer;",null,null);getter.instructions.add(new VarInsnNode(ALOAD,0));getter.instructions.add(new FieldInsnNode(GETFIELD,name,"model","Lnet/minecraft/client/model/ModelPlayer;"));getter.instructions.add(new InsnNode(ARETURN));n.methods.add(getter);
        MethodNode nativeSetup=copy(method(read("net/minecraft/client/renderer/entity/RenderPlayer"),"setModelVisibilities"));nativeSetup.name="nativeOnly";nativeSetup.access=ACC_PUBLIC;adapt(nativeSetup,"net/minecraft/client/renderer/entity/RenderPlayer",name);n.methods.add(nativeSetup);
        MethodNode pose=copy(method(read(mixin),"boop$leftHeldPose"));pose.name="pose";pose.access=ACC_PUBLIC;pose.visibleAnnotations=pose.invisibleAnnotations=null;adapt(pose,mixin,name);remapOwner(pose,"net/minecraft/client/renderer/entity/RenderPlayer",name);n.methods.add(pose);
        MethodNode setup=copy(nativeSetup);setup.name="setup";int returns=0;
        for(AbstractInsnNode i:setup.instructions.toArray())if(i.getOpcode()==RETURN){returns++;InsnList after=new InsnList();after.add(new VarInsnNode(ALOAD,0));after.add(new VarInsnNode(ALOAD,1));after.add(new InsnNode(ACONST_NULL));after.add(new MethodInsnNode(INVOKEVIRTUAL,name,"pose","(Lnet/minecraft/client/entity/AbstractClientPlayer;Lorg/spongepowered/asm/mixin/injection/callback/CallbackInfo;)V",false));setup.instructions.insertBefore(i,after);}require(returns==1,"One actual native player setup return");n.methods.add(setup);
        Class<?> type=define(n);Object renderer=type.newInstance();TestModel model=model();type.getField("model").set(renderer,model);
        Method nativeOnly=type.getMethod("nativeOnly",AbstractClientPlayer.class),fixed=type.getMethod("setup",AbstractClientPlayer.class);
        ItemStack sword=new ItemStack(new ItemSword(Item.ToolMaterial.IRON)),bow=new ItemStack(new ItemBow()),food=new ItemStack(new ItemFood(4,.3F,false)),shield=shield();
        for(AbstractClientPlayer player:new AbstractClientPlayer[]{(Local)unsafe().allocateInstance(Local.class),(Remote)unsafe().allocateInstance(Remote.class)}){
            player.inventory=new InventoryPlayer(player);
            for(boolean gate:new boolean[]{false,true})for(View view:new View[]{new View(sword,food,true,32),new View(bow,shield,true,32),new View(null,food,true,32),new View(sword,shield,false,32),new View(null,shield,false,0),new View(bow,null,false,0)}){
                views.put(player,view);player.inventory.mainInventory[0]=view.main;Probe.enabled=gate;nativeOnly.invoke(renderer,player);int nativeRight=model.heldItemRight;boolean nativeBow=model.aimedBow;
                if(view.using&&view.main==sword)require(nativeRight==3,"Negative control: native setup mistakes offhand food timer for main sword block");
                if(view.using&&view.main==bow)require(nativeBow,"Negative control: native setup mistakes offhand shield timer for main bow aim");
                fixed.invoke(renderer,player);
                require(model.heldItemRight==(gate&&view.using?(view.main==null?0:1):nativeRight),"Actual return handler preserves correct right-arm held/use pose local/remote");
                require(model.aimedBow==(gate&&view.using?false:nativeBow),"Actual return handler removes only offhand-induced main bow aim");
                require(model.heldItemLeft==(gate&&view.off!=null?view.using&&ViaModernItemUsePhysics.isShield(view.off)?3:1:0),"Actual left held/shield pose follows confirmed selected hand");
            }
        }
        modelPoseReplay(model);
    }

    private static void modelPoseReplay(TestModel ignored)throws Exception{
        String source="xyz/daikirai/mixin/via/client/MixinModelBipedOffhandVia",name=SELF+"$ModelPoseReplay";ClassNode n=fresh(name,SELF+"$TestModel");MethodNode pose=copy(method(read(source),"boop$leftUsePose"));pose.name="pose";pose.access=ACC_PUBLIC;pose.visibleAnnotations=pose.invisibleAnnotations=null;adapt(pose,source,name);n.methods.add(pose);Class<?> type=define(n);TestModel model=(TestModel)unsafe().allocateInstance(type);fillArms(model);
        Method run=type.getMethod("pose",float.class,float.class,float.class,float.class,float.class,float.class,Entity.class,CallbackInfo.class);
        Local player=(Local)unsafe().allocateInstance(Local.class);View view=new View(null,shield(),true,32);views.put(player,view);
        for(boolean gate:new boolean[]{false,true}){Probe.enabled=gate;model.bipedLeftArm.rotateAngleX=.2F;model.bipedLeftArm.rotateAngleY=.1F;run.invoke(model,0F,0F,0F,0F,0F,1F,player,null);equal(model.bipedLeftArm.rotateAngleX,gate?-.9424779F:.2F,"Actual shield left-arm X pose");equal(model.bipedLeftArm.rotateAngleY,gate?.5235988F:.1F,"Actual shield left-arm Y pose");}
        Probe.enabled=true;view.using=false;view.swing=.5F;model.bipedLeftArm.rotateAngleX=.2F;run.invoke(model,0F,0F,0F,0F,0F,1F,player,null);equal(model.bipedLeftArm.rotateAngleX,.2F-(float)Math.sin(Math.sqrt(.5F)*Math.PI)*1.2F,"Actual left swing modifies only left arm");
    }

    private static void layerReplay()throws Exception{
        String source="xyz/daikirai/mixin/via/client/MixinLayerHeldItemOffhandVia",name=SELF+"$LayerReplay";ClassNode original=read(source),n=fresh(name,"java/lang/Object");constructor(n);
        for(Object v:original.fields){FieldNode f=(FieldNode)v;f.access=ACC_PUBLIC;f.desc=f.desc.replace("net/minecraft/client/renderer/entity/RendererLivingEntity",SELF+"$LayerRenderer");f.visibleAnnotations=f.invisibleAnnotations=null;n.fields.add(f);}
        MethodNode layer=copy(method(original,"boop$renderLeftItem"));layer.name="draw";layer.access=ACC_PUBLIC;layer.visibleAnnotations=layer.invisibleAnnotations=null;adapt(layer,source,name);remapOwner(layer,"net/minecraft/client/renderer/entity/RendererLivingEntity",SELF+"$LayerRenderer");for(AbstractInsnNode i:layer.instructions.toArray())if(i instanceof FieldInsnNode)((FieldInsnNode)i).desc=((FieldInsnNode)i).desc.replace("net/minecraft/client/renderer/entity/RendererLivingEntity",SELF+"$LayerRenderer");n.methods.add(layer);Class<?> type=define(n);Object instance=type.newInstance();LayerRenderer renderer=new LayerRenderer();TestModel model=model();renderer.model=model;type.getField("livingEntityRenderer").set(instance,renderer);
        Probe.renderer=(DrawRenderer)unsafe().allocateInstance(DrawRenderer.class);Method draw=type.getMethod("draw",EntityLivingBase.class,float.class,float.class,float.class,float.class,float.class,float.class,float.class,CallbackInfo.class);float[] nativeAnchors=nativeArmAnchors();
        for(AbstractClientPlayer player:new AbstractClientPlayer[]{(Local)unsafe().allocateInstance(Local.class),(Remote)unsafe().allocateInstance(Remote.class)}){
            View view=new View(null,new ItemStack(new ItemFood(4,.3F,false)),false,0);views.put(player,view);
            for(boolean slim:new boolean[]{false,true})for(boolean child:new boolean[]{false,true})for(boolean sneak:new boolean[]{false,true}){
                Probe.reset();Probe.enabled=true;model.slim=slim;model.isChild=child;view.sneak=sneak;model.bipedLeftArm.rotationPointX=5;
                draw.invoke(instance,player,0F,0F,.5F,0F,0F,0F,.0625F,null);
                require(Probe.draws==1&&Probe.drawn==view.off,"Actual third-person layer draws confirmed left item with empty main hand local/remote");require(Probe.depth==0,"Actual left layer balances GL matrix");equal(Probe.armX,-nativeAnchors[slim?1:0],"Actual left anchor mirrors executed native right-arm slim correction");equal(model.bipedLeftArm.rotationPointX,5,"Actual arm anchor restores shared model position");require(Probe.childScale==child,"Actual child model transform");require(Probe.sneakTranslate==sneak,"Actual sneak model transform");
            }
            Probe.reset();Probe.enabled=true;model.slim=true;Probe.failArm=true;model.bipedLeftArm.rotationPointX=5;expectFailure(draw,instance,player);require(Probe.depth==0,"Throwing arm postRender still pops matrix");equal(model.bipedLeftArm.rotationPointX,5,"Throwing arm postRender restores slim model anchor");
            Probe.reset();Probe.failDraw=true;expectFailure(draw,instance,player);require(Probe.depth==0,"Throwing item renderer still pops matrix");equal(model.bipedLeftArm.rotationPointX,5,"Throwing item renderer preserves shared model anchor");
            for(boolean gate:new boolean[]{false,true})for(boolean invisible:new boolean[]{false,true}){Probe.reset();Probe.enabled=gate;view.invisible=invisible;draw.invoke(instance,player,0F,0F,.5F,0F,0F,0F,.0625F,null);require(Probe.draws==(gate?1:0),"Invisible players retain visible held equipment just like native layers");require(Probe.depth==0,"Skipped/visible path leaves no matrix leak");}
            view.invisible=false;Probe.enabled=true;view.off=new ItemStack(new ItemBlock(Blocks.chest));Probe.reset();draw.invoke(instance,player,0F,0F,.5F,0F,0F,0F,.0625F,null);require(Probe.draws==1&&Probe.drawn==view.off,"Actual layer draws a block item in the left hand");require(Probe.blockScale&&Probe.blockRotate,"Actual block-special transform mirrors the native right-hand orientation");require(Probe.depth==0&&model.bipedLeftArm.rotationPointX==5,"Block item render restores model and matrix");
            view.off=null;Probe.reset();draw.invoke(instance,player,0F,0F,.5F,0F,0F,0F,.0625F,null);require(Probe.draws==0&&Probe.depth==0,"Empty confirmed offhand emits no layer");
        }
    }

    private static float[] nativeArmAnchors()throws Exception{
        String name=SELF+"$NativeArmReplay",owner="net/minecraft/client/model/ModelPlayer";ClassNode n=fresh(name,"java/lang/Object");constructor(n);n.fields.add(new FieldNode(ACC_PUBLIC,"smallArms","Z",null,null));n.fields.add(new FieldNode(ACC_PUBLIC,"bipedRightArm","Lnet/minecraft/client/model/ModelRenderer;",null,null));MethodNode arm=copy(method(read(owner),"postRenderArm"));arm.access=ACC_PUBLIC;remapOwner(arm,owner,name);n.methods.add(arm);Class<?> type=define(n);Object instance=type.newInstance();Arm recorder=(Arm)unsafe().allocateInstance(Arm.class);type.getField("bipedRightArm").set(instance,recorder);Method run=type.getMethod("postRenderArm",float.class);float[] anchors=new float[2];for(int slim=0;slim<2;slim++){Probe.reset();recorder.rotationPointX=-5;type.getField("smallArms").setBoolean(instance,slim!=0);run.invoke(instance,.0625F);anchors[slim]=Probe.armX;equal(anchors[slim],slim==0?-5:-4,"Executed native right-arm anchor");equal(recorder.rotationPointX,-5,"Executed native right-arm model position restored");}return anchors;
    }

    private static void expectFailure(Method draw,Object instance,AbstractClientPlayer player)throws Exception{try{draw.invoke(instance,player,0F,0F,.5F,0F,0F,0F,.0625F,null);throw new AssertionError("Expected recorded render failure");}catch(InvocationTargetException failure){require(failure.getCause() instanceof IllegalStateException,"Actual render exception propagates after cleanup");}}
    private static ItemStack shield(){ItemStack shield=new ItemStack(new Item());NBTTagCompound tag=new NBTTagCompound();tag.setInteger("VR|Protocol1_9To1_8|id",442);shield.setTagCompound(tag);return shield;}
    private static TestModel model()throws Exception{TestModel m=(TestModel)unsafe().allocateInstance(TestModel.class);fillArms(m);return m;}
    private static void fillArms(TestModel m)throws Exception{for(Class<?> c=ModelPlayer.class;c!=null&&c!=Object.class;c=c.getSuperclass())for(Field f:c.getDeclaredFields())if(f.getType()==ModelRenderer.class){f.setAccessible(true);f.set(m,unsafe().allocateInstance(Arm.class));}}
    public static final class View{ItemStack main,off;boolean using,sneak,invisible;int count;float swing;View(ItemStack main,ItemStack off,boolean using,int count){this.main=main;this.off=off;this.using=using;this.count=count;}}
    public static final class Probe{
        static boolean enabled,failArm,failDraw,childScale,sneakTranslate,blockScale,blockRotate;static int depth,draws;static float armX;static ItemStack drawn;static DrawRenderer renderer;
        static void reset(){failArm=failDraw=childScale=sneakTranslate=blockScale=blockRotate=false;depth=draws=0;armX=Float.NaN;drawn=null;}
        public static boolean active(){return enabled;}public static ItemStack get(EntityPlayer p){return views.get(p).off;}public static boolean using(EntityPlayer p){return views.get(p).using;}public static float swingProgress(EntityPlayer p,float partial){return views.get(p).swing;}
        public static void handAnchor(boolean left){ }
        public static void renderThirdPerson(EntityLivingBase entity,ItemStack shield,boolean left){draws++;drawn=shield;if(failDraw)throw new IllegalStateException("Recorded shield failure");}
        public static Minecraft getMinecraft(){return null;}public static ItemRenderer getItemRenderer(Minecraft ignored){return renderer;}
        public static void pushMatrix(){depth++;}public static void popMatrix(){depth--;}public static void translate(float x,float y,float z){if(y==.203125F)sneakTranslate=true;}public static void rotate(float a,float x,float y,float z){if(a==-45&&x==0&&y==1&&z==0)blockRotate=true;}public static void scale(float x,float y,float z){if(x==.5F&&y==.5F&&z==.5F)childScale=true;if(x==-.375F&&y==-.375F&&z==.375F)blockScale=true;}
    }
    public static class Local extends EntityPlayerSP{public Local(){super(null,null,null,null);}@Override public ItemStack getHeldItem(){return views.get(this).main;}@Override public int getItemInUseCount(){return views.get(this).count;}@Override public boolean isSpectator(){return false;}@Override public boolean isSneaking(){return views.get(this).sneak;}@Override public boolean isInvisible(){return views.get(this).invisible;}@Override public boolean isWearing(EnumPlayerModelParts p){return true;}}
    public static class Remote extends EntityOtherPlayerMP{public Remote(){super(null,null);}@Override public ItemStack getHeldItem(){return views.get(this).main;}@Override public int getItemInUseCount(){return views.get(this).count;}@Override public boolean isSpectator(){return false;}@Override public boolean isSneaking(){return views.get(this).sneak;}@Override public boolean isInvisible(){return views.get(this).invisible;}@Override public boolean isWearing(EnumPlayerModelParts p){return true;}}
    public static class TestModel extends ModelPlayer implements ModelPlayerOffhandAccessor{boolean slim;public TestModel(){super(0,false);}@Override public boolean boop$offhandSmallArms(){return slim;}}
    public static class Arm extends ModelRenderer{public Arm(){super(null);}@Override public void postRender(float scale){Probe.armX=rotationPointX;if(Probe.failArm)throw new IllegalStateException("Recorded arm failure");}}
    /** Getter-only fixture avoids RendererLivingEntity's eager dynamic-texture static initialization. */
    public static class LayerRenderer{ModelBase model;public ModelBase getMainModel(){return model;}}
    public static class DrawRenderer extends ItemRenderer{public DrawRenderer(){super(null);}@Override public void renderItem(EntityLivingBase entity,ItemStack item,ItemCameraTransforms.TransformType transform){Probe.draws++;Probe.drawn=item;if(Probe.failDraw)throw new IllegalStateException("Recorded item failure");}}
    private static void adapt(MethodNode m,String from,String to){remapOwner(m,from,to);for(AbstractInsnNode i:m.instructions.toArray()){if(i instanceof FrameNode||i instanceof LineNumberNode){m.instructions.remove(i);continue;}if(i instanceof MethodInsnNode){MethodInsnNode c=(MethodInsnNode)i;if(c.owner.equals("xyz/daikirai/via/modern/ViaOffhandBridge")||c.owner.equals("xyz/daikirai/via/modern/ViaOffhandState")||c.owner.equals("net/minecraft/client/renderer/GlStateManager")||c.owner.equals("xyz/daikirai/via/modern/ViaModernShieldRenderer"))c.owner=PROBE;if(c.owner.equals("net/minecraft/client/Minecraft")){c.owner=PROBE;if(c.name.equals("getItemRenderer")){c.setOpcode(INVOKESTATIC);c.desc="(Lnet/minecraft/client/Minecraft;)Lnet/minecraft/client/renderer/ItemRenderer;";}}}}}
    private static void remapOwner(MethodNode m,String from,String to){for(AbstractInsnNode i:m.instructions.toArray()){if(i instanceof FieldInsnNode&&((FieldInsnNode)i).owner.equals(from))((FieldInsnNode)i).owner=to;if(i instanceof MethodInsnNode&&((MethodInsnNode)i).owner.equals(from))((MethodInsnNode)i).owner=to;if(i instanceof TypeInsnNode&&((TypeInsnNode)i).desc.equals(from))((TypeInsnNode)i).desc=to;}}
    private static ClassNode fresh(String n,String parent){ClassNode c=new ClassNode();c.version=V1_8;c.access=ACC_PUBLIC|ACC_SUPER;c.name=n;c.superName=parent;return c;}
    private static void constructor(ClassNode n){MethodNode m=new MethodNode(ACC_PUBLIC,"<init>","()V",null,null);m.instructions.add(new VarInsnNode(ALOAD,0));m.instructions.add(new MethodInsnNode(INVOKESPECIAL,n.superName,"<init>","()V",false));m.instructions.add(new InsnNode(RETURN));n.methods.add(m);}
    private static Class<?> define(ClassNode n){ClassWriter w=new ClassWriter(ClassWriter.COMPUTE_MAXS|ClassWriter.COMPUTE_FRAMES);n.accept(w);final byte[] bytes=w.toByteArray();return new ClassLoader(ViaOffhandThirdPersonCheck.class.getClassLoader()){Class<?> make(){return defineClass(null,bytes,0,bytes.length);}}.make();}
    private static ClassNode read(String n)throws Exception{try(InputStream in=ViaOffhandThirdPersonCheck.class.getClassLoader().getResourceAsStream(n+".class")){ClassNode c=new ClassNode();new ClassReader(in).accept(c,ClassReader.SKIP_FRAMES|ClassReader.SKIP_DEBUG);return c;}}
    private static MethodNode method(ClassNode n,String name){for(Object o:n.methods)if(((MethodNode)o).name.equals(name))return(MethodNode)o;throw new AssertionError(n.name+"."+name);}
    private static MethodNode copy(MethodNode m){MethodNode c=new MethodNode(m.access,m.name,m.desc,m.signature,null);m.accept(c);return c;}
    private static Unsafe unsafe()throws Exception{Field f=Unsafe.class.getDeclaredField("theUnsafe");f.setAccessible(true);return(Unsafe)f.get(null);}
    private static void equal(float a,float b,String message){require(Math.abs(a-b)<1E-6F,message+": "+a+" != "+b);}private static void require(boolean p,String message){assertions++;if(!p)throw new AssertionError(message);}
}
