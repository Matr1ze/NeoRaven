package xyz.daikirai.mixin.via.client;

import net.minecraft.client.multiplayer.PlayerControllerMP;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(PlayerControllerMP.class)
public interface PlayerControllerMPOffhandAccessor {
   @Invoker("syncCurrentPlayItem")
   void boop$syncOffhandMainSlot();
}
