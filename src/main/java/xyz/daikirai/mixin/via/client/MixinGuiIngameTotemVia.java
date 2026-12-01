package xyz.daikirai.mixin.via.client;

import xyz.daikirai.via.modern.ViaModernTotemEffect;
import net.minecraftforge.client.GuiIngameForge;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Forge owns the actual HUD pass on this client. */
@Mixin(value = GuiIngameForge.class, remap = false)
public abstract class MixinGuiIngameTotemVia {
    // Forge overrides a vanilla method: MCP in development, SRG after FML remapping.
    // Keep both exact descriptors because this Forge-targeted mixin has remapping disabled.
    @Inject(method = {"renderGameOverlay(F)V", "func_175180_a(F)V"},
            at = @At("RETURN"), remap = false, require = 1)
    private void neoraven$modernTotemOverlay(float partialTicks, CallbackInfo callback) {
        ViaModernTotemEffect.render(partialTicks);
    }
}
