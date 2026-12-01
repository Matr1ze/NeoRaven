package xyz.daikirai.via.modern;

import net.minecraft.block.*;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.init.Blocks;
import net.minecraft.init.Bootstrap;
import net.minecraft.util.*;
import net.minecraft.world.World;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import sun.misc.Unsafe;
import java.io.*;
import java.lang.reflect.*;
import java.security.Permission;
import java.util.*;
import java.util.zip.*;

/** Executes official 26.3 VoxelShape and LocalPlayer arithmetic and actual compiled compatibility handlers. */
public final class ViaModernCollisionParityCheck implements Opcodes {
    private static final String SELF = ViaModernCollisionParityCheck.class.getName().replace('.', '/');
    private static final String CELL = SELF + "$CellShape", BOX = SELF + "$CellBox", CYCLE = SELF + "$Cycle";
    private static final String AXIS = "net/minecraft/util/EnumFacing$Axis", ORACLE = SELF + "$OfficialCell";
    private static final String MINOR = SELF + "$OfficialMinor", SNOW = SELF + "$OfficialSnow";
    private static int assertions;
    private static boolean enabled;
    private static final Map<BlockPos,IBlockState> states = new HashMap<BlockPos,IBlockState>();
    private static Method clip, heights;
    private static Constructor<?> cell;
    private ViaModernCollisionParityCheck() { }

    public static void main(String[] args) throws Exception {
        if (args.length == 0 || !args[0].endsWith(".jar")) throw new IllegalArgumentException("Pass exact official 26.3 jar");
        System.setSecurityManager(new SecurityManager() {
            @Override public void checkPermission(Permission p) { }
            @Override public void checkConnect(String host,int port) { throw new SecurityException("No sockets allowed"); }
            @Override public void checkListen(int port) { throw new SecurityException("No sockets allowed"); }
            @Override public void checkAccept(String host,int port) { throw new SecurityException("No sockets allowed"); }
        });
        voxelOracle(args[0]);
        epsilonAndStepReplay();
        minorOracle(args[0]);
        snowOracle(args[0]);
        Field registered=Bootstrap.class.getDeclaredField("alreadyRegistered"); registered.setAccessible(true); registered.setBoolean(null,true); Block.registerBlocks();
        fenceAndHandlerReplay();
        System.out.println("Official VoxelShape.collideX, Entity candidate-step heights, Mth sine-table generator, LocalPlayer 8-degree collision and SnowLayerBlock collision bytecode executed; single-cell grid/world fixtures only.");
        System.out.println("PASS ViaModernCollisionParityCheck ("+assertions+" assertions; no sockets opened)");
    }

    private static void voxelOracle(String jar) throws Exception {
        ClassNode target=fresh(ORACLE,CELL);
        MethodNode init=new MethodNode(ACC_PUBLIC,"<init>","([D)V",null,null);
        init.instructions.add(new VarInsnNode(ALOAD,0));init.instructions.add(new VarInsnNode(ALOAD,1));
        init.instructions.add(new MethodInsnNode(INVOKESPECIAL,CELL,"<init>","([D)V",false));init.instructions.add(new InsnNode(RETURN));target.methods.add(init);
        MethodNode collide=method(official(jar,"net/minecraft/world/phys/shapes/VoxelShape"),"collideX"); collide.name="clip";collide.access=ACC_PUBLIC;
        remap(collide,new String[][]{{"net/minecraft/world/phys/shapes/VoxelShape",ORACLE},{"net/minecraft/world/phys/shapes/DiscreteVoxelShape",SELF+"$CellGrid"},{"net/minecraft/core/Direction$Axis",AXIS},{"net/minecraft/core/AxisCycle",CYCLE},{"net/minecraft/world/phys/AABB",BOX}});
        target.methods.add(collide);
        MethodNode collect=method(official(jar,"net/minecraft/world/entity/Entity"),"collectCandidateStepUpHeights");collect.name="heights";collect.access=ACC_PUBLIC|ACC_STATIC;
        remap(collect,new String[][]{{"net/minecraft/world/phys/shapes/VoxelShape",CELL},{"net/minecraft/core/Direction$Axis",AXIS},{"net/minecraft/world/phys/AABB",BOX}});target.methods.add(collect);
        Class<?> type=define(target);cell=type.getConstructor(double[].class);clip=type.getMethod("clip",Cycle.class,CellBox.class,double.class);heights=type.getMethod("heights",CellBox.class,List.class,float.class,float.class);
    }

    private static void epsilonAndStepReplay() throws Exception {
        double eps=1E-7D;
        double[] offsets={-2*eps,-eps,Math.nextUp(-eps),-eps/2,0,eps/2,Math.nextDown(eps),eps,2*eps,.125D};
        double[] speeds={Math.nextDown(eps),eps,Math.nextUp(eps),.1D,.42D};
        List<double[]> obstacle=Collections.singletonList(new double[]{0,0,0,1,1,1});
        for(int axis=0;axis<3;axis++)for(int sign:new int[]{-1,1})for(double gap:offsets)for(double edge:offsets)for(double speed:speeds){
            double[] box={.2,.2,.2,.8,.8,.8};
            box[axis]=sign>0?-.6D-gap:1+gap;box[axis+3]=box[axis]+.6D;
            int other=(axis+1)%3;box[other]=1+edge;box[other+3]=1.6D+edge;
            double[] move=new double[3];move[axis]=sign*speed;
            equal(ViaModernCollisionPhysics.collide(box,move[0],move[1],move[2],obstacle),officialCollide(box,move,obstacle),"Executed official epsilon axis="+axis);
        }
        Random random=new Random(0x263E75110L);
        for(int sample=0;sample<1200;sample++){
            double[] box={-.3,1,-.3,.3,2.8,.3},move={random.nextDouble()*2-1,random.nextDouble()*.8-.4,random.nextDouble()*2-1};
            List<double[]> shapes=new ArrayList<double[]>();shapes.add(new double[]{-3,0,-3,3,1,3});
            for(int n=0;n<4;n++){double x=random.nextInt(5)*.5-1,z=random.nextInt(5)*.5-1,h=random.nextInt(7)*.125;shapes.add(new double[]{x,1,z,x+.5,1+h,z+.5});}
            equal(ViaModernCollisionPhysics.collide(box,move[0],move[1],move[2],shapes),officialCollide(box,move,shapes),"Executed official multi-shape X/Z ordering");
        }
        double[] box={-.3,1,-.3,.3,2.8,.3};
        for(double h:new double[]{.0625,.125,.25,.375,.5,.6,.625,1,1.5})for(double roof:new double[]{3.1,3.3,5})for(boolean falling:new boolean[]{false,true}){
            double[] start=box.clone();if(falling){start[1]+=.2;start[4]+=.2;}
            List<double[]> shapes=Arrays.asList(new double[]{-4,0,-4,4,1,4},new double[]{.5,1,-.5,1.5,1+h,.5},new double[]{-1,roof,-1,2,6,1});
            double y=falling?-.3:-.08;double[] normal=officialCollide(start,new double[]{.7,y,.3},shapes);
            double[] base=start.clone();if(normal[1]!=y&&y<0){base[1]+=normal[1];base[4]+=normal[1];}
            List<Object> cells=new ArrayList<Object>();for(double[] shape:shapes)cells.add(cell.newInstance((Object)shape));
            float[] candidates=(float[])heights.invoke(null,new CellBox(base),cells,.6F,(float)normal[1]);double[] expected=normal;
            for(float candidate:candidates){double[] resolved=officialCollide(base,new double[]{.7,candidate,.3},shapes);if(resolved[0]*resolved[0]+resolved[2]*resolved[2]>normal[0]*normal[0]+normal[2]*normal[2]){resolved[1]-=start[1]-base[1];expected=resolved;break;}}
            equal(ViaModernCollisionPhysics.step(start,.7,y,.3,normal,.6F,shapes),expected,"Executed official candidate step paths");
        }
        double[] crossing={.2,1,.2,.8,2.8,.8};
        equal(ViaModernCollisionPhysics.collide(crossing,0,-2,0,Collections.singletonList(new double[]{0,0,0,1,0,1})),new double[]{0,-2,0},"Empty snow is not a zero-height floor");
    }

    private static double[] officialCollide(double[] original,double[] request,List<double[]> shapes) throws Exception{
        if(shapes.isEmpty())return request.clone();double[] box=original.clone(),result=new double[3];
        for(int axis:Math.abs(request[0])<Math.abs(request[2])?new int[]{1,2,0}:new int[]{1,0,2}){
            double speed=request[axis];if(speed==0)continue;
            for(double[] shape:shapes){if(Math.abs(speed)<1E-7D){speed=0;break;}speed=(Double)clip.invoke(cell.newInstance((Object)shape),Cycle.values()[(3-axis)%3],new CellBox(box),speed);}
            result[axis]=speed;box[axis]+=speed;box[axis+3]+=speed;
        }return result;
    }

    private static void minorOracle(String jar) throws Exception{
        ClassNode target=fresh(MINOR,"java/lang/Object");constructor(target);
        for(String f:new String[]{"yaw","xxa","zza"})target.fields.add(new FieldNode(ACC_PUBLIC,f,"F",null,null));target.fields.add(new FieldNode(ACC_PUBLIC|ACC_STATIC,"SIN","[F",null,null));
        MethodNode getYaw=new MethodNode(ACC_PUBLIC,"getYRot","()F",null,null);getYaw.instructions.add(new VarInsnNode(ALOAD,0));getYaw.instructions.add(new FieldInsnNode(GETFIELD,MINOR,"yaw","F"));getYaw.instructions.add(new InsnNode(FRETURN));target.methods.add(getYaw);
        ClassNode mth=official(jar,"net/minecraft/util/Mth");
        for(String name:new String[]{"sin","cos","lambda$static$0"}){MethodNode m=method(mth,name);m.access=ACC_PUBLIC|ACC_STATIC;remap(m,new String[][]{{"net/minecraft/util/Mth",MINOR}});target.methods.add(m);}
        MethodNode square=new MethodNode(ACC_PUBLIC|ACC_STATIC,"square","(D)D",null,null);square.instructions.add(new VarInsnNode(DLOAD,0));square.instructions.add(new VarInsnNode(DLOAD,0));square.instructions.add(new InsnNode(DMUL));square.instructions.add(new InsnNode(DRETURN));target.methods.add(square);
        MethodNode minor=method(official(jar,"net/minecraft/client/player/LocalPlayer"),"isHorizontalCollisionMinor");minor.name="minor";minor.access=ACC_PUBLIC;
        remap(minor,new String[][]{{"net/minecraft/client/player/LocalPlayer",MINOR},{"net/minecraft/world/phys/Vec3",SELF+"$Resolved"},{"net/minecraft/util/Mth",MINOR}});target.methods.add(minor);
        Class<?> type=define(target);float[] sin=new float[65536];type.getMethod("lambda$static$0",float[].class).invoke(null,(Object)sin);type.getField("SIN").set(null,sin);Object instance=type.newInstance();Method method=type.getMethod("minor",Resolved.class);
        Random random=new Random(0x2638DE6L);
        for(int n=0;n<2200;n++){float yaw=(random.nextFloat()-.5F)*3000,strafe=random.nextInt(3)-1,forward=random.nextInt(3)-1;double x=(random.nextDouble()-.5D)*.8,z=(random.nextDouble()-.5D)*.8;type.getField("yaw").setFloat(instance,yaw);type.getField("xxa").setFloat(instance,strafe);type.getField("zza").setFloat(instance,forward);require((Boolean)method.invoke(instance,new Resolved(x,z))==ViaModernCollisionPhysics.minorHorizontalCollision(yaw,strafe,forward,x,z),"Executed official eight-degree test");}
        require(ViaModernCollisionPhysics.minorHorizontalCollision(0,0,1,0,.05),"Short but aligned motion remains minor; reference 75% distance rule is wrong");
        require(!ViaModernCollisionPhysics.minorHorizontalCollision(0,0,1,.15,.2),"Wall substantially redirects movement");
        require(!ViaModernCollisionPhysics.minorHorizontalCollision(0,0,0,0,.3),"No input is not minor");
        require(!ViaModernCollisionPhysics.minorHorizontalCollision(0,0,1,0,.001),"Tiny resolved length is not minor");
        for(double angle:new double[]{7.999,8,8.001}){double radians=Math.toRadians(angle);type.getField("yaw").setFloat(instance,0);type.getField("xxa").setFloat(instance,0);type.getField("zza").setFloat(instance,1);double x=.3*Math.sin(radians),z=.3*Math.cos(radians);require((Boolean)method.invoke(instance,new Resolved(x,z))==ViaModernCollisionPhysics.minorHorizontalCollision(0,0,1,x,z),"Executed official angle boundary");}
    }

    private static void snowOracle(String jar) throws Exception{
        ClassNode source=official(jar,"net/minecraft/world/level/block/SnowLayerBlock"),target=fresh(SNOW,"java/lang/Object");constructor(target);
        target.fields.add(new FieldNode(ACC_PUBLIC|ACC_STATIC,"SHAPES","[L"+CELL+";",null,null));target.fields.add(new FieldNode(ACC_PUBLIC|ACC_STATIC,"LAYERS","Ljava/lang/Object;",null,null));
        for(String name:new String[]{"getCollisionShape","lambda$static$0"}){MethodNode m=method(source,name);m.name=name.equals("getCollisionShape")?"snow":"shape";m.access=ACC_PUBLIC|(name.equals("getCollisionShape")?0:ACC_STATIC);remap(m,new String[][]{{"net/minecraft/world/level/block/SnowLayerBlock",SNOW},{"net/minecraft/world/level/block/state/BlockState",SELF+"$SnowState"},{"net/minecraft/world/level/block/state/properties/IntegerProperty","java/lang/Object"},{"net/minecraft/world/level/block/state/properties/Property","java/lang/Object"},{"net/minecraft/world/level/BlockGetter","java/lang/Object"},{"net/minecraft/core/BlockPos","java/lang/Object"},{"net/minecraft/world/phys/shapes/CollisionContext","java/lang/Object"},{"net/minecraft/world/phys/shapes/VoxelShape",CELL},{"net/minecraft/world/level/block/Block",CELL}});target.methods.add(m);}
        Class<?> type=define(target);CellShape[] shapes=new CellShape[9];for(int n=0;n<9;n++)shapes[n]=(CellShape)type.getMethod("shape",int.class).invoke(null,n);type.getField("SHAPES").set(null,shapes);
        Method get=type.getMethod("snow",SnowState.class,Object.class,Object.class,Object.class);Object instance=type.newInstance();
        for(int n=1;n<=8;n++){CellShape exact=(CellShape)get.invoke(instance,new SnowState(n),null,null,null);double[] actual=ViaModernCollisionShapes.snowLayerBounds(n,0,0,0);require(exact.isEmpty()==(actual==null),"Official snow empty/non-empty layer="+n);if(actual!=null)equal(actual,exact.b,"Official snow collision height layer="+n);}
    }

    private static void fenceAndHandlerReplay() throws Exception{
        World world=world();BlockPos p=new BlockPos(3,64,-2);BlockFence oak=(BlockFence)Blocks.oak_fence;
        for(EnumFacing direction:EnumFacing.Plane.HORIZONTAL)for(EnumFacing facing:EnumFacing.Plane.HORIZONTAL){states.clear();states.put(p,Blocks.oak_fence_gate.getDefaultState().withProperty(BlockFenceGate.FACING,facing));require(ViaModernBlockCollision.fenceConnection(oak,world,p,direction)==(direction.getAxis()!=facing.getAxis()),"Gate arms require perpendicular axis");}
        for(Block b:new Block[]{Blocks.air,Blocks.water,Blocks.flowing_water,Blocks.lava,Blocks.carpet,Blocks.oak_fence,Blocks.spruce_fence,Blocks.nether_brick_fence,Blocks.stone,Blocks.glass,Blocks.barrier,Blocks.leaves,Blocks.pumpkin,Blocks.melon_block,Blocks.soul_sand,Blocks.farmland}){states.clear();states.put(p,b.getDefaultState());boolean expected=b==Blocks.oak_fence||b==Blocks.spruce_fence||b==Blocks.stone||b==Blocks.glass||b==Blocks.soul_sand;require(ViaModernBlockCollision.fenceConnection(oak,world,p,EnumFacing.EAST)==expected,"Fence actual native neighbor "+b.getClass().getName());}
        for(EnumFacing direction:EnumFacing.Plane.HORIZONTAL)for(EnumFacing facing:EnumFacing.Plane.HORIZONTAL)for(BlockStairs.EnumHalf half:BlockStairs.EnumHalf.values()){states.clear();states.put(p,Blocks.oak_stairs.getDefaultState().withProperty(BlockStairs.FACING,facing).withProperty(BlockStairs.HALF,half));require(ViaModernBlockCollision.fenceConnection(oak,world,p,direction)==(facing==direction.getOpposite()),"Actual native stair pieces give only a full back face");}
        for(int layer=1;layer<=8;layer++){states.clear();states.put(p,Blocks.snow_layer.getDefaultState().withProperty(BlockSnow.LAYERS,layer));require(ViaModernBlockCollision.fenceConnection(oak,world,p,EnumFacing.EAST)==(layer==8),"Snow block support shape distinct from collision");}
        for(int mask=0;mask<16;mask++){double[][] pieces=ViaModernCollisionShapes.fenceBounds(-3,12,4,(mask&1)!=0,(mask&2)!=0,(mask&4)!=0,(mask&8)!=0);require(pieces.length==1+Integer.bitCount(mask),"Post and exact active arms");for(double[] b:pieces){close(b[4],13.5,"Fence 24-pixel height");require(b[0]>=-3&&b[3]<=-2&&b[2]>=4&&b[5]<=5,"Fence stays inside its block footprint");}List<double[]> boxes=Arrays.asList(pieces);equal(ViaModernCollisionPhysics.collide(new double[]{-2.9,14,4.1,-2.3,15.8,4.7},0,-2,0,boxes)[1],-.5,"Fence top clips a fall at 1.5");}
        List<double[]> stair=Arrays.asList(new double[]{0,0,0,1,.5,1},new double[]{.5,.5,0,1,1,1});require(ViaModernCollisionShapes.coversFace(0,true,stair),"Union full stair back face");require(!ViaModernCollisionShapes.coversFace(0,false,stair),"Partial stair front is not full");require(!ViaModernCollisionShapes.coversFace(2,true,stair),"Partial stair side is not full");
        playerSprintHandler(world);
        nativeBlockHandlers(world);
        trackingHandler(world);
    }

    private static void playerSprintHandler(World world) throws Exception{
        String owner="xyz/daikirai/mixin/via/client/MixinEntityPlayerSPCollisionVia",name=SELF+"$SprintHandler";ClassNode node=fresh(name,"java/lang/Object");constructor(node);MethodNode handler=method(resource(owner),"boop$blockingHorizontalCollision");handler.name="blocked";handler.access=ACC_PUBLIC;handler.visibleAnnotations=null;
        remap(handler,new String[][]{{"xyz/daikirai/via/modern/ViaHooks",SELF+"$Selector"}});node.methods.add(handler);Object runtime=define(node).newInstance();Method invoke=runtime.getClass().getMethod("blocked",EntityPlayerSP.class);
        CollisionPlayer player=(CollisionPlayer)unsafe().allocateInstance(CollisionPlayer.class);player.state=new ViaTerrainSupportAccess.State();player.worldObj=world;player.state.world=world;player.state.initialized=true;
        for(boolean gate:new boolean[]{false,true})for(boolean collision:new boolean[]{false,true})for(boolean minor:new boolean[]{false,true}){enabled=gate;player.isCollidedHorizontally=collision;player.state.minorHorizontalCollision=minor;require((Boolean)invoke.invoke(runtime,player)==(collision&&(!gate||!minor)),"Actual sprint handler only ignores eligible grazing collisions");}
        enabled=true;player.isCollidedHorizontally=true;player.state.minorHorizontalCollision=true;player.posX=.1;require((Boolean)invoke.invoke(runtime,player),"Teleport cannot reuse an old grazing sprint state");player.posX=0;player.state.world=null;require((Boolean)invoke.invoke(runtime,player),"World transition cannot reuse grazing state");
        int reads=0;for(AbstractInsnNode n:method(resource("net/minecraft/client/entity/EntityPlayerSP"),"onLivingUpdate").instructions.toArray())if(n instanceof FieldInsnNode&&n.getOpcode()==GETFIELD&&((FieldInsnNode)n).name.equals("isCollidedHorizontally"))reads++;require(reads==1,"New sprint redirect has one exact native target");
    }

    public static final class Selector{public static boolean nativeModernTerrainPhysics(net.minecraft.entity.EntityLivingBase player){return enabled;}}
    private static void nativeBlockHandlers(World world) throws Exception {
        Class<?> fence=blockHandler("xyz/daikirai/mixin/via/block/MixinBlockFenceVia","boop$modernFenceCollisions","net/minecraft/block/BlockFence");Object instance=unsafe().allocateInstance(fence);
        Field material=Block.class.getDeclaredField("blockMaterial");material.setAccessible(true);material.set(instance,net.minecraft.block.material.Material.wood);
        Method run=fence.getMethod("run",World.class,BlockPos.class,IBlockState.class,AxisAlignedBB.class,List.class,net.minecraft.entity.Entity.class,CallbackInfo.class);
        BlockPos pos=new BlockPos(0,64,0);AxisAlignedBB query=new AxisAlignedBB(-1,63,-1,2,67,2);
        Field remote=World.class.getDeclaredField("isRemote");remote.setAccessible(true);
        for(boolean gate:new boolean[]{false,true})for(boolean client:new boolean[]{false,true}){
            remote.setBoolean(world,client);enabled=gate;states.clear();List<AxisAlignedBB> actual=new ArrayList<AxisAlignedBB>();CallbackInfo callback=new CallbackInfo("collision",true);
            run.invoke(instance,world,pos,Blocks.oak_fence.getDefaultState(),query,actual,null,callback);
            require(callback.isCancelled()==(gate&&client),"Actual fence handler scopes cancellation to modern remote worlds");require(actual.size()==(gate&&client?1:0),"Actual fence handler keeps a standalone post: actual="+actual.size()+" gate="+gate+" client="+client);
        }
        enabled=true;remote.setBoolean(world,true);
        for(int mask=0;mask<16;mask++){
            states.clear();EnumFacing[] sides={EnumFacing.NORTH,EnumFacing.EAST,EnumFacing.SOUTH,EnumFacing.WEST};for(int n=0;n<4;n++)if((mask&(1<<n))!=0)states.put(pos.offset(sides[n]),Blocks.oak_fence.getDefaultState());
            List<AxisAlignedBB> actual=new ArrayList<AxisAlignedBB>();CallbackInfo callback=new CallbackInfo("collision",true);run.invoke(instance,world,pos,Blocks.oak_fence.getDefaultState(),query,actual,null,callback);
            double[][] expected=ViaModernCollisionShapes.fenceBounds(0,64,0,(mask&1)!=0,(mask&2)!=0,(mask&4)!=0,(mask&8)!=0);require(actual.size()==expected.length,"Actual fence handler exact active arms");for(int n=0;n<expected.length;n++)equal(bounds(actual.get(n)),expected[n],"Actual fence handler world-space geometry");
        }
        states.clear();states.put(pos.east(),Blocks.oak_fence_gate.getDefaultState().withProperty(BlockFenceGate.FACING,EnumFacing.EAST));List<AxisAlignedBB> actual=new ArrayList<AxisAlignedBB>();run.invoke(instance,world,pos,Blocks.oak_fence.getDefaultState(),query,actual,null,new CallbackInfo("collision",true));require(actual.size()==1,"Actual handler removes an invalid parallel-gate arm");
        Class<?> snow=blockHandler("xyz/daikirai/mixin/via/block/MixinBlockSnowVia","boop$modernSnowCollision","java/lang/Object");Object snowInstance=snow.newInstance();Method snowRun=snow.getMethod("run",World.class,BlockPos.class,IBlockState.class,CallbackInfoReturnable.class);
        for(boolean gate:new boolean[]{false,true})for(boolean client:new boolean[]{false,true})for(int layers=1;layers<=8;layers++){
            enabled=gate;remote.setBoolean(world,client);CallbackInfoReturnable<AxisAlignedBB> callback=new CallbackInfoReturnable<AxisAlignedBB>("snow",true);snowRun.invoke(snowInstance,world,pos,Blocks.snow_layer.getDefaultState().withProperty(BlockSnow.LAYERS,layers),callback);require(callback.isCancelled()==(gate&&client),"Actual snow handler preserves native paths outside scope");if(gate&&client){double[] expected=ViaModernCollisionShapes.snowLayerBounds(layers,0,64,0);require((callback.getReturnValue()==null)==(layers==1),"Actual first snow layer returns no AABB");if(expected!=null)equal(bounds(callback.getReturnValue()),expected,"Actual snow handler preserves official 0..7 eighths");}
        }
    }

    private static Class<?> blockHandler(String owner,String methodName,String parent) throws Exception {
        String name=SELF+"$"+(methodName.contains("Fence")?"FenceHandler":"SnowHandler");ClassNode n=fresh(name,parent);if(parent.equals("java/lang/Object"))constructor(n);MethodNode handler=method(resource(owner),methodName);handler.name="run";handler.access=ACC_PUBLIC;handler.visibleAnnotations=null;handler.invisibleAnnotations=null;
        for(AbstractInsnNode instruction:handler.instructions.toArray())if(instruction instanceof MethodInsnNode){MethodInsnNode call=(MethodInsnNode)instruction;if(call.owner.equals("net/minecraft/client/Minecraft")&&call.name.equals("getMinecraft")){AbstractInsnNode player=call.getNext();require(player instanceof FieldInsnNode&&((FieldInsnNode)player).name.equals("thePlayer"),"Only actual local-player selection is a headless fixture");handler.instructions.remove(player);handler.instructions.set(call,new InsnNode(ACONST_NULL));}}
        remap(handler,new String[][]{{owner,name},{"xyz/daikirai/via/modern/ViaHooks",SELF+"$Selector"}});n.methods.add(handler);return define(n);
    }

    private static void trackingHandler(World world) throws Exception {
        String owner="xyz/daikirai/mixin/via/entity/MixinEntityTerrainVia",name=SELF+"$TrackingHandler";ClassNode n=fresh(name,SELF+"$CollisionPlayer"),source=resource(owner);
        for(Object value:source.fields){FieldNode f=(FieldNode)value;f.access=ACC_PUBLIC;f.visibleAnnotations=null;f.invisibleAnnotations=null;n.fields.add(f);}
        MethodNode handler=method(source,"boop$trackSupportingBlock");handler.name="run";handler.access=ACC_PUBLIC;handler.visibleAnnotations=null;handler.invisibleAnnotations=null;remap(handler,new String[][]{{owner,name}});n.methods.add(handler);
        Class<?> type=define(n);CollisionPlayer player=(CollisionPlayer)unsafe().allocateInstance(type);player.state=new ViaTerrainSupportAccess.State();player.worldObj=world;player.moveForward=1;player.isCollidedHorizontally=true;type.getField("boop$terrainSupport").set(player,player.state);
        Method run=type.getMethod("run",double.class,double.class,double.class,CallbackInfo.class);type.getField("boop$modernTerrainMove").setBoolean(player,true);
        run.invoke(player,0,0,.05,null);require(player.state.minorHorizontalCollision,"Actual tracker uses resolved movement despite unchanged position commit");require(ViaTerrainSupport.minorHorizontalCollision(player),"Actual tracker publishes position- and world-bound grazing state");
        run.invoke(player,.2,0,0,null);require(!player.state.minorHorizontalCollision,"Actual tracker resets the prior minor collision after a hard redirect");player.isCollidedHorizontally=false;run.invoke(player,0,0,.2,null);require(!player.state.minorHorizontalCollision,"Actual tracker clears state on unobstructed movement");
    }

    private static double[] bounds(AxisAlignedBB b){return new double[]{b.minX,b.minY,b.minZ,b.maxX,b.maxY,b.maxZ};}
    public static class CollisionPlayer extends EntityPlayerSP implements ViaTerrainSupportAccess{State state;public CollisionPlayer(){super(null,null,null,null);}@Override public State boop$terrainSupportState(){return state;}}
    public static final class Resolved{public double x,z;public Resolved(double x,double z){this.x=x;this.z=z;}}
    public static final class SnowState{final int layers;SnowState(int layers){this.layers=layers;}public Comparable<?> getValue(Object ignored){return layers;}}
    public enum Cycle{NONE,FORWARD,BACKWARD;public Cycle inverse(){return values()[(3-ordinal())%3];}public EnumFacing.Axis cycle(EnumFacing.Axis axis){return EnumFacing.Axis.values()[(axis.ordinal()+ordinal())%3];}}
    public static final class CellGrid{public int getSize(EnumFacing.Axis a){return 1;}public boolean isFullWide(Cycle cycle,int x,int y,int z){return x==0&&y==0&&z==0;}}
    public static class CellShape{public final double[] b;public final CellGrid shape=new CellGrid();public CellShape(double[] b){this.b=b;}public boolean isEmpty(){return !(b[0]<b[3]&&b[1]<b[4]&&b[2]<b[5]);}public int findIndex(EnumFacing.Axis axis,double value){int n=axis.ordinal();return value<b[n]?-1:value<b[n+3]?0:1;}public double get(EnumFacing.Axis axis,int n){return b[axis.ordinal()+(n==0?0:3)];}public it.unimi.dsi.fastutil.doubles.DoubleList getCoords(EnumFacing.Axis a){return new it.unimi.dsi.fastutil.doubles.DoubleArrayList(new double[]{b[a.ordinal()],b[a.ordinal()+3]});}public static CellShape column(double width,double from,double to){return new CellShape(new double[]{(8-width/2)/16,from/16,(8-width/2)/16,(8+width/2)/16,to/16,(8+width/2)/16});}}
    public static final class CellBox{public double minX,minY,minZ,maxX,maxY,maxZ;public CellBox(double[] b){minX=b[0];minY=b[1];minZ=b[2];maxX=b[3];maxY=b[4];maxZ=b[5];}public double min(EnumFacing.Axis a){return a==EnumFacing.Axis.X?minX:a==EnumFacing.Axis.Y?minY:minZ;}public double max(EnumFacing.Axis a){return a==EnumFacing.Axis.X?maxX:a==EnumFacing.Axis.Y?maxY:maxZ;}}
    public static IBlockState fixtureState(BlockPos p){IBlockState state=states.get(p);return state==null?Blocks.air.getDefaultState():state;}
    private static World world() throws Exception{String name=SELF+"$TestWorld";ClassNode n=fresh(name,"net/minecraft/world/World");MethodNode get=new MethodNode(ACC_PUBLIC,"getBlockState","(Lnet/minecraft/util/BlockPos;)Lnet/minecraft/block/state/IBlockState;",null,null);get.instructions.add(new VarInsnNode(ALOAD,1));get.instructions.add(new MethodInsnNode(INVOKESTATIC,SELF,"fixtureState",get.desc,false));get.instructions.add(new InsnNode(ARETURN));n.methods.add(get);return (World)unsafe().allocateInstance(define(n));}
    private static Unsafe unsafe() throws Exception{Field f=Unsafe.class.getDeclaredField("theUnsafe");f.setAccessible(true);return (Unsafe)f.get(null);}
    private static ClassNode fresh(String name,String parent){ClassNode n=new ClassNode();n.version=V1_8;n.access=ACC_PUBLIC|ACC_SUPER;n.name=name;n.superName=parent;return n;}
    private static void constructor(ClassNode n){MethodNode m=new MethodNode(ACC_PUBLIC,"<init>","()V",null,null);m.instructions.add(new VarInsnNode(ALOAD,0));m.instructions.add(new MethodInsnNode(INVOKESPECIAL,n.superName,"<init>","()V",false));m.instructions.add(new InsnNode(RETURN));n.methods.add(m);}
    private static Class<?> define(ClassNode n){ClassWriter w=new ClassWriter(ClassWriter.COMPUTE_FRAMES|ClassWriter.COMPUTE_MAXS);n.accept(w);final byte[] data=w.toByteArray();return new ClassLoader(ViaModernCollisionParityCheck.class.getClassLoader()){Class<?> make(){return defineClass(null,data,0,data.length);}}.make();}
    private static MethodNode method(ClassNode n,String name){for(Object v:n.methods)if(((MethodNode)v).name.equals(name))return (MethodNode)v;throw new AssertionError(n.name+"."+name);}
    private static ClassNode official(String jar,String name)throws Exception{try(ZipFile zip=new ZipFile(jar)){try(InputStream in=zip.getInputStream(zip.getEntry(name+".class"))){byte[] b=bytes(in);b[6]=0;b[7]=52;ClassNode n=new ClassNode();new ClassReader(b).accept(n,ClassReader.SKIP_DEBUG|ClassReader.SKIP_FRAMES);return n;}}}
    private static ClassNode resource(String name)throws Exception{try(InputStream in=ViaModernCollisionParityCheck.class.getClassLoader().getResourceAsStream(name+".class")){ClassNode n=new ClassNode();new ClassReader(bytes(in)).accept(n,ClassReader.SKIP_DEBUG|ClassReader.SKIP_FRAMES);return n;}}
    private static byte[] bytes(InputStream in)throws Exception{ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] b=new byte[8192];int n;while((n=in.read(b))>=0)out.write(b,0,n);return out.toByteArray();}
    private static String replace(String s,String[][] pairs){for(String[] p:pairs)s=s.replace(p[0],p[1]);return s;}
    private static void remap(MethodNode m,String[][] pairs){m.desc=replace(m.desc,pairs);for(AbstractInsnNode n:m.instructions.toArray()){if(n instanceof FrameNode||n instanceof LineNumberNode){m.instructions.remove(n);continue;}if(n instanceof FieldInsnNode){FieldInsnNode f=(FieldInsnNode)n;f.owner=replace(f.owner,pairs);f.desc=replace(f.desc,pairs);}if(n instanceof MethodInsnNode){MethodInsnNode c=(MethodInsnNode)n;c.owner=replace(c.owner,pairs);c.desc=replace(c.desc,pairs);}if(n instanceof TypeInsnNode)((TypeInsnNode)n).desc=replace(((TypeInsnNode)n).desc,pairs);}}
    private static void equal(double[] a,double[] b,String message){require(a.length==b.length,message+" length");for(int n=0;n<a.length;n++)close(a[n],b[n],message+" axis="+n);}
    private static void equal(double a,double b,String message){close(a,b,message);}
    private static void close(double a,double b,String message){require(Math.abs(a-b)<1E-12D,message+": "+a+" != "+b);}
    private static void require(boolean pass,String message){assertions++;if(!pass)throw new AssertionError(message);}
}
