package xyz.daikirai.mixin;

import net.minecraft.inventory.ContainerPlayer;
import org.spongepowered.asm.mixin.Mixin;

/** Legacy entry retained for mixin configuration compatibility; modern VIA has dedicated mixins. */
@Mixin(ContainerPlayer.class)
public abstract class MixinContainerPlayer {
}
