package xyz.daikirai.mixin.via.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.renderer.EntityRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.daikirai.via.modern.ViaSpyglass;

@Mixin(EntityRenderer.class)
public abstract class MixinEntityRendererSpyglassVia {
   @Shadow
   private Minecraft field_78531_r;

   @Inject(method = "updateCameraAndRender", at = @At("HEAD"), require = 1)
   private void boop$spyglassFrame(float partialTicks, long finishTimeNano, CallbackInfo callback) {
      ViaSpyglass.beginFrame(this.field_78531_r);
   }

   @Redirect(
      method = "updateFovModifierHand",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/client/entity/AbstractClientPlayer;getFovModifier()F"),
      require = 1,
      expect = 1,
      allow = 1
   )
   private float boop$spyglassFov(AbstractClientPlayer player) {
      return ViaSpyglass.firstPerson(this.field_78531_r) ? 0.1F : player.func_175156_o();
   }

   @ModifyConstant(method = "updateCameraAndRender", constant = @Constant(floatValue = 8.0F), require = 1, expect = 1, allow = 1)
   private float boop$spyglassSensitivity(float original) {
      return ViaSpyglass.firstPerson(this.field_78531_r) && !this.field_78531_r.field_71474_y.field_74326_T ? 1.0F : original;
   }
}
