package xyz.daikirai.mixin.via.client;

import net.minecraftforge.client.GuiIngameForge;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.daikirai.via.modern.ViaModernTotemEffect;

@Mixin(value = GuiIngameForge.class, remap = false)
public abstract class MixinGuiIngameTotemVia {
   @Inject(method = {"renderGameOverlay(F)V", "func_175180_a(F)V"}, at = @At("RETURN"), remap = false, require = 1)
   private void neoraven$modernTotemOverlay(float partialTicks, CallbackInfo callback) {
      ViaModernTotemEffect.render(partialTicks);
   }
}
