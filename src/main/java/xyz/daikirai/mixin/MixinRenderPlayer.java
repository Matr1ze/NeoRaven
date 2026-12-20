package xyz.daikirai.mixin;

import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.model.ModelPlayer;
import net.minecraft.client.renderer.entity.RenderPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.daikirai.hook.Hooks;

@Mixin(RenderPlayer.class)
public class MixinRenderPlayer {
   @Inject(method = "setModelVisibilities", at = @At("RETURN"))
   private void clickgui$updateModelVisibilities(AbstractClientPlayer player, CallbackInfo ci) {
      ModelPlayer model = ((RenderPlayer)(Object)this).func_177087_b();
      Hooks.updateModelVisibilities(player, model);
   }
}
