package xyz.daikirai.via.modern;

import io.netty.channel.ChannelHandlerContext;
import io.netty.util.AttributeKey;
import net.minecraftforge.fml.common.network.handshake.FMLHandshakeMessage;
import net.minecraftforge.fml.common.network.handshake.FMLHandshakeMessage.HandshakeReset;
import net.minecraftforge.fml.common.registry.PersistentRegistryManager;

public final class ViaForgeHandshakeReset {
   private ViaForgeHandshakeReset() {
   }

   public static boolean resetClientHandshake(ChannelHandlerContext context, FMLHandshakeMessage message, Class<?> stateType, AttributeKey<?> stateKey) {
      if (message instanceof HandshakeReset && stateType != null && stateKey != null && "FMLHandshakeClientState".equals(stateType.getSimpleName())) {
         PersistentRegistryManager.revertToFrozen();
         context.channel().attr((AttributeKey)stateKey).set(Enum.valueOf((Class)stateType, "HELLO"));
         return true;
      } else {
         return false;
      }
   }
}
