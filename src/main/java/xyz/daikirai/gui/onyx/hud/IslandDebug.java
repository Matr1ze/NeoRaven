package xyz.daikirai.gui.onyx.hud;

import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.entity.Entity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.BlockPos;
import net.minecraft.util.MathHelper;
import xyz.daikirai.hook.Hooks;

final class IslandDebug {
   static final int ON_GROUND = 0;
   static final int WALK = 1;
   static final int JUMP = 2;
   static final int FALL = 3;
   static final int EVENT = 4;
   private static final long LANDING_HOLD_NS = 500000000L;
   private static final long EVENT_HOLD_NS = 1200000000L;
   private static final int MAX_FALL_TICKS = 400;
   private static final int SCAN_DEPTH = 384;
   private static final int MAX_NAME = 14;
   private static final String[] DIRECTIONS = new String[]{"Forward", "Forward Left", "Left", "Back Left", "Back", "Back Right", "Right", "Forward Right"};
   private static final String[] ARROWS = new String[]{"↑", "↖", "←", "↙", "↓", "↘", "→", "↗"};
   private boolean airborne;
   private boolean jumped;
   private long landedAt;
   private int predictionTick = -1;
   private int predictedTicks;
   private float lastHealth = -1.0F;
   private long hurtAt;
   private float hurtAmount;
   private int attackSeenTick = -1;
   private long attackAt;
   private String attackName = "";
   private float attackDistance;

   IslandDebug.Snapshot update(EntityPlayerSP player, boolean move, boolean landing, boolean attack, boolean hurt) {
      long now = System.nanoTime();
      this.pollHurt(player, now);
      this.pollAttack(player, now);
      if (hurt && this.hurtAt != 0L && now - this.hurtAt < 1200000000L) {
         return new IslandDebug.Snapshot("Hurt", "-" + oneDecimal(this.hurtAmount));
      }

      if (attack && this.attackAt != 0L && now - this.attackAt < 1200000000L) {
         return new IslandDebug.Snapshot(this.attackName.isEmpty() ? "Hit" : "Hit " + this.attackName, oneDecimal(this.attackDistance) + "m");
      }

      int direction = direction(player.field_71158_b.field_78900_b, player.field_71158_b.field_78902_a);
      boolean moving = direction >= 0;
      if (player.field_70122_E) {
         if (this.airborne) {
            this.landedAt = now;
         }

         this.airborne = false;
         this.jumped = false;
         this.predictionTick = -1;
         this.predictedTicks = 0;
         boolean justLanded = this.landedAt != 0L && now - this.landedAt < 500000000L;
         if (!justLanded) {
            this.landedAt = 0L;
         }

         if (!landing || !justLanded && move && moving) {
            return move && moving ? new IslandDebug.Snapshot(1, direction, 0) : null;
         } else {
            return new IslandDebug.Snapshot(0, direction, 0);
         }
      } else {
         if (!this.airborne) {
            int sinceJump = player.field_70173_aa - Hooks.lastJumpTick;
            this.jumped = player.field_70181_x > 0.0 && Hooks.lastJumpTick >= 0 && sinceJump >= 0 && sinceJump <= 1;
            this.predictionTick = -1;
         }

         this.airborne = true;
         this.landedAt = 0L;
         if (!landing) {
            return null;
         }

         int tick = player.field_70173_aa;
         if (this.predictionTick != tick) {
            this.predictionTick = tick;
            this.predictedTicks = landingTicks(player);
         }

         return new IslandDebug.Snapshot(this.jumped ? 2 : 3, direction, this.predictedTicks);
      }
   }

   void reset() {
      this.airborne = false;
      this.jumped = false;
      this.landedAt = 0L;
      this.predictionTick = -1;
      this.predictedTicks = 0;
      this.lastHealth = -1.0F;
      this.hurtAt = 0L;
      this.hurtAmount = 0.0F;
      this.attackSeenTick = Hooks.lastAttackTargetTick;
      this.attackAt = 0L;
      this.attackName = "";
      this.attackDistance = 0.0F;
   }

   private void pollHurt(EntityPlayerSP player, long now) {
      float health = player.func_110143_aJ();
      if (this.lastHealth >= 0.0F && player.field_70173_aa > 1 && health < this.lastHealth - 0.05F) {
         this.hurtAmount = this.lastHealth - health;
         this.hurtAt = now;
      }

      this.lastHealth = health;
   }

   private void pollAttack(EntityPlayerSP player, long now) {
      int tick = Hooks.lastAttackTargetTick;
      if (tick >= 0 && tick != this.attackSeenTick) {
         this.attackSeenTick = tick;
         this.attackAt = now;
         Entity target = Hooks.lastAttackTarget;
         this.attackDistance = Hooks.lastAttackDistance;
         String name = target == null ? "" : target.func_70005_c_();
         this.attackName = name.length() > 14 ? name.substring(0, 14) : name;
      }
   }

   static int direction(float forward, float strafe) {
      if (Math.abs(forward) < 0.01F && Math.abs(strafe) < 0.01F) {
         return -1;
      }

      double angle = Math.toDegrees(Math.atan2(strafe, forward));
      return ((int)Math.round(angle / 45.0) % 8 + 8) % 8;
   }

   static int landingTicks(EntityPlayerSP player) {
      double support = supportY(player);
      if (Double.isNaN(support)) {
         return -1;
      }

      double y = player.func_174813_aQ().field_72338_b;
      double motionY = player.field_70181_x;

      for (int tick = 1; tick <= 400; tick++) {
         double next = y + motionY;
         motionY = (motionY - 0.08) * 0.98;
         if (next <= support + 1.0E-4) {
            return tick;
         }

         y = next;
      }

      return -1;
   }

   static double supportY(EntityPlayerSP player) {
      AxisAlignedBB box = player.func_174813_aQ();
      int minX = MathHelper.func_76128_c(box.field_72340_a + 1.0E-7);
      int maxX = MathHelper.func_76128_c(box.field_72336_d - 1.0E-7);
      int minZ = MathHelper.func_76128_c(box.field_72339_c + 1.0E-7);
      int maxZ = MathHelper.func_76128_c(box.field_72334_f - 1.0E-7);
      int top = MathHelper.func_76128_c(box.field_72338_b - 1.0E-4);
      int bottom = Math.max(0, top - 384);

      for (int y = top; y >= bottom; y--) {
         double highest = Double.NaN;

         for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
               BlockPos pos = new BlockPos(x, y, z);
               if (player.field_70170_p.func_175667_e(pos)) {
                  IBlockState state = player.field_70170_p.func_180495_p(pos);
                  Block block = state.func_177230_c();
                  AxisAlignedBB collision = block.func_180640_a(player.field_70170_p, pos, state);
                  if (collision != null
                     && !(collision.field_72337_e > box.field_72338_b + 1.0E-4)
                     && (Double.isNaN(highest) || collision.field_72337_e > highest)) {
                     highest = collision.field_72337_e;
                  }
               }
            }
         }

         if (!Double.isNaN(highest)) {
            return highest;
         }
      }

      return Double.NaN;
   }

   private static String oneDecimal(double value) {
      return String.valueOf(Math.round(value * 10.0) / 10.0);
   }

   static final class Snapshot {
      final int state;
      final int direction;
      final int ticks;
      private final String label;
      private final String badge;
      private final String arrow;

      Snapshot(int state, int direction, int ticks) {
         this.state = state;
         this.direction = direction;
         this.ticks = ticks;
         this.label = state == 2 ? "Jump" : (state == 3 ? "Fall" : "Walk");
         this.arrow = state == 1 && direction >= 0 ? IslandDebug.ARROWS[direction] : "";
         if (state != 2 && state != 3) {
            if (state == 0) {
               this.badge = "onGround";
            } else {
               this.badge = direction >= 0 ? IslandDebug.DIRECTIONS[direction] : "onGround";
            }
         } else {
            this.badge = ticks > 0 ? ticks + "t" : "—";
         }
      }

      Snapshot(String label, String badge) {
         this.state = 4;
         this.direction = -1;
         this.ticks = 0;
         this.label = label;
         this.badge = badge;
         this.arrow = "";
      }

      String label() {
         return this.label;
      }

      String badge() {
         return this.badge;
      }

      String arrow() {
         return this.arrow;
      }
   }
}
