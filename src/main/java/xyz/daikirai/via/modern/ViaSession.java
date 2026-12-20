package xyz.daikirai.via.modern;

import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.protocol.version.ProtocolVersion;
import io.netty.channel.Channel;
import io.netty.util.AttributeKey;
import javax.crypto.Cipher;

public final class ViaSession {
   static final AttributeKey<ViaSession> KEY = AttributeKey.valueOf("boop_via_session");
   public final ProtocolVersion target;
   public final UserConnection user;
   volatile Cipher pendingDecryption;
   volatile boolean configurationHelloSent;
   volatile long configurationSince;
   boolean configurationReported;
   final StringBuilder configurationTrace = new StringBuilder();
   volatile ViaDialogView dialog;

   ViaSession(ProtocolVersion target, UserConnection user) {
      this.target = target;
      this.user = user;
   }

   public static ViaSession of(Channel channel) {
      return channel == null ? null : (ViaSession)channel.attr(KEY).get();
   }
}
