package xyz.daikirai.via.modern;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

import java.io.InputStream;
import java.security.Permission;
import java.util.ArrayList;
import java.util.List;

/** Offline support geometry and exact native injection-target checks. No Minecraft world is loaded. */
public final class ViaEdgeCollisionCheck {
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
            nativeInjectionTargets();
            supportGuards();
            footGeometry();
            modernAndLegacyLoopsAgreeAtStepBoundary();
            lilyJumpAndDescent();
            platformAndCornerReplay();
            System.out.println("PASS ViaEdgeCollisionCheck (" + assertions + " assertions; no sockets opened)");
        } finally { System.setSecurityManager(previous); }
    }

    private static void nativeInjectionTargets() throws Exception {
        InputStream stream = ViaEdgeCollisionCheck.class.getClassLoader().getResourceAsStream("net/minecraft/entity/Entity.class");
        require(stream != null, "Native Entity bytecode is present");
        ClassNode owner = new ClassNode();
        try { new ClassReader(stream).accept(owner, 0); } finally { stream.close(); }
        MethodNode move = null;
        for (Object value : owner.methods) {
            MethodNode method = (MethodNode) value;
            if (method.name.equals("moveEntity") && method.desc.equals("(DDD)V")) move = method;
        }
        require(move != null, "Exact native moveEntity(DDD)V target exists");
        FieldInsnNode firstGround = null;
        List<MethodInsnNode> queries = new ArrayList<MethodInsnNode>();
        for (AbstractInsnNode insn = move.instructions.getFirst(); insn != null; insn = insn.getNext()) {
            if (firstGround == null && insn instanceof FieldInsnNode) {
                FieldInsnNode field = (FieldInsnNode) insn;
                if (field.getOpcode() == Opcodes.GETFIELD && field.name.equals("onGround") && field.desc.equals("Z")) firstGround = field;
            }
            if (insn instanceof MethodInsnNode) {
                MethodInsnNode call = (MethodInsnNode) insn;
                if (call.owner.equals("net/minecraft/world/World") && call.name.equals("getCollidingBoundingBoxes")
                        && call.desc.equals("(Lnet/minecraft/entity/Entity;Lnet/minecraft/util/AxisAlignedBB;)Ljava/util/List;")) queries.add(call);
            }
        }
        require(firstGround != null && firstGround.owner.equals("net/minecraft/entity/Entity"), "First onGround getter has the exact redirect owner");
        boolean foundSneak = false;
        for (AbstractInsnNode insn = firstGround; insn != null && insn != queries.get(0); insn = insn.getNext()) {
            if (insn instanceof MethodInsnNode && ((MethodInsnNode) insn).name.equals("isSneaking")) foundSneak = true;
        }
        require(foundSneak, "First onGround belongs to the sneak-edge guard");
        require(queries.size() > 3, "Main collision and stepping queries follow the three edge probes");
        for (int index = 0; index < 3; index++) {
            MethodInsnNode query = queries.get(index);
            AbstractInsnNode offset = previousCode(query);
            require(offset instanceof MethodInsnNode && ((MethodInsnNode) offset).name.equals("offset"), "Edge probe " + index + " follows AABB.offset");
            AbstractInsnNode z = previousCode(offset);
            AbstractInsnNode y = previousCode(z);
            AbstractInsnNode x = previousCode(y);
            require(y instanceof LdcInsnNode && Double.valueOf(-1.0D).equals(((LdcInsnNode) y).cst), "Only edge probe " + index + " uses the native -1 depth");
            if (index == 0 || index == 2) require(isDoubleLocal(x, 1), "X edge probe captures the live native D1 local");
            else require(x.getOpcode() == Opcodes.DCONST_0, "Z-only edge probe has zero X");
            if (index == 1 || index == 2) require(isDoubleLocal(z, 5), "Z edge probe captures the live native D5 local");
            else require(z.getOpcode() == Opcodes.DCONST_0, "X-only edge probe has zero Z");
        }
        AbstractInsnNode mainBox = previousCode(queries.get(3));
        require(mainBox instanceof MethodInsnNode && ((MethodInsnNode) mainBox).name.equals("addCoord"), "Fourth query is the main swept collision box and is not redirected");
    }

    private static AbstractInsnNode previousCode(AbstractInsnNode insn) {
        do { insn = insn.getPrevious(); } while (insn != null && insn.getOpcode() < 0);
        return insn;
    }

    private static boolean isDoubleLocal(AbstractInsnNode insn, int local) {
        return insn instanceof VarInsnNode && insn.getOpcode() == Opcodes.DLOAD && ((VarInsnNode) insn).var == local;
    }

    private static void supportGuards() {
        require(!ViaModernEdgeCollision.shouldClip(false, 0.42D, true, 0.0D, 0.6D, false), "Ascending jump must bypass edge clipping even while native onGround is still true");
        require(!ViaModernEdgeCollision.needsSupportProbe(false, 0.42D, true, 0.0D, 0.6D), "Ascending jump performs no support query");
        require(!ViaModernEdgeCollision.shouldClip(true, -0.1D, true, 0.0D, 0.6D, false), "Creative flight bypasses edge clipping");
        require(ViaModernEdgeCollision.shouldClip(false, -0.1D, true, 0.0D, 0.6D, true), "Grounded player retains edge guard without a preliminary query");
        require(!ViaModernEdgeCollision.needsSupportProbe(false, -0.1D, true, 0.0D, 0.6D), "Ground support is short-circuited");
        require(ViaModernEdgeCollision.needsSupportProbe(false, -0.075D, false, 0.1D, 0.6D), "Nearby descending player checks remaining support depth");
        require(ViaModernEdgeCollision.shouldClip(false, -0.075D, false, 0.1D, 0.6D, false), "Nearby supported descent enables edge clipping");
        require(!ViaModernEdgeCollision.shouldClip(false, -0.075D, false, 0.1D, 0.6D, true), "Nearby unsupported descent stays airborne");
        require(!ViaModernEdgeCollision.shouldClip(false, -0.1D, false, 0.6D, 0.6D, false), "Fall-distance equality does not enable the guard");
        require(!ViaModernEdgeCollision.needsSupportProbe(false, -0.1D, false, 0.61D, 0.6D), "Long descent performs no support query");
    }

    private static void footGeometry() {
        double[] box = ViaModernEdgeCollision.footBox(10.0D, 5.09375D, 20.0D, 10.6D, 20.6D, 0.125D, -0.25D, 0.6D);
        double[] expected = {10.1250001D, 4.4937499D, 19.7500001D, 10.7249999D, 5.09375D, 20.3499999D};
        for (int i = 0; i < 6; i++) near(box[i], expected[i], 1.0E-14D, "Modern foot probe coordinate " + i);
        near(box[4] - box[1], 0.6000001D, 1.0E-14D, "Probe is a thin support column, not the shifted 1.8-high body");
    }

    private static void modernAndLegacyLoopsAgreeAtStepBoundary() {
        double[] speeds = {-0.3D, -0.1D, -Math.nextUp(0.05D), -0.05D, -Math.nextDown(0.05D), -0.001D,
                0.0D, 0.001D, Math.nextDown(0.05D), 0.05D, Math.nextUp(0.05D), 0.1D, 0.3D};
        Box empty = new Box(20.0D, -2.0D, 20.0D, 21.0D, 0.0D, 21.0D);
        Probe unsupported = new Probe(new Box(0.0D, 1.0D, 0.0D, 0.6D, 2.8D, 0.6D), new Box[]{empty}, true);
        for (double x : speeds) for (double z : speeds) {
            double[] oldLoop = legacyLoop(x, z, unsupported);
            double[] modernLoop = modernLoop(x, z, unsupported);
            near(oldLoop[0], modernLoop[0], 0.0D, "Native .05 loop and modern abs<=.05 have equal X result");
            near(oldLoop[1], modernLoop[1], 0.0D, "Native .05 loop and modern abs<=.05 have equal Z result");
            require(oldLoop[0] == 0.0D && oldLoop[1] == 0.0D, "Unsupported edge converges to rest");
        }
    }

    private static void lilyJumpAndDescent() {
        Box lily = new Box(0.0625D, 0.0D, 0.0625D, 0.9375D, 0.09375D, 0.9375D);
        Box grounded = playerBox(1.2D, 0.09375D, 0.5D);
        double[] legacyJump = replay(false, false, true, true, 0.0D, 0.6D, 0.08D, 0.42D, 0.0D, grounded, new Box[]{lily});
        double[] modernJump = replay(true, false, true, true, 0.0D, 0.6D, 0.08D, 0.42D, 0.0D, grounded, new Box[]{lily});
        near(legacyJump[0], 0.03D, 1.0E-14D, "Native first jump still clips against the old onGround flag");
        near(modernJump[0], 0.08D, 0.0D, "Modern upward jump preserves its horizontal motion");
        Box falling = playerBox(1.2D, 0.29375D, 0.5D);
        double[] legacyDescent = replay(false, false, false, true, 0.1D, 0.6D, 0.08D, -0.075D, 0.0D, falling, new Box[]{lily});
        double[] modernDescent = replay(true, false, false, true, 0.1D, 0.6D, 0.08D, -0.075D, 0.0D, falling, new Box[]{lily});
        near(legacyDescent[0], 0.08D, 0.0D, "Native airborne descent has no edge guard");
        near(modernDescent[0], 0.03D, 1.0E-14D, "Modern nearby descent retains the lily-edge support guard");
        double[] released = replay(true, false, false, false, 0.1D, 0.6D, 0.08D, -0.075D, 0.0D, falling, new Box[]{lily});
        near(released[0], 0.08D, 0.0D, "Releasing shift restores full horizontal motion");
        System.out.println("LILY ascending legacy .03 vs modern .08; nearby descending legacy .08 vs modern .03");
    }

    private static void platformAndCornerReplay() {
        Box platform = new Box(0.0D, 0.0D, 0.0D, 1.0D, 1.0D, 1.0D);
        double[] centers = {0.2D, 0.5D, 0.9D, 1.2D};
        double[] speeds = {-0.2D, -0.08D, -0.05D, 0.0D, 0.05D, 0.08D, 0.2D};
        for (double cx : centers) for (double cz : centers) for (double dx : speeds) for (double dz : speeds) {
            Box body = playerBox(cx, 1.0D, cz);
            Probe probe = new Probe(body, new Box[]{platform}, true);
            double[] nativeLoops = legacyLoop(dx, dz, probe);
            double[] officialLoops = modernLoop(dx, dz, probe);
            near(nativeLoops[0], officialLoops[0], 1.0E-14D, "Existing native loops reproduce modern platform/corner X");
            near(nativeLoops[1], officialLoops[1], 1.0E-14D, "Existing native loops reproduce modern platform/corner Z");
            double[] actual = replay(true, false, true, true, 0.0D, 0.6D, dx, 0.0D, dz, body, new Box[]{platform});
            near(actual[0], officialLoops[0], 1.0E-14D, "Hooked grounded platform replay matches modern oracle X");
            near(actual[1], officialLoops[1], 1.0E-14D, "Hooked grounded platform replay matches modern oracle Z");
            double[] inactive = replay(false, false, true, false, 0.0D, 0.6D, dx, 0.0D, dz, body, new Box[]{platform});
            near(inactive[0], dx, 0.0D, "Non-sneaking path leaves X unchanged");
            near(inactive[1], dz, 0.0D, "Non-sneaking path leaves Z unchanged");
        }
        // A lower shelf .8 below the feet incorrectly counts as support for the old -1 body query.
        Box upper = new Box(0.0D, 0.0D, 0.0D, 1.0D, 1.0D, 1.0D);
        Box lower = new Box(1.0D, -1.0D, 0.0D, 3.0D, 0.2D, 1.0D);
        Box body = playerBox(1.25D, 1.0D, 0.5D);
        double[] old = replay(false, false, true, true, 0.0D, 0.6D, 0.1D, 0.0D, 0.0D, body, new Box[]{upper, lower});
        double[] modern = replay(true, false, true, true, 0.0D, 0.6D, 0.1D, 0.0D, 0.0D, body, new Box[]{upper, lower});
        near(old[0], 0.1D, 0.0D, "Old whole-body probe accepts a shelf below step depth");
        near(modern[0], 0.0D, 1.0E-14D, "Modern support column rejects the lower shelf");
    }

    private static double[] replay(boolean modern, boolean flying, boolean onGround, boolean shift,
                                    double fall, double step, double x, double y, double z, Box body, Box[] blocks) {
        Probe probe = new Probe(body, blocks, modern);
        boolean flag = onGround;
        if (modern) {
            boolean clear = true;
            if (ViaModernEdgeCollision.needsSupportProbe(flying, y, onGround, fall, step)) clear = probe.clear(0.0D, 0.0D, step - fall);
            flag = ViaModernEdgeCollision.shouldClip(flying, y, onGround, fall, step, clear);
        }
        probe.depth = step;
        return flag && shift ? legacyLoop(x, z, probe) : new double[]{x, z};
    }

    /** The existing 1.8 loops, left intact in production. */
    private static double[] legacyLoop(double x, double z, Probe probe) {
        int guard = 0;
        while (x != 0.0D && probe.clear(x, 0.0D, probe.depth)) { x = legacyStep(x); require(++guard < 100, "X loop terminates"); }
        while (z != 0.0D && probe.clear(0.0D, z, probe.depth)) { z = legacyStep(z); require(++guard < 200, "Z loop terminates"); }
        while (x != 0.0D && z != 0.0D && probe.clear(x, z, probe.depth)) { x = legacyStep(x); z = legacyStep(z); require(++guard < 300, "Corner loop terminates"); }
        return new double[]{x, z};
    }

    private static double legacyStep(double value) {
        if (value < 0.05D && value >= -0.05D) return 0.0D;
        return value > 0.0D ? value - 0.05D : value + 0.05D;
    }

    /** Independent transcription of official 26.3 Player.maybeBackOffFromEdge's sign/abs loops. */
    private static double[] modernLoop(double x, double z, Probe probe) {
        double stepX = Math.signum(x) * 0.05D, stepZ = Math.signum(z) * 0.05D;
        while (x != 0.0D && probe.clear(x, 0.0D, probe.depth)) x = Math.abs(x) <= 0.05D ? 0.0D : x - stepX;
        while (z != 0.0D && probe.clear(0.0D, z, probe.depth)) z = Math.abs(z) <= 0.05D ? 0.0D : z - stepZ;
        while (x != 0.0D && z != 0.0D && probe.clear(x, z, probe.depth)) {
            x = Math.abs(x) <= 0.05D ? 0.0D : x - stepX;
            z = Math.abs(z) <= 0.05D ? 0.0D : z - stepZ;
        }
        return new double[]{x, z};
    }

    private static Box playerBox(double x, double feet, double z) { return new Box(x - 0.3D, feet, z - 0.3D, x + 0.3D, feet + 1.8D, z + 0.3D); }

    private static final class Probe {
        final Box body;
        final Box[] blocks;
        final boolean modern;
        double depth = 0.6D;
        Probe(Box body, Box[] blocks, boolean modern) { this.body = body; this.blocks = blocks; this.modern = modern; }
        boolean clear(double x, double z, double depth) {
            Box query;
            if (modern) {
                double[] box = ViaModernEdgeCollision.footBox(body.x0, body.y0, body.z0, body.x1, body.z1, x, z, depth);
                query = new Box(box[0], box[1], box[2], box[3], box[4], box[5]);
            } else query = new Box(body.x0 + x, body.y0 - 1.0D, body.z0 + z, body.x1 + x, body.y1 - 1.0D, body.z1 + z);
            for (Box block : blocks) if (query.intersects(block)) return false;
            return true;
        }
    }

    private static final class Box {
        final double x0, y0, z0, x1, y1, z1;
        Box(double x0, double y0, double z0, double x1, double y1, double z1) { this.x0=x0; this.y0=y0; this.z0=z0; this.x1=x1; this.y1=y1; this.z1=z1; }
        boolean intersects(Box other) { return other.x1 > x0 && other.x0 < x1 && other.y1 > y0 && other.y0 < y1 && other.z1 > z0 && other.z0 < z1; }
    }

    private static void near(double actual, double expected, double epsilon, String message) { require(Math.abs(actual - expected) <= epsilon, message + ": " + actual + " vs " + expected); }
    private static void require(boolean condition, String message) { assertions++; if (!condition) throw new AssertionError(message); }
}
