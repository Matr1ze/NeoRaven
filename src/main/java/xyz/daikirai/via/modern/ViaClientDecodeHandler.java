package xyz.daikirai.via.modern;

import com.viaversion.viabackwards.protocol.v1_20_2to1_20.storage.ConfigurationPacketStorage;
import com.viaversion.viaversion.api.connection.ProtocolInfo;
import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.protocol.packet.State;
import com.viaversion.viaversion.exception.CancelCodecException;
import com.viaversion.viaversion.exception.CancelDecoderException;
import com.viaversion.viaversion.platform.ViaDecodeHandler;
import io.netty.buffer.ByteBuf;
import io.netty.channel.Channel;
import io.netty.channel.ChannelHandlerContext;

import java.util.List;

/**
 * ViaVersion's decoder, plus what a 1.8 client needs in a 1.20.2+ configuration phase.
 * <p>
 * After login such a server configures the player before Join Game; ViaBackwards stands in for
 * the client there. Via keeps one state per side and runs the client's packets through every
 * protocol with the client side's state; once the login is acknowledged that state becomes
 * "configuration". That suits a 1.20.0/1.20.1 client, whose packets reach ViaBackwards directly,
 * but a 1.8 client's play packets (keep-alive and transaction answers) first pass the 1.8 → 1.20
 * protocols, which know no configuration packets and drop them; a server that waits for a
 * keep-alive answer in configuration (anti-bot limbos do) never sends Join Game. So while
 * ViaBackwards configures, the client side stays in play, as the 1.8 client actually is:
 * ViaBackwards turns its keep-alive and the like into configuration packets itself, and Via
 * carries on from there as configuration (it takes the state from each packet's type). And as
 * soon as the login is through, the settings and brand a modern client sends then go out once.
 */
final class ViaClientDecodeHandler extends ViaDecodeHandler {
    private final ViaSession session;

    ViaClientDecodeHandler(UserConnection connection, ViaSession session) {
        super(connection);
        this.session = session;
    }

    @Override
    protected void decode(ChannelHandlerContext ctx, ByteBuf bytebuf, List<Object> out) throws Exception {
        ViaDiagnostics.frame(ctx.channel(), "IN before Via", bytebuf, false);
        if (session.configurationSince > 0 && session.configurationTrace.length() < 600) {
            // What the server sends while it configures (its own packet ids), for the log below.
            session.configurationTrace.append(String.format("%02x ", peekVarInt(bytebuf)));
        }
        int first = out.size();
        UserConnection previousPathDecode = ViaModernPathMapping.beginDecode(connection);
        ViaModernBlockProtocol.Decode previousBlockDecode = ViaModernBlockProtocol.beginDecode(connection);
        ViaWindChargeExplosionProtocol.Source previousWindDecode = ViaWindChargeExplosionProtocol.currentDecode();
        try {
            ViaModernVelocityProtocol.Motion modernMotion = ViaModernVelocityProtocol.capture(connection, bytebuf);
            ViaWindChargeExplosionProtocol.Source windExplosion = ViaWindChargeExplosionProtocol.capture(connection, bytebuf);
            ViaWindChargeExplosionProtocol.beginDecode(windExplosion);
            ByteBuf forge = ViaForgePayloadBridge.incoming(connection, bytebuf, ctx.alloc());
            if (forge == null) {
                super.decode(ctx, bytebuf, out);
            } else {
                try {
                    if (!connection.checkIncomingPacket(bytebuf.readableBytes())) {
                        throw CancelDecoderException.generate(null);
                    }
                } catch (Exception | Error failure) {
                    forge.release();
                    throw failure;
                }
                out.add(forge);
            }
            for (int i = first; i < out.size(); i++) {
                if (out.get(i) instanceof ByteBuf) {
                    ViaMovementPacketGuard.incoming(connection, (ByteBuf) out.get(i));
                    ViaDiagnostics.frame(ctx.channel(), "IN after Via", (ByteBuf) out.get(i), false);
                    Object preserved = ViaModernVelocityProtocol.preserve(modernMotion, (ByteBuf) out.get(i));
                    if (preserved instanceof ByteBuf)
                        preserved = ViaWindChargeExplosionProtocol.preserve(windExplosion, (ByteBuf) preserved);
                    out.set(i, preserved);
                }
            }
        } catch (Exception e) {
            ViaDiagnostics.failure(ctx.channel(), "decode", e);
            // Configuration packets are normally consumed with a cancellation exception.
            // The scheduled login acknowledgement can have reset the client state since
            // the login packet, so these packets must also restore the native PLAY state.
            if (e instanceof CancelCodecException) configuring(connection, session, ctx.channel());
            throw e;
        } finally {
            ViaWindChargeExplosionProtocol.endDecode(previousWindDecode);
            ViaModernBlockProtocol.endDecode(previousBlockDecode);
            ViaModernPathMapping.endDecode(previousPathDecode);
            // Also after packets ViaVersion keeps to itself (the one that finishes configuration is
            // such a packet): it leaves decode with an exception for those.
            report();
            ViaDiagnostics.state(ctx.channel());
        }
        configuring(connection, session, ctx.channel());
    }

    /** Logs how configuration went: when it finished, or what the server sent if it is still at it after 10 s. */
    private void report() {
        if (session.configurationSince == 0) return;
        ConfigurationPacketStorage storage = connection.get(ConfigurationPacketStorage.class);
        long elapsed = System.currentTimeMillis() - session.configurationSince;
        if (storage == null || storage.isFinished()) {
            ViaClient.LOGGER.info("Configuration finished after {} ms", elapsed);
            session.configurationSince = 0;
            session.configurationReported = false;
            session.configurationTrace.setLength(0);
            // A dialog the server showed while configuring ends with it.
            ViaDialogs.dismiss(session);
        } else if (elapsed > 10_000 && !session.configurationReported) {
            session.configurationReported = true;
            ViaClient.LOGGER.warn("The {} server is still configuring after {} s; its packets so far (configuration ids): {}",
                    session.target.getName(), elapsed / 1000, session.configurationTrace.toString().trim());
        }
    }

    private static int peekVarInt(ByteBuf buf) {
        int value = 0, index = buf.readerIndex();
        for (int shift = 0; shift < 35 && index < buf.writerIndex(); shift += 7) {
            int b = buf.getByte(index++);
            value |= (b & 0x7F) << shift;
            if ((b & 0x80) == 0) break;
        }
        return value;
    }

    /** Called after the server's packets are translated and before the client's are. */
    static void configuring(UserConnection connection, ViaSession session, Channel channel) throws Exception {
        ConfigurationPacketStorage storage = connection.get(ConfigurationPacketStorage.class);
        if (storage == null || storage.isFinished()) return;
        if (session.configurationSince == 0) {
            session.configurationSince = System.currentTimeMillis();
            // Keep a marker even when start and finish arrive between client ticks.
            if (session.configurationHelloSent) session.reconfigurationPending.set(true);
        }
        if (!session.configurationHelloSent) {
            session.configurationHelloSent = true;
            // Scheduled after ViaBackwards' login acknowledgement, which it scheduled while decoding the login.
            ViaClient.sendConfigurationHello(channel);
        }
        ProtocolInfo info = connection.getProtocolInfo();
        if (info.getClientState() != State.PLAY) info.setClientState(State.PLAY);
    }
}
