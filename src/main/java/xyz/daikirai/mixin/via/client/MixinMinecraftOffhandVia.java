package xyz.daikirai.mixin.via.client;

import xyz.daikirai.via.modern.ViaOffhandBridge;
import xyz.daikirai.via.modern.ViaOffhandKeyBinding;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
public abstract class MixinMinecraftOffhandVia {
    @Inject(method="runTick", at=@At("HEAD"), require=1, expect=1, allow=1)
    private void boop$offhandClientTick(CallbackInfo callback) {
        ViaOffhandBridge.tick();
        xyz.daikirai.via.modern.ViaPearlCooldown.tick();
        xyz.daikirai.via.modern.ViaElytraState.tick();
        ViaOffhandKeyBinding.tick();
    }
    @Inject(method="rightClickMouse", at=@At("HEAD"), cancellable=true, require=1, expect=1, allow=1)
    private void boop$tryModernOffhand(CallbackInfo callback) {
        if (ViaOffhandBridge.rightClick((Minecraft)(Object)this)) callback.cancel();
    }
}
