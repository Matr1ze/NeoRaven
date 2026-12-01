package xyz.daikirai.via.modern;

import com.viaversion.viabackwards.protocol.v1_21_2to1_21.storage.PlayerStorage;
import com.viaversion.viarewind.protocol.v1_9to1_8.storage.PlayerPositionTracker;
import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.type.Types;
import com.viaversion.viaversion.protocols.v26_2to26_3.packet.ClientboundPackets26_3;
import com.viaversion.viaversion.protocols.v26_2to26_3.packet.ServerboundPackets26_3;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.network.PacketBuffer;
import net.minecraft.network.play.client.C03PacketPlayer;
import net.minecraft.network.play.server.S08PacketPlayerPosLook;

import java.io.File;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.Permission;

/** Injects real server teleports and serializes native C06 replies through the entire 47 -> 777 chain. */
public final class ViaTeleportOrderCheck {
    private static int assertions;
    private static final class Fixture implements AutoCloseable {
        final Object shared;
        final EmbeddedChannel channel;
        final UserConnection user;
        Fixture() throws Exception {
            Class<?> type = Class.forName("xyz.daikirai.via.modern.ViaMovementOrderCheck$Fixture");
            Constructor<?> ctor = type.getDeclaredConstructor(); ctor.setAccessible(true);
            shared = ctor.newInstance();
            Field channelField = type.getDeclaredField("channel"); channelField.setAccessible(true);
            channel = (EmbeddedChannel) channelField.get(shared);
            Field userField = type.getDeclaredField("user"); userField.setAccessible(true);
            user = (UserConnection) userField.get(shared);
        }
        @Override public void close() throws Exception {
            Method close = shared.getClass().getDeclaredMethod("close"); close.setAccessible(true); close.invoke(shared);
        }
    }

    public static void main(String[] args) {
        int exit = 0;
        try {
            System.setSecurityManager(new SecurityManager() {
                @Override public void checkPermission(Permission permission) { }
                @Override public void checkConnect(String host, int port) { throw new SecurityException("No sockets in teleport replay"); }
                @Override public void checkListen(int port) { throw new SecurityException("No listeners in teleport replay"); }
                @Override public void checkAccept(String host, int port) { throw new SecurityException("No accepts in teleport replay"); }
            });
            File config = new File(args[0]);
            if (!config.isDirectory() && !config.mkdirs()) throw new IllegalStateException("Cannot create test config");
            Files.write(new File(config, "viaversion.yml").toPath(), "checkforupdates: false\ncheck-for-updates: false\n".getBytes(StandardCharsets.UTF_8));
            ViaClient.load(config, "teleport-order-replay");
            require(ViaClient.ready(), "Actual Via bootstrap: " + ViaClient.problem());
            ViaOffhandProtocol.install();
            require(ViaOffhandProtocol.installed(), "Merged offhand observers are installed before real login and teleport replay");
            ViaClient.setDebug(false);
            for (double[] target : new double[][] {
                    {0D, 64D, 0D}, {-12.75D, -32.125D, 49.5D}, {29999980.125D, 319.9999999D, -29999980.125D},
                    {.0000001D, 63.9375D, -.0000001D}, {1D, 0D, 1D}}) {
                single(target[0], target[1], target[2], 43.25F, -21.5F);
            }
            mismatchThenMatch();
            queuedTeleports();
            relativeTeleport();
            wrappedAbsoluteTeleport();
            deferredPositionClearedByCorrection();
            System.out.println("PASS ViaTeleportOrderCheck (" + assertions + " assertions; no sockets opened)");
        } catch (Throwable failure) { failure.printStackTrace(); exit = 1; }
        finally { System.exit(exit); }
    }

    private static void single(double x, double y, double z, float yaw, float pitch) throws Exception {
        try (Fixture f = new Fixture()) {
            S08PacketPlayerPosLook nativeTeleport = receive(f, 12345, x, y, z, yaw, pitch, 0);
            require(f.user.get(PlayerPositionTracker.class).hasPendingTeleports(), "Rewind retains the real incoming teleport until native confirmation");
            require(f.channel.readOutbound() == null, "Receiving a teleport does not fabricate a confirmation before native application");
            reply(f, nativeTeleport.getX(), nativeTeleport.getY(), nativeTeleport.getZ(), nativeTeleport.getYaw(), nativeTeleport.getPitch());
            accepted(f, 12345, x, y, z, yaw, pitch);
            require(!f.user.get(PlayerPositionTracker.class).hasPendingTeleports(), "Native matching C06 consumes the pending teleport exactly once");
            require(f.channel.readOutbound() == null, "Matching native C06 becomes exactly one 26.3 acceptance, no duplicate move");
            require(ViaNativePlayerState.finishTick(f.user, f.user.get(PlayerStorage.class)),
                    "Actual native-player finish hook owns this tick rather than displacement-based input guessing");
            f.channel.runPendingTasks();
            ByteBuf tick = take(f, false);
            try { require(Types.VAR_INT.readPrimitive(tick) == ServerboundPackets26_3.CLIENT_TICK_END.getId(), "Real tick task closes the actual client tick after teleport acknowledgement"); require(!tick.isReadable(), "Tick end has no payload"); }
            finally { tick.release(); }
            require(f.channel.readOutbound() == null, "Teleport acknowledgement does not invent an extra tick boundary");
            reply(f, x, y, z, yaw, pitch);
            ByteBuf movement = take(f, false);
            try { require(Types.VAR_INT.readPrimitive(movement) == ServerboundPackets26_3.MOVE_PLAYER_POS_ROT.getId(), "Later identical C06 is a normal move, not a duplicate acceptance"); }
            finally { movement.release(); }
            require(f.channel.readOutbound() == null, "No delayed acknowledgement is left behind");
        }
    }

    private static void mismatchThenMatch() throws Exception {
        try (Fixture f = new Fixture()) {
            receive(f, 7, 8D, 64D, 9D, 10F, 11F, 0);
            reply(f, 8.01D, 64D, 9D, 10F, 11F);
            ByteBuf wrong = take(f, false);
            try { require(Types.VAR_INT.readPrimitive(wrong) == ServerboundPackets26_3.MOVE_PLAYER_POS_ROT.getId(), "A mismatching move is not falsely promoted to teleport confirmation"); }
            finally { wrong.release(); }
            require(f.user.get(PlayerPositionTracker.class).hasPendingTeleports(), "Mismatching move preserves pending teleport");
            reply(f, 8D, 64D, 9D, 10F, 11F);
            accepted(f, 7, 8D, 64D, 9D, 10F, 11F);
            require(!f.user.get(PlayerPositionTracker.class).hasPendingTeleports(), "Only the matching native reply confirms");
        }
    }

    private static void queuedTeleports() throws Exception {
        try (Fixture f = new Fixture()) {
            receive(f, 11, 1D, 65D, 2D, 0F, 0F, 0);
            receive(f, 12, 3D, 66D, 4D, 5F, 6F, 0);
            reply(f, 1D, 65D, 2D, 0F, 0F);
            accepted(f, 11, 1D, 65D, 2D, 0F, 0F);
            require(f.user.get(PlayerPositionTracker.class).hasPendingTeleports(), "Consecutive corrections retain separate pending ids");
            reply(f, 3D, 66D, 4D, 5F, 6F);
            accepted(f, 12, 3D, 66D, 4D, 5F, 6F);
            require(!f.user.get(PlayerPositionTracker.class).hasPendingTeleports(), "Both consecutive teleport replies are confirmed in order");
            require(f.channel.readOutbound() == null, "Consecutive confirmations have no surplus sends");
        }
    }

    private static void relativeTeleport() throws Exception {
        try (Fixture f = new Fixture()) {
            reply(f, 10D, 70D, 20D, 30F, 10F);
            ByteBuf initial = take(f, false); initial.release();
            S08PacketPlayerPosLook packet = receive(f, 88, .5D, 1.25D, -.5D, 5F, -3F, 31);
            require(!packet.func_179834_f().contains(S08PacketPlayerPosLook.EnumFlags.X)
                    && packet.getX() == 10.5D && packet.getY() == 71.25D && packet.getZ() == 19.5D,
                    "Actual translator resolves modern relative XYZ before delivering the native correction");
            // The native handler applies relative flags before creating its C06; verify the absolute result reaches the modern acceptance.
            double x = packet.getX() + (packet.func_179834_f().contains(S08PacketPlayerPosLook.EnumFlags.X) ? 10D : 0D);
            double y = packet.getY() + (packet.func_179834_f().contains(S08PacketPlayerPosLook.EnumFlags.Y) ? 70D : 0D);
            double z = packet.getZ() + (packet.func_179834_f().contains(S08PacketPlayerPosLook.EnumFlags.Z) ? 20D : 0D);
            float yaw = packet.getYaw() + (packet.func_179834_f().contains(S08PacketPlayerPosLook.EnumFlags.Y_ROT) ? 30F : 0F);
            float pitch = packet.getPitch() + (packet.func_179834_f().contains(S08PacketPlayerPosLook.EnumFlags.X_ROT) ? 10F : 0F);
            reply(f, x, y, z, yaw, pitch);
            accepted(f, 88, 10.5D, 71.25D, 19.5D, 35F, 7F);
            require(!f.user.get(PlayerPositionTracker.class).hasPendingTeleports(), "Relative correction confirms using native absolute position");
        }
    }

    private static void wrappedAbsoluteTeleport() throws Exception {
        try (Fixture f = new Fixture()) {
            S08PacketPlayerPosLook packet = receive(f, 99, 8D, 64D, 9D, 403.25F, -381.5F, 0);
            // Entity.setPositionAndRotation ends in Entity.setRotation, which applies % 360F
            // before NetHandlerPlayClient constructs the native acknowledgement C06.
            float yaw = packet.getYaw() % 360F;
            float pitch = packet.getPitch() % 360F;
            reply(f, packet.getX(), packet.getY(), packet.getZ(), yaw, pitch);
            accepted(f, 99, 8D, 64D, 9D, yaw, pitch);
            require(!f.user.get(PlayerPositionTracker.class).hasPendingTeleports(), "Native wrapped angles still confirm the applied correction exactly once");
            require(f.channel.readOutbound() == null, "Wrapped correction has no duplicate confirmation or ordinary move");
        }
    }

    private static void deferredPositionClearedByCorrection() throws Exception {
        try (Fixture f = new Fixture()) {
            reply(f, 1D, 64D, 2D, 0F, 0F);
            ByteBuf first = take(f, false); first.release();
            reply(f, 50D, 80D, 60D, 10F, 20F);
            require(f.channel.readOutbound() == null, "Extra native position is held before the real tick boundary");
            S08PacketPlayerPosLook correction = receive(f, 4321, -5D, 70D, -6D, 30F, 40F, 0);
            reply(f, correction.getX(), correction.getY(), correction.getZ(), correction.getYaw(), correction.getPitch());
            accepted(f, 4321, -5D, 70D, -6D, 30F, 40F);
            require(f.channel.readOutbound() == null, "Merged correction acceptance never consumes an extra movement allowance");
            ViaNativePlayerState.finishTick(f.user, f.user.get(PlayerStorage.class));
            f.channel.runPendingTasks();
            ByteBuf end = take(f, false);
            try { require(Types.VAR_INT.readPrimitive(end) == ServerboundPackets26_3.CLIENT_TICK_END.getId(), "Correction tick has one real end"); }
            finally { end.release(); }
            ByteBuf status = Unpooled.buffer(); Types.VAR_INT.writePrimitive(status, 3); status.writeBoolean(false);
            f.channel.writeOutbound(status); f.channel.runPendingTasks();
            ByteBuf after = take(f, false);
            try {
                require(Types.VAR_INT.readPrimitive(after) == ServerboundPackets26_3.MOVE_PLAYER_STATUS_ONLY.getId(),
                        "The tick after correction must not replay an old deferred coordinate");
            } finally { after.release(); }
            require(f.channel.readOutbound() == null, "No pre-correction movement survives in the queue");
        }
    }

    private static S08PacketPlayerPosLook receive(Fixture f, int id, double x, double y, double z, float yaw, float pitch, int flags) throws Exception {
        ByteBuf packet = Unpooled.buffer();
        Types.VAR_INT.writePrimitive(packet, ClientboundPackets26_3.PLAYER_POSITION.getId());
        Types.VAR_INT.writePrimitive(packet, id);
        packet.writeDouble(x).writeDouble(y).writeDouble(z);
        packet.writeDouble(0D).writeDouble(0D).writeDouble(0D);
        packet.writeFloat(yaw).writeFloat(pitch).writeInt(flags);
        f.channel.writeInbound(packet); f.channel.runPendingTasks();
        ByteBuf translated = take(f, true);
        try {
            require(Types.VAR_INT.readPrimitive(translated) == 8, "Actual server position becomes native S08");
            S08PacketPlayerPosLook nativePacket = new S08PacketPlayerPosLook();
            nativePacket.readPacketData(new PacketBuffer(translated));
            require(!translated.isReadable(), "Native S08 parser consumes the entire translated packet");
            Object extra;
            while ((extra = f.channel.readInbound()) != null) {
                require(extra instanceof ByteBuf, "Additional native teleport effects are actual codec bytes");
                ByteBuf effect = (ByteBuf) extra;
                try {
                    int effectId = Types.VAR_INT.readPrimitive(effect);
                    System.out.println("native teleport additional effect id=" + effectId + " bytes=" + effect.readableBytes());
                    require(effectId == 0x12, "Only the translator's explicit native velocity update may accompany a correction");
                    require(Types.VAR_INT.readPrimitive(effect) == 1, "Teleport velocity targets the local player");
                    require(effect.readShort() == 0 && effect.readShort() == 0 && effect.readShort() == 0,
                            "Absolute zero-delta teleport resets real velocity, without a fake floor");
                    require(!effect.isReadable(), "Native velocity effect payload is fully decoded");
                } finally { effect.release(); }
            }
            return nativePacket;
        } finally { translated.release(); }
    }

    private static void reply(Fixture f, double x, double y, double z, float yaw, float pitch) throws Exception {
        ByteBuf packet = Unpooled.buffer(); Types.VAR_INT.writePrimitive(packet, 6);
        new C03PacketPlayer.C06PacketPlayerPosLook(x, y, z, yaw, pitch, false).writePacketData(new PacketBuffer(packet));
        try { f.channel.writeOutbound(packet); }
        catch (Exception failure) {
            if (!(failure instanceof com.viaversion.viaversion.exception.CancelCodecException)) throw failure;
        }
        f.channel.runPendingTasks();
    }

    private static void accepted(Fixture f, int id, double x, double y, double z, float yaw, float pitch) throws Exception {
        ByteBuf packet = take(f, false);
        try {
            require(Types.VAR_INT.readPrimitive(packet) == ServerboundPackets26_3.ACCEPT_TELEPORTATION.getId(), "Native reply is immediately emitted as actual 26.3 acceptance before tick-end");
            require(Types.VAR_INT.readPrimitive(packet) == id, "Acceptance retains the matching real server teleport id");
            require(packet.readDouble() == x && packet.readDouble() == y && packet.readDouble() == z, "26.3 acceptance merges the native applied XYZ");
            require(packet.readFloat() == yaw && packet.readFloat() == pitch, "26.3 acceptance merges native applied view angles");
            require(!packet.isReadable(), "26.3 acceptance has no legacy ground/collision flags or trailing move payload");
        } finally { packet.release(); }
    }

    private static ByteBuf take(Fixture f, boolean inbound) {
        Object value = inbound ? f.channel.readInbound() : f.channel.readOutbound();
        require(value instanceof ByteBuf, "Expected actual codec output bytes");
        return (ByteBuf) value;
    }
    private static void require(boolean condition, String message) { assertions++; if (!condition) throw new AssertionError(message); }
}
