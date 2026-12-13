package xyz.daikirai.via.modern;

import xyz.daikirai.mixin.via.network.S34PacketMapsAccessor;
import com.viaversion.viaversion.api.connection.ProtocolInfo;
import com.viaversion.viaversion.api.protocol.Protocol;
import com.viaversion.viaversion.api.protocol.packet.PacketType;
import com.viaversion.viaversion.api.protocol.packet.State;
import com.viaversion.viaversion.exception.CancelCodecException;
import com.viaversion.viaversion.platform.ViaEncodeHandler;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.Channel;
import io.netty.channel.ChannelDuplexHandler;
import io.netty.channel.ChannelHandler;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelPromise;
import io.netty.util.AttributeKey;
import net.minecraft.network.Packet;
import net.minecraft.network.PacketBuffer;
import net.minecraft.network.handshake.client.C00Handshake;
import net.minecraft.network.login.server.S00PacketDisconnect;
import net.minecraft.network.play.server.S01PacketJoinGame;
import net.minecraft.network.play.server.S34PacketMaps;
import net.minecraft.network.play.server.S40PacketDisconnect;

import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.TimeUnit;

/** Observes connection metadata only. Never sends, retains, or changes a packet. */
public final class ViaDiagnostics {
    private static final String NAME = "boop-via-diagnostics";
    private static final String WIRE_NAME = NAME + "-wire";
    private static final AttributeKey<Trace> KEY = AttributeKey.valueOf(NAME);
    private static final int FRAME_LIMIT = 128;
    private static final int PLAY_RECENT_LIMIT = 64;
    private static final int ITEM_FRAME_SAMPLE_LIMIT = 128;
    private static final Set<Integer> LOGGED_ITEM_FRAMES = Collections.newSetFromMap(
            new ConcurrentHashMap<Integer, Boolean>());
    private static final AtomicInteger ITEM_FRAME_SAMPLES = new AtomicInteger();

    private ViaDiagnostics() { }

    public static boolean itemFrameDiagnosticsEnabled() {
        return ViaClient.debugging() && ITEM_FRAME_SAMPLES.get() < ITEM_FRAME_SAMPLE_LIMIT;
    }

    /** A bounded, debug-only sample of visible item-frame stacks near the player. */
    public static void itemFrame(int entityId, int x, int y, int z, int itemId, int damage, int count) {
        if (!ViaClient.debugging() || ITEM_FRAME_SAMPLES.get() >= ITEM_FRAME_SAMPLE_LIMIT
                || !LOGGED_ITEM_FRAMES.add(entityId)) return;
        int sample = ITEM_FRAME_SAMPLES.incrementAndGet();
        ViaClient.debug("hub-map item-frame sample={} entity={} pos={},{},{} item={} damage={} count={}",
                sample, entityId, x, y, z, itemId, damage, count);
    }

    private static final class Trace {
        final String id;
        final long started = System.nanoTime();
        int frames;
        int packets;
        int consumed;
        int mapPackets;
        String phase = "not observed";
        boolean joined;
        final ArrayDeque<String> playRecent = new ArrayDeque<String>();
        int playDumps;

        Trace(Channel channel) {
            id = Integer.toHexString(channel.hashCode());
        }

        long elapsed() {
            return TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - started);
        }
    }

    /** Also observes Via's generated replies, which bypass the normal encode method. */
    static void installWire(Channel channel) {
        if (!ViaClient.debugging() || channel.attr(KEY).get() == null
                || channel.pipeline().get(ViaEncodeHandler.NAME) == null) return;
        ChannelHandler existing = channel.pipeline().get(WIRE_NAME);
        if (existing != null) {
            // Compression reordering moves Via's encoder. Keep this observer on its
            // uncompressed wire side, including for context.writeAndFlush replies.
            List<String> names = channel.pipeline().names();
            if (names.indexOf(WIRE_NAME) == names.indexOf(ViaEncodeHandler.NAME) - 1) return;
            channel.pipeline().remove(existing);
            channel.pipeline().addBefore(ViaEncodeHandler.NAME, WIRE_NAME, existing);
            return;
        }
        channel.pipeline().addBefore(ViaEncodeHandler.NAME, WIRE_NAME, new ChannelDuplexHandler() {
            @Override
            public boolean isSharable() {
                return true; // Netty 4.0 also checks this when moving a removed handler.
            }

            @Override
            public void write(ChannelHandlerContext ctx, Object msg, ChannelPromise promise) throws Exception {
                try {
                    Trace trace = ctx.channel().attr(KEY).get();
                    if (ViaClient.debugging() && trace != null) {
                        if (msg instanceof ByteBuf) frame(ctx.channel(), "OUT wire", (ByteBuf) msg, false);
                        promise.addListener(future -> {
                            if (!future.isSuccess()) failure(ctx.channel(), "wire write", future.cause());
                        });
                    }
                } catch (RuntimeException ignored) {
                    // A void promise cannot have listeners. Observation must still pass the write.
                }
                super.write(ctx, msg, promise);
            }
        });
    }

    static void install(Channel channel) {
        if (!ViaClient.debugging() || channel.pipeline().get(NAME) != null
                || channel.pipeline().get("packet_handler") == null) return;
        Trace trace = new Trace(channel);
        channel.attr(KEY).set(trace);
        channel.pipeline().addBefore("packet_handler", NAME, new ChannelDuplexHandler() {
            @Override
            public void channelActive(ChannelHandlerContext ctx) throws Exception {
                log(ctx.channel(), "TCP active remote=" + ctx.channel().remoteAddress()
                        + " local=" + ctx.channel().localAddress() + " pipeline=" + ctx.pipeline().names());
                // Reporting a wait must not create network traffic or change a timeout.
                ctx.executor().schedule(() -> {
                    if (ctx.channel().isActive() && !trace.joined) {
                        log(ctx.channel(), "still open after " + trace.elapsed()
                                + " ms; last phase=" + trace.phase + " pipeline=" + ctx.pipeline().names());
                    }
                }, 15, TimeUnit.SECONDS);
                super.channelActive(ctx);
            }

            @Override
            public void channelRead(ChannelHandlerContext ctx, Object msg) throws Exception {
                packet(ctx.channel(), "IN", msg);
                super.channelRead(ctx, msg);
            }

            @Override
            public void write(ChannelHandlerContext ctx, Object msg, ChannelPromise promise) throws Exception {
                packet(ctx.channel(), "OUT", msg);
                super.write(ctx, msg, promise);
            }

            @Override
            public void exceptionCaught(ChannelHandlerContext ctx, Throwable cause) throws Exception {
                failure(ctx.channel(), "pipeline", cause);
                super.exceptionCaught(ctx, cause);
            }

            @Override
            public void channelInactive(ChannelHandlerContext ctx) throws Exception {
                dumpPlay(ctx.channel(), "connection closed");
                log(ctx.channel(), "TCP closed after " + trace.elapsed() + " ms; joined="
                        + trace.joined + " last phase=" + trace.phase);
                super.channelInactive(ctx);
            }
        });
    }

    /** Packet ids and phase metadata at the Via codec boundary, never packet payloads. */
    static void frame(Channel channel, String direction, ByteBuf bytes, boolean handshake) {
        Trace trace = channel.attr(KEY).get();
        if (!ViaClient.debugging() || trace == null) return;
        try {
            state(channel);
            if (trace.joined) {
                ByteBuf copy = bytes.duplicate();
                int id = readVarInt(copy);
                recent(trace, trace.elapsed() + "ms " + direction + " id=0x"
                        + Integer.toHexString(id) + " bytes=" + bytes.readableBytes());
                return;
            }
            String phase = trace.phase;
            if (trace.frames >= FRAME_LIMIT) return;
            trace.frames++;
            // Duplicate has independent indexes and is neither retained nor released.
            ByteBuf copy = bytes.duplicate();
            int id = readVarInt(copy);
            log(channel, direction + " id=0x" + Integer.toHexString(id)
                    + " bytes=" + bytes.readableBytes() + " " + phase);
            if ("IN before Via".equals(direction)) payloadChannel(channel, copy, id);
            if (handshake && id == 0) handshake(channel, direction, copy);
            if (trace.frames == FRAME_LIMIT) log(channel, "frame trace capped at " + FRAME_LIMIT);
        } catch (RuntimeException ignored) {
            // Malformed or partial frames still belong to the original decoder.
        }
    }

    /** A channel identifier is protocol metadata; never log its plugin payload. */
    private static void payloadChannel(Channel channel, ByteBuf body, int id) {
        ViaSession session = ViaSession.of(channel);
        if (session == null) return;
        ProtocolInfo info = session.user.getProtocolInfo();
        State state = info.getServerState();
        if (state != State.CONFIGURATION && state != State.PLAY) return;
        List<Protocol> pipes = info.getPipeline().pipes();
        for (int i = pipes.size() - 1; i >= 0; i--) {
            Protocol<?, ?, ?, ?> protocol = pipes.get(i);
            if (protocol.isBaseProtocol()) continue;
            PacketType type = protocol.getPacketTypesProvider().unmappedClientboundType(state, id);
            if (type != null && "CUSTOM_PAYLOAD".equals(type.getName())) {
                int length = readVarInt(body);
                if (length < 1 || length > 256 || body.readableBytes() < length) return;
                byte[] name = new byte[length];
                body.readBytes(name);
                log(channel, "IN plugin channel=" + clean(new String(name, StandardCharsets.UTF_8)));
            }
            return;
        }
    }

    static void failure(Channel channel, String where, Throwable cause) {
        try {
            if (!ViaClient.debugging() || channel.attr(KEY).get() == null) return;
            // Via deliberately cancels packets it has consumed (including configuration packets).
            if (cause instanceof CancelCodecException) {
                Trace trace = channel.attr(KEY).get();
                if (!trace.joined && trace.consumed < FRAME_LIMIT) {
                    trace.consumed++;
                    log(channel, where + " consumed by Via (" + cause.getClass().getName() + ")");
                }
            } else {
                dumpPlay(channel, where + " failed");
                ViaClient.LOGGER.warn("[debug] [conn {}] {} failed; {}",
                        channel.attr(KEY).get().id, where, phase(channel), cause);
            }
        } catch (RuntimeException ignored) {
            // Preserve the original codec exception even if diagnostic state is incomplete.
        }
    }

    static void log(Channel channel, String message) {
        Trace trace = channel.attr(KEY).get();
        if (trace != null) ViaClient.debug("[conn {} +{}ms] {}", trace.id, trace.elapsed(), clean(message));
    }

    /** Also called for packets consumed by Via, which have no decoded output. */
    static void state(Channel channel) {
        try {
            Trace trace = channel.attr(KEY).get();
            if (!ViaClient.debugging() || trace == null) return;
            String phase = phase(channel);
            if (!phase.equals(trace.phase)) {
                trace.phase = phase;
                log(channel, "phase=" + phase);
            }
        } catch (RuntimeException ignored) {
            // State reporting is optional; never interrupt login or a deliberate Via cancellation.
        }
    }

    private static String phase(Channel channel) {
        ViaSession session = ViaSession.of(channel);
        if (session == null) return "native 1.8";
        ProtocolInfo info = session.user.getProtocolInfo();
        return "client=" + info.getClientState() + " server=" + info.getServerState()
                + " protocols=" + info.getProtocolVersion() + "->" + info.getServerProtocolVersion();
    }

    private static void packet(Channel channel, String direction, Object msg) {
        Trace trace = channel.attr(KEY).get();
        if (!ViaClient.debugging() || trace == null) return;
        try {
            boolean disconnect = msg instanceof S00PacketDisconnect || msg instanceof S40PacketDisconnect;
            if (msg instanceof S34PacketMaps && trace.mapPackets < FRAME_LIMIT) {
                S34PacketMaps maps = (S34PacketMaps) msg;
                trace.mapPackets++;
                S34PacketMapsAccessor mapData = (S34PacketMapsAccessor) maps;
                byte[] pixels = mapData.boop$getMapDataBytes();
                log(channel, direction + " Hub-map pixels id=" + maps.getMapId()
                        + " patch=" + mapData.boop$getMapMinX() + "," + mapData.boop$getMapMinY()
                        + "+" + mapData.boop$getMapMaxX() + "x" + mapData.boop$getMapMaxY()
                        + " bytes=" + (pixels == null ? 0 : pixels.length));
            }
            if (trace.joined) {
                recent(trace, trace.elapsed() + "ms " + direction + " decoded="
                        + msg.getClass().getSimpleName());
            }
            if (!trace.joined && trace.packets < FRAME_LIMIT) {
                trace.packets++;
                log(channel, direction + " decoded=" + msg.getClass().getSimpleName());
            }
            if (msg instanceof C00Handshake || disconnect) {
                PacketBuffer buffer = new PacketBuffer(Unpooled.buffer());
                try {
                    ((Packet<?>) msg).writePacketData(buffer);
                    if (disconnect) {
                        dumpPlay(channel, "server disconnect");
                        log(channel, "server disconnect=" + clean(buffer.readChatComponent().getUnformattedText()));
                    } else {
                        handshake(channel, "OUT native handshake", buffer);
                    }
                } finally {
                    buffer.release();
                }
            }
            if (msg instanceof S01PacketJoinGame) {
                trace.joined = true;
                trace.phase = phase(channel);
                log(channel, "JOIN_GAME received; " + trace.phase
                        + "; login trace stopped; last 64 play metadata entries buffered for disconnect/errors");
            }
        } catch (Exception ignored) {
            // An observer may never turn a diagnostic failure into a connection failure.
        }
    }

    /** Bounded packet metadata only: no positions, chat, inventory or plugin payloads. */
    private static void recent(Trace trace, String entry) {
        if (trace.playRecent.size() == PLAY_RECENT_LIMIT) trace.playRecent.removeFirst();
        trace.playRecent.addLast(entry);
    }

    private static void dumpPlay(Channel channel, String reason) {
        Trace trace = channel.attr(KEY).get();
        if (!ViaClient.debugging() || trace == null || !trace.joined
                || trace.playRecent.isEmpty() || trace.playDumps >= 3) return;
        trace.playDumps++;
        log(channel, "recent PLAY metadata (" + reason + "); " + phase(channel));
        for (String entry : trace.playRecent) log(channel, "recent " + entry);
    }

    private static void handshake(Channel channel, String direction, ByteBuf body) {
        int protocol = readVarInt(body);
        int length = readVarInt(body);
        if (length < 0 || length > 1024 || body.readableBytes() < length + 3) return;
        byte[] hostBytes = new byte[length];
        body.readBytes(hostBytes);
        String host = new String(hostBytes, StandardCharsets.UTF_8);
        // Forge appends a NUL-delimited marker; do not dump any extension data.
        int suffix = host.indexOf('\0');
        if (suffix >= 0) host = host.substring(0, suffix);
        int port = body.readUnsignedShort();
        int nextState = readVarInt(body);
        if (ViaSession.of(channel) == null) {
            channel.attr(KEY).get().phase = "native " + protocol + " next=" + nextState;
        }
        log(channel, direction + " protocol=" + protocol + " host=" + clean(host)
                + " port=" + port + " next=" + (nextState == 1 ? "STATUS" : nextState == 2 ? "LOGIN" : nextState));
    }

    private static int readVarInt(ByteBuf bytes) {
        int result = 0;
        for (int shift = 0; shift < 35; shift += 7) {
            int value = bytes.readUnsignedByte();
            result |= (value & 0x7F) << shift;
            if ((value & 0x80) == 0) return result;
        }
        throw new IllegalArgumentException("VarInt too long");
    }

    private static String clean(String text) {
        String clean = text.replace('\r', ' ').replace('\n', ' ').replace('\0', ' ');
        return clean.length() > 2048 ? clean.substring(0, 2048) + "..." : clean;
    }
}
