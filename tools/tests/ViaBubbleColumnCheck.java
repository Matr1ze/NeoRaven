package xyz.daikirai.via.modern;

import com.google.gson.*;
import java.io.*;
import java.lang.reflect.*;
import java.security.Permission;
import java.util.*;
import java.util.zip.*;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.init.Blocks;
import net.minecraft.init.Bootstrap;
import net.minecraft.item.ItemStack;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.chunk.IChunkProvider;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
import sun.misc.Unsafe;

/** Actual production scanner/handler replay against the local official 26.3 bubble bytecode. */
public final class ViaBubbleColumnCheck implements Opcodes {
    private static int assertions;
    private static final Map<BlockPos,Integer> SOURCE = new HashMap<BlockPos,Integer>();
    private static final Map<BlockPos,Integer> CLASSIC = new HashMap<BlockPos,Integer>();
    private static JsonArray identities;
    private static Method apply, direction, openSurface;
    private static int up, down, water, signWet, signDry, glass;

    public static void main(String[] args) throws Exception {
        System.setSecurityManager(new SecurityManager() {
            @Override public void checkPermission(Permission p) { }
            @Override public void checkConnect(String h,int p) { throw new SecurityException("No sockets"); }
            @Override public void checkListen(int p) { throw new SecurityException("No sockets"); }
        });
        Field flag = Bootstrap.class.getDeclaredField("alreadyRegistered"); flag.setAccessible(true); flag.setBoolean(null,true);
        Block.registerBlocks();
        try (InputStream in = ViaBubbleColumnCheck.class.getResourceAsStream("/assets/boop/via/blockstates-26.3.json")) {
            identities = new JsonParser().parse(new InputStreamReader(in,"UTF-8")).getAsJsonArray();
        }
        up=find("bubble_column","drag","false"); down=find("bubble_column","drag","true");
        water=find("water","level","0"); signWet=find("oak_sign","waterlogged","true"); signDry=find("oak_sign","waterlogged","false"); glass=find("glass",null,null);
        Class<?> production = new ProductionLoader().loadClass("xyz.daikirai.via.modern.ViaModernBubbleColumns");
        apply=production.getMethod("apply",EntityLivingBase.class);
        direction=production.getDeclaredMethod("direction",int.class); direction.setAccessible(true);
        openSurface=production.getDeclaredMethod("openSurface",World.class,BlockPos.class); openSurface.setAccessible(true);
        metadata(); hook(); fixtures(); oracle(args[0]);
        System.out.println("PASS ViaBubbleColumnCheck ("+assertions+" assertions; exact official 26.3 numeric oracle, source-world fixtures, no sockets or OpenGL)");
    }

    private static void metadata() throws Exception {
        for(int i=0;i<identities.size();i++) {
            JsonArray row=identities.get(i).getAsJsonArray();
            int expected=row.get(0).getAsString().equals("bubble_column") ? (row.get(1).getAsJsonObject().get("drag").getAsBoolean()?-1:1) : 0;
            require(((Integer)direction.invoke(null,i))==expected,"Exact source direction id="+i);
        }
        require((Integer)direction.invoke(null,-1)==0 && (Integer)direction.invoke(null,65535)==0,"Unknown source cells cannot synthesize bubbles");
    }

    private static void hook() throws Exception {
        ClassNode nativeLiving=read("net/minecraft/entity/EntityLivingBase");
        MethodNode update=method(nativeLiving,"onLivingUpdate"); int calls=0;
        for(AbstractInsnNode n:update.instructions.toArray()) if(n instanceof MethodInsnNode) {
            MethodInsnNode m=(MethodInsnNode)n;
            if(m.owner.equals("net/minecraft/entity/EntityLivingBase") && m.name.equals("moveEntityWithHeading") && m.desc.equals("(FF)V"))calls++;
        }
        require(calls==1,"Native onLivingUpdate has exactly one precise post-travel injection target");
        MethodNode handler=method(read("xyz/daikirai/mixin/via/entity/MixinEntityLivingBaseFluidVia"),"boop$modernBubbleColumns");
        String annotation=flatten(handler.visibleAnnotations)+flatten(handler.invisibleAnnotations);
        require(annotation.contains("onLivingUpdate") && annotation.contains("moveEntityWithHeading(FF)V") && annotation.contains("AFTER"),"Bubble effects are wired after complete drag/gravity travel");
        require(annotation.contains("require, 1") && annotation.contains("allow, 1"),"Hook fails closed if native travel target drifts");
        int scanCalls=0;
        for(AbstractInsnNode n:handler.instructions.toArray())if(n instanceof MethodInsnNode && ((MethodInsnNode)n).owner.equals("xyz/daikirai/via/modern/ViaModernBubbleColumns") && ((MethodInsnNode)n).name.equals("afterTravel"))scanCalls++;
        require(scanCalls==1,"Actual mixin invokes production source scanner exactly once");
        MethodNode legacy=method(read("xyz/daikirai/mixin/via/entity/MixinEntityLivingBaseFluidVia"),"boop$legacyBubbleColumns");
        String legacyAnnotation=flatten(legacy.visibleAnnotations)+flatten(legacy.invisibleAnnotations);
        require(legacyAnnotation.contains("moveEntityWithHeading")&&legacyAnnotation.contains("moveEntity(DDD)V")&&legacyAnnotation.contains("AFTER")&&legacyAnnotation.contains("require, 3"),"Legacy phase is attached immediately after all three native move branches");
        int moves=0;for(AbstractInsnNode n:method(nativeLiving,"moveEntityWithHeading").instructions.toArray())if(n instanceof MethodInsnNode&&((MethodInsnNode)n).name.equals("moveEntity")&&((MethodInsnNode)n).desc.equals("(DDD)V"))moves++;
        require(moves==3,"Legacy phase exact three-call selector matches actual Forge bytecode");
    }

    private static void fixtures() throws Exception {
        Grid world=(Grid)unsafe().allocateInstance(Grid.class);world.blocks=new HashMap<BlockPos,IBlockState>();world.loaded=true;
        Body body=(Body)unsafe().allocateInstance(Body.class);body.worldObj=world;body.modern=true;body.post=true;
        BlockPos pos=new BlockPos(0,0,0),above=pos.up();
        box(body,.2,.1,.2,.8,.9,.8);
        for(boolean drag:new boolean[]{false,true})for(boolean surface:new boolean[]{false,true}) {
            SOURCE.clear();world.blocks.clear();SOURCE.put(pos,drag?down:up);SOURCE.put(above,surface?0:water);
            world.blocks.put(pos,Blocks.water.getDefaultState());
            if(!surface)world.blocks.put(above,Blocks.water.getDefaultState());
            body.motionX=.12;body.motionZ=-.07;body.motionY=0;body.fallDistance=5;
            apply.invoke(null,body);
            equal(body.motionY,drag?-.03:(surface?.1:.06),"Source direction and water/air above choose correct force");
            equal(body.motionX,.12,"Bubble scanner retains horizontal X");equal(body.motionZ,-.07,"Bubble scanner retains horizontal Z");
            equal(body.fallDistance,surface?5:0,"Only inside-column vanilla handler resets fall distance");
        }
        SOURCE.clear();SOURCE.put(pos,up);SOURCE.put(above,glass);world.blocks.clear();world.blocks.put(above,Blocks.air.getDefaultState());
        require(!(Boolean)openSurface.invoke(null,world,above),"Modern solid ceiling wins even when its native proxy is air");
        SOURCE.put(above,signWet);
        require(!(Boolean)openSurface.invoke(null,world,above),"Waterlogged non-colliding block is not an exposed water surface");
        SOURCE.put(above,signDry);
        require((Boolean)openSurface.invoke(null,world,above),"Dry sign has empty collision and fluid, like vanilla surface predicate");
        SOURCE.remove(above);world.blocks.put(above,Blocks.water.getDefaultState());
        require(!(Boolean)openSurface.invoke(null,world,above),"Unobserved source cell retains native water above");
        SOURCE.clear();SOURCE.put(pos,water);body.motionY=.04;apply.invoke(null,body);equal(body.motionY,.04,"Plain water remains plain water");
        SOURCE.put(pos,find("soul_sand",null,null));apply.invoke(null,body);equal(body.motionY,.04,"Bare soul sand never synthesizes a column");
        SOURCE.put(pos,up);SOURCE.put(above,up);SOURCE.put(above.up(),0);world.blocks.clear();
        box(body,.2,.1,.2,.8,1.9,.8);body.motionY=0;body.fallDistance=9;apply.invoke(null,body);
        equal(body.motionY,.06+.1,"Tall body receives each overlapped column block once, lower inside then exposed top");
        equal(body.fallDistance,0,"Lower submerged cell clears accumulated fall distance");
        box(body,1,.1,.2,1.6,.9,.8);body.motionY=0;apply.invoke(null,body);equal(body.motionY,0,"Touching a column boundary without overlap does not accelerate");
        box(body,.9998,.1,.2,1.5998,.9,.8);body.motionY=0;apply.invoke(null,body);equal(body.motionY,.06,"Modern thin overlap below the native .001 inset still accelerates");
        box(body,.2,.1,.2,.8,.9,.8);
        for(int mode=0;mode<4;mode++) {
            body.modern=mode!=0;body.noClip=mode==1;body.isDead=mode==2;world.loaded=mode!=3;body.motionY=.123;
            apply.invoke(null,body);equal(body.motionY,.123,"Inactive/native/noclip/dead/unloaded mode remains unchanged: "+mode);
        }
        body.modern=true;body.noClip=false;body.isDead=false;world.loaded=true;
        body.modern=false;body.legacy=true;
        for(boolean drag:new boolean[]{false,true})for(boolean surface:new boolean[]{false,true}) {
            SOURCE.clear();CLASSIC.clear();world.blocks.clear();CLASSIC.put(pos,drag?3:2);CLASSIC.put(above,surface?0:1);
            body.motionY=0;body.fallDistance=5;apply.invoke(null,body);
            equal(body.motionY,drag?-.03:(surface?.1:.06),"Older modern server uses shared 1.13 source classification");
            require((Boolean)new ProductionLoader().loadClass("xyz.daikirai.via.modern.ViaModernBubbleColumns").getMethod("inColumn",EntityLivingBase.class).invoke(null,body),"Older bubble column enables local water correction");
        }
        CLASSIC.clear();CLASSIC.put(pos,2);CLASSIC.put(above,4);world.blocks.clear();
        for(boolean open:new boolean[]{false,true}) {
            body.open=open;body.motionY=0;apply.invoke(null,body);
            equal(body.motionY,open?.1:.06,"Surface predicate follows selected version: zero-shape non-air above");
        }
        body.open=false;body.post=false;CLASSIC.put(above,1);
        box(body,.9998,.1,.2,1.5998,.9,.8);
        for(boolean oldInset:new boolean[]{false,true}) {
            body.oldInset=oldInset;body.motionY=0;apply.invoke(null,body);
            equal(body.motionY,oldInset?0:.06,".001 and 1e-7 scan insets follow the exact early/late classic version");
        }
        body.oldInset=false;box(body,.2,.1,.2,.8,.9,.8);
        Class<?> phases = new ProductionLoader().loadClass("xyz.daikirai.via.modern.ViaModernBubbleColumns");
        Method during=phases.getMethod("afterMove",EntityLivingBase.class),after=phases.getMethod("afterTravel",EntityLivingBase.class);
        CLASSIC.clear();CLASSIC.put(pos,2);CLASSIC.put(above,1);world.blocks.clear();
        for(boolean post:new boolean[]{false,true}) {
            body.post=post;body.motionY=0;
            during.invoke(null,body);
            body.motionY=ViaModernFluidMovement.fallingAfterWaterDrag(body.motionY*(double).8F,true,false);
            after.invoke(null,body);
            double expected=post?-.005+.06:.06*(double).8F-.005;
            equal(body.motionY,expected,"Version selects exactly one effect phase relative to water drag/gravity");
        }
        CLASSIC.clear();body.modern=true;body.legacy=false;
        for(boolean drag:new boolean[]{false,true}) {
            SOURCE.clear();SOURCE.put(pos,drag?down:up);SOURCE.put(above,water);body.motionY=0;
            double expected=0;
            for(int tick=0;tick<200;tick++) {
                boolean falling=body.motionY<=0;
                body.motionY=ViaModernFluidMovement.fallingAfterWaterDrag(body.motionY*(double).8F,falling,false);
                apply.invoke(null,body);
                boolean expectedFalling=expected<=0;
                expected=ViaModernFluidMovement.fallingAfterWaterDrag(expected*(double).8F,expectedFalling,false);
                expected=drag?Math.max(-.3,expected-.03):Math.min(.7,expected+.06);
                equal(body.motionY,expected,"Repeated complete water-travel then source block effects tick="+tick);
            }
            require(drag?body.motionY<-.17:body.motionY>.27,"Column force actually overcomes ordinary water gravity in direction "+drag);
        }
    }

    private static void oracle(String jarPath) throws Exception {
        ClassNode vanilla;
        try(ZipFile zip=new ZipFile(jarPath);InputStream in=zip.getInputStream(zip.getEntry("net/minecraft/world/entity/Entity.class"))) {
            ByteArrayOutputStream bytes=new ByteArrayOutputStream();byte[] buffer=new byte[8192];int n;while((n=in.read(buffer))!=-1)bytes.write(buffer,0,n);
            byte[] data=bytes.toByteArray();data[6]=0;data[7]=52;vanilla=new ClassNode();new ClassReader(data).accept(vanilla,ClassReader.SKIP_FRAMES|ClassReader.SKIP_DEBUG);
        }
        String name="xyz/daikirai/via/modern/BubbleColumnOfficialOracle",body=internal(OracleBody.class),vector=internal(Vector.class);
        ClassWriter writer=new ClassWriter(ClassWriter.COMPUTE_FRAMES|ClassWriter.COMPUTE_MAXS);
        writer.visit(V1_8,ACC_PUBLIC,name,null,"java/lang/Object",null);
        for(String methodName:new String[]{"handleOnInsideBubbleColumn","handleOnAboveBubbleColumn"}) {
            MethodNode extracted=method(vanilla,methodName);extracted.access=ACC_PUBLIC|ACC_STATIC;extracted.desc=remap(extracted.desc,body,vector);
            for(AbstractInsnNode n:extracted.instructions.toArray()) {
                if(n instanceof FieldInsnNode) {FieldInsnNode f=(FieldInsnNode)n;f.owner=f.owner.equals("net/minecraft/world/phys/Vec3")?vector:body;f.desc=remap(f.desc,body,vector);}
                if(n instanceof MethodInsnNode) {MethodInsnNode m=(MethodInsnNode)n;
                    if(m.name.equals("sendBubbleColumnParticles")){m.owner=internal(Fixture.class);m.name="particles";}
                    else if(m.owner.equals("net/minecraft/world/entity/Entity"))m.owner=body;
                    else require(m.owner.equals("java/lang/Math"),"Unexpected official bubble dependency: "+m.owner);
                    m.desc=remap(m.desc,body,vector);
                }
            }
            extracted.accept(writer);
        }
        writer.visitEnd();Class<?> type=new OracleLoader().define(writer.toByteArray());
        Method inside=type.getMethod("handleOnInsideBubbleColumn",OracleBody.class,boolean.class);
        Method above=type.getMethod("handleOnAboveBubbleColumn",OracleBody.class,boolean.class,Object.class);
        for(boolean drag:new boolean[]{false,true})for(boolean surface:new boolean[]{false,true})for(int i=-2500;i<=2500;i++) {
            double y=i/1000D;OracleBody oracle=new OracleBody();oracle.motion=new Vector(.17,y,-.11);oracle.fall=6;
            if(surface)above.invoke(null,oracle,drag,null);else inside.invoke(null,oracle,drag);
            equal(ViaModernBubbleColumns.velocity(y,drag,surface),oracle.motion.y,"Exact official double result direction="+drag+" surface="+surface+" y="+y);
            equal(oracle.motion.x,.17,"Official oracle keeps horizontal X");equal(oracle.motion.z,-.11,"Official oracle keeps horizontal Z");
            equal(oracle.fall,surface?6:0,"Official oracle resets fall distance inside only");
        }
    }

    public static final class Fixture {
        public static boolean modern(EntityLivingBase e){return ((Body)e).modern;}
        public static boolean bubbles(EntityLivingBase e){return ((Body)e).modern||((Body)e).legacy;}
        public static boolean post(EntityLivingBase e){return ((Body)e).post;}
        public static boolean open(EntityLivingBase e){return ((Body)e).modern||((Body)e).open;}
        public static double inset(EntityLivingBase e){Body b=(Body)e;return b.modern||b.post?(double)1.0E-5F:b.oldInset?.001D:1.0E-7D;}
        public static int at(BlockPos p){Integer n=CLASSIC.get(p);return n==null?0:n;}
        public static int state(BlockPos p){Integer n=SOURCE.get(p);return n==null?-1:n;}
        public static boolean append(int source,BlockPos pos,AxisAlignedBB cell,List<AxisAlignedBB> boxes,Entity entity){return ViaModernWorldCollision.append(source,pos,cell,boxes,entity);}
        public static void particles(Object world,Object pos){ }
    }
    public static class OracleBody {
        public Vector motion;public double fall;public Object level;
        public boolean canSimulateMovement(){return true;}
        public Vector getDeltaMovement(){return motion;}
        public void setDeltaMovement(double x,double y,double z){motion=new Vector(x,y,z);}
        public void resetFallDistance(){fall=0;}
    }
    public static final class Vector {public final double x,y,z;Vector(double x,double y,double z){this.x=x;this.y=y;this.z=z;}}
    public static final class Grid extends World {
        public Map<BlockPos,IBlockState> blocks;public boolean loaded;
        private Grid(){super(null,null,null,null,true);}
        @Override protected IChunkProvider createChunkProvider(){return null;}
        @Override protected int getRenderDistanceChunks(){return 8;}
        @Override public IBlockState getBlockState(BlockPos pos){IBlockState s=blocks.get(pos);return s==null?Blocks.air.getDefaultState():s;}
        @Override public boolean isAreaLoaded(BlockPos a,BlockPos b){return loaded;}
    }
    public static final class Body extends EntityLivingBase {
        public boolean modern,legacy,post,oldInset,open;
        private Body(){super(null);}
        @Override public ItemStack getHeldItem(){return null;}
        @Override public ItemStack getEquipmentInSlot(int s){return null;}
        @Override public ItemStack getCurrentArmor(int s){return null;}
        @Override public void setCurrentItemOrArmor(int s,ItemStack stack){ }
        @Override public ItemStack[] getInventory(){return new ItemStack[0];}
    }
    private static final class ProductionLoader extends ClassLoader {
        ProductionLoader(){super(ViaBubbleColumnCheck.class.getClassLoader());}
        @Override protected Class<?> loadClass(String name,boolean resolve)throws ClassNotFoundException {
            if(!name.startsWith("xyz.daikirai.via.modern.ViaModernBubbleColumns"))return super.loadClass(name,resolve);
            Class<?> loaded=findLoadedClass(name);
            if(loaded!=null)return loaded;
            try {
                ClassNode node=read(name.replace('.','/'));
                for(MethodNode method:node.methods)for(AbstractInsnNode n:method.instructions.toArray())if(n instanceof MethodInsnNode) {
                    MethodInsnNode m=(MethodInsnNode)n;
                    if(m.owner.equals("xyz/daikirai/via/modern/ViaHooks")){m.owner=internal(Fixture.class);m.name=m.name.equals("nativeBubbleColumnPhysics")?"bubbles":m.name.equals("nativeBubbleColumnEffectsAfterTravel")?"post":m.name.equals("nativeBubbleColumnInset")?"inset":m.name.equals("nativeBubbleColumnOpenSurface")?"open":"modern";}
                    if(m.owner.equals("xyz/daikirai/via/modern/ViaModernWorldProtocol")||m.owner.equals("xyz/daikirai/via/modern/ViaBubbleColumnProtocol"))m.owner=internal(Fixture.class);
                    if(m.owner.equals("xyz/daikirai/via/modern/ViaModernWorldCollision") && m.name.equals("append"))m.owner=internal(Fixture.class);
                }
                ClassWriter writer=new ClassWriter(ClassWriter.COMPUTE_MAXS);node.accept(writer);byte[] bytes=writer.toByteArray();
                loaded=defineClass(name,bytes,0,bytes.length);if(resolve)resolveClass(loaded);return loaded;
            }catch(Exception e){throw new ClassNotFoundException(name,e);}
        }
    }
    private static final class OracleLoader extends ClassLoader {Class<?> define(byte[] bytes){return defineClass(null,bytes,0,bytes.length);}}
    private static String remap(String d,String body,String vector){return d.replace("net/minecraft/world/entity/Entity",body).replace("net/minecraft/world/phys/Vec3",vector).replace("Lnet/minecraft/world/level/Level;","Ljava/lang/Object;").replace("Lnet/minecraft/core/BlockPos;","Ljava/lang/Object;");}
    private static String internal(Class<?> c){return c.getName().replace('.','/');}
    private static ClassNode read(String name)throws Exception{try(InputStream in=ViaBubbleColumnCheck.class.getClassLoader().getResourceAsStream(name+".class")){if(in==null)throw new AssertionError("Missing "+name);ClassNode node=new ClassNode();new ClassReader(in).accept(node,0);return node;}}
    private static MethodNode method(ClassNode n,String name){for(MethodNode m:n.methods)if(m.name.equals(name))return m;throw new AssertionError("Missing "+n.name+"."+name);}
    private static String flatten(Object value){if(value==null)return "";if(value instanceof AnnotationNode)return flatten(((AnnotationNode)value).values);if(value instanceof List){StringBuilder b=new StringBuilder();for(Object x:(List<?>)value)b.append(flatten(x)).append(", ");return b.toString();}if(value instanceof String[])return Arrays.toString((String[])value);return String.valueOf(value);}
    private static int find(String name,String property,String value){for(int i=0;i<identities.size();i++){JsonArray row=identities.get(i).getAsJsonArray();JsonObject p=row.get(1).getAsJsonObject();if(row.get(0).getAsString().equals(name)&&(property==null||p.has(property)&&p.get(property).getAsString().equals(value)))return i;}throw new AssertionError(name+" "+property+"="+value);}
    private static Unsafe unsafe()throws Exception{Field f=Unsafe.class.getDeclaredField("theUnsafe");f.setAccessible(true);return (Unsafe)f.get(null);}
    private static void box(Body b,double a,double c,double d,double e,double f,double g){b.setEntityBoundingBox(new AxisAlignedBB(a,c,d,e,f,g));}
    private static void equal(double a,double b,String m){require(Double.doubleToLongBits(a)==Double.doubleToLongBits(b)||a==b,m+": "+a+" != "+b);}
    private static void require(boolean ok,String message){assertions++;if(!ok)throw new AssertionError(message);}
}
