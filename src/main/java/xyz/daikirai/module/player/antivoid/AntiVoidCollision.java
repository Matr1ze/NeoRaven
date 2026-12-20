package xyz.daikirai.module.player.antivoid;

import xyz.daikirai.event.MotionEvent;
import xyz.daikirai.module.player.AntiVoidModule;

public final class AntiVoidCollision extends AntiVoidMode {
   public AntiVoidCollision(AntiVoidModule module) {
      super(module, 5.0, 0.0, 10.0, 1.0);
   }

   @Override
   public void onPreMotion(MotionEvent e) {
      if (this.mc.field_71439_g != null) {
         if (AntiVoidModule.serverFall > (int)this.dist()
            && !this.groundBelow()
            && this.mc.field_71439_g.field_70163_u + this.mc.field_71439_g.field_70181_x < Math.floor(this.mc.field_71439_g.field_70163_u)) {
            this.mc.field_71439_g.field_70181_x = Math.floor(this.mc.field_71439_g.field_70163_u) - this.mc.field_71439_g.field_70163_u;
            if (this.mc.field_71439_g.field_70181_x == 0.0) {
               this.mc.field_71439_g.field_70122_E = true;
               e.onGround = true;
            }
         }
      }
   }
}
