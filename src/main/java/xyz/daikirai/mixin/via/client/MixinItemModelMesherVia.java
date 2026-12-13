package xyz.daikirai.mixin.via.client;

import xyz.daikirai.via.modern.ViaModernItemModels;
import net.minecraft.client.renderer.ItemModelMesher;
import net.minecraft.client.resources.model.IBakedModel;
import net.minecraft.client.resources.model.ModelManager;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Shared selection covers held, GUI, item-frame and dropped-item renderers, including Forge. */
@Mixin(ItemModelMesher.class)
public abstract class MixinItemModelMesherVia {
    @Shadow public abstract ModelManager getModelManager();

    @Inject(
            method = "getItemModel(Lnet/minecraft/item/ItemStack;)Lnet/minecraft/client/resources/model/IBakedModel;",
            at = @At("RETURN"), cancellable = true, require = 1
    )
    private void boop$modernSwordModel(ItemStack stack, CallbackInfoReturnable<IBakedModel> callback) {
        IBakedModel ordinary = callback.getReturnValue();
        IBakedModel selected = ViaModernItemModels.selectModel(stack, getModelManager(), ordinary);

        if (selected != ordinary) callback.setReturnValue(selected);
    }
}
