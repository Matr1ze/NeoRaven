package xyz.daikirai.mixin.via.entity;

import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.init.Blocks;
import net.minecraft.util.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.daikirai.via.modern.ViaHooks;
import xyz.daikirai.via.modern.ViaModernCollisionPhysics;
import xyz.daikirai.via.modern.ViaModernTerrainPhysics;
import xyz.daikirai.via.modern.ViaModernWorldCollision;
import xyz.daikirai.via.modern.ViaModernWorldProtocol;
import xyz.daikirai.via.modern.ViaTerrainSupport;
import xyz.daikirai.via.modern.ViaTerrainSupportAccess;

@Mixin(Entity.class)
public abstract class MixinEntityTerrainVia implements ViaTerrainSupportAccess {
   @Unique
   private final ViaTerrainSupportAccess.State boop$terrainSupport = new ViaTerrainSupportAccess.State();
   @Unique
   private boolean boop$modernTerrainMove;
   @Unique
   private double boop$preCollisionVelocityY;
   @Unique
   private double boop$resolvedTerrainY;

   @Override
   public ViaTerrainSupportAccess.State boop$terrainSupportState() {
      return this.boop$terrainSupport;
   }

   @Inject(method = "moveEntity", at = @At("HEAD"), require = 1)
   private void boop$beginTerrainMove(double x, double y, double z, CallbackInfo callback) {
      Entity entity = (Entity)(Object)this;
      this.boop$modernTerrainMove = entity instanceof EntityLivingBase
         && ViaHooks.nativeModernTerrainPhysics((EntityLivingBase)entity)
         && !entity.field_70145_X;
      if (this.boop$modernTerrainMove) {
         this.boop$preCollisionVelocityY = entity.field_70181_x;
      } else {
         this.boop$terrainSupport.initialized = false;
         this.boop$terrainSupport.hasSupport = false;
         this.boop$terrainSupport.onGroundNoBlocks = false;
         this.boop$terrainSupport.minorHorizontalCollision = false;
         this.boop$terrainSupport.world = null;
      }
   }

   @Inject(
      method = "moveEntity",
      at = @At(value = "FIELD", target = "Lnet/minecraft/entity/Entity;onGround:Z", opcode = 181, shift = At.Shift.AFTER),
      require = 1,
      expect = 1,
      allow = 1
   )
   private void boop$trackSupportingBlock(double x, double y, double z, CallbackInfo callback) {
      if (this.boop$modernTerrainMove) {
         this.boop$resolvedTerrainY = y;
         ViaTerrainSupport.update((Entity)(Object)this, x, z);
         EntityLivingBase player = (EntityLivingBase)(Object)this;
         this.boop$terrainSupport.minorHorizontalCollision = player.field_70123_F
            && ViaModernCollisionPhysics.minorHorizontalCollision(player.field_70177_z, player.field_70702_br, player.field_70701_bs, x, z);
      }
   }

   @Redirect(
      method = "moveEntity",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/block/Block;onLanded(Lnet/minecraft/world/World;Lnet/minecraft/entity/Entity;)V"),
      require = 1
   )
   private void boop$modernLanding(Block nativeBlock, World world, Entity entity) {
      if (!this.boop$modernTerrainMove) {
         nativeBlock.func_176216_a(world, entity);
      } else {
         BlockPos sourcePos = ViaTerrainSupport.onPos(entity, 0.2F);
         if (ViaModernWorldCollision.active(world)) {
            int source = ViaModernWorldProtocol.state(sourcePos);
            if (ViaModernWorldCollision.stateName(source) != null) {
               entity.field_70181_x = ViaModernWorldCollision.landingVelocity(
                  source, this.boop$preCollisionVelocityY, this.boop$resolvedTerrainY, entity.field_70122_E, entity.func_70093_af()
               );
               return;
            }
         }

         Block actualBlock = world.func_180495_p(sourcePos).func_177230_c();
         if (actualBlock == Blocks.field_180399_cE) {
            entity.field_70181_x = entity.field_70122_E && !entity.func_70093_af()
               ? ViaModernTerrainPhysics.slimeBounce(this.boop$preCollisionVelocityY, this.boop$resolvedTerrainY)
               : 0.0;
         } else {
            actualBlock.func_176216_a(world, entity);
         }
      }
   }

   @Inject(method = "moveEntity", at = @At("RETURN"), require = 1)
   private void boop$modernTerrainSpeedFactor(double x, double y, double z, CallbackInfo callback) {
      if (this.boop$modernTerrainMove) {
         Entity entity = (Entity)(Object)this;
         float factor = ViaTerrainSupport.speedFactor(entity);
         entity.field_70159_w *= factor;
         entity.field_70179_y *= factor;
      }
   }
}
