package xyz.daikirai.via.modern;

import com.viaversion.viarewind.protocol.v1_9to1_8.storage.PlayerPositionTracker;
import com.viaversion.viabackwards.protocol.v1_21_2to1_21.storage.PlayerStorage;
import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.protocol.packet.State;
import com.viaversion.viaversion.api.protocol.version.ProtocolVersion;
import com.viaversion.viaversion.api.type.Types;
import com.viaversion.viaversion.connection.UserConnectionImpl;
import com.viaversion.viaversion.protocols.v26_2to26_3.packet.ServerboundPackets26_3;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.embedded.EmbeddedChannel;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.*;

import java.io.File;
import java.io.InputStream;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.Permission;
import java.util.*;

/** Real 47 -> 777 codec/FIFO replay; reuses the existing documented login/configuration fixture. */
public final class ViaAttackOrderCheck {
    private static int assertions;
    private static Constructor<?> constructor;
    private static Method queue, nativeMovement, close;
    private static Field channelField, userField, failuresField;

    public static void main(String[] args) {
        int exit = 0;
        try {
            System.setSecurityManager(new SecurityManager() {
                @Override public void checkPermission(Permission permission) { }
                @Override public void checkConnect(String host, int port) { throw new SecurityException("Offline attack replay forbids sockets/DNS"); }
                @Override public void checkListen(int port) { throw new SecurityException("Offline attack replay forbids listening sockets"); }
                @Override public void checkAccept(String host, int port) { throw new SecurityException("Offline attack replay forbids accepting sockets"); }
            });
            File config = new File(args[0]);
            if (!config.isDirectory() && !config.mkdirs()) throw new IllegalStateException("Cannot create test configuration");
            Files.write(new File(config, "viaversion.yml").toPath(), "checkforupdates: false\ncheck-for-updates: false\n".getBytes(StandardCharsets.UTF_8));
            ViaClient.load(config, "attack-order-replay");
            require(ViaClient.ready(), "Via loads the real protocol pipeline: " + ViaClient.problem());
            ViaClient.setDebug(false);
            Class<?> fixture = Class.forName("xyz.daikirai.via.modern.ViaMovementOrderCheck$Fixture");
            constructor = fixture.getDeclaredConstructor(); constructor.setAccessible(true);
            queue = fixture.getDeclaredMethod("queueNative", ByteBuf.class); queue.setAccessible(true);
            nativeMovement = fixture.getDeclaredMethod("nativeMovement", int.class); nativeMovement.setAccessible(true);
            close = fixture.getDeclaredMethod("close"); close.setAccessible(true);
            channelField = fixture.getDeclaredField("channel"); channelField.setAccessible(true);
            userField = fixture.getDeclaredField("user"); userField.setAccessible(true);
            failuresField = fixture.getDeclaredField("nativeFailures"); failuresField.setAccessible(true);

            nativeHookAndDispatch();
            scenario("existing single attack", "SAM", "ATTACK", "PUNCH", "MOVE_PLAYER_POS_ROT");
            scenario("existing grouped attacks exposes queue delay", "SASAM", "ATTACK", "ATTACK", "PUNCH", "PUNCH", "MOVE_PLAYER_POS_ROT");
            scenario("fixed two clicks before movement", "SAFSAFM", "ATTACK", "PUNCH", "ATTACK", "PUNCH", "MOVE_PLAYER_POS_ROT");
            scenario("fixed single unchanged", "SAFM", "ATTACK", "PUNCH", "MOVE_PLAYER_POS_ROT");
            scenario("fixed click before sprint stop", "SAFCM", "ATTACK", "PUNCH", "PLAYER_COMMAND", "MOVE_PLAYER_POS_ROT");
            scenario("attack without animation never fabricates one", "AFM", "ATTACK", "MOVE_PLAYER_POS_ROT");
            scenario("empty finish emits nothing", "FFM", "MOVE_PLAYER_POS_ROT");
            scenario("ordinary miss remains one punch", "SM", "PUNCH", "MOVE_PLAYER_POS_ROT");
            scenario("multiple finishes do not duplicate", "SAFFFM", "ATTACK", "PUNCH", "MOVE_PLAYER_POS_ROT");
            // A second position in the same 26.3 tick is held by the movement guard. Use a
            // real tick boundary as well to check that later movement cannot repeat a swing.
            scenario("same-tick extra movement cannot duplicate", "SAFMM", "ATTACK", "PUNCH", "MOVE_PLAYER_POS_ROT");
            scenario("later-tick movement cannot duplicate", "SAFMTM", "ATTACK", "PUNCH", "MOVE_PLAYER_POS_ROT", "CLIENT_TICK_END", "MOVE_PLAYER_POS_ROT");
            scenario("held movement in next stationary tick cannot duplicate", "SAFMMTN", "ATTACK", "PUNCH", "MOVE_PLAYER_POS_ROT", "CLIENT_TICK_END", "MOVE_PLAYER_POS_ROT");
            scenario("ordered attack then swing is not reversed", "ASFM", "ATTACK", "PUNCH", "MOVE_PLAYER_POS_ROT");
            scopeAndReconnect();
            System.out.println("PASS ViaAttackOrderCheck (" + assertions + " assertions; no sockets opened)");
        } catch (Throwable failure) { failure.printStackTrace(); exit = 1; }
        finally { System.exit(exit); }
    }

    private static void scenario(String label, String actions, String... expected) throws Exception {
        Object f = constructor.newInstance();
        try {
            final UserConnection user = (UserConnection) userField.get(f);
            EmbeddedChannel channel = (EmbeddedChannel) channelField.get(f);
            for (char action : actions.toCharArray()) {
                if (action == 'F') channel.eventLoop().execute(new Runnable() { @Override public void run() { ViaNativeAttackOrder.finishAttack(user); } });
                else if (action == 'T') channel.eventLoop().execute(new Runnable() { @Override public void run() {
                    require(ViaNativePlayerState.finishTick(user, user.get(PlayerStorage.class)), "Real native tick helper owns the fixture tick");
                } });
                else queue.invoke(f, packet(f, action));
            }
            channel.runPendingTasks();
            require(((List<?>) failuresField.get(f)).isEmpty(), "Native writes have no unexpected codec failures");
            List<String> observed = drain(channel);
            require(observed.equals(Arrays.asList(expected)), label + " expected " + Arrays.toString(expected) + ", got " + observed);
            require(animationCount(user) == 0, "Completed movement/finish leaves no queued animation");
            System.out.println("ATTACK ORDER " + label + " " + actions + " -> " + observed);
        } finally { close.invoke(f); }
    }

    private static ByteBuf packet(Object f, char action) throws Exception {
        if (action == 'M') return (ByteBuf) nativeMovement.invoke(f, 6);
        if (action == 'N') return (ByteBuf) nativeMovement.invoke(f, 3);
        ByteBuf packet = Unpooled.buffer();
        if (action == 'S') Types.VAR_INT.writePrimitive(packet, 0x0A);
        else if (action == 'A') { Types.VAR_INT.writePrimitive(packet, 2); Types.VAR_INT.writePrimitive(packet, 12345); Types.VAR_INT.writePrimitive(packet, 1); }
        else if (action == 'C') { Types.VAR_INT.writePrimitive(packet, 0x0B); Types.VAR_INT.writePrimitive(packet, 1); Types.VAR_INT.writePrimitive(packet, 4); Types.VAR_INT.writePrimitive(packet, 0); }
        else throw new IllegalArgumentException("Unknown native action " + action);
        return packet;
    }

    private static List<String> drain(EmbeddedChannel channel) throws Exception {
        List<String> packets = new ArrayList<String>();
        Object value;
        while ((value = channel.readOutbound()) != null) {
            require(value instanceof ByteBuf, "The actual encoder emits ByteBuf");
            ByteBuf packet = (ByteBuf) value;
            try {
                int references = packet.refCnt();
                int id = Types.VAR_INT.readPrimitive(packet);
                String name = null;
                for (ServerboundPackets26_3 type : ServerboundPackets26_3.values()) if (type.getId() == id) name = type.getName();
                require(name != null, "Wire id is registered for exact 26.3");
                packets.add(name);
                if (name.equals("ATTACK")) require(Types.VAR_INT.readPrimitive(packet) == 12345, "26.3 attack preserves the actual entity id");
                else if (name.equals("PUNCH")) require(!packet.isReadable(), "26.3 PUNCH has no hand or legacy animation payload");
                else if (name.equals("MOVE_PLAYER_POS_ROT")) {
                    require(packet.readDouble() >= 0, "Native movement X survives");
                    require(packet.readDouble() == 64, "Native movement Y survives");
                    require(packet.readDouble() >= 0, "Native movement Z survives");
                    require(packet.readFloat() == 10 && packet.readFloat() == 20, "Native movement look survives");
                    require(packet.readUnsignedByte() == 1, "Native ground flag survives");
                } else if (name.equals("PLAYER_COMMAND")) {
                    require(Types.VAR_INT.readPrimitive(packet) == 1, "Native player entity id survives sprint command");
                    require(Types.VAR_INT.readPrimitive(packet) == 2, "Native stop-sprint maps to the modern action id");
                    require(Types.VAR_INT.readPrimitive(packet) == 0, "Sprint auxiliary value survives");
                } else if (name.equals("CLIENT_TICK_END")) {
                    require(!packet.isReadable(), "Real tick boundary has no payload");
                } else throw new AssertionError("Unexpected packet " + name);
                require(!packet.isReadable(), "No illegal trailing bytes remain after " + name);
                require(packet.refCnt() == references, "Inspection preserves buffer ownership");
            } finally { packet.release(); }
        }
        require(channel.readInbound() == null, "Attack replay invents no clientbound traffic");
        return packets;
    }

    private static void scopeAndReconnect() throws Exception {
        ViaNativeAttackOrder.finishAttack(null);
        Object f = constructor.newInstance();
        try {
            final UserConnectionImpl user = (UserConnectionImpl) userField.get(f);
            EmbeddedChannel channel = (EmbeddedChannel) channelField.get(f);
            queue.invoke(f, packet(f, 'S')); channel.runPendingTasks();
            require(drain(channel).isEmpty() && animationCount(user) == 1, "Rewind holds an existing real native animation");
            for (ProtocolVersion target : new ProtocolVersion[] {ProtocolVersion.v1_8, ProtocolVersion.v1_9, ProtocolVersion.v1_21_5, ProtocolVersion.v26_1, ProtocolVersion.v26_2}) {
                user.getProtocolInfo().setServerProtocolVersion(target);
                ViaNativeAttackOrder.finishAttack(user);
                require(animationCount(user) == 1 && drain(channel).isEmpty(), "Other target does not flush or discard pending swing: " + target);
            }
            user.getProtocolInfo().setServerProtocolVersion(ProtocolVersion.v26_3);
            for (State state : new State[] {State.HANDSHAKE, State.LOGIN, State.CONFIGURATION}) {
                user.getProtocolInfo().setClientState(state); ViaNativeAttackOrder.finishAttack(user);
                require(animationCount(user) == 1 && drain(channel).isEmpty(), "Client prePLAY keeps queue: " + state);
                user.getProtocolInfo().setClientState(State.PLAY);
                user.getProtocolInfo().setServerState(state); ViaNativeAttackOrder.finishAttack(user);
                require(animationCount(user) == 1 && drain(channel).isEmpty(), "Server prePLAY keeps queue: " + state);
                user.getProtocolInfo().setServerState(State.PLAY);
            }
            user.getProtocolInfo().setProtocolVersion(ProtocolVersion.v1_9); ViaNativeAttackOrder.finishAttack(user);
            require(animationCount(user) == 1 && drain(channel).isEmpty(), "Other native client keeps queue");
            user.getProtocolInfo().setProtocolVersion(ProtocolVersion.v1_8);
            user.setActive(false); ViaNativeAttackOrder.finishAttack(user);
            require(animationCount(user) == 1 && drain(channel).isEmpty(), "Inactive translation keeps queue");
            user.setActive(true);
            ViaNativeAttackOrder.finishAttack(new UserConnectionImpl(channel, false));
            require(animationCount(user) == 1 && drain(channel).isEmpty(), "Server-side user cannot consume the client queue");
            PlayerPositionTracker position = user.remove(PlayerPositionTracker.class);
            ViaNativeAttackOrder.finishAttack(user);
            require(drain(channel).isEmpty(), "Missing Rewind storage never fabricates packets");
            user.put(position);
            channel.eventLoop().execute(new Runnable() { @Override public void run() { ViaNativeAttackOrder.finishAttack(user); } });
            channel.runPendingTasks();
            require(drain(channel).equals(Collections.singletonList("PUNCH")), "Restored modern scope flushes the one existing swing once");
            queue.invoke(f, packet(f, 'S')); channel.runPendingTasks();
            require(animationCount(user) == 1, "Old connection has a pending swing before disconnect");
        } finally { close.invoke(f); }
        scenario("reconnect does not inherit an old swing", "AFM", "ATTACK", "MOVE_PLAYER_POS_ROT");
    }

    private static int animationCount(UserConnection user) throws Exception {
        PlayerPositionTracker position = user.get(PlayerPositionTracker.class);
        Field field = PlayerPositionTracker.class.getDeclaredField("animations"); field.setAccessible(true);
        return ((Queue<?>) field.get(position)).size();
    }

    private static void nativeHookAndDispatch() throws Exception {
        ClassNode minecraft = read("net/minecraft/client/Minecraft");
        MethodNode click = method(minecraft, "clickMouse");
        int attacks = 0, swings = 0;
        int swingIndex = -1, attackIndex = -1;
        for (AbstractInsnNode n = click.instructions.getFirst(); n != null; n = n.getNext()) if (n instanceof MethodInsnNode) {
            MethodInsnNode call = (MethodInsnNode) n;
            if (call.owner.equals("net/minecraft/client/entity/EntityPlayerSP") && call.name.equals("swingItem")) { swings++; swingIndex = click.instructions.indexOf(n); }
            if (call.owner.equals("net/minecraft/client/multiplayer/PlayerControllerMP") && call.name.equals("attackEntity") && call.desc.equals("(Lnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/entity/Entity;)V")) { attacks++; attackIndex = click.instructions.indexOf(n); }
        }
        require(attacks == 1 && swings == 1 && swingIndex < attackIndex, "Real native click has one swing before one controller attack");
        ClassNode mixin = read("xyz/daikirai/mixin/via/client/MixinMinecraftAttackVia");
        MethodNode handler = method(mixin, "boop$finishNativeEntityClick");
        AnnotationNode inject = annotation(handler.visibleAnnotations, "/Inject;");
        require(inject != null && Integer.valueOf(1).equals(value(inject, "require")) && Integer.valueOf(1).equals(value(inject, "expect")) && Integer.valueOf(1).equals(value(inject, "allow")), "Production hook requires exactly one native attack call");
        AnnotationNode at = (AnnotationNode) ((List<?>) value(inject, "at")).get(0);
        require(String.valueOf(value(at, "target")).contains("PlayerControllerMP;attackEntity"), "Hook is confined to vanilla entity click");
        require(((String[]) value(at, "shift"))[1].equals("AFTER"), "Flush hook runs after the original attack invocation");
        require(hasCall(handler, "xyz/daikirai/via/modern/ViaHooks", "onNativeAttack"), "Compiled click handler calls production guard");
        ClassNode client = read("xyz/daikirai/via/modern/ViaClient");
        require(hasCall(method(client, "finishNativeAttack"), "xyz/daikirai/via/modern/ViaClient", "dispatchNative"), "Production wrapper uses the existing channel FIFO dispatch");
        require(hasCall(method(client, "dispatchNative"), "io/netty/channel/EventLoop", "execute"), "Off-event-loop updates queue on the channel event loop");
        boolean helper = false;
        for (Object object : client.methods) { MethodNode m = (MethodNode) object; if (m.name.startsWith("lambda$finishNativeAttack$") && hasCall(m, "xyz/daikirai/via/modern/ViaNativeAttackOrder", "finishAttack")) helper = true; }
        require(helper, "Production dispatch callback targets the actual queue flush helper");
        System.out.println("ASSUMPTION full fixture omits Join Game and assigns initialized tracker clientEntityId=1; scheduler membership removed only. F is the real helper queued by the same channel FIFO; Minecraft singleton guard is inspected, not launched.");
    }

    private static boolean hasCall(MethodNode method, String owner, String name) { for (AbstractInsnNode n = method.instructions.getFirst(); n != null; n = n.getNext()) if (n instanceof MethodInsnNode && ((MethodInsnNode) n).owner.equals(owner) && ((MethodInsnNode) n).name.equals(name)) return true; return false; }
    private static ClassNode read(String name) throws Exception { InputStream stream = ViaAttackOrderCheck.class.getClassLoader().getResourceAsStream(name + ".class"); if (stream == null) throw new AssertionError("Missing actual class " + name); ClassNode node = new ClassNode(); try { new ClassReader(stream).accept(node, 0); } finally { stream.close(); } return node; }
    private static MethodNode method(ClassNode owner, String name) { for (Object value : owner.methods) if (((MethodNode) value).name.equals(name)) return (MethodNode) value; throw new AssertionError("Missing method " + name); }
    private static AnnotationNode annotation(List<?> annotations, String suffix) { if (annotations != null) for (Object value : annotations) if (((AnnotationNode) value).desc.endsWith(suffix)) return (AnnotationNode) value; return null; }
    private static Object value(AnnotationNode annotation, String name) { if (annotation != null && annotation.values != null) for (int i = 0; i < annotation.values.size(); i += 2) if (name.equals(annotation.values.get(i))) return annotation.values.get(i + 1); return null; }
    private static void require(boolean value, String message) { assertions++; if (!value) throw new AssertionError(message); }
}
