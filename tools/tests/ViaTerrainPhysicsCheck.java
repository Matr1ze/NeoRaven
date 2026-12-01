package xyz.daikirai.via.modern;

import net.minecraft.util.BlockPos;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.World;
import net.minecraft.init.Blocks;
import net.minecraft.init.Bootstrap;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.*;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.lang.reflect.Method;
import java.security.Permission;
import java.util.HashMap;
import java.util.Map;
import java.util.List;
import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import sun.misc.Unsafe;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/** Runs isolated numerical methods from the actual official 26.3 bytecode on Java 8.
 * This does not start Minecraft, install Mixins, or connect to a server.
 */
public final class ViaTerrainPhysicsCheck implements Opcodes {
    private static final String ORACLE = "xyz/daikirai/via/modern/TerrainOfficialOracle";
    private static int assertions;

    public static void main(String[] args) throws Exception {
        if (args.length == 0 || !args[0].endsWith(".jar")) {
            throw new IllegalArgumentException("Pass the exact official 26.3 client JAR as the first argument");
        }
        System.setSecurityManager(new SecurityManager() {
            @Override public void checkPermission(Permission permission) { }
            @Override public void checkConnect(String host, int port) { throw new SecurityException("No sockets permitted"); }
            @Override public void checkListen(int port) { throw new SecurityException("No sockets permitted"); }
            @Override public void checkAccept(String host, int port) { throw new SecurityException("No sockets permitted"); }
        });
        Class<?> oracle = officialOracle(args[0]);
        frictionReplay(oracle);
        actualNativeAirSprintTransitions(oracle);
        officialPositionCommitBoundaries(oracle);
        slimeLandingReplay(oracle);
        terrainHeightAndSpeedFactors();
        supportDistanceAndTieBreak();
        actualSupportWorldQueries();
        actualProductionLandingHandler();
        nativeAndProductionTargets();
        System.out.println("Executed official 26.3 ground/air acceleration, position-commit guards and slime landing instructions; actual native branch + production redirect replay.");
        System.out.println("PASS ViaTerrainPhysicsCheck (" + assertions + " assertions; no sockets opened)");
    }

    private static void frictionReplay(Class<?> oracle) throws Exception {
        Object instance = oracle.newInstance();
        Method calculate = oracle.getMethod("frictionSpeed", float.class);
        float[] speeds = {0.0F, 0.02F, 0.05F, 0.1F, 0.13F, 0.2F, 0.4F};
        float[] surfaces = {0.0F, 0.1F, 0.4F, 0.6F, Math.nextDown(0.6F), Math.nextUp(0.6F), 0.8F, 0.98F, 0.989F, 1.0F};
        for (float speed : speeds) for (float surface : surfaces) {
            oracle.getField("ground").setBoolean(instance, true);
            oracle.getField("speed").setFloat(instance, speed);
            float exact = (Float) calculate.invoke(instance, surface);
            equal(ViaModernTerrainPhysics.groundAcceleration(speed, surface), exact,
                    "Ground speed equals executed official bytecode speed=" + speed + " friction=" + surface);
            equal(ViaModernTerrainPhysics.horizontalDrag(surface), surface * 0.91F, "Ground drag preserves float arithmetic");
        }
        // Acceleration and drag must use the same pre-travel sample even while crossing a boundary.
        for (float startSurface : new float[]{0.6F, 0.8F, 0.98F}) {
            double velocity = 0;
            double expected = 0;
            oracle.getField("speed").setFloat(instance, 0.1F);
            for (int tick = 0; tick < 100; tick++) {
                float friction = tick < 50 ? startSurface : 0.6F;
                float officialAcceleration = (Float) calculate.invoke(instance, friction);
                velocity = (velocity + (double) ViaModernTerrainPhysics.groundAcceleration(0.1F, friction) * 0.98D)
                        * (double) ViaModernTerrainPhysics.horizontalDrag(friction);
                expected = (expected + (double) officialAcceleration * 0.98D) * (double) (friction * 0.91F);
                equal(velocity, expected, "Ice/slime/ordinary terrain transition tick=" + tick);
            }
        }
    }

    private static void slimeLandingReplay(Class<?> oracle) throws Exception {
        Method bounce = oracle.getMethod("slimeLanding", double.class, double.class);
        for (double velocity : new double[]{-0.08000000000001D, -0.1D, -0.2D, -0.4D, -0.8D, -1.5D, -3.92D}) {
            for (double fraction : new double[]{0, 1.0E-6D, 0.01D, 0.1D, 0.5D, 0.9D, 1.0D}) {
                double resolved = velocity * fraction;
                double official = (Double) bounce.invoke(null, velocity, resolved);
                equal(ViaModernTerrainPhysics.slimeBounce(velocity, resolved), official,
                        "Slime restitution equals executed official expression vy=" + velocity + " portion=" + fraction);
            }
        }
        for (double velocity : new double[]{0, 0.42D, -0.003D, -0.0784000015258789D, -0.08D}) {
            equal(ViaModernTerrainPhysics.slimeBounce(velocity, 0), 0.0D, "Resting/ascending/at-gravity contact cannot bounce");
        }
        require(ViaModernTerrainPhysics.slimeBounce(-0.4D, -0.2D) > 0.4D,
                "The modern restitution compensates gravity already consumed before landing");
        equal(ViaModernTerrainPhysics.slimeStepFactor(0, false), 0.4D, "Stationary slime stepOn slowdown");
        for (double velocity : new double[]{-1, -0.1D, Math.nextUp(-0.1D), -0.0784000015258789D, -0.003D, 0, 0.003D, 0.099D, 0.1D, 1}) {
            equal(ViaModernTerrainPhysics.slimeStepFactor(velocity, true), 1.0D, "Shift suppresses slime horizontal slowdown");
            if (Math.abs(velocity) >= 0.1D) {
                equal(ViaModernTerrainPhysics.slimeStepFactor(velocity, false), 1.0D, "Bouncing slime keeps horizontal velocity");
            } else {
                require(ViaModernTerrainPhysics.slimeStepFactor(velocity, false) >= 0.4D
                        && ViaModernTerrainPhysics.slimeStepFactor(velocity, false) <= Math.nextUp(0.42D),
                        "Near-rest slime slowdown stays in official stepOn interval");
            }
        }
    }

    /** Executes the native ground/air selection and actual native moveFlying with the compiled redirect. */
    private static void actualNativeAirSprintTransitions(Class<?> oracle) throws Exception {
        Method officialAir = oracle.getMethod("airSpeed");
        Method nativeStep = oracle.getMethod("nativeAcceleration", float.class, float.class);
        for (boolean modern : new boolean[] {false, true}) for (boolean previousSprint : new boolean[] {false, true}) {
            for (boolean currentSprint : new boolean[] {false, true}) {
                Object instance = oracle.newInstance();
                oracle.getField("ground").setBoolean(instance, false);
                oracle.getField("sprinting").setBoolean(instance, currentSprint);
                oracle.getField("boop$modernTerrainTravel").setBoolean(instance, modern);
                // This is the cache used by the *next* native travel, written after prior travel.
                float stale = previousSprint ? (float) ((double) 0.02F + (double) 0.02F * 0.3D) : 0.02F;
                oracle.getField("jumpMovementFactor").setFloat(instance, stale);
                float exact = (Float) officialAir.invoke(instance);
                equal(ViaModernTerrainPhysics.airAcceleration(currentSprint), exact,
                        "Air acceleration equals executed official non-flight Player branch");
                nativeStep.invoke(instance, 0.0F, 0.98F);
                // Native moveFlying uses float intermediates; invoke the same actual method as control.
                Object control = oracle.newInstance();
                oracle.getMethod("moveFlying", float.class, float.class, float.class)
                        .invoke(control, 0.0F, 0.98F, modern ? exact : stale);
                equal(oracle.getField("motionZ").getDouble(instance), oracle.getField("motionZ").getDouble(control),
                        "Production redirect selects current sprint on airborne transition "
                                + previousSprint + " -> " + currentSprint + " modern=" + modern);
                equal(oracle.getField("jumpMovementFactor").getFloat(instance), stale,
                        "Production does not rewrite the native per-player cache");
                if (previousSprint != currentSprint) {
                    Object staleControl = oracle.newInstance();
                    oracle.getMethod("moveFlying", float.class, float.class, float.class)
                            .invoke(staleControl, 0.0F, 0.98F, stale);
                    double expectedMotion = oracle.getField("motionZ").getDouble(instance);
                    double oldMotion = oracle.getField("motionZ").getDouble(staleControl);
                    if (modern) require(Math.abs(Math.abs(expectedMotion - oldMotion) - .00588D) < 1.0E-8D,
                            "One native stale-cache tick explains the observed .005880 movement residual");
                }
            }
        }
        for (boolean modern : new boolean[] {false, true}) {
            Object instance = oracle.newInstance();
            oracle.getField("ground").setBoolean(instance, true);
            oracle.getField("speed").setFloat(instance, .1F);
            oracle.getField("boop$terrainFriction").setFloat(instance, .8F);
            oracle.getField("boop$modernTerrainTravel").setBoolean(instance, modern);
            nativeStep.invoke(instance, 0.0F, .98F);
            Object control = oracle.newInstance();
            oracle.getMethod("moveFlying", float.class, float.class, float.class).invoke(control, 0.0F, .98F,
                    modern ? ViaModernTerrainPhysics.groundAcceleration(.1F, .8F) : .1F);
            equal(oracle.getField("motionZ").getDouble(instance), oracle.getField("motionZ").getDouble(control),
                    "Actual native ground branch preserves selected modern slime acceleration and inactive fallback");
        }
    }

    private static void officialPositionCommitBoundaries(Class<?> oracle) throws Exception {
        Method commit = oracle.getMethod("positionCommit", double.class, double.class);
        for (double requested : new double[] {0, 1.0E-8D, .0001D, .0003D, .0004D, .08D, .42D}) {
            for (double resolved : new double[] {0, 1.0E-8D, .0001D, .0003D, .0004D, requested}) {
                boolean exact = (Boolean) commit.invoke(null, requested * requested, resolved * resolved);
                require(ViaModernCollisionPhysics.appliesMovement(0, -requested, 0, new double[] {0, -resolved, 0}) == exact,
                        "Position commit equals executed official Entity.move guard requested=" + requested + " resolved=" + resolved);
            }
        }
        for (double length : new double[] {Math.nextDown(1.0E-7D), 1.0E-7D, Math.nextUp(1.0E-7D)}) {
            require((Boolean) commit.invoke(null, 1.0D, length) == (length > 1.0E-7D),
                    "Official resolved length boundary is strict");
            require((Boolean) commit.invoke(null, length, 0) == (length < 1.0E-7D),
                    "Official clipped length boundary is strict");
        }
    }

    private static void terrainHeightAndSpeedFactors() {
        for (int y : new int[]{-64, -1, 0, 64, 255, 320}) {
            require(ViaModernTerrainPhysics.movementBlockY(y + 1.0D) == y, "Full block/ice samples its own Y");
            require(ViaModernTerrainPhysics.movementBlockY(y + 0.875D) == y, "Soul sand must not sample ice underneath it");
            require(ViaModernTerrainPhysics.movementBlockY(y + 0.5D) == y - 1, "Lower slab retains exact .500001f sampling behavior");
            require(ViaModernTerrainPhysics.movementBlockY(y + 1.5D) == y, "Upper slab/stair midpoint samples below center height");
            require(ViaModernTerrainPhysics.onBlockY(y + 0.875D, 0.2F) == y, "Soul-sand landing/stepOn lookup");
        }
        require(ViaModernTerrainPhysics.movementBlockY(64.875D) != (int) Math.floor(64.875D) - 1,
                "The native floor(minY)-1 lookup is proven wrong on soul sand");
        for (boolean water : new boolean[]{false, true}) for (boolean inside : new boolean[]{false, true}) for (boolean below : new boolean[]{false, true}) {
            float expected = water ? 1.0F : inside || below ? 0.4F : 1.0F;
            equal(ViaModernTerrainPhysics.soulSandSpeedFactor(water, inside, below), expected,
                    "Soul-sand selection uses current water before supporting block");
        }
        require((double) ViaModernTerrainPhysics.soulSandSpeedFactor(false, true, false) != 0.4D,
                "Modern soul-sand coefficient is the exact float widened to double");
        double currentMotion = 0.2D;
        double modernOnce = currentMotion * (double) ViaModernTerrainPhysics.soulSandSpeedFactor(false, true, true);
        require(modernOnce > currentMotion * 0.4D * 0.4D,
                "Overlapping two soul-sand blocks must not apply the native inside multiplier twice");
    }

    private static void supportDistanceAndTieBreak() {
        for (int n = -4; n <= 4; n++) {
            double x = n + 0.8D;
            double near = ViaModernTerrainPhysics.supportDistance(n, 0, 0, x, 1, 0.5);
            double far = ViaModernTerrainPhysics.supportDistance(n + 1, 0, 0, x, 1, 0.5);
            require(near < far, "Support selection uses nearest block center at boundary n=" + n);
            equal(ViaModernTerrainPhysics.supportDistance(n, 0, 0, n + 1, 1, 0.5),
                    ViaModernTerrainPhysics.supportDistance(n + 1, 0, 0, n + 1, 1, 0.5), "Exact support tie");
        }
        require(new BlockPos(0, 0, 0).compareTo(new BlockPos(1, 0, 0)) < 0,
                "Official tie rule picks the greater Vec3i, including X");
        require(new BlockPos(0, 0, 1).compareTo(new BlockPos(1, 0, 0)) > 0,
                "Official tie uses Z before X");
        require(new BlockPos(0, 1, 0).compareTo(new BlockPos(0, 0, 1)) > 0,
                "Official tie uses Y before Z");
    }

    /** Executes the production world-lookup utility against deterministic real Block collision calls. */
    private static void actualSupportWorldQueries() throws Exception {
        Field unsafeField = Unsafe.class.getDeclaredField("theUnsafe");
        unsafeField.setAccessible(true);
        Unsafe unsafe = (Unsafe) unsafeField.get(null);
        final String fixtureName = "xyz/daikirai/via/modern/TerrainFixtureWorld";
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS | ClassWriter.COMPUTE_FRAMES);
        writer.visit(V1_8, ACC_PUBLIC, fixtureName, null, "net/minecraft/world/World", null);
        MethodVisitor get = writer.visitMethod(ACC_PUBLIC, "getBlockState", "(Lnet/minecraft/util/BlockPos;)Lnet/minecraft/block/state/IBlockState;", null, null);
        get.visitCode(); get.visitVarInsn(ALOAD, 1);
        get.visitMethodInsn(INVOKESTATIC, "xyz/daikirai/via/modern/ViaTerrainPhysicsCheck", "fixtureState", "(Lnet/minecraft/util/BlockPos;)Lnet/minecraft/block/state/IBlockState;", false);
        get.visitInsn(ARETURN); get.visitMaxs(0, 0); get.visitEnd();
        MethodVisitor loaded = writer.visitMethod(ACC_PUBLIC, "isBlockLoaded", "(Lnet/minecraft/util/BlockPos;)Z", null, null);
        loaded.visitCode(); loaded.visitInsn(ICONST_1); loaded.visitInsn(IRETURN); loaded.visitMaxs(0, 0); loaded.visitEnd();
        writer.visitEnd();
        final byte[] fixtureBytes = writer.toByteArray();
        Class<?> fixtureClass = new ClassLoader(ViaTerrainPhysicsCheck.class.getClassLoader()) {
            Class<?> define() { return defineClass(fixtureName.replace('/', '.'), fixtureBytes, 0, fixtureBytes.length); }
        }.define();
        World world = (World) unsafe.allocateInstance(fixtureClass);
        SupportEntity entity = (SupportEntity) unsafe.allocateInstance(SupportEntity.class);
        entity.support = new ViaTerrainSupportAccess.State();
        entity.worldObj = world;
        FixtureBlock air = (FixtureBlock) unsafe.allocateInstance(FixtureBlock.class);
        air.height = 0;
        emptyState = state(air);
        FixtureBlock ice = (FixtureBlock) unsafe.allocateInstance(FixtureBlock.class);
        ice.height = 1;
        ice.slipperiness = 0.98F;
        FixtureBlock stone = (FixtureBlock) unsafe.allocateInstance(FixtureBlock.class);
        stone.height = 1;
        stone.slipperiness = 0.6F;
        FixtureBlock soulShape = (FixtureBlock) unsafe.allocateInstance(FixtureBlock.class);
        soulShape.height = 0.875D;
        soulShape.slipperiness = 0.6F;
        fixtureBlocks.clear();
        fixtureBlocks.put(new BlockPos(0, 0, 0), state(ice));
        fixtureBlocks.put(new BlockPos(1, 0, 0), state(stone));
        place(entity, 0.9D, 1, 0.5D, true);
        ViaTerrainSupport.update(entity, 0, 0);
        require(ViaTerrainSupport.onPos(entity, 0.2F).equals(new BlockPos(0, 0, 0)), "Actual world query selects the nearest intersecting ice support");
        equal(ViaTerrainSupport.friction(entity), 0.98F, "Actual world query provides ice friction");
        place(entity, 1.0D, 1, 0.5D, true);
        ViaTerrainSupport.update(entity, 0.1D, 0);
        require(ViaTerrainSupport.onPos(entity, 0.2F).equals(new BlockPos(1, 0, 0)), "Exact tie chooses greater BlockPos");
        equal(ViaTerrainSupport.friction(entity), 0.6F, "Tie-selected ordinary block changes friction");
        // The player's center has crossed an edge but the bounding box is still supported by ice.
        fixtureBlocks.remove(new BlockPos(1, 0, 0));
        place(entity, 1.2D, 1, 0.5D, true);
        ViaTerrainSupport.update(entity, 0.2D, 0);
        equal(ViaTerrainSupport.friction(entity), 0.98F, "Support beyond center prevents wrong air/stone friction at ice edge");
        place(entity, 1.4D, 1, 0.5D, true);
        ViaTerrainSupport.update(entity, 0.2D, 0);
        require(entity.support.hasSupport, "First empty current slice uses backward resolved-movement support fallback");
        equal(ViaTerrainSupport.friction(entity), 0.98F, "Backward fallback preserves expected ice surface");
        place(entity, 1.8D, 1, 0.5D, true);
        ViaTerrainSupport.update(entity, 0.4D, 0);
        require(!entity.support.hasSupport && entity.support.onGroundNoBlocks,
                "No current or previous support sets onGroundNoBlocks");
        fixtureBlocks.put(new BlockPos(-21, -1, -1), state(soulShape));
        place(entity, -20.5D, -0.125D, -0.5D, true);
        // A teleport must invalidate the prior edge cache even before the next move callback.
        equal(ViaTerrainSupport.friction(entity), 0.6F, "Teleport/negative-Y lookup finds soul-shaped block, not the air below");
        require(ViaTerrainSupport.onPos(entity, 0.2F).equals(new BlockPos(-21, -1, -1)), "Actual support lookup works at negative coordinates");
        place(entity, -20.5D, 0.2D, -0.5D, false);
        ViaTerrainSupport.update(entity, 0, 0);
        require(!entity.support.hasSupport && !entity.support.onGroundNoBlocks, "Airborne movement clears prior block support");
        fixtureBlocks.clear();
        supportFixtureWorld = world;
        supportFixtureEntity = entity;
    }

    /** Runs the compiled production redirect body, with only its enclosing Mixin class remapped. */
    private static void actualProductionLandingHandler() throws Exception {
        Field registered = Bootstrap.class.getDeclaredField("alreadyRegistered");
        registered.setAccessible(true);
        registered.setBoolean(null, true);
        Block.registerBlocks();
        final String handlerName = "xyz/daikirai/via/modern/TerrainLandingHandlerFixture";
        final String mixinName = "xyz/daikirai/mixin/via/entity/MixinEntityTerrainVia";
        MethodNode handler = method(resource(mixinName), "boop$modernLanding",
                "(Lnet/minecraft/block/Block;Lnet/minecraft/world/World;Lnet/minecraft/entity/Entity;)V");
        handler.access = ACC_PUBLIC;
        handler.name = "land";
        handler.visibleAnnotations = null;
        handler.invisibleAnnotations = null;
        for (AbstractInsnNode insn : handler.instructions.toArray()) {
            if (insn instanceof FieldInsnNode && mixinName.equals(((FieldInsnNode) insn).owner)) ((FieldInsnNode) insn).owner = handlerName;
        }
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS | ClassWriter.COMPUTE_FRAMES);
        writer.visit(V1_8, ACC_PUBLIC, handlerName, null, "java/lang/Object", null);
        writer.visitField(ACC_PUBLIC, "boop$modernTerrainMove", "Z", null, null).visitEnd();
        writer.visitField(ACC_PUBLIC, "boop$preCollisionVelocityY", "D", null, null).visitEnd();
        writer.visitField(ACC_PUBLIC, "boop$resolvedTerrainY", "D", null, null).visitEnd();
        MethodVisitor constructor = writer.visitMethod(ACC_PUBLIC, "<init>", "()V", null, null);
        constructor.visitCode(); constructor.visitVarInsn(ALOAD, 0);
        constructor.visitMethodInsn(INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false);
        constructor.visitInsn(RETURN); constructor.visitMaxs(0, 0); constructor.visitEnd();
        handler.accept(writer); writer.visitEnd();
        final byte[] handlerBytes = writer.toByteArray();
        Class<?> fixture = new ClassLoader(ViaTerrainPhysicsCheck.class.getClassLoader()) {
            Class<?> define() { return defineClass(handlerName.replace('/', '.'), handlerBytes, 0, handlerBytes.length); }
        }.define();
        Object instance = fixture.newInstance();
        Method land = fixture.getMethod("land", Block.class, World.class, Entity.class);
        SupportEntity entity = supportFixtureEntity;
        fixtureBlocks.clear();
        fixtureBlocks.put(new BlockPos(0, 0, 0), Blocks.slime_block.getDefaultState());
        place(entity, 0.5D, 1, 0.5D, false);
        entity.motionY = 0.2D;
        entity.fixtureSneak = false;
        fixture.getField("boop$modernTerrainMove").setBoolean(instance, false);
        land.invoke(instance, Blocks.slime_block, supportFixtureWorld, entity);
        equal(entity.motionY, 0.2D, "Inactive production handler preserves native upward-slime response");
        fixture.getField("boop$modernTerrainMove").setBoolean(instance, true);
        fixture.getField("boop$preCollisionVelocityY").setDouble(instance, 0.2D);
        fixture.getField("boop$resolvedTerrainY").setDouble(instance, 0.1D);
        land.invoke(instance, Blocks.slime_block, supportFixtureWorld, entity);
        equal(entity.motionY, 0.0D, "Actual production handler clears upward Y after ceiling hit while over slime");
        place(entity, 0.5D, 1, 0.5D, true);
        ViaTerrainSupport.update(entity, 0, 0);
        entity.motionY = -0.4D;
        entity.fixtureSneak = true;
        fixture.getField("boop$preCollisionVelocityY").setDouble(instance, -0.4D);
        fixture.getField("boop$resolvedTerrainY").setDouble(instance, -0.2D);
        land.invoke(instance, Blocks.slime_block, supportFixtureWorld, entity);
        equal(entity.motionY, 0.0D, "Actual production handler suppresses slime bounce on Shift landing");
        entity.motionY = -0.4D;
        entity.fixtureSneak = false;
        land.invoke(instance, Blocks.slime_block, supportFixtureWorld, entity);
        equal(entity.motionY, ViaModernTerrainPhysics.slimeBounce(-0.4D, -0.2D), "Actual production handler applies adjusted modern slime bounce");
        entity.motionY = -0.0784000015258789D;
        fixture.getField("boop$preCollisionVelocityY").setDouble(instance, entity.motionY);
        fixture.getField("boop$resolvedTerrainY").setDouble(instance, 0);
        land.invoke(instance, Blocks.slime_block, supportFixtureWorld, entity);
        equal(entity.motionY, 0.0D, "Actual production handler does not bounce resting slime contact");
        fixture.getField("boop$modernTerrainMove").setBoolean(instance, false);
        entity.motionY = -0.4D;
        land.invoke(instance, Blocks.slime_block, supportFixtureWorld, entity);
        equal(entity.motionY, 0.4D, "Inactive production handler preserves native downward bounce bitwise");
        fixtureBlocks.clear();
    }

    private static World supportFixtureWorld;
    private static SupportEntity supportFixtureEntity;

    private static final Map<BlockPos, IBlockState> fixtureBlocks = new HashMap<BlockPos, IBlockState>();
    private static IBlockState emptyState;

    public static IBlockState fixtureState(BlockPos pos) {
        IBlockState result = fixtureBlocks.get(pos);
        return result == null ? emptyState : result;
    }

    private static IBlockState state(final Block block) {
        return (IBlockState) Proxy.newProxyInstance(ViaTerrainPhysicsCheck.class.getClassLoader(), new Class<?>[]{IBlockState.class},
                (proxy, method, args) -> {
                    if ("getBlock".equals(method.getName())) return block;
                    throw new AssertionError("Unexpected state method " + method.getName());
                });
    }

    private static void place(SupportEntity entity, double x, double y, double z, boolean ground) {
        entity.posX = x; entity.posY = y; entity.posZ = z; entity.onGround = ground;
        entity.setEntityBoundingBox(new AxisAlignedBB(x - 0.3D, y, z - 0.3D, x + 0.3D, y + 1.8D, z + 0.3D));
    }

    public static final class FixtureBlock extends Block {
        double height;
        private FixtureBlock() { super(Material.rock); }
        @Override public void addCollisionBoxesToList(World world, BlockPos pos, IBlockState state,
                                                     AxisAlignedBB mask, List<AxisAlignedBB> list, Entity entity) {
            if (height == 0) return;
            AxisAlignedBB box = new AxisAlignedBB(pos.getX(), pos.getY(), pos.getZ(), pos.getX() + 1, pos.getY() + height, pos.getZ() + 1);
            if (box.intersectsWith(mask)) list.add(box);
        }
    }

    public static final class SupportEntity extends Entity implements ViaTerrainSupportAccess {
        ViaTerrainSupportAccess.State support;
        boolean fixtureSneak;
        private SupportEntity() { super(null); }
        @Override public ViaTerrainSupportAccess.State boop$terrainSupportState() { return support; }
        @Override public boolean isSneaking() { return fixtureSneak; }
        @Override protected void entityInit() { }
        @Override protected void readEntityFromNBT(NBTTagCompound tag) { }
        @Override protected void writeEntityToNBT(NBTTagCompound tag) { }
    }

    private static void nativeAndProductionTargets() throws Exception {
        ClassNode nativeLiving = resource("net/minecraft/entity/EntityLivingBase");
        MethodNode travel = method(nativeLiving, "moveEntityWithHeading", "(FF)V");
        int friction = 0, flying = 0;
        for (AbstractInsnNode insn : travel.instructions.toArray()) {
            if (insn instanceof FieldInsnNode && "slipperiness".equals(((FieldInsnNode) insn).name)) friction++;
            if (insn instanceof MethodInsnNode && "moveFlying".equals(((MethodInsnNode) insn).name)) flying++;
        }
        require(friction == 2, "Native travel has exactly the two captured slipperiness reads");
        require(flying == 3, "Ground redirect ordinal zero leaves lava/water calls untouched");
        MethodNode playerUpdate = method(resource("net/minecraft/entity/player/EntityPlayer"), "onLivingUpdate", "()V");
        int travelIndex = -1, cacheIndex = -1, position = 0;
        for (AbstractInsnNode insn : playerUpdate.instructions.toArray()) {
            if (insn instanceof MethodInsnNode && insn.getOpcode() == INVOKESPECIAL
                    && "net/minecraft/entity/EntityLivingBase".equals(((MethodInsnNode) insn).owner)
                    && "onLivingUpdate".equals(((MethodInsnNode) insn).name)) travelIndex = position;
            if (insn instanceof FieldInsnNode && insn.getOpcode() == PUTFIELD
                    && "jumpMovementFactor".equals(((FieldInsnNode) insn).name) && cacheIndex == -1) cacheIndex = position;
            position++;
        }
        require(travelIndex >= 0 && cacheIndex > travelIndex,
                "Actual native Player refreshes airborne acceleration cache only after travel");
        ClassNode livingMixin = resource("xyz/daikirai/mixin/via/entity/MixinEntityLivingTerrainVia");
        MethodNode redirect = method(livingMixin, "boop$useCapturedTerrain", "(Lnet/minecraft/block/Block;)F");
        require(annotationValues(redirect).contains("require, 2"), "Both native friction reads are required");
        require(annotationValues(method(livingMixin, "boop$modernGroundAcceleration", "(Lnet/minecraft/entity/EntityLivingBase;FFF)V"))
                .contains("ordinal, 0"), "Only dry-travel acceleration is redirected");
        ClassNode terrainMixin = resource("xyz/daikirai/mixin/via/entity/MixinEntityTerrainVia");
        MethodNode tracking = method(terrainMixin, "boop$trackSupportingBlock", "(DDDLorg/spongepowered/asm/mixin/injection/callback/CallbackInfo;)V");
        require(annotationValues(tracking).contains("opcode, 181"), "Support follows native onGround PUTFIELD");
        MethodNode nativeMove = method(resource("net/minecraft/entity/Entity"), "moveEntity", "(DDD)V");
        int onGroundWrites = 0, landedCalls = 0;
        for (AbstractInsnNode insn : nativeMove.instructions.toArray()) {
            if (insn instanceof FieldInsnNode && insn.getOpcode() == PUTFIELD && "onGround".equals(((FieldInsnNode) insn).name)) onGroundWrites++;
            if (insn instanceof MethodInsnNode && "onLanded".equals(((MethodInsnNode) insn).name)) landedCalls++;
        }
        require(onGroundWrites == 1 && landedCalls == 1, "Native support/landing targets each match once");
        for (String name : new String[]{"MixinEntityLivingTerrainVia", "MixinEntityTerrainVia"}) {
            require(calls(resource("xyz/daikirai/mixin/via/entity/" + name), "nativeModernTerrainPhysics"),
                    "Terrain Mixin uses the exact-version/session/local-player gate " + name);
        }
        for (String name : new String[]{"MixinBlockSoulSandVia", "MixinBlockSlimeVia"}) {
            require(calls(resource("xyz/daikirai/mixin/via/block/" + name), "nativeModernTerrainPhysics"),
                    "Block Mixin gates its cancellation " + name);
        }
    }

    private static Class<?> officialOracle(String jarPath) throws Exception {
        ClassNode living = official(jarPath, "net/minecraft/world/entity/LivingEntity");
        MethodNode friction = method(living, "getFrictionInfluencedSpeed", "(F)F");
        friction.name = "frictionSpeed";
        friction.access = ACC_PUBLIC;
        boolean exactConstant = false;
        for (AbstractInsnNode insn : friction.instructions.toArray()) {
            if (insn instanceof LdcInsnNode && Float.valueOf(0.21600002F).equals(((LdcInsnNode) insn).cst)) exactConstant = true;
            if (insn instanceof MethodInsnNode) {
                MethodInsnNode call = (MethodInsnNode) insn;
                require("onGround".equals(call.name) || "getSpeed".equals(call.name) || "getFlyingSpeed".equals(call.name),
                        "Official friction oracle has no unexpected dependencies");
                call.owner = ORACLE;
            }
        }
        require(exactConstant, "Official 26.3 acceleration coefficient is .21600002F");
        ClassNode player = official(jarPath, "net/minecraft/world/entity/player/Player");
        MethodNode flying = method(player, "getFlyingSpeed", "()F");
        MethodInsnNode sprintCall = null;
        for (AbstractInsnNode insn : flying.instructions.toArray()) {
            if (insn instanceof MethodInsnNode && "isSprinting".equals(((MethodInsnNode) insn).name)) sprintCall = (MethodInsnNode) insn;
        }
        require(sprintCall != null, "Official Player airborne branch reads current sprint state");
        MethodNode air = new MethodNode(ACC_PUBLIC, "airSpeed", "()F", null, null);
        cloneInstructions(air.instructions, sprintCall.getPrevious(), null);
        for (AbstractInsnNode insn : air.instructions.toArray()) if (insn instanceof MethodInsnNode) {
            MethodInsnNode call = (MethodInsnNode) insn;
            require("isSprinting".equals(call.name), "Selected official non-flight branch has no other dependencies");
            call.owner = ORACLE;
        }
        ClassNode entity = official(jarPath, "net/minecraft/world/entity/Entity");
        MethodNode positionCommit = officialPositionCommitMethod(entity);
        MethodNode restitution = method(entity, "restituteMovementAfterCollisions",
                "(Lnet/minecraft/world/level/block/state/BlockState;ZZLnet/minecraft/world/phys/Vec3;)V");
        MethodNode bounce = new MethodNode(ACC_PUBLIC | ACC_STATIC, "slimeLanding", "(DD)D", null, null);
        AbstractInsnNode[] source = restitution.instructions.toArray();
        int start = -1, end = -1;
        for (int i = 0; i + 1 < source.length; i++) {
            if (source[i] instanceof VarInsnNode && source[i].getOpcode() == ALOAD && ((VarInsnNode) source[i]).var == 4
                    && source[i + 1] instanceof FieldInsnNode && "y".equals(((FieldInsnNode) source[i + 1]).name)) start = i;
            if (start >= 0 && source[i] instanceof VarInsnNode && source[i].getOpcode() == DSTORE && ((VarInsnNode) source[i]).var == 12) {
                end = i;
                break;
            }
        }
        require(start >= 0 && end > start, "Find official resolvedY/velocityY restitution expression");
        for (int i = start; i <= end; i++) {
            AbstractInsnNode insn = source[i];
            if (insn.getOpcode() < 0) continue;
            if (insn instanceof VarInsnNode && insn.getOpcode() == ALOAD) {
                int slot = ((VarInsnNode) insn).var;
                if (slot == 4 || slot == 7) {
                    require(source[i + 1] instanceof FieldInsnNode && "y".equals(((FieldInsnNode) source[i + 1]).name), "Oracle reads Y only");
                    bounce.instructions.add(new VarInsnNode(DLOAD, slot == 4 ? 2 : 0));
                    i++;
                    continue;
                }
                require(slot == 0 && source[i + 1] instanceof MethodInsnNode, "Only official gravity/drag dependencies remain");
                MethodInsnNode call = (MethodInsnNode) source[++i];
                if ("getEffectiveGravity".equals(call.name)) bounce.instructions.add(new LdcInsnNode(0.08D));
                else {
                    require("getAirDrag".equals(call.name), "Official air-drag method");
                    bounce.instructions.add(new LdcInsnNode(0.98F));
                }
            } else if (insn instanceof MethodInsnNode) {
                MethodInsnNode call = (MethodInsnNode) insn;
                require("lerp".equals(call.name) && "(DDD)D".equals(call.desc), "Official restitution only calls double lerp");
                bounce.instructions.add(new MethodInsnNode(INVOKESTATIC, ORACLE, "lerp", "(DDD)D", false));
            } else bounce.instructions.add(insn.clone(new HashMap<LabelNode, LabelNode>()));
        }
        bounce.instructions.add(new VarInsnNode(DLOAD, 10));
        bounce.instructions.add(new VarInsnNode(DLOAD, 0));
        bounce.instructions.add(new InsnNode(DSUB));
        bounce.instructions.add(new VarInsnNode(DLOAD, 12));
        bounce.instructions.add(new InsnNode(DMUL));
        bounce.instructions.add(new InsnNode(DRETURN));
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS | ClassWriter.COMPUTE_FRAMES);
        writer.visit(V1_8, ACC_PUBLIC, ORACLE, null, "java/lang/Object", null);
        writer.visitField(ACC_PUBLIC, "ground", "Z", null, null).visitEnd();
        writer.visitField(ACC_PUBLIC, "speed", "F", null, null).visitEnd();
        writer.visitField(ACC_PUBLIC, "sprinting", "Z", null, null).visitEnd();
        writer.visitField(ACC_PUBLIC, "onGround", "Z", null, null).visitEnd();
        writer.visitField(ACC_PUBLIC, "jumpMovementFactor", "F", null, null).visitEnd();
        writer.visitField(ACC_PUBLIC, "rotationYaw", "F", null, null).visitEnd();
        writer.visitField(ACC_PUBLIC, "motionX", "D", null, null).visitEnd();
        writer.visitField(ACC_PUBLIC, "motionZ", "D", null, null).visitEnd();
        writer.visitField(ACC_PUBLIC, "boop$modernTerrainTravel", "Z", null, null).visitEnd();
        writer.visitField(ACC_PUBLIC, "boop$terrainFriction", "F", null, null).visitEnd();
        MethodVisitor ctor = writer.visitMethod(ACC_PUBLIC, "<init>", "()V", null, null);
        ctor.visitCode(); ctor.visitVarInsn(ALOAD, 0); ctor.visitMethodInsn(INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false);
        ctor.visitInsn(RETURN); ctor.visitMaxs(0, 0); ctor.visitEnd();
        getter(writer, "onGround", "ground", "Z", IRETURN);
        getter(writer, "getSpeed", "speed", "F", FRETURN);
        getter(writer, "getFlyingSpeed", "speed", "F", FRETURN);
        getter(writer, "getAIMoveSpeed", "speed", "F", FRETURN);
        getter(writer, "isSprinting", "sprinting", "Z", IRETURN);
        friction.accept(writer);
        air.accept(writer);
        positionCommit.accept(writer);
        addNativeAccelerationFixture(writer);
        bounce.accept(writer);
        MethodVisitor lerp = writer.visitMethod(ACC_PUBLIC | ACC_STATIC, "lerp", "(DDD)D", null, null);
        lerp.visitCode(); lerp.visitVarInsn(DLOAD, 2); lerp.visitVarInsn(DLOAD, 0); lerp.visitVarInsn(DLOAD, 4);
        lerp.visitVarInsn(DLOAD, 2); lerp.visitInsn(DSUB); lerp.visitInsn(DMUL); lerp.visitInsn(DADD);
        lerp.visitInsn(DRETURN); lerp.visitMaxs(0, 0); lerp.visitEnd();
        writer.visitEnd();
        final byte[] bytes = writer.toByteArray();
        return new ClassLoader(ViaTerrainPhysicsCheck.class.getClassLoader()) {
            Class<?> define() { return defineClass(ORACLE.replace('/', '.'), bytes, 0, bytes.length); }
        }.define();
    }

    /** Retains the exact official move guard; only the two Vec3.lengthSqr calls become method inputs. */
    private static MethodNode officialPositionCommitMethod(ClassNode entity) {
        MethodNode move = method(entity, "move", "(Lnet/minecraft/world/entity/MoverType;Lnet/minecraft/world/phys/Vec3;)V");
        AbstractInsnNode start = null;
        for (AbstractInsnNode insn : move.instructions.toArray()) if (insn instanceof MethodInsnNode
                && "collide".equals(((MethodInsnNode) insn).name)) {
            AbstractInsnNode stored = insn.getNext();
            while (stored.getOpcode() < 0) stored = stored.getNext();
            require(stored.getOpcode() == ASTORE && ((VarInsnNode) stored).var == 4,
                    "Official collide result occupies the expected move local");
            start = stored.getNext(); break;
        }
        require(start != null, "Official position guard follows the actual collision result");
        MethodNode result = new MethodNode(ACC_PUBLIC | ACC_STATIC, "positionCommit", "(DD)Z", null, null);
        LabelNode yes = new LabelNode(), no = new LabelNode();
        int branches = 0, vectorLengths = 0;
        for (AbstractInsnNode insn = start; insn != null; insn = insn.getNext()) {
            if (insn.getOpcode() < 0) continue;
            if (insn instanceof VarInsnNode && insn.getOpcode() == ALOAD) {
                int slot = ((VarInsnNode) insn).var;
                require(slot == 2 || slot == 4, "Official position guard loads only requested/resolved vectors");
                result.instructions.add(new VarInsnNode(DLOAD, slot == 2 ? 0 : 2));
            } else if (insn instanceof MethodInsnNode) {
                require("lengthSqr".equals(((MethodInsnNode) insn).name), "Official position guard only calls vector length");
                vectorLengths++;
            } else if (insn instanceof JumpInsnNode) {
                require(insn.getOpcode() == (branches == 0 ? IFGT : IFGE), "Official position guard retains strict comparison order");
                result.instructions.add(new JumpInsnNode(insn.getOpcode(), branches++ == 0 ? yes : no));
                if (branches == 2) break;
            } else result.instructions.add(insn.clone(new HashMap<LabelNode, LabelNode>()));
        }
        require(branches == 2 && vectorLengths == 2, "Full official position commit branch is extracted");
        result.instructions.add(yes); result.instructions.add(new InsnNode(ICONST_1)); result.instructions.add(new InsnNode(IRETURN));
        result.instructions.add(no); result.instructions.add(new InsnNode(ICONST_0)); result.instructions.add(new InsnNode(IRETURN));
        return result;
    }

    private static void addNativeAccelerationFixture(ClassWriter writer) throws Exception {
        final String livingName = "net/minecraft/entity/EntityLivingBase";
        final String entityName = "net/minecraft/entity/Entity";
        final String mixinName = "xyz/daikirai/mixin/via/entity/MixinEntityLivingTerrainVia";
        MethodNode redirect = method(resource(mixinName), "boop$modernGroundAcceleration", "(L" + livingName + ";FFF)V");
        redirect.name = "applyAcceleration"; redirect.access = ACC_PUBLIC;
        redirect.desc = "(L" + ORACLE + ";FFF)V";
        redirect.visibleAnnotations = null; redirect.invisibleAnnotations = null;
        remapAirFixture(redirect, livingName, entityName, mixinName);
        redirect.accept(writer);
        MethodNode nativeFlying = method(resource(entityName), "moveFlying", "(FFF)V");
        remapAirFixture(nativeFlying, livingName, entityName, mixinName);
        nativeFlying.accept(writer);
        MethodNode travel = method(resource(livingName), "moveEntityWithHeading", "(FF)V");
        MethodInsnNode nativeCall = null;
        for (AbstractInsnNode insn : travel.instructions.toArray()) if (insn instanceof MethodInsnNode
                && "moveFlying".equals(((MethodInsnNode) insn).name)) { nativeCall = (MethodInsnNode) insn; break; }
        require(nativeCall != null, "Native dry-travel moveFlying call exists");
        AbstractInsnNode start = nativeCall;
        while (start != null) {
            if (start instanceof FieldInsnNode && "onGround".equals(((FieldInsnNode) start).name)) break;
            start = start.getPrevious();
        }
        require(start != null, "Native airborne/ground acceleration branch is retained");
        start = start.getPrevious();
        MethodNode selected = new MethodNode(ACC_PUBLIC, "nativeAcceleration", "(FF)V", null, null);
        selected.instructions.add(new InsnNode(FCONST_1)); selected.instructions.add(new VarInsnNode(FSTORE, 4));
        cloneInstructions(selected.instructions, start, nativeCall.getNext());
        selected.instructions.add(new InsnNode(RETURN));
        remapAirFixture(selected, livingName, entityName, mixinName);
        for (AbstractInsnNode insn : selected.instructions.toArray()) if (insn instanceof FieldInsnNode
                && "onGround".equals(((FieldInsnNode) insn).name)) ((FieldInsnNode) insn).name = "ground";
        MethodInsnNode call = null;
        for (AbstractInsnNode insn : selected.instructions.toArray()) if (insn instanceof MethodInsnNode
                && "moveFlying".equals(((MethodInsnNode) insn).name)) call = (MethodInsnNode) insn;
        require(call != null, "Native selected branch invokes actual movement primitive");
        AbstractInsnNode producer = call;
        for (int i = 0; i < 4; i++) producer = producer.getPrevious();
        selected.instructions.insertBefore(producer, new VarInsnNode(ALOAD, 0));
        call.name = "applyAcceleration"; call.desc = "(L" + ORACLE + ";FFF)V";
        selected.accept(writer);
    }

    private static void remapAirFixture(MethodNode method, String living, String entity, String mixin) {
        for (AbstractInsnNode insn : method.instructions.toArray()) {
            if (insn instanceof FrameNode) method.instructions.remove(insn);
            if (insn instanceof FieldInsnNode) {
                FieldInsnNode field = (FieldInsnNode) insn;
                if (field.owner.equals(living) || field.owner.equals(entity) || field.owner.equals(mixin)) field.owner = ORACLE;
                if (field.name.equals("onGround")) field.name = "ground";
            }
            if (insn instanceof MethodInsnNode) {
                MethodInsnNode call = (MethodInsnNode) insn;
                if (call.owner.equals(living) || call.owner.equals(entity) || call.owner.equals(mixin)) call.owner = ORACLE;
            }
        }
    }

    private static void cloneInstructions(InsnList output, AbstractInsnNode start, AbstractInsnNode end) {
        Map<LabelNode, LabelNode> labels = new HashMap<LabelNode, LabelNode>();
        for (AbstractInsnNode insn = start; insn != end; insn = insn.getNext()) if (insn instanceof LabelNode) labels.put((LabelNode) insn, new LabelNode());
        for (AbstractInsnNode insn = start; insn != end; insn = insn.getNext()) if (!(insn instanceof FrameNode) && !(insn instanceof LineNumberNode)) output.add(insn.clone(labels));
    }

    private static void getter(ClassWriter writer, String method, String field, String descriptor, int opcode) {
        MethodVisitor getter = writer.visitMethod(ACC_PUBLIC, method, "()" + descriptor, null, null);
        getter.visitCode(); getter.visitVarInsn(ALOAD, 0); getter.visitFieldInsn(GETFIELD, ORACLE, field, descriptor);
        getter.visitInsn(opcode); getter.visitMaxs(0, 0); getter.visitEnd();
    }

    private static ClassNode official(String path, String name) throws Exception {
        try (ZipFile zip = new ZipFile(path)) {
            ZipEntry entry = zip.getEntry(name + ".class");
            require(entry != null, "Official named class exists: " + name);
            byte[] bytes;
            try (InputStream input = zip.getInputStream(entry)) { bytes = bytes(input); }
            // ASM 5 understands the instructions used by these methods. Only change the parser's
            // class-version check; the actual modern classes are never defined or executed.
            bytes[6] = 0; bytes[7] = 52;
            ClassNode result = new ClassNode();
            new ClassReader(bytes).accept(result, ClassReader.SKIP_FRAMES | ClassReader.SKIP_DEBUG);
            return result;
        }
    }

    private static ClassNode resource(String name) throws Exception {
        try (InputStream input = ViaTerrainPhysicsCheck.class.getClassLoader().getResourceAsStream(name + ".class")) {
            require(input != null, "Class exists " + name);
            ClassNode node = new ClassNode(); new ClassReader(bytes(input)).accept(node, 0); return node;
        }
    }

    private static byte[] bytes(InputStream input) throws Exception {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192]; int length;
        while ((length = input.read(buffer)) != -1) output.write(buffer, 0, length);
        return output.toByteArray();
    }

    private static MethodNode method(ClassNode node, String name, String descriptor) {
        for (Object value : node.methods) {
            MethodNode method = (MethodNode) value;
            if (name.equals(method.name) && descriptor.equals(method.desc)) return method;
        }
        throw new AssertionError("Missing method " + node.name + "." + name + descriptor);
    }

    private static String annotationValues(MethodNode method) {
        StringBuilder result = new StringBuilder();
        appendAnnotations(result, method.visibleAnnotations);
        appendAnnotations(result, method.invisibleAnnotations);
        return result.toString();
    }

    private static void appendAnnotations(StringBuilder out, Object value) {
        if (value instanceof AnnotationNode) appendAnnotations(out, ((AnnotationNode) value).values);
        else if (value instanceof Iterable) {
            out.append('[');
            for (Object child : (Iterable<?>) value) { appendAnnotations(out, child); out.append(", "); }
            out.append(']');
        } else out.append(value);
    }

    private static boolean calls(ClassNode node, String name) {
        for (Object method : node.methods) for (AbstractInsnNode insn : ((MethodNode) method).instructions.toArray()) {
            if (insn instanceof MethodInsnNode && name.equals(((MethodInsnNode) insn).name)) return true;
        }
        return false;
    }

    private static void equal(float actual, float expected, String message) {
        require(Float.floatToIntBits(actual) == Float.floatToIntBits(expected), message + " expected=" + expected + " actual=" + actual);
    }

    private static void equal(double actual, double expected, String message) {
        require(Double.doubleToLongBits(actual) == Double.doubleToLongBits(expected), message + " expected=" + expected + " actual=" + actual);
    }

    private static void require(boolean condition, String message) {
        assertions++;
        if (!condition) throw new AssertionError(message);
    }
}
