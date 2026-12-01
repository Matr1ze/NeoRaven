package xyz.daikirai.via.modern;

import com.viaversion.viabackwards.protocol.v1_20_2to1_20.storage.ConfigurationPacketStorage;
import com.viaversion.viabackwards.protocol.v1_21_2to1_21.Protocol1_21_2To1_21;
import com.viaversion.viabackwards.protocol.v1_21_2to1_21.storage.PlayerStorage;
import com.viaversion.viabackwards.protocol.v1_21_2to1_21.storage.BackwardsStorables1_21_2;
import com.viaversion.viabackwards.protocol.v1_21to1_20_5.storage.PlayerRotationStorage;
import com.viaversion.viabackwards.protocol.v1_21_2to1_21.task.PlayerPacketsTickTask;
import com.viaversion.viaversion.api.Via;
import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.data.entity.EntityTracker;
import com.viaversion.viaversion.api.protocol.packet.State;
import com.viaversion.viaversion.api.protocol.version.ProtocolVersion;
import com.viaversion.viaversion.api.type.Types;
import com.viaversion.viaversion.connection.UserConnectionImpl;
import com.viaversion.viaversion.exception.CancelCodecException;
import com.viaversion.viaversion.platform.ViaDecodeHandler;
import com.viaversion.viaversion.platform.ViaEncodeHandler;
import com.viaversion.viaversion.protocol.ProtocolPipelineImpl;
import com.viaversion.viaversion.protocols.v26_2to26_3.packet.ClientboundConfigurationPackets26_3;
import com.viaversion.viaversion.protocols.v26_2to26_3.packet.ServerboundPackets26_3;
import com.viaversion.viaversion.protocols.v1_21to1_21_2.storage.ClientVehicleStorage;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.ChannelDuplexHandler;
import io.netty.channel.ChannelFuture;
import io.netty.channel.ChannelFutureListener;
import io.netty.channel.embedded.EmbeddedChannel;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.Permission;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Offline movement-order replay through the real 47 -> 777 codecs and login/configuration path.
 * No Minecraft singleton, server, socket, sleeps, fabricated translated movement, or anticheat
 * settings are used. The explicit post-login assumption is clientEntityId=1 on initialized
 * entity trackers: this replaces Join Game's id assignment for ViaRewind's movement rewriter
 * and the real PlayerPacketsTickTask guard. Other tracker/storage fields remain untouched.
 * Each T action invokes that task directly; M actions encode actual native 1.8 C03 packets.
 * The embedded user is removed from the global connection manager so no wall-clock task can
 * perturb these deterministic, deliberately chosen interleavings.
 * Run with a config-directory argument against the archived baseline classes; add --integrated
 * against fixed production classes to require the real registered-user client-tick hook.
 * Extra-C06 scenarios model additional native position/look sends in one client tick. They do
 * not inject a server teleport, so do not claim to test teleport acknowledgement cancellation.
 */
public final class ViaMovementOrderCheck {
    private static int assertions;
    private static boolean integrated;
    private static final PlayerPacketsTickTask TICK_TASK = new PlayerPacketsTickTask();

    private static final class WirePacket {
        final String name;
        final int id;
        final int bytes;
        final int references;
        int flags = -1;
        int hand = -1;
        int sequence = -1;
        double x, y, z;
        float yaw, pitch;

        WirePacket(String name, int id, int bytes, int references) {
            this.name = name;
            this.id = id;
            this.bytes = bytes;
            this.references = references;
        }

        boolean hasPosition() { return name.equals("MOVE_PLAYER_POS") || name.equals("MOVE_PLAYER_POS_ROT"); }

        String describe() {
            StringBuilder text = new StringBuilder(name).append("(0x").append(Integer.toHexString(id));
            if (hasPosition()) text.append(";pos=").append(x).append(',').append(y).append(',').append(z);
            if (name.equals("MOVE_PLAYER_ROT") || name.equals("MOVE_PLAYER_POS_ROT") || name.equals("USE_ITEM")) {
                text.append(";rot=").append(yaw).append(',').append(pitch);
            }
            if (flags >= 0) text.append(";flags=").append(flags);
            if (hand >= 0) text.append(";hand=").append(hand).append(";sequence=").append(sequence);
            return text.append(";bytes=").append(bytes).append(";refCnt=").append(references).append(')').toString();
        }
    }

    private static final class Fixture {
        final EmbeddedChannel channel;
        final UserConnectionImpl user;
        final List<String> wire = new ArrayList<String>();
        final List<WirePacket> packets = new ArrayList<WirePacket>();
        final Map<String, Integer> counts = new LinkedHashMap<String, Integer>();
        final List<Throwable> nativeFailures = new ArrayList<Throwable>();
        int nativeMovements;
        int taskRuns;
        int cancelledNativeWrites;

        Fixture() throws Exception { this(true); }

        Fixture(boolean isolateScheduler) throws Exception {
            ChannelDuplexHandler anchor = new ChannelDuplexHandler();
            channel = new EmbeddedChannel(anchor);
            user = new UserConnectionImpl(channel, true);
            new ProtocolPipelineImpl(user);
            ViaSession session = new ViaSession(ProtocolVersion.getProtocol(777), user);
            channel.attr(ViaSession.KEY).set(session);
            String anchorName = channel.pipeline().context(anchor).name();
            channel.pipeline().addBefore(anchorName, ViaDecodeHandler.NAME, new ViaClientDecodeHandler(user, session));
            channel.pipeline().addBefore(anchorName, ViaEncodeHandler.NAME, new ViaClientEncodeHandler(user, session));
            login26_3(this);
            // The public onDisconnect() also deactivates/clears the user. Remove only the
            // scheduler's iteration membership; preserve codecs, storables and active state.
            if (isolateScheduler) {
                Object manager = Via.getManager().getConnectionManager();
                Field connections = manager.getClass().getDeclaredField("connections");
                connections.setAccessible(true);
                ((Set<?>) connections.get(manager)).remove(user);
            }
            require(user.isActive(), "Isolating scheduler membership must not deactivate translation");
            Protocol1_21_2To1_21 protocol = Via.getManager().getProtocolManager().getProtocol(Protocol1_21_2To1_21.class);
            require(protocol != null, "1.21.2 translator must be present");
            require(!user.getEntityTracker(protocol).hasClientEntityId(), "Fixture must document its omitted Join Game");
            for (EntityTracker tracker : user.getEntityTrackers()) tracker.setClientEntityId(1);
            require(player() != null, "Real PlayerStorage must be initialized by the pipeline");
        }

        PlayerStorage player() { return user.get(PlayerStorage.class); }

        ByteBuf nativeMovement(int kind) throws Exception {
            return nativeMovement(kind, nativeMovements * 0.1D, 64D, nativeMovements * 0.2D, 10F, 20F, true);
        }

        ByteBuf nativeMovement(int kind, double x, double y, double z, float yaw, float pitch, boolean onGround) throws Exception {
            ByteBuf packet = Unpooled.buffer();
            Types.VAR_INT.writePrimitive(packet, kind);
            if (kind == 4 || kind == 6) {
                packet.writeDouble(x);
                packet.writeDouble(y);
                packet.writeDouble(z);
            }
            if (kind == 5 || kind == 6) {
                packet.writeFloat(yaw);
                packet.writeFloat(pitch);
            }
            packet.writeBoolean(onGround);
            nativeMovements++;
            return packet;
        }

        void move(int kind) throws Exception {
            ByteBuf packet = nativeMovement(kind);
            try { channel.writeOutbound(packet); }
            catch (Exception failure) {
                if (!(failure instanceof CancelCodecException)) throw failure;
                cancelledNativeWrites++;
            }
            channel.runPendingTasks();
            drain("M" + nativeMovements + " C03/0x" + Integer.toHexString(kind));
        }

        void tick() throws Exception {
            taskRuns++;
            if (!integrated || !ViaNativePlayerState.finishTick(user, player())) TICK_TASK.run(user, player());
            channel.runPendingTasks();
            drain("T" + taskRuns);
        }

        void queueMove(int kind) throws Exception {
            final ByteBuf packet = nativeMovement(kind);
            queueNative(packet);
        }

        void queueMove(int kind, double x, double y, double z, float yaw, float pitch, boolean onGround) throws Exception {
            queueNative(nativeMovement(kind, x, y, z, yaw, pitch, onGround));
        }

        void queueNative(final ByteBuf packet) {
            channel.eventLoop().execute(new Runnable() {
                @Override public void run() {
                    // Unlike EmbeddedChannel.writeOutbound(), this does not recursively drain
                    // later ticks before checking this write. Via lawfully consumes C08 after
                    // creating USE_ITEM; observe that failed original-write promise explicitly.
                    channel.writeAndFlush(packet).addListener(new ChannelFutureListener() {
                        @Override public void operationComplete(ChannelFuture future) {
                            if (future.isSuccess()) return;
                            Throwable cause = future.cause();
                            for (Throwable current = cause; current != null; current = current.getCause()) {
                                if (current instanceof CancelCodecException) {
                                    cancelledNativeWrites++;
                                    return;
                                }
                            }
                            nativeFailures.add(cause);
                        }
                    });
                }
            });
        }

        void queueInput(final int flags) {
            channel.eventLoop().execute(new Runnable() {
                @Override public void run() { ViaNativePlayerState.captureInput(user, flags); }
            });
        }

        void queueInput(final int flags, final Object nativePlayer) {
            channel.eventLoop().execute(new Runnable() {
                @Override public void run() { ViaNativePlayerState.captureInput(user, flags, nativePlayer); }
            });
        }

        void queueNativeFlags(final Object player,final boolean collision) {
            channel.eventLoop().execute(() -> ViaMovementPacketGuard.captureNativeFlags(user,player,collision));
        }

        void queueRotation(final float yaw, final float pitch) {
            channel.eventLoop().execute(new Runnable() {
                @Override public void run() { ViaNativePlayerState.captureRotation(user, yaw, pitch); }
            });
        }

        void queueUseIronShovel() throws Exception {
            ByteBuf packet = Unpooled.buffer();
            Types.VAR_INT.writePrimitive(packet, 0x08); // Actual 1.8 C08, not a fabricated modern USE_ITEM.
            packet.writeLong(-1L); // BlockPos(-1, -1, -1), the native use-in-air sentinel.
            packet.writeByte(255);
            packet.writeShort(256); // Native iron shovel item id.
            packet.writeByte(1);
            packet.writeShort(0);
            packet.writeByte(0); // NBT end tag (no compound).
            packet.writeByte(0);
            packet.writeByte(0);
            packet.writeByte(0);
            queueNative(packet);
        }

        void flush(String label) throws Exception {
            channel.runPendingTasks();
            drain(label);
        }

        void clearObservations() {
            wire.clear();
            packets.clear();
            counts.clear();
            nativeMovements = 0;
            taskRuns = 0;
            cancelledNativeWrites = 0;
        }

        void clientTickEnd(Method method) throws Exception {
            require(Via.getManager().getConnectionManager().getConnections().contains(user),
                    "Integration must retain the real registered connection");
            taskRuns++;
            method.invoke(Via.getPlatform());
        }

        void drain(String action) throws Exception {
            if (!nativeFailures.isEmpty()) {
                AssertionError failure = new AssertionError("Unexpected native codec failure during " + action);
                failure.initCause(nativeFailures.get(0));
                throw failure;
            }
            List<String> emitted = new ArrayList<String>();
            Object value;
            while ((value = channel.readOutbound()) != null) {
                require(value instanceof ByteBuf, "Wire output must be ByteBuf");
                ByteBuf packet = (ByteBuf) value;
                try {
                    int bytes = packet.readableBytes(), references = packet.refCnt();
                    int id = Types.VAR_INT.readPrimitive(packet);
                    String name = packetName(id);
                    wire.add(name);
                    counts.put(name, count(name) + 1);
                    WirePacket observed = body(name, id, bytes, references, packet);
                    packets.add(observed);
                    emitted.add(observed.describe());
                    require(!packet.isReadable(), "Every observed wire body must match its 26.3 type");
                    require(packet.refCnt() == references, "Wire inspection must preserve buffer ownership before releasing it");
                } finally { packet.release(); }
            }
            require(channel.readInbound() == null, "Movement replay must not invent native inbound traffic");
            System.out.println("  " + action + " -> " + emitted);
        }

        int count(String name) { Integer count = counts.get(name); return count == null ? 0 : count; }

        void summary(String label) {
            System.out.println("SUMMARY " + label + " nativeMovements=" + nativeMovements + " taskRuns=" + taskRuns
                    + " wire=" + wire + " counts=" + counts);
        }

        void close() {
            Via.getManager().getConnectionManager().onDisconnect(user);
            try { channel.finish(); } finally { clear(channel); }
        }
    }

    @SuppressWarnings("removal")
    public static void main(String[] args) {
        int exit = 0;
        try {
            System.setSecurityManager(new SecurityManager() {
                @Override public void checkPermission(Permission permission) { }
                @Override public void checkConnect(String host, int port) { throw new SecurityException("Offline movement replay forbids socket/DNS access"); }
                @Override public void checkListen(int port) { throw new SecurityException("Offline movement replay forbids listening sockets"); }
                @Override public void checkAccept(String host, int port) { throw new SecurityException("Offline movement replay forbids accepting sockets"); }
            });
            File config = new File(args[0]);
            integrated = args.length > 1 && "--integrated".equals(args[1]);
            if (!config.isDirectory() && !config.mkdirs()) throw new IllegalStateException("Cannot create test config");
            Files.write(new File(config, "viaversion.yml").toPath(),
                    "checkforupdates: false\ncheck-for-updates: false\n".getBytes(StandardCharsets.UTF_8));
            ViaClient.load(config, "movement-order-replay");
            require(ViaClient.ready(), "Via must load: " + ViaClient.problem());
            ViaClient.setDebug(false);
            System.out.println("ASSUMPTION omitted Join Game assigns initialized EntityTrackers clientEntityId=1 (ViaRewind and ticktask require it); T=real PlayerPacketsTickTask, M=native C03; only scheduler membership removed to disable automatic connection tasks");

            for (int kind = 3; kind <= 6; kind++) replay("single-kind-" + kind, kind, "MT");
            replay("tick-before-movement", 3, "TM");
            replay("two-native-ticks-before-task", 3, "MMT");
            replay("three-native-ticks-before-task", 3, "MMMT");
            replay("before-three-native-then-three-wallclock", 3, "MMMTTT");
            replay("after-three-paired-client-ticks", 3, "MTMTMT");
            replay("two-task-runs-between-native-ticks", 3, "MTTMT");
            replay("two-native-then-two-wallclock-ticks", 3, "MMTT");
            replay("extra-C06-plus-normal-one-client-tick", 6, "MMT");
            replay("extra-C06-followed-by-next-client-tick", 6, "MMTMT");
            replay("two-extra-C06-plus-normal-one-client-tick", 6, "MMMT");
            replay("alternating-client-and-wallclock", 4, repeat("MT", 20));
            replay("burst-20-client-ticks-then-20-wallclock", 3, repeat("M", 20) + repeat("T", 20));
            replay("idle-20-native-status-ticks", 3, repeat("MT", 20));
            replay("idle-20-wallclock-ticks-without-native", 3, repeat("T", 20));
            if (integrated) integrationChecks();
            System.out.println("PASS ViaMovementOrderCheck (" + assertions + " assertions; no sockets opened)");
        } catch (Throwable failure) {
            failure.printStackTrace();
            exit = 1;
        } finally { System.exit(exit); }
    }

    private static void replay(String label, int kind, String actions) throws Exception {
        System.out.println("SCENARIO " + label + " actions=" + actions);
        Fixture fixture = new Fixture();
        try {
            for (char action : actions.toCharArray()) {
                if (action == 'M') fixture.move(kind);
                else if (action == 'T') fixture.tick();
                else throw new IllegalArgumentException("Unknown action " + action);
            }
            fixture.summary(label);
            int movements = fixture.count("MOVE_PLAYER_STATUS_ONLY") + fixture.count("MOVE_PLAYER_POS")
                    + fixture.count("MOVE_PLAYER_ROT") + fixture.count("MOVE_PLAYER_POS_ROT");
            if (integrated && (kind == 4 || kind == 6)) {
                require(movements <= fixture.nativeMovements, "A modern tick must not gain additional position movements: " + label);
                requireOnePositionPerTick(fixture);
            } else require(movements == fixture.nativeMovements, "Native status/rotation or baseline movement must survive translation: " + label);
            if (label.startsWith("single-kind-")) {
                String[] names = {"MOVE_PLAYER_STATUS_ONLY", "MOVE_PLAYER_POS", "MOVE_PLAYER_ROT", "MOVE_PLAYER_POS_ROT"};
                requireWire(fixture, names[kind - 3], "CLIENT_TICK_END");
            }
            if (label.equals("before-three-native-then-three-wallclock")) {
                require(fixture.count("CLIENT_TICK_END") == (integrated ? 3 : 4),
                        "Three native ticks followed by three independent task runs expose the boolean skip deficit");
            }
            if (label.equals("after-three-paired-client-ticks")) {
                requireWire(fixture, "MOVE_PLAYER_STATUS_ONLY", "CLIENT_TICK_END", "MOVE_PLAYER_STATUS_ONLY",
                        "CLIENT_TICK_END", "MOVE_PLAYER_STATUS_ONLY", "CLIENT_TICK_END");
            }
            if (label.equals("burst-20-client-ticks-then-20-wallclock")) {
                require(fixture.count("CLIENT_TICK_END") == (integrated ? 20 : 38),
                        "Twenty native movements and twenty independent tasks must retain the observed diagnostic count");
            }
            if (label.equals("extra-C06-plus-normal-one-client-tick")) {
                requireWire(fixture, integrated
                        ? new String[]{"MOVE_PLAYER_POS_ROT", "CLIENT_TICK_END"}
                        : new String[]{"MOVE_PLAYER_POS_ROT", "CLIENT_TICK_END", "MOVE_PLAYER_POS_ROT", "PLAYER_INPUT"});
            }
            if (label.equals("two-extra-C06-plus-normal-one-client-tick")) {
                require(fixture.count("CLIENT_TICK_END") == (integrated ? 1 : 2),
                        "Three movements inside one client tick expose early movement-clock tick ends");
            }
        } finally { fixture.close(); }
    }

    private static void requireWire(Fixture fixture, String... expected) {
        require(fixture.wire.equals(Arrays.asList(expected)), "Wire order expected " + Arrays.toString(expected) + " got " + fixture.wire);
    }

    /** The exact 26.3 server invariant; a second hasPosition() before tick end is a disconnect. */
    private static void requireOnePositionPerTick(Fixture fixture) {
        boolean receivedPosition = false;
        for (WirePacket packet : fixture.packets) {
            if (packet.name.equals("CLIENT_TICK_END")) receivedPosition = false;
            else if (packet.hasPosition()) {
                require(!receivedPosition, "26.3 server would reject a second position in one tick: " + fixture.wire);
                receivedPosition = true;
            }
        }
    }

    private static void integrationChecks() throws Exception {
        // This is separate from direct task replay: it exercises the production platform hook,
        // its captured original Runnable, registered-user iteration and channel FIFO dispatch.
        Method method = Via.getPlatform().getClass().getMethod("onClientTickEnd");
        System.out.println("INTEGRATION native input snapshot -> real codecs -> platform finishTick; registered channel FIFO");
        guardChecks();
        nativeStateGuardChecks();
        nativePhysicsGuardChecks();
        nativeTerrainGuardChecks();
        nativeFlagsChecks(method);
        passengerNativeFlagsChecks(method);
        Fixture fixture = new Fixture(false);
        try {
            for (int i = 0; i < 3; i++) {
                fixture.queueInput(0); // Initial EMPTY must not emit an unnecessary input packet.
                fixture.queueMove(3);
                fixture.clientTickEnd(method);
            }
            fixture.channel.runPendingTasks();
            fixture.drain("3 queued native tick boundaries");
            requireWire(fixture, "MOVE_PLAYER_STATUS_ONLY", "CLIENT_TICK_END", "MOVE_PLAYER_STATUS_ONLY",
                    "CLIENT_TICK_END", "MOVE_PLAYER_STATUS_ONLY", "CLIENT_TICK_END");
            fixture.summary("integrated-three-queued-client-ticks");
        } finally { fixture.close(); }

        fixture = new Fixture(false);
        try {
            for (int i = 0; i < 20; i++) {
                fixture.queueInput(1);
                fixture.queueMove(4);
                fixture.clientTickEnd(method);
            }
            fixture.channel.runPendingTasks();
            fixture.drain("20 queued native tick boundaries");
            require(fixture.count("MOVE_PLAYER_POS") == 20 && fixture.count("CLIENT_TICK_END") == 20,
                    "Production hook must emit exactly one end per actual native tick without discarding movement");
            require(fixture.count("PLAYER_INPUT") == 1, "Held native input must remain change-only");
            require(fixture.wire.subList(0, 3).equals(Arrays.asList("PLAYER_INPUT", "MOVE_PLAYER_POS", "CLIENT_TICK_END")),
                    "The native input snapshot must precede movement and its tick end");
            requireInputs(fixture, 1);
            fixture.summary("integrated-20-client-ticks");
        } finally { fixture.close(); }

        fixture = new Fixture(false);
        try {
            fixture.queueInput(1);
            fixture.queueMove(6);
            fixture.queueMove(6);
            fixture.clientTickEnd(method);
            fixture.queueInput(0);
            fixture.queueMove(6);
            fixture.queueMove(6);
            fixture.queueMove(6);
            fixture.clientTickEnd(method);
            fixture.channel.runPendingTasks();
            fixture.drain("two native ticks with 2 and 3 C06 packets");
            requireWire(fixture, "PLAYER_INPUT", "MOVE_PLAYER_POS_ROT", "CLIENT_TICK_END",
                    "PLAYER_INPUT", "MOVE_PLAYER_POS_ROT", "CLIENT_TICK_END");
            requireInputs(fixture, 1, 0);
            require(fixture.count("MOVE_PLAYER_POS_ROT") == 2 && fixture.count("CLIENT_TICK_END") == 2,
                    "26.3 permits one position-bearing move per real native tick; extra C06 must not create ticks");
            requireOnePositionPerTick(fixture);
            fixture.summary("integrated-multiple-C06-per-native-tick");
        } finally { fixture.close(); }

        inputSnapshotChecks(method);
        playerIdentityChecks(method);
        heartbeatModelChecks(method);
        smallDeltaChecks(method);
        useItemRotationChecks(method);
        deferredPositionChecks(method);
    }

    private static void deferredPositionChecks(Method method) throws Exception {
        Fixture fixture = new Fixture(false);
        try {
            fixture.queueMove(6, 1D, 64D, 1D, 10F, 20F, true);
            fixture.queueMove(6, 2D, 65D, 3D, 30F, 40F, false);
            fixture.queueMove(6, 4D, 66D, 5D, 50F, 60F, false);
            fixture.clientTickEnd(method);
            fixture.queueMove(3); // Legacy has already updated lastReportedPos, so it is now stationary.
            fixture.clientTickEnd(method);
            fixture.flush("extra positions are carried by the next real stationary tick");
            requireWire(fixture, "MOVE_PLAYER_POS_ROT", "CLIENT_TICK_END", "MOVE_PLAYER_POS_ROT", "CLIENT_TICK_END");
            WirePacket first = fixture.packets.get(0), deferred = fixture.packets.get(2);
            require(first.x == 1D && first.y == 64D && first.z == 1D, "The first already-sent position remains unchanged");
            require(deferred.x == 4D && deferred.y == 66D && deferred.z == 5D,
                    "The last extra native position is carried into the next real tick");
            require(deferred.yaw == 50F && deferred.pitch == 60F, "Deferred native view remains paired with its position");
            requireOnePositionPerTick(fixture);
        } finally { fixture.close(); }

        fixture = new Fixture(false);
        try {
            fixture.queueMove(4, 1D, 64D, 1D, 0F, 0F, true);
            fixture.queueMove(4, 2D, 65D, 3D, 0F, 0F, false);
            fixture.clientTickEnd(method);
            fixture.queueMove(4, 9D, 70D, 8D, 0F, 0F, true);
            fixture.clientTickEnd(method);
            fixture.queueMove(3);
            fixture.clientTickEnd(method);
            fixture.flush("a newer native position supersedes the held extra position");
            requireWire(fixture, "MOVE_PLAYER_POS", "CLIENT_TICK_END", "MOVE_PLAYER_POS", "CLIENT_TICK_END",
                    "MOVE_PLAYER_STATUS_ONLY", "CLIENT_TICK_END");
            require(fixture.packets.get(2).x == 9D && fixture.packets.get(2).y == 70D,
                    "A newer real-tick position is not overwritten by an older extra packet");
            requireOnePositionPerTick(fixture);
        } finally { fixture.close(); }

        for (boolean newerLook : new boolean[]{false, true}) {
            fixture = new Fixture(false);
            try {
                fixture.queueMove(6, 1D, 64D, 1D, 10F, 20F, true);
                fixture.queueMove(6, 2D, 65D, 3D, 30F, 40F, false);
                fixture.queueMove(4, 4D, 66D, 5D, 0F, 0F, false);
                if (newerLook) fixture.queueMove(5, 0D, 0D, 0D, 70F, 80F, false);
                fixture.clientTickEnd(method);
                fixture.queueMove(3);
                fixture.clientTickEnd(method);
                fixture.flush("held C06 then C04 preserves the latest effective view; newerLook=" + newerLook);
                WirePacket deferred = fixture.packets.get(newerLook ? 3 : 2);
                require(deferred.x == 4D && deferred.y == 66D && deferred.z == 5D,
                        "A later position-only extra updates coordinates without losing the held view");
                if (newerLook) {
                    require(fixture.packets.get(1).yaw == 70F && deferred.name.equals("MOVE_PLAYER_POS"),
                            "A newer already-sent look must not be overwritten by an older held rotation");
                } else require(deferred.name.equals("MOVE_PLAYER_POS_ROT") && deferred.yaw == 30F && deferred.pitch == 40F,
                        "Held C06 rotation survives a following held position-only C04");
                requireOnePositionPerTick(fixture);
            } finally { fixture.close(); }
        }

        fixture = new Fixture(false);
        try {
            fixture.queueMove(6, 1D, 64D, 1D, 10F, 20F, true);
            fixture.queueMove(6, 2D, 65D, 3D, 30F, 40F, false);
            fixture.clientTickEnd(method);
            fixture.queueMove(4, 9D, 70D, 8D, 0F, 0F, true);
            fixture.clientTickEnd(method);
            fixture.flush("a new tick C04 replaces held position while preserving its unsent view");
            requireWire(fixture, "MOVE_PLAYER_POS_ROT", "CLIENT_TICK_END", "MOVE_PLAYER_POS_ROT", "CLIENT_TICK_END");
            WirePacket next = fixture.packets.get(2);
            require(next.x == 9D && next.y == 70D && next.z == 8D && next.yaw == 30F && next.pitch == 40F,
                    "A new position-only native move must include an older still-unsent view");
            requireOnePositionPerTick(fixture);
        } finally { fixture.close(); }

        fixture = new Fixture(false);
        try {
            final BackwardsStorables1_21_2 storables = fixture.user.storables(
                    Via.getManager().getProtocolManager().getProtocol(Protocol1_21_2To1_21.class));
            fixture.queueMove(4, 1D, 64D, 1D, 0F, 0F, true);
            fixture.queueMove(4, 2D, 65D, 3D, 0F, 0F, false);
            fixture.clientTickEnd(method);
            fixture.channel.eventLoop().execute(new Runnable() {
                @Override public void run() { storables.setClientVehicleStorage(new ClientVehicleStorage(2)); }
            });
            fixture.queueMove(3);
            fixture.clientTickEnd(method);
            fixture.channel.eventLoop().execute(new Runnable() {
                @Override public void run() { storables.setClientVehicleStorage(null); }
            });
            fixture.queueMove(3);
            fixture.clientTickEnd(method);
            fixture.flush("mounting discards a pre-vehicle held foot position");
            requireWire(fixture, "MOVE_PLAYER_POS", "CLIENT_TICK_END", "MOVE_PLAYER_STATUS_ONLY", "CLIENT_TICK_END",
                    "MOVE_PLAYER_STATUS_ONLY", "CLIENT_TICK_END");
            requireOnePositionPerTick(fixture);
        } finally { fixture.close(); }
    }

    private static void inputSnapshotChecks(Method method) throws Exception {
        Fixture fixture = new Fixture(false);
        try {
            for (int tick = 0; tick < 3; tick++) {
                fixture.queueInput(16); // Jump remains held while vertical deltas change.
                fixture.queueMove(4, 0D, 64D + new double[]{0.42D, 0.75D, 0.90D}[tick], 0D, 0F, 0F, false);
                fixture.clientTickEnd(method);
            }
            fixture.queueInput(0);
            fixture.queueMove(4, 0D, 64.98D, 0D, 0F, 0F, false);
            fixture.clientTickEnd(method);
            fixture.flush("held jump for three native ticks, then release while still airborne");
            requireInputs(fixture, 16, 0);
            require(fixture.count("CLIENT_TICK_END") == 4 && fixture.count("MOVE_PLAYER_POS") == 4,
                    "Held jump and release must not alter the number of movements or native tick ends");
            require(fixture.wire.subList(0, 3).equals(Arrays.asList("PLAYER_INPUT", "MOVE_PLAYER_POS", "CLIENT_TICK_END")),
                    "Held jump input must precede its first airborne movement");
            require(fixture.wire.subList(fixture.wire.size() - 3, fixture.wire.size())
                    .equals(Arrays.asList("PLAYER_INPUT", "MOVE_PLAYER_POS", "CLIENT_TICK_END")),
                    "Jump release must be transmitted before the next airborne movement");
            fixture.summary("held-jump-three-ticks-then-release");
        } finally { fixture.close(); }

        fixture = new Fixture(false);
        try {
            fixture.queueInput(1);
            fixture.queueMove(4, 0D, 64D, 0D, 0F, 0F, true);
            fixture.clientTickEnd(method);
            for (int tick = 1; tick <= 2; tick++) {
                fixture.queueInput(0);
                fixture.queueMove(4, 0D, 64D, tick * 0.1D, 0F, 0F, true);
                fixture.clientTickEnd(method);
            }
            fixture.flush("release W while position continues from inertia");
            requireInputs(fixture, 1, 0);
            require(fixture.count("CLIENT_TICK_END") == 3, "Coasting after key release remains three real ticks");
            fixture.summary("W-release-preserves-inertia-without-reasserting-input");
        } finally { fixture.close(); }

        fixture = new Fixture(false);
        try {
            for (int tick = 0; tick < 3; tick++) {
                fixture.queueInput(1); // Holding W against a wall must not become EMPTY from zero delta.
                fixture.queueMove(4, 2D, 64D, 2D, 0F, 0F, true);
                fixture.clientTickEnd(method);
            }
            fixture.queueInput(0);
            fixture.queueMove(3);
            fixture.clientTickEnd(method);
            fixture.flush("hold W against a wall for three ticks, then release");
            requireInputs(fixture, 1, 0);
            require(fixture.count("CLIENT_TICK_END") == 4, "A wall must not fabricate additional native tick ends");
            fixture.summary("W-against-wall-is-input-even-with-zero-position-delta");
        } finally { fixture.close(); }

        fixture = new Fixture(false);
        try {
            for (int flags : new int[]{3, 12, 0}) {
                fixture.queueInput(flags);
                fixture.queueMove(3);
                fixture.clientTickEnd(method);
            }
            fixture.flush("opposing W+S and A+D snapshot bits, then EMPTY");
            requireInputs(fixture, 3, 12, 0);
            requireWire(fixture, "PLAYER_INPUT", "MOVE_PLAYER_STATUS_ONLY", "CLIENT_TICK_END",
                    "PLAYER_INPUT", "MOVE_PLAYER_STATUS_ONLY", "CLIENT_TICK_END",
                    "PLAYER_INPUT", "MOVE_PLAYER_STATUS_ONLY", "CLIENT_TICK_END");
            fixture.summary("opposing-direction-snapshot-bits-are-preserved");
        } finally { fixture.close(); }

        fixture = new Fixture(false);
        try {
            for (int tick = 0; tick < 3; tick++) {
                fixture.queueMove(4, tick * 0.1D, 64D + tick * 0.42D, tick * 0.2D, 0F, 0F, false);
                fixture.clientTickEnd(method); // Deliberately no captureInput call.
            }
            fixture.flush("no captured input despite movement and jump-like deltas");
            require(fixture.count("PLAYER_INPUT") == 0, "Missing capture must remain E-only, never fall back to delta inference");
            requireWire(fixture, "MOVE_PLAYER_POS", "CLIENT_TICK_END", "MOVE_PLAYER_POS", "CLIENT_TICK_END", "MOVE_PLAYER_POS", "CLIENT_TICK_END");
            fixture.summary("missing-native-capture-does-not-enable-delta-inference");
        } finally { fixture.close(); }

        fixture = new Fixture(false);
        try {
            final BackwardsStorables1_21_2 storables = fixture.user.storables(
                    Via.getManager().getProtocolManager().getProtocol(Protocol1_21_2To1_21.class));
            fixture.queueInput(1);
            fixture.queueMove(3);
            fixture.clientTickEnd(method);
            // Deliberately seed the exact storable, rather than claiming to replay a full ride.
            fixture.channel.eventLoop().execute(new Runnable() {
                @Override public void run() { storables.setClientVehicleStorage(new ClientVehicleStorage(2)); }
            });
            fixture.queueMove(3);
            fixture.clientTickEnd(method);
            fixture.channel.eventLoop().execute(new Runnable() {
                @Override public void run() { storables.setClientVehicleStorage(null); }
            });
            fixture.queueInput(1); // Same held key must be reasserted after the vehicle fallback.
            fixture.queueMove(3);
            fixture.clientTickEnd(method);
            fixture.flush("seeded vehicle storable fallback, then return to foot with unchanged W");
            requireInputs(fixture, 1, 1);
            requireWire(fixture, "PLAYER_INPUT", "MOVE_PLAYER_STATUS_ONLY", "CLIENT_TICK_END",
                    "MOVE_PLAYER_STATUS_ONLY", "CLIENT_TICK_END", "PLAYER_INPUT", "MOVE_PLAYER_STATUS_ONLY", "CLIENT_TICK_END");
            require(fixture.count("CLIENT_TICK_END") == 3, "Vehicle fallback and native foot dispatch must share exactly one end per native tick");
            fixture.summary("seeded-vehicle-to-foot-reasserts-dirty-held-input");
        } finally { fixture.close(); }

        fixture = new Fixture(false);
        try {
            final UserConnectionImpl connection = fixture.user;
            fixture.queueInput(1);
            fixture.queueMove(6, 0D, 64D, 0D, 10F, 20F, true);
            fixture.clientTickEnd(method);
            fixture.channel.eventLoop().execute(new Runnable() {
                @Override public void run() { connection.getProtocolInfo().setServerState(State.CONFIGURATION); }
            });
            fixture.queueInput(16);
            fixture.queueRotation(91.5F, -22.5F);
            fixture.clientTickEnd(method);
            fixture.channel.eventLoop().execute(new Runnable() {
                @Override public void run() { connection.getProtocolInfo().setServerState(State.PLAY); }
            });
            fixture.queueMove(4, 0.1D, 64.42D, 0.2D, 0F, 0F, false);
            fixture.clientTickEnd(method); // No new input capture on resumption.
            fixture.flush("configuration-state guard, then resume PLAY without captured input");
            requireInputs(fixture, 1);
            requireWire(fixture, "PLAYER_INPUT", "MOVE_PLAYER_POS_ROT", "CLIENT_TICK_END", "MOVE_PLAYER_POS", "CLIENT_TICK_END");
            PlayerRotationStorage rotation = fixture.user.get(PlayerRotationStorage.class);
            require(Float.floatToIntBits(rotation.yaw()) == Float.floatToIntBits(10F)
                    && Float.floatToIntBits(rotation.pitch()) == Float.floatToIntBits(20F),
                    "Configuration capture must leave the last valid PLAY rotation snapshot unchanged");
            require(fixture.count("CLIENT_TICK_END") == 2, "Configuration must not add an end, and resumed PLAY must retain E-only dispatch");
            fixture.summary("configuration-state-resume-does-not-reenable-inferred-input");
        } finally { fixture.close(); }
    }

    private static void requireInputs(Fixture fixture, int... expected) {
        List<Integer> flags = new ArrayList<Integer>();
        for (WirePacket packet : fixture.packets) {
            if (!packet.name.equals("PLAYER_INPUT")) continue;
            flags.add(packet.flags);
            require(packet.id == 0x2B && packet.bytes == 2, "26.3 input must contain its wire id and one flags byte");
        }
        List<Integer> wanted = new ArrayList<Integer>();
        for (int flag : expected) wanted.add(flag);
        require(flags.equals(wanted), "Native input flags expected " + wanted + " got " + flags);
    }

    private static void playerIdentityChecks(Method method) throws Exception {
        Fixture fixture = new Fixture(false);
        try {
            Object playerA = new Object(), playerB = new Object(), playerC = new Object();
            Object[] players = {playerA, playerA, playerB, playerB, playerC, playerC};
            int[] flags = {1, 1, 1, 1, 0, 0};
            for (int tick = 0; tick < players.length; tick++) {
                fixture.queueInput(flags[tick], players[tick]);
                fixture.queueMove(3);
                fixture.clientTickEnd(method);
            }
            fixture.flush("same-player held input, replacement player held input, replacement player EMPTY");
            requireInputs(fixture, 1, 1);
            requireWire(fixture, "PLAYER_INPUT", "MOVE_PLAYER_STATUS_ONLY", "CLIENT_TICK_END",
                    "MOVE_PLAYER_STATUS_ONLY", "CLIENT_TICK_END", "PLAYER_INPUT", "MOVE_PLAYER_STATUS_ONLY", "CLIENT_TICK_END",
                    "MOVE_PLAYER_STATUS_ONLY", "CLIENT_TICK_END", "MOVE_PLAYER_STATUS_ONLY", "CLIENT_TICK_END",
                    "MOVE_PLAYER_STATUS_ONLY", "CLIENT_TICK_END");
            require(fixture.nativeMovements == 6 && fixture.count("CLIENT_TICK_END") == 6,
                    "Respawn input identity must not change movement/end counts");
            fixture.summary("player-identity-held-input-reasserted-and-new-EMPTY-deduplicated");
        } finally { fixture.close(); }

        fixture = new Fixture(false);
        try {
            final UserConnectionImpl connection = fixture.user;
            Object playerA = new Object(), playerB = new Object();
            fixture.queueInput(1, playerA);
            fixture.queueMove(3);
            fixture.clientTickEnd(method);
            fixture.channel.eventLoop().execute(new Runnable() {
                @Override public void run() { connection.getProtocolInfo().setServerState(State.CONFIGURATION); }
            });
            fixture.queueInput(1, playerB); // An ineligible capture must not replace the valid identity.
            fixture.clientTickEnd(method);
            fixture.channel.eventLoop().execute(new Runnable() {
                @Override public void run() { connection.getProtocolInfo().setServerState(State.PLAY); }
            });
            fixture.queueInput(1, playerA);
            fixture.queueMove(3);
            fixture.clientTickEnd(method);
            fixture.queueInput(1, playerB);
            fixture.queueMove(3);
            fixture.clientTickEnd(method);
            fixture.flush("configuration ignores replacement identity; a real PLAY replacement still reasserts held input");
            requireInputs(fixture, 1, 1);
            requireWire(fixture, "PLAYER_INPUT", "MOVE_PLAYER_STATUS_ONLY", "CLIENT_TICK_END",
                    "MOVE_PLAYER_STATUS_ONLY", "CLIENT_TICK_END", "PLAYER_INPUT", "MOVE_PLAYER_STATUS_ONLY", "CLIENT_TICK_END");
            require(fixture.count("CLIENT_TICK_END") == 3, "Guarded identity capture must not add a configuration tick end");
            fixture.summary("player-identity-guard-preserves-last-valid-PLAY-player");
        } finally { fixture.close(); }

        fixture = new Fixture(false);
        try {
            final BackwardsStorables1_21_2 storables = fixture.user.storables(
                    Via.getManager().getProtocolManager().getProtocol(Protocol1_21_2To1_21.class));
            Object firstNativePlayer = new Object();
            // Start mounted before any native input/identity capture. The actual vehicle
            // dispatch marks input dirty even though the stored input is initially EMPTY.
            fixture.channel.eventLoop().execute(new Runnable() {
                @Override public void run() { storables.setClientVehicleStorage(new ClientVehicleStorage(2)); }
            });
            fixture.queueMove(3);
            fixture.clientTickEnd(method);
            fixture.channel.eventLoop().execute(new Runnable() {
                @Override public void run() { storables.setClientVehicleStorage(null); }
            });
            fixture.queueInput(0, firstNativePlayer);
            fixture.queueMove(3);
            fixture.clientTickEnd(method);
            fixture.flush("initially mounted, then first native identity returns to foot with EMPTY input");
            requireInputs(fixture, 0);
            requireWire(fixture, "MOVE_PLAYER_STATUS_ONLY", "CLIENT_TICK_END", "PLAYER_INPUT", "MOVE_PLAYER_STATUS_ONLY", "CLIENT_TICK_END");
            require(fixture.nativeMovements == 2 && fixture.count("CLIENT_TICK_END") == 2,
                    "First identity must preserve vehicle-dirty EMPTY reassertion without adding movement or ends");
            fixture.summary("first-player-identity-preserves-initial-vehicle-dirty-EMPTY");
        } finally { fixture.close(); }
    }

    private static void nativeFlagsChecks(Method method) throws Exception {
        Fixture fixture=new Fixture(false);
        try {
            Object player=new Object();
            fixture.queueNativeFlags(player,false);
            seedPosition(fixture,method,7.25D,64D,-9.5D);
            int reminder=0;
            for(int tick=1;tick<=63;tick++) {
                fixture.queueNativeFlags(player,false);
                fixture.queueInput(0);
                boolean position=reminder>=ViaNativePlayerState.reminderTicks(fixture.user,20);
                fixture.queueMove(position?4:3,7.25D,64D,-9.5D,0F,0F,true);
                if(position)reminder=0;else reminder++;
                fixture.clientTickEnd(method);
            }
            fixture.flush("native captured flags, 63 stationary ticks");
            List<Integer> positions=new ArrayList<Integer>();int tick=1;
            for(WirePacket packet:fixture.packets) {
                if(packet.hasPosition())positions.add(tick);
                if(packet.name.equals("CLIENT_TICK_END"))tick++;
            }
            require(positions.equals(Arrays.asList(20,40,60)),"Native captured idle heartbeat exactly matches original 26.3 ticks");
            require(fixture.count("MOVE_PLAYER_STATUS_ONLY")==0,"Unchanged native flags emit no status-only packets");
            require(fixture.count("CLIENT_TICK_END")==63,"Suppressing status does not suppress real tick boundaries");
            require(fixture.count("PLAYER_INPUT")==0,"Idle input remains change-only");
            fixture.clearObservations();
            fixture.queueNativeFlags(player,true);fixture.queueMove(3);fixture.clientTickEnd(method);
            fixture.queueNativeFlags(player,true);fixture.queueMove(3);fixture.clientTickEnd(method);
            fixture.queueNativeFlags(player,false);fixture.queueMove(3);fixture.clientTickEnd(method);
            fixture.queueNativeFlags(player,true);fixture.queueMove(5);fixture.clientTickEnd(method);
            fixture.queueNativeFlags(player,false);fixture.queueMove(4,1D,64D,2D,0F,0F,false);fixture.clientTickEnd(method);
            fixture.queueNativeFlags(player,false);fixture.queueMove(3,1D,64D,2D,0F,0F,false);fixture.clientTickEnd(method);
            fixture.flush("native ground and horizontal collision transitions");
            List<Integer> flags=new ArrayList<Integer>();
            for(WirePacket packet:fixture.packets)if(packet.name.startsWith("MOVE_PLAYER_"))flags.add(packet.flags);
            require(flags.equals(Arrays.asList(3,1,3,0)),"All sent movements carry exact native ground/collision flags: "+flags);
            require(fixture.count("MOVE_PLAYER_STATUS_ONLY")==2,"Horizontal-only changes produce exactly one status per change");
            require(fixture.count("CLIENT_TICK_END")==6,"Every changed or unchanged native frame has one tick end");
        } finally {fixture.close();}
    }

    private static void passengerNativeFlagsChecks(Method method)throws Exception {
        final Fixture fixture=new Fixture(false);
        try {
            Object player=new Object();fixture.queueNativeFlags(player,true);
            fixture.queueMove(4,1D,64D,2D,0F,0F,true);fixture.clientTickEnd(method);
            final BackwardsStorables1_21_2 storables=fixture.user.storables(Via.getManager().getProtocolManager().getProtocol(Protocol1_21_2To1_21.class));
            fixture.channel.eventLoop().execute(()->storables.setClientVehicleStorage(new ClientVehicleStorage(2)));
            fixture.queueMove(5,1D,64D,2D,0F,0F,false);fixture.clientTickEnd(method);
            fixture.channel.eventLoop().execute(()->storables.setClientVehicleStorage(null));
            fixture.queueNativeFlags(player,true);fixture.queueMove(3,1D,64D,2D,0F,0F,true);fixture.clientTickEnd(method);
            fixture.flush("first passenger tick and walking flag history across dismount");
            List<Integer> flags=new ArrayList<Integer>();for(WirePacket packet:fixture.packets)if(packet.name.startsWith("MOVE_PLAYER_"))flags.add(packet.flags);
            require(flags.equals(Arrays.asList(3,0)),"Passenger rotation ignores prior native foot collision snapshot: "+flags);
            require(fixture.count("MOVE_PLAYER_STATUS_ONLY")==0,"Passenger rotation does not change walking lastFlags or create a dismount status");
            require(fixture.count("CLIENT_TICK_END")==3,"Mount/dismount retains one real tick boundary per frame");
        } finally {fixture.close();}
    }

    private static void heartbeatModelChecks(Method method) throws Exception {
        heartbeatModel(method, false);
        heartbeatModel(method, true);
    }

    private static void heartbeatModel(Method method, boolean modern) throws Exception {
        Fixture fixture = new Fixture(false);
        try {
            seedPosition(fixture, method, 7.25D, 64D, -9.5D);
            int positionUpdateTicks = 0;
            for (int tick = 1; tick <= 63; tick++) {
                int limit = modern ? ViaNativePlayerState.reminderTicks(fixture.user, 20) : 20;
                // Exact native 1.8 ordering verified in EntityPlayerSP bytecode: compare,
                // choose C03/C04, increment, then reset when the chosen packet has position.
                boolean position = positionUpdateTicks >= limit;
                fixture.queueInput(0);
                fixture.queueMove(position ? 4 : 3, 7.25D, 64D, -9.5D, 0F, 0F, true);
                ++positionUpdateTicks;
                if (position) positionUpdateTicks = 0;
                fixture.clientTickEnd(method);
            }
            fixture.flush(modern ? "63 idle ticks with actual reminderTicks helper" : "63 idle ticks with legacy constant 20");
            List<Integer> positionTicks = new ArrayList<Integer>();
            int tick = 0, withoutPosition = 0, maximumWithoutPosition = 0;
            for (WirePacket packet : fixture.packets) {
                if (!packet.name.startsWith("MOVE_PLAYER_")) continue;
                tick++;
                if (packet.hasPosition()) {
                    positionTicks.add(tick);
                    withoutPosition = 0;
                    requirePosition(packet, 7.25D, 64D, -9.5D);
                } else {
                    maximumWithoutPosition = Math.max(maximumWithoutPosition, ++withoutPosition);
                }
            }
            require(positionTicks.equals(modern ? Arrays.asList(20, 40, 60) : Arrays.asList(21, 42, 63)),
                    "Native heartbeat position ticks must reflect the real helper and native increment order: " + positionTicks);
            require(maximumWithoutPosition == (modern ? 19 : 20), "Heartbeat must expose the exact legacy/modern no-position run");
            require(tick == 63 && fixture.nativeMovements == 63 && fixture.count("CLIENT_TICK_END") == 63,
                    "Heartbeat compatibility must change movement shape, not the movement/end counts");
            require(fixture.count("PLAYER_INPUT") == 0, "Idle EMPTY snapshots must not emit redundant input");
            fixture.summary(modern ? "heartbeat-helper-native20-interval" : "heartbeat-legacy-native21-interval");
        } finally { fixture.close(); }
    }

    private static void seedPosition(Fixture fixture, Method method, double x, double y, double z) throws Exception {
        fixture.queueMove(4, x, y, z, 0F, 0F, true);
        fixture.clientTickEnd(method);
        fixture.flush("seed last native transmitted position (outside measured ticks)");
        fixture.clearObservations();
    }

    private static void smallDeltaChecks(Method method) throws Exception {
        for (boolean modern : new boolean[]{false, true}) {
            Fixture fixture = new Fixture(false);
            try {
                double oldX = 100D, x = oldX + 0.0196D, y = 64D, z = -20D;
                seedPosition(fixture, method, oldX, y, z);
                double threshold = modern ? ViaNativePlayerState.positionThreshold(fixture.user, 9.0E-4D) : 9.0E-4D;
                double delta = x - oldX;
                boolean position = delta * delta > threshold;
                fixture.queueInput(0);
                fixture.queueMove(position ? 4 : 3, x, y, z, 0F, 0F, true);
                fixture.clientTickEnd(method);
                fixture.flush(modern ? "0.0196 delta with actual positionThreshold helper" : "0.0196 delta with legacy position threshold");
                require(position == modern, "Small real delta must be status under the legacy threshold and position under the modern threshold");
                requireWire(fixture, modern ? "MOVE_PLAYER_POS" : "MOVE_PLAYER_STATUS_ONLY", "CLIENT_TICK_END");
                if (modern) requirePosition(fixture.packets.get(0), x, y, z);
                require(fixture.nativeMovements == 1 && fixture.count("CLIENT_TICK_END") == 1,
                        "Small-delta compatibility must not add movement or tick-end packets");
                fixture.summary(modern ? "small-delta-modern-real-position" : "small-delta-legacy-status");
            } finally { fixture.close(); }
        }
    }

    private static void requirePosition(WirePacket packet, double x, double y, double z) {
        require(packet.hasPosition() && Double.doubleToLongBits(packet.x) == Double.doubleToLongBits(x)
                && Double.doubleToLongBits(packet.y) == Double.doubleToLongBits(y)
                && Double.doubleToLongBits(packet.z) == Double.doubleToLongBits(z),
                "Real native position coordinates must survive the full codec bit-for-bit");
    }

    private static void useItemRotationChecks(Method method) throws Exception {
        Fixture fixture = new Fixture(false);
        try {
            fixture.queueMove(5, 0D, 64D, 0D, 10F, 20F, true);
            fixture.queueUseIronShovel(); // Control: only the prior native C05 rotation exists.
            fixture.clientTickEnd(method);
            fixture.queueRotation(137.25F, -32.5F);
            fixture.queueUseIronShovel();
            fixture.clientTickEnd(method);
            fixture.flush("iron-shovel C08 use-in-air, then fresh rotation snapshot before a second C08");
            requireWire(fixture, "MOVE_PLAYER_ROT", "USE_ITEM", "CLIENT_TICK_END", "USE_ITEM", "CLIENT_TICK_END");
            List<WirePacket> uses = new ArrayList<WirePacket>();
            for (WirePacket packet : fixture.packets) if (packet.name.equals("USE_ITEM")) uses.add(packet);
            require(uses.size() == 2, "Each native use-in-air C08 must produce one real modern USE_ITEM");
            WirePacket control = uses.get(0), updated = uses.get(1);
            require(Float.floatToIntBits(control.yaw) == Float.floatToIntBits(10F)
                    && Float.floatToIntBits(control.pitch) == Float.floatToIntBits(20F),
                    "The control USE_ITEM must reflect the old native C05 rotation");
            require(Float.floatToIntBits(updated.yaw) == Float.floatToIntBits(137.25F)
                    && Float.floatToIntBits(updated.pitch) == Float.floatToIntBits(-32.5F),
                    "USE_ITEM must read the fresh native snapshot without another C05");
            require(control.id == 0x43 && updated.id == 0x43 && control.hand == 0 && updated.hand == control.hand,
                    "Iron shovel use must keep the 26.3 main-hand wire packet identity");
            require(updated.sequence == control.sequence, "Rotation capture must not replace or adjust Via's use-item sequence");
            require(control.bytes == updated.bytes, "Rotation capture must only update the existing float fields");
            require(fixture.count("PLAYER_INPUT") == 0 && fixture.count("MOVE_PLAYER_ROT") == 1 && fixture.count("CLIENT_TICK_END") == 2,
                    "Rotation snapshots must not invent input, rotation movement or extra tick ends");
            require(fixture.cancelledNativeWrites == 2, "Via must consume both original C08 packets after emitting their USE_ITEM replacements");
            fixture.summary("native-C08-uses-fresh-snapshot-with-original-Via-sequence");
        } finally { fixture.close(); }
    }

    private static void guardChecks() throws Exception {
        Method movement = Class.forName("xyz.daikirai.via.modern.ViaClientTickClock")
                .getDeclaredMethod("isNativeMovement", UserConnection.class, ByteBuf.class);
        movement.setAccessible(true);
        Fixture fixture = new Fixture();
        try {
            ByteBuf packet = Unpooled.buffer();
            try {
                packet.writeByte(0x7E);
                packet.writeByte(3);
                packet.writeBoolean(true);
                packet.readerIndex(1);
                int reader = packet.readerIndex(), writer = packet.writerIndex(), references = packet.refCnt();
                require(matches(movement, fixture.user, packet), "Native 1.8 PLAY -> modern PLAY movement must use the client clock");
                for (int id = 3; id <= 6; id++) {
                    packet.setByte(1, id);
                    require(matches(movement, fixture.user, packet), "All four C03 variants must use the native tick clock");
                }
                for (int id : new int[]{0, 2, 7, 0x17}) {
                    packet.setByte(1, id);
                    require(!matches(movement, fixture.user, packet), "Nonmovement packets must retain their existing behavior");
                }
                packet.setByte(1, 3);
                for (State state : new State[]{State.HANDSHAKE, State.LOGIN, State.CONFIGURATION}) {
                    fixture.user.getProtocolInfo().setClientState(state);
                    require(!matches(movement, fixture.user, packet), "Client " + state + " must be outside the PLAY clock scope");
                    fixture.user.getProtocolInfo().setClientState(State.PLAY);
                    fixture.user.getProtocolInfo().setServerState(state);
                    require(!matches(movement, fixture.user, packet), "Server " + state + " must be outside the PLAY clock scope");
                    fixture.user.getProtocolInfo().setServerState(State.PLAY);
                }
                fixture.user.getProtocolInfo().setServerProtocolVersion(ProtocolVersion.v1_21);
                require(!matches(movement, fixture.user, packet), "Pre-1.21.2 targets must retain the existing behavior");
                fixture.user.getProtocolInfo().setServerProtocolVersion(ProtocolVersion.getProtocol(777));
                fixture.user.getProtocolInfo().setProtocolVersion(ProtocolVersion.v1_9);
                require(!matches(movement, fixture.user, packet), "A different native version must retain the existing behavior");
                fixture.user.getProtocolInfo().setProtocolVersion(ProtocolVersion.v1_8);
                fixture.user.setActive(false);
                require(!matches(movement, fixture.user, packet), "Inactive connections must not use the native movement hook");
                fixture.user.setActive(true);
                require(packet.readerIndex() == reader && packet.writerIndex() == writer && packet.refCnt() == references,
                        "Clock inspection must preserve buffer positions and ownership");
            } finally { packet.release(); }
            ByteBuf empty = Unpooled.buffer();
            try { require(!matches(movement, fixture.user, empty), "An empty buffer cannot be native movement"); }
            finally { empty.release(); }
            System.out.println("GUARDS native47/modern777/bothPLAY only; HANDSHAKE, LOGIN, CONFIGURATION, pre-1.21.2, other-native, inactive, nonmovement and empty preserved");
        } finally { fixture.close(); }
    }

    private static void nativeStateGuardChecks() throws Exception {
        require(!ViaNativePlayerState.isModernConnection(null), "A missing connection must not activate native-state compatibility");
        require(ViaNativePlayerState.reminderTicks(null, 20) == 20, "A missing connection preserves the legacy reminder");
        require(ViaNativePlayerState.positionThreshold(null, 9.0E-4D) == 9.0E-4D, "A missing connection preserves the legacy position threshold");
        require(!ViaNativePlayerState.finishTick(null, null), "A missing connection must defer to existing dispatch");
        Fixture fixture = new Fixture();
        try {
            require(ViaNativePlayerState.isModernConnection(fixture.user), "Real native47 -> 777 PLAY must activate native state");
            require(ViaNativePlayerState.reminderTicks(fixture.user, 20) == 19, "Native post-increment reminder must compare against 19 for modern20 cadence");
            require(Double.doubleToLongBits(ViaNativePlayerState.positionThreshold(fixture.user, 9.0E-4D))
                    == Double.doubleToLongBits(4.0E-8D), "Native modern position reporting must use the exact modern squared threshold");
            require(!ViaNativePlayerState.finishTick(fixture.user, null), "Missing PlayerStorage must preserve the platform fallback");
            fixture.queueInput(0);
            fixture.flush("initial EMPTY native snapshot");
            require(fixture.wire.isEmpty(), "Initial EMPTY must not emit a redundant PLAYER_INPUT");
            for (State state : new State[]{State.HANDSHAKE, State.LOGIN, State.CONFIGURATION}) {
                fixture.user.getProtocolInfo().setClientState(state);
                requireNativeStateInactive(fixture, "client " + state);
                fixture.user.getProtocolInfo().setClientState(State.PLAY);
                fixture.user.getProtocolInfo().setServerState(state);
                requireNativeStateInactive(fixture, "server " + state);
                fixture.user.getProtocolInfo().setServerState(State.PLAY);
            }
            fixture.user.getProtocolInfo().setServerProtocolVersion(ProtocolVersion.v1_21);
            requireNativeStateInactive(fixture, "pre-1.21.2 target");
            fixture.user.getProtocolInfo().setServerProtocolVersion(ProtocolVersion.getProtocol(777));
            fixture.user.getProtocolInfo().setProtocolVersion(ProtocolVersion.v1_9);
            requireNativeStateInactive(fixture, "other native version");
            fixture.user.getProtocolInfo().setProtocolVersion(ProtocolVersion.v1_8);
            fixture.user.setActive(false);
            requireNativeStateInactive(fixture, "inactive connection");
            fixture.user.setActive(true);

            Protocol1_21_2To1_21 protocol = Via.getManager().getProtocolManager().getProtocol(Protocol1_21_2To1_21.class);
            BackwardsStorables1_21_2 storables = fixture.user.storables(protocol);
            storables.setClientVehicleStorage(new ClientVehicleStorage(2));
            require(!ViaNativePlayerState.finishTick(fixture.user, fixture.player()), "Vehicle dispatch must retain the original Via task");
            fixture.flush("vehicle native-state guard without running its fallback");
            require(fixture.wire.isEmpty(), "Deferring a vehicle tick must not itself send a second tick end");
            storables.setClientVehicleStorage(null);
            System.out.println("NATIVE STATE GUARDS scoped helpers/capture/finish, initial EMPTY, vehicle fallback preserved");
        } finally { fixture.close(); }
    }

    private static void nativePhysicsGuardChecks() throws Exception {
        requirePhysicsScope(null, 0, false, false, "missing connection");
        Fixture fixture = new Fixture();
        try {
            requirePhysicsScope(fixture.user, 2, true, true, "native47 -> 26.3 PLAY");
            ProtocolVersion[] targets = {ProtocolVersion.v1_8, ProtocolVersion.v1_9,
                    ProtocolVersion.v1_13_2, ProtocolVersion.v1_14,
                    ProtocolVersion.v1_21_4, ProtocolVersion.v1_21_5, ProtocolVersion.getProtocol(777)};
            int[] modes = {0, 1, 1, 1, 1, 2, 2};
            for (int i = 0; i < targets.length; i++) {
                fixture.user.getProtocolInfo().setServerProtocolVersion(targets[i]);
                requirePhysicsScope(fixture.user, modes[i], i != 0, i >= 3, "target " + targets[i]);
            }
            for (State state : new State[]{State.HANDSHAKE, State.LOGIN, State.CONFIGURATION}) {
                fixture.user.getProtocolInfo().setClientState(state);
                requirePhysicsScope(fixture.user, 0, false, false, "client " + state);
                fixture.user.getProtocolInfo().setClientState(State.PLAY);
                fixture.user.getProtocolInfo().setServerState(state);
                requirePhysicsScope(fixture.user, 0, false, false, "server " + state);
                fixture.user.getProtocolInfo().setServerState(State.PLAY);
            }
            fixture.user.getProtocolInfo().setProtocolVersion(ProtocolVersion.v1_9);
            requirePhysicsScope(fixture.user, 0, false, false, "other native version");
            fixture.user.getProtocolInfo().setProtocolVersion(ProtocolVersion.v1_8);
            fixture.user.setActive(false);
            requirePhysicsScope(fixture.user, 0, false, false, "inactive translation");
            fixture.user.setActive(true);
            UserConnection serverSide = new UserConnectionImpl(fixture.channel, false);
            requirePhysicsScope(serverSide, 0, false, false, "server-side user");
            require(fixture.wire.isEmpty(), "Physics scope checks must not emit any packets");
            System.out.println("PHYSICS GUARDS native47/bothPLAY; lily >=1.9, sneak >=1.14, vector cutoff >=1.21.5; other native, inactive, server-side and prePLAY preserved");
        } finally { fixture.close(); }
    }

    private static void nativeTerrainGuardChecks() throws Exception {
        require(!ViaNativePlayerState.usesModernTerrainPhysics(null), "Missing user keeps native terrain physics");
        require(!ViaNativePlayerState.usesModernInteractionPackets(null), "Missing user keeps native interaction packets");
        Fixture fixture = new Fixture();
        try {
            ProtocolVersion[] targets = {ProtocolVersion.v1_8, ProtocolVersion.v1_9,
                    ProtocolVersion.v1_21_5, ProtocolVersion.v26_1, ProtocolVersion.v26_2, ProtocolVersion.v26_3};
            for (ProtocolVersion target : targets) {
                fixture.user.getProtocolInfo().setServerProtocolVersion(target);
                require(ViaNativePlayerState.usesModernTerrainPhysics(fixture.user) == target.equals(ProtocolVersion.v26_3),
                        "Exact tested 26.3 terrain scope, target " + target);
                require(ViaNativePlayerState.usesModernInteractionPackets(fixture.user) == target.equals(ProtocolVersion.v26_3),
                        "Exact tested 26.3 interaction scope, target " + target);
            }
            for (State state : new State[]{State.HANDSHAKE, State.LOGIN, State.CONFIGURATION}) {
                fixture.user.getProtocolInfo().setClientState(state);
                require(!ViaNativePlayerState.usesModernTerrainPhysics(fixture.user), "Client prePLAY preserves native terrain " + state);
                require(!ViaNativePlayerState.usesModernInteractionPackets(fixture.user), "Client prePLAY preserves native interactions " + state);
                fixture.user.getProtocolInfo().setClientState(State.PLAY);
                fixture.user.getProtocolInfo().setServerState(state);
                require(!ViaNativePlayerState.usesModernTerrainPhysics(fixture.user), "Server prePLAY preserves native terrain " + state);
                require(!ViaNativePlayerState.usesModernInteractionPackets(fixture.user), "Server prePLAY preserves native interactions " + state);
                fixture.user.getProtocolInfo().setServerState(State.PLAY);
            }
            fixture.user.getProtocolInfo().setProtocolVersion(ProtocolVersion.v1_9);
            require(!ViaNativePlayerState.usesModernTerrainPhysics(fixture.user), "Other native version preserves terrain physics");
            require(!ViaNativePlayerState.usesModernInteractionPackets(fixture.user), "Other native version preserves interactions");
            fixture.user.getProtocolInfo().setProtocolVersion(ProtocolVersion.v1_8);
            fixture.user.setActive(false);
            require(!ViaNativePlayerState.usesModernTerrainPhysics(fixture.user), "Inactive translation preserves terrain physics");
            require(!ViaNativePlayerState.usesModernInteractionPackets(fixture.user), "Inactive translation preserves interactions");
            fixture.user.setActive(true);
            UserConnection serverSide = new UserConnectionImpl(fixture.channel, false);
            require(!ViaNativePlayerState.usesModernTerrainPhysics(serverSide), "Server-side user preserves terrain physics");
            require(!ViaNativePlayerState.usesModernInteractionPackets(serverSide), "Server-side user preserves interactions");
            require(fixture.wire.isEmpty(), "Terrain scope checks emit no packets");
            System.out.println("TERRAIN/INTERACTION GUARDS exact 26.3/native47/bothPLAY/active/client-side; older targets and inactive paths unchanged");
        } finally { fixture.close(); }
    }

    private static void requirePhysicsScope(UserConnection user, int mode, boolean collision,
                                             boolean sneakTiming, String label) {
        require(ViaNativePlayerState.movementPhysicsMode(user) == mode, label + " selects the correct native velocity mode");
        require(ViaNativePlayerState.usesModernCollisionShapes(user) == collision, label + " selects the correct collision scope");
        require(ViaNativePlayerState.usesModernSneakTiming(user) == sneakTiming, label + " selects the correct sneak timing scope");
    }

    private static void requireNativeStateInactive(Fixture fixture, String label) throws Exception {
        require(!ViaNativePlayerState.isModernConnection(fixture.user), label + " must remain outside the native-state scope");
        require(ViaNativePlayerState.reminderTicks(fixture.user, 20) == 20, label + " preserves the original reminder");
        require(ViaNativePlayerState.positionThreshold(fixture.user, 9.0E-4D) == 9.0E-4D, label + " preserves the original position threshold");
        PlayerRotationStorage rotation = fixture.user.get(PlayerRotationStorage.class);
        require(rotation != null, "Full protocol pipeline must initialize the real rotation storage");
        float yaw = rotation.yaw(), pitch = rotation.pitch();
        ViaNativePlayerState.captureInput(fixture.user, 127);
        ViaNativePlayerState.captureInput(fixture.user, 127, new Object());
        ViaNativePlayerState.captureRotation(fixture.user, 91.5F, -22.5F);
        require(!ViaNativePlayerState.finishTick(fixture.user, fixture.player()), label + " must retain the original task fallback");
        require(Float.floatToIntBits(rotation.yaw()) == Float.floatToIntBits(yaw)
                && Float.floatToIntBits(rotation.pitch()) == Float.floatToIntBits(pitch), label + " must preserve the existing rotation storage");
        fixture.flush("native state guarded outside " + label);
        require(fixture.wire.isEmpty(), label + " must not emit input or tick packets");
    }

    private static boolean matches(Method method, UserConnection connection, ByteBuf packet) throws Exception {
        return (Boolean) method.invoke(null, connection, packet);
    }

    private static String repeat(String value, int count) {
        StringBuilder result = new StringBuilder();
        for (int i = 0; i < count; i++) result.append(value);
        return result.toString();
    }

    private static String packetName(int id) {
        for (ServerboundPackets26_3 type : ServerboundPackets26_3.values()) if (type.getId() == id) return type.name();
        return "UNKNOWN_" + id;
    }

    private static WirePacket body(String name, int id, int bytes, int references, ByteBuf packet) throws Exception {
        WirePacket result = new WirePacket(name, id, bytes, references);
        if (name.equals("MOVE_PLAYER_POS") || name.equals("MOVE_PLAYER_POS_ROT")) {
            result.x = packet.readDouble();
            result.y = packet.readDouble();
            result.z = packet.readDouble();
        }
        if (name.equals("MOVE_PLAYER_ROT") || name.equals("MOVE_PLAYER_POS_ROT")) {
            result.yaw = packet.readFloat();
            result.pitch = packet.readFloat();
        }
        if (name.startsWith("MOVE_PLAYER_") || name.equals("PLAYER_INPUT")) result.flags = packet.readUnsignedByte();
        if (name.equals("USE_ITEM")) {
            result.hand = Types.VAR_INT.readPrimitive(packet);
            result.sequence = Types.VAR_INT.readPrimitive(packet);
            result.yaw = packet.readFloat();
            result.pitch = packet.readFloat();
        }
        return result;
    }

    private static void login26_3(Fixture f) throws Exception {
        ByteBuf handshake = Unpooled.buffer();
        Types.VAR_INT.writePrimitive(handshake, 0);
        Types.VAR_INT.writePrimitive(handshake, 47);
        Types.STRING.write(handshake, "example.invalid");
        handshake.writeShort(25565);
        Types.VAR_INT.writePrimitive(handshake, 2);
        f.channel.writeOutbound(handshake);
        ByteBuf wire = take(f, false, "handshake");
        try {
            require(Types.VAR_INT.readPrimitive(wire) == 0 && Types.VAR_INT.readPrimitive(wire) == 777,
                    "Real handshake must select protocol 777");
        } finally { wire.release(); }
        require(f.user.getProtocolInfo().getProtocolVersion() == 47 && f.user.getProtocolInfo().getServerProtocolVersion() == 777,
                "Fixture must use full 47 -> 777 pipeline");
        ByteBuf login = Unpooled.buffer();
        Types.VAR_INT.writePrimitive(login, 2);
        Types.UUID.write(login, new UUID(0, 1));
        Types.STRING.write(login, "MovementReplay");
        Types.VAR_INT.writePrimitive(login, 0);
        Types.UUID.write(login, new UUID(0, 2));
        f.channel.writeInbound(login);
        f.channel.runPendingTasks();
        ByteBuf nativeLogin = take(f, true, "login success");
        try { require(Types.VAR_INT.readPrimitive(nativeLogin) == 2, "Native login success id"); }
        finally { nativeLogin.release(); }
        requireIds(f, new int[]{3, 0, 2}, "login ack/settings/brand");
        ConfigurationPacketStorage storage = f.user.get(ConfigurationPacketStorage.class);
        require(storage != null, "Configuration storage must be initialized");
        ByteBuf finish = Unpooled.buffer();
        Types.VAR_INT.writePrimitive(finish, ClientboundConfigurationPackets26_3.FINISH_CONFIGURATION.getId());
        f.channel.writeInbound(finish);
        f.channel.runPendingTasks();
        requireIds(f, new int[]{3}, "finish configuration ack");
        require(storage.isFinished(), "Configuration must finish normally");
        require(f.user.getProtocolInfo().getClientState() == State.PLAY && f.user.getProtocolInfo().getServerState() == State.PLAY,
                "Both protocol sides must reach PLAY");
        require(f.channel.readInbound() == null, "No extra native login/configuration packets");
    }

    private static ByteBuf take(Fixture f, boolean inbound, String label) {
        Object packet = inbound ? f.channel.readInbound() : f.channel.readOutbound();
        require(packet instanceof ByteBuf, label + " must emit a ByteBuf");
        return (ByteBuf) packet;
    }

    private static void requireIds(Fixture f, int[] ids, String label) throws Exception {
        for (int id : ids) {
            ByteBuf packet = take(f, false, label);
            try { require(Types.VAR_INT.readPrimitive(packet) == id, label + " packet id " + id); }
            finally { packet.release(); }
        }
        require(f.channel.readOutbound() == null, label + " has no extra output");
    }

    private static void clear(EmbeddedChannel channel) {
        Object value;
        while ((value = channel.readInbound()) != null) if (value instanceof ByteBuf) ((ByteBuf) value).release();
        while ((value = channel.readOutbound()) != null) if (value instanceof ByteBuf) ((ByteBuf) value).release();
    }

    private static void require(boolean condition, String message) {
        assertions++;
        if (!condition) throw new AssertionError(message);
    }
}
