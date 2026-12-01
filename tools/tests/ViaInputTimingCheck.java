package xyz.daikirai.via.modern;

import net.minecraft.client.settings.GameSettings;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.util.MovementInput;
import net.minecraft.util.MovementInputFromOptions;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.*;
import sun.misc.Unsafe;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.security.Permission;
import java.util.List;

/** Executes native input bytecode with the compiled production Mixin handlers merged by ASM.
 * The MC/session gate is deliberately replaced by a deterministic selector, not a full game boot.
 */
public final class ViaInputTimingCheck {
    private static final String TARGET = "net/minecraft/util/MovementInputFromOptions";
    private static final String MIXIN = "xyz/daikirai/mixin/via/client/MixinMovementInputFromOptionsVia";
    private static final String HOOKS = "xyz/daikirai/via/modern/ViaHooks";
    private static final String SELECTOR = "xyz/daikirai/via/modern/ViaInputTimingCheck$Selector";
    private static int assertions;
    private static int nextKeyCode = 10000;

    private ViaInputTimingCheck() { }

    public static void main(String[] args) throws Exception {
        System.setSecurityManager(new SecurityManager() {
            @Override public void checkPermission(Permission permission) { }
            @Override public void checkConnect(String host, int port) { throw new SecurityException("Offline input replay forbids socket/DNS access"); }
            @Override public void checkListen(int port) { throw new SecurityException("Offline input replay forbids listen"); }
            @Override public void checkAccept(String host, int port) { throw new SecurityException("Offline input replay forbids accept"); }
        });
        Class<?> patchedClass = patchedNativeClass();
        Constructor<?> constructor = patchedClass.getConstructor(GameSettings.class);
        firstPressHeldRelease(constructor, false, true, 0, 1);
        firstPressHeldRelease(constructor, true, true, -1, -1);
        firstPressHeldRelease(constructor, false, false, 1, 0);
        oppositeKeysKeepCurrentFlags(constructor);
        System.out.println("The compiled production HEAD and GETFIELD handlers ran in native input bytecode; session gating used a deterministic selector.");
        System.out.println("PASS ViaInputTimingCheck (" + assertions + " assertions; no sockets opened)");
    }

    private static void firstPressHeldRelease(Constructor<?> constructor, boolean diagonal,
                                              boolean jump, float strafe, float forward) throws Exception {
        Fixture nativeInput = new Fixture(null);
        Fixture patched = new Fixture(constructor);
        boolean[] shift = { false, true, true, false, false };
        float[] modernScale = { 1, 1, .3F, .3F, 1 };
        float[] nativeScale = { 1, .3F, .3F, 1, 1 };
        for (int tick = 0; tick < shift.length; tick++) {
            nativeInput.keys(strafe, forward, jump, shift[tick]);
            nativeInput.input.updatePlayerMoveState();
            checkValues(nativeInput.input, strafe * nativeScale[tick], forward * nativeScale[tick],
                    jump, shift[tick], "native immediate tick=" + tick);
            Selector.modern = true;
            patched.keys(strafe, forward, jump, shift[tick]);
            patched.input.updatePlayerMoveState();
            checkValues(patched.input, strafe * modernScale[tick], forward * modernScale[tick],
                    jump, shift[tick], "modern delayed tick=" + tick + " diagonal=" + diagonal);
            require(Selector.lastInstance == patched.input, "Selector receives this exact native MovementInput");
            require(Selector.previous == (tick > 0 && shift[tick - 1]), "HEAD remembers prior sneak before current PUTFIELD");
            require(Selector.current == shift[tick], "Redirect receives current sneak without replacing the flag write");
        }
        Fixture fallback = new Fixture(constructor);
        Selector.modern = false;
        for (int tick = 0; tick < shift.length; tick++) {
            fallback.keys(strafe, forward, jump, shift[tick]);
            fallback.input.updatePlayerMoveState();
            checkValues(fallback.input, strafe * nativeScale[tick], forward * nativeScale[tick],
                    jump, shift[tick], "fallback retains native tick=" + tick);
        }
        System.out.println("PASS sequence " + (diagonal ? "SD" : "cardinal") + "/jump=" + jump
                + " scales native=[1,.3,.3,1,1] modern=[1,1,.3,.3,1]; current flags unchanged");
    }

    private static void oppositeKeysKeepCurrentFlags(Constructor<?> constructor) throws Exception {
        Fixture fixture = new Fixture(constructor);
        Selector.modern = true;
        for (int tick = 0; tick < 4; tick++) {
            fixture.keys(0, 0, true, tick == 1 || tick == 2);
            for (int i = 0; i < 4; i++) KeyBinding.setKeyBindState(fixture.key[i].getKeyCode(), true);
            fixture.input.updatePlayerMoveState();
            checkValues(fixture.input, 0, 0, true, tick == 1 || tick == 2,
                    "opposite keys retain neutral movement and current jump/sneak");
        }
    }

    private static void checkValues(MovementInput input, float strafe, float forward,
                                    boolean jump, boolean sneak, String label) {
        require(Float.floatToIntBits(input.moveStrafe) == Float.floatToIntBits(strafe)
                        || input.moveStrafe == 0 && strafe == 0, label + " strafe=" + input.moveStrafe + " expected=" + strafe);
        require(Float.floatToIntBits(input.moveForward) == Float.floatToIntBits(forward)
                        || input.moveForward == 0 && forward == 0, label + " forward=" + input.moveForward + " expected=" + forward);
        require(input.jump == jump, label + " jump remains current");
        require(input.sneak == sneak, label + " sneak remains current");
    }

    private static Class<?> patchedNativeClass() throws Exception {
        ClassNode target = readClass(TARGET);
        ClassNode mixin = readClass(MIXIN);
        require("net/minecraft/util/MovementInput".equals(mixin.superName), "Production Mixin extends native MovementInput");
        MethodNode update = method(target, "updatePlayerMoveState", "()V");
        MethodNode head = method(mixin, "boop$rememberPreviousSneak",
                "(Lorg/spongepowered/asm/mixin/injection/callback/CallbackInfo;)V");
        MethodNode redirect = method(mixin, "boop$modernSneakSlowdown", "(L" + TARGET + ";)Z");
        String headAnnotations = flatten(head.visibleAnnotations) + flatten(head.invisibleAnnotations);
        String redirectAnnotations = flatten(redirect.visibleAnnotations) + flatten(redirect.invisibleAnnotations);
        require(headAnnotations.contains("updatePlayerMoveState") && headAnnotations.contains("HEAD"), "Production HEAD target is native update method");
        require(redirectAnnotations.contains("L" + TARGET + ";sneak:Z"), "Production field redirect owner matches actual bytecode");
        require(redirectAnnotations.contains("opcode, 180") && redirectAnnotations.contains("ordinal, 0")
                        && redirectAnnotations.contains("require, 1"), "Production redirect requires sole GETFIELD ordinal zero");
        int reads = 0;
        int writes = 0;
        for (AbstractInsnNode instruction : update.instructions.toArray()) {
            if (!(instruction instanceof FieldInsnNode)) continue;
            FieldInsnNode field = (FieldInsnNode) instruction;
            if (!TARGET.equals(field.owner) || !"sneak".equals(field.name) || !"Z".equals(field.desc)) continue;
            if (field.getOpcode() == Opcodes.PUTFIELD) writes++;
            if (field.getOpcode() == Opcodes.GETFIELD) {
                reads++;
                update.instructions.insertBefore(field, new InsnNode(Opcodes.DUP));
                update.instructions.set(field, new MethodInsnNode(Opcodes.INVOKESPECIAL, TARGET,
                        redirect.name, redirect.desc, false));
            }
        }
        require(reads == 1, "Native update method has exactly one matching sneak GETFIELD");
        require(writes == 1, "Native current sneak PUTFIELD remains intact");
        InsnList start = new InsnList();
        start.add(new VarInsnNode(Opcodes.ALOAD, 0));
        start.add(new InsnNode(Opcodes.ACONST_NULL));
        start.add(new MethodInsnNode(Opcodes.INVOKESPECIAL, TARGET, head.name, head.desc, false));
        update.instructions.insert(start);
        for (Object value : mixin.fields) {
            FieldNode field = (FieldNode) value;
            if (field.name.startsWith("boop$")) target.fields.add(field);
        }
        for (MethodNode handler : new MethodNode[]{head, redirect}) {
            handler.visibleAnnotations = null;
            handler.invisibleAnnotations = null;
            for (AbstractInsnNode instruction : handler.instructions.toArray()) {
                if (instruction instanceof FieldInsnNode) {
                    FieldInsnNode field = (FieldInsnNode) instruction;
                    if (MIXIN.equals(field.owner)) field.owner = TARGET;
                } else if (instruction instanceof MethodInsnNode) {
                    MethodInsnNode call = (MethodInsnNode) instruction;
                    if (MIXIN.equals(call.owner)) call.owner = TARGET;
                    if (HOOKS.equals(call.owner)) {
                        require("nativeSneakSlowdown".equals(call.name), "Only the session selector is replaced for headless execution");
                        call.owner = SELECTOR;
                    }
                }
            }
            target.methods.add(handler);
        }
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        target.accept(writer);
        return new NativeCopyLoader().define(writer.toByteArray());
    }

    private static String flatten(Object value) {
        if (value == null) return "";
        if (value instanceof AnnotationNode) return flatten(((AnnotationNode) value).values);
        if (value instanceof List) {
            StringBuilder output = new StringBuilder();
            for (Object item : (List<?>) value) output.append(flatten(item)).append(", ");
            return output.toString();
        }
        return String.valueOf(value);
    }

    private static ClassNode readClass(String name) throws Exception {
        InputStream input = ViaInputTimingCheck.class.getClassLoader().getResourceAsStream(name + ".class");
        if (input == null) throw new AssertionError("Missing class resource " + name);
        try {
            ByteArrayOutputStream buffer = new ByteArrayOutputStream();
            byte[] chunk = new byte[4096];
            int count;
            while ((count = input.read(chunk)) >= 0) buffer.write(chunk, 0, count);
            ClassNode node = new ClassNode();
            new ClassReader(buffer.toByteArray()).accept(node, 0);
            return node;
        } finally { input.close(); }
    }

    private static MethodNode method(ClassNode owner, String name, String descriptor) {
        for (Object value : owner.methods) {
            MethodNode method = (MethodNode) value;
            if (name.equals(method.name) && descriptor.equals(method.desc)) return method;
        }
        throw new AssertionError("Missing method " + owner.name + "." + name + descriptor);
    }

    private static void require(boolean value, String message) {
        assertions++;
        if (!value) throw new AssertionError(message);
    }

    public static final class Selector {
        static boolean modern;
        static MovementInput lastInstance;
        static boolean previous;
        static boolean current;
        public static boolean nativeSneakSlowdown(MovementInput input, boolean previousSneak, boolean currentSneak) {
            lastInstance = input;
            previous = previousSneak;
            current = currentSneak;
            return modern ? previousSneak : currentSneak;
        }
    }

    private static final class NativeCopyLoader extends ClassLoader {
        NativeCopyLoader() { super(ViaInputTimingCheck.class.getClassLoader()); }
        Class<?> define(byte[] bytes) { return defineClass(TARGET.replace('/', '.'), bytes, 0, bytes.length); }
    }

    private static final class Fixture {
        final MovementInput input;
        final KeyBinding[] key = new KeyBinding[6];
        Fixture(Constructor<?> patched) throws Exception {
            Field field = Unsafe.class.getDeclaredField("theUnsafe");
            field.setAccessible(true);
            GameSettings settings = (GameSettings) ((Unsafe) field.get(null)).allocateInstance(GameSettings.class);
            String[] names = {"keyBindForward", "keyBindBack", "keyBindLeft", "keyBindRight", "keyBindJump", "keyBindSneak"};
            for (int index = 0; index < key.length; index++) {
                key[index] = new KeyBinding("test.input." + index, nextKeyCode++, "test");
                GameSettings.class.getField(names[index]).set(settings, key[index]);
            }
            input = patched == null ? new MovementInputFromOptions(settings) : (MovementInput) patched.newInstance(settings);
        }
        void keys(float strafe, float forward, boolean jump, boolean sneak) {
            boolean[] pressed = {forward > 0, forward < 0, strafe > 0, strafe < 0, jump, sneak};
            for (int index = 0; index < key.length; index++) KeyBinding.setKeyBindState(key[index].getKeyCode(), pressed[index]);
        }
    }
}
