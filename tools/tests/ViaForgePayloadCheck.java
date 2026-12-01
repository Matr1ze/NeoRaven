package xyz.daikirai.via.modern;

import com.viaversion.viabackwards.protocol.v1_20_2to1_20.storage.ConfigurationPacketStorage;
import com.viaversion.viaversion.api.Via;
import com.viaversion.viaversion.api.protocol.packet.Direction;
import com.viaversion.viaversion.api.protocol.packet.PacketWrapper;
import com.viaversion.viaversion.api.protocol.packet.State;
import com.viaversion.viaversion.api.protocol.version.ProtocolVersion;
import com.viaversion.viaversion.api.type.Types;
import com.viaversion.viaversion.connection.UserConnectionImpl;
import com.viaversion.viaversion.platform.ViaDecodeHandler;
import com.viaversion.viaversion.platform.ViaEncodeHandler;
import com.viaversion.viaversion.protocol.ProtocolPipelineImpl;
import com.viaversion.viaversion.protocols.v1_12_2to1_13.Protocol1_12_2To1_13;
import com.viaversion.viaversion.protocols.v1_12_2to1_13.packet.ServerboundPackets1_13;
import com.viaversion.viaversion.protocols.v1_12_2to1_13.rewriter.ItemPacketRewriter1_13;
import com.viaversion.viaversion.protocols.v26_2to26_3.packet.ClientboundConfigurationPackets26_3;
import com.viaversion.viaversion.protocols.v26_2to26_3.packet.ClientboundPackets26_3;
import com.viaversion.viaversion.protocols.v26_2to26_3.packet.ServerboundPackets26_3;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.ChannelDuplexHandler;
import io.netty.channel.embedded.EmbeddedChannel;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.Permission;
import java.util.Arrays;
import java.util.UUID;

/**
 * Offline reproduction of the proxy's legacy:fml|hs ServerHello and transparent Forge replies.
 * The real Via codecs and full 47 -> 777 login/configuration path are used. No game or sockets
 * are started, and the fixture never constructs or changes a player's actual mod list.
 */
public final class ViaForgePayloadCheck {
    private static final int NATIVE_CLIENTBOUND_PAYLOAD = 0x3F;
    private static final int NATIVE_SERVERBOUND_PAYLOAD = 0x17;
    private static int assertions;
    private static final String[][] CHANNELS = {
            {"FML|HS", "fml:hs", "legacy:fml|hs"},
            {"FML|MP", "fml:mp", "legacy:fml|mp"}
    };

    private static final class Fixture {
        final EmbeddedChannel channel;
        final UserConnectionImpl user;

        Fixture(ProtocolVersion target) {
            ChannelDuplexHandler anchor = new ChannelDuplexHandler();
            channel = new EmbeddedChannel(anchor);
            user = new UserConnectionImpl(channel, true);
            new ProtocolPipelineImpl(user);
            ViaSession session = new ViaSession(target, user);
            channel.attr(ViaSession.KEY).set(session);
            String anchorName = channel.pipeline().context(anchor).name();
            // EmbeddedChannel's internal LastInboundHandler consumes messages. Both codecs
            // must be before the original constructor anchor, not appended with addLast.
            channel.pipeline().addBefore(anchorName, ViaDecodeHandler.NAME, new ViaClientDecodeHandler(user, session));
            channel.pipeline().addBefore(anchorName, ViaEncodeHandler.NAME, new ViaClientEncodeHandler(user, session));
        }

        void close() {
            try { channel.finish(); } finally { clear(channel); }
        }
    }

    @SuppressWarnings("removal")
    public static void main(String[] args) {
        int exit = 0;
        Fixture modern = null;
        Fixture old = null;
        try {
            System.setSecurityManager(new SecurityManager() {
                @Override public void checkPermission(Permission permission) { }
                @Override public void checkConnect(String host, int port) {
                    throw new SecurityException("Offline Forge replay forbids socket/DNS access");
                }
                @Override public void checkListen(int port) {
                    throw new SecurityException("Offline Forge replay forbids listening sockets");
                }
                @Override public void checkAccept(String host, int port) {
                    throw new SecurityException("Offline Forge replay forbids accepting sockets");
                }
            });
            File config = new File(args[0]);
            if (!config.isDirectory() && !config.mkdirs()) throw new IllegalStateException("Cannot create test config");
            Files.write(new File(config, "viaversion.yml").toPath(),
                    "checkforupdates: false\ncheck-for-updates: false\n".getBytes(StandardCharsets.UTF_8));
            ViaClient.load(config, "forge-payload-replay");
            require(ViaClient.ready(), "Via must load: " + ViaClient.problem());
            ViaClient.setDebug(false);

            modern = new Fixture(ProtocolVersion.getProtocol(777));
            modernHandshakePreservesFieldsAndOwnership(modern);
            login26_3(modern);

            // Run the actual incident first: old codecs consume this legal proxy extension,
            // so the pre-fix build must fail here before any direct bridge helper is called.
            byte[] serverHello = {0, 1};
            receive(modern, "legacy:fml|hs", "FML|HS", serverHello, "FML ServerHello");
            send(modern, "FML|HS", "fml:hs", new byte[]{1, 1}, "FML ClientHello");
            send(modern, "FML|HS", "fml:hs", modListFixture(), "FML ModList");
            send(modern, "FML|HS", "fml:hs", new byte[]{(byte) 0xFF, 2}, "FML HandshakeAck");

            officialMappingContract();
            allChannelsAreBidirectional(modern);
            registrationListsPreserveOtherMappings(modern);
            ordinaryAndUnknownPayloadsStillUseVia(modern);
            bridgeObservationPreservesInputOwnership(modern);
            onlyPlayStateCanBridge(modern);

            old = new Fixture(ProtocolVersion.v1_12_2);
            handshake(old);
            old.user.getProtocolInfo().setState(State.PLAY);
            oldVersionRemainsUntouched(old);

            System.out.println("PASS ViaForgePayloadCheck (" + assertions + " assertions; no sockets opened)");
        } catch (Throwable failure) {
            failure.printStackTrace();
            exit = 1;
        } finally {
            if (old != null) old.close();
            if (modern != null) modern.close();
            System.exit(exit);
        }
    }

    private static void handshake(Fixture fixture) throws Exception {
        ByteBuf packet = Unpooled.buffer();
        Types.VAR_INT.writePrimitive(packet, 0);
        Types.VAR_INT.writePrimitive(packet, 47);
        Types.STRING.write(packet, "example.invalid\0FML\0");
        packet.writeShort(25565);
        Types.VAR_INT.writePrimitive(packet, 2);
        fixture.channel.writeOutbound(packet);
        ByteBuf wire = takeOutbound(fixture, "handshake");
        try {
            require(Types.VAR_INT.readPrimitive(wire) == 0, "Handshake packet id");
            require(Types.VAR_INT.readPrimitive(wire) == fixture.user.getProtocolInfo().getServerProtocolVersion(),
                    "Handshake protocol must match the selected target");
            String expectedHost = fixture.user.getProtocolInfo().serverProtocolVersion().olderThan(ProtocolVersion.v1_13)
                    ? "example.invalid\0FML\0" : "example.invalid";
            require(expectedHost.equals(Types.STRING.read(wire)),
                    "Legacy Forge marker must only remain for the older translated protocols");
        } finally { wire.release(); }
        require(fixture.channel.readOutbound() == null, "Only one handshake output");
    }

    private static void modernHandshakePreservesFieldsAndOwnership(Fixture fixture) throws Exception {
        ViaSession session = ViaSession.of(fixture.channel);
        for (String host : new String[]{"example.invalid", "example.invalid\0forwarded", "example.invalid\0FML\0",
                "example.invalid\0forwarded\0FML\0"}) {
            for (int intent : new int[]{1, 2}) {
                ByteBuf input = Unpooled.buffer();
                input.writeByte(0x7E);
                Types.VAR_INT.writePrimitive(input, 0);
                Types.VAR_INT.writePrimitive(input, 47);
                Types.STRING.write(input, host);
                input.writeShort(25566);
                Types.VAR_INT.writePrimitive(input, intent);
                input.readerIndex(1);
                int reader = input.readerIndex(), writer = input.writerIndex(), references = input.refCnt();
                ByteBuf result = null;
                try {
                    result = ViaForgePayloadBridge.handshake(session, input, fixture.channel.alloc());
                    require(input.readerIndex() == reader && input.writerIndex() == writer && input.refCnt() == references,
                            "Handshake inspection must preserve the original buffer's indexes and ownership");
                    if (intent == 2 && host.endsWith("\0FML\0")) {
                        require(result != null && result != input && result.refCnt() == 1,
                                "Modern login marker rewrite must return one owned buffer");
                        require(Types.VAR_INT.readPrimitive(result) == 0 && Types.VAR_INT.readPrimitive(result) == 47,
                                "Handshake rewrite must leave version transformation to Via");
                        require(host.substring(0, host.length() - 5).equals(Types.STRING.read(result)),
                                "Remove exactly the legacy marker and preserve other host extension data");
                        require(result.readUnsignedShort() == 25566 && Types.VAR_INT.readPrimitive(result) == intent
                                        && !result.isReadable(), "Preserve handshake port, intent, and framing");
                    } else {
                        require(result == null, "Status and non-Forge host data must stay on the normal path");
                    }
                } finally {
                    if (result != null) result.release();
                    input.release();
                }
            }
        }
    }

    private static void login26_3(Fixture fixture) throws Exception {
        handshake(fixture);
        require(fixture.user.getProtocolInfo().getProtocolVersion() == 47
                        && fixture.user.getProtocolInfo().getServerProtocolVersion() == 777,
                "Fixture must use full 47 -> 777 protocol pipeline");

        ByteBuf login = Unpooled.buffer();
        Types.VAR_INT.writePrimitive(login, 2);
        Types.UUID.write(login, new UUID(0, 1));
        Types.STRING.write(login, "ForgeReplay");
        Types.VAR_INT.writePrimitive(login, 0);
        Types.UUID.write(login, new UUID(0, 2)); // Session UUID added in 26.2.
        fixture.channel.writeInbound(login);
        fixture.channel.runPendingTasks();
        ByteBuf nativeLogin = takeInbound(fixture, "login success");
        try { require(Types.VAR_INT.readPrimitive(nativeLogin) == 2, "Native login success id"); }
        finally { nativeLogin.release(); }
        require(fixture.channel.readInbound() == null, "Only native login success is emitted");
        requireOutboundIds(fixture, new int[]{3, 0, 2}, "Login ack/settings/brand");

        ConfigurationPacketStorage storage = fixture.user.get(ConfigurationPacketStorage.class);
        require(storage != null, "ViaBackwards configuration storage must exist");
        ByteBuf configBrand = plugin(ClientboundConfigurationPackets26_3.CUSTOM_PAYLOAD.getId(),
                "minecraft:brand", brandBytes());
        fixture.channel.writeInbound(configBrand);
        fixture.channel.runPendingTasks();
        require(fixture.channel.readInbound() == null, "Configuration brand stays queued in Via");
        require(fixture.user.getProtocolInfo().getClientState() == State.PLAY,
                "Consumed config packets must restore native PLAY");
        require(fixture.user.getProtocolInfo().getServerState() == State.CONFIGURATION,
                "Config remains a server-side phase");

        ByteBuf finish = Unpooled.buffer();
        Types.VAR_INT.writePrimitive(finish, ClientboundConfigurationPackets26_3.FINISH_CONFIGURATION.getId());
        fixture.channel.writeInbound(finish);
        fixture.channel.runPendingTasks();
        requireOutboundIds(fixture, new int[]{3}, "Finish configuration ack");
        require(storage.isFinished(), "Configuration storage must be finished");
        require(fixture.user.getProtocolInfo().getClientState() == State.PLAY
                        && fixture.user.getProtocolInfo().getServerState() == State.PLAY,
                "Both protocol sides must be PLAY before Forge ServerHello");
        require(fixture.channel.readInbound() == null, "Finish configuration stays consumed");
    }

    private static void allChannelsAreBidirectional(Fixture fixture) throws Exception {
        byte[] opaque = {0, 1, 2, 3, (byte) 0x80, (byte) 0xFF, 0};
        for (String[] names : CHANNELS) {
            receive(fixture, names[1], names[0], opaque, names[0] + " incoming");
            receive(fixture, names[2], names[0], opaque, names[0] + " incoming legacy alias");
            send(fixture, names[0], names[1], opaque, names[0] + " outgoing");
        }
        receive(fixture, "legacy:fml", "FML", opaque, "FML incoming legacy alias");
        receive(fixture, "legacy:forge", "FORGE", opaque, "FORGE incoming legacy alias");
    }

    private static void officialMappingContract() {
        for (String[] names : CHANNELS) {
            require(names[1].equals(ItemPacketRewriter1_13.getNewPluginChannelId(names[0])),
                    "Forge output must use the mapping shipped by ViaVersion");
            require(names[0].equals(ItemPacketRewriter1_13.getOldPluginChannelId(names[1])),
                    "Canonical Forge channel must be reversible by the peer");
            require(ItemPacketRewriter1_13.getOldPluginChannelId(names[2]) == null,
                    "The old legacy pipe alias is rejected by the official peer");
        }
    }

    private static void registrationListsPreserveOtherMappings(Fixture fixture) throws Exception {
        String nativeList = "FML|HS\0FML\0FML|MP\0FORGE\0MC|Brand\0some:normal";
        String modernList = "legacy:fml|hs\0legacy:fml\0legacy:fml|mp\0legacy:forge\0minecraft:brand\0some:normal";
        String canonicalList = "fml:hs\0fml:mp\0minecraft:brand\0some:normal";
        String peerList = "FML|HS\0FML|MP\0MC|Brand\0some:normal";
        for (String[] channels : new String[][]{{"REGISTER", "minecraft:register"}, {"UNREGISTER", "minecraft:unregister"}}) {
            ByteBuf input = plugin(ClientboundPackets26_3.CUSTOM_PAYLOAD.getId(), channels[1], utf8(modernList));
            fixture.channel.writeInbound(input);
            fixture.channel.runPendingTasks();
            ByteBuf nativePacket = takeInbound(fixture, channels[0] + " incoming");
            try { expectPlugin(nativePacket, NATIVE_CLIENTBOUND_PAYLOAD, channels[0], utf8(nativeList), "incoming registration"); }
            finally { nativePacket.release(); }
            require(fixture.channel.readInbound() == null, "Registration must emit one native packet");

            fixture.channel.writeOutbound(plugin(NATIVE_SERVERBOUND_PAYLOAD, channels[0], utf8(nativeList)));
            fixture.channel.runPendingTasks();
            ByteBuf modernPacket = takeOutbound(fixture, channels[0] + " outgoing");
            try {
                officialPeerReceives(modernPacket, channels[0], utf8(peerList), "outgoing registration");
                expectPlugin(modernPacket, ServerboundPackets26_3.CUSTOM_PAYLOAD.getId(), channels[1], utf8(canonicalList), "outgoing registration");
            }
            finally { modernPacket.release(); }
            require(fixture.channel.readOutbound() == null, "Registration must emit one wire packet");
        }
    }

    private static void ordinaryAndUnknownPayloadsStillUseVia(Fixture fixture) throws Exception {
        ByteBuf brand = plugin(ClientboundPackets26_3.CUSTOM_PAYLOAD.getId(), "minecraft:brand", brandBytes());
        ByteBuf invalid = plugin(ClientboundPackets26_3.CUSTOM_PAYLOAD.getId(), "legacy:other|channel", new byte[]{4, 5});
        ByteBuf outgoingBrand = plugin(NATIVE_SERVERBOUND_PAYLOAD, "MC|Brand", brandBytes());
        ByteBuf outgoingInvalid = plugin(NATIVE_SERVERBOUND_PAYLOAD, "OTHER|CHANNEL", new byte[]{4, 5});
        ByteBuf ordinaryRegister = plugin(NATIVE_SERVERBOUND_PAYLOAD, "REGISTER", utf8("MC|Brand\0some:normal"));
        ByteBuf unsupportedForge = plugin(NATIVE_SERVERBOUND_PAYLOAD, "FML", new byte[]{1});
        ByteBuf unsupportedUppercase = plugin(NATIVE_SERVERBOUND_PAYLOAD, "FORGE", new byte[]{1});
        try {
            require(ViaForgePayloadBridge.incoming(fixture.user, brand, fixture.channel.alloc()) == null,
                    "Ordinary brands must keep the original Via path");
            require(ViaForgePayloadBridge.outgoing(fixture.user, outgoingBrand, fixture.channel.alloc()) == null,
                    "Ordinary native brands must keep the original Via path");
            require(ViaForgePayloadBridge.incoming(fixture.user, invalid, fixture.channel.alloc()) == null,
                    "Invalid non-whitelisted incoming channels must not bypass Via validation");
            require(ViaForgePayloadBridge.outgoing(fixture.user, outgoingInvalid, fixture.channel.alloc()) == null,
                    "Invalid non-whitelisted outgoing channels must not bypass Via validation");
            require(ViaForgePayloadBridge.outgoing(fixture.user, ordinaryRegister, fixture.channel.alloc()) == null,
                    "Registration without Forge channels must keep the original Via path");
            require(ViaForgePayloadBridge.outgoing(fixture.user, unsupportedForge, fixture.channel.alloc()) == null,
                    "No invented modern mapping for an unsupported native FML channel");
            require(ViaForgePayloadBridge.outgoing(fixture.user, unsupportedUppercase, fixture.channel.alloc()) == null,
                    "No invented modern mapping for an unsupported native FORGE channel");
        } finally {
            brand.release(); invalid.release(); outgoingBrand.release(); outgoingInvalid.release(); ordinaryRegister.release();
            unsupportedForge.release(); unsupportedUppercase.release();
        }
        receive(fixture, "minecraft:brand", "MC|Brand", brandBytes(), "ordinary Via brand");
        fixture.channel.writeInbound(plugin(ClientboundPackets26_3.CUSTOM_PAYLOAD.getId(), "legacy:other|channel", new byte[]{4, 5}));
        fixture.channel.runPendingTasks();
        require(fixture.channel.readInbound() == null, "Via must still cancel unrelated invalid channels");
        require(fixture.channel.readOutbound() == null, "An invalid incoming channel must not synthesize a reply");
    }

    private static void bridgeObservationPreservesInputOwnership(Fixture fixture) throws Exception {
        for (boolean incoming : new boolean[]{true, false}) {
            ByteBuf input = Unpooled.buffer();
            input.writeByte(0x7E); // Prefix excluded by readerIndex.
            ByteBuf payload = plugin(incoming ? ClientboundPackets26_3.CUSTOM_PAYLOAD.getId() : NATIVE_SERVERBOUND_PAYLOAD,
                    incoming ? "legacy:fml|hs" : "FML|HS", new byte[]{0, 1, 0, (byte) 0xFF});
            input.writeBytes(payload);
            payload.release();
            input.readerIndex(1);
            int reader = input.readerIndex(), writer = input.writerIndex(), references = input.refCnt();
            ByteBuf bridged = null;
            try {
                bridged = incoming ? ViaForgePayloadBridge.incoming(fixture.user, input, fixture.channel.alloc())
                        : ViaForgePayloadBridge.outgoing(fixture.user, input, fixture.channel.alloc());
                require(bridged != null && bridged != input, "Bridge must return its own output buffer");
                require(input.readerIndex() == reader, "Bridge must preserve input readerIndex");
                require(input.writerIndex() == writer, "Bridge must preserve input writerIndex");
                require(input.refCnt() == references, "Bridge must preserve input reference count");
                require(bridged.refCnt() == 1, "Bridge must transfer one owned output reference");
                expectPlugin(bridged, incoming ? NATIVE_CLIENTBOUND_PAYLOAD : ServerboundPackets26_3.CUSTOM_PAYLOAD.getId(),
                        incoming ? "FML|HS" : "fml:hs", new byte[]{0, 1, 0, (byte) 0xFF}, "direct bridge");
            } finally {
                if (bridged != null) bridged.release();
                input.release();
            }
        }
    }

    private static void onlyPlayStateCanBridge(Fixture fixture) throws Exception {
        fixture.user.getProtocolInfo().setState(State.LOGIN);
        ByteBuf incoming = plugin(ClientboundPackets26_3.CUSTOM_PAYLOAD.getId(), "legacy:fml|hs", new byte[]{0, 1});
        ByteBuf outgoing = plugin(NATIVE_SERVERBOUND_PAYLOAD, "FML|HS", new byte[]{1, 1});
        try {
            require(ViaForgePayloadBridge.incoming(fixture.user, incoming, fixture.channel.alloc()) == null,
                    "Forge bridge must not reinterpret LOGIN packet ids");
            require(ViaForgePayloadBridge.outgoing(fixture.user, outgoing, fixture.channel.alloc()) == null,
                    "Forge bridge must not reinterpret outbound LOGIN packet ids");
        } finally {
            incoming.release(); outgoing.release();
            fixture.user.getProtocolInfo().setState(State.PLAY);
        }
    }

    private static void oldVersionRemainsUntouched(Fixture fixture) throws Exception {
        ByteBuf incoming = plugin(0x18, "legacy:fml|hs", new byte[]{0, 1});
        ByteBuf outgoing = plugin(NATIVE_SERVERBOUND_PAYLOAD, "FML|HS", new byte[]{1, 1});
        try {
            require(ViaForgePayloadBridge.incoming(fixture.user, incoming, fixture.channel.alloc()) == null,
                    "Pre-1.13 incoming payloads must stay on their existing Via path");
            require(ViaForgePayloadBridge.outgoing(fixture.user, outgoing, fixture.channel.alloc()) == null,
                    "Pre-1.13 outgoing payloads must stay on their existing Via path");
        } finally { incoming.release(); outgoing.release(); }
    }

    private static void receive(Fixture fixture, String modernChannel, String nativeChannel, byte[] data, String label) throws Exception {
        fixture.channel.writeInbound(plugin(ClientboundPackets26_3.CUSTOM_PAYLOAD.getId(), modernChannel, data));
        fixture.channel.runPendingTasks();
        ByteBuf result = takeInbound(fixture, label);
        try { expectPlugin(result, NATIVE_CLIENTBOUND_PAYLOAD, nativeChannel, data, label); }
        finally { result.release(); }
        require(fixture.channel.readInbound() == null, label + " must emit exactly one native packet");
        require(fixture.channel.readOutbound() == null, label + " bridge must not invent outbound traffic");
    }

    private static void send(Fixture fixture, String nativeChannel, String modernChannel, byte[] data, String label) throws Exception {
        fixture.channel.writeOutbound(plugin(NATIVE_SERVERBOUND_PAYLOAD, nativeChannel, data));
        fixture.channel.runPendingTasks();
        ByteBuf result = takeOutbound(fixture, label);
        try {
            officialPeerReceives(result, nativeChannel, data, label);
            expectPlugin(result, ServerboundPackets26_3.CUSTOM_PAYLOAD.getId(), modernChannel, data, label);
        }
        finally { result.release(); }
        require(fixture.channel.readOutbound() == null, label + " must emit exactly one wire packet");
        require(fixture.channel.readInbound() == null, label + " bridge must not invent inbound traffic");
    }

    /** Exercise Via's actual serverbound receiver, not a second copy of our mapping table. */
    private static void officialPeerReceives(ByteBuf wire, String nativeChannel, byte[] data, String label) throws Exception {
        ByteBuf body = wire.duplicate();
        require(Types.VAR_INT.readPrimitive(body) == ServerboundPackets26_3.CUSTOM_PAYLOAD.getId(),
                label + " must reach the modern custom-payload wire type");
        EmbeddedChannel peerChannel = new EmbeddedChannel(new ChannelDuplexHandler());
        UserConnectionImpl peer = new UserConnectionImpl(peerChannel, false);
        new ProtocolPipelineImpl(peer);
        peer.getProtocolInfo().setProtocolVersion(ProtocolVersion.v1_13);
        peer.getProtocolInfo().setServerProtocolVersion(ProtocolVersion.v1_12_2);
        peer.getProtocolInfo().setState(State.PLAY);
        ByteBuf received = Unpooled.buffer();
        try {
            Protocol1_12_2To1_13 protocol = Via.getManager().getProtocolManager().getProtocol(Protocol1_12_2To1_13.class);
            require(protocol != null, "Official peer protocol must be available");
            PacketWrapper wrapper = PacketWrapper.create(ServerboundPackets1_13.CUSTOM_PAYLOAD, body, peer);
            protocol.transform(Direction.SERVERBOUND, State.PLAY, wrapper);
            require(!wrapper.isCancelled(), label + " must not be cancelled by the official receiver");
            wrapper.writeToBuffer(received);
            Types.VAR_INT.readPrimitive(received); // Its mapped 1.12.2 packet id, not the 26.3 id.
            require(nativeChannel.equals(Types.STRING.read(received)), label + " must reach the peer's native Forge channel");
            byte[] actual = new byte[received.readableBytes()];
            received.readBytes(actual);
            require(Arrays.equals(data, actual), label + " must reach the peer byte-for-byte");
        } finally {
            received.release();
            peerChannel.finish();
            clear(peerChannel);
        }
    }

    private static void expectPlugin(ByteBuf packet, int expectedId, String expectedChannel, byte[] expectedData, String label) throws Exception {
        require(Types.VAR_INT.readPrimitive(packet) == expectedId, label + " packet id");
        String channel = Types.STRING.read(packet);
        require(expectedChannel.equals(channel), label + " channel expected " + expectedChannel + " got " + channel);
        byte[] actual = new byte[packet.readableBytes()];
        packet.readBytes(actual);
        require(Arrays.equals(expectedData, actual), label + " payload must be byte-for-byte unchanged");
        System.out.println("ASSERT " + label + " channel=" + channel + " bytes=" + actual.length);
    }

    private static ByteBuf takeInbound(Fixture fixture, String label) {
        Object value = fixture.channel.readInbound();
        require(value instanceof ByteBuf, label + " must reach native client as a ByteBuf");
        return (ByteBuf) value;
    }

    private static ByteBuf takeOutbound(Fixture fixture, String label) {
        Object value = fixture.channel.readOutbound();
        require(value instanceof ByteBuf, label + " must reach wire as a ByteBuf");
        return (ByteBuf) value;
    }

    private static void requireOutboundIds(Fixture fixture, int[] ids, String label) throws Exception {
        for (int id : ids) {
            ByteBuf packet = takeOutbound(fixture, label);
            try { require(Types.VAR_INT.readPrimitive(packet) == id, label + " expected packet id " + id); }
            finally { packet.release(); }
        }
        require(fixture.channel.readOutbound() == null, label + " must have no extra packet");
    }

    private static ByteBuf plugin(int id, String channel, byte[] data) throws Exception {
        ByteBuf packet = Unpooled.buffer();
        Types.VAR_INT.writePrimitive(packet, id);
        Types.STRING.write(packet, channel);
        packet.writeBytes(data);
        return packet;
    }

    private static byte[] brandBytes() throws Exception {
        ByteBuf payload = Unpooled.buffer();
        try {
            Types.STRING.write(payload, "forge-replay-fixture");
            byte[] data = new byte[payload.readableBytes()];
            payload.readBytes(data);
            return data;
        } finally { payload.release(); }
    }

    private static byte[] modListFixture() throws Exception {
        ByteBuf payload = Unpooled.buffer();
        try {
            payload.writeByte(2); // FML ModList discriminator.
            Types.VAR_INT.writePrimitive(payload, 1);
            Types.STRING.write(payload, "testmod");
            Types.STRING.write(payload, "1.0");
            byte[] data = new byte[payload.readableBytes()];
            payload.readBytes(data);
            return data;
        } finally { payload.release(); }
    }

    private static byte[] utf8(String value) { return value.getBytes(StandardCharsets.UTF_8); }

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
