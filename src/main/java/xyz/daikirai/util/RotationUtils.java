package xyz.daikirai.util;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.MathHelper;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import net.minecraft.util.MovingObjectPosition.MovingObjectType;
import xyz.daikirai.module.SettingsModule;

public final class RotationUtils {
   private static final Minecraft mc = Minecraft.func_71410_x();
   public static float lastYawStep;
   public static float lastPitchStep;

   private RotationUtils() {
   }

   public static double yawDifference(Entity entity, boolean server) {
      float f2 = yawTo(entity.field_70165_t, entity.field_70161_v);
      float f = server && RotationManager.rotating ? RotationManager.serverYaw : mc.field_71439_g.field_70177_z;
      return MathHelper.func_76138_g(f2 - f);
   }

   public static double absYawDifference(Entity entity, boolean server) {
      return Math.abs(yawDifference(entity, server));
   }

   public static float[] toEntityPredicted(Entity entity, int ticks) {
      if (entity == null) {
         return null;
      }

      if (ticks == 0) {
         return toEntity(entity);
      }

      double x = entity.field_70165_t;
      double y = entity.field_70163_u;
      double z = entity.field_70161_v;
      double dx = x - entity.field_70142_S;
      double dz = z - entity.field_70136_U;

      for (int i = 0; i < ticks; i++) {
         x += dx;
         z += dz;
      }

      double d7 = x - mc.field_71439_g.field_70165_t;
      double d;
      if (entity instanceof EntityLivingBase) {
         d = y + ((EntityLivingBase)entity).func_70047_e() * 0.9 - (mc.field_71439_g.field_70163_u + mc.field_71439_g.func_70047_e());
      } else {
         d = (entity.func_174813_aQ().field_72338_b + entity.func_174813_aQ().field_72337_e) / 2.0
            - (mc.field_71439_g.field_70163_u + mc.field_71439_g.func_70047_e());
      }

      double d8 = z - mc.field_71439_g.field_70161_v;
      double d9 = Math.sqrt(d7 * d7 + d8 * d8);
      float f = (float)(Math.atan2(d8, d7) * (float) (180.0 / Math.PI)) - 90.0F;
      float f2 = (float)(-(Math.atan2(d, d9) * (float) (180.0 / Math.PI)));
      return new float[]{
         mc.field_71439_g.field_70177_z + MathHelper.func_76142_g(f - mc.field_71439_g.field_70177_z),
         clampPitch(mc.field_71439_g.field_70125_A + MathHelper.func_76142_g(f2 - mc.field_71439_g.field_70125_A))
      };
   }

   public static float[] toBlockFixed(BlockPos pos, EnumFacing facing, float lastYaw, float lastPitch) {
      float[] r = toBlock(pos, facing);
      return fixSensitivity(r[0], r[1], lastYaw, lastPitch);
   }

   public static float clampPitch(float pitch) {
      return MathHelper.func_76131_a(pitch, -90.0F, 90.0F);
   }

   public static float[] toEntityFixed(Entity entity, float lastYaw, float lastPitch) {
      float[] r = toEntityBox(entity);
      return r == null ? null : fixSensitivity(r[0], r[1], lastYaw, lastPitch);
   }

   public static void setRotation(float yaw, float pitch) {
      mc.field_71439_g.field_70177_z = yaw;
      mc.field_71439_g.field_70125_A = pitch;
   }

   public static void setRotation(float[] rotations) {
      if (rotations != null) {
         setRotation(rotations[0], rotations[1]);
      }
   }

   public static float[] playerRotation() {
      return new float[]{mc.field_71439_g.field_70177_z, mc.field_71439_g.field_70125_A};
   }

   public static float[] currentRotation() {
      return RotationManager.rotating && RotationManager.wasRotating ? new float[]{RotationManager.serverYaw, RotationManager.serverPitch} : playerRotation();
   }

   public static float[] toBlock(BlockPos pos) {
      return toBlock(pos, null);
   }

   public static float[] toBlock(BlockPos pos, EnumFacing facing) {
      return toBlock(pos.func_177958_n(), pos.func_177956_o(), pos.func_177952_p(), facing);
   }

   public static float[] toBlock(double x, double y, double z, EnumFacing facing) {
      double d4 = x + 0.45 - mc.field_71439_g.field_70165_t;
      double d5 = y + 0.45 - (mc.field_71439_g.field_70163_u + mc.field_71439_g.func_70047_e());
      double d6 = z + 0.45 - mc.field_71439_g.field_70161_v;
      if (facing != null) {
         d4 += facing.func_176730_m().func_177958_n() * 0.5;
         d5 += facing.func_176730_m().func_177956_o() * 0.5;
         d6 += facing.func_176730_m().func_177952_p() * 0.5;
      }

      return fromDelta(d4, d5, d6);
   }

   public static float[] toPosition(double x, double y, double z) {
      return fromDelta(
         x - mc.field_71439_g.field_70165_t, y - (mc.field_71439_g.field_70163_u + mc.field_71439_g.func_70047_e()), z - mc.field_71439_g.field_70161_v
      );
   }

   public static float[] toPositionFixed(double x, double y, double z, float lastYaw, float lastPitch) {
      float[] r = toPosition(x, y, z);
      return fixSensitivity(r[0], r[1], lastYaw, lastPitch);
   }

   public static float[] toVec(Vec3 vec3) {
      double x = mc.field_71439_g.field_70165_t;
      double y = mc.field_71439_g.field_70163_u + mc.field_71439_g.func_70047_e();
      double z = mc.field_71439_g.field_70161_v;
      return vec3.field_72450_a == x && vec3.field_72448_b == y && vec3.field_72449_c == z
         ? playerRotation()
         : fromDelta(vec3.field_72450_a - x, vec3.field_72448_b - y, vec3.field_72449_c - z);
   }

   public static void faceEntityFixed(Entity entity) {
      if (entity != null) {
         setRotation(toEntityFixed(entity, RotationManager.lastYaw, RotationManager.lastPitch));
      }
   }

   public static void faceEntity(Entity entity) {
      if (entity != null) {
         setRotation(toEntity(entity));
      }
   }

   public static float[] fixSensitivity(float yaw, float pitch, float lastYaw, float lastPitch, boolean jitter) {
      float f5 = yaw - lastYaw;
      float f6 = Math.abs(f5);
      float f7 = pitch - lastPitch;
      float f8 = mc.field_71474_y.field_74341_c * 0.6F + 0.2F;
      double d = f8 * f8 * f8 * 1.2;
      float f9 = lastYawStep = (float)(Math.round(f5 / d) * d);
      float f10 = lastPitchStep = (float)(Math.round(f7 / d) * d);
      yaw = lastYaw + f9;
      pitch = lastPitch + f10;
      int n;
      if (jitter && f6 >= d && (n = (int)SettingsModule.jitterYaw.getInput()) > 0) {
         int n2 = MathUtils.randomInt(-n, n);
         yaw += (float)(n2 * d);
      }

      return new float[]{yaw, clampPitch(pitch)};
   }

   public static float[] fixSensitivity(float yaw, float pitch, float lastYaw, float lastPitch) {
      return fixSensitivity(yaw, pitch, lastYaw, lastPitch, true);
   }

   public static float yawTo(double x, double z) {
      return yawBetween(mc.field_71439_g.field_70165_t, mc.field_71439_g.field_70161_v, x, z);
   }

   public static float yawBetween(double fromX, double fromZ, double toX, double toZ) {
      double d7 = Math.atan2(toX - fromX, toZ - fromZ) * (float) (180.0 / Math.PI);
      return (float)(-d7);
   }

   public static float[] toEntity(Entity entity) {
      return toEntityBox(entity);
   }

   public static float randomOffset() {
      return (float)(Math.random() - 0.5);
   }

   public static double inputAngle() {
      double d = Math.toDegrees(Math.atan2(PlayerUtils.strafeInput(), -PlayerUtils.forwardInput()));
      return (d + 360.0) % 360.0;
   }

   public static double inputAngleSigned() {
      double d = Math.toDegrees(Math.atan2(-PlayerUtils.strafeInput(), PlayerUtils.forwardInput()));
      return d == 0.0 ? 0.0 : d;
   }

   public static float[] fromDelta(double dx, double dy, double dz) {
      double d4 = Math.sqrt(dx * dx + dz * dz);
      float f = (float)(Math.atan2(dz, dx) * (float) (180.0 / Math.PI)) - 90.0F;
      float f2 = (float)(-(Math.atan2(dy, d4) * (float) (180.0 / Math.PI)));
      float[] current = currentRotation();
      f = current[0] + MathHelper.func_76142_g(f - current[0]);
      f2 = clampPitch(current[1] + MathHelper.func_76142_g(f2 - current[1]));
      return new float[]{f, f2};
   }

   public static Vec3 getVectorForRotation(float yaw, float pitch) {
      float var6;
      float f3 = MathHelper.func_76134_b((var6 = yaw * (float) (-Math.PI / 180.0)) - (float) Math.PI);
      float f4 = MathHelper.func_76126_a(var6 - (float) Math.PI);
      float var7;
      float f5 = -MathHelper.func_76134_b(var7 = pitch * (float) (-Math.PI / 180.0));
      float f6 = MathHelper.func_76126_a(var7);
      return new Vec3(f4 * f5, f6, f3 * f5);
   }

   public static Vec3 lookVector() {
      return getVectorForRotation(mc.field_71439_g.field_70177_z, mc.field_71439_g.field_70125_A);
   }

   public static float[] toEntityBox(Entity entity) {
      return entity == null ? null : toBox(entity, entity.func_174813_aQ());
   }

   public static float[] toBox(Entity entity, AxisAlignedBB box) {
      if (entity == null) {
         return null;
      }

      float f = entity.func_70111_Y();
      Vec3 eyes;
      if ((box = box.func_72314_b(f, f, f)).func_72318_a(eyes = mc.field_71439_g.func_174824_e(1.0F))) {
         return new float[]{mc.field_71439_g.field_70177_z, mc.field_71439_g.field_70125_A};
      }

      Vec3 p = aimPoint(eyes, box);
      return fromDelta(p.field_72450_a - eyes.field_72450_a, p.field_72448_b - eyes.field_72448_b, p.field_72449_c - eyes.field_72449_c);
   }

   public static Vec3 aimPoint(Vec3 eyes, AxisAlignedBB box) {
      double d = SettingsModule.aimClosestPoint.getInput();
      double cx = (box.field_72340_a + box.field_72336_d) / 2.0;
      double cy = box.field_72338_b + (box.field_72337_e - box.field_72338_b) * 0.825;
      double cz = (box.field_72339_c + box.field_72334_f) / 2.0;
      if (d <= 0.0) {
         return new Vec3(cx, cy, cz);
      }

      if (SettingsModule.aimClosestPoint.isAtMin()) {
         return new Vec3(cx, cy, cz);
      }

      double d5 = 0.03;
      double px = MathHelper.func_151237_a(eyes.field_72450_a, box.field_72340_a + d5, box.field_72336_d - d5);
      double py = MathHelper.func_151237_a(eyes.field_72448_b, box.field_72338_b + d5, box.field_72337_e - d5);
      double pz = MathHelper.func_151237_a(eyes.field_72449_c, box.field_72339_c + d5, box.field_72334_f - d5);
      if (d >= 100.0) {
         return new Vec3(px, py, pz);
      }

      double t = d / 100.0;
      return new Vec3(cx + (px - cx) * t, cy + (py - cy) * t, cz + (pz - cz) * t);
   }

   public static Vec3 visiblePoint(Entity entity) {
      Vec3 eyes = mc.field_71439_g.func_174824_e(1.0F);
      float f = entity.func_70111_Y();
      AxisAlignedBB box = entity.func_174813_aQ().func_72314_b(f, f, f);
      if (box.func_72318_a(eyes)) {
         return eyes;
      }

      Vec3 p = aimPoint(eyes, box);
      return WorldUtils.clearLine(eyes, p) ? p : fallbackPoint(entity, eyes);
   }

   public static Vec3 fallbackPoint(Entity entity, Vec3 eyes) {
      double x = entity.field_70165_t;
      double y = entity.field_70163_u;
      double z = entity.field_70161_v;
      double eye = entity.func_70047_e();
      double h1 = eye - 0.2;
      double h2 = eye - 0.9;
      double h3 = eye - 1.5;
      double o = 0.28;
      Vec3[] points = new Vec3[]{
         new Vec3(x, y + (eye + 0.2), z),
         new Vec3(x, y + (eye - 0.6), z),
         new Vec3(x, y + h2, z),
         new Vec3(x, y + (eye - 1.2), z),
         new Vec3(x, y + h3, z),
         new Vec3(x + o, y + h1, z + o),
         new Vec3(x + o, y + h1, z - o),
         new Vec3(x - o, y + h1, z + o),
         new Vec3(x - o, y + h1, z - o),
         new Vec3(x + o, y + h2, z + o),
         new Vec3(x + o, y + h2, z - o),
         new Vec3(x - o, y + h2, z + o),
         new Vec3(x - o, y + h2, z - o),
         new Vec3(x + o, y + h3, z + o),
         new Vec3(x + o, y + h3, z - o),
         new Vec3(x - o, y + h3, z + o),
         new Vec3(x - o, y + h3, z - o)
      };

      for (Vec3 p : points) {
         if (WorldUtils.clearLine(eyes, p)) {
            return p;
         }
      }

      return null;
   }

   public static boolean canSee(Entity entity) {
      Vec3 eyes = mc.field_71439_g.func_174824_e(1.0F);
      double x = entity.field_70165_t;
      double y = entity.field_70163_u;
      double z = entity.field_70161_v;
      double h = entity.func_70047_e() - 0.2;
      if (WorldUtils.clearLine(eyes, new Vec3(x + 0.3, y + h, z))) {
         return true;
      }

      if (WorldUtils.clearLine(eyes, new Vec3(x - 0.3, y + h, z))) {
         return true;
      }

      if (WorldUtils.clearLine(eyes, new Vec3(x, y + h, z + 0.3))) {
         return true;
      }

      if (WorldUtils.clearLine(eyes, new Vec3(x, y + h, z - 0.3))) {
         return true;
      }

      for (double d = entity.func_70047_e() + 0.2; d > 0.0; d -= 0.2) {
         if (WorldUtils.clearLine(eyes, new Vec3(x, y + d, z))) {
            return true;
         }
      }

      return false;
   }

   public static float[] searchBlockRotation(BlockPos pos, EnumFacing facing, float offset, RotationUtils.Precision precision, float airYaw, boolean playerYaw) {
      float bestYaw = 0.0F;
      float bestPitch = 0.0F;
      float base = playerYaw ? mc.field_71439_g.field_70177_z : (mc.field_71439_g.field_70122_E ? PlayerUtils.movementAngle() : airYaw);
      float from = base + offset;
      float to = base + 170.0F;
      float reach = mc.field_71442_b.func_78757_d();
      float best = 360.0F;
      float yaw = from;

      while (yaw <= to) {
         float y = (float)(yaw + (Math.random() - 0.5));

         for (float pitch = 90.0F; pitch > 30.0F; pitch -= precision.getOffsetPitch(pitch)) {
            float p = MathHelper.func_76131_a((float)(pitch + (Math.random() - 0.5)), -90.0F, 90.0F);
            MovingObjectPosition hit = WorldUtils.rayTraceBlocks(reach, y, p);
            float diff;
            BlockPos hitPos;
            if (hit != null
               && hit.field_72313_a == MovingObjectType.BLOCK
               && (facing == null || hit.field_178784_b == facing)
               && BlockUtils.samePos(hitPos = hit.func_178782_a(), pos)
               && awayFromEdge((float)(hit.field_72307_f.field_72448_b - hitPos.func_177956_o()))
               && awayFromEdge((float)(hit.field_72307_f.field_72450_a - hitPos.func_177958_n()))
               && awayFromEdge((float)(hit.field_72307_f.field_72449_c - hitPos.func_177952_p()))
               && (diff = Math.abs(base - y)) < best) {
               best = diff;
               bestYaw = y;
               bestPitch = p;
            }
         }

         yaw += precision.getOffsetYaw();
      }

      if (best == 360.0F) {
         return null;
      } else {
         return playerYaw && best > 70.0F ? null : new float[]{bestYaw, bestPitch};
      }
   }

   public static boolean awayFromEdge(float f) {
      return f == 0.0F || f == 1.0F || f > 0.06 && f < 0.94;
   }

   public static RotationUtils.AimPoint aimAtFace(BlockPos pos, EnumFacing facing) {
      double reach = mc.field_71442_b.func_78757_d();

      for (Vec3 p : facePoints(pos, facing)) {
         float[] r = toPosition(p.field_72450_a, p.field_72448_b, p.field_72449_c);
         if (PlayerUtils.rayTraceBlock(pos, facing, reach, r[0], r[1]) != null) {
            return new RotationUtils.AimPoint(r[0], r[1], p);
         }
      }

      return null;
   }

   public static List<Vec3> facePoints(BlockPos pos, EnumFacing facing) {
      ArrayList<Vec3> list = new ArrayList<>(33);
      double x = pos.func_177958_n() + 0.5 + 0.5 * facing.func_82601_c();
      double y = pos.func_177956_o() + 0.5 + 0.5 * facing.func_96559_d();
      double z = pos.func_177952_p() + 0.5 + 0.5 * facing.func_82599_e();
      RotationUtils.Axis a;
      RotationUtils.Axis b;
      if (Math.abs(facing.func_96559_d()) == 1) {
         a = RotationUtils.Axis.X;
         b = RotationUtils.Axis.Z;
      } else if (Math.abs(facing.func_82599_e()) == 1) {
         a = RotationUtils.Axis.X;
         b = RotationUtils.Axis.Y;
      } else {
         a = RotationUtils.Axis.Z;
         b = RotationUtils.Axis.Y;
      }

      double step = 0.245;
      list.add(jitter(x, y, z));

      for (int i = 1; i <= 2; i++) {
         list.add(offset(x, y, z, a, i * step, b, 0.0));
         list.add(offset(x, y, z, a, -i * step, b, 0.0));
         list.add(offset(x, y, z, a, 0.0, b, i * step));
         list.add(offset(x, y, z, a, 0.0, b, -i * step));

         for (int j = -i; j <= i; j++) {
            for (int k = -i; k <= i; k++) {
               int aj = Math.abs(j);
               int ak;
               if (Math.max(aj, ak = Math.abs(k)) == i && (j != 0 || ak != i) && (k != 0 || aj != i)) {
                  list.add(offset(x, y, z, a, j * step, b, k * step));
               }
            }
         }
      }

      return list;
   }

   private static Vec3 jitter(double x, double y, double z) {
      double d6 = 0.04;
      double d7 = 0.01;
      if (x % 1.0 != 0.0) {
         double var14;
         double lo = Math.floor(var14 = x + MathUtils.randomBetween(-d6, d6));
         double hi = Math.ceil(var14);
         x = Math.max(lo + d7, Math.min(hi - d7, var14));
      }

      if (y % 1.0 != 0.0) {
         double var15;
         double lo = Math.floor(var15 = y + MathUtils.randomBetween(-d6, d6));
         double hi = Math.ceil(var15);
         y = Math.max(lo + d7, Math.min(hi - d7, var15));
      }

      if (z % 1.0 != 0.0) {
         double var16;
         double lo = Math.floor(var16 = z + MathUtils.randomBetween(-d6, d6));
         double hi = Math.ceil(var16);
         z = Math.max(lo + d7, Math.min(hi - d7, var16));
      }

      return new Vec3(x, y, z);
   }

   private static Vec3 offset(double x, double y, double z, RotationUtils.Axis a, double da, RotationUtils.Axis b, double db) {
      if (a == RotationUtils.Axis.X) {
         x += da;
      } else if (a == RotationUtils.Axis.Y) {
         y += da;
      } else {
         z += da;
      }

      if (b == RotationUtils.Axis.X) {
         x += db;
      } else if (b == RotationUtils.Axis.Y) {
         y += db;
      } else {
         z += db;
      }

      return jitter(x, y, z);
   }

   public static float yawToPoint(double x, double z) {
      double d5 = Math.atan2(x - mc.field_71439_g.field_70165_t, z - mc.field_71439_g.field_70161_v) * (float) (180.0 / Math.PI);
      return (float)(d5 * -1.0);
   }

   public static double yawOffset(Entity entity) {
      return ((mc.field_71439_g.field_70177_z - yawToPoint(entity.field_70165_t, entity.field_70161_v)) % 360.0F + 540.0F) % 360.0F - 180.0F;
   }

   public static float[] toEntityLow(Entity entity) {
      if (entity == null) {
         return null;
      }

      double d2 = entity.field_70165_t - mc.field_71439_g.field_70165_t;
      double d;
      if (entity instanceof EntityLivingBase) {
         EntityLivingBase e = (EntityLivingBase)entity;
         d = e.field_70163_u + e.func_70047_e() * 0.9 - (mc.field_71439_g.field_70163_u + mc.field_71439_g.func_70047_e());
      } else {
         d = (entity.func_174813_aQ().field_72338_b + entity.func_174813_aQ().field_72337_e) / 2.0
            - (mc.field_71439_g.field_70163_u + mc.field_71439_g.func_70047_e());
      }

      double d3 = entity.field_70161_v - mc.field_71439_g.field_70161_v;
      double d4 = Math.sqrt(d2 * d2 + d3 * d3);
      float f = (float)(Math.atan2(d3, d2) * (float) (180.0 / Math.PI)) - 90.0F;
      float f2 = (float)(-(Math.atan2(d, d4) * (float) (180.0 / Math.PI)));
      return new float[]{
         mc.field_71439_g.field_70177_z + MathHelper.func_76142_g(f - mc.field_71439_g.field_70177_z),
         mc.field_71439_g.field_70125_A + MathHelper.func_76142_g(f2 - mc.field_71439_g.field_70125_A) + 4.0F
      };
   }

   public static float[] toBlockRaw(BlockPos pos) {
      double d = pos.func_177958_n() + 0.45 - mc.field_71439_g.field_70165_t;
      double d2 = pos.func_177956_o() + 0.45 - (mc.field_71439_g.field_70163_u + mc.field_71439_g.func_70047_e());
      double d3 = pos.func_177952_p() + 0.45 - mc.field_71439_g.field_70161_v;
      double d4 = Math.sqrt(d * d + d3 * d3);
      float f = (float)(Math.atan2(d3, d) * (float) (180.0 / Math.PI)) - 90.0F;
      float f2 = (float)(-(Math.atan2(d2, d4) * (float) (180.0 / Math.PI)));
      return new float[]{
         mc.field_71439_g.field_70177_z + MathHelper.func_76142_g(f - mc.field_71439_g.field_70177_z),
         mc.field_71439_g.field_70125_A + MathHelper.func_76142_g(f2 - mc.field_71439_g.field_70125_A)
      };
   }

   public static final class AimPoint {
      public final float yaw;
      public final float pitch;
      public final Vec3 point;

      public AimPoint(float yaw, float pitch, Vec3 point) {
         this.yaw = yaw;
         this.pitch = pitch;
         this.point = point;
      }
   }

   private enum Axis {
      X,
      Y,
      Z;
   }

   public enum Precision {
      Low(40.0F),
      Medium(20.0F),
      High(5.0F),
      Very_high(1.5F);

      public final float offsetYaw;

      Precision(float offsetYaw) {
         this.offsetYaw = offsetYaw;
      }

      public float getOffsetYaw() {
         return this.offsetYaw;
      }

      public float getOffsetPitch(float pitch) {
         if (pitch > 75.0F) {
            return 1.0F;
         } else {
            return pitch > 60.0F ? 2.0F : 5.0F;
         }
      }
   }
}
