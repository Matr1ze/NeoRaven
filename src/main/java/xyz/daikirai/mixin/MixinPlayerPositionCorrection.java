package xyz.daikirai.mixin;

import net.minecraft.network.play.server.S08PacketPlayerPosLook;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(S08PacketPlayerPosLook.class)
public abstract class MixinPlayerPositionCorrection {
}
