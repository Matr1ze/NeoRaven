package xyz.daikirai.mixin;

import net.minecraft.client.renderer.entity.layers.LayerHeldItem;
import org.spongepowered.asm.mixin.Mixin;

/** Legacy entry retained for mixin configuration compatibility; modern VIA has dedicated mixins. */
@Mixin(LayerHeldItem.class)
public abstract class MixinLayerHeldItem {
}
