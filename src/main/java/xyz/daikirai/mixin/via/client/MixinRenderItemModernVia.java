package xyz.daikirai.mixin.via.client;

import xyz.daikirai.via.modern.ViaModernItemModels;
import xyz.daikirai.via.modern.ViaModernItemUsePhysics;
import xyz.daikirai.via.modern.ViaModernShieldRenderer;
import xyz.daikirai.module.render.WeaponModelModule;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemModelMesher;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms;
import net.minecraft.client.renderer.entity.RenderItem;
import net.minecraft.client.resources.model.IBakedModel;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Dynamic modern models run before the legacy proxy's bow/banner rendering branches. */
@Mixin(RenderItem.class)
public abstract class MixinRenderItemModernVia {
    @Shadow private ItemModelMesher itemModelMesher;
    @Shadow public float zLevel;
    @Shadow protected abstract void renderItemModelTransform(ItemStack stack, IBakedModel model,
                                                           ItemCameraTransforms.TransformType transform);

    @Inject(method = "renderItemModelForEntity", at = @At("HEAD"), cancellable = true,
            require = 1, expect = 1, allow = 1)
    private void boop$crossbowUseModel(ItemStack stack, EntityLivingBase entity,
                                     ItemCameraTransforms.TransformType transform, CallbackInfo callback) {
        WeaponModelModule weapon = WeaponModelModule.instance;
        if (transform == ItemCameraTransforms.TransformType.NONE && weapon != null
                && entity instanceof AbstractClientPlayer && weapon.canRenderAtYsmLocator((AbstractClientPlayer) entity, stack)
                && boop$calledByYsm()
                && weapon.renderAtYsmLocator((AbstractClientPlayer) entity, stack)) {
            callback.cancel();
            return;
        }
        if (stack == null || entity == null || !(ViaModernItemUsePhysics.isCrossbow(stack)
                || ViaModernItemUsePhysics.isSpear(stack) && (transform == ItemCameraTransforms.TransformType.FIRST_PERSON
                || transform == ItemCameraTransforms.TransformType.THIRD_PERSON))) return;
        IBakedModel base = itemModelMesher.getItemModel(stack);
        IBakedModel selected = ViaModernItemModels.selectEntityModel(stack, entity,
                itemModelMesher.getModelManager(), base);
        renderItemModelTransform(stack, selected, transform);
        callback.cancel();
    }

    @Unique
    private static boolean boop$calledByYsm() {
        // The optional mod's class is registered after early Mixin discovery.
        // Scope the vanilla hook to its locator draw instead of resolving that class at startup.
        for (StackTraceElement frame : new Throwable().getStackTrace()) {
            if ("renderThirdPersonRightHand".equals(frame.getMethodName())
                    && "com.elfmcys.yesstevemodel.client.render.ItemDisplayTransformCompat".equals(frame.getClassName())) {
                return true;
            }
        }
        return false;
    }

    @Inject(method = "renderItemIntoGUI", at = @At("HEAD"), cancellable = true,
            require = 1, expect = 1, allow = 1)
    private void boop$unfairShieldGui(ItemStack stack, int x, int y, CallbackInfo callback) {
        if (!ViaModernItemUsePhysics.isShield(stack)) return;
        IBakedModel model = itemModelMesher.getItemModel(stack);
        ViaModernShieldRenderer.renderGui(x, y, zLevel,
                model.getItemCameraTransforms().getTransform(ItemCameraTransforms.TransformType.GUI));
        callback.cancel();
    }

    @Inject(method = "renderItem(Lnet/minecraft/item/ItemStack;Lnet/minecraft/client/resources/model/IBakedModel;)V",
            at = @At("HEAD"), cancellable = true, require = 1, expect = 1, allow = 1)
    private void boop$unfairShieldModel(ItemStack stack, IBakedModel model, CallbackInfo callback) {
        if (!ViaModernItemUsePhysics.isShield(stack)) return;
        ViaModernShieldRenderer.renderDirectModel();
        callback.cancel();
    }
}
