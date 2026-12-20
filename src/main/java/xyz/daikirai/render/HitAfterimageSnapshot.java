package xyz.daikirai.render;

import net.minecraft.client.Minecraft;
import net.minecraft.entity.EntityLivingBase;

public final class HitAfterimageSnapshot {
   public final EntityLivingBase entity;
   public final double x;
   public final double y;
   public final double z;
   public final float bodyYaw;
   public final float headYaw;
   public final float pitch;
   public final float limbSwing;
   public final float limbAmount;
   public final float age;
   public final float swing;
   public final boolean sneaking;
   public final boolean riding;
   public final boolean child;
   public final boolean localPlayer;
   public final long time;

   public HitAfterimageSnapshot(EntityLivingBase entity, long time) {
      this.entity = entity;
      this.localPlayer = entity == Minecraft.func_71410_x().field_71439_g;
      this.x = entity.field_70165_t;
      this.y = entity.field_70163_u;
      this.z = entity.field_70161_v;
      this.bodyYaw = entity.field_70761_aq;
      this.headYaw = entity.field_70759_as;
      this.pitch = entity.field_70125_A;
      this.limbSwing = entity.field_70754_ba;
      this.limbAmount = entity.field_70721_aZ;
      this.age = entity.field_70173_aa;
      this.swing = entity.func_70678_g(1.0F);
      this.sneaking = entity.func_70093_af();
      this.riding = entity.func_70115_ae();
      this.child = entity.func_70631_g_();
      this.time = time;
   }

   public float alpha(long now, long lifetime) {
      return Math.max(0.0F, Math.min(1.0F, 1.0F - (float)(now - this.time) / (float)Math.max(1L, lifetime)));
   }
}
