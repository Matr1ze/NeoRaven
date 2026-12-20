package xyz.daikirai.render.furiah.fx;

import net.minecraft.entity.Entity;
import net.minecraft.world.World;

public final class Anchor {
   private Entity entity;
   private final boolean follow;
   public final double offX;
   public final double offY;
   public final double offZ;
   private double feetX;
   private double feetY;
   private double feetZ;
   private double prevX;
   private double prevY;
   private double prevZ;
   private boolean first = true;
   public double x;
   public double y;
   public double z;
   public double dx;
   public double dy;
   public double dz;
   public long frame = -1L;

   private Anchor(Entity entity, boolean follow, double feetX, double feetY, double feetZ, double offX, double offY, double offZ) {
      this.entity = entity;
      this.follow = follow;
      this.feetX = feetX;
      this.feetY = feetY;
      this.feetZ = feetZ;
      this.offX = offX;
      this.offY = offY;
      this.offZ = offZ;
      this.x = feetX + offX;
      this.y = feetY + offY;
      this.z = feetZ + offZ;
   }

   public static Anchor world(double x, double y, double z) {
      return new Anchor(null, false, x, y, z, 0.0, 0.0, 0.0);
   }

   public static Anchor fixed(double feetX, double feetY, double feetZ, double offX, double offY, double offZ) {
      return new Anchor(null, false, feetX, feetY, feetZ, offX, offY, offZ);
   }

   public static Anchor entity(Entity e, double offX, double offY, double offZ, boolean follow, float partialTicks) {
      double fx = e.field_70142_S + (e.field_70165_t - e.field_70142_S) * partialTicks;
      double fy = e.field_70137_T + (e.field_70163_u - e.field_70137_T) * partialTicks;
      double fz = e.field_70136_U + (e.field_70161_v - e.field_70136_U) * partialTicks;
      return new Anchor(e, follow, fx, fy, fz, offX, offY, offZ);
   }

   public void update(float partialTicks, World world) {
      if (this.entity != null) {
         boolean gone = this.entity.field_70128_L
            || world == null
            || this.entity.field_70170_p != world
            || world.func_73045_a(this.entity.func_145782_y()) != this.entity;
         if (gone) {
            this.entity = null;
         } else if (this.follow) {
            this.feetX = this.entity.field_70142_S + (this.entity.field_70165_t - this.entity.field_70142_S) * partialTicks;
            this.feetY = this.entity.field_70137_T + (this.entity.field_70163_u - this.entity.field_70137_T) * partialTicks;
            this.feetZ = this.entity.field_70136_U + (this.entity.field_70161_v - this.entity.field_70136_U) * partialTicks;
         }
      }

      this.x = this.feetX + this.offX;
      this.y = this.feetY + this.offY;
      this.z = this.feetZ + this.offZ;
      if (this.first) {
         this.prevX = this.x;
         this.prevY = this.y;
         this.prevZ = this.z;
         this.first = false;
      }

      this.dx = this.x - this.prevX;
      this.dy = this.y - this.prevY;
      this.dz = this.z - this.prevZ;
      this.prevX = this.x;
      this.prevY = this.y;
      this.prevZ = this.z;
      this.frame = FxFrame.currentFrame();
   }

   public Entity entity() {
      return this.entity;
   }

   public double feetX() {
      return this.feetX;
   }

   public double feetY() {
      return this.feetY;
   }

   public double feetZ() {
      return this.feetZ;
   }
}
