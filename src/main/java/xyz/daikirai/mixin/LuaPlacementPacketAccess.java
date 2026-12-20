package xyz.daikirai.mixin;

import net.minecraft.network.play.client.C08PacketPlayerBlockPlacement;
import net.minecraft.util.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(C08PacketPlayerBlockPlacement.class)
public interface LuaPlacementPacketAccess {
   @Accessor("position")
   void lua$position(BlockPos var1);

   @Accessor("placedBlockDirection")
   void lua$direction(int var1);

   @Accessor("facingX")
   void lua$offsetX(float var1);

   @Accessor("facingY")
   void lua$offsetY(float var1);

   @Accessor("facingZ")
   void lua$offsetZ(float var1);
}
