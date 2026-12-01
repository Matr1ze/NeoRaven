package xyz.daikirai.via.modern;

import com.google.common.base.Predicate;
import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.minecraft.Vector3d;
import com.viaversion.viaversion.api.type.Types;
import com.viaversion.viaversion.protocols.v26_2to26_3.packet.ServerboundPackets26_3;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityItemFrame;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.projectile.EntityFireball;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.Packet;
import net.minecraft.network.PacketBuffer;
import net.minecraft.network.play.client.C02PacketUseEntity;
import net.minecraft.profiler.Profiler;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import net.minecraft.world.WorldSettings;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
import sun.misc.Unsafe;

import java.io.File;
import java.io.InputStream;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.security.Permission;
import java.util.*;

/** Real native picker/controller, compiled production handlers, and the real 47 -> 26.3 codecs. */
public final class ViaEntityInteractCursorCheck implements Opcodes {
    private static final String TEST = "xyz/daikirai/via/modern/ViaEntityInteractCursorCheck";
    private static final String RENDERER = TEST + "$NativeRenderer";
    private static final String MC = TEST + "$Scene";
    private static final String WORLD = TEST + "$SceneWorld";
    private static final String CONTROLLER = TEST + "$SceneController";
    private static final String NATIVE_CONTROLLER = TEST + "$NativeController";
    private static final String BRIDGE = TEST + "$NativeBridge";
    private static final String MIXIN = "xyz/daikirai/mixin/via/client/MixinEntityRendererInteractionVia";
    private static boolean modern;
    private static UserConnection connection;
    private static Packet<?> recorded;
    private static int assertions;

    public static void main(String[] args) {
        int exit = 0;
        try {
            System.setSecurityManager(new SecurityManager() {
                @Override public void checkPermission(Permission p) { }
                @Override public void checkConnect(String h, int p) { throw new SecurityException("No sockets"); }
                @Override public void checkListen(int p) { throw new SecurityException("No sockets"); }
                @Override public void checkAccept(String h, int p) { throw new SecurityException("No sockets"); }
            });
            Fixture fixture = fixture();
            geometry(fixture);
            ViaClient.load(new File(args[0]), "entity-interact-cursor-replay");
            require(ViaClient.ready(), "Real Via bootstrap succeeds");
            Class<?> type = Class.forName("xyz.daikirai.via.modern.ViaMovementOrderCheck$Fixture");
            Constructor<?> constructor = type.getDeclaredConstructor(); constructor.setAccessible(true);
            Object replay = constructor.newInstance();
            Field user = type.getDeclaredField("user"); user.setAccessible(true);
            Field channel = type.getDeclaredField("channel"); channel.setAccessible(true);
            Method close = type.getDeclaredMethod("close"); close.setAccessible(true);
            try {
                connection = (UserConnection) user.get(replay);
                packets(fixture, (EmbeddedChannel) channel.get(replay));
            } finally { connection = null; close.invoke(replay); }
            System.out.println("Executed full native getMouseOver and isPlayerRightClickingOnEntity with compiled production pick/bridge handlers.");
            System.out.println("Scene, session selector and terminal network sink were substituted; no game or Mixin runtime started.");
            System.out.println("PASS ViaEntityInteractCursorCheck (" + assertions + " assertions; no sockets opened)");
        } catch (Throwable failure) { failure.printStackTrace(); exit = 1; }
        System.exit(exit);
    }

    private static void geometry(Fixture f) throws Exception {
        Body target = body(100, 64, -20);
        f.scene.theWorld.entities.add(target);
        modern = false;
        MovingObjectPosition old = pick(f, new Vec3(100, 65, -22.5), new Vec3(0, 0, 1));
        require(old != null && old.entityHit == target, "Native baseline picks standing target");
        near(old.hitVec.zCoord - target.posZ, -.4000000134, 1E-7, "Native default border reproduces reported +/-0.4 cursor");
        modern = true;
        MovingObjectPosition hit = pick(f, new Vec3(100, 65, -22.5), new Vec3(0, 0, 1));
        require(hit != null && hit.entityHit == target, "Modern central hit remains selected");
        near(hit.hitVec.zCoord - target.posZ, -.3000000119, 1E-7, "Production redirect intersects true player face");
        for (double x : new double[] {-.399, -.35, .35, .399}) {
            modern = false;
            require(entity(pick(f, new Vec3(100 + x, 65, -22.5), new Vec3(0, 0, 1))), "Native padded side was selectable x=" + x);
            modern = true;
            require(!entity(pick(f, new Vec3(100 + x, 65, -22.5), new Vec3(0, 0, 1))), "Modern side outside actual AABB stays a miss x=" + x);
        }
        modern = false;
        require(entity(pick(f, new Vec3(100, 65.85, -22.5), new Vec3(0, 0, 1))), "Native padded top reproduces invalid y>1.8");
        modern = true;
        require(!entity(pick(f, new Vec3(100, 65.85, -22.5), new Vec3(0, 0, 1))), "Modern above actual top stays a miss");
        modern = false;
        require(entity(pick(f, new Vec3(100, 65, -23.35), new Vec3(0, 0, 1))), "Native padding admits true-face distance 3.05");
        modern = true;
        MovingObjectPosition rejected = pick(f, new Vec3(100, 65, -23.35), new Vec3(0, 0, 1));
        require(!entity(rejected), "Unchanged native 3-block distance test rejects true face at 3.05");
        require(entity(pick(f, new Vec3(100, 65, -23.29), new Vec3(0, 0, 1))), "Actual face within 2.99 remains selected");
        f.scene.view.block = new MovingObjectPosition(new Vec3(100, 65, -21.5), EnumFacing.NORTH, new BlockPos(100, 65, -22));
        require(!entity(pick(f, new Vec3(100, 65, -22.5), new Vec3(0, 0, 1))), "Native block obstruction remains authoritative");
        f.scene.view.block = null;
        f.scene.playerController.creative = true;
        require(entity(pick(f, new Vec3(100, 65, -25.5), new Vec3(0, 0, 1))), "Existing native creative reach remains unchanged");
        f.scene.playerController.creative = false;
        for (float value : new float[] {0F, .25F, 1F}) {
            target.border = value;
            near(((Number) f.radius.invoke(f.renderer, target)).doubleValue(), value, 0, "Explicit radius override preserved " + value);
        }
        target.border = .1F;
        modern = false;
        near(((Number) f.radius.invoke(f.renderer, target)).doubleValue(), .1F, 0, "Inactive selector preserves original default");
        modern = true;
        near(((Number) f.radius.invoke(f.renderer, target)).doubleValue(), 0, 0, "Active selector removes default selection padding");
        EntityFireball fireball = (EntityFireball) unsafe().allocateInstance(net.minecraft.entity.projectile.EntityLargeFireball.class);
        EntityItemFrame frame = (EntityItemFrame) unsafe().allocateInstance(EntityItemFrame.class);
        near(fireball.getCollisionBorderSize(), 1F, 0, "Native pickable fireball has official-modern projectile radius 1");
        near(frame.getCollisionBorderSize(), 0F, 0, "Native item frame has official-modern entity radius 0");
        near(((Number) f.radius.invoke(f.renderer, fireball)).doubleValue(), 1F, 0, "Production handler retains actual fireball override");
        near(((Number) f.radius.invoke(f.renderer, frame)).doubleValue(), 0F, 0, "Production handler retains actual item-frame override");
        f.scene.theWorld.entities.clear();
    }

    private static void packets(Fixture f, EmbeddedChannel channel) throws Exception {
        Body target = body(1234.5, 70, -678.25);
        f.scene.theWorld.entities.add(target);
        modern = true;
        for (int axis = 0; axis < 6; axis++) {
            Vec3 eye, look;
            if (axis < 2) { eye = new Vec3(target.posX + (axis == 0 ? -2.5 : 2.5), target.posY + 1, target.posZ); look = new Vec3(axis == 0 ? 1 : -1, 0, 0); }
            else if (axis < 4) { eye = new Vec3(target.posX, target.posY + (axis == 2 ? -2 : 3.8), target.posZ); look = new Vec3(0, axis == 2 ? 1 : -1, 0); }
            else { eye = new Vec3(target.posX, target.posY + 1, target.posZ + (axis == 4 ? -2.5 : 2.5)); look = new Vec3(0, 0, axis == 4 ? 1 : -1); }
            MovingObjectPosition hit = pick(f, eye, look);
            require(entity(hit), "Native full picker selects actual AABB face " + axis);
            recorded = null;
            f.mainInteract.invoke(f.controller, null, target, hit);
            require(recorded instanceof C02PacketUseEntity, "Native controller emits its actual C02 on face " + axis);
            C02PacketUseEntity packet = (C02PacketUseEntity) recorded;
            require(packet.getAction() == C02PacketUseEntity.Action.INTERACT_AT, "Native main hand keeps INTERACT_AT");
            Vec3 relative = packet.getHitVec();
            near(relative.xCoord, hit.hitVec.xCoord - target.posX, 0, "Main relative X subtracts target position once");
            near(relative.yCoord, hit.hitVec.yCoord - target.posY, 0, "Main relative Y subtracts target position once");
            near(relative.zCoord, hit.hitVec.zCoord - target.posZ, 0, "Main relative Z subtracts target position once");
            ByteBuf nativePacket = Unpooled.buffer();
            Types.VAR_INT.writePrimitive(nativePacket, 2);
            packet.writePacketData(new PacketBuffer(nativePacket));
            channel.writeOutbound(nativePacket);
            wire(channel, target.getEntityId(), 0, relative, "main face " + axis);
            require(Boolean.TRUE.equals(f.offInteract.invoke(null, null, target, hit.hitVec)), "Compiled bridge dispatches offhand interaction");
            wire(channel, target.getEntityId(), 1, relative, "offhand face " + axis);
            require(channel.readOutbound() == null, "Each hand sends one modern interaction without generic duplicate");
        }
        modern = false;
        MovingObjectPosition invalid = pick(f, new Vec3(target.posX, target.posY + 1, target.posZ - 2.5), new Vec3(0, 0, 1));
        f.mainInteract.invoke(f.controller, null, target, invalid);
        C02PacketUseEntity packet = (C02PacketUseEntity) recorded;
        ByteBuf nativePacket = Unpooled.buffer(); Types.VAR_INT.writePrimitive(nativePacket, 2);
        packet.writePacketData(new PacketBuffer(nativePacket)); channel.writeOutbound(nativePacket);
        wire(channel, target.getEntityId(), 0, packet.getHitVec(), "legacy padded cursor survives codecs unchanged");
        require(Math.abs(packet.getHitVec().zCoord) > .39, "Baseline proves codec is not the source of old 0.4 cursor");
    }

    private static void wire(EmbeddedChannel channel, int id, int hand, Vec3 expected, String label) throws Exception {
        channel.runPendingTasks(); Object value = channel.readOutbound();
        require(value instanceof ByteBuf, "Actual translated packet exists " + label);
        ByteBuf data = (ByteBuf) value;
        try {
            require(Types.VAR_INT.readPrimitive(data) == ServerboundPackets26_3.INTERACT.getId(), "Official INTERACT id " + label);
            require(Types.VAR_INT.readPrimitive(data) == id, "Exact target id " + label);
            require(Types.VAR_INT.readPrimitive(data) == hand, "Official hand without old action ordinal " + label);
            Vector3d location = Types.LOW_PRECISION_VECTOR.read(data);
            near(location.x(), expected.xCoord, .001, "Real 26.3 X cursor " + label);
            near(location.y(), expected.yCoord, .001, "Real 26.3 Y cursor " + label);
            near(location.z(), expected.zCoord, .001, "Real 26.3 Z cursor " + label);
            require(!data.readBoolean() && !data.isReadable(), "Exactly one sneak flag, no duplicated/trailing payload " + label);
        } finally { data.release(); }
    }

    private static MovingObjectPosition pick(Fixture f, Vec3 eye, Vec3 look) throws Exception {
        f.scene.view.eyes = eye; f.scene.view.look = look;
        f.scene.view.box = new AxisAlignedBB(eye.xCoord - .3, eye.yCoord - 1.62, eye.zCoord - .3,
                eye.xCoord + .3, eye.yCoord + .18, eye.zCoord + .3);
        f.scene.objectMouseOver = null; f.scene.pointedEntity = null;
        f.pick.invoke(f.renderer, 1F);
        return f.scene.objectMouseOver;
    }
    private static boolean entity(MovingObjectPosition hit) { return hit != null && hit.typeOfHit == MovingObjectPosition.MovingObjectType.ENTITY; }
    private static Body body(double x, double y, double z) throws Exception {
        Body body = (Body) unsafe().allocateInstance(Body.class);
        body.posX = x; body.posY = y; body.posZ = z; body.border = .1F;
        body.box = new AxisAlignedBB(x - (double)(.6F / 2F), y, z - (double)(.6F / 2F), x + (double)(.6F / 2F), y + (double)1.8F, z + (double)(.6F / 2F));
        return body;
    }

    private static Fixture fixture() throws Exception {
        ClassNode nativeRenderer = read("net/minecraft/client/renderer/EntityRenderer");
        MethodNode pick = method(nativeRenderer, "getMouseOver", "(F)V");
        int calls = 0;
        for (AbstractInsnNode node : pick.instructions.toArray()) if (node instanceof MethodInsnNode && "getCollisionBorderSize".equals(((MethodInsnNode) node).name)) calls++;
        require(calls == 1, "One native picker collision-border invocation, matching require/expect/allow=1");
        MethodNode radius = method(read(MIXIN), "boop$modernEntityPickRadius", "(Lnet/minecraft/entity/Entity;)F");
        String annotation = flatten(radius.visibleAnnotations);
        require(annotation.contains("getMouseOver") && annotation.contains("Lnet/minecraft/entity/Entity;getCollisionBorderSize()F")
                && annotation.contains("require, 1") && annotation.contains("expect, 1") && annotation.contains("allow, 1"), "Compiled production redirect has bounded exact native target");
        radius.access = ACC_PUBLIC; radius.visibleAnnotations = null; radius.invisibleAnnotations = null;
        for (AbstractInsnNode node : radius.instructions.toArray()) {
            if (node instanceof FieldInsnNode) {
                FieldInsnNode field = (FieldInsnNode) node;
                if (MIXIN.equals(field.owner)) { field.owner = RENDERER; field.desc = "L" + MC + ";"; }
                else if ("net/minecraft/client/Minecraft".equals(field.owner)) field.owner = MC;
            } else if (node instanceof MethodInsnNode && "xyz/daikirai/via/modern/ViaHooks".equals(((MethodInsnNode) node).owner)) {
                MethodInsnNode call = (MethodInsnNode) node; call.owner = TEST; call.name = "enabled";
            }
        }
        for (AbstractInsnNode node : pick.instructions.toArray()) {
            if (node instanceof FieldInsnNode) {
                FieldInsnNode field = (FieldInsnNode) node;
                if (nativeRenderer.name.equals(field.owner)) { field.owner = RENDERER; if ("mc".equals(field.name)) field.desc = "L" + MC + ";"; }
                else if ("net/minecraft/client/Minecraft".equals(field.owner)) { field.owner = MC; field.desc = replaceSceneType(field.desc); }
            } else if (node instanceof TypeInsnNode && "net/minecraft/client/renderer/EntityRenderer$1".equals(((TypeInsnNode) node).desc)) {
                ((TypeInsnNode) node).desc = TEST + "$Pickable";
            } else if (node instanceof MethodInsnNode) {
                MethodInsnNode call = (MethodInsnNode) node;
                if ("getCollisionBorderSize".equals(call.name)) {
                    InsnList receiver = new InsnList(); receiver.add(new VarInsnNode(ALOAD, 0)); receiver.add(new InsnNode(SWAP)); pick.instructions.insertBefore(node, receiver);
                    call.owner = RENDERER; call.name = radius.name; call.desc = radius.desc;
                } else if ("net/minecraft/client/Minecraft".equals(call.owner)) call.owner = MC;
                else if ("net/minecraft/client/multiplayer/WorldClient".equals(call.owner)) call.owner = WORLD;
                else if ("net/minecraft/client/multiplayer/PlayerControllerMP".equals(call.owner)) call.owner = CONTROLLER;
                else if ("net/minecraft/client/renderer/EntityRenderer$1".equals(call.owner)) { call.owner = TEST + "$Pickable"; call.desc = "(Ljava/lang/Object;)V"; }
            }
        }
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_FRAMES | ClassWriter.COMPUTE_MAXS);
        writer.visit(V1_8, ACC_PUBLIC, RENDERER, null, "java/lang/Object", null);
        writer.visitField(ACC_PUBLIC, "mc", "L" + MC + ";", null, null).visitEnd();
        writer.visitField(ACC_PUBLIC, "pointedEntity", "Lnet/minecraft/entity/Entity;", null, null).visitEnd();
        pick.accept(writer); radius.accept(writer); writer.visitEnd();
        FixtureLoader loader = new FixtureLoader(); loader.bytes.put(RENDERER.replace('/', '.'), writer.toByteArray());

        MethodNode interact = method(read("net/minecraft/client/multiplayer/PlayerControllerMP"), "isPlayerRightClickingOnEntity", "(Lnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/entity/Entity;Lnet/minecraft/util/MovingObjectPosition;)Z");
        for (AbstractInsnNode node : interact.instructions.toArray()) {
            if (node instanceof FieldInsnNode) {
                FieldInsnNode field = (FieldInsnNode) node;
                if ("net/minecraft/client/multiplayer/PlayerControllerMP".equals(field.owner)) { field.owner = NATIVE_CONTROLLER; if ("netClientHandler".equals(field.name)) field.desc = "L" + TEST + "$Network;"; }
            } else if (node instanceof MethodInsnNode) {
                MethodInsnNode call = (MethodInsnNode) node;
                if ("syncCurrentPlayItem".equals(call.name)) { call.setOpcode(INVOKEVIRTUAL); call.owner = NATIVE_CONTROLLER; }
                else if ("net/minecraft/client/network/NetHandlerPlayClient".equals(call.owner)) call.owner = TEST + "$Network";
            }
        }
        writer = new ClassWriter(ClassWriter.COMPUTE_FRAMES | ClassWriter.COMPUTE_MAXS);
        writer.visit(V1_8, ACC_PUBLIC, NATIVE_CONTROLLER, null, "java/lang/Object", null);
        writer.visitField(ACC_PUBLIC, "netClientHandler", "L" + TEST + "$Network;", null, null).visitEnd();
        writer.visitField(ACC_PUBLIC, "currentGameType", "Lnet/minecraft/world/WorldSettings$GameType;", null, null).visitEnd();
        MethodVisitor sync = writer.visitMethod(ACC_PUBLIC, "syncCurrentPlayItem", "()V", null, null); sync.visitCode(); sync.visitInsn(RETURN); sync.visitMaxs(0, 0); sync.visitEnd();
        interact.accept(writer); writer.visitEnd(); loader.bytes.put(NATIVE_CONTROLLER.replace('/', '.'), writer.toByteArray());

        // Copy the compiled private bridge body and its real Java lambda. Only environment plumbing is substituted.
        ClassNode originalBridge = read("xyz/daikirai/via/modern/ViaOffhandBridge");
        MethodNode off = method(originalBridge, "interact", "(Lnet/minecraft/client/entity/EntityPlayerSP;Lnet/minecraft/entity/Entity;Lnet/minecraft/util/Vec3;)Z");
        off.access = ACC_PUBLIC | ACC_STATIC;
        List<MethodNode> bridgeMethods = new ArrayList<MethodNode>(); bridgeMethods.add(off);
        for (Object value : originalBridge.methods) if (((MethodNode) value).name.startsWith("lambda$interact$")) bridgeMethods.add((MethodNode) value);
        require(bridgeMethods.size() == 2, "Compiled offhand bridge has exactly one interaction lambda");
        writer = new ClassWriter(ClassWriter.COMPUTE_FRAMES | ClassWriter.COMPUTE_MAXS); writer.visit(V1_8, ACC_PUBLIC, BRIDGE, null, "java/lang/Object", null);
        for (MethodNode method : bridgeMethods) {
            for (AbstractInsnNode node : method.instructions.toArray()) {
                if (node instanceof MethodInsnNode) {
                    MethodInsnNode call = (MethodInsnNode) node;
                    if (originalBridge.name.equals(call.owner)) { require(Arrays.asList("connection", "sync", "dispatch").contains(call.name), "Only bridge environment plumbing substituted " + call.name); call.owner = TEST; }
                    else if ("net/minecraft/client/Minecraft".equals(call.owner) && "getMinecraft".equals(call.name)) { call.owner = TEST; call.name = "minecraft"; }
                } else if (node instanceof InvokeDynamicInsnNode) {
                    InvokeDynamicInsnNode dynamic = (InvokeDynamicInsnNode) node;
                    for (int i = 0; i < dynamic.bsmArgs.length; i++) if (dynamic.bsmArgs[i] instanceof Handle) {
                        Handle handle = (Handle) dynamic.bsmArgs[i];
                        if (originalBridge.name.equals(handle.getOwner())) dynamic.bsmArgs[i] = new Handle(handle.getTag(), BRIDGE, handle.getName(), handle.getDesc());
                    }
                }
            }
            method.accept(writer);
        }
        writer.visitEnd(); loader.bytes.put(BRIDGE.replace('/', '.'), writer.toByteArray());
        Fixture result = new Fixture(); result.scene = new Scene(); result.scene.view = body(0, 0, 0);
        Class<?> renderer = loader.loadClass(RENDERER.replace('/', '.')); result.renderer = unsafe().allocateInstance(renderer); renderer.getField("mc").set(result.renderer, result.scene);
        result.pick = renderer.getMethod("getMouseOver", float.class); result.radius = renderer.getMethod(radius.name, Entity.class);
        Class<?> controller = loader.loadClass(NATIVE_CONTROLLER.replace('/', '.')); result.controller = unsafe().allocateInstance(controller);
        controller.getField("netClientHandler").set(result.controller, new Network()); controller.getField("currentGameType").set(result.controller, WorldSettings.GameType.SURVIVAL);
        result.mainInteract = controller.getMethod("isPlayerRightClickingOnEntity", EntityPlayer.class, Entity.class, MovingObjectPosition.class);
        result.offInteract = loader.loadClass(BRIDGE.replace('/', '.')).getMethod("interact", net.minecraft.client.entity.EntityPlayerSP.class, Entity.class, Vec3.class);
        return result;
    }
    private static String replaceSceneType(String value) { return value.replace("net/minecraft/client/multiplayer/WorldClient", WORLD).replace("net/minecraft/client/multiplayer/PlayerControllerMP", CONTROLLER); }
    public static boolean enabled(net.minecraft.client.entity.EntityPlayerSP ignored) { return modern; }
    public static UserConnection connection() { return connection; }
    public static net.minecraft.client.Minecraft minecraft() { return null; }
    public static void sync(net.minecraft.client.Minecraft ignored) { }
    public static boolean dispatch(UserConnection ignored, Runnable action) { action.run(); return true; }
    public static final class Network { public void addToSendQueue(Packet<?> packet) { recorded = packet; } }
    public static final class Scene {
        public Body view;
        public net.minecraft.client.entity.EntityPlayerSP thePlayer;
        public SceneWorld theWorld = new SceneWorld();
        public SceneController playerController = new SceneController();
        public Profiler mcProfiler = new Profiler();
        public Entity pointedEntity;
        public MovingObjectPosition objectMouseOver;
        public Entity getRenderViewEntity() { return view; }
    }
    public static final class SceneController { public boolean creative; public float getBlockReachDistance() { return 4.5F; } public boolean extendedReach() { return creative; } }
    public static final class SceneWorld {
        public final List<Entity> entities = new ArrayList<Entity>();
        public List<Entity> getEntitiesInAABBexcluding(Entity ignored, AxisAlignedBB box, Predicate<? super Entity> predicate) {
            List<Entity> result = new ArrayList<Entity>();
            for (Entity entity : entities) if (box.intersectsWith(entity.getEntityBoundingBox()) && predicate.apply(entity)) result.add(entity);
            return result;
        }
    }
    public static final class Pickable implements Predicate<Entity> { public Pickable(Object ignored) { } public boolean apply(Entity entity) { return entity.canBeCollidedWith(); } }
    public static final class Body extends Entity {
        public AxisAlignedBB box; public Vec3 eyes, look; public MovingObjectPosition block; public float border;
        public Body() { super(null); }
        protected void entityInit() { } protected void readEntityFromNBT(NBTTagCompound nbt) { } protected void writeEntityToNBT(NBTTagCompound nbt) { }
        public AxisAlignedBB getEntityBoundingBox() { return box; }
        public Vec3 getPositionEyes(float partial) { return eyes; }
        public Vec3 getLook(float partial) { return look; }
        public MovingObjectPosition rayTrace(double reach, float partial) { return block; }
        public boolean canBeCollidedWith() { return true; }
        public boolean isSpectator() { return false; }
        public float getCollisionBorderSize() { return border; }
    }
    private static final class Fixture { Scene scene; Object renderer, controller; Method pick, radius, mainInteract, offInteract; }
    private static final class FixtureLoader extends ClassLoader {
        final Map<String, byte[]> bytes = new HashMap<String, byte[]>();
        protected Class<?> findClass(String name) throws ClassNotFoundException { byte[] code = bytes.get(name); if (code == null) throw new ClassNotFoundException(name); return defineClass(name, code, 0, code.length); }
    }
    private static Unsafe unsafe() throws Exception { Field field = Unsafe.class.getDeclaredField("theUnsafe"); field.setAccessible(true); return (Unsafe) field.get(null); }
    private static ClassNode read(String name) throws Exception {
        try (InputStream input = ViaEntityInteractCursorCheck.class.getClassLoader().getResourceAsStream(name + ".class")) { require(input != null, "Class exists " + name); ClassNode node = new ClassNode(); new ClassReader(input).accept(node, ClassReader.SKIP_FRAMES); return node; }
    }
    private static MethodNode method(ClassNode node, String name, String descriptor) { for (Object value : node.methods) { MethodNode method = (MethodNode) value; if (name.equals(method.name) && descriptor.equals(method.desc)) return method; } throw new AssertionError("Missing " + node.name + "." + name); }
    private static String flatten(Object value) { if (value instanceof AnnotationNode) return flatten(((AnnotationNode) value).values); if (value instanceof Iterable) { StringBuilder text = new StringBuilder(); for (Object child : (Iterable<?>) value) text.append(flatten(child)).append(", "); return text.toString(); } return String.valueOf(value); }
    private static void near(double actual, double expected, double tolerance, String message) { require(Math.abs(actual - expected) <= tolerance, message + ": " + actual + " versus " + expected); }
    private static void require(boolean condition, String message) { assertions++; if (!condition) throw new AssertionError(message); }
}
