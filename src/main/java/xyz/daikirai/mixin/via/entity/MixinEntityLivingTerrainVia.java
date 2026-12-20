package xyz.daikirai.mixin.via.entity;

import net.minecraft.block.Block;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.init.Blocks;
import net.minecraft.util.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.daikirai.via.modern.ViaHooks;
import xyz.daikirai.via.modern.ViaModernTerrainPhysics;
import xyz.daikirai.via.modern.ViaModernWorldCollision;
import xyz.daikirai.via.modern.ViaModernWorldProtocol;
import xyz.daikirai.via.modern.ViaTerrainSupport;

@Mixin(EntityLivingBase.class)
public abstract class MixinEntityLivingTerrainVia {
   @Unique
   private boolean boop$modernTerrainTravel;
   @Unique
   private float boop$terrainFriction;

   @Inject(method = "moveEntityWithHeading", at = @At("HEAD"), require = 1)
   private void boop$captureTerrain(float strafe, float forward, CallbackInfo callback) {
      EntityLivingBase entity = (EntityLivingBase)(Object)this;
      this.boop$modernTerrainTravel = ViaHooks.nativeModernTerrainPhysics(entity) && !entity.func_70090_H() && !entity.func_180799_ab();
      if (this.boop$modernTerrainTravel && entity.field_70122_E) {
         this.boop$terrainFriction = ViaTerrainSupport.friction(entity);
      }
   }

   @Redirect(
      method = "moveEntityWithHeading",
      at = @At(value = "FIELD", target = "Lnet/minecraft/block/Block;slipperiness:F", opcode = 180),
      require = 2,
      expect = 2,
      allow = 2
   )
   private float boop$useCapturedTerrain(Block block) {
      return this.boop$modernTerrainTravel ? this.boop$terrainFriction : block.field_149765_K;
   }

   @Redirect(
      method = "moveEntityWithHeading",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/EntityLivingBase;moveFlying(FFF)V", ordinal = 0),
      require = 1
   )
   private void boop$modernGroundAcceleration(EntityLivingBase entity, float strafe, float forward, float acceleration) {
      if (this.boop$modernTerrainTravel) {
         acceleration = entity.field_70122_E
            ? ViaModernTerrainPhysics.groundAcceleration(entity.func_70689_ay(), this.boop$terrainFriction)
            : ViaModernTerrainPhysics.airAcceleration(entity.func_70051_ag());
      }

      entity.func_70060_a(strafe, forward, acceleration);
   }

   @Inject(
      method = "onLivingUpdate",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/EntityLivingBase;moveEntityWithHeading(FF)V", shift = At.Shift.AFTER),
      require = 1
   )
   private void boop$modernSlimeStep(CallbackInfo callback) {
      EntityLivingBase entity = (EntityLivingBase)(Object)this;
      if (ViaHooks.nativeModernTerrainPhysics(entity) && entity.field_70122_E) {
         BlockPos sourcePos = ViaTerrainSupport.onPos(entity, 0.2F);
         String source = ViaModernWorldCollision.active(entity.field_70170_p)
            ? ViaModernWorldCollision.stateName(ViaModernWorldProtocol.state(sourcePos))
            : null;
         if (source == null ? entity.field_70170_p.func_180495_p(sourcePos).func_177230_c() == Blocks.field_180399_cE : source.equals("slime_block")) {
            double factor = ViaModernTerrainPhysics.slimeStepFactor(entity.field_70181_x, entity.func_70093_af());
            entity.field_70159_w *= factor;
            entity.field_70179_y *= factor;
         }
      }
   }
}
