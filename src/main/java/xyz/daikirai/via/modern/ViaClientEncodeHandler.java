package xyz.daikirai.via.modern;

import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.protocol.packet.State;
import com.viaversion.viaversion.exception.CancelEncoderException;
import com.viaversion.viaversion.platform.ViaEncodeHandler;
import io.netty.buffer.ByteBuf;
import io.netty.channel.ChannelHandlerContext;

import java.util.List;

/**
 * ViaVersion's encoder; while a 1.20.2+ server configures, the client side is put back into play
 * before each client packet is translated (see {@link ViaClientDecodeHandler}). Only the 1.8
 * client's own packets pass here: what ViaVersion sends by itself starts after this handler.
 */
final class ViaClientEncodeHandler extends ViaEncodeHandler {
    private final ViaSession session;

    ViaClientEncodeHandler(UserConnection connection, ViaSession session) {
        super(connection);
        this.session = session;
    }

    @Override
    protected void encode(ChannelHandlerContext ctx, ByteBuf bytebuf, List<Object> out) throws Exception {
        ViaClientDecodeHandler.configuring(connection, session, ctx.channel());
        boolean handshake = connection.getProtocolInfo().getClientState() == State.HANDSHAKE;
        ViaDiagnostics.frame(ctx.channel(), "OUT before Via", bytebuf, handshake);
        int first = out.size();
        ByteBuf modernHandshake = null;
        boolean nativeMovement = ViaClientTickClock.isNativeMovement(connection, bytebuf);
        try {
            modernHandshake = ViaForgePayloadBridge.handshake(session, bytebuf, ctx.alloc());
            ByteBuf source = modernHandshake == null ? bytebuf : modernHandshake;
            if (modernHandshake != null) {
                ViaClient.LOGGER.info("Omitted the legacy Forge handshake marker for the {} translated connection",
                        session.target.getName());
            }
            ByteBuf forge = ViaForgePayloadBridge.outgoing(connection, source, ctx.alloc());
            if (forge == null) {
                super.encode(ctx, source, out);
            } else {
                try {
                    if (!connection.checkOutgoingPacket()) {
                        throw CancelEncoderException.generate(null);
                    }
                } catch (Exception | Error failure) {
                    forge.release();
                    throw failure;
                }
                out.add(forge);
            }
            for (int i = first; i < out.size(); i++) {
                if (out.get(i) instanceof ByteBuf) {
                    ByteBuf original = (ByteBuf) out.get(i);
                    ByteBuf guarded = ViaMovementPacketGuard.outgoing(connection, original, ctx.alloc());
                    if (guarded == null) {
                        out.remove(i--);
                        original.release();
                        continue;
                    }
                    if (guarded != original) {
                        out.set(i, guarded);
                        original.release();
                    }
                    ViaDiagnostics.frame(ctx.channel(), "OUT after Via", guarded, handshake);
                }
            }
            if (nativeMovement && out.size() == first) throw CancelEncoderException.generate(null);
        } catch (Exception e) {
            ViaDiagnostics.failure(ctx.channel(), "encode", e);
            throw e;
        } finally {
            if (nativeMovement) ViaClientTickClock.movementTranslated(connection);
            if (modernHandshake != null) modernHandshake.release();
            ViaDiagnostics.state(ctx.channel());
        }
    }
}
