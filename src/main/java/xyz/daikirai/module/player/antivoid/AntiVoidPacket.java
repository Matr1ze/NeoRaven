package xyz.daikirai.module.player.antivoid;

import net.minecraft.network.play.client.C03PacketPlayer.C04PacketPlayerPosition;
import xyz.daikirai.event.MotionEvent;
import xyz.daikirai.module.player.AntiVoidModule;
import xyz.daikirai.util.PacketUtils;

public final class AntiVoidPacket extends AntiVoidMode {
   public AntiVoidPacket(AntiVoidModule module) {
      super(module, 5.0, 0.0, 10.0, 1.0);
   }

   @Override
   public void onPreMotion(MotionEvent e) {
      if (this.mc.field_71439_g != null) {
         if (this.mc.field_71439_g.field_70143_R > this.dist() && !this.groundBelow()) {
            PacketUtils.sendNoEvent(new C04PacketPlayerPosition());
         }
      }
   }
}
