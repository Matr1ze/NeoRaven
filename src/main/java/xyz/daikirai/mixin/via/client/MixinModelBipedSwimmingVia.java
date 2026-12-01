package xyz.daikirai.mixin.via.client;

import xyz.daikirai.via.modern.ViaSwimmingVisuals;
import net.minecraft.client.model.ModelBiped;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** ModelPlayer copies these final joint angles to sleeves/trousers after its super call. */
@Mixin(value = ModelBiped.class, priority = 900)
public abstract class MixinModelBipedSwimmingVia {
    @Inject(method = "setRotationAngles", at = @At("RETURN"), require = 1, expect = 1, allow = 1)
    private void boop$swimmingJoints(float walk, float speed, float age, float yaw, float pitch,
                                     float scale, Entity entity, CallbackInfo callback) {
        if (entity instanceof EntityPlayer)
            ViaSwimmingVisuals.pose((ModelBiped)(Object)this, (EntityPlayer)entity, walk, age);
    }
}
