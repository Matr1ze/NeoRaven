package xyz.daikirai.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.entity.EntityLivingBase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import xyz.daikirai.hook.Hooks;
import xyz.daikirai.module.render.BlockAnimationModule;

@Mixin(EntityLivingBase.class)
public abstract class MixinEntityLivingBase {
   @Inject(method = "jump", at = @At("HEAD"), cancellable = true)
   private void clickgui$onJump(CallbackInfo ci) {
      if (Hooks.onJump((EntityLivingBase)(Object)this)) {
         ci.cancel();
      }
   }

   @Inject(method = "getArmSwingAnimationEnd", at = @At("HEAD"), cancellable = true, require = 1)
   private void neoraven$slowerSwing(CallbackInfoReturnable<Integer> cir) {
      BlockAnimationModule module = BlockAnimationModule.active();
      if (module != null && module.slowDown()) {
         if ((Object)this == Minecraft.func_71410_x().field_71439_g) {
            cir.setReturnValue(module.slowTicks());
         }
      }
   }
}
