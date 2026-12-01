package xyz.daikirai.via.modern;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.LabelNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

import java.io.InputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.security.Permission;
import java.util.IdentityHashMap;
import java.util.Map;

/** Numerical physics checks, including an oracle copied from the actual 1.8 bytecode. */
public final class ViaMovementPhysicsCheck {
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
            NativeOracle nativeOracle = nativeOracle();
            legacyAndVersionBoundaries(nativeOracle);
            horizontalVectorBoundaries();
            nearCardinalWalking(nativeOracle);
            jumpApexReplay(nativeOracle);
            inputReleaseReplay(nativeOracle);
            System.out.println("PASS ViaMovementPhysicsCheck (" + assertions + " assertions; no sockets opened)");
        } finally {
            System.setSecurityManager(previous);
        }
    }

    private static void legacyAndVersionBoundaries(NativeOracle oracle) throws Exception {
        double[] values = {-0.006D, -0.005D, -0.004999D, -0.003D, -0.002999D, -0.0D,
                0.0D, 0.002999D, 0.003D, 0.004999D, 0.005D, 0.006D};
        require(ViaModernMovementPhysics.threshold(0, 0.005D) == 0.005D, "Legacy threshold unchanged");
        require(ViaModernMovementPhysics.threshold(1, 0.005D) == 0.003D, "1.9 through 1.21.4 use .003 per axis");
        require(ViaModernMovementPhysics.threshold(2, 0.005D) == 0.0D, "Vector path disables the subsequent per-axis clear");
        require(ViaModernMovementPhysics.threshold(-1, 0.005D) == 0.005D, "Unknown mode preserves native behavior");
        for (double x : values) for (double y : values) for (double z : values) {
            double[] actual = oracle.apply(x, y, z);
            double[] legacy = apply(0, x, y, z);
            for (int axis = 0; axis < 3; axis++) {
                require(Double.doubleToLongBits(actual[axis]) == Double.doubleToLongBits(legacy[axis]),
                        "Inactive path matches the actual native bytecode, axis=" + axis);
            }
            double[] modern = apply(1, x, y, z);
            require(modern[0] == (Math.abs(x) < 0.003D ? 0.0D : x), "1.9 horizontal x boundary");
            require(modern[1] == (Math.abs(y) < 0.003D ? 0.0D : y), "1.9 vertical boundary");
            require(modern[2] == (Math.abs(z) < 0.003D ? 0.0D : z), "1.9 horizontal z boundary");
        }
    }

    private static void horizontalVectorBoundaries() {
        // Two components individually below .003 may still form a vector above .003.
        double[] diagonal = apply(2, 0.0025D, 0.0030162615090425808D, -0.0025D);
        require(diagonal[0] == 0.0025D && diagonal[2] == -0.0025D, "Modern diagonal momentum must not be cleared per axis");
        require(diagonal[1] == 0.0030162615090425808D, "Jump apex above .003 is preserved");
        double[] oldModern = apply(1, 0.0025D, 0.0D, -0.0025D);
        require(oldModern[0] == 0.0D && oldModern[2] == 0.0D, "Older modern protocols retain the per-axis rule");
        for (double sign : new double[]{-1.0D, 1.0D}) {
            require(!ViaModernMovementPhysics.stopHorizontal(sign * 0.003D, 0.0D), "Exact horizontal boundary is retained");
            require(ViaModernMovementPhysics.stopHorizontal(sign * Math.nextDown(0.003D), 0.0D), "Below horizontal boundary stops");
            require(ViaModernMovementPhysics.stopVertical(sign * 0.003D) == sign * 0.003D, "Exact vertical boundary is retained");
            require(ViaModernMovementPhysics.stopVertical(sign * Math.nextDown(0.003D)) == 0.0D, "Below vertical boundary stops");
        }
        for (int angle = 0; angle < 360; angle++) {
            double radians = Math.toRadians(angle);
            double x = Math.sin(radians) * 0.0029D;
            double z = Math.cos(radians) * 0.0029D;
            require(ViaModernMovementPhysics.stopHorizontal(x, z), "Small vector stops independent of yaw");
            x = Math.sin(radians) * 0.0031D;
            z = Math.cos(radians) * 0.0031D;
            require(!ViaModernMovementPhysics.stopHorizontal(x, z), "Larger vector remains independent of yaw");
        }
    }

    private static void jumpApexReplay(NativeOracle nativeOracle) throws Exception {
        double legacyVelocity = (double) 0.42F;
        double fixedVelocity = legacyVelocity;
        double oracleVelocity = legacyVelocity;
        double legacyY = 0.0D, fixedY = 0.0D, oracleY = 0.0D;
        boolean sawApexDifference = false;
        for (int tick = 0; tick < 12; tick++) {
            if (tick != 0) {
                legacyVelocity = nativeOracle.apply(0.0D, legacyVelocity, 0.0D)[1];
                fixedVelocity = apply(2, 0.0D, fixedVelocity, 0.0D)[1];
                // Independent modern reference: the actual vertical branch compares abs(vy) with .003.
                if (Math.abs(oracleVelocity) < 0.003D) oracleVelocity = 0.0D;
            }
            legacyY += legacyVelocity;
            fixedY += fixedVelocity;
            oracleY += oracleVelocity;
            require(Double.doubleToLongBits(fixedVelocity) == Double.doubleToLongBits(oracleVelocity), "Modern vertical delta at jump tick " + tick);
            require(Double.doubleToLongBits(fixedY) == Double.doubleToLongBits(oracleY), "Modern full jump position at tick " + tick);
            if (tick == 5) {
                require(legacyVelocity == 0.0D, "Actual 1.8 code clears the apex velocity");
                near(fixedVelocity, 0.0030162615090425808D, 1.0E-14D, "Modern apex delta retained");
                near(fixedY - legacyY, fixedVelocity, 1.0E-14D, "Apex mismatch matches the reported .003016 scale");
                sawApexDifference = true;
            }
            legacyVelocity = (legacyVelocity - 0.08D) * (double) 0.98F;
            fixedVelocity = (fixedVelocity - 0.08D) * (double) 0.98F;
            oracleVelocity = (oracleVelocity - 0.08D) * (double) 0.98F;
        }
        require(sawApexDifference, "The full jump traversed the regression point");
        System.out.println("JUMP native apex clears +.003016261509; modern path matches all 12 vertical deltas and positions");
    }

    private static void nearCardinalWalking(NativeOracle oracle) throws Exception {
        // Ordinary forward movement can have a small side component near a cardinal yaw.
        // Its large principal component makes clearing only the small component incorrect.
        for (double principal : new double[]{-0.2D, -0.1D, 0.1D, 0.2D}) {
            for (double minor : new double[]{-0.0049D, -0.004D, -0.002D, 0.002D, 0.004D, 0.0049D}) {
                double[] nativeZ = oracle.apply(minor, 0.0D, principal);
                double[] fixedZ = apply(2, minor, 0.0D, principal);
                require(nativeZ[0] == 0.0D && nativeZ[2] == principal, "Native walking loses a small X component");
                require(fixedZ[0] == minor && fixedZ[2] == principal, "Modern near-cardinal walking retains the entire horizontal vector");
                double[] nativeX = oracle.apply(principal, 0.0D, minor);
                double[] fixedX = apply(2, principal, 0.0D, minor);
                require(nativeX[0] == principal && nativeX[2] == 0.0D, "Native walking loses a small Z component");
                require(fixedX[0] == principal && fixedX[2] == minor, "Modern cardinal rule is invariant under axis exchange");
            }
        }
        System.out.println("WALK native per-axis cutoff loses .002-.0049 beside a .1-.2 principal component; modern vector preserves both");
    }

    private static void inputReleaseReplay(NativeOracle oracle) throws Exception {
        double legacyX = 0.02D, legacyZ = -0.02D, modernX = legacyX, modernZ = legacyZ;
        boolean foundPerAxisDifference = false;
        for (int tick = 0; tick < 12; tick++) {
            double[] legacy = oracle.apply(legacyX, 0.0D, legacyZ);
            double[] modern = apply(2, modernX, 0.0D, modernZ);
            double length = Math.hypot(modernX, modernZ);
            boolean expectedStop = length < 0.003D;
            require(modern[0] == (expectedStop ? 0.0D : modernX), "Released diagonal momentum uses vector magnitude");
            require(modern[2] == (expectedStop ? 0.0D : modernZ), "Both axes stop together");
            if (legacy[0] == 0.0D && modern[0] != 0.0D) foundPerAxisDifference = true;
            legacyX = legacy[0] * (double) (0.6F * 0.91F);
            legacyZ = legacy[2] * (double) (0.6F * 0.91F);
            modernX = modern[0] * (double) (0.6F * 0.91F);
            modernZ = modern[2] * (double) (0.6F * 0.91F);
        }
        require(foundPerAxisDifference, "Release replay reproduces legacy premature horizontal clearing");
    }

    private static double[] apply(int mode, double x, double y, double z) {
        if (mode == 2) {
            if (ViaModernMovementPhysics.stopHorizontal(x, z)) x = z = 0.0D;
            y = ViaModernMovementPhysics.stopVertical(y);
        }
        double threshold = ViaModernMovementPhysics.threshold(mode, 0.005D);
        if (Math.abs(x) < threshold) x = 0.0D;
        if (Math.abs(y) < threshold) y = 0.0D;
        if (Math.abs(z) < threshold) z = 0.0D;
        return new double[]{x, y, z};
    }

    /** Execute the native three-axis filter extracted from the actual target method, without a world. */
    private static NativeOracle nativeOracle() throws Exception {
        InputStream stream = ViaMovementPhysicsCheck.class.getClassLoader().getResourceAsStream("net/minecraft/entity/EntityLivingBase.class");
        require(stream != null, "Native target bytecode is present on the offline classpath");
        ClassNode source = new ClassNode();
        try { new ClassReader(stream).accept(source, 0); } finally { stream.close(); }
        MethodNode living = null;
        for (Object value : source.methods) {
            MethodNode method = (MethodNode) value;
            if (method.name.equals("onLivingUpdate") && method.desc.equals("()V")) living = method;
        }
        require(living != null, "Exact 1.8 onLivingUpdate target exists");
        int cutoffConstants = 0, absCalls = 0;
        AbstractInsnNode firstAbs = null, lastCutoff = null;
        for (AbstractInsnNode insn = living.instructions.getFirst(); insn != null; insn = insn.getNext()) {
            if (insn instanceof LdcInsnNode && Double.valueOf(0.005D).equals(((LdcInsnNode) insn).cst)) { cutoffConstants++; lastCutoff = insn; }
            if (insn instanceof MethodInsnNode) {
                MethodInsnNode call = (MethodInsnNode) insn;
                if (call.owner.equals("java/lang/Math") && call.name.equals("abs") && call.desc.equals("(D)D")) {
                    absCalls++; if (firstAbs == null) firstAbs = insn;
                }
            }
        }
        require(cutoffConstants == 3, "Mixin must target exactly three native .005 constants");
        require(absCalls == 3, "First Math.abs is the native X cutoff, with exactly three axis tests");
        AbstractInsnNode field = firstAbs.getPrevious();
        require(field instanceof FieldInsnNode && ((FieldInsnNode) field).name.equals("motionX"), "Injection anchor reads motionX first");
        AbstractInsnNode begin = field.getPrevious();
        require(begin.getOpcode() == Opcodes.ALOAD, "Native filter starts with this");
        AbstractInsnNode jump = lastCutoff.getNext().getNext();
        require(jump instanceof JumpInsnNode && jump.getOpcode() == Opcodes.IFGE, "Cutoff uses strict less-than");
        LabelNode end = ((JumpInsnNode) jump).label;
        Map<LabelNode, LabelNode> labels = new IdentityHashMap<LabelNode, LabelNode>();
        for (AbstractInsnNode insn = begin; insn != null; insn = insn.getNext()) {
            if (insn instanceof LabelNode) labels.put((LabelNode) insn, new LabelNode());
            if (insn == end) break;
        }
        String type = "xyz/daikirai/via/modern/NativeMotionThresholdOracle";
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_FRAMES | ClassWriter.COMPUTE_MAXS);
        writer.visit(Opcodes.V1_8, Opcodes.ACC_PUBLIC, type, null, "java/lang/Object", null);
        for (String name : new String[]{"motionX", "motionY", "motionZ"}) writer.visitField(Opcodes.ACC_PUBLIC, name, "D", null, null).visitEnd();
        MethodVisitor constructor = writer.visitMethod(Opcodes.ACC_PUBLIC, "<init>", "()V", null, null);
        constructor.visitCode(); constructor.visitVarInsn(Opcodes.ALOAD, 0); constructor.visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false);
        constructor.visitInsn(Opcodes.RETURN); constructor.visitMaxs(0, 0); constructor.visitEnd();
        MethodNode copied = new MethodNode(Opcodes.ACC_PUBLIC, "apply", "()V", null, null);
        for (AbstractInsnNode insn = begin; insn != null; insn = insn.getNext()) {
            if (insn.getType() != AbstractInsnNode.FRAME && insn.getType() != AbstractInsnNode.LINE) {
                AbstractInsnNode clone = insn.clone(labels);
                if (clone instanceof FieldInsnNode) ((FieldInsnNode) clone).owner = type;
                copied.instructions.add(clone);
            }
            if (insn == end) break;
        }
        copied.visitInsn(Opcodes.RETURN); copied.accept(writer); writer.visitEnd();
        final byte[] bytes = writer.toByteArray();
        Class<?> generated = new ClassLoader(ViaMovementPhysicsCheck.class.getClassLoader()) {
            Class<?> define() { return defineClass(null, bytes, 0, bytes.length); }
        }.define();
        return new NativeOracle(generated);
    }

    private static final class NativeOracle {
        final Object instance;
        final Method method;
        final Field x, y, z;
        NativeOracle(Class<?> type) throws Exception {
            instance = type.newInstance(); method = type.getMethod("apply");
            x = type.getField("motionX"); y = type.getField("motionY"); z = type.getField("motionZ");
        }
        double[] apply(double a, double b, double c) throws Exception {
            x.setDouble(instance, a); y.setDouble(instance, b); z.setDouble(instance, c); method.invoke(instance);
            return new double[]{x.getDouble(instance), y.getDouble(instance), z.getDouble(instance)};
        }
    }

    private static void near(double actual, double expected, double tolerance, String message) {
        require(Math.abs(actual - expected) <= tolerance, message + ": " + actual + " vs " + expected);
    }

    private static void require(boolean condition, String message) {
        assertions++;
        if (!condition) throw new AssertionError(message);
    }
}
