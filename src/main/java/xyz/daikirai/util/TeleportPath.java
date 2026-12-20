package xyz.daikirai.util;

import java.util.ArrayList;
import java.util.Comparator;
import net.minecraft.block.Block;
import net.minecraft.block.BlockCactus;
import net.minecraft.block.BlockChest;
import net.minecraft.block.BlockEnderChest;
import net.minecraft.block.BlockFence;
import net.minecraft.block.BlockGlass;
import net.minecraft.block.BlockPane;
import net.minecraft.block.BlockPistonBase;
import net.minecraft.block.BlockPistonExtension;
import net.minecraft.block.BlockPistonMoving;
import net.minecraft.block.BlockSkull;
import net.minecraft.block.BlockSlab;
import net.minecraft.block.BlockStainedGlass;
import net.minecraft.block.BlockStairs;
import net.minecraft.block.BlockTrapDoor;
import net.minecraft.block.BlockWall;
import net.minecraft.block.material.Material;
import net.minecraft.client.Minecraft;
import net.minecraft.init.Blocks;
import net.minecraft.network.play.client.C03PacketPlayer.C04PacketPlayerPosition;
import net.minecraft.util.BlockPos;
import net.minecraft.util.Vec3;
import xyz.daikirai.client.Chat;

public final class TeleportPath {
   private static final Minecraft mc = Minecraft.func_71410_x();
   private static final Comparator<TeleportPath.Node> ORDER = new Comparator<TeleportPath.Node>() {
      public int compare(TeleportPath.Node a, TeleportPath.Node b) {
         return (int)(a.distance + a.totalCost - (b.distance + b.totalCost));
      }
   };

   private TeleportPath() {
   }

   public static void teleport(BlockPos pos, boolean verbose) {
      pos = pos.func_177981_b(1);
      TeleportPath.Point target = new TeleportPath.Point(pos.func_177958_n(), pos.func_177956_o(), pos.func_177952_p());
      ArrayList<TeleportPath.Point> path = path(
         new TeleportPath.Point(mc.field_71439_g.field_70165_t, mc.field_71439_g.field_70163_u, mc.field_71439_g.field_70161_v), target
      );
      int n = 0;

      for (TeleportPath.Point p : path) {
         mc.func_147114_u().func_147297_a(new C04PacketPlayerPosition(p.x, p.y, p.z, true));
         if (++n >= 175) {
            if (verbose) {
               Chat.print("&eToo many packets, ending loop.");
            }
            break;
         }
      }

      mc.field_71439_g.func_70107_b(target.x, target.y, target.z);
      if (verbose) {
         Chat.print("&eTeleported to &d(" + (int)target.x + ", " + (int)target.y + ", " + (int)target.z + ") &ewith &b" + n + " &epackets.");
      }
   }

   public static ArrayList<TeleportPath.Point> path(TeleportPath.Point from, TeleportPath.Point to) {
      if (!isPassable(new BlockPos(from.toVec()))) {
         from = from.add(0.0, 1.0, 0.0);
      }

      TeleportPath.Search search = new TeleportPath.Search(from, to);
      search.run();
      int n = 0;
      TeleportPath.Point previous = null;
      TeleportPath.Point anchor = null;
      ArrayList<TeleportPath.Point> out = new ArrayList<>();
      ArrayList<TeleportPath.Point> found = search.path();

      for (TeleportPath.Point p : found) {
         if (n != 0 && n != found.size() - 1) {
            boolean straight = true;
            if (p.distanceSq(anchor) > 25.0) {
               straight = false;
            } else {
               double minX = Math.min(anchor.x, p.x);
               double minY = Math.min(anchor.y, p.y);
               double minZ = Math.min(anchor.z, p.z);
               double maxX = Math.max(anchor.x, p.x);
               double maxY = Math.max(anchor.y, p.y);
               double maxZ = Math.max(anchor.z, p.z);

               label55:
               for (int x = (int)minX; x <= maxX; x++) {
                  for (int y = (int)minY; y <= maxY; y++) {
                     for (int z = (int)minZ; z <= maxZ; z++) {
                        if (!TeleportPath.Search.walkable(new TeleportPath.Point(x, y, z))) {
                           straight = false;
                           break label55;
                        }
                     }
                  }
               }
            }

            if (!straight) {
               out.add(previous.add(0.5, 0.0, 0.5));
               anchor = previous;
            }
         } else {
            if (previous != null) {
               out.add(previous.add(0.5, 0.0, 0.5));
            }

            out.add(p.add(0.5, 0.0, 0.5));
            anchor = p;
         }

         previous = p;
         n++;
      }

      return out;
   }

   public static boolean isPassable(BlockPos pos) {
      Block block = mc.field_71441_e.func_180495_p(pos).func_177230_c();
      return block.func_149688_o() == Material.field_151579_a
         || block.func_149688_o() == Material.field_151585_k
         || block.func_149688_o() == Material.field_151582_l
         || block == Blocks.field_150468_ap
         || block == Blocks.field_150355_j
         || block == Blocks.field_150358_i
         || block == Blocks.field_150444_as
         || block == Blocks.field_150472_an;
   }

   private static final class Node {
      TeleportPath.Point point;
      TeleportPath.Node parent;
      ArrayList<TeleportPath.Point> path;
      double distance;
      double cost;
      double totalCost;

      Node(TeleportPath.Point point, TeleportPath.Node parent, ArrayList<TeleportPath.Point> path, double distance, double cost, double totalCost) {
         this.point = point;
         this.parent = parent;
         this.path = path;
         this.distance = distance;
         this.cost = cost;
         this.totalCost = totalCost;
      }
   }

   public static final class Point {
      public final double x;
      public final double y;
      public final double z;

      public Point(double x, double y, double z) {
         this.x = x;
         this.y = y;
         this.z = z;
      }

      public Vec3 toVec() {
         return new Vec3(this.x, this.y, this.z);
      }

      public double distanceSq(TeleportPath.Point p) {
         return Math.pow(p.x - this.x, 2.0) + Math.pow(p.y - this.y, 2.0) + Math.pow(p.z - this.z, 2.0);
      }

      public TeleportPath.Point add(TeleportPath.Point p) {
         return this.add(p.x, p.y, p.z);
      }

      public TeleportPath.Point add(double x, double y, double z) {
         return new TeleportPath.Point(this.x + x, this.y + y, this.z + z);
      }

      public BlockPos toBlockPos() {
         return new BlockPos(this.x, this.y, this.z);
      }

      public TeleportPath.Point floor() {
         return new TeleportPath.Point(Math.floor(this.x), Math.floor(this.y), Math.floor(this.z));
      }
   }

   private static final class Search {
      private static final TeleportPath.Point[] NEIGHBOURS = new TeleportPath.Point[]{
         new TeleportPath.Point(1.0, 0.0, 0.0),
         new TeleportPath.Point(-1.0, 0.0, 0.0),
         new TeleportPath.Point(0.0, 0.0, 1.0),
         new TeleportPath.Point(0.0, 0.0, -1.0)
      };
      private final TeleportPath.Point start;
      private final TeleportPath.Point target;
      private final ArrayList<TeleportPath.Node> open = new ArrayList<>();
      private final ArrayList<TeleportPath.Node> closed = new ArrayList<>();
      private ArrayList<TeleportPath.Point> result = new ArrayList<>();

      Search(TeleportPath.Point from, TeleportPath.Point to) {
         this.start = from.add(0.0, 0.0, 0.0).floor();
         this.target = to.add(0.0, 0.0, 0.0).floor();
      }

      void run() {
         this.run(1000, 4);
      }

      void run(int loops, int perLoop) {
         this.result.clear();
         this.open.clear();
         ArrayList<TeleportPath.Point> first = new ArrayList<>();
         TeleportPath.Point p = this.start;
         first.add(p);
         this.open.add(new TeleportPath.Node(p, null, first, p.distanceSq(this.target), 0.0, 0.0));

         label52:
         for (int i = 0; i < loops; i++) {
            ArrayList<TeleportPath.Node> list = this.open;
            int size = list.size();
            list.sort(TeleportPath.ORDER);
            int n = 0;
            if (size == 0) {
               break;
            }

            for (int j = 0; j < size; j++) {
               TeleportPath.Node node = list.get(j);
               if (++n <= perLoop) {
                  list.remove(node);
                  this.closed.add(node);
                  TeleportPath.Point at = node.point;

                  for (TeleportPath.Point d : NEIGHBOURS) {
                     TeleportPath.Point next = at.add(d).floor();
                     if (walkable(next) && this.visit(node, next, 0.0)) {
                        break label52;
                     }
                  }

                  TeleportPath.Point up = at.add(0.0, 1.0, 0.0).floor();
                  if (walkable(up) && this.visit(node, up, 0.0)) {
                     break label52;
                  }

                  TeleportPath.Point down = at.add(0.0, -1.0, 0.0).floor();
                  if (walkable(down) && this.visit(node, down, 0.0)) {
                     break label52;
                  }
                  continue;
               }
            }
         }

         this.closed.sort(TeleportPath.ORDER);
         this.result = this.closed.get(0).path;
      }

      static boolean walkable(TeleportPath.Point p) {
         BlockPos pos = new BlockPos(new Vec3(p.x, p.y, p.z));
         return !solid(pos) && !solid(pos.func_177982_a(0, 1, 0)) && standable(pos.func_177982_a(0, -1, 0));
      }

      static boolean standable(BlockPos pos) {
         Block block = TeleportPath.mc.field_71441_e.func_180495_p(pos).func_177230_c();
         return !(block instanceof BlockFence) && !(block instanceof BlockWall);
      }

      static boolean solid(BlockPos pos) {
         Block block = TeleportPath.mc.field_71441_e.func_180495_p(pos).func_177230_c();
         return block.func_149730_j()
            || block instanceof BlockSlab
            || block instanceof BlockStairs
            || block instanceof BlockCactus
            || block instanceof BlockChest
            || block instanceof BlockEnderChest
            || block instanceof BlockSkull
            || block instanceof BlockPane
            || block instanceof BlockFence
            || block instanceof BlockWall
            || block instanceof BlockGlass
            || block instanceof BlockPistonBase
            || block instanceof BlockPistonExtension
            || block instanceof BlockPistonMoving
            || block instanceof BlockStainedGlass
            || block instanceof BlockTrapDoor;
      }

      TeleportPath.Node find(TeleportPath.Point p) {
         for (TeleportPath.Node node : this.open) {
            TeleportPath.Point q = node.point;
            if (q.x == p.x && q.y == p.y && q.z == p.z) {
               return node;
            }
         }

         return null;
      }

      boolean visit(TeleportPath.Node from, TeleportPath.Point p, double cost) {
         TeleportPath.Node existing = this.find(p);
         double total = cost;
         if (from != null) {
            total = cost + from.totalCost;
         }

         TeleportPath.Point t = this.target;
         ArrayList<TeleportPath.Point> path = from.path;
         if (existing == null) {
            if (p.x == t.x && p.y == t.y && p.z == t.z) {
               this.result.clear();
               this.result = path;
               this.result.add(p);
               return true;
            }

            path.add(p);
            this.open.add(new TeleportPath.Node(p, from, path, p.distanceSq(t), cost, total));
         } else if (existing.cost > cost) {
            path.add(p);
            existing.point = p;
            existing.parent = from;
            existing.path = path;
            existing.distance = p.distanceSq(t);
            existing.cost = cost;
            existing.totalCost = total;
         }

         return false;
      }

      ArrayList<TeleportPath.Point> path() {
         return this.result;
      }
   }
}
