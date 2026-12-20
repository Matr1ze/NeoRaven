package xyz.daikirai.mixin;

import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.renderer.RenderGlobal;
import net.minecraft.entity.Entity;
import net.minecraft.util.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.render.VictoryEffectModule;
import xyz.daikirai.render.SkyboxRenderer;
import xyz.daikirai.render.furiah.module.ambience.FuriahAmbienceModule;

@Mixin(RenderGlobal.class)
public class MixinRenderGlobal {
   @Inject(method = "renderClouds(FI)V", at = @At("HEAD"), cancellable = true)
   private void clickgui$championsClouds(float partialTicks, int pass, CallbackInfo ci) {
      Module victory = ModuleManager.get("Victory Effect");
      if (victory instanceof VictoryEffectModule && ((VictoryEffectModule)victory).replacesClouds()) {
         ci.cancel();
      }
   }

   @Redirect(
      method = "renderSky(FI)V",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/WorldClient;getSkyColor(Lnet/minecraft/entity/Entity;F)Lnet/minecraft/util/Vec3;"),
      require = 0
   )
   private Vec3 clickgui$ambienceSky(WorldClient world, Entity view, float partialTicks) {
      return FuriahAmbienceModule.tintSky(world.func_72833_a(view, partialTicks));
   }

   @Redirect(
      method = {"renderClouds(FI)V", "renderCloudsFancy(FI)V"},
      at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/WorldClient;getCloudColour(F)Lnet/minecraft/util/Vec3;"),
      require = 0
   )
   private Vec3 clickgui$ambienceClouds(WorldClient world, float partialTicks) {
      return FuriahAmbienceModule.tintClouds(world.func_72824_f(partialTicks));
   }

   @Inject(method = "renderSky(FI)V", at = @At("HEAD"), cancellable = true)
   private void clickgui$skybox(float partialTicks, int pass, CallbackInfo ci) {
      if (SkyboxRenderer.render(partialTicks)) {
         ci.cancel();
      }
   }
}
