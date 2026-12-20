package xyz.daikirai.via.modern;

import com.viaversion.viaversion.api.connection.ProtocolInfo;
import com.viaversion.viaversion.api.protocol.Protocol;
import com.viaversion.viaversion.api.protocol.packet.PacketType;
import com.viaversion.viaversion.api.protocol.packet.State;
import com.viaversion.viaversion.exception.CancelCodecException;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.Channel;
import io.netty.channel.ChannelDuplexHandler;
import io.netty.channel.ChannelHandler;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelPromise;
import io.netty.util.AttributeKey;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.network.Packet;
import net.minecraft.network.PacketBuffer;
import net.minecraft.network.handshake.client.C00Handshake;
import net.minecraft.network.login.server.S00PacketDisconnect;
import net.minecraft.network.play.server.S01PacketJoinGame;
import net.minecraft.network.play.server.S34PacketMaps;
import net.minecraft.network.play.server.S40PacketDisconnect;
import xyz.daikirai.mixin.via.network.S34PacketMapsAccessor;

public final class ViaDiagnostics {
   private static final String NAME = "boop-via-diagnostics";
   private static final String WIRE_NAME = "boop-via-diagnostics-wire";
   private static final AttributeKey<ViaDiagnostics.Trace> KEY = AttributeKey.valueOf("boop-via-diagnostics");
   private static final int FRAME_LIMIT = 128;
   private static final int PLAY_RECENT_LIMIT = 64;
   private static final int ITEM_FRAME_SAMPLE_LIMIT = 128;
   private static final Set<Integer> LOGGED_ITEM_FRAMES = Collections.newSetFromMap(new ConcurrentHashMap<>());
   private static final AtomicInteger ITEM_FRAME_SAMPLES = new AtomicInteger();

   private ViaDiagnostics() {
   }

   public static boolean itemFrameDiagnosticsEnabled() {
      return ViaClient.debugging() && ITEM_FRAME_SAMPLES.get() < 128;
   }

   public static void itemFrame(int entityId, int x, int y, int z, int itemId, int damage, int count) {
      if (ViaClient.debugging() && ITEM_FRAME_SAMPLES.get() < 128 && LOGGED_ITEM_FRAMES.add(entityId)) {
         int sample = ITEM_FRAME_SAMPLES.incrementAndGet();
         ViaClient.debug("hub-map item-frame sample={} entity={} pos={},{},{} item={} damage={} count={}", sample, entityId, x, y, z, itemId, damage, count);
      }
   }

   static void installWire(Channel channel) {
      if (ViaClient.debugging() && channel.attr(KEY).get() != null && channel.pipeline().get("via-encoder") != null) {
         ChannelHandler existing = channel.pipeline().get("boop-via-diagnostics-wire");
         if (existing != null) {
            List<String> names = channel.pipeline().names();
            if (names.indexOf("boop-via-diagnostics-wire") != names.indexOf("via-encoder") - 1) {
               channel.pipeline().remove(existing);
               channel.pipeline().addBefore("via-encoder", "boop-via-diagnostics-wire", existing);
            }
         } else {
            channel.pipeline().addBefore("via-encoder", "boop-via-diagnostics-wire", new ChannelDuplexHandler() {
               public boolean isSharable() {
                  return true;
               }

               public void write(ChannelHandlerContext ctx, Object msg, ChannelPromise promise) throws Exception {
                  try {
                     ViaDiagnostics.Trace trace = (ViaDiagnostics.Trace)ctx.channel().attr(ViaDiagnostics.KEY).get();
                     if (ViaClient.debugging() && trace != null) {
                        if (msg instanceof ByteBuf) {
                           ViaDiagnostics.frame(ctx.channel(), "OUT wire", (ByteBuf)msg, false);
                        }

                        promise.addListener(future -> {
                           if (!future.isSuccess()) {
                              ViaDiagnostics.failure(ctx.channel(), "wire write", future.cause());
                           }
                        });
                     }
                  } catch (RuntimeException var5) {
                  }

                  super.write(ctx, msg, promise);
               }
            });
         }
      }
   }

   static void install(Channel channel) {
      if (ViaClient.debugging() && channel.pipeline().get("boop-via-diagnostics") == null && channel.pipeline().get("packet_handler") != null) {
         final ViaDiagnostics.Trace trace = new ViaDiagnostics.Trace(channel);
         channel.attr(KEY).set(trace);
         channel.pipeline()
            .addBefore(
               "packet_handler",
               "boop-via-diagnostics",
               new ChannelDuplexHandler() {
                  public void channelActive(ChannelHandlerContext ctx) throws Exception {
                     ViaDiagnostics.log(
                        ctx.channel(),
                        "TCP active remote=" + ctx.channel().remoteAddress() + " local=" + ctx.channel().localAddress() + " pipeline=" + ctx.pipeline().names()
                     );
                     ctx.executor()
                        .schedule(
                           () -> {
                              if (ctx.channel().isActive() && !trace.joined) {
                                 ViaDiagnostics.log(
                                    ctx.channel(),
                                    "still open after " + trace.elapsed() + " ms; last phase=" + trace.phase + " pipeline=" + ctx.pipeline().names()
                                 );
                              }
                           },
                           15L,
                           TimeUnit.SECONDS
                        );
                     super.channelActive(ctx);
                  }

                  public void channelRead(ChannelHandlerContext ctx, Object msg) throws Exception {
                     ViaDiagnostics.packet(ctx.channel(), "IN", msg);
                     super.channelRead(ctx, msg);
                  }

                  public void write(ChannelHandlerContext ctx, Object msg, ChannelPromise promise) throws Exception {
                     ViaDiagnostics.packet(ctx.channel(), "OUT", msg);
                     super.write(ctx, msg, promise);
                  }

                  public void exceptionCaught(ChannelHandlerContext ctx, Throwable cause) throws Exception {
                     ViaDiagnostics.failure(ctx.channel(), "pipeline", cause);
                     super.exceptionCaught(ctx, cause);
                  }

                  public void channelInactive(ChannelHandlerContext ctx) throws Exception {
                     ViaDiagnostics.dumpPlay(ctx.channel(), "connection closed");
                     ViaDiagnostics.log(ctx.channel(), "TCP closed after " + trace.elapsed() + " ms; joined=" + trace.joined + " last phase=" + trace.phase);
                     super.channelInactive(ctx);
                  }
               }
            );
      }
   }

   static void frame(Channel channel, String direction, ByteBuf bytes, boolean handshake) {
      ViaDiagnostics.Trace trace = (ViaDiagnostics.Trace)channel.attr(KEY).get();
      if (ViaClient.debugging() && trace != null) {
         try {
            state(channel);
            if (trace.joined) {
               ByteBuf copy = bytes.duplicate();
               int id = readVarInt(copy);
               recent(trace, trace.elapsed() + "ms " + direction + " id=0x" + Integer.toHexString(id) + " bytes=" + bytes.readableBytes());
               return;
            }

            String phase = trace.phase;
            if (trace.frames >= 128) {
               return;
            }

            trace.frames++;
            ByteBuf copy = bytes.duplicate();
            int id = readVarInt(copy);
            log(channel, direction + " id=0x" + Integer.toHexString(id) + " bytes=" + bytes.readableBytes() + " " + phase);
            if ("IN before Via".equals(direction)) {
               payloadChannel(channel, copy, id);
            }

            if (handshake && id == 0) {
               handshake(channel, direction, copy);
            }

            if (trace.frames == 128) {
               log(channel, "frame trace capped at 128");
            }
         } catch (RuntimeException var8) {
         }
      }
   }

   private static void payloadChannel(Channel channel, ByteBuf body, int id) {
      ViaSession session = ViaSession.of(channel);
      if (session != null) {
         ProtocolInfo info = session.user.getProtocolInfo();
         State state = info.getServerState();
         if (state == State.CONFIGURATION || state == State.PLAY) {
            List<Protocol> pipes = info.getPipeline().pipes();

            for (int i = pipes.size() - 1; i >= 0; i--) {
               Protocol<?, ?, ?, ?> protocol = pipes.get(i);
               if (!protocol.isBaseProtocol()) {
                  PacketType type = protocol.getPacketTypesProvider().unmappedClientboundType(state, id);
                  if (type != null && "CUSTOM_PAYLOAD".equals(type.getName())) {
                     int length = readVarInt(body);
                     if (length < 1 || length > 256 || body.readableBytes() < length) {
                        return;
                     }

                     byte[] name = new byte[length];
                     body.readBytes(name);
                     log(channel, "IN plugin channel=" + clean(new String(name, StandardCharsets.UTF_8)));
                  }

                  return;
               }
            }
         }
      }
   }

   static void failure(Channel channel, String where, Throwable cause) {
      try {
         if (!ViaClient.debugging() || channel.attr(KEY).get() == null) {
            return;
         }

         if (cause instanceof CancelCodecException) {
            ViaDiagnostics.Trace trace = (ViaDiagnostics.Trace)channel.attr(KEY).get();
            if (!trace.joined && trace.consumed < 128) {
               trace.consumed++;
               log(channel, where + " consumed by Via (" + cause.getClass().getName() + ")");
            }
         } else {
            dumpPlay(channel, where + " failed");
            ViaClient.LOGGER
               .warn("[debug] [conn {}] {} failed; {}", new Object[]{((ViaDiagnostics.Trace)channel.attr(KEY).get()).id, where, phase(channel), cause});
         }
      } catch (RuntimeException var4) {
      }
   }

   static void log(Channel channel, String message) {
      ViaDiagnostics.Trace trace = (ViaDiagnostics.Trace)channel.attr(KEY).get();
      if (trace != null) {
         ViaClient.debug("[conn {} +{}ms] {}", trace.id, trace.elapsed(), clean(message));
      }
   }

   static void state(Channel channel) {
      try {
         ViaDiagnostics.Trace trace = (ViaDiagnostics.Trace)channel.attr(KEY).get();
         if (!ViaClient.debugging() || trace == null) {
            return;
         }

         String phase = phase(channel);
         if (!phase.equals(trace.phase)) {
            trace.phase = phase;
            log(channel, "phase=" + phase);
         }
      } catch (RuntimeException var3) {
      }
   }

   private static String phase(Channel channel) {
      ViaSession session = ViaSession.of(channel);
      if (session == null) {
         return "native 1.8";
      }

      ProtocolInfo info = session.user.getProtocolInfo();
      return "client="
         + info.getClientState()
         + " server="
         + info.getServerState()
         + " protocols="
         + info.getProtocolVersion()
         + "->"
         + info.getServerProtocolVersion();
   }

   private static void packet(Channel channel, String direction, Object msg) {
      ViaDiagnostics.Trace trace = (ViaDiagnostics.Trace)channel.attr(KEY).get();
      if (ViaClient.debugging() && trace != null) {
         try {
            boolean disconnect = msg instanceof S00PacketDisconnect || msg instanceof S40PacketDisconnect;
            if (msg instanceof S34PacketMaps && trace.mapPackets < 128) {
               S34PacketMaps maps = (S34PacketMaps)msg;
               trace.mapPackets++;
               S34PacketMapsAccessor mapData = (S34PacketMapsAccessor)maps;
               byte[] pixels = mapData.boop$getMapDataBytes();
               log(
                  channel,
                  direction
                     + " Hub-map pixels id="
                     + maps.func_149188_c()
                     + " patch="
                     + mapData.boop$getMapMinX()
                     + ","
                     + mapData.boop$getMapMinY()
                     + "+"
                     + mapData.boop$getMapMaxX()
                     + "x"
                     + mapData.boop$getMapMaxY()
                     + " bytes="
                     + (pixels == null ? 0 : pixels.length)
               );
            }

            if (trace.joined) {
               recent(trace, trace.elapsed() + "ms " + direction + " decoded=" + msg.getClass().getSimpleName());
            }

            if (!trace.joined && trace.packets < 128) {
               trace.packets++;
               log(channel, direction + " decoded=" + msg.getClass().getSimpleName());
            }

            if (msg instanceof C00Handshake || disconnect) {
               PacketBuffer buffer = new PacketBuffer(Unpooled.buffer());

               try {
                  ((Packet)msg).func_148840_b(buffer);
                  if (disconnect) {
                     dumpPlay(channel, "server disconnect");
                     log(channel, "server disconnect=" + clean(buffer.func_179258_d().func_150260_c()));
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
               log(channel, "JOIN_GAME received; " + trace.phase + "; login trace stopped; last 64 play metadata entries buffered for disconnect/errors");
            }
         } catch (Exception var12) {
         }
      }
   }

   private static void recent(ViaDiagnostics.Trace trace, String entry) {
      if (trace.playRecent.size() == 64) {
         trace.playRecent.removeFirst();
      }

      trace.playRecent.addLast(entry);
   }

   private static void dumpPlay(Channel channel, String reason) {
      ViaDiagnostics.Trace trace = (ViaDiagnostics.Trace)channel.attr(KEY).get();
      if (ViaClient.debugging() && trace != null && trace.joined && !trace.playRecent.isEmpty() && trace.playDumps < 3) {
         trace.playDumps++;
         log(channel, "recent PLAY metadata (" + reason + "); " + phase(channel));

         for (String entry : trace.playRecent) {
            log(channel, "recent " + entry);
         }
      }
   }

   private static void handshake(Channel channel, String direction, ByteBuf body) {
      int protocol = readVarInt(body);
      int length = readVarInt(body);
      if (length >= 0 && length <= 1024 && body.readableBytes() >= length + 3) {
         byte[] hostBytes = new byte[length];
         body.readBytes(hostBytes);
         String host = new String(hostBytes, StandardCharsets.UTF_8);
         int suffix = host.indexOf(0);
         if (suffix >= 0) {
            host = host.substring(0, suffix);
         }

         int port = body.readUnsignedShort();
         int nextState = readVarInt(body);
         if (ViaSession.of(channel) == null) {
            ((ViaDiagnostics.Trace)channel.attr(KEY).get()).phase = "native " + protocol + " next=" + nextState;
         }

         log(
            channel,
            direction
               + " protocol="
               + protocol
               + " host="
               + clean(host)
               + " port="
               + port
               + " next="
               + (nextState == 1 ? "STATUS" : (nextState == 2 ? "LOGIN" : nextState))
         );
      }
   }

   private static int readVarInt(ByteBuf bytes) {
      int result = 0;

      for (int shift = 0; shift < 35; shift += 7) {
         int value = bytes.readUnsignedByte();
         result |= (value & 127) << shift;
         if ((value & 128) == 0) {
            return result;
         }
      }

      throw new IllegalArgumentException("VarInt too long");
   }

   private static String clean(String text) {
      String clean = text.replace('\r', ' ').replace('\n', ' ').replace('\u0000', ' ');
      return clean.length() > 2048 ? clean.substring(0, 2048) + "..." : clean;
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
      final ArrayDeque<String> playRecent = new ArrayDeque<>();
      int playDumps;

      Trace(Channel channel) {
         this.id = Integer.toHexString(channel.hashCode());
      }

      long elapsed() {
         return TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - this.started);
      }
   }
}
