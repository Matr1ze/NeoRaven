package xyz.daikirai.mixin;

import net.minecraft.client.gui.GuiScreen;
import net.minecraftforge.client.ForgeHooksClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.daikirai.gui.onyx.render.GuiOpenAnimation;

/** OptiFine calls this hook through Reflector, bypassing direct calls in EntityRenderer. */
@Mixin(value = ForgeHooksClient.class, remap = false)
public abstract class MixinForgeHooksClient {
    @Inject(method = "drawScreen", at = @At("HEAD"), cancellable = true, require = 1)
    private static void onyx$animateScreen(GuiScreen gui, int mouseX, int mouseY, float partialTicks, CallbackInfo ci) {
        if (GuiOpenAnimation.drawTransition(gui, mouseX, mouseY, partialTicks)) ci.cancel();
    }
}
