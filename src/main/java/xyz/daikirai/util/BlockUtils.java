package xyz.daikirai.util;

import java.util.List;
import java.util.Set;
import net.minecraft.block.Block;
import net.minecraft.block.BlockAir;
import net.minecraft.block.BlockBed;
import net.minecraft.block.BlockChest;
import net.minecraft.block.BlockColored;
import net.minecraft.block.BlockContainer;
import net.minecraft.block.BlockDoor;
import net.minecraft.block.BlockFence;
import net.minecraft.block.BlockFenceGate;
import net.minecraft.block.BlockLiquid;
import net.minecraft.block.BlockSlab;
import net.minecraft.block.BlockStairs;
import net.minecraft.block.BlockTrapDoor;
import net.minecraft.block.BlockWall;
import net.minecraft.block.BlockBed.EnumPartType;
import net.minecraft.block.BlockSlab.EnumBlockHalf;
import net.minecraft.block.BlockStairs.EnumHalf;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.init.Blocks;
import net.minecraft.item.EnumDyeColor;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.Potion;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.MathHelper;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import net.minecraft.util.BlockPos.MutableBlockPos;
import net.minecraft.util.MovingObjectPosition.MovingObjectType;

public final class BlockUtils {
   private static final Minecraft mc = Minecraft.func_71410_x();
   private static final MutableBlockPos scratch = new MutableBlockPos();

   private BlockUtils() {
   }

   public static float breakSpeed(Block block, ItemStack stack, boolean ignoreSlowdowns) {
      if (block == null) {
         return 0.0F;
      }

      float hardness = block.func_176195_g(mc.field_71441_e, mc.field_71439_g.func_180425_c());
      if (hardness < 0.0F) {
         return 0.0F;
      }

      boolean harvest = block.func_149688_o().func_76229_l() || stack != null && stack.func_150998_b(block);
      return harvest ? digSpeed(stack, block, ignoreSlowdowns) / hardness / 30.0F : digSpeed(stack, block, ignoreSlowdowns) / hardness / 100.0F;
   }

   public static float digSpeed(ItemStack stack, Block block, boolean ignoreSlowdowns) {
      float f = stack == null ? 1.0F : stack.func_77973_b().func_150893_a(stack, block);
      int n;
      if (f > 1.0F && (n = EnchantmentHelper.func_77506_a(Enchantment.field_77349_p.field_77352_x, stack)) > 0) {
         f += n * n + 1;
      }

      if (mc.field_71439_g.func_70644_a(Potion.field_76422_e)) {
         f *= 1.0F + (mc.field_71439_g.func_70660_b(Potion.field_76422_e).func_76458_c() + 1) * 0.2F;
      }

      if (!ignoreSlowdowns) {
         if (mc.field_71439_g.func_70644_a(Potion.field_76419_f)) {
            float f3;
            switch (mc.field_71439_g.func_70660_b(Potion.field_76419_f).func_76458_c()) {
               case 0:
                  f3 = 0.3F;
                  break;
               case 1:
                  f3 = 0.09F;
                  break;
               case 2:
                  f3 = 0.0027F;
                  break;
               default:
                  f3 = 8.1E-4F;
            }

            f *= f3;
         }

         if (mc.field_71439_g.func_70055_a(Material.field_151586_h) && !EnchantmentHelper.func_77510_g(mc.field_71439_g)) {
            f /= 5.0F;
         }

         if (!mc.field_71439_g.field_70122_E) {
            f /= 5.0F;
         }
      }

      return f;
   }

   public static BlockPos offset(int n, BlockPos pos) {
      if (n == 0) {
         return pos.func_177984_a();
      } else if (n == 1) {
         return pos.func_177977_b();
      } else if (n == 2) {
         return pos.func_177978_c();
      } else if (n == 3) {
         return pos.func_177968_d();
      } else {
         return n == 4 ? pos.func_177974_f() : pos.func_177976_e();
      }
   }

   public static boolean exposed(BlockPos pos) {
      boolean bed = pos != null && mc.field_71441_e.func_180495_p(pos).func_177230_c() == Blocks.field_150324_C;
      int i = 0;

      while (i < 6) {
         Block b = mc.field_71441_e.func_180495_p(offset(i, pos)).func_177230_c();
         if (b != Blocks.field_150350_a
            && !(b instanceof BlockLiquid)
            && b != Blocks.field_150480_ab
            && b != Blocks.field_150468_ap
            && b != Blocks.field_150411_aY
            && b != Blocks.field_150477_bB
            && b != Blocks.field_150381_bn
            && b != Blocks.field_150465_bP
            && b != Blocks.field_150467_bQ
            && b != Blocks.field_150473_bD
            && b != Blocks.field_150395_bd
            && b != Blocks.field_150457_bL
            && !(b instanceof BlockChest)
            && !(b instanceof BlockDoor)
            && !(b instanceof BlockTrapDoor)
            && !(b instanceof BlockFence)
            && !(b instanceof BlockFenceGate)
            && !(b instanceof BlockWall)
            && !(b instanceof BlockStairs)) {
            if (i != 1 && b instanceof BlockSlab) {
               return true;
            }

            if (i < 2 || (bed || b != Blocks.field_150324_C) && b != Blocks.field_150378_br) {
               i++;
               continue;
            }

            return true;
         }

         return true;
      }

      return false;
   }

   public static ItemStack itemOf(IBlockState state) {
      Block block = state.func_177230_c();
      if (block == Blocks.field_150350_a) {
         return null;
      }

      Item item = Item.func_150898_a(block);
      if (item == null) {
         return null;
      }

      int n = block.func_180651_a(state);
      return new ItemStack(item, 1, n);
   }

   public static IBlockState getState(BlockPos pos) {
      return mc.field_71441_e.func_180495_p(pos);
   }

   public static Block getBlock(BlockPos pos) {
      return getState(pos).func_177230_c();
   }

   public static BlockPos pos(double x, double y, double z) {
      return new BlockPos(x, y, z);
   }

   public static Block getBlock(double x, double y, double z) {
      return getBlock(pos(x, y, z));
   }

   public static boolean is(BlockPos pos, Block block) {
      return pos != null && getBlock(pos) == block;
   }

   public static boolean opensOnClick(BlockPos pos) {
      return !mc.field_71439_g.func_70093_af() && isContainer(getBlock(pos));
   }

   public static BlockPos center(BlockPos pos) {
      return pos.func_177963_a(0.5, 0.5, 0.5);
   }

   public static BlockPos fastestAround(BlockPos[] positions, double range) {
      BlockPos best = null;
      float f = -1.0F;

      for (BlockPos p : positions) {
         for (int i = 0; i < 6; i++) {
            if (i != 1) {
               BlockPos side = offset(i, p);
               Block block = getBlock(side);
               if (block != Blocks.field_150324_C && PlayerUtils.canReach(side, range)) {
                  int n = ItemUtils.bestToolSlot(block);
                  float f2 = breakSpeed(block, mc.field_71439_g.field_71071_by.func_70301_a(n == -1 ? PlayerUtils.currentSlot() : n), true);
                  if (f2 > f) {
                     f = f2;
                     best = side;
                  } else if (f2 == f) {
                     best = PlayerUtils.closer(best, side);
                  }
               }
            }
         }
      }

      return best;
   }

   public static BlockPos below(double d) {
      return new BlockPos(mc.field_71439_g.field_70165_t, mc.field_71439_g.field_70163_u - d, mc.field_71439_g.field_70161_v);
   }

   public static boolean isReplaceable(BlockPos pos) {
      Block block = getBlock(pos);
      return block == Blocks.field_150350_a || block == Blocks.field_150480_ab || block instanceof BlockLiquid || block.func_149688_o().func_76222_j();
   }

   public static Block singleSlab(Block block) {
      if (block == Blocks.field_150334_T) {
         return Blocks.field_150333_U;
      } else {
         return block == Blocks.field_180388_cO ? Blocks.field_180389_cP : Blocks.field_150376_bx;
      }
   }

   public static boolean isSolid(int x, int y, int z) {
      return getState(new BlockPos(x, y, z)).func_177230_c().func_149688_o().func_76220_a();
   }

   public static boolean isVisible(BlockPos pos) {
      Vec3 eyes = new Vec3(mc.field_71439_g.field_70165_t, mc.field_71439_g.field_70163_u + mc.field_71439_g.func_70047_e(), mc.field_71439_g.field_70161_v);

      for (double d = 0.0; d <= 0.5; d += 0.5) {
         double y = pos.func_177956_o() + d;
         if (sees(pos, eyes, new Vec3(pos.func_177958_n() + 1, y, pos.func_177952_p() + 0.5))) {
            return true;
         }

         if (sees(pos, eyes, new Vec3(pos.func_177958_n(), y, pos.func_177952_p() + 0.5))) {
            return true;
         }

         if (sees(pos, eyes, new Vec3(pos.func_177958_n() + 0.5, y, pos.func_177952_p() + 1))) {
            return true;
         }

         if (sees(pos, eyes, new Vec3(pos.func_177958_n() + 0.5, y, pos.func_177952_p()))) {
            return true;
         }
      }

      return false;
   }

   public static boolean sees(BlockPos pos, Vec3 from, Vec3 to) {
      MovingObjectPosition hit = mc.field_71441_e.func_147447_a(from, to, false, false, false);
      BlockPos p;
      return hit == null
         ? true
         : hit.field_72313_a == MovingObjectType.BLOCK
            && (p = hit.func_178782_a()).func_177958_n() == pos.func_177958_n()
            && p.func_177956_o() == pos.func_177956_o()
            && p.func_177952_p() == pos.func_177952_p();
   }

   public static boolean isPlaceable(Block block) {
      return block == Blocks.field_150359_w
         || block.func_149730_j()
            && block != Blocks.field_150351_n
            && block != Blocks.field_150354_m
            && block != Blocks.field_150425_aM
            && block != Blocks.field_150335_W
            && block != Blocks.field_150462_ai
            && block != Blocks.field_150460_al
            && block != Blocks.field_150367_z
            && block != Blocks.field_150409_cd
            && block != Blocks.field_150323_B
            && block != Blocks.field_150483_bI;
   }

   public static boolean isBlockItem(ItemStack itemStack) {
      return itemStack != null && itemStack.func_77973_b() instanceof ItemBlock;
   }

   public static boolean isContainer(Block block) {
      return block instanceof BlockContainer || block == Blocks.field_150462_ai || block == Blocks.field_150467_bQ;
   }

   public static boolean isInteractable(Block block) {
      if (isContainer(block) || block == Blocks.field_150324_C || block == Blocks.field_150442_at) {
         return true;
      } else if (block instanceof BlockTrapDoor || block instanceof BlockFence || block instanceof BlockFenceGate) {
         return true;
      } else {
         return !(block instanceof BlockDoor) ? false : block != Blocks.field_150454_av;
      }
   }

   public static Block blockOf(ItemStack itemStack) {
      return isBlockItem(itemStack) ? ((ItemBlock)itemStack.func_77973_b()).func_179223_d() : null;
   }

   public static EnumDyeColor color(IBlockState state) {
      return (EnumDyeColor)state.func_177228_b().get(BlockColored.field_176581_a);
   }

   public static boolean nextToBed(BlockPos pos) {
      for (int i = 0; i < 6; i++) {
         if (is(offset(i, pos), Blocks.field_150324_C)) {
            return true;
         }
      }

      return false;
   }

   public static boolean isOpenStair(BlockPos pos) {
      IBlockState state = getState(pos);
      if (state.func_177230_c() instanceof BlockStairs) {
         if (state.func_177229_b(BlockStairs.field_176308_b) == EnumHalf.TOP) {
            return false;
         }

         for (int i = -1; i <= 1; i += 2) {
            if (getBlock(pos.func_177982_a(i, 0, 0)) == Blocks.field_150350_a) {
               return true;
            }

            if (getBlock(pos.func_177982_a(0, 0, i)) == Blocks.field_150350_a) {
               return true;
            }
         }
      }

      return false;
   }

   public static BlockPos placedPos(MovingObjectPosition hit) {
      return hit.func_178782_a().func_177972_a(hit.field_178784_b);
   }

   public static IBlockState placedState(MovingObjectPosition hit) {
      return getState(placedPos(hit));
   }

   public static boolean canPlace(MovingObjectPosition hit, ItemStack itemStack) {
      return ((ItemBlock)itemStack.func_77973_b()).func_179222_a(mc.field_71441_e, hit.func_178782_a(), hit.field_178784_b, mc.field_71439_g, itemStack);
   }

   public static BlockPos otherBedHalf(BlockPos pos) {
      IBlockState state = getState(pos);
      EnumFacing facing = (EnumFacing)state.func_177229_b(BlockBed.field_176387_N);
      if (state.func_177229_b(BlockBed.field_176472_a) == EnumPartType.HEAD) {
         facing = facing.func_176734_d();
      }

      return pos.func_177972_a(facing);
   }

   public static float breakTicks(Block block, ItemStack itemStack, boolean ignoreSlowdowns) {
      float f = breakSpeed(block, itemStack, ignoreSlowdowns);
      return f <= 0.0F ? 0.0F : 1.0F / f;
   }

   public static boolean isPassable(BlockPos pos) {
      if (isReplaceable(pos)) {
         return true;
      }

      Block block = getBlock(pos);
      return block.func_149730_j() ? false : block instanceof BlockSlab || block == Blocks.field_150431_aC;
   }

   public static boolean blocksNearby(int n) {
      for (int i = -n; i <= n; i++) {
         for (int j = -n; j <= n; j++) {
            for (int k = -n; k <= n; k++) {
               BlockPos pos = new BlockPos(mc.field_71439_g.field_70165_t + i, mc.field_71439_g.field_70163_u + j, mc.field_71439_g.field_70161_v + k);
               if (!(getBlock(pos) instanceof BlockAir)) {
                  return true;
               }
            }
         }
      }

      return false;
   }

   public static String name(Block block) {
      return block == null ? "null" : block.getRegistryName().replaceFirst("minecraft:", "");
   }

   public static boolean samePos(BlockPos a, BlockPos b) {
      return a == b || a.func_177958_n() == b.func_177958_n() && a.func_177956_o() == b.func_177956_o() && a.func_177952_p() == b.func_177952_p();
   }

   public static int horizontalDistance(BlockPos a, BlockPos b) {
      return Math.max(Math.abs(a.func_177958_n() - b.func_177958_n()), Math.abs(a.func_177952_p() - b.func_177952_p()));
   }

   public static boolean bedAdjacent(BlockPos pos) {
      int x = pos.func_177958_n();
      int y = pos.func_177956_o();
      int z = pos.func_177952_p();
      return getBlock(scratch.func_181079_c(x + 1, y, z)) == Blocks.field_150324_C
         || getBlock(scratch.func_181079_c(x - 1, y, z)) == Blocks.field_150324_C
         || getBlock(scratch.func_181079_c(x, y, z + 1)) == Blocks.field_150324_C
         || getBlock(scratch.func_181079_c(x, y, z - 1)) == Blocks.field_150324_C
         || getBlock(scratch.func_181079_c(x, y - 1, z)) == Blocks.field_150324_C;
   }

   public static boolean hasSupport(BlockPos pos) {
      for (EnumFacing facing : EnumFacing.field_82609_l) {
         if (isSupport(getBlock(pos.func_177972_a(facing.func_176734_d())))) {
            return true;
         }
      }

      return false;
   }

   public static void touching(List<BlockPos> out, Set<BlockPos> solids, Set<BlockPos> candidates, BlockPos center) {
      for (BlockPos p : candidates) {
         if (horizontalDistance(p, center) <= 3) {
            for (EnumFacing facing : EnumFacing.field_82609_l) {
               if (solids.contains(p.func_177972_a(facing))) {
                  out.add(p);
                  break;
               }
            }
         }
      }
   }

   public static void scan(Set<BlockPos> solids, Set<BlockPos> open, Set<BlockPos> exclude, BlockPos center, int r, int minY, int maxY) {
      int x = center.func_177958_n();
      int y = center.func_177956_o();
      int z = center.func_177952_p();

      for (int i = -r; i <= r; i++) {
         int ai = Math.abs(i);

         for (int j = -r; j <= r; j++) {
            if (Math.max(ai, Math.abs(j)) <= r) {
               for (int k = minY - 1; k <= maxY + 1; k++) {
                  scratch.func_181079_c(x + i, y + k, z + j);
                  if (!isPlayerBlock(scratch)) {
                     if (isSupport(getBlock(scratch))) {
                        solids.add(new BlockPos(scratch));
                     } else {
                        BlockPos p;
                        if (k >= minY && k <= maxY && isPassable(scratch) && !exclude.contains(p = new BlockPos(scratch))) {
                           open.add(p);
                        }
                     }
                  }
               }
            }
         }
      }
   }

   public static boolean isSupport(Block block) {
      if (block == null || block == Blocks.field_150350_a) {
         return false;
      } else if (block instanceof BlockLiquid) {
         return false;
      } else {
         return block.func_149688_o().func_76222_j() ? false : !isInteractable(block);
      }
   }

   public static BlockPos playerPos() {
      return new BlockPos(
         MathHelper.func_76128_c(mc.field_71439_g.field_70165_t),
         MathHelper.func_76128_c(mc.field_71439_g.field_70163_u),
         MathHelper.func_76128_c(mc.field_71439_g.field_70161_v)
      );
   }

   public static boolean isPlayerBlock(BlockPos pos) {
      BlockPos p = playerPos();
      return pos.equals(p) || pos.equals(p.func_177984_a());
   }

   public static int nearestDistance(BlockPos pos, Set<BlockPos> set) {
      int n = Integer.MAX_VALUE;

      for (BlockPos p : set) {
         int dx = Math.abs(pos.func_177958_n() - p.func_177958_n());
         int dz = Math.abs(pos.func_177952_p() - p.func_177952_p());
         int dy = Math.abs(pos.func_177956_o() - p.func_177956_o());
         int d = Math.max(dx, dz) + dy * 2;
         if (d < n) {
            n = d;
         }
      }

      return n == Integer.MAX_VALUE ? 0 : n;
   }

   public static Vec3 hitVec(BlockPos pos, EnumFacing facing) {
      double lo = 0.1;
      double hi = 0.9;
      double ylo = 0.05;
      double yhi = 0.95;
      double top = 1.0;
      double x = pos.func_177958_n() + MathUtils.randomBetween(lo, hi);
      double y = pos.func_177956_o() + MathUtils.randomBetween(ylo, yhi);
      double z = pos.func_177952_p() + MathUtils.randomBetween(lo, hi);
      IBlockState state = getState(pos);
      Block block = state.func_177230_c();
      if (!block.func_149730_j() && block instanceof BlockSlab) {
         if (state.func_177229_b(BlockSlab.field_176554_a) == EnumBlockHalf.TOP) {
            ylo = 0.505;
         } else if (facing == EnumFacing.UP) {
            top = 0.5;
         } else {
            yhi = 0.495;
         }

         y = pos.func_177956_o() + MathUtils.randomBetween(ylo, yhi);
      }

      switch (facing) {
         case EAST:
            x = pos.func_177958_n() + 1;
            break;
         case WEST:
            x = pos.func_177958_n();
            break;
         case NORTH:
            z = pos.func_177952_p();
            break;
         case SOUTH:
            z = pos.func_177952_p() + 1;
            break;
         case UP:
            y = pos.func_177956_o() + top;
            break;
         case DOWN:
            y = pos.func_177956_o();
      }

      return new Vec3(x, y, z);
   }
}
