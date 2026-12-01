package xyz.daikirai.mixin;

import io.netty.channel.ChannelHandlerContext;
import io.netty.util.AttributeKey;
import net.minecraftforge.fml.common.network.handshake.FMLHandshakeMessage;
import net.minecraftforge.fml.common.network.handshake.HandshakeMessageHandler;
import xyz.daikirai.via.modern.ViaForgeHandshakeReset;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Accepts a proxy's Forge handshake restart even if the old server's handshake was unfinished. */
@Mixin(value = HandshakeMessageHandler.class, remap = false)
public abstract class MixinFMLHandshakeReset {
    @Shadow @Final private static AttributeKey<?> STATE;
    @Shadow @Final private Class<?> stateType;

    @Inject(method = "channelRead0(Lio/netty/channel/ChannelHandlerContext;Lnet/minecraftforge/fml/common/network/handshake/FMLHandshakeMessage;)V",
            at = @At("HEAD"), cancellable = true, remap = false)
    @SuppressWarnings({"rawtypes", "unchecked"})
    private void onyx$resetClientHandshake(ChannelHandlerContext context, FMLHandshakeMessage message,
                                           CallbackInfo callback) {
        if (ViaForgeHandshakeReset.resetClientHandshake(context, message, stateType, STATE)) callback.cancel();
    }
}
