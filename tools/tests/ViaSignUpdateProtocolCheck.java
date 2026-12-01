package xyz.daikirai.via.modern;

import com.viaversion.viaversion.api.Via;
import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.minecraft.BlockPosition;
import com.viaversion.viaversion.api.protocol.Protocol;
import com.viaversion.viaversion.api.protocol.ProtocolPathEntry;
import com.viaversion.viaversion.api.protocol.packet.Direction;
import com.viaversion.viaversion.api.protocol.packet.PacketType;
import com.viaversion.viaversion.api.protocol.packet.PacketWrapper;
import com.viaversion.viaversion.api.protocol.packet.State;
import com.viaversion.viaversion.api.protocol.version.ProtocolVersion;
import com.viaversion.viaversion.api.type.Types;
import com.viaversion.viaversion.connection.UserConnectionImpl;
import com.viaversion.viaversion.protocol.ProtocolPipelineImpl;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.ChannelDuplexHandler;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.ReferenceCountUtil;
import java.io.File;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.Permission;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.PacketBuffer;
import net.minecraft.network.play.client.C12PacketUpdateSign;
import net.minecraft.util.BlockPos;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.ChatStyle;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.IChatComponent;

/**
 * Offline regression for the actual native C12 writer and installed Via sign mappings.
 * The 1.8 writer emits JSON primitives for simple lines but objects for styled
 * lines/siblings; no invented modern sign payload replaces the native packet.
 * Run with a config-directory argument; --expect-baseline proves the old ViaRewind
 * mapping rejects the native object as "Invalid sign text". Normal mode requires
 * full-path text/position/side compatibility, plus a real 47-to-777 codec replay.
 * No game, OpenGL, server, socket, or anti-cheat configuration is used.
 */
public final class ViaSignUpdateProtocolCheck {
    private static int assertions;
    private static final BlockPos POSITION = new BlockPos(-31, 103, 50);

    @SuppressWarnings("rawtypes")
    private static final class Fixture implements AutoCloseable {
        final EmbeddedChannel channel = new EmbeddedChannel(new ChannelDuplexHandler());
        final UserConnectionImpl user = new UserConnectionImpl(channel, true);
        final ProtocolVersion version;
        final List<ProtocolPathEntry> path;

        Fixture(ProtocolVersion version) throws Exception {
            this.version = version;
            ProtocolPipelineImpl pipeline = new ProtocolPipelineImpl(user);
            user.getProtocolInfo().setProtocolVersion(ProtocolVersion.v1_8);
            user.getProtocolInfo().setServerProtocolVersion(version);
            user.getProtocolInfo().setClientState(State.PLAY);
            user.getProtocolInfo().setServerState(State.PLAY);
            path = version.equals(ProtocolVersion.v1_8) ? new ArrayList<ProtocolPathEntry>()
                    : Via.getManager().getProtocolManager().getProtocolPath(ProtocolVersion.v1_8, version);
            require(path != null, "Real Via path exists for native 1.8 -> " + version);
            List<Protocol> protocols = new ArrayList<Protocol>();
            for (ProtocolPathEntry entry : path) protocols.add(entry.protocol());
            pipeline.add(protocols);
        }

        public void close() {
            // Direct replay fixtures never register/login, so no UUID is assigned
            // and ConnectionManager.onDisconnect is intentionally inapplicable.
            try { channel.finish(); } finally { clear(channel); }
        }
    }

    public static void main(String[] args) {
        int exit = 0;
        try {
            System.setSecurityManager(new SecurityManager() {
                @Override public void checkPermission(Permission permission) { }
                @Override public void checkConnect(String host, int port) { throw new SecurityException("No sockets"); }
                @Override public void checkListen(int port) { throw new SecurityException("No listeners"); }
                @Override public void checkAccept(String host, int port) { throw new SecurityException("No accepts"); }
            });
            File config = new File(args[0]);
            if (!config.isDirectory() && !config.mkdirs()) throw new IllegalStateException("Cannot create config");
            Files.write(new File(config, "viaversion.yml").toPath(),
                    "checkforupdates: false\ncheck-for-updates: false\n".getBytes(StandardCharsets.UTF_8));
            ViaClient.load(config, "sign-update-protocol-check");
            require(ViaClient.ready(), "Actual Via bootstrap: " + ViaClient.problem());
            ViaClient.setDebug(false);
            nativeContract();
            if (args.length > 1 && "--expect-baseline".equals(args[1])) {
                baseline();
            } else {
                for (ProtocolVersion version : new ProtocolVersion[]{ProtocolVersion.v1_8, ProtocolVersion.v1_9,
                        ProtocolVersion.v1_12_2, ProtocolVersion.v1_19_4, ProtocolVersion.v1_20,
                        ProtocolVersion.v1_21_2, ProtocolVersion.getProtocol(777)}) replay(version);
                actualCodec();
                System.out.println("PASS ViaSignUpdateProtocolCheck (" + assertions
                        + " assertions; native C12 JSON, actual 1.8/1.9/1.12.2/1.19.4/1.20/1.21.2/26.3 paths"
                        + ", four lines, coordinates, modern front/back side, full 47-to-777 codec; no sockets/OpenGL)");
            }
        } catch (Throwable failure) { failure.printStackTrace(); exit = 1; }
        finally { System.exit(exit); }
    }

    private static void nativeContract() throws Exception {
        IChatComponent[] lines = text("abc", "", "\u4e2d\u6587", "\ud83d\ude00");
        lines[0] = loggedComponent();
        ByteBuf packet = nativePacket(POSITION, lines);
        try {
            require(Types.VAR_INT.readPrimitive(packet) == 0x12, "Native C12 packet id is 0x12");
            BlockPosition position = Types.BLOCK_POSITION1_8.read(packet);
            require(position.equals(viaPosition(POSITION)), "Native block-position encoding is retained");
            for (int i = 0; i < 4; i++) {
                String json = Types.STRING.read(packet);
                if (i == 0) require(json.startsWith("{"), "Native styled/sibling line reproduces the offending JSON object");
                require(lines[i].getUnformattedText().equals(IChatComponent.Serializer.jsonToComponent(json).getUnformattedText()),
                        "Real native component serializer round-trips line " + i);
            }
            require(!packet.isReadable(), "Native C12 contains exactly the position and four JSON strings");
        } finally { packet.release(); }
    }

    private static void baseline() throws Exception {
        try (Fixture fixture = new Fixture(ProtocolVersion.v1_9)) {
            try {
                IChatComponent[] lines = text("abc", "", "\u4e2d\u6587", "\ud83d\ude00");
                lines[0] = loggedComponent();
                ByteBuf result = translate(fixture, POSITION, lines);
                result.release();
            } catch (Exception failure) {
                for (Throwable cause = failure; cause != null; cause = cause.getCause()) {
                    if (String.valueOf(cause.getMessage()).contains("Invalid sign text")) {
                        System.out.println("PASS ViaSignUpdateProtocolCheck baseline: actual native C12 JSON object"
                                + " reproduces ViaRewind Invalid sign text (" + assertions + " assertions)");
                        return;
                    }
                }
                throw failure;
            }
        }
        throw new AssertionError("Expected unpatched ViaRewind to reject native sign JSON objects");
    }

    private static IChatComponent[][] cases() {
        IChatComponent styled = new ChatComponentText("styled").setChatStyle(new ChatStyle().setBold(true));
        styled.appendSibling(new ChatComponentText(" sibling").setChatStyle(new ChatStyle().setColor(EnumChatFormatting.RED)));
        // Exact component from the real disconnected client's SIGN_UPDATE log.
        IChatComponent logged = loggedComponent();
        require("^^^^^^^^^^^^^^^".equals(logged.getUnformattedText()), "Logged styled/sibling component has the expected plain text");
        return new IChatComponent[][]{
                text("abc", "", "\u4e2d\u6587\u544a\u793a\u724c", "\ud83d\ude00\ud83d\ude80"),
                text("\"quoted\"", "C:\\sign\\path", "  spaces  ", "fourth line"),
                text("", "", "", ""),
                text("{\"text\":\"literal\"}", "[1,true,null]", "true", "\\n stays literal"),
                new IChatComponent[]{styled, new ChatComponentText("normal"), new ChatComponentText(""), new ChatComponentText("last")},
                new IChatComponent[]{logged, new ChatComponentText(""), new ChatComponentText(""), new ChatComponentText("")}
        };
    }

    private static void replay(ProtocolVersion version) throws Exception {
        try (Fixture fixture = new Fixture(version)) {
            for (IChatComponent[] lines : cases()) check(fixture, POSITION, lines, true);
            check(fixture, new BlockPos(-30000000, 255, 29999999), text("edge", "position", "test", ""), true);
            if (version.newerThanOrEqualTo(ProtocolVersion.v1_20)) {
                open(fixture, POSITION, false);
                check(fixture, POSITION, text("back", "\u80cc\u9762", "\ud83d\ude00", ""), false);
                check(fixture, POSITION, text("default", "front", "after", "consumption"), true);
                open(fixture, POSITION, false);
                check(fixture, new BlockPos(-30, 103, 50), text("other", "position", "uses", "front"), true);
                open(fixture, POSITION, false);
                open(fixture, POSITION, true);
                check(fixture, POSITION, text("explicit", "front", "resets", "back"), true);
            }
            System.out.println("Sign update full path " + version + " PASS");
        }
    }

    @SuppressWarnings("rawtypes")
    private static ByteBuf translate(Fixture fixture, BlockPos position, IChatComponent[] lines) throws Exception {
        ByteBuf source = nativePacket(position, lines);
        ByteBuf result = Unpooled.buffer();
        try {
            int id = Types.VAR_INT.readPrimitive(source);
            PacketWrapper packet = PacketWrapper.create(id, source, fixture.user);
            fixture.user.getProtocolInfo().getPipeline().transform(Direction.SERVERBOUND, State.PLAY, packet);
            require(!packet.isCancelled(), "Native sign is not cancelled for " + fixture.version);
            if (!fixture.path.isEmpty()) {
                PacketType type = packet.getPacketType();
                require(type != null && "SIGN_UPDATE".equals(type.getName()), "Actual final serverbound packet is SIGN_UPDATE");
            }
            packet.writeToBuffer(result);
            return result;
        } catch (Throwable failure) {
            result.release();
            throw failure;
        } finally { source.release(); }
    }

    private static void check(Fixture fixture, BlockPos position, IChatComponent[] lines, boolean front) throws Exception {
        ByteBuf translated = translate(fixture, position, lines);
        try {
            if (fixture.version.equals(ProtocolVersion.v1_8)) {
                ByteBuf original = nativePacket(position, lines);
                try { require(original.equals(translated), "Direct native 1.8 path preserves every original byte"); }
                finally { original.release(); }
                return;
            }
            Types.VAR_INT.readPrimitive(translated);
            assertBody(translated, fixture.version, position, lines, front);
        } finally { translated.release(); }
    }

    private static void assertBody(ByteBuf translated, ProtocolVersion version, BlockPos position,
                                   IChatComponent[] lines, boolean front) throws Exception {
        BlockPosition actual = version.newerThanOrEqualTo(ProtocolVersion.v1_14)
                ? Types.BLOCK_POSITION1_14.read(translated) : Types.BLOCK_POSITION1_8.read(translated);
        require(actual.equals(viaPosition(position)), "Signed position preserved for " + version);
        boolean slotAfterLines = version.newerThanOrEqualTo(ProtocolVersion.getProtocol(777));
        if (version.newerThanOrEqualTo(ProtocolVersion.v1_20) && !slotAfterLines) {
            require(Types.BOOLEAN.read(translated) == front, "Actual sign front/back side preserved for " + version);
        }
        for (int i = 0; i < 4; i++) require(lines[i].getUnformattedText().equals(Types.STRING.read(translated)),
                "Plain content, escapes and Unicode preserved exactly in line " + i + " for " + version);
        // Official 26.3 ServerboundSignUpdatePacket.STREAM_CODEC: position,
        // fixedSizeList(stringUtf8(384), 4), SignTextSlot VarInt (BACK=0, FRONT=1).
        if (slotAfterLines) require(Types.VAR_INT.readPrimitive(translated) == (front ? 1 : 0),
                "Actual 26.3 SignTextSlot follows all four lines (FRONT=1/BACK=0)");
        require(!translated.isReadable(), "Exactly four lines and no trailing JSON/side bytes for " + version);
    }

    @SuppressWarnings("rawtypes")
    private static void open(Fixture fixture, BlockPos position, boolean front) throws Exception {
        Protocol highest = fixture.path.get(fixture.path.size() - 1).protocol();
        PacketType type = highest.getPacketTypesProvider().unmappedClientboundType(State.PLAY, "OPEN_SIGN_EDITOR");
        require(type != null, "Selected modern server has OPEN_SIGN_EDITOR");
        ByteBuf source = Unpooled.buffer(), result = Unpooled.buffer();
        try {
            Types.BLOCK_POSITION1_14.write(source, viaPosition(position));
            if (fixture.version.newerThanOrEqualTo(ProtocolVersion.getProtocol(777)))
                Types.VAR_INT.writePrimitive(source, front ? 1 : 0);
            else Types.BOOLEAN.write(source, front);
            PacketWrapper packet = PacketWrapper.create(type, source, fixture.user);
            fixture.user.getProtocolInfo().getPipeline().transform(Direction.CLIENTBOUND, State.PLAY, packet);
            require(!packet.isCancelled(), "Real modern editor open reaches native client");
            packet.writeToBuffer(result);
            require(Types.VAR_INT.readPrimitive(result) == 0x36, "Editor open reaches native packet id 0x36");
            require(Types.BLOCK_POSITION1_8.read(result).equals(viaPosition(position)), "Editor open position survives complete path");
            require(!result.isReadable(), "Modern side flag is consumed before the native editor packet");
        } finally { source.release(); result.release(); }
    }

    private static void actualCodec() throws Exception {
        Class<?> type = Class.forName("xyz.daikirai.via.modern.ViaMovementOrderCheck$Fixture");
        Constructor<?> constructor = type.getDeclaredConstructor();
        constructor.setAccessible(true);
        Object shared = constructor.newInstance();
        Field channelField = type.getDeclaredField("channel"); channelField.setAccessible(true);
        EmbeddedChannel channel = (EmbeddedChannel) channelField.get(shared);
        Method close = type.getDeclaredMethod("close"); close.setAccessible(true);
        try {
            clear(channel);
            for (IChatComponent[] lines : cases()) {
                require(channel.writeOutbound(nativePacket(POSITION, lines)), "Real native sign write emits a modern packet");
                channel.runPendingTasks();
                Object value = channel.readOutbound();
                require(value instanceof ByteBuf, "Real 47-to-777 Via codec outputs a ByteBuf");
                ByteBuf packet = (ByteBuf) value;
                try {
                    require(Types.VAR_INT.readPrimitive(packet)
                                    == com.viaversion.viaversion.protocols.v26_2to26_3.packet.ServerboundPackets26_3.SIGN_UPDATE.getId(),
                            "Real encoded packet has the actual 26.3 sign-update id");
                    assertBody(packet, ProtocolVersion.getProtocol(777), POSITION, lines, true);
                } finally { packet.release(); }
                require(channel.readOutbound() == null, "Exactly one sign packet per native write");
            }
        } finally { close.invoke(shared); }
    }

    private static ByteBuf nativePacket(BlockPos position, IChatComponent[] lines) throws Exception {
        ByteBuf packet = Unpooled.buffer();
        try {
            Types.VAR_INT.writePrimitive(packet, 0x12);
            new C12PacketUpdateSign(position, lines).writePacketData(new PacketBuffer(packet));
            return packet;
        } catch (Throwable failure) { packet.release(); throw failure; }
    }

    private static IChatComponent[] text(String... lines) {
        if (lines.length != 4) throw new IllegalArgumentException("Exactly four sign lines required");
        IChatComponent[] result = new IChatComponent[4];
        for (int i = 0; i < result.length; i++) result[i] = new ChatComponentText(lines[i]);
        return result;
    }

    private static IChatComponent loggedComponent() {
        return IChatComponent.Serializer.jsonToComponent(
                "{\"italic\":false,\"extra\":[\"^^^^^^^^^^^^^^^\"],\"text\":\"\"}");
    }

    private static BlockPosition viaPosition(BlockPos position) {
        return new BlockPosition(position.getX(), position.getY(), position.getZ());
    }

    private static void clear(EmbeddedChannel channel) {
        Object packet;
        while ((packet = channel.readInbound()) != null) ReferenceCountUtil.release(packet);
        while ((packet = channel.readOutbound()) != null) ReferenceCountUtil.release(packet);
    }

    private static void require(boolean condition, String message) {
        assertions++;
        if (!condition) throw new AssertionError(message);
    }
}
