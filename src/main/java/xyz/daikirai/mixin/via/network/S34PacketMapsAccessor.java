package xyz.daikirai.mixin.via.network;

import net.minecraft.network.play.server.S34PacketMaps;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(S34PacketMaps.class)
public interface S34PacketMapsAccessor {
   @Accessor("mapMinX")
   int boop$getMapMinX();

   @Accessor("mapMinY")
   int boop$getMapMinY();

   @Accessor("mapMaxX")
   int boop$getMapMaxX();

   @Accessor("mapMaxY")
   int boop$getMapMaxY();

   @Accessor("mapDataBytes")
   byte[] boop$getMapDataBytes();
}
