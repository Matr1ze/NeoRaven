package xyz.daikirai.mixin;

import net.minecraft.network.play.server.S08PacketPlayerPosLook;
import org.spongepowered.asm.mixin.Mixin;

/** Legacy entry retained for mixin configuration compatibility; modern VIA has dedicated mixins. */
@Mixin(S08PacketPlayerPosLook.class)
public abstract class MixinPlayerPositionCorrection {
}
