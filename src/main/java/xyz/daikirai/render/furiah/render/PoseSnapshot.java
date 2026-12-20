package xyz.daikirai.render.furiah.render;

import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.EnumAction;
import net.minecraft.item.ItemStack;

public final class PoseSnapshot {
   public static final PoseSnapshot PREVIEW_MANNEQUIN = new PoseSnapshot().mannequin(0.0F, false, 0.0);
   public double x;
   public double y;
   public double z;
   public float bodyYaw;
   public float netHeadYaw;
   public float headPitch;
   public float limbSwing;
   public float limbSwingAmount;
   public float swingProgress;
   public float ageInTicks;
   public float deathAngle;
   public boolean sneaking;
   public boolean slim;
   public boolean aimedBow;
   public int heldItemRight;
   public float scale = 0.9375F;
   public boolean valid;

   public PoseSnapshot capture(EntityLivingBase e, float pt) {
      this.x = e.field_70142_S + (e.field_70165_t - e.field_70142_S) * pt;
      this.y = e.field_70137_T + (e.field_70163_u - e.field_70137_T) * pt;
      this.z = e.field_70136_U + (e.field_70161_v - e.field_70136_U) * pt;
      this.bodyYaw = interpolateRotation(e.field_70760_ar, e.field_70761_aq, pt);
      float headYaw = interpolateRotation(e.field_70758_at, e.field_70759_as, pt);
      this.netHeadYaw = headYaw - this.bodyYaw;
      this.headPitch = e.field_70127_C + (e.field_70125_A - e.field_70127_C) * pt;
      this.ageInTicks = e.field_70173_aa + pt;
      this.limbSwingAmount = Math.min(1.0F, e.field_70722_aY + (e.field_70721_aZ - e.field_70722_aY) * pt);
      this.limbSwing = e.field_70754_ba - e.field_70721_aZ * (1.0F - pt);
      this.swingProgress = e.func_70678_g(pt);
      this.sneaking = e.func_70093_af();
      if (e.field_70725_aQ > 0) {
         float f = (float)Math.sqrt((e.field_70725_aQ + pt - 1.0F) / 20.0F * 1.6F);
         this.deathAngle = Math.min(1.0F, f) * 90.0F;
      } else {
         this.deathAngle = 0.0F;
      }

      this.slim = e instanceof AbstractClientPlayer && "slim".equals(((AbstractClientPlayer)e).func_175154_l());
      this.heldItemRight = 0;
      this.aimedBow = false;
      if (e instanceof EntityPlayer) {
         EntityPlayer p = (EntityPlayer)e;
         ItemStack held = p.field_71071_by.func_70448_g();
         int n = this.heldItemRight = held == null ? 0 : 1;
         if (held != null && p.func_71052_bv() > 0) {
            EnumAction action = held.func_77975_n();
            if (action == EnumAction.BLOCK) {
               this.heldItemRight = 3;
            } else if (action == EnumAction.BOW) {
               this.aimedBow = true;
            }
         }

         if (this.sneaking && !(e instanceof EntityPlayerSP)) {
            this.y -= 0.125;
         }
      } else {
         ItemStack heldx = e.func_70694_bm();
         this.heldItemRight = heldx == null ? 0 : 1;
      }

      this.scale = 0.9375F;
      this.valid = true;
      return this;
   }

   public PoseSnapshot mannequin(float ageInTicks, boolean slim, double feetY) {
      this.x = 0.0;
      this.y = feetY;
      this.z = 0.0;
      this.bodyYaw = 0.0F;
      this.netHeadYaw = 0.0F;
      this.headPitch = 0.0F;
      this.ageInTicks = ageInTicks;
      this.limbSwing = 0.0F;
      this.limbSwingAmount = 0.0F;
      this.swingProgress = 0.0F;
      this.sneaking = false;
      this.deathAngle = 0.0F;
      this.slim = slim;
      this.heldItemRight = 0;
      this.aimedBow = false;
      this.scale = 0.9375F;
      this.valid = true;
      return this;
   }

   public PoseSnapshot copy(PoseSnapshot o) {
      this.x = o.x;
      this.y = o.y;
      this.z = o.z;
      this.bodyYaw = o.bodyYaw;
      this.netHeadYaw = o.netHeadYaw;
      this.headPitch = o.headPitch;
      this.limbSwing = o.limbSwing;
      this.limbSwingAmount = o.limbSwingAmount;
      this.swingProgress = o.swingProgress;
      this.ageInTicks = o.ageInTicks;
      this.deathAngle = o.deathAngle;
      this.sneaking = o.sneaking;
      this.slim = o.slim;
      this.aimedBow = o.aimedBow;
      this.heldItemRight = o.heldItemRight;
      this.scale = o.scale;
      this.valid = o.valid;
      return this;
   }

   private static float interpolateRotation(float prev, float next, float pt) {
      float f = next - prev;

      while (f < -180.0F) {
         f += 360.0F;
      }

      while (f >= 180.0F) {
         f -= 360.0F;
      }

      return prev + pt * f;
   }
}
