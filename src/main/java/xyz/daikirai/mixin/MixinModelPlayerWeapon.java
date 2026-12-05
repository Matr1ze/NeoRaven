package xyz.daikirai.mixin;

import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.model.ModelPlayer;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.daikirai.module.render.WeaponModelModule;

@Mixin(ModelPlayer.class)
public abstract class MixinModelPlayerWeapon {
    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void weaponModel$drawPose(Entity entity, float limbSwing, float limbAmount, float age,
                                      float yaw, float pitch, float scale, CallbackInfo callback) {
        WeaponModelModule module = WeaponModelModule.instance;
        if (module != null && entity instanceof AbstractClientPlayer
                && module.renderPlayerPose((ModelPlayer) (Object) this, (AbstractClientPlayer) entity,
                        limbSwing, limbAmount, age, yaw, pitch, scale)) callback.cancel();
    }
}
