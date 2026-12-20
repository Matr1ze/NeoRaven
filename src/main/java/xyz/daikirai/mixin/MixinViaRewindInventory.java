package xyz.daikirai.mixin;

import com.viaversion.viarewind.protocol.v1_9to1_8.rewriter.BlockItemPacketRewriter1_9;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(value = BlockItemPacketRewriter1_9.class, remap = false)
public abstract class MixinViaRewindInventory {
}
