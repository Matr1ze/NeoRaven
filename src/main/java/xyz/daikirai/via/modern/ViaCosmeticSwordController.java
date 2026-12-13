package xyz.daikirai.via.modern;

import net.minecraft.entity.player.EntityPlayer;

/** Implemented only by the native controller Mixin that owns the matching cosmetic air-use. */
public interface ViaCosmeticSwordController {
    boolean boop$isCosmeticSwordUse(EntityPlayer player);
}
