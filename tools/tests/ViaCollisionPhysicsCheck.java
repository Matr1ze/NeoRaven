package xyz.daikirai.via.modern;

import net.minecraft.util.AxisAlignedBB;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.*;

import java.io.InputStream;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.security.Permission;
import java.util.*;

/** Actual native collision-loop bytecode with actual compiled production redirects, without a world/client. */
public final class ViaCollisionPhysicsCheck {
    private static final String FIXTURE = ViaCollisionPhysicsCheck.class.getName().replace('.', '/') + "$Fixture";
    private static final String MIXIN = "xyz/daikirai/mixin/via/entity/MixinEntityCollisionVia";
    private static final String WORLD = ViaCollisionPhysicsCheck.class.getName().replace('.', '/') + "$TestWorld";
    private static final String SELECTOR = ViaCollisionPhysicsCheck.class.getName().replace('.', '/') + "$Selector";
    private static int assertions;

    public static void main(String[] args) throws Exception {
        SecurityManager previous = System.getSecurityManager();
        System.setSecurityManager(new SecurityManager() {
            @Override public void checkPermission(Permission permission) { }
            @Override public void checkConnect(String host, int port) { throw new AssertionError("No sockets permitted"); }
            @Override public void checkListen(int port) { throw new AssertionError("No sockets permitted"); }
            @Override public void checkAccept(String host, int port) { throw new AssertionError("No sockets permitted"); }
        });
        try {
            numericalOracle();
            boundaryAndStepGuards();
            executeNativeLoops();
            System.out.println("PASS ViaCollisionPhysicsCheck (" + assertions + " assertions; no sockets opened)");
        } finally { System.setSecurityManager(previous); }
    }

    private static void numericalOracle() {
        Random random = new Random(0x263C0111L);
        for (int sample = 0; sample < 2500; sample++) {
            double[] box = {-.3, 1, -.3, .3, 2.8, .3};
            double x = random.nextDouble() * 2 - 1;
            double y = random.nextDouble() * .7 - .35;
            double z = random.nextDouble() * 2 - 1;
            List<double[]> obstacles = new ArrayList<double[]>();
            obstacles.add(new double[] {-4, 0, -4, 4, 1, 4});
            for (int index = 0; index < 4; index++) {
                double a = random.nextInt(5) * .5 - 1;
                double b = random.nextInt(5) * .5 - 1;
                double h = random.nextInt(5) * .5;
                obstacles.add(new double[] {a, 1, b, a + .5, 1 + h, b + .5});
            }
            equal(ViaModernCollisionPhysics.collide(box, x, y, z, obstacles), voxelOracle(box, x, y, z, obstacles), "voxel-cell oracle");
        }
        List<double[]> wall = Collections.singletonList(new double[] {.5, 0, .5, 1.5, 3, 1.5});
        double[] box = {-.3, 1, -.3, .3, 2.8, .3};
        double[] modern = ViaModernCollisionPhysics.collide(box, .3, 0, .7, wall);
        equal(modern, new double[] {.2, 0, .7}, "Z-major corner resolves Z before X");
        equal(nativeCollide(box, .3, 0, .7, wall), new double[] {.3, 0, .2}, "native corner exposes opposite slide");
        equal(ViaModernCollisionPhysics.collide(box, .7, 0, .3, wall), new double[] {.7, 0, .2}, "X-major corner resolves X first");
        equal(ViaModernCollisionPhysics.collide(box, .3, 0, .3, wall), new double[] {.3, 0, .2}, "equal X/Z remains X first");
    }

    /** Independent one-cell VoxelShape.findIndex / collideX translation from official bytecode. */
    private static double[] voxelOracle(double[] original, double x, double y, double z, List<double[]> obstacles) {
        double[] box = original.clone();
        double[] movement = {x, y, z};
        int[] order = Math.abs(x) < Math.abs(z) ? new int[] {1, 2, 0} : new int[] {1, 0, 2};
        for (int axis : order) {
            if (movement[axis] == 0) continue;
            for (double[] shape : obstacles) {
                if (Math.abs(movement[axis]) < 1.0E-7D) { movement[axis] = 0; break; }
                if (!(shape[0] < shape[3] && shape[1] < shape[4] && shape[2] < shape[5])) continue;
                boolean overlap = true;
                for (int other = 0; other < 3; other++) if (other != axis) {
                    int minimum = Math.max(0, cell(shape[other], shape[other + 3], box[other] + 1.0E-7D));
                    int maximum = Math.min(1, cell(shape[other], shape[other + 3], box[other + 3] - 1.0E-7D) + 1);
                    if (minimum >= maximum) overlap = false;
                }
                if (!overlap) continue;
                if (movement[axis] > 0) {
                    int start = cell(shape[axis], shape[axis + 3], box[axis + 3] - 1.0E-7D) + 1;
                    if (start < 1) {
                        double distance = shape[axis] - box[axis + 3];
                        if (distance >= -1.0E-7D) movement[axis] = Math.min(movement[axis], distance);
                    }
                } else {
                    int start = cell(shape[axis], shape[axis + 3], box[axis] + 1.0E-7D) - 1;
                    if (start >= 0) {
                        double distance = shape[axis + 3] - box[axis];
                        if (distance <= 1.0E-7D) movement[axis] = Math.max(movement[axis], distance);
                    }
                }
            }
            box[axis] += movement[axis];
            box[axis + 3] += movement[axis];
        }
        return movement;
    }

    private static int cell(double min, double max, double value) { return value < min ? -1 : value < max ? 0 : 1; }

    private static void boundaryAndStepGuards() {
        double[] box = {-.3, 1, -.3, .3, 2.8, .3};
        List<double[]> floor = Collections.singletonList(new double[] {-4, 0, -4, 4, 1, 4});
        double tolerance = (double) 1.0E-5F;
        require(ViaModernCollisionPhysics.horizontalEqual(0, Math.nextDown(tolerance)), "Horizontal comparison below exact float tolerance");
        require(!ViaModernCollisionPhysics.horizontalEqual(0, tolerance), "Horizontal comparison exactly at float tolerance");
        require(!ViaModernCollisionPhysics.horizontalEqual(0, Math.nextUp(tolerance)), "Horizontal comparison above exact float tolerance");
        require(ViaModernCollisionPhysics.stepQuery(box, .1, -.08, 0, new double[] {.1, 0, 0}, .6F, true) == null, "No horizontal obstacle never steps");
        require(ViaModernCollisionPhysics.stepQuery(box, .1, .1, 0, new double[] {0, .1, 0}, .6F, false) == null, "Airborne upward horizontal wall never steps");
        require(ViaModernCollisionPhysics.stepQuery(box, .1, -.08, 0, new double[] {0, 0, 0}, 0F, true) == null, "Zero step height stays native no-step");
        for (double d : new double[] {-1.0E-7D, -0.999E-7D, 0, .999E-7D, 1.0E-7D}) {
            equal(ViaModernCollisionPhysics.collide(box, d, -.08, d, floor), voxelOracle(box, d, -.08, d, floor), "epsilon boundary");
        }
        require(!ViaModernCollisionPhysics.appliesMovement(0, -.08, 0, new double[] {0, -.0001, 0}),
                "Substantial downward collision with tiny resolved gap keeps the old position");
        require(ViaModernCollisionPhysics.appliesMovement(.0001, 0, 0, new double[] {.0001, 0, 0}),
                "An unobstructed tiny request must still move");
        for (double h : new double[] {.0625, .09375, .5, .6, .625, 1}) {
            List<double[]> obstacles = Arrays.asList(floor.get(0), new double[] {.5, 1, -.5, 1.5, 1 + h, .5});
            double[] normal = ViaModernCollisionPhysics.collide(box, .7, -.08, 0, obstacles);
            double[] query = ViaModernCollisionPhysics.stepQuery(box, .7, -.08, 0, normal, .6F, true);
            require(query != null, "Horizontal obstacle produces candidate query");
            double[] resolved = ViaModernCollisionPhysics.step(box, .7, -.08, 0, normal, .6F, obstacles);
            if ((float) h <= .6F) {
                equal(resolved, new double[] {.7, (double) (float) h, 0}, "Candidate shape height, including float rounding");
            } else equal(resolved, normal, "Above-step-height obstacle is not climbed");
        }
        double[] higher = {-.3, 1.2, -.3, .3, 3, .3};
        List<double[]> slab = Arrays.asList(floor.get(0), new double[] {.5, 1, -.5, 1.5, 1.5, .5});
        double[] normal = ViaModernCollisionPhysics.collide(higher, .7, -.3, 0, slab);
        double[] query = ViaModernCollisionPhysics.stepQuery(higher, .7, -.3, 0, normal, .6F, false);
        close(query[1], 1, "Falling step query is based on the landed Y");
        equal(ViaModernCollisionPhysics.step(higher, .7, -.3, 0, normal, .6F, slab), new double[] {.7, .3, 0}, "Falling step reports net Y relative to original box");
        double[] groundedQuery = ViaModernCollisionPhysics.stepQuery(box, .7, 0, 0, new double[] {.2, 0, 0}, .6F, true);
        close(groundedQuery[1], 1 + (double) -1.0E-5F, "Grounded search includes official downward epsilon");
        double[] highSlab = new double[] {.5, 1, -.5, 1.5, 1.5, .5};
        List<double[]> lowRoof = Arrays.asList(floor.get(0), highSlab, new double[] {-1, 3.2, -1, 2, 4, 1});
        normal = ViaModernCollisionPhysics.collide(box, .7, -.08, 0, lowRoof);
        equal(ViaModernCollisionPhysics.step(box, .7, -.08, 0, normal, .6F, lowRoof), normal, "Low ceiling rejects blocked slab step");
    }

    private static void executeNativeLoops() throws Exception {
        ClassNode nativeEntity = read("net/minecraft/entity/Entity");
        MethodNode nativeMove = find(nativeEntity, "moveEntity", "(DDD)V");
        List<MethodInsnNode> queries = calls(nativeMove, "net/minecraft/world/World", "getCollidingBoundingBoxes");
        require(queries.size() == 5, "Exactly three edge queries, main query and old step query");
        require(calls(nativeMove, "net/minecraft/entity/Entity", "canTriggerWalking").size() == 1, "Exactly one unconditional collision cleanup point");
        require(calls(nativeMove, "net/minecraft/entity/Entity", "resetPositionToBB").size() == 2,
                "Position redirect excludes the earlier noClip reset");
        int xWrites = 0, zWrites = 0, horizontalWrites = 0;
        for (AbstractInsnNode n = nativeMove.instructions.getFirst(); n != null; n = n.getNext()) if (n instanceof FieldInsnNode && n.getOpcode() == Opcodes.PUTFIELD) {
            String name = ((FieldInsnNode) n).name;
            if (name.equals("motionX")) xWrites++;
            if (name.equals("motionZ")) zWrites++;
            if (name.equals("isCollidedHorizontally")) horizontalWrites++;
        }
        require(xWrites == 2 && zWrites == 2 && horizontalWrites == 1, "Horizontal field ordinals exclude earlier web scaling");
        MethodInsnNode mainQuery = queries.get(3);
        AbstractInsnNode start = mainQuery;
        for (int i = 0; i < 9; i++) start = previousCode(start);
        require(start.getOpcode() == Opcodes.ALOAD && ((VarInsnNode) start).var == 0, "Exact main-query producer starts with this");
        FieldInsnNode step = null;
        for (AbstractInsnNode n = mainQuery; n != null; n = n.getNext()) if (n instanceof FieldInsnNode && ((FieldInsnNode) n).name.equals("stepHeight")) { step = (FieldInsnNode) n; break; }
        require(step != null && nextCode(nextCode(step)).getOpcode() == Opcodes.FCMPL, "First stepHeight feeds the native step guard");
        LabelNode stepEnd = ((JumpInsnNode) nextCode(nextCode(nextCode(step)))).label;
        AbstractInsnNode afterStep = stepEnd;
        MethodInsnNode reset = null;
        for (AbstractInsnNode n = afterStep; n != null; n = n.getNext()) if (n instanceof MethodInsnNode && ((MethodInsnNode) n).name.equals("resetPositionToBB")) { reset = (MethodInsnNode) n; break; }
        require(reset != null, "Native position reset follows collision/step");
        AbstractInsnNode postStart = previousCode(reset);
        AbstractInsnNode postEnd = null;
        for (AbstractInsnNode n = reset; n != null; n = n.getNext()) if (n instanceof FieldInsnNode && n.getOpcode() == Opcodes.PUTFIELD && ((FieldInsnNode) n).name.equals("isCollided")) { postEnd = n.getNext(); break; }
        require(postEnd != null, "Original collision flag comparisons are retained");
        FieldInsnNode clearX = null;
        for (AbstractInsnNode n = postEnd; n != null; n = n.getNext()) if (n instanceof FieldInsnNode && n.getOpcode() == Opcodes.PUTFIELD && ((FieldInsnNode) n).name.equals("motionX")) { clearX = (FieldInsnNode) n; break; }
        require(clearX != null, "Native X velocity clear follows collision flags");
        AbstractInsnNode clearStart = clearX;
        for (int i = 0; i < 6; i++) clearStart = previousCode(clearStart);
        require(clearStart.getOpcode() == Opcodes.DLOAD && ((VarInsnNode) clearStart).var == 13, "Velocity clear compares original requested X local");
        AbstractInsnNode clearEnd = clearX;
        while (!(clearEnd instanceof FieldInsnNode && clearEnd.getOpcode() == Opcodes.PUTFIELD && ((FieldInsnNode) clearEnd).name.equals("motionZ"))) clearEnd = clearEnd.getNext();
        clearEnd = nextCode(clearEnd);
        require(clearEnd.getOpcode() == Opcodes.DLOAD && ((VarInsnNode) clearEnd).var == 15, "Y landing comparison follows native X/Z clears");

        ClassNode fixture = read(FIXTURE);
        ClassNode mixin = read(MIXIN);
        annotation(mixin, "boop$resolveCollision", 3, "getCollidingBoundingBoxes");
        annotation(mixin, "boop$resolvedX", 0, "calculateXOffset");
        annotation(mixin, "boop$resolvedY", 0, "calculateYOffset");
        annotation(mixin, "boop$resolvedZ", 0, "calculateZOffset");
        annotation(mixin, "boop$skipNativeStep", 0, "stepHeight:F");
        annotation(mixin, "boop$applyResolvedPosition", 1, "resetPositionToBB");
        annotation(mixin, "boop$modernHorizontalCollision", 0, "isCollidedHorizontally:Z");
        annotation(mixin, "boop$modernStopX", 1, "motionX:D");
        annotation(mixin, "boop$modernStopZ", 1, "motionZ:D");
        MethodNode cleanup = find(mixin, "boop$finishCollision", "(DDDLorg/spongepowered/asm/mixin/injection/callback/CallbackInfo;)V");
        require(cleanup.visibleAnnotations != null, "Cleanup uses a real production injection");
        for (Object value : mixin.methods) {
            MethodNode method = (MethodNode) value;
            if (!method.name.startsWith("boop$")) continue;
            method.visibleAnnotations = null; method.invisibleAnnotations = null;
            adapt(method);
            fixture.methods.add(method);
        }
        MethodNode execute = find(fixture, "execute", "(DDD)[D");
        execute.instructions.clear(); execute.tryCatchBlocks.clear(); execute.localVariables = null;
        execute.instructions.add(new VarInsnNode(Opcodes.DLOAD, 1)); execute.instructions.add(new VarInsnNode(Opcodes.DSTORE, 13));
        execute.instructions.add(new VarInsnNode(Opcodes.DLOAD, 3)); execute.instructions.add(new VarInsnNode(Opcodes.DSTORE, 15));
        execute.instructions.add(new VarInsnNode(Opcodes.DLOAD, 5)); execute.instructions.add(new VarInsnNode(Opcodes.DSTORE, 17));
        cloneRange(execute.instructions, start, stepEnd.getNext());
        cloneRange(execute.instructions, postStart, postEnd);
        cloneRange(execute.instructions, clearStart, clearEnd);
        execute.instructions.add(new VarInsnNode(Opcodes.ALOAD, 0));
        execute.instructions.add(new VarInsnNode(Opcodes.DLOAD, 1)); execute.instructions.add(new VarInsnNode(Opcodes.DLOAD, 3)); execute.instructions.add(new VarInsnNode(Opcodes.DLOAD, 5));
        execute.instructions.add(new InsnNode(Opcodes.ACONST_NULL));
        execute.instructions.add(new MethodInsnNode(Opcodes.INVOKESPECIAL, FIXTURE, "boop$finishCollision", "(DDDLorg/spongepowered/asm/mixin/injection/callback/CallbackInfo;)V", false));
        execute.instructions.add(new InsnNode(Opcodes.ICONST_3)); execute.instructions.add(new IntInsnNode(Opcodes.NEWARRAY, Opcodes.T_DOUBLE));
        for (int axis = 0; axis < 3; axis++) {
            execute.instructions.add(new InsnNode(Opcodes.DUP)); execute.instructions.add(new InsnNode(Opcodes.ICONST_0 + axis));
            execute.instructions.add(new VarInsnNode(Opcodes.DLOAD, 1 + axis * 2)); execute.instructions.add(new InsnNode(Opcodes.DASTORE));
        }
        execute.instructions.add(new InsnNode(Opcodes.ARETURN));
        adapt(execute);
        int[] redirected = new int[5];
        for (AbstractInsnNode n = execute.instructions.getFirst(); n != null; n = n.getNext()) {
            if (n instanceof MethodInsnNode) {
                MethodInsnNode call = (MethodInsnNode) n;
                if (call.owner.equals(FIXTURE) && call.name.equals("resetPositionToBB")) {
                    execute.instructions.insertBefore(call, new VarInsnNode(Opcodes.ALOAD, 0));
                    call.setOpcode(Opcodes.INVOKESPECIAL); call.name = "boop$applyResolvedPosition";
                    call.desc = "(L" + FIXTURE + ";)V";
                } else if (call.owner.equals(WORLD) && call.name.equals("getCollidingBoundingBoxes") && redirected[0]++ == 0) {
                    AbstractInsnNode producer = call;
                    for (int i = 0; i < 9; i++) producer = previousCode(producer);
                    execute.instructions.insertBefore(producer, new VarInsnNode(Opcodes.ALOAD, 0));
                    InsnList args = new InsnList(); args.add(new VarInsnNode(Opcodes.DLOAD, 1)); args.add(new VarInsnNode(Opcodes.DLOAD, 3)); args.add(new VarInsnNode(Opcodes.DLOAD, 5));
                    execute.instructions.insertBefore(call, args);
                    call.setOpcode(Opcodes.INVOKESPECIAL); call.owner = FIXTURE; call.name = "boop$resolveCollision";
                    call.desc = "(L" + WORLD + ";L" + FIXTURE + ";Lnet/minecraft/util/AxisAlignedBB;DDD)Ljava/util/List;";
                } else if (call.owner.equals("net/minecraft/util/AxisAlignedBB") && call.name.matches("calculate[XYZ]Offset")) {
                    int axis = call.name.charAt(9) == 'X' ? 1 : call.name.charAt(9) == 'Y' ? 2 : 3;
                    if (redirected[axis]++ == 0) {
                        InsnList args = new InsnList(); args.add(new VarInsnNode(Opcodes.DSTORE, 100)); args.add(new VarInsnNode(Opcodes.ASTORE, 102)); args.add(new VarInsnNode(Opcodes.ASTORE, 103));
                        args.add(new VarInsnNode(Opcodes.ALOAD, 0)); args.add(new VarInsnNode(Opcodes.ALOAD, 103)); args.add(new VarInsnNode(Opcodes.ALOAD, 102)); args.add(new VarInsnNode(Opcodes.DLOAD, 100));
                        execute.instructions.insertBefore(call, args);
                        call.setOpcode(Opcodes.INVOKESPECIAL); call.owner = FIXTURE; call.name = "boop$resolved" + (axis == 1 ? "X" : axis == 2 ? "Y" : "Z");
                        call.desc = "(Lnet/minecraft/util/AxisAlignedBB;Lnet/minecraft/util/AxisAlignedBB;D)D";
                    }
                }
            } else if (n instanceof FieldInsnNode && ((FieldInsnNode) n).name.equals("stepHeight") && redirected[4]++ == 0) {
                execute.instructions.insertBefore(n, new VarInsnNode(Opcodes.ALOAD, 0)); execute.instructions.insertBefore(n, new InsnNode(Opcodes.SWAP));
                MethodInsnNode replacement = new MethodInsnNode(Opcodes.INVOKESPECIAL, FIXTURE, "boop$skipNativeStep", "(L" + FIXTURE + ";)F", false);
                execute.instructions.set(n, replacement);
                n = replacement;
            } else if (n instanceof FieldInsnNode && n.getOpcode() == Opcodes.PUTFIELD) {
                String name = ((FieldInsnNode) n).name;
                if (name.equals("isCollidedHorizontally") || name.equals("motionX") || name.equals("motionZ")) {
                    InsnList args = new InsnList();
                    boolean flag = name.equals("isCollidedHorizontally");
                    args.add(new VarInsnNode(flag ? Opcodes.ISTORE : Opcodes.DSTORE, 104));
                    args.add(new VarInsnNode(Opcodes.ASTORE, 106));
                    args.add(new VarInsnNode(Opcodes.ALOAD, 0)); args.add(new VarInsnNode(Opcodes.ALOAD, 106));
                    args.add(new VarInsnNode(flag ? Opcodes.ILOAD : Opcodes.DLOAD, 104));
                    execute.instructions.insertBefore(n, args);
                    MethodInsnNode replacement = new MethodInsnNode(Opcodes.INVOKESPECIAL, FIXTURE,
                            flag ? "boop$modernHorizontalCollision" : name.equals("motionX") ? "boop$modernStopX" : "boop$modernStopZ",
                            "(L" + FIXTURE + ";" + (flag ? "Z" : "D") + ")V", false);
                    execute.instructions.set(n, replacement); n = replacement;
                }
            }
        }
        require(redirected[0] == 2 && redirected[1] == 3 && redirected[2] == 4 && redirected[3] == 3 && redirected[4] == 2, "Exact native collision/step call-site counts " + Arrays.toString(redirected));
        execute.maxLocals = 107;
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_FRAMES | ClassWriter.COMPUTE_MAXS);
        fixture.accept(writer);
        final Class<?> runtime = new FixtureLoader().define(writer.toByteArray());
        Constructor<?> constructor = runtime.getConstructor(TestWorld.class, AxisAlignedBB.class);
        final Method run = runtime.getMethod("execute", double.class, double.class, double.class);
        for (boolean modern : new boolean[] {false, true}) {
            Selector.modern = modern;
            TestWorld world = new TestWorld(Arrays.asList(new double[] {-4, 0, -4, 4, 1, 4}, new double[] {.5, 1, .5, 1.5, 4, 1.5}));
            Object instance = constructor.newInstance(world, aabb(new double[] {-.3, 1, -.3, .3, 2.8, .3}));
            double[] result = (double[]) run.invoke(instance, .3, -.08, .7);
            equal(result, modern ? new double[] {.2, 0, .7} : new double[] {.3, 0, .2}, "Actual native loop + production redirect corner");
            require(runtime.getField("onGround").getBoolean(instance), "Native onGround compares original downward request");
            require(runtime.getField("isCollidedHorizontally").getBoolean(instance), "Native horizontal collision flag remains true");
            require(runtime.getField("isCollidedVertically").getBoolean(instance), "Native vertical collision flag remains true");
            require(((Deque<?>) field(runtime, "boop$collisionFrames").get(instance)).isEmpty(), "Collision frame ends before native walking effects");
        }
        Selector.modern = true;
        for (double h : new double[] {.0625, .5, 1}) {
            TestWorld world = new TestWorld(Arrays.asList(new double[] {-4, 0, -4, 4, 1, 4}, new double[] {.5, 1, -.5, 1.5, 1 + h, .5}));
            Object instance = constructor.newInstance(world, aabb(new double[] {-.3, 1, -.3, .3, 2.8, .3}));
            double[] result = (double[]) run.invoke(instance, .7, -.08, 0);
            equal(result, h <= .6 ? new double[] {.7, h, 0} : new double[] {.2, 0, 0}, "Production redirect step and full block wall");
            close(runtime.getField("posY").getDouble(instance), h <= .6 ? 1 + h : 1, "Original native position reset uses resolved box");
            require(world.calls == 2, "Only real main and step collision queries reach world");
            require(((Deque<?>) field(runtime, "boop$collisionFrames").get(instance)).isEmpty(), "No step frame leaks");
        }
        TestWorld nestedWorld = new TestWorld(Collections.singletonList(new double[] {-4, 0, -4, 4, 1, 4}));
        final Object nested = constructor.newInstance(nestedWorld, aabb(new double[] {-.3, 1, -.3, .3, 2.8, .3}));
        nestedWorld.onQuery = new Runnable() { @Override public void run() { try { run.invoke(nested, 0, -.08, 0); } catch (Exception failure) { throw new AssertionError(failure); } } };
        equal((double[]) run.invoke(nested, .1, -.08, 0), new double[] {.1, 0, 0}, "Nested world callback restores outer collision frame");
        require(((Deque<?>) field(runtime, "boop$collisionFrames").get(nested)).isEmpty(), "Nested frames are balanced");
        TestWorld failingWorld = new TestWorld(Collections.singletonList(new double[] {-4, 0, -4, 4, 1, 4}));
        Object failed = constructor.newInstance(failingWorld, aabb(new double[] {-.3, 1, -.3, .3, 2.8, .3}));
        failingWorld.throwOnQuery = true;
        try { run.invoke(failed, .1, -.08, 0); throw new AssertionError("Query failure must propagate"); }
        catch (java.lang.reflect.InvocationTargetException expected) { require(expected.getCause() instanceof IllegalStateException, "Original world failure propagates"); }
        require(((Deque<?>) field(runtime, "boop$collisionFrames").get(failed)).isEmpty(), "Failed world query cleans its own frame");
        failingWorld.throwOnQuery = false;
        equal((double[]) run.invoke(failed, .1, -.08, 0), new double[] {.1, 0, 0}, "A later collision cannot use failed-query cache");
        for (double[] movement : new double[][] {{.4, .25, 0}, {.4, -.5, 0}, {0, -.5, .4}}) {
            TestWorld world = new TestWorld(Collections.singletonList(new double[] {-.5, 0, -.5, 1.5, 1, 1.5}));
            Object instance = constructor.newInstance(world, aabb(new double[] {-.3, 1.3, -.3, .3, 3.1, .3}));
            runtime.getField("onGround").setBoolean(instance, false);
            double[] result = (double[]) run.invoke(instance, movement[0], movement[1], movement[2]);
            double[] expected = voxelOracle(new double[] {-.3, 1.3, -.3, .3, 3.1, .3}, movement[0], movement[1], movement[2], Collections.singletonList(new double[] {-.5, 0, -.5, 1.5, 1, 1.5}));
            equal(result, expected, "Jump upward and landing retain the native body update");
            require(runtime.getField("onGround").getBoolean(instance) == (movement[1] != result[1] && movement[1] < 0), "Landing ground uses original requested Y");
        }
        for (boolean modern : new boolean[] {false, true}) for (int axis : new int[] {0, 2}) {
            Selector.modern = modern;
            double[] wall = axis == 0 ? new double[] {.4 - 5.0E-6, 0, -.5, 1, 4, .5} : new double[] {-.5, 0, .4 - 5.0E-6, .5, 4, 1};
            TestWorld world = new TestWorld(Collections.singletonList(wall));
            Object instance = constructor.newInstance(world, aabb(new double[] {-.3, 1, -.3, .3, 2.8, .3}));
            runtime.getField("onGround").setBoolean(instance, false);
            double[] result = (double[]) run.invoke(instance, axis == 0 ? .1 : 0, 0, axis == 2 ? .1 : 0);
            close(result[axis], .1 - 5.0E-6, "Tiny collision still clips exact position");
            require(runtime.getField("isCollidedHorizontally").getBoolean(instance) == !modern, "Modern horizontal flag uses tolerance, native stays exact");
            close(runtime.getField(axis == 0 ? "motionX" : "motionZ").getDouble(instance), modern ? axis == 0 ? .25 : .4 : 0, "Tiny modern clip preserves velocity at native clear point");
        }
        for (boolean modern : new boolean[] {false, true}) {
            Selector.modern = modern;
            for (double gap : new double[] {0, 1.0E-8D, .0001D, .0003D, .0004D}) {
                TestWorld world = new TestWorld(Collections.singletonList(new double[] {-4, 0, -4, 4, 1, 4}));
                double oldY = 1.0D + gap;
                Object instance = constructor.newInstance(world, aabb(new double[] {-.3, oldY, -.3, .3, oldY + 1.8D, .3}));
                runtime.getField("onGround").setBoolean(instance, false);
                double[] result = (double[]) run.invoke(instance, 0, -.08, 0);
                double exactGap = oldY - 1.0D;
                equal(result, new double[] {0, -exactGap, 0}, "Native locals retain the actual landing gap");
                boolean commit = !modern || exactGap * exactGap > 1.0E-7D
                        || .08D * .08D - exactGap * exactGap < 1.0E-7D;
                require(Double.doubleToLongBits(runtime.getField("posY").getDouble(instance))
                        == Double.doubleToLongBits(commit ? 1.0D : oldY),
                        "Actual native loop + production position guard at landing gap " + gap);
                require(runtime.getField("onGround").getBoolean(instance),
                        "Tiny landing keeps real collision-derived onGround even when position is retained");
            }
        }
    }

    private static void annotation(ClassNode owner, String name, int ordinal, String target) {
        MethodNode method = null;
        for (Object value : owner.methods) if (((MethodNode) value).name.equals(name)) method = (MethodNode) value;
        require(method != null && method.visibleAnnotations != null, "Production redirect annotation exists: " + name);
        AnnotationNode redirect = null;
        for (Object value : method.visibleAnnotations) if (((AnnotationNode) value).desc.endsWith("/Redirect;")) redirect = (AnnotationNode) value;
        require(redirect != null && Integer.valueOf(1).equals(annotationValue(redirect, "require"))
                && Integer.valueOf(1).equals(annotationValue(redirect, "expect"))
                && Integer.valueOf(1).equals(annotationValue(redirect, "allow")), "Redirect target count is exact: " + name);
        Object atValue = annotationValue(redirect, "at");
        AnnotationNode at = atValue instanceof AnnotationNode ? (AnnotationNode) atValue : (AnnotationNode) ((List<?>) atValue).get(0);
        require(Integer.valueOf(ordinal).equals(annotationValue(at, "ordinal")) && String.valueOf(annotationValue(at, "target")).contains(target), "Production redirect ordinal and target: " + name);
    }
    private static Object annotationValue(AnnotationNode annotation, String name) {
        for (int i = 0; i < annotation.values.size(); i += 2) if (name.equals(annotation.values.get(i))) return annotation.values.get(i + 1);
        return null;
    }

    private static Field field(Class<?> type, String name) throws Exception { Field field = type.getDeclaredField(name); field.setAccessible(true); return field; }
    private static void cloneRange(InsnList target, AbstractInsnNode start, AbstractInsnNode end) {
        Map<LabelNode, LabelNode> labels = new HashMap<LabelNode, LabelNode>();
        for (AbstractInsnNode n = start; n != end; n = n.getNext()) if (n instanceof LabelNode) labels.put((LabelNode) n, new LabelNode());
        for (AbstractInsnNode n = start; n != end; n = n.getNext()) if (!(n instanceof FrameNode) && !(n instanceof LineNumberNode)) target.add(n.clone(labels));
    }
    private static void adapt(MethodNode method) {
        method.desc = remap(method.desc);
        for (AbstractInsnNode n = method.instructions.getFirst(); n != null; n = n.getNext()) {
            if (n instanceof FrameNode) { AbstractInsnNode previous = n.getPrevious(); method.instructions.remove(n); n = previous; continue; }
            if (n instanceof TypeInsnNode) ((TypeInsnNode) n).desc = remap(((TypeInsnNode) n).desc);
            if (n instanceof FieldInsnNode) { FieldInsnNode f = (FieldInsnNode) n; f.owner = remap(f.owner); f.desc = remap(f.desc); }
            if (n instanceof MethodInsnNode) {
                MethodInsnNode call = (MethodInsnNode) n; call.owner = remap(call.owner); call.desc = remap(call.desc);
                if (call.owner.equals("xyz/daikirai/via/modern/ViaHooks")) { call.owner = SELECTOR; call.desc = "(Ljava/lang/Object;)Z"; }
                if (call.owner.equals(WORLD) && call.name.equals("getCollidingBoundingBoxes")) call.desc = "(Ljava/lang/Object;Lnet/minecraft/util/AxisAlignedBB;)Ljava/util/List;";
            }
        }
    }
    private static String remap(String value) {
        return value.replace(MIXIN, FIXTURE).replace("net/minecraft/client/entity/EntityPlayerSP", FIXTURE)
                .replace("net/minecraft/entity/Entity", FIXTURE).replace("net/minecraft/world/World", WORLD);
    }
    private static ClassNode read(String name) throws Exception {
        InputStream stream = ViaCollisionPhysicsCheck.class.getClassLoader().getResourceAsStream(name + ".class");
        if (stream == null) throw new AssertionError("Missing actual bytecode: " + name);
        ClassNode node = new ClassNode(); try { new ClassReader(stream).accept(node, 0); } finally { stream.close(); } return node;
    }
    private static MethodNode find(ClassNode owner, String name, String desc) { for (Object value : owner.methods) { MethodNode m = (MethodNode) value; if (m.name.equals(name) && m.desc.equals(desc)) return m; } throw new AssertionError(name); }
    private static List<MethodInsnNode> calls(MethodNode method, String owner, String name) { List<MethodInsnNode> out = new ArrayList<MethodInsnNode>(); for (AbstractInsnNode n = method.instructions.getFirst(); n != null; n = n.getNext()) if (n instanceof MethodInsnNode && ((MethodInsnNode) n).owner.equals(owner) && ((MethodInsnNode) n).name.equals(name)) out.add((MethodInsnNode) n); return out; }
    private static AbstractInsnNode previousCode(AbstractInsnNode n) { do { n = n.getPrevious(); } while (n.getOpcode() < 0); return n; }
    private static AbstractInsnNode nextCode(AbstractInsnNode n) { do { n = n.getNext(); } while (n.getOpcode() < 0); return n; }
    private static AxisAlignedBB aabb(double[] b) { return new AxisAlignedBB(b[0], b[1], b[2], b[3], b[4], b[5]); }
    private static double[] nativeCollide(double[] original, double x, double y, double z, List<double[]> obstacles) {
        AxisAlignedBB box = aabb(original);
        for (double[] o : obstacles) y = aabb(o).calculateYOffset(box, y); box = box.offset(0, y, 0);
        for (double[] o : obstacles) x = aabb(o).calculateXOffset(box, x); box = box.offset(x, 0, 0);
        for (double[] o : obstacles) z = aabb(o).calculateZOffset(box, z);
        return new double[] {x, y, z};
    }
    private static void equal(double[] actual, double[] expected, String message) { require(actual.length == expected.length, message + " length"); for (int i = 0; i < expected.length; i++) close(actual[i], expected[i], message + " axis " + i); }
    private static void close(double actual, double expected, String message) { require(Math.abs(actual - expected) < 1.0E-12D, message + ": " + actual + " != " + expected); }
    private static void require(boolean value, String message) { assertions++; if (!value) throw new AssertionError(message); }

    public static final class Selector { public static boolean modern; public static boolean nativeModernTerrainPhysics(Object entity) { return modern; } }
    public static final class TestWorld {
        final List<AxisAlignedBB> obstacles = new ArrayList<AxisAlignedBB>();
        int calls; Runnable onQuery; boolean throwOnQuery;
        public TestWorld(List<double[]> boxes) { for (double[] b : boxes) obstacles.add(aabb(b)); }
        public List<AxisAlignedBB> getCollidingBoundingBoxes(Object entity, AxisAlignedBB box) {
            calls++;
            if (throwOnQuery) throw new IllegalStateException("Expected offline fixture collision failure");
            if (onQuery != null) { Runnable action = onQuery; onQuery = null; action.run(); }
            List<AxisAlignedBB> out = new ArrayList<AxisAlignedBB>();
            for (AxisAlignedBB obstacle : obstacles) if (obstacle.intersectsWith(box)) out.add(obstacle);
            return out;
        }
    }
    public static class Fixture {
        public TestWorld worldObj; public float stepHeight = .6F; public boolean onGround = true;
        public boolean isCollided, isCollidedHorizontally, isCollidedVertically;
        public double posX, posY, posZ;
        public double motionX = .25D, motionZ = .4D;
        private AxisAlignedBB box;
        private final Deque<double[]> boop$collisionFrames = new ArrayDeque<double[]>();
        public Fixture(TestWorld world, AxisAlignedBB box) { worldObj = world; this.box = box; resetPositionToBB(); }
        public AxisAlignedBB getEntityBoundingBox() { return box; }
        public void setEntityBoundingBox(AxisAlignedBB value) { box = value; }
        private void resetPositionToBB() { posX = (box.minX + box.maxX) / 2; posY = box.minY; posZ = (box.minZ + box.maxZ) / 2; }
        public double[] execute(double x, double y, double z) { return null; }
    }
    private static final class FixtureLoader extends ClassLoader { FixtureLoader() { super(ViaCollisionPhysicsCheck.class.getClassLoader()); } Class<?> define(byte[] data) { return defineClass(FIXTURE.replace('/', '.'), data, 0, data.length); } }
}
