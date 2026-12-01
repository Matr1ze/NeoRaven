package xyz.daikirai.via.modern;

import com.viaversion.viabackwards.protocol.v26_3to26_2.Protocol26_3To26_2;
import com.viaversion.viaversion.api.Via;
import com.viaversion.viaversion.api.data.entity.EntityTracker;
import com.viaversion.viaversion.api.minecraft.entities.EntityTypes26_3;
import com.viaversion.viaversion.api.protocol.packet.State;
import com.viaversion.viaversion.api.protocol.version.ProtocolVersion;
import com.viaversion.viaversion.connection.UserConnectionImpl;
import com.viaversion.viaversion.protocol.ProtocolPipelineImpl;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.channel.ChannelDuplexHandler;
import io.netty.channel.local.LocalEventLoopGroup;
import io.netty.channel.local.LocalChannel;
import java.util.concurrent.TimeUnit;
import net.minecraft.entity.DataWatcher;
import net.minecraft.entity.monster.EntitySkeleton;
import net.minecraft.util.AxisAlignedBB;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import sun.misc.Unsafe;
import java.io.*;
import java.lang.reflect.*;
import java.security.Permission;
import java.util.*;
import java.util.zip.*;

/** Official dimension registrations, real Via tracker gates, and compiled handler replay. */
public final class ViaEntityDimensionsCheck implements Opcodes {
    private static final String SELF = ViaEntityDimensionsCheck.class.getName().replace('.', '/');
    private static final String MIXIN = "xyz/daikirai/mixin/via/entity/MixinEntitySkeletonDimensionsVia";
    private static int assertions, profile;
    public static int profile(EntitySkeleton entity) { return profile; }

    public static void main(String[] args) throws Exception {
        System.setSecurityManager(new SecurityManager() {
            @Override public void checkPermission(Permission p) { }
            @Override public void checkConnect(String h, int p) { throw new SecurityException("No sockets"); }
            @Override public void checkListen(int p) { throw new SecurityException("No sockets"); }
            @Override public void checkAccept(String h, int p) { throw new SecurityException("No sockets"); }
        });
        int exit = 0;
        try {
            registrations(args[0]);
            ViaClient.load(new File(args[1]), "entity-dimensions-check");
            require(ViaClient.ready(), "Via initializes offline");
            trackerGates();
            eventLoopOwnership();
            handlerReplay();
            System.out.println("Official 26.3 dimension registration constants and model 1.2 scale verified; actual tracker and compiled size handlers replayed.");
            System.out.println("PASS ViaEntityDimensionsCheck (" + assertions + " assertions; no sockets opened)");
        } catch (Throwable failure) { exit = 1; failure.printStackTrace(); }
        finally { System.exit(exit); }
    }

    private static void registrations(String jar) throws Exception {
        ClassNode entityTypes = read(jar, "net/minecraft/world/entity/EntityTypes");
        MethodNode initializer = method(entityTypes, "<clinit>");
        Map<String, float[]> dimensions = new HashMap<String, float[]>();
        String type = null;
        AbstractInsnNode previous = null, beforePrevious = null;
        for (AbstractInsnNode instruction : initializer.instructions.toArray()) {
            if (instruction instanceof FieldInsnNode) {
                FieldInsnNode field = (FieldInsnNode) instruction;
                if (field.owner.equals("net/minecraft/world/entity/EntityTypeIds")) type = field.name;
            }
            if (instruction instanceof MethodInsnNode) {
                MethodInsnNode call = (MethodInsnNode) instruction;
                if (call.name.equals("sized") && call.desc.startsWith("(FF)"))
                    dimensions.put(type, new float[]{constant(beforePrevious), constant(previous)});
            }
            if (instruction.getOpcode() >= 0) { beforePrevious = previous; previous = instruction; }
        }
        for (String name : new String[]{"SKELETON", "STRAY", "BOGGED", "PARCHED"}) {
            float[] actual = dimensions.get(name);
            require(actual != null, "Official registration exists: " + name);
            equal(actual[0], ViaModernEntityDimensions.skeletonWidth(0), name + " official width");
            equal(actual[1], ViaModernEntityDimensions.skeletonHeight(0), name + " official height");
        }
        float[] wither = dimensions.get("WITHER_SKELETON");
        equal(wither[0], ViaModernEntityDimensions.skeletonWidth(1), "Official wither width");
        equal(wither[1], ViaModernEntityDimensions.skeletonHeight(1), "Official wither height");
        MethodNode layers = method(read(jar, "net/minecraft/client/model/geom/LayerDefinitions"), "createRoots");
        boolean officialScale = false;
        AbstractInsnNode[] instructions = layers.instructions.toArray();
        for (int i = 0; i < instructions.length; i++) if (instructions[i] instanceof FieldInsnNode) {
            FieldInsnNode field = (FieldInsnNode) instructions[i];
            if (field.name.equals("WITHER_SKELETON")) for (int n = Math.max(0, i - 9); n < i; n++)
                if (instructions[n] instanceof LdcInsnNode && Float.valueOf(1.2F).equals(((LdcInsnNode) instructions[n]).cst)) officialScale = true;
        }
        require(officialScale, "Modern wither skeleton still uses 1.2 model scale; legacy render scale is retained");
    }

    private static void trackerGates() throws Exception {
        EmbeddedChannel channel = new EmbeddedChannel(new ChannelDuplexHandler());
        UserConnectionImpl user = new UserConnectionImpl(channel, true);
        new ProtocolPipelineImpl(user);
        user.getProtocolInfo().setProtocolVersion(ProtocolVersion.v1_8);
        user.getProtocolInfo().setServerProtocolVersion(ProtocolVersion.v26_3);
        user.getProtocolInfo().setClientState(State.PLAY);
        user.getProtocolInfo().setServerState(State.PLAY);
        Protocol26_3To26_2 protocol = Via.getManager().getProtocolManager().getProtocol(Protocol26_3To26_2.class);
        user.getProtocolInfo().getPipeline().add(protocol);
        EntityTracker tracker = user.getEntityTracker(protocol);
        int id = 763;
        try {
            require(ViaModernEntityDimensions.skeletonProfile(user, id) == -1, "Missing tracker entity keeps original dimensions");
            for (EntityTypes26_3 type : EntityTypes26_3.values()) {
                tracker.addEntity(id, type);
                int expected = type == EntityTypes26_3.WITHER_SKELETON ? 1
                        : type == EntityTypes26_3.SKELETON || type == EntityTypes26_3.STRAY
                        || type == EntityTypes26_3.BOGGED || type == EntityTypes26_3.PARCHED ? 0 : -1;
                require(ViaModernEntityDimensions.skeletonProfile(user, id) == expected,
                        "Only verified original server types are resized: " + type.name());
            }
            tracker.addEntity(id, EntityTypes26_3.WITHER_SKELETON);
            for (ProtocolVersion target : new ProtocolVersion[]{ProtocolVersion.v1_8, ProtocolVersion.v1_9, ProtocolVersion.v1_21_5, ProtocolVersion.v26_2}) {
                user.getProtocolInfo().setServerProtocolVersion(target);
                require(ViaModernEntityDimensions.skeletonProfile(user, id) == -1, "Other target retains original dimensions: " + target.getName());
            }
            user.getProtocolInfo().setServerProtocolVersion(ProtocolVersion.v26_3);
            for (State state : new State[]{State.LOGIN, State.CONFIGURATION}) {
                user.getProtocolInfo().setServerState(state);
                require(ViaModernEntityDimensions.skeletonProfile(user, id) == -1, "Server prePLAY retains dimensions");
                user.getProtocolInfo().setServerState(State.PLAY);
                user.getProtocolInfo().setClientState(state);
                require(ViaModernEntityDimensions.skeletonProfile(user, id) == -1, "Client prePLAY retains dimensions");
                user.getProtocolInfo().setClientState(State.PLAY);
            }
            user.setActive(false);
            require(ViaModernEntityDimensions.skeletonProfile(user, id) == -1, "Inactive translation retains dimensions");
            user.setActive(true);
            require(ViaModernEntityDimensions.skeletonProfile(user, id) == 1, "Exact26.3 PLAY gate restores known profile");
        } finally { channel.finish(); }
    }

    private static void handlerReplay() throws Exception {
        ClassNode mixin = resource(MIXIN);
        ClassNode fixture = new ClassNode();
        fixture.version = V1_8; fixture.access = ACC_PUBLIC | ACC_SUPER;
        fixture.name = SELF + "$SkeletonFixture"; fixture.superName = "net/minecraft/entity/monster/EntitySkeleton";
        for (String name : new String[]{"boop$modernSkeletonSize", "boop$synchronizeModernSkeletonSize"}) {
            MethodNode handler = method(mixin, name); handler.access = ACC_PUBLIC;
            for (AbstractInsnNode instruction : handler.instructions.toArray()) if (instruction instanceof MethodInsnNode) {
                MethodInsnNode call = (MethodInsnNode) instruction;
                if (call.owner.equals("xyz/daikirai/via/modern/ViaModernEntityDimensions") && call.name.equals("skeletonProfile")) {
                    call.owner = SELF; call.name = "profile";
                }
            }
            fixture.methods.add(handler);
        }
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS | ClassWriter.COMPUTE_FRAMES); fixture.accept(writer);
        Class<?> type = new FixtureLoader().define(fixture.name.replace('/', '.'), writer.toByteArray());
        Unsafe unsafe = unsafe(); EntitySkeleton skeleton = (EntitySkeleton) unsafe.allocateInstance(type);
        skeleton.width = .6F; skeleton.height = 1.8F; skeleton.setPosition(31.75D, 64.125D, -98.5D);
        Field firstUpdate = net.minecraft.entity.Entity.class.getDeclaredField("firstUpdate"); firstUpdate.setAccessible(true); firstUpdate.setBoolean(skeleton, true);
        Field watcher = net.minecraft.entity.Entity.class.getDeclaredField("dataWatcher"); watcher.setAccessible(true);
        DataWatcher data = new DataWatcher(skeleton); data.addObject(13, (byte) 0); watcher.set(skeleton, data);
        Method modify = type.getMethod("boop$modernSkeletonSize", Args.class);
        Method synchronize = type.getMethod("boop$synchronizeModernSkeletonSize", CallbackInfo.class);
        for (int enabled : new int[]{-1, 0, 1}) {
            profile = enabled;
            for (int legacy : new int[]{0, 1}) {
                skeleton.setSkeletonType(legacy);
                float originalWidth = skeleton.width, originalHeight = skeleton.height;
                Arguments args = new Arguments(originalWidth, originalHeight);
                modify.invoke(skeleton, args);
                if (profile < 0) {
                    equal((Float) args.get(0), originalWidth, "Native1.8 width argument unchanged");
                    equal((Float) args.get(1), originalHeight, "Native1.8 height argument unchanged");
                } else {
                    equal((Float) args.get(0), ViaModernEntityDimensions.skeletonWidth(profile), "Compiled handler replaces native width");
                    equal((Float) args.get(1), ViaModernEntityDimensions.skeletonHeight(profile), "Compiled handler replaces native height");
                }
                synchronize.invoke(skeleton, new CallbackInfo("size", false));
                for (int repeat = 0; repeat < 5; repeat++) {
                    if (profile < 0) {
                        equal(skeleton.width, originalWidth, "Native1.8 width preserved");
                        equal(skeleton.height, originalHeight, "Native1.8 height preserved");
                    } else {
                        equal(skeleton.width, ViaModernEntityDimensions.skeletonWidth(profile), "Modern width after metadata/tick");
                        equal(skeleton.height, ViaModernEntityDimensions.skeletonHeight(profile), "Modern height after metadata/tick");
                        AxisAlignedBB box = skeleton.getEntityBoundingBox();
                        close((box.minX + box.maxX) / 2D, skeleton.posX, "Changing width keeps X center");
                        close((box.minZ + box.maxZ) / 2D, skeleton.posZ, "Changing width keeps Z center");
                        close(box.minY, skeleton.posY, "Changing dimensions keeps feet");
                    }
                    synchronize.invoke(skeleton, new CallbackInfo("size", false));
                }
            }
        }
    }

    private static void eventLoopOwnership() throws Exception {
        LocalEventLoopGroup group = new LocalEventLoopGroup(1);
        LocalChannel channel = new LocalChannel();
        group.register(channel).sync();
        try {
            UserConnectionImpl user = new UserConnectionImpl(channel, true); new ProtocolPipelineImpl(user);
            user.getProtocolInfo().setProtocolVersion(ProtocolVersion.v1_8);
            user.getProtocolInfo().setServerProtocolVersion(ProtocolVersion.v26_3);
            user.getProtocolInfo().setClientState(State.PLAY); user.getProtocolInfo().setServerState(State.PLAY);
            Protocol26_3To26_2 protocol = Via.getManager().getProtocolManager().getProtocol(Protocol26_3To26_2.class);
            user.getProtocolInfo().getPipeline().add(protocol);
            user.getEntityTracker(protocol).addEntity(764, EntityTypes26_3.WITHER_SKELETON);
            require(!channel.eventLoop().inEventLoop(), "Control: current test thread is outside actual Netty event loop");
            require(ViaModernEntityDimensions.skeletonProfile(user, 764) == -1, "Off-loop query never reads nonconcurrent tracker");
            int result = channel.eventLoop().submit(() -> ViaModernEntityDimensions.skeletonProfile(user, 764)).get();
            require(result == 1, "Same actual tracker is readable only through its owning event loop");
        } finally {
            channel.close().sync(); group.shutdownGracefully(0, 0, TimeUnit.MILLISECONDS).sync();
        }
    }

    public static final class Arguments extends Args {
        Arguments(float width, float height) { super(new Object[]{width, height}); }
        @Override public <T> void set(int index, T value) { values[index] = value; }
        @Override public void setAll(Object... args) { System.arraycopy(args, 0, values, 0, values.length); }
    }
    private static final class FixtureLoader extends ClassLoader {
        Class<?> define(String name, byte[] bytes) { return defineClass(name, bytes, 0, bytes.length); }
    }
    private static Unsafe unsafe() throws Exception { Field field = Unsafe.class.getDeclaredField("theUnsafe"); field.setAccessible(true); return (Unsafe) field.get(null); }
    private static ClassNode read(String jar, String name) throws Exception { try (ZipFile zip = new ZipFile(jar)) { byte[] bytes = bytes(zip.getInputStream(zip.getEntry(name + ".class"))); bytes[6] = 0; bytes[7] = 52; ClassNode result = new ClassNode(); new ClassReader(bytes).accept(result, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES); return result; } }
    private static ClassNode resource(String name) throws Exception { ClassNode result = new ClassNode(); new ClassReader(bytes(ViaEntityDimensionsCheck.class.getClassLoader().getResourceAsStream(name + ".class"))).accept(result, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES); return result; }
    private static byte[] bytes(InputStream input) throws IOException { try (InputStream in = input; ByteArrayOutputStream out = new ByteArrayOutputStream()) { byte[] buffer = new byte[8192]; for (int n; (n = in.read(buffer)) >= 0;) out.write(buffer, 0, n); return out.toByteArray(); } }
    private static MethodNode method(ClassNode owner, String name) { for (MethodNode method : owner.methods) if (method.name.equals(name)) return method; throw new AssertionError("Missing " + owner.name + "." + name); }
    private static float constant(AbstractInsnNode instruction) { if (instruction instanceof LdcInsnNode) return ((Number) ((LdcInsnNode) instruction).cst).floatValue(); if (instruction.getOpcode() == FCONST_0) return 0; if (instruction.getOpcode() == FCONST_1) return 1; if (instruction.getOpcode() == FCONST_2) return 2; throw new AssertionError("Not a float constant"); }
    private static void equal(float actual, float expected, String message) { require(Float.floatToIntBits(actual) == Float.floatToIntBits(expected), message + ": " + actual + " != " + expected); }
    private static void close(double actual, double expected, String message) { require(Math.abs(actual - expected) < 1E-12D, message); }
    private static void require(boolean pass, String message) { assertions++; if (!pass) throw new AssertionError(message); }
}
