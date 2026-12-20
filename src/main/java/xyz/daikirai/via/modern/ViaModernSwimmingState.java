package xyz.daikirai.via.modern;

import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.potion.Potion;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.BlockPos;

public final class ViaModernSwimmingState {
   public static final int STANDING = 0;
   public static final int CROUCHING = 1;
   public static final int SWIMMING = 2;
   public static final int FALL_FLYING = 3;

   private ViaModernSwimmingState() {
   }

   private static ViaModernSwimmingAccess.State state(EntityPlayer player) {
      return player instanceof ViaModernSwimmingAccess ? ((ViaModernSwimmingAccess)player).boop$swimmingState() : null;
   }

   private static boolean enabled(EntityPlayer player) {
      return ViaHooks.nativeModernTerrainPhysics(player) && !player.func_70608_bn() && !player.field_70128_L;
   }

   private static boolean prepare(EntityPlayer player, ViaModernSwimmingAccess.State state) {
      if (state == null) {
         return false;
      }

      if (!enabled(player)) {
         clear(player, state);
         return false;
      }

      if (state.world != player.field_70170_p) {
         clear(player, state);
         state.world = player.field_70170_p;
      }

      if (!state.managed) {
         state.nativeWidth = player.field_70130_N;
         state.nativeHeight = player.field_70131_O;
         state.managed = true;
         state.pose = 0;
      }

      return true;
   }

   private static void clear(EntityPlayer player, ViaModernSwimmingAccess.State state) {
      if (state.managed && player.field_70131_O == height(state.pose) && player.field_70130_N == 0.6F) {
         resize(player, state.nativeWidth, state.nativeHeight);
      }

      state.world = null;
      state.managed = false;
      state.swimming = false;
      state.eyeInWater = false;
      state.underwater = false;
      state.slowInput = false;
      state.pose = 0;
   }

   public static void beginTick(EntityPlayer player) {
      ViaModernSwimmingAccess.State state = state(player);
      if (prepare(player, state)) {
         state.underwater = state.eyeInWater;
      }
   }

   public static void afterWaterUpdate(EntityPlayer player) {
      ViaModernSwimmingAccess.State state = state(player);
      if (prepare(player, state)) {
         state.eyeInWater = ViaModernWaterState.eyeInWater(player);
         state.swimming = nextSwimming(
            state.swimming,
            player.func_70051_ag(),
            player.func_70090_H(),
            state.underwater,
            ViaModernWaterState.waterAt(player.field_70170_p, new BlockPos(player.field_70165_t, player.field_70163_u, player.field_70161_v))
         );
      }
   }

   public static boolean nextSwimming(boolean swimming, boolean sprinting, boolean water, boolean underwater, boolean waterAtFeet) {
      return sprinting && (swimming ? water : underwater && waterAtFeet);
   }

   public static void prepareInput(EntityPlayerSP player) {
      ViaModernSwimmingAccess.State state = state(player);
      if (prepare(player, state)) {
         boolean crouching = !state.swimming && !ViaElytraState.flying(player) && fits(player, 1) && (player.field_71158_b.field_78899_d || !fits(player, 0));
         state.slowInput = crouching || state.pose == 2 && !player.func_70090_H();
      }
   }

   public static Boolean slowInput(EntityPlayer player) {
      ViaModernSwimmingAccess.State state = state(player);
      return state != null && state.managed && enabled(player) ? state.slowInput : null;
   }

   public static boolean swimming(EntityPlayer player) {
      ViaModernSwimmingAccess.State state = state(player);
      return state != null && state.managed && enabled(player) && state.swimming;
   }

   public static boolean allowSprintStart(EntityPlayerSP player) {
      ViaModernSwimmingAccess.State state = state(player);
      return state == null || !state.managed || !enabled(player) || !player.func_70090_H() || state.underwater;
   }

   public static boolean doubleTapGround(EntityPlayerSP player) {
      ViaModernSwimmingAccess.State state = state(player);
      return player.field_70122_E || state != null && state.managed && enabled(player) && player.func_70090_H() && state.underwater;
   }

   public static boolean shouldStopSwimSprinting(EntityPlayerSP player) {
      return player.func_70644_a(Potion.field_76440_q)
         || player.func_71024_bL().func_75116_a() <= 6 && !player.field_71075_bZ.field_75101_c
         || !player.func_70090_H()
         || !(player.field_71158_b.field_78900_b > 1.0E-5F) && !player.field_70122_E && !player.field_71158_b.field_78899_d;
   }

   public static void beforeTravel(EntityPlayer player, boolean jumping) {
      if (swimming(player)) {
         double lookY = lookY(player.field_70125_A);
         boolean fluidAbove = ViaModernWaterState.fluidAt(
            player.field_70170_p, new BlockPos(player.field_70165_t, player.field_70163_u + 1.0 - 0.1, player.field_70161_v)
         );
         player.field_70181_x = steerY(player.field_70181_x, lookY, jumping, fluidAbove);
      }
   }

   public static double steerY(double y, double lookY, boolean jumping, boolean fluidAbove) {
      return lookY > 0.0 && !jumping && !fluidAbove ? y : y + (lookY - y) * (lookY < -0.2 ? 0.085 : 0.06);
   }

   public static double lookY(float pitch) {
      float radians = pitch * (float) (Math.PI / 180.0);
      int index = (int)((long)(radians * 10430.378350470453) & 65535L);
      return -((float)Math.sin(index / 10430.378350470453));
   }

   public static void endTick(EntityPlayer player) {
      ViaModernSwimmingAccess.State state = state(player);
      if (prepare(player, state) && fits(player, 2)) {
         boolean elytra = ViaElytraState.flying(player);
         int desired = elytra ? 3 : (state.swimming ? 2 : (player.func_70093_af() ? 1 : 0));
         state.pose = !elytra && !fits(player, desired) ? (fits(player, 1) ? 1 : 2) : desired;
         resize(player, 0.6F, height(state.pose));
      }
   }

   public static int choosePose(int desired, boolean desiredFits, boolean crouchingFits) {
      return desiredFits ? desired : (crouchingFits ? 1 : 2);
   }

   public static float height(int pose) {
      return pose != 2 && pose != 3 ? (pose == 1 ? 1.5F : 1.8F) : 0.6F;
   }

   public static float poseEyeHeight(int pose) {
      return pose != 2 && pose != 3 ? (pose == 1 ? 1.27F : 1.62F) : 0.4F;
   }

   public static float eyeHeight(EntityPlayer player) {
      ViaModernSwimmingAccess.State state = state(player);
      return state != null && state.managed && enabled(player) ? poseEyeHeight(state.pose) : Float.NaN;
   }

   public static boolean fits(EntityPlayer player, int pose) {
      double half = 0.3F;
      AxisAlignedBB box = new AxisAlignedBB(
            player.field_70165_t - half,
            player.field_70163_u,
            player.field_70161_v - half,
            player.field_70165_t + half,
            player.field_70163_u + height(pose),
            player.field_70161_v + half
         )
         .func_72331_e(1.0E-7, 1.0E-7, 1.0E-7);
      return player.field_70170_p.func_72945_a(player, box).isEmpty();
   }

   private static void resize(EntityPlayer player, float width, float height) {
      if (player.field_70130_N != width || player.field_70131_O != height) {
         player.field_70130_N = width;
         player.field_70131_O = height;
         double half = width / 2.0;
         player.func_174826_a(
            new AxisAlignedBB(
               player.field_70165_t - half,
               player.field_70163_u,
               player.field_70161_v - half,
               player.field_70165_t + half,
               player.field_70163_u + height,
               player.field_70161_v + half
            )
         );
      }
   }
}
