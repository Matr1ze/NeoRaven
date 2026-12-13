package xyz.daikirai.mixin;

import net.minecraft.network.play.client.C08PacketPlayerBlockPlacement;
import net.minecraft.util.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(C08PacketPlayerBlockPlacement.class)
public interface LuaPlacementPacketAccess {
    @Accessor("position") void lua$position(BlockPos value);
    @Accessor("placedBlockDirection") void lua$direction(int value);
    @Accessor("facingX") void lua$offsetX(float value);
    @Accessor("facingY") void lua$offsetY(float value);
    @Accessor("facingZ") void lua$offsetZ(float value);
}
