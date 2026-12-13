package xyz.daikirai.mixin;

import net.minecraft.client.multiplayer.ServerAddress;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import xyz.daikirai.client.ServerSrv;

/** Shares the cached SRV lookup between pingers and connectors. */
@Mixin(ServerAddress.class)
public class MixinServerAddress {

    @Redirect(method = "fromString", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/multiplayer/ServerAddress;getServerAddress(Ljava/lang/String;)[Ljava/lang/String;"))
    private static String[] onyx$srv(String host, String address) {
        return ServerSrv.usesSrv(address) ? ServerSrv.resolve(host, 25565) : new String[]{host, "25565"};
    }
}
