package xyz.daikirai.mixin;

import net.minecraft.item.ItemSlab;
import org.spongepowered.asm.mixin.Mixin;

/** Legacy entry retained for mixin configuration compatibility; modern VIA has dedicated mixins. */
@Mixin(ItemSlab.class)
public abstract class MixinItemSlab {
}
