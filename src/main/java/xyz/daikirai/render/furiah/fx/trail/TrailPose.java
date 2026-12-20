package xyz.daikirai.render.furiah.fx.trail;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.EnumAction;
import net.minecraft.util.MathHelper;

public final class TrailPose {
   public double x;
   public double y;
   public double z;
   public float bodyYaw;
   public boolean sneaking;
   public boolean riding;
   public boolean other;
   public float limbSwing;
   public float limbAmount;
   public float swing;
   public float pitch;
   public float age;
   public int held;

   public TrailPose from(EntityLivingBase e, float partialTicks, boolean other) {
      this.x = e.field_70142_S + (e.field_70165_t - e.field_70142_S) * partialTicks;
      this.y = e.field_70137_T + (e.field_70163_u - e.field_70137_T) * partialTicks;
      this.z = e.field_70136_U + (e.field_70161_v - e.field_70136_U) * partialTicks;
      this.bodyYaw = lerpAngle(e.field_70760_ar, e.field_70761_aq, partialTicks);
      this.sneaking = e.func_70093_af();
      this.riding = e.func_70115_ae();
      this.other = other;
      this.limbAmount = e.field_70722_aY + (e.field_70721_aZ - e.field_70722_aY) * partialTicks;
      this.limbSwing = e.field_70754_ba - e.field_70721_aZ * (1.0F - partialTicks);
      if (this.limbAmount > 1.0F) {
         this.limbAmount = 1.0F;
      }

      this.swing = e.func_70678_g(partialTicks);
      this.pitch = e.field_70127_C + (e.field_70125_A - e.field_70127_C) * partialTicks;
      this.age = e.field_70173_aa + partialTicks;
      this.held = 0;
      if (e.func_70694_bm() != null) {
         this.held = 1;
         if (e instanceof EntityPlayer && ((EntityPlayer)e).func_71052_bv() > 0 && e.func_70694_bm().func_77975_n() == EnumAction.BLOCK) {
            this.held = 3;
         }
      }

      return this;
   }

   private static float lerpAngle(float from, float to, float t) {
      float d = MathHelper.func_76142_g(to - from);
      return from + d * t;
   }

   public float armAngle(boolean right) {
      float a = MathHelper.func_76134_b(this.limbSwing * 0.6662F + (right ? (float) Math.PI : 0.0F)) * this.limbAmount;
      if (this.riding) {
         a -= (float) (Math.PI / 5);
      }

      if (right && this.held != 0) {
         a = a * 0.5F - (float) (Math.PI / 10) * this.held;
      }

      if (right && this.swing > 0.0F) {
         float f = 1.0F - this.swing;
         f *= f;
         f *= f;
         f = 1.0F - f;
         float f2 = MathHelper.func_76126_a(f * (float) Math.PI);
         float f3 = MathHelper.func_76126_a(this.swing * (float) Math.PI) * -((float)Math.toRadians(this.pitch) - 0.7F) * 0.75F;
         a -= f2 * 1.2F + f3;
      }

      if (this.sneaking) {
         a += 0.4F;
      }

      float idle = MathHelper.func_76126_a(this.age * 0.067F) * 0.05F;
      return right ? a + idle : a - idle;
   }

   public float legAngle(boolean right) {
      return this.riding
         ? (float) (-Math.PI * 2.0 / 5.0)
         : MathHelper.func_76134_b(this.limbSwing * 0.6662F + (right ? 0.0F : (float) Math.PI)) * 1.4F * this.limbAmount;
   }
}
