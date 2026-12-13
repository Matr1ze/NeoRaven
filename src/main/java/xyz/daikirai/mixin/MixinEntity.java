package xyz.daikirai.mixin;

import xyz.daikirai.hook.Hooks;
import net.minecraft.entity.Entity;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.daikirai.lua.LuaEvents;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(Entity.class)
public abstract class MixinEntity {
    @Unique private boolean lua$moving;

    @Inject(method = "moveEntity", at = @At("HEAD"), cancellable = true)
    private void lua$move(double x, double y, double z, CallbackInfo ci) {
        Entity self = (Entity) (Object) this;
        if (lua$moving || !self.worldObj.isRemote || self != Minecraft.getMinecraft().thePlayer) return;
        lua$moving = true;
        try {
            double[] updated = LuaEvents.move(x, y, z);
            if (updated != null) {
                self.moveEntity(updated[0], updated[1], updated[2]);
                ci.cancel();
            }
        } finally {
            lua$moving = false;
        }
    }

    @ModifyVariable(method = "moveEntity", at = @At("STORE"), index = 19)
    private boolean clickgui$stopOnEdge(boolean flag) {
        return Hooks.stopOnEdge((Entity) (Object) this, flag);
    }

    @Redirect(method = "moveFlying", at = @At(value = "FIELD", target = "Lnet/minecraft/entity/Entity;rotationYaw:F", opcode = 180))
    private float clickgui$movementYaw(Entity entity) {
        return Hooks.getMovementYaw(entity);
    }
}
