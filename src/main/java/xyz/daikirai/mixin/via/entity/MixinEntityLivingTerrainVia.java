package xyz.daikirai.mixin.via.entity;

import xyz.daikirai.via.modern.ViaHooks;
import xyz.daikirai.via.modern.ViaModernTerrainPhysics;
import xyz.daikirai.via.modern.ViaTerrainSupport;
import xyz.daikirai.via.modern.ViaModernWorldCollision;
import xyz.daikirai.via.modern.ViaModernWorldProtocol;
import net.minecraft.block.Block;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.init.Blocks;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Uses a single pre-travel terrain sample, just as 26.3 travelInAir does. */
@Mixin(EntityLivingBase.class)
public abstract class MixinEntityLivingTerrainVia {
    @Unique private boolean boop$modernTerrainTravel;
    @Unique private float boop$terrainFriction;

    @Inject(method = "moveEntityWithHeading", at = @At("HEAD"), require = 1)
    private void boop$captureTerrain(float strafe, float forward, CallbackInfo callback) {
        EntityLivingBase entity = (EntityLivingBase) (Object) this;
        boop$modernTerrainTravel = ViaHooks.nativeModernTerrainPhysics(entity) && !entity.isInWater() && !entity.isInLava();
        if (boop$modernTerrainTravel && entity.onGround) boop$terrainFriction = ViaTerrainSupport.friction(entity);
    }

    @Redirect(method = "moveEntityWithHeading", at = @At(value = "FIELD", target = "Lnet/minecraft/block/Block;slipperiness:F",
            opcode = Opcodes.GETFIELD), require = 2, expect = 2, allow = 2)
    private float boop$useCapturedTerrain(Block block) {
        return boop$modernTerrainTravel ? boop$terrainFriction : block.slipperiness;
    }

    @Redirect(method = "moveEntityWithHeading", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/entity/EntityLivingBase;moveFlying(FFF)V", ordinal = 0), require = 1)
    private void boop$modernGroundAcceleration(EntityLivingBase entity, float strafe, float forward, float acceleration) {
        if (boop$modernTerrainTravel) {
            acceleration = entity.onGround
                    ? ViaModernTerrainPhysics.groundAcceleration(entity.getAIMoveSpeed(), boop$terrainFriction)
                    : ViaModernTerrainPhysics.airAcceleration(entity.isSprinting());
        }
        entity.moveFlying(strafe, forward, acceleration);
    }

    @Inject(method = "onLivingUpdate", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/entity/EntityLivingBase;moveEntityWithHeading(FF)V", shift = At.Shift.AFTER), require = 1)
    private void boop$modernSlimeStep(CallbackInfo callback) {
        EntityLivingBase entity = (EntityLivingBase) (Object) this;
        if (!ViaHooks.nativeModernTerrainPhysics(entity) || !entity.onGround) return;
        net.minecraft.util.BlockPos sourcePos=ViaTerrainSupport.onPos(entity,0.2F);
        String source=ViaModernWorldCollision.active(entity.worldObj)?ViaModernWorldCollision.stateName(ViaModernWorldProtocol.state(sourcePos)):null;
        if(source==null?entity.worldObj.getBlockState(sourcePos).getBlock()!=Blocks.slime_block:!source.equals("slime_block"))return;
        double factor = ViaModernTerrainPhysics.slimeStepFactor(entity.motionY, entity.isSneaking());
        entity.motionX *= factor;
        entity.motionZ *= factor;
    }
}
