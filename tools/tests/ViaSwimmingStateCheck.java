package xyz.daikirai.via.modern;

import net.minecraft.block.Block;
import net.minecraft.block.BlockLiquid;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.PlayerCapabilities;
import net.minecraft.init.Blocks;
import net.minecraft.init.Bootstrap;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.BlockPos;
import net.minecraft.util.FoodStats;
import net.minecraft.util.MovementInput;
import net.minecraft.world.World;
import net.minecraft.world.chunk.IChunkProvider;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
import sun.misc.Unsafe;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.lang.reflect.*;
import java.security.Permission;
import java.util.*;
import java.util.zip.*;

/** Executes exact official swimming/pose/steering bytecode and the compiled runtime helper offline. */
public final class ViaSwimmingStateCheck implements Opcodes {
    private static int assertions;
    private static final String ORACLE="xyz/daikirai/via/modern/SwimmingOfficialOracle";
    private static final String VECTOR=ViaSwimmingStateCheck.class.getName().replace('.','/')+"$Vector";
    private static final String BODY=ViaSwimmingStateCheck.class.getName().replace('.','/')+"$OracleBody";
    public static void main(String[] args) throws Exception {
        if(args.length!=1) throw new IllegalArgumentException("Supply the exact official 26.3 client JAR");
        System.setSecurityManager(new SecurityManager() {
            @Override public void checkPermission(Permission p) { }
            @Override public void checkConnect(String h,int p) { throw new SecurityException("Swimming tests forbid sockets"); }
            @Override public void checkListen(int p) { throw new SecurityException("Swimming tests forbid listening"); }
            @Override public void checkAccept(String h,int p) { throw new SecurityException("Swimming tests forbid accepting"); }
        });
        Class<?> oracle=oracle(args[0]);
        stateOracle(oracle); steeringOracle(oracle); poseOracle(oracle); runtimeFixtures(); nativeTargets();
        System.out.println("PASS ViaSwimmingStateCheck ("+assertions+" assertions; no sockets opened)");
    }

    private static void stateOracle(Class<?> type) throws Exception {
        Method update=type.getMethod("updateSwimming");
        OracleBody body=(OracleBody)unsafe().allocateInstance(type);
        for(boolean previous:bools()) for(boolean sprint:bools()) for(boolean water:bools()) for(boolean underwater:bools()) for(boolean feet:bools()) {
            body.swimming=previous; body.sprinting=sprint; body.water=water; body.underwater=underwater; body.feet=feet;
            update.invoke(body);
            require(body.swimming==ViaModernSwimmingState.nextSwimming(previous,sprint,water,underwater,feet),"Swimming transition executes official bytecode for all input combinations");
        }
    }
    private static void steeringOracle(Class<?> type) throws Exception {
        OracleBody body=(OracleBody)unsafe().allocateInstance(type);
        Method steering=type.getMethod("steer",Vector.class), view=type.getMethod("calculateViewVector",float.class,float.class);
        for(int n=-7200;n<=7200;n++) {
            float pitch=n/20F;
            Vector vector=(Vector)view.invoke(null,pitch,37F);
            equal(ViaModernSwimmingState.lookY(pitch),vector.y,"Look Y is exact modern float radians/double sine-index path");
        }
        for(double look:new double[] {-1D,-.2000000001D,-.2D,-.1D,-0D,0D,.1D,1D})
            for(double y:new double[] {-.2D,-.003D,0D,.04D,.2D}) for(boolean jump:bools()) for(boolean above:bools()) {
                body.lookY=look; body.velocity=new Vector(.1D,y,.2D); body.jumping=jump; body.fluidAbove=above;
                steering.invoke(body,new Vector(0,0,0));
                equal(ViaModernSwimmingState.steerY(y,look,jump,above),body.velocity.y,"Swimming steering executes exact official Player.travel branch");
            }
    }
    private static void poseOracle(Class<?> type) throws Exception {
        OracleBody body=(OracleBody)unsafe().allocateInstance(type);
        Method update=type.getMethod("updatePlayerPose");
        for(int desired=0;desired<=2;desired++) for(int mask=0;mask<8;mask++) {
            body.desired=desired; body.fitMask=mask; body.pose=1;
            update.invoke(body);
            int expected=(mask&4)==0 ? 1 : ViaModernSwimmingState.choosePose(desired,(mask&(1<<desired))!=0,(mask&2)!=0);
            require(body.pose==expected,"Pose fit fallback executes official Player.updatePlayerPose");
        }
    }

    public static class Player extends EntityPlayerSP implements ViaModernSwimmingAccess {
        public boolean enabled,sprint,water,sleep,blind;
        public State state;
        public FoodStats food;
        public int sprintToggleTimer;
        public Player() { super(null,null,null,null); }
        @Override public State boop$swimmingState() { return state; }
        @Override public boolean isSprinting() { return sprint; }
        @Override public void setSprinting(boolean value) { sprint=value; }
        @Override public boolean isInWater() { return water; }
        @Override public boolean isPlayerSleeping() { return sleep; }
        @Override public boolean isSneaking() { return movementInput!=null && movementInput.sneak; }
        @Override public boolean isPotionActive(net.minecraft.potion.Potion potion) { return blind; }
        @Override public boolean isUsingItem() { return false; }
        @Override public FoodStats getFoodStats() { return food; }
        @Override public float getEyeHeight() { return state!=null && state.managed ? ViaModernSwimmingState.poseEyeHeight(state.pose) : 1.62F; }
    }
    public static final class Selector {
        public static boolean nativeModernTerrainPhysics(EntityLivingBase entity) { return entity instanceof Player && ((Player)entity).enabled; }
    }
    public static final class Grid extends World {
        public Map<BlockPos,IBlockState> blocks;
        public List<AxisAlignedBB> obstacles;
        private Grid() { super(null,null,null,null,true); }
        @Override protected IChunkProvider createChunkProvider() { return null; }
        @Override protected int getRenderDistanceChunks() { return 8; }
        @Override public IBlockState getBlockState(BlockPos pos) { IBlockState value=blocks.get(pos); return value==null ? Blocks.air.getDefaultState() : value; }
        @Override public List<AxisAlignedBB> getCollidingBoundingBoxes(Entity entity,AxisAlignedBB query) {
            List<AxisAlignedBB> result=new ArrayList<AxisAlignedBB>();
            for(AxisAlignedBB box:obstacles) if(box.intersectsWith(query)) result.add(box);
            return result;
        }
        @Override public boolean isAreaLoaded(BlockPos a,BlockPos b) { return true; }
    }
    private static void runtimeFixtures() throws Exception {
        Field registered=Bootstrap.class.getDeclaredField("alreadyRegistered"); registered.setAccessible(true); registered.setBoolean(null,true); Block.registerBlocks();
        // Only substitute the session selector. Every state, pose, water/eye query and resize below executes compiled production bytecode.
        ClassNode copied=resource("xyz/daikirai/via/modern/ViaModernSwimmingState"); String original=copied.name; String name="xyz/daikirai/via/modern/SwimmingRuntimeReplay"; copied.name=name;
        for(Object object:copied.methods) for(AbstractInsnNode insn:((MethodNode)object).instructions.toArray()) {
            if(insn instanceof MethodInsnNode) {
                MethodInsnNode call=(MethodInsnNode)insn;
                if(call.owner.equals(original)) call.owner=name;
                if(call.owner.equals("xyz/daikirai/via/modern/ViaHooks")) call.owner=Selector.class.getName().replace('.','/');
            } else if(insn instanceof FieldInsnNode && ((FieldInsnNode)insn).owner.equals(original)) ((FieldInsnNode)insn).owner=name;
        }
        ClassWriter writer=new ClassWriter(COMPUTE_FLAGS); copied.accept(writer); Class<?> runtime=new Loader().define(writer.toByteArray());
        Grid world=(Grid)unsafe().allocateInstance(Grid.class); world.blocks=new HashMap<BlockPos,IBlockState>(); world.obstacles=new ArrayList<AxisAlignedBB>();
        Player player=(Player)unsafe().allocateInstance(Player.class); player.state=new ViaModernSwimmingAccess.State(); player.enabled=true; player.worldObj=world;
        player.capabilities=new PlayerCapabilities(); player.movementInput=new MovementInput(); player.food=new FoodStats();
        player.width=.6F; player.height=1.8F; player.posX=player.posZ=.5D;
        player.setEntityBoundingBox(new AxisAlignedBB(.5D-(double).6F/2D,0D,.5D-(double).6F/2D,.5D+(double).6F/2D,(double)1.8F,.5D+(double).6F/2D));
        Method begin=runtime.getMethod("beginTick",net.minecraft.entity.player.EntityPlayer.class), water=runtime.getMethod("afterWaterUpdate",net.minecraft.entity.player.EntityPlayer.class), end=runtime.getMethod("endTick",net.minecraft.entity.player.EntityPlayer.class);
        Method input=runtime.getMethod("prepareInput",EntityPlayerSP.class), steer=runtime.getMethod("beforeTravel",net.minecraft.entity.player.EntityPlayer.class,boolean.class);
        world.blocks.put(new BlockPos(0,0,0),Blocks.water.getDefaultState()); world.blocks.put(new BlockPos(0,1,0),Blocks.water.getDefaultState());
        player.water=player.sprint=true;
        begin.invoke(null,player); water.invoke(null,player); end.invoke(null,player);
        require(player.state.eyeInWater && !player.state.swimming,"First submerged tick samples eyes without skipping the official prior-eye delay");
        begin.invoke(null,player); water.invoke(null,player); input.invoke(null,player);
        require(player.state.swimming,"Second submerged sprint tick enters swimming");
        player.rotationPitch=30F; player.motionY=.04D; steer.invoke(null,player,true);
        equal(player.motionY,ViaModernSwimmingState.steerY(.04D,ViaModernSwimmingState.lookY(30F),true,true),"Runtime steering and current-jump state");
        end.invoke(null,player);
        equal(player.height,.6F,"Swimming changes the actual native height"); equal(player.getEntityBoundingBox().maxY-player.posY,(double).6F,"Swimming changes the actual native AABB");
        equal(player.getEyeHeight(),.4F,"Swimming changes the eye height used by the water scan");
        world.obstacles.add(new AxisAlignedBB(-4D,1D,-4D,4D,2D,4D));
        player.sprint=false; begin.invoke(null,player); water.invoke(null,player); end.invoke(null,player);
        require(!player.state.swimming && player.state.pose==ViaModernSwimmingState.SWIMMING,"Releasing sprint under a one-block roof retains the small crawl pose");
        world.blocks.clear(); player.water=false; input.invoke(null,player);
        require((Boolean)runtime.getMethod("slowInput",net.minecraft.entity.player.EntityPlayer.class).invoke(null,player),"Dry crawl uses modern input slowdown");
        world.obstacles.clear(); end.invoke(null,player);
        equal(player.height,1.8F,"Emerging into headroom restores standing height"); equal(player.getEyeHeight(),1.62F,"Standing eye height restored");
        player.movementInput.sneak=true; input.invoke(null,player); end.invoke(null,player);
        equal(player.height,1.5F,"Standing-to-crouching uses the modern collision height"); equal(player.getEyeHeight(),1.27F,"Crouching eye height is independent of the native .08 subtraction");
        player.enabled=false; begin.invoke(null,player);
        require(!player.state.managed && !player.state.swimming,"Scope disable clears modern per-player state"); equal(player.height,1.8F,"Scope disable restores captured native dimensions");
        require(runtime.getMethod("slowInput",net.minecraft.entity.player.EntityPlayer.class).invoke(null,player)==null,"Other protocols retain the existing slowdown fallback");
        // Exact camera-fluid edge: source under a sturdy ceiling reaches 1.0 only for the eye test.
        player.posY=.95D-(double)1.62F; player.setEntityBoundingBox(new AxisAlignedBB(.2D,player.posY,.2D,.8D,player.posY+(double)1.8F,.8D));
        world.blocks.put(new BlockPos(0,0,0),Blocks.water.getDefaultState());
        require(!ViaModernWaterState.eyeInWater(player),"Eye at .95 is above an uncovered source's 8/9 surface");
        world.blocks.put(new BlockPos(0,1,0),Blocks.stone.getDefaultState());
        require(ViaModernWaterState.eyeInWater(player),"Source under a sturdy roof fills the modern camera-fluid height");
        world.blocks.put(new BlockPos(0,0,0),Blocks.flowing_water.getDefaultState().withProperty(BlockLiquid.LEVEL,1));
        require(!ViaModernWaterState.eyeInWater(player),"Ceiling camera-height exception is source-only");
        sprintHandlers(runtime,world);
    }

    private static void sprintHandlers(Class<?> runtime,Grid world) throws Exception {
        ClassNode copied=resource("xyz/daikirai/mixin/via/client/MixinEntityPlayerSPFluidVia");
        String original=copied.name, name="xyz/daikirai/via/modern/SwimmingInputHandlerReplay";
        copied.name=name;copied.superName=Player.class.getName().replace('.','/');copied.access=ACC_PUBLIC|ACC_SUPER;
        copied.visibleAnnotations=copied.invisibleAnnotations=null;
        for(Iterator<?> iterator=copied.methods.iterator();iterator.hasNext();) {
            MethodNode method=(MethodNode)iterator.next();if(method.name.equals("<init>")){iterator.remove();continue;}
            method.access=ACC_PUBLIC;method.visibleAnnotations=method.invisibleAnnotations=null;
            for(AbstractInsnNode insn:method.instructions.toArray()) if(insn instanceof MethodInsnNode) {
                MethodInsnNode call=(MethodInsnNode)insn;
                if(call.owner.equals(original))call.owner=name;
                if(call.owner.equals("xyz/daikirai/via/modern/ViaModernSwimmingState"))call.owner=runtime.getName().replace('.','/');
                if(call.owner.equals("xyz/daikirai/via/modern/ViaHooks"))call.owner=Selector.class.getName().replace('.','/');
            }
        }
        // Extract the complete native double-tap branch, including the original outer ground guard.
        MethodNode nativeUpdate=method(resource("net/minecraft/client/entity/EntityPlayerSP"),"onLivingUpdate");
        FieldInsnNode nativeGround=null;
        for(AbstractInsnNode insn:nativeUpdate.instructions.toArray()) if(insn instanceof FieldInsnNode&&((FieldInsnNode)insn).name.equals("onGround")&&insn.getOpcode()==GETFIELD){nativeGround=(FieldInsnNode)insn;break;}
        require(nativeGround!=null,"Native double-tap outer ground guard exists");
        AbstractInsnNode branchJump=nativeGround.getNext();while(branchJump.getOpcode()<0)branchJump=branchJump.getNext();
        require(branchJump instanceof JumpInsnNode,"First native ground read guards the double-tap branch");
        LabelNode branchEnd=((JumpInsnNode)branchJump).label;
        MethodNode doubleTap=new MethodNode(ACC_PUBLIC,"replayNativeDoubleTap","(ZZZ)V",null,null);
        Map<LabelNode,LabelNode> labels=new IdentityHashMap<LabelNode,LabelNode>();
        for(AbstractInsnNode insn=previous(nativeGround);;insn=insn.getNext()){if(insn instanceof LabelNode)labels.put((LabelNode)insn,new LabelNode());if(insn==branchEnd)break;}
        for(AbstractInsnNode insn=previous(nativeGround);;insn=insn.getNext()){if(!(insn instanceof FrameNode)&&!(insn instanceof LineNumberNode))doubleTap.instructions.add(insn.clone(labels));if(insn==branchEnd)break;}
        for(AbstractInsnNode insn:doubleTap.instructions.toArray())if(insn instanceof FieldInsnNode){
            FieldInsnNode field=(FieldInsnNode)insn;
            if(field.name.equals("onGround")){
                doubleTap.instructions.insertBefore(previous(field),new VarInsnNode(ALOAD,0));
                doubleTap.instructions.set(field,new MethodInsnNode(INVOKEVIRTUAL,name,"boop$waterDoubleTapGround","(Lnet/minecraft/client/entity/EntityPlayerSP;)Z",false));
            }else if(field.name.equals("sprintToggleTimer"))field.owner=Player.class.getName().replace('.','/');
        }
        InsnList setup=new InsnList();setup.add(new VarInsnNode(ILOAD,1));setup.add(new VarInsnNode(ISTORE,6));setup.add(new VarInsnNode(ILOAD,2));setup.add(new VarInsnNode(ISTORE,4));setup.add(new VarInsnNode(ILOAD,3));setup.add(new VarInsnNode(ISTORE,5));setup.add(new VarInsnNode(ILOAD,6));setup.add(new VarInsnNode(ISTORE,2));setup.add(new LdcInsnNode(.8F));setup.add(new VarInsnNode(FSTORE,3));doubleTap.instructions.insert(setup);doubleTap.instructions.add(new InsnNode(RETURN));copied.methods.add(doubleTap);
        ClassWriter writer=new ClassWriter(COMPUTE_FLAGS);copied.accept(writer);Class<?> handlers=new Loader(runtime.getClassLoader()).define(writer.toByteArray());
        Player player=(Player)unsafe().allocateInstance(handlers);player.state=new ViaModernSwimmingAccess.State();player.state.managed=true;
        player.state.world=world;player.state.swimming=true;player.state.underwater=true;player.enabled=true;player.water=true;player.sprint=true;
        player.movementInput=new MovementInput();player.movementInput.moveForward=1F;player.capabilities=new PlayerCapabilities();player.food=new FoodStats();
        Method stop=handlers.getMethod("boop$waterSprintStop",EntityPlayerSP.class,boolean.class);
        stop.invoke(player,player,false);require(player.sprint,"Actual production water sprint-stop handler preserves sprint against a wall");
        Method timeout=handlers.getMethod("boop$noLegacySwimSprintTimeout",EntityPlayerSP.class,boolean.class);
        timeout.invoke(player,player,false);require(player.sprint,"Actual production handler removes only the obsolete native swimming sprint timeout");
        player.movementInput.moveForward=0F;stop.invoke(player,player,false);require(!player.sprint,"Swimming stops with no forward input while airborne and shift is released");
        player.sprint=true;player.movementInput.sneak=true;stop.invoke(player,player,false);require(player.sprint,"Modern swim sprint can continue with shift even without forward input");
        player.blind=true;stop.invoke(player,player,false);require(!player.sprint,"Blindness stops modern swim sprint");player.blind=false;
        Method start=handlers.getMethod("boop$waterKeySprint",EntityPlayerSP.class,boolean.class);
        player.state.underwater=false;start.invoke(player,player,true);require(!player.sprint,"Native key sprint cannot start in shallow water with dry cached eyes");
        player.state.underwater=true;start.invoke(player,player,true);require(player.sprint,"Native key sprint can start once modern cached eyes are underwater");
        player.enabled=false;stop.invoke(player,player,false);require(!player.sprint,"Actual production handler leaves disabled sessions' native sprint-stop intact");
        Method nativeTap=handlers.getMethod("replayNativeDoubleTap",boolean.class,boolean.class,boolean.class);
        for(boolean active:bools())for(boolean inWater:bools())for(boolean underwater:bools()){
            player.enabled=active;player.water=inWater;player.state.underwater=underwater;player.onGround=false;player.sprint=false;player.sprintToggleTimer=4;player.movementInput.moveForward=1F;
            nativeTap.invoke(player,false,false,true);
            require(player.sprint==(active&&inWater&&underwater),"Complete native double-tap branch reaches sprint from airborne submerged modern water only");
            require(!player.onGround,"Double-tap eligibility never mutates the actual ground flag");
        }
        player.enabled=false;player.water=false;player.onGround=true;player.sprint=false;player.sprintToggleTimer=4;
        nativeTap.invoke(player,false,false,true);require(player.sprint,"Complete dry/native double-tap branch remains available on ground");
    }
    private static void nativeTargets() throws Exception {
        ClassNode player=resource("net/minecraft/entity/player/EntityPlayer"); method(player,"onUpdate"); method(player,"moveEntityWithHeading"); method(player,"getEyeHeight");
        ClassNode swimmingMixin=resource("xyz/daikirai/mixin/via/entity/MixinEntityPlayerSwimmingVia");
        require(player.superName.equals("net/minecraft/entity/EntityLivingBase") && swimmingMixin.superName.equals(player.superName),
                "Swimming Mixin inherits the exact native player superclass for protected isJumping access");
        boolean declaresJumping=false;for(Object value:swimmingMixin.fields) if(((FieldNode)value).name.equals("isJumping")) declaresJumping=true;
        require(!declaresJumping,"Swimming Mixin must not shadow a field absent from EntityPlayer's own fields");
        Field nativeJumping=EntityLivingBase.class.getDeclaredField("isJumping");
        require(nativeJumping.getType()==boolean.class && Modifier.isProtected(nativeJumping.getModifiers()),
                "Native inherited jumping field remains a protected boolean");
        MethodNode local=method(resource("net/minecraft/client/entity/EntityPlayerSP"),"onLivingUpdate"); int calls=0,groundReads=0;
        for(AbstractInsnNode insn:local.instructions.toArray()) if(insn instanceof MethodInsnNode) {
            MethodInsnNode call=(MethodInsnNode)insn;
            if(call.name.equals("setSprinting")) { require(call.owner.equals("net/minecraft/client/entity/EntityPlayerSP"),"Exact native sprint redirect owner"); calls++; }
        }
        require(calls==4,"Four native sprint callsites: timeout/start double-tap/start key/stop");
        for(AbstractInsnNode insn:local.instructions.toArray())if(insn instanceof FieldInsnNode&&insn.getOpcode()==GETFIELD&&((FieldInsnNode)insn).name.equals("onGround")){
            require(((FieldInsnNode)insn).owner.equals("net/minecraft/client/entity/EntityPlayerSP"),"Exact double-tap ground field owner");groundReads++;
        }
        require(groundReads==2,"Ground ordinal zero is double-tap; ordinal one is the separate post-travel flying landing branch");
        for(String owner:new String[] {"net/minecraft/entity/EntityLivingBase","net/minecraft/entity/player/EntityPlayer","net/minecraft/client/entity/AbstractClientPlayer","net/minecraft/client/entity/EntityPlayerSP"})
            for(Object object:resource(owner).methods) {
                MethodNode method=(MethodNode)object;
                if(!method.name.equals("onUpdate")&&!method.name.equals("onLivingUpdate")&&!method.name.equals("moveEntityWithHeading"))continue;
                for(AbstractInsnNode insn:method.instructions.toArray()) if(insn instanceof MethodInsnNode)
                    require(!((MethodInsnNode)insn).name.equals("setSize"),"No native tick/travel resets swimming dimensions before movement");
            }
    }

    public static final class Vector {
        public final double x,y,z;
        public Vector(double x,double y,double z) { this.x=x;this.y=y;this.z=z; }
        public Vector add(double x,double y,double z) { return new Vector(this.x+x,this.y+y,this.z+z); }
    }
    public static class OracleBody {
        public static final float[] SIN=new float[65536];
        static { for(int i=0;i<SIN.length;i++) SIN[i]=(float)Math.sin((double)i/10430.378350470453D); }
        public boolean swimming,sprinting,water,underwater,feet,jumping,fluidAbove;
        public Object blockPosition;
        public int desired,fitMask,pose;
        public double lookY;
        public Vector velocity;
        public boolean isSwimming() { return swimming; } public boolean isSprinting() { return sprinting; }
        public boolean isInWater() { return water; } public boolean isUnderWater() { return underwater; }
        public boolean isPassenger() { return false; } public boolean isSpectator() { return false; }
        public void setSwimming(boolean value) { swimming=value; }
        public OracleBody level() { return this; } public OracleBody getFluidState(Object pos) { return this; }
        public boolean is(Object tag) { return feet; } public boolean isEmpty() { return !fluidAbove; }
        public int getDesiredPose() { return desired; } public void setPose(int value) { pose=value; }
        public boolean canPlayerFitWithinBlocksAndEntitiesWhen(int pose) { return (fitMask&(1<<pose))!=0; }
        public Vector getLookAngle() { return new Vector(0,lookY,0); }
        public Vector getDeltaMovement() { return velocity; } public void setDeltaMovement(Vector value) { velocity=value; }
        public double getX() { return 0; } public double getY() { return 0; } public double getZ() { return 0; }
        public static Object containing(double x,double y,double z) { return null; }
    }
    private static final int COMPUTE_FLAGS=ClassWriter.COMPUTE_FRAMES|ClassWriter.COMPUTE_MAXS;
    private static Class<?> oracle(String jar) throws Exception {
        ClassNode entity=official(jar,"net/minecraft/world/entity/Entity"), player=official(jar,"net/minecraft/world/entity/player/Player"), math=official(jar,"net/minecraft/util/Mth");
        List<MethodNode> methods=new ArrayList<MethodNode>(); methods.add(method(entity,"updateSwimming")); methods.add(method(player,"updatePlayerPose")); methods.add(method(entity,"calculateViewVector"));
        for(String name:new String[] {"sin","cos"}) for(Object object:math.methods) if(((MethodNode)object).name.equals(name)&&((MethodNode)object).desc.equals("(D)F")) methods.add((MethodNode)object);
        MethodNode travel=method(player,"travel"), steering=new MethodNode(ACC_PUBLIC,"steer","(L"+VECTOR+";)V",null,null);
        AbstractInsnNode first=null,end=null;
        for(AbstractInsnNode insn:travel.instructions.toArray()) if(insn instanceof MethodInsnNode) {
            MethodInsnNode call=(MethodInsnNode)insn;
            if(call.name.equals("getLookAngle")) first=previous(insn);
            if(call.name.equals("getAbilities")) { end=previous(insn);break; }
        }
        require(first!=null&&end!=null,"Exact Player.travel steering range exists before flying logic");
        Map<LabelNode,LabelNode> labels=new IdentityHashMap<LabelNode,LabelNode>();
        for(AbstractInsnNode insn=first;insn!=end;insn=insn.getNext()) if(insn instanceof LabelNode) labels.put((LabelNode)insn,new LabelNode());
        // The final branch target is the label just before the abilities ALOAD.
        for(AbstractInsnNode insn=first;insn!=end;insn=insn.getNext()) if(insn instanceof JumpInsnNode&&!labels.containsKey(((JumpInsnNode)insn).label)) labels.put(((JumpInsnNode)insn).label,new LabelNode());
        for(AbstractInsnNode insn=first;insn!=end;insn=insn.getNext()) if(!(insn instanceof FrameNode)&&!(insn instanceof LineNumberNode)) steering.instructions.add(insn.clone(labels));
        Set<LabelNode> inserted=new HashSet<LabelNode>(); for(AbstractInsnNode insn:steering.instructions.toArray()) if(insn instanceof LabelNode) inserted.add((LabelNode)insn);
        for(LabelNode label:labels.values()) if(!inserted.contains(label)) steering.instructions.add(label);
        steering.instructions.add(new InsnNode(RETURN)); methods.add(steering);
        ClassWriter writer=new ClassWriter(COMPUTE_FLAGS);writer.visit(V1_8,ACC_PUBLIC,ORACLE,null,BODY,null);
        for(MethodNode method:methods) {
            method.access=(method.access&ACC_STATIC)|ACC_PUBLIC; method.signature=null; method.desc=descriptor(method.desc);
            boolean pose=method.name.equals("updatePlayerPose");
            for(AbstractInsnNode insn:method.instructions.toArray()) {
                if(insn instanceof FieldInsnNode) {
                    FieldInsnNode field=(FieldInsnNode)insn;
                    if(field.owner.equals("net/minecraft/world/entity/Pose")) method.instructions.set(field,new LdcInsnNode(field.name.equals("STANDING")?0:field.name.equals("CROUCHING")?1:2));
                    else if(field.owner.equals("net/minecraft/tags/FluidTags")) method.instructions.set(field,new InsnNode(ACONST_NULL));
                    else { field.owner=field.owner.equals("net/minecraft/world/phys/Vec3")?VECTOR:ORACLE;field.desc=descriptor(field.desc); }
                } else if(insn instanceof MethodInsnNode) {
                    MethodInsnNode call=(MethodInsnNode)insn;
                    if(call.owner.equals("net/minecraft/world/phys/Vec3")) call.owner=VECTOR;
                    else if(call.owner.equals("net/minecraft/world/level/Level")||call.owner.equals("net/minecraft/world/level/material/FluidState")) { call.owner=BODY;call.setOpcode(INVOKEVIRTUAL);call.itf=false; }
                    else if(!call.owner.equals("java/lang/Math")) { call.owner=ORACLE; call.setOpcode(call.getOpcode()==INVOKESTATIC?INVOKESTATIC:INVOKEVIRTUAL);call.itf=false; }
                    call.desc=descriptor(call.desc);
                } else if(insn instanceof TypeInsnNode&&((TypeInsnNode)insn).desc.equals("net/minecraft/world/phys/Vec3")) ((TypeInsnNode)insn).desc=VECTOR;
                else if(pose&&insn instanceof VarInsnNode&&((VarInsnNode)insn).var>0) {
                    VarInsnNode variable=(VarInsnNode)insn;if(variable.getOpcode()==ALOAD) variable.setOpcode(ILOAD);else if(variable.getOpcode()==ASTORE) variable.setOpcode(ISTORE);
                }
            }
            method.accept(writer);
        }
        writer.visitEnd();return new Loader().define(writer.toByteArray());
    }
    private static String descriptor(String text) {
        return text.replace("Lnet/minecraft/world/phys/Vec3;","L"+VECTOR+";").replace("Lnet/minecraft/world/entity/Pose;","I")
                .replace("Lnet/minecraft/core/BlockPos;","Ljava/lang/Object;").replace("Lnet/minecraft/tags/TagKey;","Ljava/lang/Object;")
                .replace("Lnet/minecraft/world/level/Level;","L"+BODY+";").replace("Lnet/minecraft/world/level/material/FluidState;","L"+BODY+";");
    }
    private static ClassNode official(String path,String name) throws Exception {
        try(ZipFile zip=new ZipFile(path)) { ZipEntry entry=zip.getEntry(name+".class");require(entry!=null,"Named official class exists");try(InputStream input=zip.getInputStream(entry)){byte[] data=bytes(input);data[6]=0;data[7]=52;ClassNode node=new ClassNode();new ClassReader(data).accept(node,ClassReader.SKIP_DEBUG|ClassReader.SKIP_FRAMES);return node;} }
    }
    private static ClassNode resource(String name) throws Exception { try(InputStream input=ViaSwimmingStateCheck.class.getClassLoader().getResourceAsStream(name+".class")){require(input!=null,"Compiled class exists: "+name);ClassNode node=new ClassNode();new ClassReader(bytes(input)).accept(node,0);return node;} }
    private static byte[] bytes(InputStream input) throws Exception { ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] data=new byte[8192];int n;while((n=input.read(data))!=-1)out.write(data,0,n);return out.toByteArray(); }
    private static MethodNode method(ClassNode node,String name) { for(Object object:node.methods)if(((MethodNode)object).name.equals(name))return (MethodNode)object;throw new AssertionError("Missing "+node.name+"."+name); }
    private static AbstractInsnNode previous(AbstractInsnNode insn) { do { insn=insn.getPrevious(); }while(insn!=null&&insn.getOpcode()<0);return insn; }
    private static boolean[] bools() { return new boolean[] {false,true}; }
    private static Unsafe unsafe() throws Exception { Field field=Unsafe.class.getDeclaredField("theUnsafe");field.setAccessible(true);return (Unsafe)field.get(null); }
    private static final class Loader extends ClassLoader { Loader(){this(ViaSwimmingStateCheck.class.getClassLoader());} Loader(ClassLoader parent){super(parent);} Class<?> define(byte[] bytes){return defineClass(null,bytes,0,bytes.length);} }
    private static void equal(double a,double b,String message) { require(Double.doubleToLongBits(a)==Double.doubleToLongBits(b)||a==b,message+": "+a+" != "+b); }
    private static void require(boolean value,String message) { assertions++;if(!value)throw new AssertionError(message); }
}
