package xyz.daikirai.mixin;

import net.minecraft.network.play.client.C03PacketPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(C03PacketPlayer.class)
public interface LuaMotionPacketAccess {
   @Accessor("x")
   void lua$x(double var1);

   @Accessor("y")
   void lua$y(double var1);

   @Accessor("z")
   void lua$z(double var1);

   @Accessor("yaw")
   void lua$yaw(float var1);

   @Accessor("pitch")
   void lua$pitch(float var1);

   @Accessor("onGround")
   void lua$ground(boolean var1);
}
