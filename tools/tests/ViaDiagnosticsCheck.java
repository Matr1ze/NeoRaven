package xyz.daikirai.via.modern;

import com.viaversion.viaversion.exception.CancelDecoderException;
import com.viaversion.viaversion.exception.CancelEncoderException;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.ChannelDuplexHandler;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.AttributeKey;

import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;

/** Offline checks: uses embedded channels only and never opens a socket. */
public final class ViaDiagnosticsCheck {
    private static int assertions;

    private ViaDiagnosticsCheck() { }

    public static void main(String[] args) throws Exception {
        boolean originalDebug = ViaClient.debugging();
        try {
            ViaClient.setDebug(true);
            bufferObservationPreservesOwnership();
            pipelinePassesTheSameObjects();
            wireObserverPreservesWritesAndReorders();
            malformedFramesAreNonIntrusive();
            cachedCancellationUsesTheViaContract();
            traceBudgetsSaturate();
            completedJoinStopsPacketTracing();
            playMetadataIsBoundedAndNonIntrusive();
            disabledDebugDoesNotRecord();
            System.out.println("PASS ViaDiagnosticsCheck (" + assertions + " assertions; no sockets opened)");
        } finally {
            ViaClient.setDebug(originalDebug);
        }
    }

    private static EmbeddedChannel channel() {
        ChannelDuplexHandler anchor = new ChannelDuplexHandler();
        EmbeddedChannel channel = new EmbeddedChannel(anchor);
        channel.pipeline().addBefore(channel.pipeline().context(anchor).name(),
                "packet_handler", new ChannelDuplexHandler());
        ViaDiagnostics.install(channel);
        return channel;
    }

    private static void bufferObservationPreservesOwnership() throws Exception {
        EmbeddedChannel channel = channel();
        ByteBuf buffer = Unpooled.buffer();
        try {
            check(trace(channel) != null, "debug observer must be installed");
            buffer.writeByte(0x7E); // Ensure the observer honors a nonzero readerIndex.
            writeVarInt(buffer, 0); // Packet id.
            writeVarInt(buffer, 777); // Announced protocol, not a network request.
            byte[] host = "example.invalid\0FML\0".getBytes(StandardCharsets.UTF_8);
            writeVarInt(buffer, host.length);
            buffer.writeBytes(host);
            buffer.writeShort(25565);
            writeVarInt(buffer, 2); // Login intent.
            buffer.readerIndex(1);
            assertUnchanged(channel, buffer, true, "valid handshake");
            check(integer(trace(channel), "frames") == 1, "one frame must be observed");
        } finally {
            buffer.release();
            channel.finish();
        }
    }

    private static void pipelinePassesTheSameObjects() throws Exception {
        EmbeddedChannel channel = channel();
        ByteBuf inbound = Unpooled.wrappedBuffer(new byte[]{0x01, 0x02, 0x03});
        ByteBuf outbound = Unpooled.wrappedBuffer(new byte[]{0x04, 0x05});
        try {
            int inReader = inbound.readerIndex();
            int inWriter = inbound.writerIndex();
            int inRef = inbound.refCnt();
            check(channel.writeInbound(inbound), "inbound object must reach the embedded queue");
            check(channel.readInbound() == inbound, "inbound object identity must be preserved");
            check(inbound.readerIndex() == inReader, "inbound readerIndex must be preserved");
            check(inbound.writerIndex() == inWriter, "inbound writerIndex must be preserved");
            check(inbound.refCnt() == inRef, "inbound refCnt must be preserved");
            check(integer(trace(channel), "packets") == 1,
                    "inbound data must actually pass through the diagnostic observer");

            int outReader = outbound.readerIndex();
            int outWriter = outbound.writerIndex();
            int outRef = outbound.refCnt();
            check(channel.writeOutbound(outbound), "outbound object must reach the embedded queue");
            check(channel.readOutbound() == outbound, "outbound object identity must be preserved");
            check(outbound.readerIndex() == outReader, "outbound readerIndex must be preserved");
            check(outbound.writerIndex() == outWriter, "outbound writerIndex must be preserved");
            check(outbound.refCnt() == outRef, "outbound refCnt must be preserved");
            check(integer(trace(channel), "packets") == 2,
                    "outbound data must actually pass through the diagnostic observer");
        } finally {
            inbound.release();
            outbound.release();
            channel.finish();
        }
    }

    private static void malformedFramesAreNonIntrusive() {
        EmbeddedChannel channel = channel();
        byte[][] malformed = {
                {},
                {(byte) 0x80},
                {(byte) 0x80, (byte) 0x80, (byte) 0x80, (byte) 0x80, (byte) 0x80, 0},
                {0, 47, 10, 'a'}, // Truncated hostname.
                {0, 47, (byte) 0xFF, (byte) 0xFF, (byte) 0xFF, (byte) 0xFF, 0x07} // Oversized hostname.
        };
        try {
            for (int i = 0; i < malformed.length; i++) {
                ByteBuf buffer = Unpooled.wrappedBuffer(malformed[i]);
                try {
                    assertUnchanged(channel, buffer, true, "malformed frame " + i);
                } finally {
                    buffer.release();
                }
            }
        } finally {
            channel.finish();
        }
    }

    private static void wireObserverPreservesWritesAndReorders() throws Exception {
        EmbeddedChannel channel = channel();
        String encoder = "via-encoder";
        String observer = "boop-via-diagnostics-wire";
        channel.pipeline().addBefore("packet_handler", encoder, new ChannelDuplexHandler());
        ViaDiagnostics.installWire(channel);
        ByteBuf generated = Unpooled.wrappedBuffer(new byte[]{3});
        ByteBuf normal = Unpooled.wrappedBuffer(new byte[]{0});
        ByteBuf voidWrite = Unpooled.wrappedBuffer(new byte[]{2});
        try {
            channel.pipeline().context(encoder).writeAndFlush(generated);
            check(channel.readOutbound() == generated, "generated replies must preserve object identity");
            check(integer(trace(channel), "frames") == 1, "generated replies must pass through the wire observer");
            check(generated.readerIndex() == 0 && generated.refCnt() == 1,
                    "generated reply ownership must be preserved");

            channel.pipeline().addBefore(encoder, "compress", new ChannelDuplexHandler());
            ViaDiagnostics.installWire(channel);
            check(channel.pipeline().names().indexOf(observer)
                            == channel.pipeline().names().indexOf(encoder) - 1,
                    "wire observer must follow the moved encoder across compression changes");
            check(channel.writeOutbound(normal), "normal writes must still reach the wire");
            check(channel.readOutbound() == normal, "normal wire writes must preserve identity");
            check(integer(trace(channel), "frames") == 2, "normal writes must be observed exactly once");

            channel.pipeline().context(encoder).writeAndFlush(voidWrite, channel.voidPromise());
            check(channel.readOutbound() == voidWrite, "void promise writes must still pass through");
            check(integer(trace(channel), "frames") == 3, "void promise writes must be observed exactly once");
            ViaDiagnostics.installWire(channel);
            check(channel.pipeline().names().indexOf(observer)
                            == channel.pipeline().names().indexOf(encoder) - 1,
                    "repeated observer installation must be idempotent");
        } finally {
            generated.release();
            normal.release();
            voidWrite.release();
            channel.finish();
        }
    }

    private static void cachedCancellationUsesTheViaContract() throws Exception {
        EmbeddedChannel channel = channel();
        try {
            check(CancelDecoderException.CACHED.getClass().getSimpleName().isEmpty(),
                    "fixture must use Via's anonymous cached exception");
            ViaDiagnostics.failure(channel, "decode", CancelDecoderException.CACHED);
            ViaDiagnostics.failure(channel, "encode", CancelEncoderException.CACHED);
            check(integer(trace(channel), "consumed") == 2, "cached decoder and encoder cancels must be recognized");
            ViaDiagnostics.failure(channel, "real error", new IllegalStateException("fixture"));
            check(integer(trace(channel), "consumed") == 2, "real failures must not count as normal cancels");
        } finally {
            channel.finish();
        }
    }

    private static void traceBudgetsSaturate() throws Exception {
        EmbeddedChannel channel = channel();
        ByteBuf buffer = Unpooled.wrappedBuffer(new byte[]{0x01});
        try {
            for (int i = 0; i < 160; i++) ViaDiagnostics.frame(channel, "test", buffer, false);
            check(integer(trace(channel), "frames") == 128, "frame detail budget must stop at 128");
            for (int i = 0; i < 160; i++) {
                ViaDiagnostics.failure(channel, "test", CancelDecoderException.CACHED);
            }
            check(integer(trace(channel), "consumed") == 128, "normal cancellation log budget must stop at 128");
            check(buffer.readerIndex() == 0 && buffer.writerIndex() == 1 && buffer.refCnt() == 1,
                    "repeated observations must preserve the source buffer");
        } finally {
            buffer.release();
            channel.finish();
        }
    }

    private static void completedJoinStopsPacketTracing() throws Exception {
        EmbeddedChannel channel = channel();
        ByteBuf buffer = Unpooled.wrappedBuffer(new byte[]{0x01});
        try {
            Object trace = trace(channel);
            Field joined = trace.getClass().getDeclaredField("joined");
            joined.setAccessible(true);
            joined.setBoolean(trace, true);
            ViaDiagnostics.frame(channel, "after join", buffer, false);
            ViaDiagnostics.failure(channel, "after join", CancelDecoderException.CACHED);
            check(integer(trace, "frames") == 0, "frames must not be recorded after Join Game");
            check(integer(trace, "consumed") == 0, "normal cancels must not be recorded after Join Game");
        } finally {
            buffer.release();
            channel.finish();
        }
    }

    private static void disabledDebugDoesNotRecord() throws Exception {
        EmbeddedChannel existing = channel();
        ByteBuf buffer = Unpooled.wrappedBuffer(new byte[]{0x01});
        try {
            ViaClient.setDebug(false);
            Object trace = trace(existing);
            int frames = integer(trace, "frames");
            int consumed = integer(trace, "consumed");
            int packets = integer(trace, "packets");
            ViaDiagnostics.frame(existing, "disabled", buffer, false);
            ViaDiagnostics.failure(existing, "disabled", CancelDecoderException.CACHED);
            check(existing.writeInbound(buffer), "disabled observer must still pass inbound data");
            check(existing.readInbound() == buffer, "disabling debug must preserve object identity");
            check(integer(trace, "frames") == frames, "disabled debug must not record frame detail");
            check(integer(trace, "consumed") == consumed, "disabled debug must not record cancellations");
            check(integer(trace, "packets") == packets, "disabled debug must not record decoded packets");
            EmbeddedChannel fresh = channel();
            try {
                check(trace(fresh) == null, "debug disabled at connection creation must not install an observer");
            } finally {
                fresh.finish();
            }
        } finally {
            buffer.release();
            existing.finish();
            ViaClient.setDebug(true);
        }
    }

    private static void playMetadataIsBoundedAndNonIntrusive() throws Exception {
        EmbeddedChannel channel = channel();
        ByteBuf buffer = Unpooled.wrappedBuffer(new byte[]{0x33, 0x55, 0x66});
        try {
            Object trace = trace(channel);
            Field joined = trace.getClass().getDeclaredField("joined");
            joined.setAccessible(true);
            joined.setBoolean(trace, true);
            Field entries = trace.getClass().getDeclaredField("playRecent");
            entries.setAccessible(true);
            @SuppressWarnings("unchecked")
            java.util.ArrayDeque<String> recent = (java.util.ArrayDeque<String>) entries.get(trace);
            for (int i = 0; i < 160; i++) ViaDiagnostics.frame(channel, "IN before Via", buffer, false);
            check(recent.size() == 64, "post-join metadata must retain at most 64 entries");
            check(recent.getLast().contains("id=0x33 bytes=3"), "metadata must identify id and byte count");
            check(recent.getLast().matches("[0-9]+ms IN before Via id=0x33 bytes=3"),
                    "packet payload bytes must not be recorded");
            check(buffer.readerIndex() == 0 && buffer.writerIndex() == 3 && buffer.refCnt() == 1,
                    "post-join observation must preserve buffer ownership and indexes");
            check(integer(trace, "frames") == 0, "play metadata must not consume the login detail budget");
            ViaClient.setDebug(false);
            String last = recent.getLast();
            ViaDiagnostics.frame(channel, "disabled", buffer, false);
            check(recent.size() == 64 && last.equals(recent.getLast()),
                    "disabled debug must not update post-join metadata");
            ViaClient.setDebug(true);
            for (int i = 0; i < 5; i++) {
                ViaDiagnostics.failure(channel, "fixture", new IllegalStateException("fixture"));
            }
            check(integer(trace, "playDumps") == 3, "repeated failures must dump recent metadata at most three times");
        } finally {
            ViaClient.setDebug(true);
            buffer.release();
            channel.finish();
        }
    }

    private static void assertUnchanged(EmbeddedChannel channel, ByteBuf buffer, boolean handshake, String label) {
        int reader = buffer.readerIndex();
        int writer = buffer.writerIndex();
        int references = buffer.refCnt();
        ViaDiagnostics.frame(channel, "test", buffer, handshake);
        check(buffer.readerIndex() == reader, label + ": readerIndex changed");
        check(buffer.writerIndex() == writer, label + ": writerIndex changed");
        check(buffer.refCnt() == references, label + ": refCnt changed");
    }

    @SuppressWarnings("unchecked")
    private static Object trace(EmbeddedChannel channel) throws Exception {
        // Netty 4.0 valueOf creates a unique key rather than returning an interned key.
        Field key = ViaDiagnostics.class.getDeclaredField("KEY");
        key.setAccessible(true);
        return channel.attr((AttributeKey<Object>) key.get(null)).get();
    }

    private static int integer(Object trace, String name) throws Exception {
        Field field = trace.getClass().getDeclaredField(name);
        field.setAccessible(true);
        return field.getInt(trace);
    }

    private static void writeVarInt(ByteBuf buffer, int value) {
        while ((value & ~0x7F) != 0) {
            buffer.writeByte((value & 0x7F) | 0x80);
            value >>>= 7;
        }
        buffer.writeByte(value);
    }

    private static void check(boolean condition, String message) {
        assertions++;
        if (!condition) throw new AssertionError(message);
    }

}
