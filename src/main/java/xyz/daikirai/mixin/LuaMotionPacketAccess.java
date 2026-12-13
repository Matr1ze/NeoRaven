package xyz.daikirai.mixin;

import net.minecraft.network.play.client.C03PacketPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(C03PacketPlayer.class)
public interface LuaMotionPacketAccess {
    @Accessor("x") void lua$x(double value);
    @Accessor("y") void lua$y(double value);
    @Accessor("z") void lua$z(double value);
    @Accessor("yaw") void lua$yaw(float value);
    @Accessor("pitch") void lua$pitch(float value);
    @Accessor("onGround") void lua$ground(boolean value);
}
