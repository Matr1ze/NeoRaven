package xyz.daikirai.mixin.via.entity;

import xyz.daikirai.via.modern.ViaHooks;
import xyz.daikirai.via.modern.ViaModernWaterState;
import xyz.daikirai.via.modern.ViaModernBubbleColumns;
import xyz.daikirai.via.modern.ViaModernSwimmingState;
import net.minecraft.block.material.Material;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Retains native splash/fire/fall-distance bookkeeping while adapting the one water scan. */
@Mixin(Entity.class)
public abstract class MixinEntityWaterVia {
    @Inject(method="handleWaterMovement",at=@At("RETURN"),require=1)
    private void boop$updateSwimmingAfterWater(CallbackInfoReturnable<Boolean> callback) {
        Entity entity=(Entity)(Object)this;
        if (entity instanceof EntityPlayer) ViaModernSwimmingState.afterWaterUpdate((EntityPlayer)entity);
    }
    @Redirect(method = "handleWaterMovement", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/World;handleMaterialAcceleration(Lnet/minecraft/util/AxisAlignedBB;Lnet/minecraft/block/material/Material;Lnet/minecraft/entity/Entity;)Z"),
            require = 1, expect = 1, allow = 1)
    private boolean boop$modernWaterInteraction(World world, AxisAlignedBB nativeBox, Material material, Entity entity) {
        if (material == Material.water && entity instanceof EntityLivingBase
                && (ViaHooks.nativeModernTerrainPhysics((EntityLivingBase) entity)
                || ViaModernBubbleColumns.inColumn((EntityLivingBase) entity))) return ViaModernWaterState.update(entity);
        return world.handleMaterialAcceleration(nativeBox, material, entity);
    }
}
