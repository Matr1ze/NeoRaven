package xyz.daikirai.via.modern;

import com.viaversion.viaversion.connection.UserConnectionImpl;
import com.viaversion.viaversion.protocol.ProtocolPipelineImpl;
import com.viaversion.viaversion.api.protocol.version.ProtocolVersion;
import com.viaversion.viaversion.api.protocol.packet.State;
import com.viaversion.viaversion.api.type.Types;
import com.viaversion.viaversion.protocols.v26_2to26_3.packet.ClientboundConfigurationPackets26_3;
import com.viaversion.viabackwards.protocol.v1_20_2to1_20.storage.ConfigurationPacketStorage;
import com.viaversion.viaversion.platform.ViaDecodeHandler;
import com.viaversion.viaversion.platform.ViaEncodeHandler;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.Unpooled;
import io.netty.channel.ChannelDuplexHandler;
import io.netty.channel.embedded.EmbeddedChannel;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.security.Permission;

/**
 * Replays valid 26.3 packets through the 1.8 bridge and asserts the emitted packet ids and states.
 * Consumed configuration packets must restore native PLAY state. All channels are embedded;
 * the supplied argument is a disposable test-config directory. No socket access is permitted.
 */
public final class ViaConfigurationCheck {
    private static int assertions;

    private static void drain(EmbeddedChannel channel, String stage, int[] expectedOut, int[] expectedIn) throws Exception {
        List<Integer> outbound = new ArrayList<>();
        List<Integer> inbound = new ArrayList<>();
        Object value;
        while ((value = channel.readOutbound()) != null) {
            ByteBuf bytes = (ByteBuf) value;
            try {
                int id = Types.VAR_INT.readPrimitive(bytes);
                outbound.add(id);
                System.out.println("WIRE OUT id=" + id + " body=" + ByteBufUtil.hexDump(bytes));
            } finally {
                bytes.release();
            }
        }
        while ((value = channel.readInbound()) != null) {
            ByteBuf bytes = (ByteBuf) value;
            try {
                int id = Types.VAR_INT.readPrimitive(bytes);
                inbound.add(id);
                System.out.println("NATIVE IN id=" + id + " body=" + ByteBufUtil.hexDump(bytes));
            } finally {
                bytes.release();
            }
        }
        expectIds(stage + " OUT", outbound, expectedOut);
        expectIds(stage + " IN", inbound, expectedIn);
    }

    private static void expectIds(String label, List<Integer> actual, int[] expected) {
        require(actual.size() == expected.length, label + " expected " + expected.length + " packets but got " + actual);
        for (int i = 0; i < expected.length; i++) {
            require(actual.get(i) == expected[i], label + " packet " + i + " expected " + expected[i] + " but got " + actual);
        }
        System.out.println("ASSERT " + label + " ids=" + actual);
    }

    private static void require(boolean condition, String message) {
        assertions++;
        if (!condition) throw new AssertionError(message);
    }

    @SuppressWarnings("removal")
    public static void main(String[] args) {
        int exit = 0;
        EmbeddedChannel channel = null;
        try {
            // JDK 17: refuse even an incidental dependency update request during this offline test.
            System.setSecurityManager(new SecurityManager() {
                @Override public void checkPermission(Permission permission) { }
                @Override public void checkConnect(String host, int port) {
                    throw new SecurityException("Offline replay forbids socket/DNS access");
                }
                @Override public void checkListen(int port) {
                    throw new SecurityException("Offline replay forbids listening sockets");
                }
                @Override public void checkAccept(String host, int port) {
                    throw new SecurityException("Offline replay forbids accepting sockets");
                }
            });
            File config = new File(args[0]);
            if (!config.isDirectory() && !config.mkdirs()) throw new IllegalStateException("Cannot create test config");
            Files.write(new File(config, "viaversion.yml").toPath(),
                    "checkforupdates: false\ncheck-for-updates: false\n".getBytes(StandardCharsets.UTF_8));
            ViaClient.load(config, "config-replay-fixed");
            if (!ViaClient.ready()) throw new AssertionError(ViaClient.problem());
            ViaClient.setDebug(true);
            String expectedDecoder = System.getProperty("boop.test.decoder.jar");
            if (expectedDecoder != null) require(new File(ViaClientDecodeHandler.class.getProtectionDomain().getCodeSource().getLocation().toURI()).getCanonicalFile().equals(new File(expectedDecoder).getCanonicalFile()), "Replay loads the delivered decoder from the output JAR");

            ChannelDuplexHandler anchor = new ChannelDuplexHandler();
            channel = new EmbeddedChannel(anchor);
            UserConnectionImpl user = new UserConnectionImpl(channel, true);
            new ProtocolPipelineImpl(user);
            ViaSession session = new ViaSession(ProtocolVersion.getProtocol(777), user);
            channel.attr(ViaSession.KEY).set(session);
            // Netty 4.0 appends LastInboundHandler during construction. addLast would place Via
            // after that consuming handler, making all inbound packets bypass the decoder.
            String anchorName = channel.pipeline().context(anchor).name();
            channel.pipeline().addBefore(anchorName, ViaDecodeHandler.NAME, new ViaClientDecodeHandler(user, session));
            channel.pipeline().addBefore(anchorName, ViaEncodeHandler.NAME, new ViaClientEncodeHandler(user, session));
            channel.pipeline().addBefore(anchorName, "packet_handler", new ChannelDuplexHandler());
            ViaDiagnostics.install(channel);
            ViaDiagnostics.installWire(channel);
            System.out.println("PIPELINE " + channel.pipeline().names());

            ByteBuf handshake = Unpooled.buffer();
            Types.VAR_INT.writePrimitive(handshake, 0);
            Types.VAR_INT.writePrimitive(handshake, 47);
            Types.STRING.write(handshake, "example.invalid");
            handshake.writeShort(25565);
            Types.VAR_INT.writePrimitive(handshake, 2);
            channel.writeOutbound(handshake);
            drain(channel, "handshake", new int[]{0}, new int[]{});
            System.out.println("AFTER HANDSHAKE active=" + user.isActive() + " versions="
                    + user.getProtocolInfo().getProtocolVersion() + "->" + user.getProtocolInfo().getServerProtocolVersion());
            require(user.getProtocolInfo().getProtocolVersion() == 47
                    && user.getProtocolInfo().getServerProtocolVersion() == 777, "Handshake must establish 47 -> 777 translation");

            ByteBuf login = Unpooled.buffer();
            Types.VAR_INT.writePrimitive(login, 2);
            Types.UUID.write(login, new UUID(0, 1));
            Types.STRING.write(login, "Replay");
            Types.VAR_INT.writePrimitive(login, 0); // Empty profile properties.
            Types.UUID.write(login, new UUID(0, 2)); // Session id, added in 26.2.
            channel.writeInbound(login);
            channel.runPendingTasks();
            drain(channel, "login", new int[]{3, 0, 2}, new int[]{2});
            ConfigurationPacketStorage storage = user.get(ConfigurationPacketStorage.class);
            System.out.println("AFTER LOGIN client=" + user.getProtocolInfo().getClientState()
                    + " server=" + user.getProtocolInfo().getServerState() + " storage=" + (storage != null));
            require(storage != null, "Login did not enter ViaBackwards configuration");

            ByteBuf configPayload = Unpooled.buffer();
            Types.VAR_INT.writePrimitive(configPayload,
                    ClientboundConfigurationPackets26_3.CUSTOM_PAYLOAD.getId());
            Types.STRING.write(configPayload, "minecraft:brand");
            Types.STRING.write(configPayload, "replay-fixture");
            channel.writeInbound(configPayload);
            channel.runPendingTasks();
            drain(channel, "consumed config brand", new int[]{}, new int[]{});
            System.out.println("AFTER CONFIG PAYLOAD client=" + user.getProtocolInfo().getClientState()
                    + " server=" + user.getProtocolInfo().getServerState());
            require(user.getProtocolInfo().getClientState() == State.PLAY,
                    "A Via-consumed configuration packet must still restore native client PLAY state");
            require(user.getProtocolInfo().getServerState() == State.CONFIGURATION,
                    "Consuming config brand must not prematurely put the server in PLAY");

            ByteBuf finish = Unpooled.buffer();
            Types.VAR_INT.writePrimitive(finish,
                    ClientboundConfigurationPackets26_3.FINISH_CONFIGURATION.getId());
            channel.writeInbound(finish);
            channel.runPendingTasks();
            drain(channel, "finish configuration", new int[]{3}, new int[]{});
            System.out.println("AFTER FINISH client=" + user.getProtocolInfo().getClientState()
                    + " server=" + user.getProtocolInfo().getServerState() + " finished=" + storage.isFinished());
            require(storage.isFinished(), "Configuration did not finish");
            require(user.getProtocolInfo().getClientState() == State.PLAY
                    && user.getProtocolInfo().getServerState() == State.PLAY,
                    "Finish configuration must leave both sides in PLAY");

            ByteBuf payload = Unpooled.buffer();
            Types.VAR_INT.writePrimitive(payload, 0x18);
            Types.STRING.write(payload, "minecraft:brand");
            Types.STRING.write(payload, "replay-fixture"); // Required brand payload, missing in the old fixture.
            channel.writeInbound(payload);
            channel.runPendingTasks();
            drain(channel, "play brand", new int[]{}, new int[]{63});
            System.out.println("PASS ViaConfigurationCheck (" + assertions + " assertions; no sockets opened)");
        } catch (Throwable failure) {
            failure.printStackTrace();
            exit = 1;
        } finally {
            if (channel != null) {
                try { channel.finish(); } catch (Throwable ignored) { }
            }
            System.exit(exit);
        }
    }
}
