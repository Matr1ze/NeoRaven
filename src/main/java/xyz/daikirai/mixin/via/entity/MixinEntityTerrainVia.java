package xyz.daikirai.mixin.via.entity;

import xyz.daikirai.via.modern.ViaHooks;
import xyz.daikirai.via.modern.ViaModernTerrainPhysics;
import xyz.daikirai.via.modern.ViaModernCollisionPhysics;
import xyz.daikirai.via.modern.ViaModernWorldCollision;
import xyz.daikirai.via.modern.ViaModernWorldProtocol;
import xyz.daikirai.via.modern.ViaTerrainSupport;
import xyz.daikirai.via.modern.ViaTerrainSupportAccess;
import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.init.Blocks;
import net.minecraft.world.World;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Leaves native movement bookkeeping intact, adapting only the local translated terrain response. */
@Mixin(Entity.class)
public abstract class MixinEntityTerrainVia implements ViaTerrainSupportAccess {
    @Unique private final ViaTerrainSupportAccess.State boop$terrainSupport = new ViaTerrainSupportAccess.State();
    @Unique private boolean boop$modernTerrainMove;
    @Unique private double boop$preCollisionVelocityY;
    @Unique private double boop$resolvedTerrainY;

    @Override public ViaTerrainSupportAccess.State boop$terrainSupportState() { return boop$terrainSupport; }

    @Inject(method = "moveEntity", at = @At("HEAD"), require = 1)
    private void boop$beginTerrainMove(double x, double y, double z, CallbackInfo callback) {
        Entity entity = (Entity) (Object) this;
        boop$modernTerrainMove = entity instanceof EntityLivingBase
                && ViaHooks.nativeModernTerrainPhysics((EntityLivingBase) entity) && !entity.noClip;
        if (boop$modernTerrainMove) boop$preCollisionVelocityY = entity.motionY;
        else {
            boop$terrainSupport.initialized = false;
            boop$terrainSupport.hasSupport = false;
            boop$terrainSupport.onGroundNoBlocks = false;
            boop$terrainSupport.minorHorizontalCollision = false;
            boop$terrainSupport.world = null;
        }
    }

    @Inject(method = "moveEntity", at = @At(value = "FIELD", target = "Lnet/minecraft/entity/Entity;onGround:Z",
            opcode = Opcodes.PUTFIELD, shift = At.Shift.AFTER), require = 1, expect = 1, allow = 1)
    private void boop$trackSupportingBlock(double x, double y, double z, CallbackInfo callback) {
        if (!boop$modernTerrainMove) return;
        boop$resolvedTerrainY = y;
        ViaTerrainSupport.update((Entity) (Object) this, x, z);
        EntityLivingBase player = (EntityLivingBase) (Object) this;
        boop$terrainSupport.minorHorizontalCollision = player.isCollidedHorizontally
                && ViaModernCollisionPhysics.minorHorizontalCollision(player.rotationYaw,
                        player.moveStrafing, player.moveForward, x, z);
    }

    @Redirect(method = "moveEntity", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/block/Block;onLanded(Lnet/minecraft/world/World;Lnet/minecraft/entity/Entity;)V"), require = 1)
    private void boop$modernLanding(Block nativeBlock, World world, Entity entity) {
        if (!boop$modernTerrainMove) {
            nativeBlock.onLanded(world, entity);
            return;
        }
        net.minecraft.util.BlockPos sourcePos=ViaTerrainSupport.onPos(entity,0.2F);
        if(ViaModernWorldCollision.active(world)){
            int source=ViaModernWorldProtocol.state(sourcePos);
            if(ViaModernWorldCollision.stateName(source)!=null){
                entity.motionY=ViaModernWorldCollision.landingVelocity(source,boop$preCollisionVelocityY,boop$resolvedTerrainY,entity.onGround,entity.isSneaking());
                return;
            }
        }
        Block actualBlock = world.getBlockState(sourcePos).getBlock();
        if (actualBlock == Blocks.slime_block) {
            // Ceiling hits have no block restitution; the old slime handler leaves upward Y intact.
            entity.motionY = entity.onGround && !entity.isSneaking()
                    ? ViaModernTerrainPhysics.slimeBounce(boop$preCollisionVelocityY, boop$resolvedTerrainY) : 0.0D;
        } else {
            actualBlock.onLanded(world, entity);
        }
    }

    @Inject(method = "moveEntity", at = @At("RETURN"), require = 1)
    private void boop$modernTerrainSpeedFactor(double x, double y, double z, CallbackInfo callback) {
        if (!boop$modernTerrainMove) return;
        Entity entity = (Entity) (Object) this;
        float factor = ViaTerrainSupport.speedFactor(entity);
        entity.motionX *= (double) factor;
        entity.motionZ *= (double) factor;
    }
}
