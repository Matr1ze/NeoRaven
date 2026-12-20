package xyz.daikirai.via.modern;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.block.Block;
import net.minecraft.block.BlockFence;
import net.minecraft.block.BlockFenceGate;
import net.minecraft.block.BlockWall;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.BlockPos;
import net.minecraft.util.MathHelper;

public final class ViaTerrainSupport {
   private ViaTerrainSupport() {
   }

   public static void update(Entity entity, double resolvedX, double resolvedZ) {
      if (entity instanceof ViaTerrainSupportAccess) {
         ViaTerrainSupportAccess.State state = ((ViaTerrainSupportAccess)entity).boop$terrainSupportState();
         state.initialized = true;
         state.world = entity.field_70170_p;
         state.trackedX = entity.field_70165_t;
         state.trackedY = entity.field_70163_u;
         state.trackedZ = entity.field_70161_v;
         if (!entity.field_70122_E) {
            state.hasSupport = false;
            state.onGroundNoBlocks = false;
         } else {
            AxisAlignedBB box = entity.func_174813_aQ();
            AxisAlignedBB slice = new AxisAlignedBB(
               box.field_72340_a, box.field_72338_b - 1.0E-6, box.field_72339_c, box.field_72336_d, box.field_72338_b, box.field_72334_f
            );
            BlockPos support = find(entity, slice);
            if (support == null && !state.onGroundNoBlocks) {
               support = find(entity, slice.func_72317_d(-resolvedX, 0.0, -resolvedZ));
               set(state, support);
            } else {
               set(state, support);
            }

            state.onGroundNoBlocks = support == null;
         }
      }
   }

   public static BlockPos onPos(Entity entity, float offset) {
      ViaTerrainSupportAccess.State state = null;
      if (entity instanceof ViaTerrainSupportAccess) {
         state = ((ViaTerrainSupportAccess)entity).boop$terrainSupportState();
         if (!state.initialized
            || state.world != entity.field_70170_p
            || state.trackedX != entity.field_70165_t
            || state.trackedY != entity.field_70163_u
            || state.trackedZ != entity.field_70161_v) {
            state.hasSupport = false;
            state.onGroundNoBlocks = false;
            update(entity, 0.0, 0.0);
         }
      }

      int y = ViaModernTerrainPhysics.onBlockY(entity.field_70163_u, offset);
      if (state != null && state.hasSupport) {
         BlockPos support = new BlockPos(state.x, state.y, state.z);
         if (offset <= 1.0E-5F) {
            return support;
         }

         Block block = entity.field_70170_p.func_180495_p(support).func_177230_c();
         if (ViaModernWorldCollision.active(entity.field_70170_p)) {
            String source = ViaModernWorldCollision.stateName(ViaModernWorldProtocol.state(support));
            if (source != null && (offset <= 0.5F && source.endsWith("_fence") || source.endsWith("_wall") || source.endsWith("_fence_gate"))) {
               return support;
            }
         }

         return (!(offset <= 0.5F) || !(block instanceof BlockFence)) && !(block instanceof BlockWall) && !(block instanceof BlockFenceGate)
            ? new BlockPos(state.x, y, state.z)
            : support;
      } else {
         return new BlockPos(MathHelper.func_76128_c(entity.field_70165_t), y, MathHelper.func_76128_c(entity.field_70161_v));
      }
   }

   public static float friction(Entity entity) {
      BlockPos pos = onPos(entity, 0.500001F);
      return ViaModernWorldCollision.factor(entity.field_70170_p, pos, 0, entity.field_70170_p.func_180495_p(pos).func_177230_c().field_149765_K);
   }

   public static boolean minorHorizontalCollision(Entity entity) {
      if (!(entity instanceof ViaTerrainSupportAccess)) {
         return false;
      }

      ViaTerrainSupportAccess.State state = ((ViaTerrainSupportAccess)entity).boop$terrainSupportState();
      return state.initialized
         && state.world == entity.field_70170_p
         && state.trackedX == entity.field_70165_t
         && state.trackedY == entity.field_70163_u
         && state.trackedZ == entity.field_70161_v
         && state.minorHorizontalCollision;
   }

   public static float speedFactor(Entity entity) {
      if (entity instanceof EntityPlayer) {
         EntityPlayer player = (EntityPlayer)entity;
         if (player.field_71075_bZ.field_75100_b || ViaElytraState.flying(player)) {
            return 1.0F;
         }
      }

      BlockPos currentPos = new BlockPos(entity.field_70165_t, entity.field_70163_u, entity.field_70161_v);
      Block current = entity.field_70170_p.func_180495_p(currentPos).func_177230_c();
      boolean water = current.func_149688_o() == Material.field_151586_h;
      float factor = ViaModernTerrainPhysics.soulSandSpeedFactor(
         water,
         current == Blocks.field_150425_aM,
         !water && entity.field_70170_p.func_180495_p(onPos(entity, 0.500001F)).func_177230_c() == Blocks.field_150425_aM
      );
      if (ViaModernWorldCollision.active(entity.field_70170_p)) {
         int source = ViaModernWorldProtocol.state(currentPos);
         String name = ViaModernWorldCollision.stateName(source);
         if (name != null) {
            factor = ViaModernWorldCollision.factor(source, 1, 1.0F);
            if (!name.equals("water") && !name.equals("bubble_column") && factor == 1.0F) {
               factor = ViaModernWorldCollision.factor(ViaModernWorldProtocol.state(onPos(entity, 0.500001F)), 1, 1.0F);
            }
         }
      }

      return entity instanceof EntityLivingBase ? ViaModernSoulSpeed.speedFactor((EntityLivingBase)entity, factor) : factor;
   }

   public static float jumpFactor(Entity entity) {
      BlockPos current = new BlockPos(entity.field_70165_t, entity.field_70163_u, entity.field_70161_v);
      float factor = ViaModernWorldCollision.factor(entity.field_70170_p, current, 2, 1.0F);
      return factor == 1.0F ? ViaModernWorldCollision.factor(entity.field_70170_p, onPos(entity, 0.500001F), 2, 1.0F) : factor;
   }

   private static BlockPos find(Entity entity, AxisAlignedBB slice) {
      BlockPos best = null;
      double bestDistance = Double.MAX_VALUE;
      List<AxisAlignedBB> boxes = new ArrayList<>(4);

      for (int x = MathHelper.func_76128_c(slice.field_72340_a) - 1; x <= MathHelper.func_76128_c(slice.field_72336_d) + 1; x++) {
         for (int y = MathHelper.func_76128_c(slice.field_72338_b) - 1; y <= MathHelper.func_76128_c(slice.field_72337_e); y++) {
            for (int z = MathHelper.func_76128_c(slice.field_72339_c) - 1; z <= MathHelper.func_76128_c(slice.field_72334_f) + 1; z++) {
               BlockPos pos = new BlockPos(x, y, z);
               if (entity.field_70170_p.func_175667_e(pos)) {
                  IBlockState blockState = entity.field_70170_p.func_180495_p(pos);
                  boxes.clear();
                  if (!ViaModernWorldCollision.append(entity.field_70170_p, pos, blockState, slice, boxes, entity)) {
                     blockState.func_177230_c().func_180638_a(entity.field_70170_p, pos, blockState, slice, boxes, entity);
                  }

                  if (!boxes.isEmpty()) {
                     double distance = ViaModernTerrainPhysics.supportDistance(x, y, z, entity.field_70165_t, entity.field_70163_u, entity.field_70161_v);
                     if (distance < bestDistance || distance == bestDistance && (best == null || best.compareTo(pos) < 0)) {
                        best = pos;
                        bestDistance = distance;
                     }
                  }
               }
            }
         }
      }

      return best;
   }

   private static void set(ViaTerrainSupportAccess.State state, BlockPos pos) {
      state.hasSupport = pos != null;
      if (pos != null) {
         state.x = pos.func_177958_n();
         state.y = pos.func_177956_o();
         state.z = pos.func_177952_p();
      }
   }
}
