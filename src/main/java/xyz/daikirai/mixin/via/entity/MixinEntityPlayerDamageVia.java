package xyz.daikirai.mixin.via.entity;

import xyz.daikirai.via.modern.ViaHooks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.DamageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Modern living-entity damage and knockback arrive through server packets. */
@Mixin(EntityPlayer.class)
public abstract class MixinEntityPlayerDamageVia {
    @Redirect(method = "attackTargetEntityWithCurrentItem", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/entity/Entity;attackEntityFrom(Lnet/minecraft/util/DamageSource;F)Z"),
            require = 1, expect = 1, allow = 1)
    private boolean neoraven$modernClientDamage(Entity target, DamageSource source, float damage) {
        EntityPlayer player = (EntityPlayer) (Object) this;
        if (target instanceof EntityLivingBase && ViaHooks.nativeInteractionSessionIdentity(player) != null) {
            return false;
        }
        return target.attackEntityFrom(source, damage);
    }
}
