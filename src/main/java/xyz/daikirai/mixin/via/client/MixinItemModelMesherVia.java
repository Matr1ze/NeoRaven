package xyz.daikirai.mixin.via.client;

import net.minecraft.client.renderer.ItemModelMesher;
import net.minecraft.client.resources.model.IBakedModel;
import net.minecraft.client.resources.model.ModelManager;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import xyz.daikirai.via.modern.ViaModernItemModels;

@Mixin(ItemModelMesher.class)
public abstract class MixinItemModelMesherVia {
   @Shadow
   public abstract ModelManager func_178083_a();

   @Inject(
      method = "getItemModel(Lnet/minecraft/item/ItemStack;)Lnet/minecraft/client/resources/model/IBakedModel;",
      at = @At("RETURN"),
      cancellable = true,
      require = 1
   )
   private void boop$modernSwordModel(ItemStack stack, CallbackInfoReturnable<IBakedModel> callback) {
      IBakedModel ordinary = callback.getReturnValue();
      IBakedModel selected = ViaModernItemModels.selectModel(stack, this.func_178083_a(), ordinary);
      if (selected != ordinary) {
         callback.setReturnValue(selected);
      }
   }
}
