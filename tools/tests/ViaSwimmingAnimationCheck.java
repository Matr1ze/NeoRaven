package xyz.daikirai.via.modern;

import java.io.*;
import java.lang.reflect.*;
import java.util.*;
import java.util.zip.*;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;

/** Executes the official 26.3 swim-progress, joint-cycle, and renderer-body bytecode offline. */
public final class ViaSwimmingAnimationCheck implements Opcodes {
    private static int assertions;
    private static final String ROOT = "xyz/daikirai/via/modern/ViaSwimmingAnimationCheck$";
    private static final String ORACLE = "xyz/daikirai/via/modern/SwimmingAnimationOracle";

    public static void main(String[] args) throws Exception {
        Class<?> oracle = oracle(args[0]);
        progress(oracle); joints(oracle); body(oracle);
        System.out.println("PASS ViaSwimmingAnimationCheck (" + assertions
                + " assertions; actual official 26.3 swimming bytecode; no OpenGL or sockets)");
    }
    private static void progress(Class<?> oracle) throws Exception {
        Body expected = (Body)oracle.newInstance();
        Method tick = oracle.getMethod("updateSwimAmount"), read = oracle.getMethod("getSwimAmount", float.class);
        ViaSwimmingAnimation actual = new ViaSwimmingAnimation();
        for (int index = 0; index < 1200; index++) {
            expected.swimming = index % 53 > 18;
            tick.invoke(expected); actual.tick(expected.swimming);
            for (float partial : new float[] {0F, .25F, .5F, .999F, 1F})
                equal((Float)read.invoke(expected, partial), actual.amount(partial), "Official .09 tick transition");
        }
    }
    private static void joints(Class<?> oracle) throws Exception {
        Method swim = oracle.getMethod("setupSwimAnimation", State.class, float.class, float.class);
        Body expected = (Body)oracle.newInstance();
        Random random = new Random(2631127L);
        for (int index = 0; index < 4000; index++) {
            State state = new State();
            state.isFallFlying = index % 8 == 0; state.isUsingItem = index % 11 == 0;
            state.mainArm = index % 2 == 0 ? Arm.RIGHT : Arm.LEFT;
            state.currentSwing = index % 5 == 0 ? new Swing(index % 3 == 0 ? Hand.MAIN_HAND : Hand.OFF_HAND) : null;
            state.rightArmPose = index % 7 == 0 ? ArmPose.SPEAR : ArmPose.EMPTY;
            state.leftArmPose = index % 13 == 0 ? ArmPose.SPEAR : ArmPose.EMPTY;
            ViaSwimmingAnimation.Pose actual = new ViaSwimmingAnimation.Pose();
            for (String name : new String[] {"head", "rightArm", "leftArm", "rightLeg", "leftLeg"}) {
                ViaSwimmingAnimation.Part expectedPart = (ViaSwimmingAnimation.Part)Body.class.getField(name).get(expected);
                ViaSwimmingAnimation.Part actualPart = (ViaSwimmingAnimation.Part)ViaSwimmingAnimation.Pose.class.getField(name).get(actual);
                expectedPart.xRot = actualPart.xRot = random.nextFloat() * 12F - 6F;
                expectedPart.yRot = actualPart.yRot = random.nextFloat() * 12F - 6F;
                expectedPart.zRot = actualPart.zRot = random.nextFloat() * 12F - 6F;
            }
            float walk = index < 6 ? new float[] {0F, 13.999F, 14F, 21.999F, 22F, 25.999F}[index]
                    : random.nextFloat() * 520F;
            float amount = random.nextFloat();
            swim.invoke(expected, state, walk, amount);
            Arm swinging = state.currentSwing == null ? null : state.currentSwing.hand().asArm(state.mainArm);
            ViaSwimmingAnimation.pose(actual, walk, amount, state.isFallFlying, state.isUsingItem,
                    state.rightArmPose == ArmPose.SPEAR || swinging == Arm.RIGHT,
                    state.leftArmPose == ArmPose.SPEAR || swinging == Arm.LEFT);
            for (String name : new String[] {"head", "rightArm", "leftArm", "rightLeg", "leftLeg"}) {
                ViaSwimmingAnimation.Part expectedPart = (ViaSwimmingAnimation.Part)Body.class.getField(name).get(expected);
                ViaSwimmingAnimation.Part actualPart = (ViaSwimmingAnimation.Part)ViaSwimmingAnimation.Pose.class.getField(name).get(actual);
                equal(expectedPart.xRot, actualPart.xRot, "Official " + name + " pitch");
                equal(expectedPart.yRot, actualPart.yRot, "Official " + name + " yaw");
                equal(expectedPart.zRot, actualPart.zRot, "Official " + name + " roll");
            }
        }
    }
    private static void body(Class<?> oracle) throws Exception {
        Body expected = (Body)oracle.newInstance();
        Method rotate = oracle.getMethod("setupRotations", RenderState.class, Stack.class, float.class, float.class);
        for (int index = 0; index < 1200; index++) {
            RenderState state = new RenderState();
            state.swimAmount = index % 101 / 100F; state.xRot = index % 181 - 90F;
            state.isInWater = index % 2 == 0; state.isVisuallySwimming = index % 3 != 0;
            Stack stack = new Stack(); rotate.invoke(expected, state, stack, 0F, 0F);
            equal(ViaSwimmingAnimation.bodyPitch(state.swimAmount, state.xRot, state.isInWater), stack.pitch,
                    "Official renderer rotates the swim body by interpolated amount and view pitch");
            boolean translated = state.swimAmount > 0F && state.isVisuallySwimming;
            require(stack.translated == translated, "Body translation only for the actual swimming pose");
            if (translated) { equal(0F, stack.x, "Swim body X"); equal(-1F, stack.y, "Swim body Y"); equal(.3F, stack.z, "Swim body Z"); }
        }
    }
    private static Class<?> oracle(String path) throws Exception {
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_FRAMES | ClassWriter.COMPUTE_MAXS);
        writer.visit(V1_8, ACC_PUBLIC, ORACLE, null, ROOT + "Body", null);
        MethodVisitor init = writer.visitMethod(ACC_PUBLIC, "<init>", "()V", null, null);
        init.visitCode(); init.visitVarInsn(ALOAD, 0); init.visitMethodInsn(INVOKESPECIAL, ROOT + "Body", "<init>", "()V", false);
        init.visitInsn(RETURN); init.visitMaxs(0, 0); init.visitEnd();
        String[][] requests = {
                {"net/minecraft/world/entity/LivingEntity", "updateSwimAmount"},
                {"net/minecraft/world/entity/LivingEntity", "getSwimAmount"},
                {"net/minecraft/client/model/HumanoidModel", "setupSwimAnimation"},
                {"net/minecraft/client/model/HumanoidModel", "quadraticArmUpdate"},
                {"net/minecraft/client/renderer/entity/player/AvatarRenderer", "setupRotations"}
        };
        for (String[] request : requests) {
            ClassNode source = official(path, request[0]);
            MethodNode method = null;
            for (Object entry : source.methods) {
                MethodNode candidate = (MethodNode)entry;
                if (candidate.name.equals(request[1]) && (request[1].equals("setupRotations")
                        ? candidate.desc.contains("AvatarRenderState") : true)) { method = candidate; break; }
            }
            if (method == null) throw new AssertionError("Missing official " + Arrays.toString(request));
            method.access = ACC_PUBLIC; method.desc = remap(method.desc); method.signature = null;
            for (AbstractInsnNode instruction : method.instructions.toArray()) {
                if (instruction instanceof FieldInsnNode) {
                    FieldInsnNode field = (FieldInsnNode)instruction;
                    field.owner = owner(field.owner); field.desc = remap(field.desc);
                } else if (instruction instanceof MethodInsnNode) {
                    MethodInsnNode call = (MethodInsnNode)instruction;
                    call.owner = call.owner.equals("net/minecraft/client/model/HumanoidModel")
                            && call.name.equals("quadraticArmUpdate") ? ORACLE : owner(call.owner);
                    call.desc = remap(call.desc);
                } else if (instruction instanceof TypeInsnNode) {
                    TypeInsnNode type = (TypeInsnNode)instruction; type.desc = owner(type.desc);
                }
            }
            method.accept(writer);
        }
        writer.visitEnd(); return new Loader().define(writer.toByteArray());
    }
    private static String owner(String name) {
        if (name.equals("net/minecraft/world/entity/LivingEntity") || name.equals("net/minecraft/client/model/HumanoidModel")
                || name.equals("net/minecraft/client/renderer/entity/LivingEntityRenderer")) return ROOT + "Body";
        if (name.equals("net/minecraft/client/renderer/entity/state/HumanoidRenderState")) return ROOT + "State";
        if (name.equals("net/minecraft/client/renderer/entity/state/AvatarRenderState") || name.equals("net/minecraft/client/renderer/entity/state/LivingEntityRenderState")) return ROOT + "RenderState";
        if (name.equals("net/minecraft/client/model/geom/ModelPart")) return "xyz/daikirai/via/modern/ViaSwimmingAnimation$Part";
        if (name.equals("net/minecraft/client/model/HumanoidModel$ArmPose")) return ROOT + "ArmPose";
        if (name.equals("net/minecraft/world/entity/LivingEntity$SwingDescription")) return ROOT + "Swing";
        if (name.equals("net/minecraft/world/InteractionHand")) return ROOT + "Hand";
        if (name.equals("net/minecraft/world/entity/HumanoidArm")) return ROOT + "Arm";
        if (name.equals("com/mojang/blaze3d/vertex/PoseStack")) return ROOT + "Stack";
        if (name.equals("com/mojang/math/Axis")) return ROOT + "Axis";
        if (name.equals("net/minecraft/util/Mth")) return "xyz/daikirai/via/modern/ViaSwimmingAnimation";
        return name;
    }
    private static String remap(String descriptor) {
        String[] types = {"net/minecraft/world/entity/LivingEntity", "net/minecraft/client/model/HumanoidModel",
                "net/minecraft/client/renderer/entity/state/HumanoidRenderState", "net/minecraft/client/renderer/entity/state/AvatarRenderState", "net/minecraft/client/renderer/entity/state/LivingEntityRenderState",
                "net/minecraft/client/model/geom/ModelPart", "net/minecraft/world/entity/LivingEntity$SwingDescription",
                "net/minecraft/client/model/HumanoidModel$ArmPose", "net/minecraft/world/InteractionHand", "net/minecraft/world/entity/HumanoidArm",
                "com/mojang/blaze3d/vertex/PoseStack", "com/mojang/math/Axis"};
        for (String type : types) descriptor = descriptor.replace("L" + type + ";", "L" + owner(type) + ";");
        return descriptor;
    }
    private static ClassNode official(String path, String name) throws Exception {
        try (ZipFile zip = new ZipFile(path); InputStream input = zip.getInputStream(zip.getEntry(name + ".class"))) {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream(); byte[] buffer = new byte[8192]; int count;
            while ((count = input.read(buffer)) != -1) bytes.write(buffer, 0, count);
            byte[] data = bytes.toByteArray(); data[6] = 0; data[7] = 52;
            ClassNode node = new ClassNode(); new ClassReader(data).accept(node, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES); return node;
        }
    }
    public static class Body {
        public float swimAmount, swimAmountO; public boolean swimming;
        public final ViaSwimmingAnimation.Part head = new ViaSwimmingAnimation.Part();
        public final ViaSwimmingAnimation.Part leftArm = new ViaSwimmingAnimation.Part(), rightArm = new ViaSwimmingAnimation.Part();
        public final ViaSwimmingAnimation.Part leftLeg = new ViaSwimmingAnimation.Part(), rightLeg = new ViaSwimmingAnimation.Part();
        public boolean isVisuallySwimming() { return swimming; }
        protected void setupRotations(RenderState state, Stack stack, float yaw, float partial) { }
    }
    public static final class State {
        public boolean isFallFlying, isUsingItem;
        public Swing currentSwing; public Arm mainArm; public ArmPose leftArmPose, rightArmPose;
    }
    public static final class RenderState {
        public boolean isFallFlying, isAutoSpinAttack, shouldApplyFlyingYRot, isInWater, isVisuallySwimming;
        public float swimAmount, xRot, flyingYRot;
        public float fallFlyingScale() { return 1F; }
    }
    public static final class Stack {
        public float pitch, x, y, z; public boolean translated;
        public void rotateDegrees(Axis axis, float value) { if (axis == Axis.XP) pitch = value; }
        public void rotate(Axis axis, float value) { }
        public void translate(float x, float y, float z) { translated = true; this.x = x; this.y = y; this.z = z; }
    }
    public enum Axis { XP, YP }
    public enum Arm { LEFT, RIGHT }
    public enum ArmPose { EMPTY, SPEAR }
    public enum Hand {
        MAIN_HAND, OFF_HAND;
        public Arm asArm(Arm main) { return this == MAIN_HAND ? main : main == Arm.RIGHT ? Arm.LEFT : Arm.RIGHT; }
    }
    public static final class Swing {
        private final Hand hand; public Swing(Hand hand) { this.hand = hand; }
        public Hand hand() { return hand; }
    }
    private static void equal(float expected, float actual, String message) {
        require(Float.floatToIntBits(expected) == Float.floatToIntBits(actual), message + ": " + expected + " != " + actual);
    }
    private static void require(boolean success, String message) { assertions++; if (!success) throw new AssertionError(message); }
    private static final class Loader extends ClassLoader { Class<?> define(byte[] bytes) { return defineClass(null, bytes, 0, bytes.length); } }
}
