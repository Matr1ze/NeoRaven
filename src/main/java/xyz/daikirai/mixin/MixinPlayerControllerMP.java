package xyz.daikirai.mixin;

import net.minecraft.client.multiplayer.PlayerControllerMP;
import org.spongepowered.asm.mixin.Mixin;

/** Legacy entry retained for mixin configuration compatibility; modern VIA has dedicated mixins. */
@Mixin(PlayerControllerMP.class)
public abstract class MixinPlayerControllerMP {
}
