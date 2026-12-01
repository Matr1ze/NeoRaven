package xyz.daikirai.via.modern;

import java.io.InputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.security.Permission;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.*;
import sun.misc.Unsafe;

/**
 * Executes NeoRaven's compiled replacement hooks and edge Mixin handler, with only
 * game/world/session/module collaborators replaced by headless fixtures. No full
 * Mixin installation or server connection is claimed. Run without arguments after
 * compiling the production classes and this file against the project's classpath.
 */
public final class ViaNeoRavenHooksCheck implements Opcodes {
    private static final String HOOKS = "xyz/daikirai/hook/Hooks";
    private static final String MIXIN = "xyz/daikirai/mixin/MixinEntity";
    private static final String PREFIX = "xyz/daikirai/via/modern/ViaNeoRavenHooksCheck$";
    private static final String REPLAY = "xyz/daikirai/via/modern/NeoRavenHooksReplay";
    private static int assertions;
    private static final Map<String, String> TYPES = new HashMap<String, String>();
    static {
        TYPES.put(HOOKS, REPLAY);
        TYPES.put(MIXIN, REPLAY);
        TYPES.put("net/minecraft/client/Minecraft", PREFIX + "Client");
        TYPES.put("net/minecraft/entity/Entity", PREFIX + "Entity");
        TYPES.put("net/minecraft/entity/EntityLivingBase", PREFIX + "Living");
        TYPES.put("net/minecraft/entity/player/EntityPlayer", PREFIX + "Player");
        TYPES.put("net/minecraft/client/entity/EntityPlayerSP", PREFIX + "Player");
        TYPES.put("net/minecraft/potion/Potion", PREFIX + "Potion");
        TYPES.put("net/minecraft/potion/PotionEffect", PREFIX + "Effect");
        TYPES.put("xyz/daikirai/module/Module", PREFIX + "Module");
        TYPES.put("xyz/daikirai/module/movement/TargetStrafeModule", PREFIX + "Orbit");
        TYPES.put("xyz/daikirai/util/RotationManager", PREFIX + "Selector");
        TYPES.put("xyz/daikirai/util/PlayerUtils", PREFIX + "Selector");
        TYPES.put("xyz/daikirai/via/modern/ViaHooks", PREFIX + "Selector");
        TYPES.put("xyz/daikirai/via/modern/ViaTerrainSupport", PREFIX + "Selector");
        TYPES.put("net/minecraftforge/common/ForgeHooks", PREFIX + "Selector");
    }

    public static void main(String[] args) throws Exception {
        SecurityManager previous = System.getSecurityManager();
        System.setSecurityManager(new SecurityManager() {
            @Override public void checkPermission(Permission permission) { }
            @Override public void checkConnect(String host, int port) { throw new AssertionError("Offline replay forbids sockets"); }
            @Override public void checkListen(int port) { throw new AssertionError("Offline replay forbids sockets"); }
            @Override public void checkAccept(String host, int port) { throw new AssertionError("Offline replay forbids sockets"); }
        });
        try {
            injectionTargets();
            Class<?> replay = productionReplay();
            Client client = new Client();
            Player player = (Player) unsafe().allocateInstance(replay);
            client.thePlayer = player;
            replay.getField("mc").set(null, client);
            edges(replay, player);
            jumps(replay, player);
            System.out.println("PASS ViaNeoRavenHooksCheck (" + assertions
                    + " assertions; actual compiled replacement hooks and edge handler; no sockets or OpenGL)");
        } finally { System.setSecurityManager(previous); }
    }

    private static void injectionTargets() throws Exception {
        ClassNode own = read(MIXIN);
        ClassNode via = read("xyz/daikirai/mixin/via/entity/MixinEntityMovementVia");
        require(priority(own) == priority(via), "Both Entity mixins retain the same configured/default priority");
        MethodNode edge = method(own, "clickgui$stopOnEdge");
        AnnotationNode modify = annotation(edge.visibleAnnotations, "ModifyVariable;");
        if (modify == null) modify = annotation(edge.invisibleAnnotations, "ModifyVariable;");
        require(modify != null && Integer.valueOf(19).equals(value(modify, "index")), "NeoRaven still modifies the native edge flag in local 19");
        AnnotationNode at = (AnnotationNode) value(modify, "at");
        require(at != null && "STORE".equals(value(at, "value")), "Replacement runs at the completed boolean STORE");
        MethodNode nativeMove = method(read("net/minecraft/entity/Entity"), "moveEntity");
        boolean ground = false, sneak = false, store = false;
        for (AbstractInsnNode instruction : nativeMove.instructions.toArray()) {
            if (instruction instanceof FieldInsnNode && !ground) {
                FieldInsnNode field = (FieldInsnNode) instruction;
                if (field.getOpcode() == GETFIELD && field.name.equals("onGround")) ground = true;
            }
            if (ground && instruction instanceof MethodInsnNode && ((MethodInsnNode) instruction).name.equals("isSneaking")) sneak = true;
            if (ground && instruction instanceof VarInsnNode && instruction.getOpcode() == ISTORE
                    && ((VarInsnNode) instruction).var == 19) { store = sneak; break; }
        }
        require(store, "Via's first onGround redirect feeds the sneak expression before NeoRaven's STORE19 hook");
        require(calls(method(read(HOOKS), "onJump"), "xyz/daikirai/via/modern/ViaHooks", "nativeModernTerrainPhysics") == 1,
                "Actual replacement jump checks the production modern-session gate once");
        require(calls(method(read(HOOKS), "onJump"), "xyz/daikirai/via/modern/ViaTerrainSupport", "jumpFactor") == 1,
                "Actual replacement jump reaches the production source-terrain multiplier once");
    }

    private static void edges(Class<?> replay, Player player) throws Exception {
        Method handler = replay.getMethod("clickgui$stopOnEdge", boolean.class);
        Method hook = replay.getMethod("stopOnEdge", Entity.class, boolean.class);
        for (boolean ground : new boolean[]{false, true}) for (boolean flying : new boolean[]{false, true}) {
            for (boolean sneaking : new boolean[]{false, true}) for (double y : new double[]{-.075D, 0, .42D}) {
                Selector.reset(); player.onGround = ground; player.sneaking = sneaking;
                boolean modern = ViaModernEdgeCollision.shouldClip(flying, y, ground, .1D, .6D, false) && sneaking;
                require((Boolean) handler.invoke(player, modern) == modern,
                        "Compiled STORE hook preserves modern ascent/descent/flight edge result without modules");
                boolean nativeFlag = ground && sneaking;
                require((Boolean) handler.invoke(player, nativeFlag) == nativeFlag,
                        "Compiled STORE hook preserves native 1.8 fallback without modules");
            }
        }
        Selector.reset(); player.onGround = false; player.sneaking = true;
        require((Boolean) handler.invoke(player, true), "Supported modern descending edge flag survives native !onGround shortcut");
        player.onGround = true;
        require(!(Boolean) handler.invoke(player, false), "Ascending/flight modern false survives native grounded-sneaking fallback");
        Entity other = new Entity(); other.onGround = true;
        require((Boolean) hook.invoke(null, other, true), "Other entity's original true flag survives");
        require(!(Boolean) hook.invoke(null, other, false), "Other entity's original false flag survives");
        Selector.air = true; Selector.tower = new Module(false, false);
        Selector.scaffold = new Module(true, true); Selector.safe = new Module(true, true);
        require(!(Boolean) handler.invoke(player, true), "Tower veto still precedes Scaffold/SafeWalk");
        Selector.tower = new Module(true, false);
        require((Boolean) handler.invoke(player, false), "Scaffold can still override an otherwise false edge flag");
        Selector.scaffold = new Module(true, false);
        require((Boolean) handler.invoke(player, false), "SafeWalk can still override an otherwise false edge flag");
        Selector.safe = null;
        require(!(Boolean) handler.invoke(player, false), "No active module restores the original false flag");
        require((Boolean) handler.invoke(player, true), "No active module restores the original true flag");
        Selector.air = false; Selector.tower = new Module(false, false);
        require((Boolean) handler.invoke(player, true), "Modules retain their original air-below condition");
    }

    private static void jumps(Class<?> replay, Player player) throws Exception {
        Method jump = replay.getMethod("onJump", Living.class);
        for (boolean modern : new boolean[]{false, true}) for (float factor : new float[]{.5F, 1F}) {
            for (int boost : new int[]{-1, 0, 2}) for (boolean sprint : new boolean[]{false, true}) {
                Selector.reset(); Selector.modern = modern; Selector.factor = factor;
                player.boost = boost; player.sprinting = sprint; player.ticksExisted = 123;
                player.motionX = 0; player.motionZ = 0; player.motionY = -1; player.isAirBorne = false;
                require((Boolean) jump.invoke(null, player), "Local hook retains native-jump cancellation");
                double expected = (double) (modern ? .42F * factor : .42F);
                if (boost >= 0) expected += (double) ((float) (boost + 1) * .1F);
                equal(player.motionY, expected, "Source jump multiplier precedes potion boost, with unchanged native float rounding");
                require(Selector.factorReads == (modern ? 1 : 0), "Legacy jump never samples modern terrain and modern jump samples exactly once");
                require(player.isAirBorne && Selector.jumps == 1, "Airborne state and Forge jump callback remain intact");
                require(replay.getField("lastJumpTick").getInt(null) == 123, "Native lastJumpTick tracking remains intact");
                equal(player.motionX, 0, "Unchanged yaw-zero sprint X");
                equal(player.motionZ, sprint ? (double) .2F : 0, "Sprint jump momentum remains intact");
            }
        }
        Selector.reset(); Living other = new Living(); other.motionY = -3;
        require(!(Boolean) jump.invoke(null, other), "Non-local entity retains its native jump");
        equal(other.motionY, -3, "Other entity velocity is untouched");
        require(Selector.factorReads == 0 && Selector.jumps == 0, "Other entity invokes no local modern terrain or Forge callbacks");
    }

    private static Class<?> productionReplay() throws Exception {
        ClassNode source = read(HOOKS), node = new ClassNode();
        node.version = V1_8; node.access = ACC_PUBLIC | ACC_SUPER; node.name = REPLAY; node.superName = PREFIX + "Player";
        node.fields.add(new FieldNode(ACC_PUBLIC | ACC_STATIC, "mc", "L" + PREFIX + "Client;", null, null));
        node.fields.add(new FieldNode(ACC_PUBLIC | ACC_STATIC, "lastJumpTick", "I", null, null));
        node.methods.add(remap(method(source, "onJump")));
        node.methods.add(remap(method(source, "stopOnEdge")));
        node.methods.add(remap(method(read(MIXIN), "clickgui$stopOnEdge")));
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_FRAMES | ClassWriter.COMPUTE_MAXS);
        node.accept(writer);
        return new ClassLoader(ViaNeoRavenHooksCheck.class.getClassLoader()) {
            Class<?> create(byte[] bytes) { return defineClass(null, bytes, 0, bytes.length); }
        }.create(writer.toByteArray());
    }

    private static MethodNode remap(MethodNode method) {
        method.access = ACC_PUBLIC | (method.access & ACC_STATIC);
        method.desc = descriptor(method.desc); method.signature = null; method.localVariables = null;
        method.visibleAnnotations = method.invisibleAnnotations = null;
        for (AbstractInsnNode instruction : method.instructions.toArray()) {
            if (instruction instanceof FrameNode || instruction instanceof LineNumberNode) { method.instructions.remove(instruction); continue; }
            if (instruction instanceof TypeInsnNode) {
                TypeInsnNode type = (TypeInsnNode) instruction; type.desc = name(type.desc);
            } else if (instruction instanceof FieldInsnNode) {
                FieldInsnNode field = (FieldInsnNode) instruction; field.owner = name(field.owner); field.desc = descriptor(field.desc);
            } else if (instruction instanceof MethodInsnNode) {
                MethodInsnNode call = (MethodInsnNode) instruction;
                boolean module = call.owner.equals(HOOKS) && (call.name.equals("on") || call.name.equals("any"));
                call.owner = module ? PREFIX + "Selector" : name(call.owner); call.desc = descriptor(call.desc);
            }
        }
        return method;
    }

    private static String descriptor(String descriptor) {
        for (Map.Entry<String, String> entry : TYPES.entrySet()) descriptor = descriptor.replace("L" + entry.getKey() + ";", "L" + entry.getValue() + ";");
        return descriptor;
    }
    private static String name(String name) { String replacement = TYPES.get(name); return replacement == null ? name : replacement; }
    private static ClassNode read(String name) throws Exception {
        InputStream stream = ViaNeoRavenHooksCheck.class.getClassLoader().getResourceAsStream(name + ".class");
        if (stream == null) throw new AssertionError("Missing compiled production class " + name);
        try { ClassNode node = new ClassNode(); new ClassReader(stream).accept(node, 0); return node; } finally { stream.close(); }
    }
    private static MethodNode method(ClassNode owner, String name) {
        for (Object item : owner.methods) { MethodNode method = (MethodNode) item; if (method.name.equals(name)) return method; }
        throw new AssertionError("Missing actual method " + owner.name + "." + name);
    }
    private static int priority(ClassNode owner) {
        AnnotationNode mixin = annotation(owner.invisibleAnnotations, "/Mixin;");
        if (mixin == null) mixin = annotation(owner.visibleAnnotations, "/Mixin;");
        require(mixin != null, "Actual class retains @Mixin metadata");
        Object priority = value(mixin, "priority"); return priority == null ? 1000 : (Integer) priority;
    }
    private static AnnotationNode annotation(List<?> annotations, String suffix) {
        if (annotations != null) for (Object item : annotations) { AnnotationNode node = (AnnotationNode) item; if (node.desc.endsWith(suffix)) return node; }
        return null;
    }
    private static Object value(AnnotationNode annotation, String key) {
        if (annotation.values != null) for (int index = 0; index < annotation.values.size(); index += 2)
            if (key.equals(annotation.values.get(index))) return annotation.values.get(index + 1);
        return null;
    }
    private static int calls(MethodNode method, String owner, String name) {
        int result = 0;
        for (AbstractInsnNode instruction : method.instructions.toArray()) if (instruction instanceof MethodInsnNode) {
            MethodInsnNode call = (MethodInsnNode) instruction; if (call.owner.equals(owner) && call.name.equals(name)) result++;
        }
        return result;
    }
    private static Unsafe unsafe() throws Exception { Field field = Unsafe.class.getDeclaredField("theUnsafe"); field.setAccessible(true); return (Unsafe) field.get(null); }
    private static void require(boolean condition, String message) { assertions++; if (!condition) throw new AssertionError(message); }
    private static void equal(double actual, double expected, String message) { require(Double.doubleToLongBits(actual) == Double.doubleToLongBits(expected), message + ": " + actual + " != " + expected); }

    public static class Entity { public boolean onGround, sneaking, isAirBorne; public int ticksExisted; public double motionX, motionY, motionZ; public boolean isSneaking() { return sneaking; } }
    public static class Living extends Entity { public boolean sprinting; public int boost; public boolean isSprinting() { return sprinting; } public boolean isPotionActive(Potion potion) { return boost >= 0; } public Effect getActivePotionEffect(Potion potion) { return new Effect(boost); } }
    public static class Player extends Living { }
    public static final class Client { public Player thePlayer; }
    public static final class Potion { public static final Potion jump = new Potion(); }
    public static final class Effect { private final int amplifier; public Effect(int amplifier) { this.amplifier = amplifier; } public int getAmplifier() { return amplifier; } }
    public static final class Module { private final boolean allow, stop; public Module(boolean allow, boolean stop) { this.allow = allow; this.stop = stop; } public boolean allowsSafeWalk() { return allow; } public boolean stopsOnEdge() { return stop; } }
    public static final class Orbit { public static Orbit activeOrbit() { return null; } public float orbitDirection() { return 0; } }
    public static final class Selector {
        static boolean modern, air; static float factor; static int factorReads, jumps;
        static Module tower, scaffold, safe;
        public static void reset() { modern = air = false; factor = 1; factorReads = jumps = 0; tower = scaffold = safe = null; }
        public static boolean nativeModernTerrainPhysics(Living entity) { return modern; }
        public static float jumpFactor(Entity entity) { factorReads++; return factor; }
        public static boolean isAirBelow() { return air; }
        public static float movementYaw() { return 0; }
        public static void onLivingJump(Living entity) { jumps++; }
        public static Module any(String name) { return name.equals("Tower") ? tower : name.equals("Scaffold") ? scaffold : safe; }
        public static Module on(String name) { return name.equals("SafeWalk") ? safe : null; }
    }
}
