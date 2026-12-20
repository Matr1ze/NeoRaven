package xyz.daikirai.mixin.via.client;

import net.minecraft.client.model.ModelPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ModelPlayer.class)
public interface ModelPlayerOffhandAccessor {
   @Accessor("smallArms")
   boolean boop$offhandSmallArms();
}
