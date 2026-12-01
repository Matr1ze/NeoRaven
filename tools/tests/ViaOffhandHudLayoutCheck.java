package xyz.daikirai.via.modern;

import java.io.InputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.security.Permission;
import java.util.HashMap;
import java.util.Map;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.*;
import sun.misc.Unsafe;
import xyz.daikirai.gui.onyx.hud.Hotbar;

/** Executes production HUD geometry, pass selection and surface drawing with recorded UI calls. */
public final class ViaOffhandHudLayoutCheck implements Opcodes {
    private static final String BAR = "xyz/daikirai/gui/onyx/hud/Hotbar";
    private static final String PREFIX = "xyz/daikirai/via/modern/ViaOffhandHudLayoutCheck$";
    private static final String REPLAY = "xyz/daikirai/via/modern/OffhandHudReplay";
    private static final Map<String, String> TYPES = new HashMap<String, String>();
    private static int assertions;
    static {
        TYPES.put(BAR, REPLAY);
        TYPES.put("net/minecraft/client/Minecraft", PREFIX + "Client");
        TYPES.put("net/minecraft/client/settings/GameSettings", PREFIX + "Settings");
        TYPES.put("net/minecraft/entity/Entity", PREFIX + "Entity");
        TYPES.put("net/minecraft/entity/player/EntityPlayer", PREFIX + "Player");
        TYPES.put("net/minecraft/client/entity/EntityPlayerSP", PREFIX + "Player");
        TYPES.put("net/minecraft/item/ItemStack", PREFIX + "Stack");
        TYPES.put("xyz/daikirai/module/render/CustomGuiModule", PREFIX + "Module");
        TYPES.put("xyz/daikirai/gui/onyx/render/UI", PREFIX + "Ui");
        TYPES.put("xyz/daikirai/gui/onyx/render/Anim", PREFIX + "Anim");
        TYPES.put("xyz/daikirai/gui/onyx/material/Scheme", PREFIX + "Scheme");
        TYPES.put("xyz/daikirai/gui/onyx/material/Material", PREFIX + "Selector");
        TYPES.put("xyz/daikirai/via/modern/ViaOffhandBridge", PREFIX + "Selector");
        TYPES.put("xyz/daikirai/via/modern/ViaOffhandState", PREFIX + "Selector");
    }

    public static void main(String[] args) throws Exception {
        SecurityManager previous = System.getSecurityManager();
        System.setSecurityManager(new SecurityManager() {
            @Override public void checkPermission(Permission permission) { }
            @Override public void checkConnect(String host, int port) { throw new AssertionError("No sockets"); }
            @Override public void checkListen(int port) { throw new AssertionError("No sockets"); }
            @Override public void checkAccept(String host, int port) { throw new AssertionError("No sockets"); }
        });
        try {
            layouts();
            Class<?> replay = productionReplay();
            routes(replay);
            surfaces(replay);
            renderAnchors();
            System.out.println("PASS ViaOffhandHudLayoutCheck (" + assertions
                    + " assertions; actual hotbar bounds, compiled routing and recorded frosted/solid surfaces; no GL or sockets)");
        } finally { System.setSecurityManager(previous); }
    }

    private static void layouts() {
        for (float width : new float[]{320, 854, 1920}) for (float height : new float[]{240, 480, 1080}) {
            for (float scale : new float[]{.5F, .75F, 1, 1.5F, 2}) for (float lift : new float[]{0, 7, 14}) {
                Hotbar.Layout actual = Hotbar.layout(width, height, scale, lift);
                equal(actual.width, 204 * scale, "Existing nine-slot width stays unchanged");
                equal(actual.x + actual.width / 2, width / 2, "Main hotbar remains screen-centred");
                equal(actual.y + actual.height, height - 2 - lift, "Existing window margin and animated chat lift remain unchanged");
                equal(actual.offhandY, actual.y, "Offhand top shares hotbar transform");
                equal(actual.offhandSize, actual.height, "Offhand outer size matches the hotbar height at every scale");
                equal(actual.x - actual.offhandX - actual.offhandSize, 6 * scale, "Offhand gap scales with the hotbar");
                equal(actual.offhandY + actual.offhandSize, actual.y + actual.height, "Offhand bottom shares the hotbar baseline");
                equal(actual.offhandX + 14 * scale, actual.x - 20 * scale, "Shared local item centre becomes the expected screen position");
                Hotbar.Layout closed = Hotbar.layout(width, height, scale, 0);
                equal(closed.offhandY - actual.offhandY, lift, "Chat moves the offhand by exactly the same animated lift");
            }
        }
    }

    private static void routes(Class<?> replay) throws Exception {
        Method stack = replay.getMethod("offhandStack", boolean.class);
        Client client = Client.instance = new Client();
        Player player = new Player(); client.thePlayer = player; client.gameSettings = new Settings();
        for (int flags = 0; flags < 64; flags++) for (int size : new int[]{0, 1, 64}) {
            Module.custom = (flags & 1) != 0; Selector.active = (flags & 2) != 0;
            client.gameSettings.hideGUI = (flags & 4) != 0; player.spectator = (flags & 8) != 0;
            client.view = (flags & 16) != 0 ? player : new Entity();
            Selector.stack = (flags & 32) != 0 ? new Stack(size) : null;
            boolean allowed = Selector.active && !client.gameSettings.hideGUI && !player.spectator
                    && client.view == player && Selector.stack != null && size > 0;
            Object custom = stack.invoke(null, true), vanilla = stack.invoke(null, false);
            require((custom == Selector.stack && custom != null) == (allowed && Module.custom), "Production route selects the CustomGui draw pass");
            require((vanilla == Selector.stack && vanilla != null) == (allowed && !Module.custom), "Production route restores the vanilla draw pass when CustomGui is off");
            require((custom != null ? 1 : 0) + (vanilla != null ? 1 : 0) == (allowed ? 1 : 0), "Exactly one HUD owner, with no duplicate slot");
            // Forge skips the entire original hotbar body when CustomGui cancels HOTBAR.
            int drawn = Module.custom ? (custom != null ? 1 : 0) : (vanilla != null ? 1 : 0);
            require(drawn == (allowed ? 1 : 0), "Custom offhand survives the cancelled vanilla HOTBAR body");
        }
        client.thePlayer = null; Module.custom = true; Selector.active = true;
        require(stack.invoke(null, true) == null, "No player draws no custom offhand");
    }

    private static void surfaces(Class<?> replay) throws Exception {
        Surface target = (Surface) unsafe().allocateInstance(replay);
        target.pops = new Anim[10]; target.pops[9] = new Anim(.75F);
        Method draw = replay.getMethod("drawOffhand", Module.class, Scheme.class, Stack.class);
        Method surface = replay.getMethod("drawSurface", Module.class, Scheme.class, float.class, float.class);
        Module module = new Module(); Scheme scheme = new Scheme(); scheme.surfaceContainerHigh = 0xFF314159;
        Stack item = new Stack(4);
        for (boolean frost : new boolean[]{false, true}) for (boolean dispersion : new boolean[]{false, true}) {
            for (boolean blur : new boolean[]{false, true}) {
                target.ui = new Ui(); target.ui.dispersion = dispersion; target.ui.blur = blur; target.items = 0; module.frost = frost;
                draw.invoke(target, module, scheme, item);
                require(target.items == 1 && target.item == item, "Compiled offhand draw delegates to the same item renderer exactly once");
                equal(target.itemX, -20, "Offhand item is centred in the adjacent slot");
                equal(target.itemY, 14, "Offhand item shares the hotbar item baseline");
                equal(target.pop, .75F, "Offhand uses its own item-pop animation");
                require(target.ui.dispersions == (frost ? 1 : 0), "Offhand observes the hotbar frost preference");
                require(target.ui.frosts == (frost && !dispersion ? 1 : 0), "Same frost fallback after dispersion");
                require(target.ui.rounds == (!frost || !dispersion && !blur ? 1 : 0), "Same solid fallback when frost is unavailable");
                equal(target.ui.x, -34, "Offhand panel sits six local pixels left of the hotbar");
                equal(target.ui.y, 0, "Offhand shares local panel top");
                equal(target.ui.width, 28, "Offhand panel matches the main panel height");
                equal(target.ui.height, 28, "Same panel height");
                equal(target.ui.radius, 7, "Same rounded corner radius");
                require(target.ui.color == scheme.surfaceContainerHigh, "Same current theme surface color");
                surface.invoke(target, module, scheme, 0F, 204F);
                require(target.ui.color == scheme.surfaceContainerHigh, "Main and offhand surfaces share theme tint");
                equal(target.ui.radius, 7, "Main and offhand share corner style");
            }
        }
        target.ui = new Ui(); target.items = 0;
        draw.invoke(target, module, scheme, new Object[]{null}[0]);
        require(target.items == 0 && target.ui.calls == 0, "An empty offhand leaves no orphan panel");
    }

    private static void renderAnchors() throws Exception {
        ClassNode bar = read(BAR);
        require(calls(method(bar, "drawBar"), BAR, "drawOffhand") == 1, "Custom bar owns exactly one offhand call");
        MethodNode render = method(bar, "render");
        int stage = 0;
        for (AbstractInsnNode instruction : render.instructions.toArray()) if (instruction instanceof MethodInsnNode) {
            MethodInsnNode call = (MethodInsnNode) instruction;
            if (call.name.equals("translate") && stage == 0) stage = 1;
            else if (call.name.equals("scale") && stage == 1) stage = 2;
            else if (call.name.equals("drawBar")) { require(stage == 2, "Bar and offhand draw after the shared position/scale transform"); stage = 3; }
        }
        require(stage == 3, "Custom draw remains inside its existing HUD pass");
        ClassNode fallback = read("xyz/daikirai/mixin/via/client/MixinGuiIngameOffhandVia");
        boolean vanilla = false;
        for (AbstractInsnNode instruction : method(fallback, "boop$offhandSlot").instructions.toArray()) {
            if (instruction instanceof MethodInsnNode && ((MethodInsnNode) instruction).owner.equals(BAR)
                    && ((MethodInsnNode) instruction).name.equals("offhandStack")) {
                AbstractInsnNode before = instruction.getPrevious();
                while (before.getOpcode() < 0) before = before.getPrevious();
                vanilla = before.getOpcode() == ICONST_0;
            }
        }
        require(vanilla, "Original texture-slot mixin explicitly uses only the vanilla route");
    }

    private static Class<?> productionReplay() throws Exception {
        ClassNode node = new ClassNode(); node.version = V1_8; node.access = ACC_PUBLIC | ACC_SUPER;
        node.name = REPLAY; node.superName = PREFIX + "Surface";
        ClassNode source = read(BAR);
        for (String name : new String[]{"offhandStack", "drawOffhand", "drawSurface"}) node.methods.add(remap(method(source, name)));
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_FRAMES | ClassWriter.COMPUTE_MAXS); node.accept(writer);
        return new ClassLoader(ViaOffhandHudLayoutCheck.class.getClassLoader()) {
            Class<?> create(byte[] bytes) { return defineClass(null, bytes, 0, bytes.length); }
        }.create(writer.toByteArray());
    }

    private static MethodNode remap(MethodNode method) {
        method.access = ACC_PUBLIC | (method.access & ACC_STATIC); method.desc = descriptor(method.desc);
        method.signature = null; method.localVariables = null; method.visibleAnnotations = method.invisibleAnnotations = null;
        for (AbstractInsnNode instruction : method.instructions.toArray()) {
            if (instruction instanceof FrameNode || instruction instanceof LineNumberNode) { method.instructions.remove(instruction); continue; }
            if (instruction instanceof FieldInsnNode) {
                FieldInsnNode field = (FieldInsnNode) instruction; field.owner = name(field.owner); field.desc = descriptor(field.desc);
            } else if (instruction instanceof MethodInsnNode) {
                MethodInsnNode call = (MethodInsnNode) instruction; call.owner = name(call.owner); call.desc = descriptor(call.desc);
            } else if (instruction instanceof TypeInsnNode) { TypeInsnNode type = (TypeInsnNode) instruction; type.desc = name(type.desc); }
        }
        return method;
    }
    private static String name(String name) { String mapped = TYPES.get(name); return mapped == null ? name : mapped; }
    private static String descriptor(String descriptor) {
        for (Map.Entry<String, String> entry : TYPES.entrySet()) descriptor = descriptor.replace("L" + entry.getKey() + ";", "L" + entry.getValue() + ";");
        return descriptor;
    }
    private static ClassNode read(String name) throws Exception {
        InputStream stream = ViaOffhandHudLayoutCheck.class.getClassLoader().getResourceAsStream(name + ".class");
        if (stream == null) throw new AssertionError("Missing compiled production class " + name);
        try { ClassNode node = new ClassNode(); new ClassReader(stream).accept(node, 0); return node; } finally { stream.close(); }
    }
    private static MethodNode method(ClassNode owner, String name) {
        for (Object item : owner.methods) { MethodNode method = (MethodNode) item; if (method.name.equals(name)) return method; }
        throw new AssertionError("Missing method " + owner.name + "." + name);
    }
    private static int calls(MethodNode method, String owner, String name) {
        int count = 0; for (AbstractInsnNode instruction : method.instructions.toArray()) if (instruction instanceof MethodInsnNode) {
            MethodInsnNode call = (MethodInsnNode) instruction; if (call.owner.equals(owner) && call.name.equals(name)) count++;
        } return count;
    }
    private static Unsafe unsafe() throws Exception { Field field = Unsafe.class.getDeclaredField("theUnsafe"); field.setAccessible(true); return (Unsafe) field.get(null); }
    private static void require(boolean condition, String message) { assertions++; if (!condition) throw new AssertionError(message); }
    private static void equal(float actual, float expected, String message) { require(Math.abs(actual - expected) < .0001F, message + ": " + actual + " != " + expected); }

    public static class Entity { }
    public static final class Player extends Entity { public boolean spectator; public boolean isSpectator() { return spectator; } }
    public static final class Settings { public boolean hideGUI; }
    public static final class Client {
        public static Client instance; public Player thePlayer; public Settings gameSettings; public Entity view;
        public static Client getMinecraft() { return instance; } public Entity getRenderViewEntity() { return view; }
    }
    public static final class Stack { public int stackSize; public Stack(int size) { stackSize = size; } }
    public static final class Module { public static boolean custom; public boolean frost; public static boolean replacesHotbar() { return custom; } public boolean hotbarFrosted() { return frost; } }
    public static final class Scheme { public int surfaceContainerHigh; }
    public static final class Anim { private final float value; public Anim(float value) { this.value = value; } public float value() { return value; } }
    public static final class Selector {
        public static boolean active; public static Stack stack;
        public static boolean active() { return active; } public static Stack get(Player player) { return stack; }
        public static int withAlpha(int color, float alpha) { return color; }
    }
    public static class Surface {
        public Ui ui; public Anim[] pops; public int items; public Stack item; public float itemX, itemY, pop;
        public void drawItem(Scheme scheme, Stack stack, float x, float y, float pop) { items++; item = stack; itemX = x; itemY = y; this.pop = pop; }
    }
    public static final class Ui {
        public boolean dispersion, blur; public int calls, dispersions, frosts, rounds, color;
        public float x, y, width, height, radius;
        private void record(float x, float y, float width, float height, float radius, int color) { calls++; this.x=x;this.y=y;this.width=width;this.height=height;this.radius=radius;this.color=color; }
        public boolean hudDispersion(float x,float y,float w,float h,float r,int c) { dispersions++; record(x,y,w,h,r,c); return dispersion; }
        public boolean hudFrost(float x,float y,float w,float h,float r,int c,float coverage) { frosts++; record(x,y,w,h,r,c); return blur; }
        public void rounded(float x,float y,float w,float h,float r,int c) { rounds++; record(x,y,w,h,r,c); }
    }
}
