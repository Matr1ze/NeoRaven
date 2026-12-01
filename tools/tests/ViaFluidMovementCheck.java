package xyz.daikirai.via.modern;

import net.minecraft.block.BlockLiquid;
import net.minecraft.block.Block;
import net.minecraft.block.BlockLadder;
import net.minecraft.block.BlockTrapDoor;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.init.Blocks;
import net.minecraft.init.Bootstrap;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.world.World;
import net.minecraft.world.chunk.IChunkProvider;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import sun.misc.Unsafe;

import java.io.InputStream;
import java.io.ByteArrayOutputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.security.Permission;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.IdentityHashMap;
import java.util.ArrayList;
import java.util.zip.ZipFile;
import java.util.zip.ZipEntry;

/** Native target checks, numeric vanilla-oracle replay, and real native World/AABB fluid fixtures. */
public final class ViaFluidMovementCheck {
    private static int assertions;
    private ViaFluidMovementCheck() { }

    public static void main(String[] args) throws Exception {
        System.setSecurityManager(new SecurityManager() {
            @Override public void checkPermission(Permission permission) { }
            @Override public void checkConnect(String host, int port) { throw new SecurityException("Fluid replay forbids sockets"); }
            @Override public void checkListen(int port) { throw new SecurityException("Fluid replay forbids listening"); }
            @Override public void checkAccept(String host, int port) { throw new SecurityException("Fluid replay forbids accepting"); }
        });
        nativeTargets();
        verticalWaterRules();
        currentRules();
        ladderGeometry();
        worldFluidFixtures();
        climbBoundaryFixtures();
        productionHandlersInNativeBranches(args.length == 0 ? null : args[0]);
        System.out.println("PASS ViaFluidMovementCheck (" + assertions + " assertions; no sockets opened)");
    }

    private static void nativeTargets() throws Exception {
        String living = "net/minecraft/entity/EntityLivingBase";
        MethodNode travel = method(read(living), "moveEntityWithHeading", "(FF)V");
        int yWrites = 0, moves = 0, horizontalReads = 0, waterDrag = 0, liquidGravity = 0, downLimit = 0;
        for (AbstractInsnNode instruction : travel.instructions.toArray()) {
            if (instruction instanceof FieldInsnNode) {
                FieldInsnNode field = (FieldInsnNode) instruction;
                if (field.getOpcode() == Opcodes.PUTFIELD && field.name.equals("motionY")) {
                    require(field.owner.equals(living), "Native Y field owner must match the redirect owner");
                    if (yWrites == 11) {
                        require(previousReal(field).getOpcode() == Opcodes.DSUB, "Water target #11 writes the gravity subtraction");
                        AbstractInsnNode constant = previousReal(previousReal(field));
                        require(constant instanceof LdcInsnNode && Double.valueOf(.02D).equals(((LdcInsnNode) constant).cst),
                                "Water target #11 follows the second .02D constant");
                        require(previousReal(previousReal(constant)) instanceof InsnNode,
                                "Water target remains the native DUP / GETFIELD arithmetic sequence");
                    }
                    yWrites++;
                }
                if (field.getOpcode() == Opcodes.GETFIELD && field.name.equals("isCollidedHorizontally")) {
                    if (horizontalReads == 0) require(moves == 1, "First horizontal read is the air ladder branch, after first move");
                    horizontalReads++;
                }
            } else if (instruction instanceof MethodInsnNode) {
                MethodInsnNode call = (MethodInsnNode) instruction;
                if (call.name.equals("moveEntity") && call.desc.equals("(DDD)V")) {
                    require(call.owner.equals(living), "Native move call owner matches exact redirect owner");
                    if (moves == 2) require(yWrites == 10, "Third move call is water, after the lava writes");
                    moves++;
                }
            } else if (instruction instanceof LdcInsnNode) {
                Object value = ((LdcInsnNode) instruction).cst;
                if (Float.valueOf(.8F).equals(value)) waterDrag++;
                if (Double.valueOf(.02D).equals(value)) liquidGravity++;
                if (Double.valueOf(-.15D).equals(value)) downLimit++;
            }
        }
        require(yWrites == 13 && moves == 3 && horizontalReads == 3, "All hard-coded field/call ordinals match actual Forge travel");
        require(waterDrag == 1 && liquidGravity == 2 && downLimit == 2, "ModifyConstant counts match actual travel");
        MethodNode update = method(read(living), "onLivingUpdate", "()V");
        require(calls(update, living, "isInWater", "()Z") == 1, "Exactly one water jump query in native onLivingUpdate");
        MethodNode fall = method(read(living), "updateFallState", "(DZLnet/minecraft/block/Block;Lnet/minecraft/util/BlockPos;)V");
        require(calls(fall, living, "handleWaterMovement", "()Z") == 1,
                "One obsolete mid-move water update in the native fall-state branch");
        MethodNode water = method(read("net/minecraft/entity/Entity"), "handleWaterMovement", "()Z");
        require(calls(water, "net/minecraft/world/World", "handleMaterialAcceleration",
                "(Lnet/minecraft/util/AxisAlignedBB;Lnet/minecraft/block/material/Material;Lnet/minecraft/entity/Entity;)Z") == 1,
                "Single native water interaction call; original bookkeeping stays native");
        MethodNode local = method(read("net/minecraft/client/entity/EntityPlayerSP"), "onLivingUpdate", "()V");
        require(calls(local, "net/minecraft/client/entity/AbstractClientPlayer", "onLivingUpdate", "()V") == 1,
                "Single super update target for water Shift, before travel");
        ClassNode ladder = read("net/minecraft/block/BlockLadder");
        method(ladder, "getCollisionBoundingBox", "(Lnet/minecraft/world/World;Lnet/minecraft/util/BlockPos;Lnet/minecraft/block/state/IBlockState;)Lnet/minecraft/util/AxisAlignedBB;");
        method(ladder, "getSelectedBoundingBox", "(Lnet/minecraft/world/World;Lnet/minecraft/util/BlockPos;)Lnet/minecraft/util/AxisAlignedBB;");
        ClassNode mixin = read("xyz/daikirai/mixin/via/entity/MixinEntityLivingBaseFluidVia");
        String preTravel = annotations(method(mixin, "boop$keepPreTravelWaterState", "(Lnet/minecraft/entity/EntityLivingBase;)Z"));
        require(preTravel.contains("updateFallState") && preTravel.contains("handleWaterMovement()Z") && preTravel.contains("require, 1"),
                "Production water-timing redirect matches the single native fall-state target");
        String gravity = annotations(method(mixin, "boop$waterGravity", "(Lnet/minecraft/entity/EntityLivingBase;D)V"));
        require(gravity.contains("ordinal, 11") && gravity.contains("opcode, 181") && gravity.contains("require, 1"), "Production water field handler matches verified target");
        String down = annotations(method(mixin, "boop$climbingDownLimit", "(D)D"));
        require(down.contains("require, 2") && down.contains("allow, 2"), "Both native downward clamp constants must match");
        String climbable = annotations(method(mixin, "boop$modernClimbable", "(Lorg/spongepowered/asm/mixin/injection/callback/CallbackInfoReturnable;)V"));
        require(climbable.contains("isOnLadder") && climbable.contains("cancellable, true") && climbable.contains("require, 1"),
                "Production climbability hook targets the actual declared native method exactly once");
    }

    private static void verticalWaterRules() {
        for (int i = -1000; i <= 1000; i++) {
            double y = i / 10000.0D;
            for (boolean falling : new boolean[] {false, true}) {
                double expected = y - .005D;
                if (falling && Math.abs(y - .005D) >= .003D && Math.abs(y - .08D / 16D) < .003D) expected = -.003D;
                equal(ViaModernFluidMovement.fallingAfterWaterDrag(y, falling, false), expected, "Modern fluid falling numeric oracle");
                equal(ViaModernFluidMovement.fallingAfterWaterDrag(y, falling, true), y, "Sprinting omits water gravity");
            }
        }
        equal(ViaModernFluidMovement.waterDrag(false), .8F, "Non-sprint water drag");
        equal(ViaModernFluidMovement.waterDrag(true), .9F, "Sprint water drag");
        double stationaryY = 0.0D;
        for (int i = 0; i < 25; i++) {
            stationaryY = ViaModernFluidMovement.fallingAfterWaterDrag(stationaryY * (double).8F, stationaryY <= 0, false);
        }
        require(stationaryY > -.026D && stationaryY < -.024D, "Modern passive water terminal Y tends to -.025, not native -.1");
        for (double depth : new double[] {0, .001D, .399999D, .4D, Math.nextUp(.4D), 1.5D}) {
            require(ViaModernFluidMovement.liquidJump(true, depth) == (depth > .4D), "Grounded shallow water uses normal jump");
            require(ViaModernFluidMovement.liquidJump(false, depth) == (depth > 0D), "Airborne water uses liquid jump");
        }
        equal(ViaModernFluidMovement.climbMinimum(), -(double).15F, "Modern climb clamp uses widened float");
        for (int level = 0; level < 16; level++) {
            equal(ViaModernFluidMovement.ownWaterHeight(level), (8 - (level < 8 ? level : 0)) / 9F, "Fluid height is float amount/9");
        }
        for (int level = 0; level <= 3; level++) for (boolean ground : new boolean[] {false, true}) {
            float efficiency = level == 0 ? 0F : .33333334F + .33333334F * (level - 1);
            if (!ground) efficiency *= .5F;
            equal(ViaModernFluidMovement.waterEfficiency(level, ground), efficiency, "Depth Strider official attribute efficiency");
            equal(ViaModernFluidMovement.waterDrag(false, level, ground), .8F + (.54600006F - .8F) * efficiency, "Efficiency is rounded before drag lerp");
            equal(ViaModernFluidMovement.waterAcceleration(.1F, level, ground), .02F + (.1F - .02F) * efficiency, "Efficiency is rounded before acceleration lerp");
        }
    }

    private static void currentRules() {
        double[] none = ViaModernFluidMovement.current(0, 0, 0, 0, 0, 0);
        equal(none[0], 0, "No samples, no current");
        for (int count = 1; count <= 8; count++) {
            for (int i = 1; i <= 30; i++) {
                double x = i / 30D;
                double z = (30 - i) / 30D;
                double[] actual = ViaModernFluidMovement.current(x, 0, z, count, .1, .1);
                equal(actual[0], x * (1D / count) * .014D, "Flow is averaged, not globally normalized");
                equal(actual[2], z * (1D / count) * .014D, "Both axes keep averaged flow magnitude");
            }
        }
        double[] shallow = ViaModernFluidMovement.current(.1D, 0, 0, 1, 0, 0);
        equal(shallow[0], .0045000000000000005D, "Small current pushes resting player by the modern minimum");
        double[] active = ViaModernFluidMovement.current(.1D, 0, 0, 1, .1, 0);
        equal(active[0], .1D * .014D, "Moving player does not receive the resting minimum");
        require(ViaModernFluidMovement.current(.001D, 0, 0, 1, 0, 0)[0] == 0D, "Current sum squared threshold is applied before scaling");
    }

    private static void ladderGeometry() {
        for (int[] pos : new int[][] {{0, 0, 0}, {-20, 64, 17}, {29999999, 200, -29999999}}) {
            for (int face = 2; face <= 5; face++) {
                double[] b = ViaModernFluidMovement.ladderBounds(face, pos[0], pos[1], pos[2]);
                AxisAlignedBB ladder = new AxisAlignedBB(b[0], b[1], b[2], b[3], b[4], b[5]);
                equal(face < 4 ? ladder.maxZ - ladder.minZ : ladder.maxX - ladder.minX, .1875D, "Ladder collision is three pixels thick");
                equal(ladder.maxY - ladder.minY, 1D, "Ladder full height");
                equal(face < 4 ? ladder.maxX - ladder.minX : ladder.maxZ - ladder.minZ, 1D, "Ladder full width");
                require(ladder.intersectsWith(new AxisAlignedBB(pos[0], pos[1], pos[2], pos[0] + 1, pos[1] + 1, pos[2] + 1)), "Real native AABB overlaps ladder");
            }
        }
        require(ViaModernFluidMovement.ladderBounds(0, 0, 0, 0) == null, "Invalid vertical facing preserves fallback");
        double[] south = ViaModernFluidMovement.ladderBounds(3, 0, 0, 0);
        AxisAlignedBB modern = new AxisAlignedBB(south[0], south[1], south[2], south[3], south[4], south[5]);
        AxisAlignedBB legacy = new AxisAlignedBB(0, 0, 0, 1, 1, .125D);
        AxisAlignedBB player = new AxisAlignedBB(.2, 0, .5, .8, 1.8, 1.1);
        equal(modern.calculateZOffset(player, -.6) - legacy.calculateZOffset(player, -.6), .0625D, "Real native collision sees exact one-pixel ladder difference");
    }

    private static void worldFluidFixtures() throws Exception {
        // Only register real vanilla block states; item/stat/language boot needs Forge's LaunchClassLoader.
        Field registered = Bootstrap.class.getDeclaredField("alreadyRegistered");
        registered.setAccessible(true);
        registered.setBoolean(null, true);
        Block.registerBlocks();
        Grid world = (Grid) unsafe().allocateInstance(Grid.class);
        world.blocks = new HashMap<BlockPos, IBlockState>();
        world.loaded = true;
        Body body = (Body) unsafe().allocateInstance(Body.class);
        body.worldObj = world;
        body.setEntityBoundingBox(new AxisAlignedBB(.2D, .5D, .2D, .8D, 2.3D, .8D));
        world.blocks.put(new BlockPos(0, 0, 0), Blocks.water.getDefaultState());
        equal(ViaModernWaterState.depth(body), (double)(8F / 9F) - .5D, "Full fluid box detects shallow water ignored by native .4 inset");
        require(ViaModernWaterState.update(body), "Shallow contact sets water state");
        equal(body.motionX, 0, "Still water does not push");
        equal(body.motionY, 0, "Still water has no vertical current");
        world.blocks.put(new BlockPos(0, 1, 0), Blocks.water.getDefaultState());
        equal(ViaModernWaterState.depth(body), 1D + (double)(8F / 9F) - .5D, "Vertically contiguous water has correct surface height");
        world.blocks.clear();
        body.setEntityBoundingBox(new AxisAlignedBB(.2D, 0, .2D, .8D, 1.8D, .8D));
        world.blocks.put(new BlockPos(0, 0, 0), Blocks.water.getDefaultState());
        world.blocks.put(new BlockPos(1, 0, 0), Blocks.flowing_water.getDefaultState().withProperty(BlockLiquid.LEVEL, 1));
        body.motionX = body.motionY = body.motionZ = 0D;
        require(ViaModernWaterState.update(body), "Flowing water still sets water state");
        equal(body.motionX, .014D, "Real production flow scanner pushes toward lower neighboring water");
        equal(body.motionZ, 0D, "Flow scanner does not invent cross-axis current");
        for (Object value : Block.blockRegistry) {
            Block block = (Block) value;
            int id = Block.getIdFromBlock(block);
            require(id >= 0 && id <= 197, "Fixture uses only the 198 native vanilla block IDs");
            // Independently resolved official tag mapping records zero material disagreements for those 198 IDs.
            require(ViaModernFluidMovement.blocksFluidFlow(id, !block.getMaterial().blocksMovement())
                    == block.getMaterial().blocksMovement(), "Known ID lookup ignores fallback and matches verified official membership: " + id);
        }
        require(ViaModernFluidMovement.blocksFluidFlow(500, true), "Unknown modded ID preserves solid native fallback");
        require(!ViaModernFluidMovement.blocksFluidFlow(500, false), "Unknown modded ID preserves passable native fallback");
        require(ViaModernFluidMovement.blocksFluidFlow(Block.getIdFromBlock(Blocks.standing_sign), false), "Official all_signs tag blocks downward-neighbor flow");
        require(ViaModernFluidMovement.blocksFluidFlow(Block.getIdFromBlock(Blocks.stone_pressure_plate), false), "Official pressure plate tag member blocks downward-neighbor flow");
        require(!ViaModernFluidMovement.blocksFluidFlow(Block.getIdFromBlock(Blocks.ladder), true), "Ladders are excluded from official fluid blocker tag");
        require(!ViaModernFluidMovement.blocksFluidFlow(Block.getIdFromBlock(Blocks.vine), true), "Vines are excluded from official fluid blocker tag");
        require(!ViaModernFluidMovement.blocksFluidFlow(Block.getIdFromBlock(Blocks.snow_layer), true), "Snow layer is distinct from full snow block");
        require(ViaModernFluidMovement.blocksFluidFlow(Block.getIdFromBlock(Blocks.snow), false), "Native full snow maps to modern snow_block, not modern snow layer");
        world.loaded = false;
        equal(ViaModernWaterState.depth(body), 0D, "Unloaded scan does not read fluid state");
        require(!ViaModernWaterState.update(body), "Unloaded scan does not push");
        System.out.println("World fixtures use native registered BlockLiquid, BlockPos and AxisAlignedBB with a deterministic block grid; no full client boot.");
    }

    public static final class Grid extends World {
        Map<BlockPos, IBlockState> blocks;
        boolean loaded;
        List<AxisAlignedBB> obstacles;
        private Grid() { super(null, null, null, null, true); }
        @Override protected IChunkProvider createChunkProvider() { return null; }
        @Override protected int getRenderDistanceChunks() { return 8; }
        @Override public IBlockState getBlockState(BlockPos pos) { IBlockState state = blocks.get(pos); return state == null ? Blocks.air.getDefaultState() : state; }
        @Override public boolean isAreaLoaded(BlockPos a, BlockPos b) { return loaded; }
        @Override public List<AxisAlignedBB> getCollidingBoundingBoxes(Entity entity, AxisAlignedBB query) {
            List<AxisAlignedBB> result = new ArrayList<AxisAlignedBB>();
            if (obstacles != null) for (AxisAlignedBB obstacle : obstacles) if (obstacle.intersectsWith(query)) result.add(obstacle);
            return result;
        }
    }

    public static final class Body extends Entity {
        private Body() { super(null); }
        @Override protected void entityInit() { }
        @Override protected void readEntityFromNBT(NBTTagCompound tag) { }
        @Override protected void writeEntityToNBT(NBTTagCompound tag) { }
        @Override public boolean isPushedByWater() { return true; }
    }

    public static class LivingBody extends EntityLivingBase {
        public boolean modern, sprint, water;
        public int depthStrider, waterScans;
        public LivingBody() { super(null); }
        @Override public net.minecraft.item.ItemStack getHeldItem() { return null; }
        @Override public net.minecraft.item.ItemStack getEquipmentInSlot(int slot) { return null; }
        @Override public net.minecraft.item.ItemStack getCurrentArmor(int slot) { return null; }
        @Override public void setCurrentItemOrArmor(int slot, net.minecraft.item.ItemStack stack) { }
        @Override public net.minecraft.item.ItemStack[] getInventory() { return new net.minecraft.item.ItemStack[0]; }
        @Override public boolean isSprinting() { return sprint; }
        @Override public boolean isInWater() { return water; }
        @Override public boolean handleWaterMovement() {
            waterScans++;
            water = ViaModernWaterState.update(this);
            return water;
        }
        @Override public float getAIMoveSpeed() { return .1F; }
        @Override public void moveEntity(double x, double y, double z) {
            Grid grid = (Grid)worldObj;
            if (grid.obstacles == null) {
                posX += x; posY += y; posZ += z;
                setEntityBoundingBox(getEntityBoundingBox().offset(x, y, z));
                return;
            }
            AxisAlignedBB initial = getEntityBoundingBox();
            List<double[]> obstacles = new ArrayList<double[]>();
            for (AxisAlignedBB b : grid.obstacles) obstacles.add(bounds(b));
            double[] box = bounds(initial);
            double[] resolved = ViaModernCollisionPhysics.collide(box, x, y, z, obstacles);
            if (ViaModernCollisionPhysics.stepQuery(box, x, y, z, resolved, stepHeight, onGround) != null)
                resolved = ViaModernCollisionPhysics.step(box, x, y, z, resolved, stepHeight, obstacles);
            setEntityBoundingBox(initial.offset(resolved[0], resolved[1], resolved[2]));
            posX = (getEntityBoundingBox().minX + getEntityBoundingBox().maxX) / 2D;
            posY = getEntityBoundingBox().minY;
            posZ = (getEntityBoundingBox().minZ + getEntityBoundingBox().maxZ) / 2D;
            boolean hitX = !ViaModernCollisionPhysics.horizontalEqual(x, resolved[0]);
            boolean hitZ = !ViaModernCollisionPhysics.horizontalEqual(z, resolved[2]);
            isCollidedHorizontally = hitX || hitZ;
            isCollidedVertically = y != resolved[1];
            onGround = isCollidedVertically && y < 0D;
            if (hitX) motionX = 0D;
            if (hitZ) motionZ = 0D;
            if (isCollidedVertically) motionY = 0D;
        }
        @Override public boolean isOffsetPositionInLiquid(double x, double y, double z) {
            return ((Grid)worldObj).obstacles != null && super.isOffsetPositionInLiquid(x, y, z);
        }
        @Override public boolean isOnLadder() {
            if (modern) return ViaModernWaterState.onClimbable(this);
            BlockPos pos = new BlockPos(posX, getEntityBoundingBox().minY, posZ);
            return worldObj.getBlockState(pos).getBlock().isLadder(worldObj, pos, this);
        }
        public int depthModifier() { return depthStrider; }
    }

    public static final class Selector {
        public static boolean nativeModernTerrainPhysics(EntityLivingBase body) { return ((LivingBody) body).modern; }
        public static int depthModifier(Entity body) { return ((LivingBody) body).depthModifier(); }
    }

    private static void productionHandlersInNativeBranches(String officialJar) throws Exception {
        ClassNode vanilla = read("net/minecraft/entity/EntityLivingBase");
        MethodNode original = method(vanilla, "moveEntityWithHeading", "(FF)V");
        ClassNode generated = read("xyz/daikirai/mixin/via/entity/MixinEntityLivingBaseFluidVia");
        String previousName = generated.name;
        String name = "xyz/daikirai/via/modern/FluidNativeBranchReplay";
        generated.name = name;
        generated.superName = "xyz/daikirai/via/modern/ViaFluidMovementCheck$LivingBody";
        generated.access = Opcodes.ACC_PUBLIC | Opcodes.ACC_SUPER;
        generated.visibleAnnotations = generated.invisibleAnnotations = null;
        for (java.util.Iterator<?> iterator = generated.fields.iterator(); iterator.hasNext();) {
            FieldNode field = (FieldNode) iterator.next();
            if (field.name.equals("isJumping")) iterator.remove();
            else { field.access = Opcodes.ACC_PUBLIC; field.visibleAnnotations = field.invisibleAnnotations = null; }
        }
        for (java.util.Iterator<?> iterator = generated.methods.iterator(); iterator.hasNext();) {
            MethodNode handler = (MethodNode) iterator.next();
            if (handler.name.equals("<init>")) { iterator.remove(); continue; }
            handler.access = Opcodes.ACC_PUBLIC;
            handler.visibleAnnotations = handler.invisibleAnnotations = null;
            for (AbstractInsnNode instruction : handler.instructions.toArray()) {
                if (instruction instanceof FieldInsnNode && ((FieldInsnNode) instruction).owner.equals(previousName)) ((FieldInsnNode) instruction).owner = name;
                if (instruction instanceof MethodInsnNode) {
                    MethodInsnNode call = (MethodInsnNode) instruction;
                    if (call.owner.equals(previousName)) call.owner = name;
                    if (call.owner.equals("xyz/daikirai/via/modern/ViaHooks")) call.owner = "xyz/daikirai/via/modern/ViaFluidMovementCheck$Selector";
                    if (call.owner.equals("net/minecraft/enchantment/EnchantmentHelper") && call.name.equals("getDepthStriderModifier")) {
                        call.owner = "xyz/daikirai/via/modern/ViaFluidMovementCheck$Selector"; call.name = "depthModifier";
                    }
                }
            }
        }
        LdcInsnNode drag = null;
        FieldInsnNode horizontal = null, climbEnd = null;
        int reads = 0;
        for (AbstractInsnNode instruction : original.instructions.toArray()) {
            if (instruction instanceof LdcInsnNode && Float.valueOf(.8F).equals(((LdcInsnNode) instruction).cst)) drag = (LdcInsnNode) instruction;
            if (instruction instanceof FieldInsnNode) {
                FieldInsnNode field = (FieldInsnNode) instruction;
                if (field.getOpcode() == Opcodes.GETFIELD && field.name.equals("isCollidedHorizontally") && reads++ == 0) horizontal = field;
                if (horizontal != null && climbEnd == null && field.getOpcode() == Opcodes.PUTFIELD && field.name.equals("motionY")) climbEnd = field;
            }
        }
        require(drag != null && horizontal != null && climbEnd != null, "Native branch extraction anchors exist");
        AbstractInsnNode waterStart = previousReal(previousReal(previousReal(drag)));
        AbstractInsnNode preceding = previousReal(waterStart);
        require(preceding instanceof JumpInsnNode, "Water branch follows the native lava GOTO");
        LabelNode endWater = ((JumpInsnNode) preceding).label;
        MethodNode nativeWater = range("replayNativeWater", "(FF)V", waterStart, endWater);
        MethodNode water = range("replayWater", "(FF)V", waterStart, endWater);
        for (MethodNode replay : new MethodNode[] {nativeWater, water}) {
            for (AbstractInsnNode instruction : replay.instructions.toArray()) {
                if (instruction instanceof MethodInsnNode && ((MethodInsnNode)instruction).name.equals("getDepthStriderModifier")) {
                    replay.instructions.set(instruction, new MethodInsnNode(Opcodes.INVOKEVIRTUAL, generated.superName, "depthModifier", "()I", false));
                }
            }
        }
        for (AbstractInsnNode instruction : water.instructions.toArray()) {
            if (instruction instanceof LdcInsnNode) {
                Object value = ((LdcInsnNode)instruction).cst;
                String handler = Double.valueOf(.02D).equals(value) ? "boop$deferWaterGravity" : null;
                if (handler != null) {
                    InsnList replacement = new InsnList(); replacement.add(new VarInsnNode(Opcodes.ALOAD, 0)); replacement.add(new LdcInsnNode(value));
                    replacement.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, name, handler, value instanceof Float ? "(F)F" : "(D)D", false));
                    water.instructions.insertBefore(instruction, replacement); water.instructions.remove(instruction);
                }
            } else if (instruction instanceof FieldInsnNode) {
                FieldInsnNode field = (FieldInsnNode)instruction;
                if (field.getOpcode() == Opcodes.PUTFIELD && field.name.equals("motionY") && previousReal(field).getOpcode() == Opcodes.DSUB) {
                    InsnList replacement = new InsnList(); replacement.add(new VarInsnNode(Opcodes.DSTORE, 20)); replacement.add(new VarInsnNode(Opcodes.ASTORE, 19));
                    replacement.add(new VarInsnNode(Opcodes.ALOAD, 0)); replacement.add(new VarInsnNode(Opcodes.ALOAD, 19)); replacement.add(new VarInsnNode(Opcodes.DLOAD, 20));
                    replacement.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, name, "boop$waterGravity", "(Lnet/minecraft/entity/EntityLivingBase;D)V", false));
                    water.instructions.insertBefore(field, replacement); water.instructions.remove(field);
                }
            } else if (instruction instanceof MethodInsnNode && ((MethodInsnNode)instruction).name.equals("moveFlying")) {
                InsnList replacement = new InsnList();
                replacement.add(new VarInsnNode(Opcodes.ALOAD, 0)); replacement.add(new VarInsnNode(Opcodes.FLOAD, 5));
                replacement.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, name, "boop$waterSprintDrag", "(F)F", false)); replacement.add(new VarInsnNode(Opcodes.FSTORE, 5));
                replacement.add(new VarInsnNode(Opcodes.FSTORE, 24)); replacement.add(new VarInsnNode(Opcodes.FSTORE, 23)); replacement.add(new VarInsnNode(Opcodes.FSTORE, 22)); replacement.add(new VarInsnNode(Opcodes.ASTORE, 21));
                replacement.add(new VarInsnNode(Opcodes.ALOAD, 0)); replacement.add(new VarInsnNode(Opcodes.ALOAD, 21)); replacement.add(new VarInsnNode(Opcodes.FLOAD, 22)); replacement.add(new VarInsnNode(Opcodes.FLOAD, 23)); replacement.add(new VarInsnNode(Opcodes.FLOAD, 24));
                replacement.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, name, "boop$waterAcceleration", "(Lnet/minecraft/entity/EntityLivingBase;FFF)V", false));
                water.instructions.insertBefore(instruction, replacement); water.instructions.remove(instruction);
            } else if (instruction instanceof MethodInsnNode && ((MethodInsnNode)instruction).name.equals("moveEntity")) {
                InsnList replacement = new InsnList(); replacement.add(new VarInsnNode(Opcodes.DSTORE, 24)); replacement.add(new VarInsnNode(Opcodes.DSTORE, 22)); replacement.add(new VarInsnNode(Opcodes.DSTORE, 20)); replacement.add(new VarInsnNode(Opcodes.ASTORE, 19));
                replacement.add(new VarInsnNode(Opcodes.ALOAD, 0)); replacement.add(new VarInsnNode(Opcodes.ALOAD, 19)); replacement.add(new VarInsnNode(Opcodes.DLOAD, 20)); replacement.add(new VarInsnNode(Opcodes.DLOAD, 22)); replacement.add(new VarInsnNode(Opcodes.DLOAD, 24));
                replacement.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, name, "boop$waterClimbAfterMove", "(Lnet/minecraft/entity/EntityLivingBase;DDD)V", false));
                water.instructions.insertBefore(instruction, replacement); water.instructions.remove(instruction);
            }
        }
        InsnList head = new InsnList(); head.add(new VarInsnNode(Opcodes.ALOAD, 0)); head.add(new VarInsnNode(Opcodes.FLOAD, 1)); head.add(new VarInsnNode(Opcodes.FLOAD, 2)); head.add(new InsnNode(Opcodes.ACONST_NULL));
        head.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, name, "boop$captureFluidTravel", "(FFLorg/spongepowered/asm/mixin/injection/callback/CallbackInfo;)V", false)); water.instructions.insert(head);
        LabelNode endClimb = ((JumpInsnNode)horizontal.getNext()).label;
        MethodNode climb = range("replayClimb", "()V", previousReal(horizontal), endClimb);
        for (AbstractInsnNode instruction : climb.instructions.toArray()) if (instruction instanceof FieldInsnNode && ((FieldInsnNode)instruction).name.equals("isCollidedHorizontally")) {
            climb.instructions.insertBefore(previousReal(instruction), new VarInsnNode(Opcodes.ALOAD, 0));
            climb.instructions.set(instruction, new MethodInsnNode(Opcodes.INVOKEVIRTUAL, name, "boop$jumpCanClimb", "(Lnet/minecraft/entity/EntityLivingBase;)Z", false));
        }
        generated.methods.add(nativeWater); generated.methods.add(water); generated.methods.add(climb);
        // Replay the complete native pre-fall water check, including its dry-state guard.
        MethodNode nativeFall = method(vanilla, "updateFallState", "(DZLnet/minecraft/block/Block;Lnet/minecraft/util/BlockPos;)V");
        LabelNode endFallWater = null;
        for (AbstractInsnNode instruction : nativeFall.instructions.toArray())
            if (instruction instanceof JumpInsnNode) { endFallWater = ((JumpInsnNode) instruction).label; break; }
        require(endFallWater != null, "Native fall-state water guard has a branch endpoint");
        MethodNode fallWater = range("replayFallWater", "()V", nativeFall.instructions.getFirst(), endFallWater);
        for (AbstractInsnNode instruction : fallWater.instructions.toArray())
            if (instruction instanceof MethodInsnNode && ((MethodInsnNode) instruction).name.equals("handleWaterMovement")) {
                fallWater.instructions.insertBefore(instruction, new VarInsnNode(Opcodes.ALOAD, 0));
                fallWater.instructions.set(instruction, new MethodInsnNode(Opcodes.INVOKEVIRTUAL, name,
                        "boop$keepPreTravelWaterState", "(Lnet/minecraft/entity/EntityLivingBase;)Z", false));
            }
        generated.methods.add(fallWater);
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_FRAMES | ClassWriter.COMPUTE_MAXS); generated.accept(writer);
        Class<?> replayClass = new ReplayLoader().define(writer.toByteArray());
        Method modernMethod = replayClass.getMethod("replayWater", float.class, float.class);
        Method nativeMethod = replayClass.getMethod("replayNativeWater", float.class, float.class);
        Method climbMethod = replayClass.getMethod("replayClimb");
        Grid grid = (Grid) unsafe().allocateInstance(Grid.class); grid.blocks = new HashMap<BlockPos, IBlockState>(); grid.loaded = true;
        Method fallWaterMethod = replayClass.getMethod("replayFallWater");
        for (boolean enabled : new boolean[] {false, true}) {
            grid.blocks.clear();
            grid.blocks.put(new BlockPos(1, 0, 0), Blocks.flowing_water.getDefaultState().withProperty(BlockLiquid.LEVEL, 2));
            grid.blocks.put(new BlockPos(0, 0, 0), Blocks.flowing_water.getDefaultState().withProperty(BlockLiquid.LEVEL, 3));
            LivingBody entering = replayBody(replayClass, grid); entering.modern = enabled;
            entering.motionX = .08D; entering.motionY = -.12D;
            fallWaterMethod.invoke(entering);
            require(entering.waterScans == (enabled ? 0 : 1),
                    "Modern entering-water move keeps the base-tick sample; native sessions still rescan");
            require(entering.water == !enabled, "Modern water contact is deferred to the next base tick");
            equal(entering.motionY, -.12D, "Mid-move water check does not invent vertical current");
            if (enabled) {
                equal(entering.motionX, .08D, "Entering water cannot apply horizontal flow in the preceding air tick");
                entering.handleWaterMovement();
                require(entering.water && entering.waterScans == 1, "The next real base-tick update still detects water");
                require(entering.motionX != .08D, "The next base tick applies the real flowing-water current");
            } else require(entering.motionX != .08D, "Legacy fallback retains its native immediate water-current update");
            fallWaterMethod.invoke(entering);
            require(entering.waterScans == 1, "Native wet-state guard prevents a second scan when already in water");
        }
        grid.blocks.clear();
        for (boolean enabled : new boolean[] {false, true}) for (boolean sprint : new boolean[] {false, true}) for (int i = -50; i <= 50; i++) {
            LivingBody body = replayBody(replayClass, grid); body.modern = enabled; body.sprint = sprint; body.motionX = .02D; body.motionY = i / 1000D; body.motionZ = -.01D;
            double oldY = body.motionY; modernMethod.invoke(body, 0F, 0F);
            if (enabled) {
                equal(body.motionX, .02D * (double)(sprint ? .9F : .8F), "Production water branch horizontal drag");
                equal(body.motionZ, -.01D * (double)(sprint ? .9F : .8F), "Production water branch Z drag");
                equal(body.motionY, ViaModernFluidMovement.fallingAfterWaterDrag(oldY * (double).8F, oldY <= 0, sprint), "Production water field redirect receives post-drag Y");
                equal(body.posY, oldY, "Water physics changes next velocity, not this tick's movement");
            } else {
                LivingBody nativeBody = replayBody(replayClass, grid); nativeBody.sprint = sprint; nativeBody.motionX=.02D; nativeBody.motionY=oldY; nativeBody.motionZ=-.01D;
                nativeMethod.invoke(nativeBody, 0F, 0F);
                equal(body.motionX, nativeBody.motionX, "Disabled water branch native X bitwise"); equal(body.motionY, nativeBody.motionY, "Disabled water branch native Y bitwise"); equal(body.motionZ, nativeBody.motionZ, "Disabled water branch native Z bitwise"); equal(body.posY, nativeBody.posY, "Disabled water branch native displacement");
            }
        }
        Field jumping = EntityLivingBase.class.getDeclaredField("isJumping"); jumping.setAccessible(true);
        for (int level = 0; level <= 3; level++) for (boolean ground : new boolean[] {false, true}) for (boolean sprint : new boolean[] {false, true}) {
            LivingBody body = replayBody(replayClass, grid); body.modern = true; body.sprint = sprint; body.depthStrider = level; body.onGround = ground;
            modernMethod.invoke(body, 0F, .98F);
            double accelerated = (double)(.98F * ViaModernFluidMovement.waterAcceleration(.1F, level, ground));
            equal(body.posZ, accelerated, "Native moveFlying executes exact production Depth Strider acceleration");
            equal(body.motionZ, accelerated * (double)ViaModernFluidMovement.waterDrag(sprint, level, ground), "Exact production Depth Strider drag after native move");
        }
        for (Block block : new Block[] {Blocks.ladder, Blocks.vine, Blocks.air}) {
            grid.blocks.put(new BlockPos(0, 0, 0), block.getDefaultState());
            for (boolean enabled : new boolean[] {false, true}) for (boolean jump : new boolean[] {false, true}) for (boolean collision : new boolean[] {false, true}) {
                LivingBody body = replayBody(replayClass, grid); body.motionY = -.1D; body.isCollidedHorizontally = collision; jumping.setBoolean(body, jump); replayClass.getField("boop$modernFluidTravel").setBoolean(body, enabled);
                climbMethod.invoke(body);
                equal(body.motionY, (block != Blocks.air && (collision || enabled && jump)) ? .2D : -.1D, "Real native ladder/vine branch with production jump guard");
            }
        }
        Method climbableHandler = replayClass.getMethod("boop$modernClimbable", CallbackInfoReturnable.class);
        for (boolean enabled : new boolean[] {false,true}) for (Block block : new Block[] {Blocks.ladder,Blocks.vine,Blocks.air}) {
            LivingBody body=replayBody(replayClass,grid); body.modern=enabled;
            grid.blocks.clear(); grid.blocks.put(new BlockPos(0,0,0),block.getDefaultState());
            CallbackInfoReturnable<Boolean> result=new CallbackInfoReturnable<Boolean>("offline-climbable",true);
            climbableHandler.invoke(body,result);
            require(result.isCancelled()==enabled,"Climbable production hook leaves every disabled protocol/entity native");
            if(enabled) require(result.getReturnValue()==(block!=Blocks.air),"Climbable production hook returns center-block truth");
        }
        if (officialJar != null) waterBoundaryOracle(replayClass, modernMethod, officialJar);
        else System.out.println("Official 26.3 water-boundary oracle skipped: supply the official client JAR as argument.");
        System.out.println("Actual native water and air-climb branches ran with compiled production handlers merged by ASM; session selection/world movement use explicit headless fixtures.");
    }

    private static double[] bounds(AxisAlignedBB b) { return new double[] {b.minX, b.minY, b.minZ, b.maxX, b.maxY, b.maxZ}; }

    private static void climbBoundaryFixtures() throws Exception {
        Grid grid = (Grid)unsafe().allocateInstance(Grid.class); grid.blocks = new HashMap<BlockPos, IBlockState>(); grid.loaded = true;
        LivingBody body = (LivingBody)unsafe().allocateInstance(LivingBody.class); body.worldObj = grid;
        for (EnumFacing face : EnumFacing.Plane.HORIZONTAL) {
            IBlockState ladder = Blocks.ladder.getDefaultState().withProperty(BlockLadder.FACING, face);
            for (Block block : new Block[] {Blocks.ladder, Blocks.vine}) {
                grid.blocks.clear();
                grid.blocks.put(new BlockPos(-1, 1, 0), block == Blocks.ladder ? ladder : block.getDefaultState());
                grid.blocks.put(new BlockPos(0, 1, 0), block == Blocks.ladder ? ladder : block.getDefaultState());
                for (double x : new double[] {-1.000001D, -.999999D, -.300001D, -.000001D, 0D, .000001D, .999999D, 1D}) {
                    body.posX = x; body.posY = 1D; body.posZ = .5D;
                    body.setEntityBoundingBox(new AxisAlignedBB(x-.3D, 1D, .2D, x+.3D, 2.8D, .8D));
                    require(ViaModernWaterState.onClimbable(body) == (x >= -1D && x < 1D),
                            "Sideways adjacent ladder/vine switch follows feet center, including negative block edge");
                }
            }
            for (Block trapdoor : new Block[] {Blocks.trapdoor, Blocks.iron_trapdoor})
                for (EnumFacing trapFace : EnumFacing.Plane.HORIZONTAL) for (boolean open : new boolean[] {false,true}) {
                    grid.blocks.clear();
                    body.posX = .5D; body.posY = 1D; body.posZ = .5D;
                    grid.blocks.put(new BlockPos(0,0,0), ladder);
                    grid.blocks.put(new BlockPos(0,1,0), trapdoor.getDefaultState().withProperty(BlockTrapDoor.FACING, trapFace).withProperty(BlockTrapDoor.OPEN, open));
                    require(ViaModernWaterState.onClimbable(body) == (open && face == trapFace),
                            "Open trapdoor continues only an aligned ladder below");
                }
        }
        grid.blocks.clear(); body.posX = .5D; body.posY = 1D; body.posZ = .5D;
        grid.blocks.put(new BlockPos(0,2,0), Blocks.ladder.getDefaultState());
        require(!ViaModernWaterState.onClimbable(body), "A ladder intersecting the upper body cannot replace the feet block");
        grid.blocks.clear();
        grid.blocks.put(new BlockPos(0,0,0), Blocks.ladder.getDefaultState());
        grid.blocks.put(new BlockPos(0,1,0), Blocks.trapdoor.getDefaultState().withProperty(BlockTrapDoor.OPEN,true));
        body.posY = 2D;
        require(!ViaModernWaterState.onClimbable(body), "Leaving the top of a ladder immediately clears climbability");
    }

    public static final class Vector {
        public final double x, y, z;
        public Vector(double x, double y, double z) { this.x=x; this.y=y; this.z=z; }
        public Vector multiply(double x, double y, double z) { return new Vector(this.x*x,this.y*y,this.z*z); }
        public Vector add(double x, double y, double z) { return new Vector(this.x+x,this.y+y,this.z+z); }
    }

    public static class OfficialBody extends LivingBody {
        public Vector getDeltaMovement() { return new Vector(motionX,motionY,motionZ); }
        public void setDeltaMovement(Vector v) { motionX=v.x; motionY=v.y; motionZ=v.z; }
        public void setDeltaMovement(double x,double y,double z) { motionX=x; motionY=y; motionZ=z; }
        public float getWaterSlowDown() { return .8F; }
        public boolean onGround() { return onGround; }
        public float getSpeed() { return .1F; }
        public double getAttributeValue(Object unused) { return (double).33333334F * depthStrider; }
        public boolean hasEffect(Object unused) { return false; }
        public void moveRelative(float acceleration, Vector input) { moveFlying((float)input.x,(float)input.z,acceleration); }
        public void move(Object unused, Vector v) { moveEntity(v.x,v.y,v.z); }
        public boolean onClimbable() { return ViaModernWaterState.onClimbable(this); }
        public double getY() { return posY; }
        public boolean isFree(double x,double y,double z) { return super.isOffsetPositionInLiquid(x,y,z); }
    }

    private static void waterBoundaryOracle(Class<?> productionType, Method productionTravel, String officialJar) throws Exception {
        ClassNode source = official(officialJar,"net/minecraft/world/entity/LivingEntity");
        String name = "xyz/daikirai/via/modern/FluidOfficialWaterReplay";
        String vector = ViaFluidMovementCheck.class.getName().replace('.','/') + "$Vector";
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_FRAMES | ClassWriter.COMPUTE_MAXS);
        writer.visit(Opcodes.V1_8,Opcodes.ACC_PUBLIC,name,null,ViaFluidMovementCheck.class.getName().replace('.','/') + "$OfficialBody",null);
        for (String methodName : new String[] {"travelInWater","getFluidFallingAdjustedMovement","jumpOutOfFluid"}) {
            MethodNode extracted = null;
            for (Object value : source.methods) if (((MethodNode)value).name.equals(methodName)) extracted = (MethodNode)value;
            require(extracted != null,"Official water oracle method exists: " + methodName);
            extracted.access=Opcodes.ACC_PUBLIC; extracted.signature=null;
            extracted.desc=officialDescriptor(extracted.desc,vector);
            for (AbstractInsnNode instruction : extracted.instructions.toArray()) {
                if (instruction instanceof FieldInsnNode) {
                    FieldInsnNode field=(FieldInsnNode)instruction;
                    if (field.getOpcode()==Opcodes.GETSTATIC) extracted.instructions.set(field,new InsnNode(Opcodes.ACONST_NULL));
                    else {
                        field.owner=field.owner.equals("net/minecraft/world/phys/Vec3") ? vector : name;
                        field.desc=officialDescriptor(field.desc,vector);
                        if (field.name.equals("horizontalCollision")) field.name="isCollidedHorizontally";
                    }
                } else if (instruction instanceof MethodInsnNode) {
                    MethodInsnNode call=(MethodInsnNode)instruction;
                    if (call.owner.equals("net/minecraft/world/entity/LivingEntity")) call.owner=name;
                    else if (call.owner.equals("net/minecraft/world/phys/Vec3")) call.owner=vector;
                    else require(call.owner.equals("java/lang/Math"),"No unexpected official water dependency " + call.owner);
                    call.desc=officialDescriptor(call.desc,vector);
                } else if (instruction instanceof TypeInsnNode && ((TypeInsnNode)instruction).desc.equals("net/minecraft/world/phys/Vec3")) ((TypeInsnNode)instruction).desc=vector;
            }
            extracted.accept(writer);
        }
        writer.visitEnd();
        Class<?> oracleType=new ReplayLoader().define(writer.toByteArray());
        Method oracleTravel=oracleType.getMethod("travelInWater",Vector.class,double.class,boolean.class,double.class);
        for (int scenario=0;scenario<5;scenario++) for (boolean sprint:new boolean[] {false,true}) for (int level=0;level<=3;level++) {
            Grid grid=(Grid)unsafe().allocateInstance(Grid.class); grid.blocks=new HashMap<BlockPos,IBlockState>(); grid.loaded=true; grid.obstacles=new ArrayList<AxisAlignedBB>();
            // Same collision solver/boxes are fixtures for both complete travel branches. The official branch itself supplies drag/gravity/climb/shore decisions.
            if (scenario==0) grid.obstacles.add(new AxisAlignedBB(-4,1.85D,-4,4,3,4)); // low solid ceiling
            if (scenario==1 || scenario==2) grid.obstacles.add(new AxisAlignedBB(.8D,-1D,-4,2D,.5D,4)); // shoreline wall
            if (scenario==2) grid.obstacles.add(new AxisAlignedBB(-4,1.9D,-4,4,3D,4)); // blocked shoreline headroom
            if (scenario==3) grid.blocks.put(new BlockPos(0,0,0),Blocks.ladder.getDefaultState());
            if (scenario==4) grid.blocks.put(new BlockPos(0,0,0),Blocks.vine.getDefaultState());
            if (scenario>=3) {
                grid.obstacles.add(new AxisAlignedBB(.8D,-1D,-4,2D,4D,4));
                grid.blocks.put(new BlockPos(0,1,0),Blocks.water.getDefaultState());
            }
            LivingBody actual=replayBody(productionType,grid), expected=(LivingBody)unsafe().allocateInstance(oracleType);
            expected.worldObj=grid; expected.setEntityBoundingBox(actual.getEntityBoundingBox());
            actual.modern=expected.modern=true; actual.sprint=expected.sprint=sprint; actual.depthStrider=expected.depthStrider=level;
            actual.posX=expected.posX=.5D; actual.posZ=expected.posZ=.5D;
            boolean hitCeiling=false, boostedOut=false, climbed=false;
            // Start at matching .6-wide box. Jump is injected before travel, as in LivingEntity.aiStep.
            for (int tick=0;tick<25;tick++) {
                actual.motionX=expected.motionX=.08D;
                actual.motionY+=.03999999910593033D; expected.motionY+=.03999999910593033D;
                double startY=expected.posY; boolean falling=expected.motionY<=0D;
                productionTravel.invoke(actual,0F,0F);
                oracleTravel.invoke(expected,new Vector(0D,0D,0D),.08D,falling,startY);
                equal(actual.posX,expected.posX,"Official water boundary X scenario="+scenario+" tick="+tick);
                equal(actual.posY,expected.posY,"Official water boundary Y scenario="+scenario+" tick="+tick);
                equal(actual.motionX,expected.motionX,"Official water boundary VX scenario="+scenario+" tick="+tick);
                equal(actual.motionY,expected.motionY,"Official water boundary VY scenario="+scenario+" tick="+tick);
                require(actual.isCollidedHorizontally==expected.isCollidedHorizontally,"Official water boundary horizontal flag");
                hitCeiling |= actual.isCollidedVertically && !actual.onGround;
                boostedOut |= actual.motionY == (double).3F;
                climbed |= actual.isCollidedHorizontally && actual.motionY == ViaModernFluidMovement.fallingAfterWaterDrag(.2D*(double).8F,false,sprint);
            }
            if(scenario==0) require(hitCeiling,"Ceiling oracle must actually hit the roof while holding jump");
            if(scenario==1) require(boostedOut,"Shore oracle must execute the true isFree/boost branch");
            if(scenario==2) require(!boostedOut,"Low headroom shoreline cannot execute out-of-fluid boost");
            if(scenario>=3) require(climbed,"Ladder/vine oracle must actually execute water climbing");
        }
        System.out.println("Executed exact official 26.3 travelInWater/gravity/jumpOutOfFluid bytecode for ceiling, shore, blocked shore, ladder and vine boundaries; shared deterministic collision fixtures.");
    }

    private static String officialDescriptor(String desc,String vector) {
        return desc.replace("net/minecraft/world/phys/Vec3",vector).replace("Lnet/minecraft/world/entity/MoverType;","Ljava/lang/Object;").replace("Lnet/minecraft/core/Holder;","Ljava/lang/Object;");
    }
    private static ClassNode official(String path,String name) throws Exception {
        try(ZipFile zip=new ZipFile(path)) {
            ZipEntry entry=zip.getEntry(name+".class"); require(entry!=null,"Named official class exists");
            ByteArrayOutputStream out=new ByteArrayOutputStream();
            try(InputStream input=zip.getInputStream(entry)) { byte[] buffer=new byte[8192]; int length; while((length=input.read(buffer))!=-1) out.write(buffer,0,length); }
            byte[] bytes=out.toByteArray(); bytes[6]=0; bytes[7]=52;
            ClassNode result=new ClassNode(); new ClassReader(bytes).accept(result,ClassReader.SKIP_FRAMES | ClassReader.SKIP_DEBUG); return result;
        }
    }

    private static LivingBody replayBody(Class<?> type, Grid grid) throws Exception { LivingBody body = (LivingBody)unsafe().allocateInstance(type); body.worldObj = grid; body.setEntityBoundingBox(new AxisAlignedBB(.2, 0, .2, .8, 1.8, .8)); return body; }
    private static MethodNode range(String name, String desc, AbstractInsnNode first, LabelNode end) {
        MethodNode method = new MethodNode(Opcodes.ACC_PUBLIC, name, desc, null, null);
        Map<LabelNode, LabelNode> labels = new IdentityHashMap<LabelNode, LabelNode>();
        for (AbstractInsnNode node = first; node != null; node = node.getNext()) { if (node instanceof LabelNode) labels.put((LabelNode)node, new LabelNode()); if (node == end) break; }
        for (AbstractInsnNode node = first; node != null; node = node.getNext()) { if (!(node instanceof FrameNode) && !(node instanceof LineNumberNode)) method.instructions.add(node.clone(labels)); if (node == end) break; }
        method.instructions.add(new InsnNode(Opcodes.RETURN)); return method;
    }
    private static final class ReplayLoader extends ClassLoader { ReplayLoader() { super(ViaFluidMovementCheck.class.getClassLoader()); } Class<?> define(byte[] bytes) { return defineClass(null, bytes, 0, bytes.length); } }

    private static Unsafe unsafe() throws Exception { Field field = Unsafe.class.getDeclaredField("theUnsafe"); field.setAccessible(true); return (Unsafe)field.get(null); }
    private static ClassNode read(String name) throws Exception { InputStream in = ViaFluidMovementCheck.class.getClassLoader().getResourceAsStream(name + ".class"); if (in == null) throw new AssertionError("Missing " + name); try { ClassNode node = new ClassNode(); new ClassReader(in).accept(node, 0); return node; } finally { in.close(); } }
    private static MethodNode method(ClassNode node, String name, String desc) { for (Object value : node.methods) { MethodNode method = (MethodNode)value; if (method.name.equals(name) && method.desc.equals(desc)) return method; } throw new AssertionError("Missing declared method " + node.name + "." + name + desc); }
    private static int calls(MethodNode method, String owner, String name, String desc) { int result = 0; for (AbstractInsnNode i : method.instructions.toArray()) if (i instanceof MethodInsnNode) { MethodInsnNode m = (MethodInsnNode)i; if (m.owner.equals(owner) && m.name.equals(name) && m.desc.equals(desc)) result++; } return result; }
    private static AbstractInsnNode previousReal(AbstractInsnNode instruction) { AbstractInsnNode value = instruction.getPrevious(); while (value != null && value.getOpcode() < 0) value = value.getPrevious(); return value; }
    private static String annotations(MethodNode method) { return flatten(method.visibleAnnotations) + flatten(method.invisibleAnnotations); }
    private static String flatten(Object value) { if (value == null) return ""; if (value instanceof AnnotationNode) return flatten(((AnnotationNode)value).values); if (value instanceof List) { StringBuilder s = new StringBuilder(); for (Object item : (List<?>)value) s.append(flatten(item)).append(", "); return s.toString(); } return String.valueOf(value); }
    private static void equal(double actual, double expected, String message) { require(Double.doubleToLongBits(actual) == Double.doubleToLongBits(expected) || actual == expected, message + ": " + actual + " != " + expected); }
    private static void require(boolean condition, String message) { assertions++; if (!condition) throw new AssertionError(message); }
}
