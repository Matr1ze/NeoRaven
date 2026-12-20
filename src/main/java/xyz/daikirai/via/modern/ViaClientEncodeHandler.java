package xyz.daikirai.via.modern;

import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.protocol.packet.State;
import com.viaversion.viaversion.exception.CancelEncoderException;
import com.viaversion.viaversion.platform.ViaEncodeHandler;
import io.netty.buffer.ByteBuf;
import io.netty.channel.ChannelHandlerContext;
import java.util.List;

final class ViaClientEncodeHandler extends ViaEncodeHandler {
   private final ViaSession session;

   ViaClientEncodeHandler(UserConnection connection, ViaSession session) {
      super(connection);
      this.session = session;
   }

   @Override
   protected void encode(ChannelHandlerContext ctx, ByteBuf bytebuf, List<Object> out) throws Exception {
      ViaClientDecodeHandler.configuring(this.connection, this.session, ctx.channel());
      boolean handshake = this.connection.getProtocolInfo().getClientState() == State.HANDSHAKE;
      ViaDiagnostics.frame(ctx.channel(), "OUT before Via", bytebuf, handshake);
      int first = out.size();
      ByteBuf modernHandshake = null;
      boolean nativeMovement = ViaClientTickClock.isNativeMovement(this.connection, bytebuf);

      try {
         modernHandshake = ViaForgePayloadBridge.handshake(this.session, bytebuf, ctx.alloc());
         ByteBuf source = modernHandshake == null ? bytebuf : modernHandshake;
         if (modernHandshake != null) {
            ViaClient.LOGGER.info("Omitted the legacy Forge handshake marker for the {} translated connection", new Object[]{this.session.target.getName()});
         }

         ByteBuf forge = ViaForgePayloadBridge.outgoing(this.connection, source, ctx.alloc());
         if (forge == null) {
            super.encode(ctx, source, out);
         } else {
            try {
               if (!this.connection.checkOutgoingPacket()) {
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
               ByteBuf original = (ByteBuf)out.get(i);
               ByteBuf guarded = ViaMovementPacketGuard.outgoing(this.connection, original, ctx.alloc());
               if (guarded == null) {
                  out.remove(i--);
                  original.release();
               } else {
                  if (guarded != original) {
                     out.set(i, guarded);
                     original.release();
                  }

                  ViaDiagnostics.frame(ctx.channel(), "OUT after Via", guarded, handshake);
               }
            }
         }

         if (nativeMovement && out.size() == first) {
            throw CancelEncoderException.generate(null);
         }
      } catch (Exception e) {
         ViaDiagnostics.failure(ctx.channel(), "encode", e);
         throw e;
      } finally {
         if (nativeMovement) {
            ViaClientTickClock.movementTranslated(this.connection);
         }

         if (modernHandshake != null) {
            modernHandshake.release();
         }

         ViaDiagnostics.state(ctx.channel());
      }
   }
}
