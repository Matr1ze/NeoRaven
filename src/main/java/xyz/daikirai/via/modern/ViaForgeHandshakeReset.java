package xyz.daikirai.via.modern;

import io.netty.channel.ChannelHandlerContext;
import io.netty.util.AttributeKey;
import net.minecraftforge.fml.common.network.handshake.FMLHandshakeMessage;
import net.minecraftforge.fml.common.registry.PersistentRegistryManager;

/** Handles Forge backend-transfer resets before the 1.8.9 client state casts the packet. */
public final class ViaForgeHandshakeReset {
    private ViaForgeHandshakeReset() { }

    @SuppressWarnings({"rawtypes", "unchecked"})
    public static boolean resetClientHandshake(ChannelHandlerContext context, FMLHandshakeMessage message,
                                               Class<?> stateType, AttributeKey<?> stateKey) {
        if (!(message instanceof FMLHandshakeMessage.HandshakeReset) || stateType == null || stateKey == null
                || !"FMLHandshakeClientState".equals(stateType.getSimpleName())) {
            return false;
        }

        PersistentRegistryManager.revertToFrozen();
        context.channel().attr((AttributeKey) stateKey).set(Enum.valueOf((Class) stateType, "HELLO"));
        return true;
    }
}
