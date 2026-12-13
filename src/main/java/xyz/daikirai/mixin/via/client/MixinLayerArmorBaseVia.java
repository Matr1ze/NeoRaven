package xyz.daikirai.mixin.via.client;

import xyz.daikirai.via.modern.ViaElytraState;
import xyz.daikirai.via.modern.ViaArmorTrims;
import xyz.daikirai.via.modern.ViaModernArmorModels;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.renderer.entity.layers.LayerArmorBase;
import net.minecraft.client.renderer.entity.RendererLivingEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Modern equipment visuals retain the native armor geometry, Forge hook, and enchantment pass. */
@Mixin(LayerArmorBase.class)
public abstract class MixinLayerArmorBaseVia {
    @Shadow @Final private RendererLivingEntity<?> renderer;

    // This overload is added by Forge and is not present in the vanilla SRG method mappings.
    // OptiFine invokes Forge's hook through Reflector rather than a direct INVOKESTATIC.
    // Select the completed resource so both forms keep their native hook/cache behavior.
    @Inject(method = "getArmorResource(Lnet/minecraft/entity/Entity;Lnet/minecraft/item/ItemStack;ILjava/lang/String;)Lnet/minecraft/util/ResourceLocation;",
            at = @At("RETURN"), cancellable = true, remap = false, require = 1)
    private void boop$modernArmorTexture(Entity entity, ItemStack stack, int layer, String type,
                                         CallbackInfoReturnable<ResourceLocation> callback) {
        ResourceLocation original = callback.getReturnValue();
        if (original == null) return;
        String ordinary = original.toString();
        String chosen = ViaModernArmorModels.texturePath(stack, layer, type, ordinary);
        if (!ordinary.equals(chosen)) callback.setReturnValue(new ResourceLocation(chosen));
    }

    @Inject(method = "renderLayer", at = @At("HEAD"), cancellable = true, require = 1)
    private void boop$elytraHasItsOwnLayer(EntityLivingBase entity, float limbSwing,
                                          float limbSwingAmount, float partialTicks, float age,
                                          float yaw, float pitch, float scale, int armorSlot,
                                          CallbackInfo callback) {
        if (armorSlot == 3 && ViaElytraState.isElytra(entity.getCurrentArmor(2))) callback.cancel();
    }

    /**
     * The final native pass has reset leather's dye tint and selected Forge/OptiFine's
     * actual model. Draw its decoration now, before vanilla draws the enchantment glint.
     * Redirecting the existing model call avoids depending on version-specific locals.
     */
    @Redirect(method = "renderLayer", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/model/ModelBase;render(Lnet/minecraft/entity/Entity;FFFFFF)V", ordinal = 1),
            require = 1, expect = 1, allow = 1)
    private void boop$renderArmorTrim(ModelBase model, Entity renderedEntity, float limbSwing,
                                      float limbSwingAmount, float age, float yaw, float pitch, float scale,
                                      EntityLivingBase entity, float nativeLimbSwing, float nativeLimbSwingAmount,
                                      float partialTicks, float nativeAge, float nativeYaw, float nativePitch,
                                      float nativeScale, int armorSlot) {
        model.render(renderedEntity, limbSwing, limbSwingAmount, age, yaw, pitch, scale);
        ItemStack stack = ((LayerArmorBase<?>) (Object) this).getCurrentArmor(entity, armorSlot);
        ResourceLocation texture = ViaArmorTrims.texture(stack, armorSlot == 2 ? 2 : 1);
        if (texture == null) return;
        renderer.bindTexture(texture);
        model.render(renderedEntity, limbSwing, limbSwingAmount, age, yaw, pitch, scale);
    }
}
