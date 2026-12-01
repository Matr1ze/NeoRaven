package xyz.daikirai.mixin.via.client;

import xyz.daikirai.via.modern.ViaSpyglass;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraftforge.client.GuiIngameForge;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Forge replaces GuiIngame.renderGameOverlay, so hook its actual helmet layer. */
@Mixin(value = GuiIngameForge.class, remap = false)
public abstract class MixinGuiIngameSpyglassVia {
    @Inject(method = "renderHelmet", at = @At("TAIL"), require = 1, expect = 1, allow = 1)
    private void boop$spyglassOverlay(ScaledResolution resolution, float partialTicks, CallbackInfo callback) {
        ViaSpyglass.render(resolution);
    }
}
