package xyz.daikirai.via.modern;

import com.viaversion.viaversion.api.protocol.version.ProtocolVersion;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelInboundHandlerAdapter;
import net.minecraft.network.ServerStatusResponse;
import net.minecraft.network.ServerStatusResponse.MinecraftProtocolVersionIdentifier;
import net.minecraft.network.status.server.S00PacketServerInfo;

final class ViaStatusFix extends ChannelInboundHandlerAdapter {
   static final String NAME = "boop_via_status";
   private final ProtocolVersion target;

   ViaStatusFix(ProtocolVersion target) {
      this.target = target;
   }

   public void channelRead(ChannelHandlerContext ctx, Object msg) throws Exception {
      if (msg instanceof S00PacketServerInfo) {
         ServerStatusResponse response = ((S00PacketServerInfo)msg).func_149294_c();
         if (response != null && response.func_151322_c() != null) {
            MinecraftProtocolVersionIdentifier info = response.func_151322_c();
            if (speaks(this.target, info.func_151304_b())) {
               response.func_151321_a(new MinecraftProtocolVersionIdentifier(info.func_151303_a(), ViaVersions.nativeVersion().getVersion()));
            }
         }
      }

      super.channelRead(ctx, msg);
   }

   static boolean speaks(ProtocolVersion target, int protocol) {
      if (protocol != target.getOriginalVersion() && protocol != target.getVersion()) {
         ProtocolVersion reported = ProtocolVersion.getProtocol(protocol);
         return reported != null && reported.isKnown() && reported.equals(target);
      } else {
         return true;
      }
   }
}
