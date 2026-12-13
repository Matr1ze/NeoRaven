package xyz.daikirai.mixin;

import net.minecraft.item.ItemBlock;
import org.spongepowered.asm.mixin.Mixin;

/** Legacy entry retained for mixin configuration compatibility; modern VIA has dedicated mixins. */
@Mixin(ItemBlock.class)
public abstract class MixinItemBlock {
}
