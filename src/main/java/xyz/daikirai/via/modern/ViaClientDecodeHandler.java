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

final class ViaClientDecodeHandler extends ViaDecodeHandler {
   private final ViaSession session;

   ViaClientDecodeHandler(UserConnection connection, ViaSession session) {
      super(connection);
      this.session = session;
   }

   @Override
   protected void decode(ChannelHandlerContext ctx, ByteBuf bytebuf, List<Object> out) throws Exception {
      ViaDiagnostics.frame(ctx.channel(), "IN before Via", bytebuf, false);
      if (this.session.configurationSince > 0L && this.session.configurationTrace.length() < 600) {
         this.session.configurationTrace.append(String.format("%02x ", peekVarInt(bytebuf)));
      }

      int first = out.size();
      UserConnection previousPathDecode = ViaModernPathMapping.beginDecode(this.connection);
      ViaModernBlockProtocol.Decode previousBlockDecode = ViaModernBlockProtocol.beginDecode(this.connection);
      ViaWindChargeExplosionProtocol.Source previousWindDecode = ViaWindChargeExplosionProtocol.currentDecode();

      try {
         ViaModernVelocityProtocol.Motion modernMotion = ViaModernVelocityProtocol.capture(this.connection, bytebuf);
         ViaWindChargeExplosionProtocol.Source windExplosion = ViaWindChargeExplosionProtocol.capture(this.connection, bytebuf);
         ViaWindChargeExplosionProtocol.beginDecode(windExplosion);
         ByteBuf forge = ViaForgePayloadBridge.incoming(this.connection, bytebuf, ctx.alloc());
         if (forge == null) {
            super.decode(ctx, bytebuf, out);
         } else {
            try {
               if (!this.connection.checkIncomingPacket(bytebuf.readableBytes())) {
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
               ViaMovementPacketGuard.incoming(this.connection, (ByteBuf)out.get(i));
               ViaDiagnostics.frame(ctx.channel(), "IN after Via", (ByteBuf)out.get(i), false);
               Object preserved = ViaModernVelocityProtocol.preserve(modernMotion, (ByteBuf)out.get(i));
               if (preserved instanceof ByteBuf) {
                  preserved = ViaWindChargeExplosionProtocol.preserve(windExplosion, (ByteBuf)preserved);
               }

               out.set(i, preserved);
            }
         }
      } catch (Exception e) {
         ViaDiagnostics.failure(ctx.channel(), "decode", e);
         if (e instanceof CancelCodecException) {
            configuring(this.connection, this.session, ctx.channel());
         }

         throw e;
      } finally {
         ViaWindChargeExplosionProtocol.endDecode(previousWindDecode);
         ViaModernBlockProtocol.endDecode(previousBlockDecode);
         ViaModernPathMapping.endDecode(previousPathDecode);
         this.report();
         ViaDiagnostics.state(ctx.channel());
      }

      configuring(this.connection, this.session, ctx.channel());
   }

   private void report() {
      if (this.session.configurationSince != 0L) {
         ConfigurationPacketStorage storage = this.connection.get(ConfigurationPacketStorage.class);
         long elapsed = System.currentTimeMillis() - this.session.configurationSince;
         if (storage == null || storage.isFinished()) {
            ViaClient.LOGGER.info("Configuration finished after {} ms", new Object[]{elapsed});
            this.session.configurationSince = 0L;
            ViaDialogs.dismiss(this.session);
         } else if (elapsed > 10000L && !this.session.configurationReported) {
            this.session.configurationReported = true;
            ViaClient.LOGGER
               .warn(
                  "The {} server is still configuring after {} s; its packets so far (configuration ids): {}",
                  new Object[]{this.session.target.getName(), elapsed / 1000L, this.session.configurationTrace.toString().trim()}
               );
         }
      }
   }

   private static int peekVarInt(ByteBuf buf) {
      int value = 0;
      int index = buf.readerIndex();

      for (int shift = 0; shift < 35 && index < buf.writerIndex(); shift += 7) {
         int b = buf.getByte(index++);
         value |= (b & 127) << shift;
         if ((b & 128) == 0) {
            break;
         }
      }

      return value;
   }

   static void configuring(UserConnection connection, ViaSession session, Channel channel) throws Exception {
      ConfigurationPacketStorage storage = connection.get(ConfigurationPacketStorage.class);
      if (storage != null && !storage.isFinished()) {
         if (session.configurationSince == 0L && !session.configurationReported) {
            session.configurationSince = System.currentTimeMillis();
         }

         if (!session.configurationHelloSent) {
            session.configurationHelloSent = true;
            ViaClient.sendConfigurationHello(channel);
         }

         ProtocolInfo info = connection.getProtocolInfo();
         if (info.getClientState() != State.PLAY) {
            info.setClientState(State.PLAY);
         }
      }
   }
}
