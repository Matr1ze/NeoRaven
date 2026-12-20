package xyz.daikirai.mixin.via.entity;

import net.minecraft.entity.item.EntityFireworkRocket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.daikirai.via.modern.ViaModernEntityProtocol;

@Mixin(EntityFireworkRocket.class)
public abstract class MixinEntityFireworkRocketVia {
   @Inject(method = "onUpdate", at = @At("HEAD"), cancellable = true, require = 1, expect = 1, allow = 1)
   private void boop$attachedRocket(CallbackInfo callback) {
      if (ViaModernEntityProtocol.tickRocket((EntityFireworkRocket)(Object)this)) {
         callback.cancel();
      }
   }
}
