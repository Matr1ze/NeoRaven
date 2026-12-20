package xyz.daikirai.module.player.antivoid;

import xyz.daikirai.module.player.AntiVoidModule;

public final class AntiVoidBlink extends AntiVoidMode {
   private final double[] position = new double[3];
   private final double[] motion = new double[3];
   private final float[] rotation = new float[2];
   private boolean hasSample;

   public AntiVoidBlink(AntiVoidModule module) {
      super(module, -1.0, 0.0, 0.0, 1.0);
   }

   @Override
   public void onPostMotion() {
      if (this.mc.field_71439_g != null && this.mc.field_71441_e != null) {
         if (this.mc.field_71439_g.field_70173_aa > 60) {
            if (this.hasSample && !this.groundWithin(50.0)) {
               if (AntiVoidModule.serverFall > 4.0F) {
                  this.mc.field_71439_g.func_70107_b(this.position[0], this.position[1], this.position[2]);
                  this.mc.field_71439_g.field_70159_w = 0.0;
                  this.mc.field_71439_g.field_70181_x = (this.motion[1] - 0.08) * 0.98F;
                  this.mc.field_71439_g.field_70179_y = 0.0;
                  this.mc.field_71439_g.field_70177_z = this.rotation[0];
                  this.mc.field_71439_g.field_70125_A = this.rotation[1];
                  AntiVoidModule.serverFall = 0.0F;
               }
            } else {
               this.sample();
            }
         }
      }
   }

   @Override
   public void onDisable() {
      this.hasSample = false;
   }

   private void sample() {
      this.position[0] = this.mc.field_71439_g.field_70165_t;
      this.position[1] = this.mc.field_71439_g.field_70163_u;
      this.position[2] = this.mc.field_71439_g.field_70161_v;
      this.motion[0] = this.mc.field_71439_g.field_70159_w;
      this.motion[1] = this.mc.field_71439_g.field_70181_x;
      this.motion[2] = this.mc.field_71439_g.field_70179_y;
      this.rotation[0] = this.mc.field_71439_g.field_70177_z;
      this.rotation[1] = this.mc.field_71439_g.field_70125_A;
      this.hasSample = true;
   }
}
