package xyz.daikirai.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.daikirai.hook.Hooks;
import xyz.daikirai.lua.LuaEvents;

@Mixin(Entity.class)
public abstract class MixinEntity {
   @Unique
   private boolean lua$moving;

   @Inject(method = "moveEntity", at = @At("HEAD"), cancellable = true)
   private void lua$move(double x, double y, double z, CallbackInfo ci) {
      Entity self = (Entity)(Object)this;
      if (!this.lua$moving && self.field_70170_p.field_72995_K && self == Minecraft.func_71410_x().field_71439_g) {
         this.lua$moving = true;

         try {
            double[] updated = LuaEvents.move(x, y, z);
            if (updated != null) {
               self.func_70091_d(updated[0], updated[1], updated[2]);
               ci.cancel();
            }
         } finally {
            this.lua$moving = false;
         }
      }
   }

   @ModifyVariable(method = "moveEntity", at = @At("STORE"), index = 19)
   private boolean clickgui$stopOnEdge(boolean flag) {
      return Hooks.stopOnEdge((Entity)(Object)this, flag);
   }

   @Redirect(method = "moveFlying", at = @At(value = "FIELD", target = "Lnet/minecraft/entity/Entity;rotationYaw:F", opcode = 180))
   private float clickgui$movementYaw(Entity entity) {
      return Hooks.getMovementYaw(entity);
   }
}
