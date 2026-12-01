package xyz.daikirai.via.modern;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.init.Bootstrap;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Item;
import net.minecraft.network.Packet;
import net.minecraft.network.play.client.C08PacketPlayerBlockPlacement;
import net.minecraft.network.play.client.C0APacketAnimation;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.*;
import sun.misc.Unsafe;

import java.io.InputStream;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.security.Permission;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

/** Executes native swingItem with both compiled production redirect handlers, without a game boot. */
public final class ViaInteractionSwingCheck implements Opcodes {
    private static final String PLAYER = "xyz/daikirai/via/modern/NativeInteractionPlayerFixture";
    private static final String COORDINATOR = "xyz/daikirai/via/modern/NativeInteractionCoordinatorFixture";
    private static final String NETWORK = "xyz/daikirai/via/modern/NativeInteractionNetworkFixture";
    private static final String TEST = "xyz/daikirai/via/modern/ViaInteractionSwingCheck";
    private static final String SELECTOR = TEST + "$Selector";
    private static final String MC_MIXIN = "xyz/daikirai/mixin/via/client/MixinMinecraftInteractionVia";
    private static final String PLAYER_MIXIN = "xyz/daikirai/mixin/via/client/MixinEntityPlayerSPInteractionVia";
    private static final List<Packet<?>> PACKETS = new ArrayList<Packet<?>>();
    private static int assertions;

    public static void main(String[] args) throws Exception {
        System.setSecurityManager(new SecurityManager() {
            @Override public void checkPermission(Permission permission) { }
            @Override public void checkConnect(String host, int port) { throw new SecurityException("No sockets permitted"); }
            @Override public void checkListen(int port) { throw new SecurityException("No sockets permitted"); }
            @Override public void checkAccept(String host, int port) { throw new SecurityException("No sockets permitted"); }
        });
        // Register real held items without Forge's language/statistics boot (no LaunchWrapper here).
        Field registered = Bootstrap.class.getDeclaredField("alreadyRegistered");
        registered.setAccessible(true);
        registered.setBoolean(null, true);
        Block.registerBlocks();
        Item.registerItems();
        assertNativeCallsites();
        Fixture fixture = fixture();
        nativeAndInteractionAnimations(fixture);
        otherPacketsAndOwners(fixture);
        productionNestedAndThreadScopes(fixture);
        exceptionRestoresOwner(fixture);
        nestedAndThreadScopes();
        System.out.println("Ran both compiled production redirect bodies with native EntityPlayerSP.swingItem and real superclass animation.");
        System.out.println("Only the MC/session selector and network sink were substituted; no game or Mixin runtime was started.");
        System.out.println("PASS ViaInteractionSwingCheck (" + assertions + " assertions; no sockets opened)");
    }

    private static void assertNativeCallsites() throws Exception {
        MethodNode click = method(read("net/minecraft/client/Minecraft"), "rightClickMouse", "()V");
        int swings = 0, blockUses = 0, airUses = 0;
        MethodInsnNode successfulBlockUse = null, interactionSwing = null;
        for (AbstractInsnNode instruction : click.instructions.toArray()) if (instruction instanceof MethodInsnNode) {
            MethodInsnNode call = (MethodInsnNode) instruction;
            if ("net/minecraft/client/entity/EntityPlayerSP".equals(call.owner) && "swingItem".equals(call.name)) {
                swings++;
                interactionSwing = call;
            }
            if ("onPlayerRightClick".equals(call.name)) {
                blockUses++;
                successfulBlockUse = call;
            }
            if ("sendUseItem".equals(call.name)) airUses++;
        }
        require(swings == 1 && blockUses == 1 && airUses == 1, "Native right-click has one successful block swing and unchanged use callsites");
        AbstractInsnNode successGuard = nextReal(successfulBlockUse);
        require(successGuard instanceof JumpInsnNode && successGuard.getOpcode() == IFEQ,
                "Only the successful block interaction enters the redirected swing callsite");
        boolean foundSwing = false;
        for (AbstractInsnNode node = successGuard.getNext(); node != ((JumpInsnNode) successGuard).label; node = node.getNext()) {
            require(node != null, "Native success guard rejoins after the interaction swing");
            if (node == interactionSwing) foundSwing = true;
        }
        require(foundSwing, "The redirected animation is inside the native successful interaction branch");
        MethodNode swing = method(read("net/minecraft/client/entity/EntityPlayerSP"), "swingItem", "()V");
        int parents = 0, packets = 0;
        for (AbstractInsnNode instruction : swing.instructions.toArray()) if (instruction instanceof MethodInsnNode) {
            MethodInsnNode call = (MethodInsnNode) instruction;
            if (call.getOpcode() == INVOKESPECIAL && "net/minecraft/client/entity/AbstractClientPlayer".equals(call.owner)
                    && "swingItem".equals(call.name)) parents++;
            if ("addToSendQueue".equals(call.name)) packets++;
        }
        require(parents == 1 && packets == 1, "Native swing runs real local animation before its single C0A dispatch");
        require(targetsOnly(read(MC_MIXIN), "rightClickMouse", "Lnet/minecraft/client/entity/EntityPlayerSP;swingItem()V"),
                "Interaction Mixin only redirects the sole rightClickMouse swing invocation");
        require(targetsOnly(read(PLAYER_MIXIN), "swingItem", "Lnet/minecraft/client/network/NetHandlerPlayClient;addToSendQueue(Lnet/minecraft/network/Packet;)V"),
                "Player Mixin only redirects the sole native animation dispatch");
        MethodNode handler = method(read(MC_MIXIN), "boop$clientOnlyInteractionSwing", "(Lnet/minecraft/client/entity/EntityPlayerSP;)V");
        require(handler.tryCatchBlocks != null && !handler.tryCatchBlocks.isEmpty(), "Production interaction handler contains finally cleanup");
        require(calls(handler, "nativeModernInteractionPackets") && calls(handler, "enter") && calls(handler, "restore"),
                "Production scope uses exact session gate and always restores previous owner");
    }

    private static void nativeAndInteractionAnimations(Fixture f) throws Exception {
        Selector.modern = false;
        reset(f.player);
        f.interact.invoke(f.coordinator, f.player);
        animated(f.player, "Inactive native interaction");
        require(PACKETS.size() == 1 && PACKETS.get(0) instanceof C0APacketAnimation, "Inactive session retains exactly one native C0A");
        require(!ViaNativeInteractionSwing.clientOnly(f.player), "Inactive session never enters client-only scope");
        Selector.modern = true;
        for (int repeat = 0; repeat < 20; repeat++) {
            // Exercise the real vanilla/Forge superclass with both requested held-item states.
            boolean holdingPickaxe = (repeat & 1) != 0;
            ((EntityPlayer) f.player).inventory.mainInventory[0] = holdingPickaxe ? new ItemStack(Items.iron_pickaxe) : null;
            reset(f.player);
            f.interact.invoke(f.coordinator, f.player);
            animated(f.player, "Modern successful interaction " + (holdingPickaxe ? "holding iron pickaxe" : "empty hand") + " repeat=" + repeat);
            require((((EntityPlayer) f.player).getHeldItem() != null) == holdingPickaxe,
                    "Native local animation preserves requested held-item state");
            require(PACKETS.isEmpty(), "Modern interaction emits no C0A that Via could misclassify as PUNCH");
            require(!ViaNativeInteractionSwing.clientOnly(f.player), "Modern interaction releases owner immediately");
            // A real attack/mining/miss animation comes from a different callsite, so its C0A remains.
            reset(f.player);
            f.swing.invoke(f.player);
            animated(f.player, "Unrelated attack/mining/miss animation repeat=" + repeat);
            require(PACKETS.size() == 1 && PACKETS.get(0) instanceof C0APacketAnimation,
                    "Next non-interaction swing retains its real outbound animation without timing guesses");
        }
    }

    private static void otherPacketsAndOwners(Fixture f) throws Exception {
        reset(f.player);
        Object previous = ViaNativeInteractionSwing.enter(f.player);
        try {
            C08PacketPlayerBlockPlacement use = new C08PacketPlayerBlockPlacement(null);
            f.dispatch.invoke(f.player, f.network, use);
            require(PACKETS.size() == 1 && PACKETS.get(0) == use, "Even an active interaction scope preserves the exact C08 instance");
            f.dispatch.invoke(f.otherPlayer, f.network, new C0APacketAnimation());
            require(PACKETS.size() == 2 && PACKETS.get(1) instanceof C0APacketAnimation,
                    "A different player identity is never affected by this scope");
            f.dispatch.invoke(f.player, f.network, new C0APacketAnimation());
            require(PACKETS.size() == 2, "The matching player's interaction-only animation stays local");
        } finally { ViaNativeInteractionSwing.restore(previous); }
        require(!ViaNativeInteractionSwing.clientOnly(f.player), "Direct dispatch fixture leaves no active scope");
    }

    private static void exceptionRestoresOwner(Fixture f) throws Exception {
        Object outer = new Object();
        Object previous = ViaNativeInteractionSwing.enter(outer);
        try {
            Selector.modern = true;
            Selector.throwOnAnimation = true;
            boolean failed = false;
            try { f.interact.invoke(f.coordinator, f.player); }
            catch (InvocationTargetException expected) {
                failed = expected.getCause() instanceof IllegalStateException;
            } finally { Selector.throwOnAnimation = false; }
            require(failed, "Exception is raised by the native superclass animation path");
            require(ViaNativeInteractionSwing.clientOnly(outer), "Production finally restores the caller after a local animation exception");
            require(!ViaNativeInteractionSwing.clientOnly(f.player), "Exception cannot suppress the next real attack");
        } finally { ViaNativeInteractionSwing.restore(previous); }
        reset(f.player);
        f.swing.invoke(f.player);
        require(PACKETS.size() == 1 && PACKETS.get(0) instanceof C0APacketAnimation, "Real animation dispatch works immediately after exception");
    }

    private static void productionNestedAndThreadScopes(final Fixture f) throws Exception {
        Object previous = ViaNativeInteractionSwing.enter(f.otherPlayer);
        try {
            Selector.modern = true;
            reset(f.player);
            f.interact.invoke(f.coordinator, f.player);
            animated(f.player, "Nested modern interaction");
            require(PACKETS.isEmpty() && ViaNativeInteractionSwing.clientOnly(f.otherPlayer),
                    "Production normal return restores the exact outer owner");
            Selector.modern = false;
            reset(f.player);
            f.interact.invoke(f.coordinator, f.player);
            animated(f.player, "Inactive interaction within another owner's scope");
            require(PACKETS.size() == 1 && PACKETS.get(0) instanceof C0APacketAnimation,
                    "Inactive production branch emits its native C0A despite another player's scope");
            require(ViaNativeInteractionSwing.clientOnly(f.otherPlayer), "Inactive production branch preserves outer scope");
        } finally { ViaNativeInteractionSwing.restore(previous); }
        previous = ViaNativeInteractionSwing.enter(f.player);
        try {
            final AtomicReference<Throwable> failure = new AtomicReference<Throwable>();
            Thread worker = new Thread(() -> {
                try {
                    reset(f.player);
                    f.swing.invoke(f.player);
                    animated(f.player, "Worker native animation");
                    require(PACKETS.size() == 1 && PACKETS.get(0) instanceof C0APacketAnimation,
                            "Production dispatch cannot observe the main-thread scope");
                    Selector.modern = true;
                    reset(f.player);
                    f.interact.invoke(f.coordinator, f.player);
                    animated(f.player, "Worker interaction animation");
                    require(PACKETS.isEmpty() && !ViaNativeInteractionSwing.clientOnly(f.player),
                            "Worker production interaction owns and clears only its own scope");
                } catch (Throwable problem) { failure.set(problem); }
            }, "offline-interaction-native-dispatch");
            worker.start(); worker.join();
            require(failure.get() == null, "Native production handlers remain isolated across threads: " + failure.get());
            require(ViaNativeInteractionSwing.clientOnly(f.player), "Worker production finally retains main-thread owner");
        } finally { ViaNativeInteractionSwing.restore(previous); }
    }

    private static void nestedAndThreadScopes() throws Exception {
        final Object a = new Object();
        Object b = new Object();
        Object initial = ViaNativeInteractionSwing.enter(a);
        try {
            Object prior = ViaNativeInteractionSwing.enter(b);
            require(prior == a && ViaNativeInteractionSwing.clientOnly(b) && !ViaNativeInteractionSwing.clientOnly(a), "Nested owner replaces only its own scope");
            ViaNativeInteractionSwing.restore(prior);
            require(ViaNativeInteractionSwing.clientOnly(a), "Nested owner restores outer player");
            final AtomicReference<Throwable> failure = new AtomicReference<Throwable>();
            Thread worker = new Thread(() -> {
                try {
                    if (ViaNativeInteractionSwing.clientOnly(a)) throw new AssertionError("Owner leaked to another thread");
                    Object priorOwner = ViaNativeInteractionSwing.enter(a);
                    if (priorOwner != null || !ViaNativeInteractionSwing.clientOnly(a)) throw new AssertionError("Worker scope must be independent");
                    ViaNativeInteractionSwing.restore(priorOwner);
                    if (ViaNativeInteractionSwing.clientOnly(a)) throw new AssertionError("Worker owner not removed");
                } catch (Throwable problem) { failure.set(problem); }
            }, "offline-interaction-scope");
            worker.start(); worker.join();
            require(failure.get() == null, "Thread-local scope cannot cross client/encoder threads: " + failure.get());
            require(ViaNativeInteractionSwing.clientOnly(a), "Worker does not clear main-thread owner");
            boolean rejectedNull = false;
            try { ViaNativeInteractionSwing.enter(null); } catch (IllegalArgumentException expected) { rejectedNull = true; }
            require(rejectedNull && ViaNativeInteractionSwing.clientOnly(a), "Null owner rejection preserves existing context");
        } finally { ViaNativeInteractionSwing.restore(initial); }
        require(!ViaNativeInteractionSwing.clientOnly(a) && !ViaNativeInteractionSwing.clientOnly(null), "All scopes finish empty");
    }

    private static Fixture fixture() throws Exception {
        ClassNode nativePlayer = read("net/minecraft/client/entity/EntityPlayerSP");
        MethodNode swing = method(nativePlayer, "swingItem", "()V");
        MethodNode dispatch = method(read(PLAYER_MIXIN), "boop$sendNativeSwing",
                "(Lnet/minecraft/client/network/NetHandlerPlayClient;Lnet/minecraft/network/Packet;)V");
        dispatch.access = ACC_PUBLIC;
        dispatch.visibleAnnotations = null; dispatch.invisibleAnnotations = null;
        for (AbstractInsnNode instruction : swing.instructions.toArray()) {
            if (instruction instanceof FieldInsnNode && nativePlayer.name.equals(((FieldInsnNode) instruction).owner)) {
                ((FieldInsnNode) instruction).owner = PLAYER;
            }
            if (instruction instanceof MethodInsnNode && "addToSendQueue".equals(((MethodInsnNode) instruction).name)) {
                InsnList replacement = new InsnList();
                replacement.add(new VarInsnNode(ASTORE, 2)); replacement.add(new VarInsnNode(ASTORE, 1));
                replacement.add(new VarInsnNode(ALOAD, 0)); replacement.add(new VarInsnNode(ALOAD, 1)); replacement.add(new VarInsnNode(ALOAD, 2));
                replacement.add(new MethodInsnNode(INVOKEVIRTUAL, PLAYER, dispatch.name, dispatch.desc, false));
                swing.instructions.insertBefore(instruction, replacement); swing.instructions.remove(instruction);
            }
        }
        ClassWriter playerWriter = new ClassWriter(ClassWriter.COMPUTE_FRAMES | ClassWriter.COMPUTE_MAXS);
        playerWriter.visit(V1_8, ACC_PUBLIC, PLAYER, null, nativePlayer.superName, null);
        playerWriter.visitField(ACC_PUBLIC, "sendQueue", "Lnet/minecraft/client/network/NetHandlerPlayClient;", null, null).visitEnd();
        swing.accept(playerWriter); dispatch.accept(playerWriter);
        // Let a real superclass animation throw, to exercise the production finally body.
        MethodVisitor held = playerWriter.visitMethod(ACC_PUBLIC, "getHeldItem", "()Lnet/minecraft/item/ItemStack;", null, null);
        held.visitCode(); held.visitFieldInsn(GETSTATIC, SELECTOR, "throwOnAnimation", "Z");
        org.objectweb.asm.Label normal = new org.objectweb.asm.Label(); held.visitJumpInsn(IFEQ, normal);
        held.visitTypeInsn(NEW, "java/lang/IllegalStateException"); held.visitInsn(DUP); held.visitLdcInsn("fixture local animation failure");
        held.visitMethodInsn(INVOKESPECIAL, "java/lang/IllegalStateException", "<init>", "(Ljava/lang/String;)V", false); held.visitInsn(ATHROW);
        held.visitLabel(normal); held.visitVarInsn(ALOAD, 0);
        held.visitMethodInsn(INVOKESPECIAL, nativePlayer.superName, "getHeldItem", "()Lnet/minecraft/item/ItemStack;", false);
        held.visitInsn(ARETURN); held.visitMaxs(0, 0); held.visitEnd(); playerWriter.visitEnd();
        MethodNode interaction = method(read(MC_MIXIN), "boop$clientOnlyInteractionSwing", "(Lnet/minecraft/client/entity/EntityPlayerSP;)V");
        interaction.name = "interact"; interaction.access = ACC_PUBLIC;
        interaction.desc = "(L" + PLAYER + ";)V";
        interaction.visibleAnnotations = null; interaction.invisibleAnnotations = null;
        for (AbstractInsnNode instruction : interaction.instructions.toArray()) if (instruction instanceof MethodInsnNode) {
            MethodInsnNode call = (MethodInsnNode) instruction;
            if ("xyz/daikirai/via/modern/ViaHooks".equals(call.owner)) {
                require("nativeModernInteractionPackets".equals(call.name), "Only MC/session selector is substituted");
                call.owner = SELECTOR; call.name = "enabled"; call.desc = "(Ljava/lang/Object;)Z";
            } else if ("net/minecraft/client/entity/EntityPlayerSP".equals(call.owner)) call.owner = PLAYER;
        }
        ClassWriter coordinatorWriter = new ClassWriter(ClassWriter.COMPUTE_FRAMES | ClassWriter.COMPUTE_MAXS);
        coordinatorWriter.visit(V1_8, ACC_PUBLIC, COORDINATOR, null, "java/lang/Object", null);
        constructor(coordinatorWriter); interaction.accept(coordinatorWriter); coordinatorWriter.visitEnd();
        ClassWriter networkWriter = new ClassWriter(ClassWriter.COMPUTE_FRAMES | ClassWriter.COMPUTE_MAXS);
        networkWriter.visit(V1_8, ACC_PUBLIC, NETWORK, null, "net/minecraft/client/network/NetHandlerPlayClient", null);
        MethodVisitor queue = networkWriter.visitMethod(ACC_PUBLIC, "addToSendQueue", "(Lnet/minecraft/network/Packet;)V", null, null);
        queue.visitCode(); queue.visitVarInsn(ALOAD, 1); queue.visitMethodInsn(INVOKESTATIC, TEST, "record", "(Lnet/minecraft/network/Packet;)V", false);
        queue.visitInsn(RETURN); queue.visitMaxs(0, 0); queue.visitEnd(); networkWriter.visitEnd();
        FixtureLoader loader = new FixtureLoader();
        loader.classes.put(PLAYER.replace('/', '.'), playerWriter.toByteArray());
        loader.classes.put(COORDINATOR.replace('/', '.'), coordinatorWriter.toByteArray());
        loader.classes.put(NETWORK.replace('/', '.'), networkWriter.toByteArray());
        Class<?> playerClass = loader.loadClass(PLAYER.replace('/', '.'));
        Class<?> coordinatorClass = loader.loadClass(COORDINATOR.replace('/', '.'));
        Object network = unsafe().allocateInstance(loader.loadClass(NETWORK.replace('/', '.')));
        Fixture result = new Fixture(); result.network = network; result.coordinator = coordinatorClass.newInstance();
        result.player = newPlayer(playerClass, network); result.otherPlayer = newPlayer(playerClass, network);
        result.interact = coordinatorClass.getMethod("interact", playerClass);
        result.swing = playerClass.getMethod("swingItem");
        result.dispatch = playerClass.getMethod("boop$sendNativeSwing", net.minecraft.client.network.NetHandlerPlayClient.class, Packet.class);
        return result;
    }

    private static Object newPlayer(Class<?> type, Object network) throws Exception {
        Object player = unsafe().allocateInstance(type);
        type.getField("sendQueue").set(player, network);
        EntityPlayer entity = (EntityPlayer) player;
        Field inventory = EntityPlayer.class.getDeclaredField("inventory"); inventory.setAccessible(true); inventory.set(entity, new InventoryPlayer(entity));
        Field effects = EntityLivingBase.class.getDeclaredField("activePotionsMap"); effects.setAccessible(true); effects.set(entity, new HashMap<Integer, Object>());
        return player;
    }

    private static void reset(Object player) {
        PACKETS.clear();
        EntityLivingBase body = (EntityLivingBase) player;
        body.isSwingInProgress = false; body.swingProgressInt = 0; body.swingProgress = 0; body.prevSwingProgress = 0;
    }

    private static void animated(Object player, String label) {
        EntityLivingBase body = (EntityLivingBase) player;
        require(body.isSwingInProgress && body.swingProgressInt == -1, label + " retains actual native superclass local animation");
    }

    public static void record(Packet<?> packet) { PACKETS.add(packet); }

    public static final class Selector {
        public static boolean modern;
        public static boolean throwOnAnimation;
        public static boolean enabled(Object player) { return modern; }
    }

    private static final class Fixture {
        Object player, otherPlayer, coordinator, network;
        Method interact, swing, dispatch;
    }

    private static final class FixtureLoader extends ClassLoader {
        final HashMap<String, byte[]> classes = new HashMap<String, byte[]>();
        FixtureLoader() { super(ViaInteractionSwingCheck.class.getClassLoader()); }
        @Override protected Class<?> findClass(String name) throws ClassNotFoundException {
            byte[] bytes = classes.get(name);
            if (bytes == null) throw new ClassNotFoundException(name);
            return defineClass(name, bytes, 0, bytes.length);
        }
    }

    private static void constructor(ClassWriter writer) {
        MethodVisitor ctor = writer.visitMethod(ACC_PUBLIC, "<init>", "()V", null, null);
        ctor.visitCode(); ctor.visitVarInsn(ALOAD, 0); ctor.visitMethodInsn(INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false);
        ctor.visitInsn(RETURN); ctor.visitMaxs(0, 0); ctor.visitEnd();
    }

    private static Unsafe unsafe() throws Exception {
        Field field = Unsafe.class.getDeclaredField("theUnsafe"); field.setAccessible(true); return (Unsafe) field.get(null);
    }

    private static ClassNode read(String name) throws Exception {
        try (InputStream stream = ViaInteractionSwingCheck.class.getClassLoader().getResourceAsStream(name + ".class")) {
            require(stream != null, "Class exists " + name);
            ClassNode result = new ClassNode(); new ClassReader(stream).accept(result, ClassReader.SKIP_FRAMES); return result;
        }
    }

    private static MethodNode method(ClassNode node, String name, String descriptor) {
        for (Object value : node.methods) {
            MethodNode method = (MethodNode) value;
            if (name.equals(method.name) && descriptor.equals(method.desc)) return method;
        }
        throw new AssertionError("Missing method " + node.name + "." + name + descriptor);
    }

    private static boolean targetsOnly(ClassNode node, String target, String invocation) {
        int redirects = 0;
        for (Object value : node.methods) {
            MethodNode method = (MethodNode) value;
            if (method.visibleAnnotations == null) continue;
            for (Object annotationValue : method.visibleAnnotations) {
                AnnotationNode annotation = (AnnotationNode) annotationValue;
                if (!annotation.desc.endsWith("/Redirect;")) continue;
                redirects++;
                String values = flatten(annotation.values);
                if (!values.contains(target) || !values.contains(invocation)
                        || !values.contains("require, 1") || !values.contains("expect, 1") || !values.contains("allow, 1")) return false;
            }
        }
        return redirects == 1;
    }

    private static AbstractInsnNode nextReal(AbstractInsnNode node) {
        while (node != null && (node = node.getNext()) != null) if (node.getOpcode() >= 0) return node;
        throw new AssertionError("Missing next bytecode instruction");
    }

    private static String flatten(Object value) {
        if (value instanceof AnnotationNode) return flatten(((AnnotationNode) value).values);
        if (value instanceof Iterable) {
            StringBuilder result = new StringBuilder();
            for (Object child : (Iterable<?>) value) result.append(flatten(child)).append(", ");
            return result.toString();
        }
        return String.valueOf(value);
    }

    private static boolean calls(MethodNode node, String name) {
        for (AbstractInsnNode instruction : node.instructions.toArray()) {
            if (instruction instanceof MethodInsnNode && name.equals(((MethodInsnNode) instruction).name)) return true;
        }
        return false;
    }

    private static void require(boolean condition, String message) {
        assertions++;
        if (!condition) throw new AssertionError(message);
    }
}
