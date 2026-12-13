package xyz.daikirai.mixin.via.client;

import xyz.daikirai.via.modern.ViaOffhandBridge;
import xyz.daikirai.via.modern.ViaOffhandState;
import xyz.daikirai.via.modern.ViaModernItemUsePhysics;
import xyz.daikirai.via.modern.ViaModernShieldRenderer;
import xyz.daikirai.via.modern.ViaModernWeaponRenderer;
import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.ItemRenderer;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms;
import net.minecraft.client.renderer.entity.RendererLivingEntity;
import net.minecraft.client.renderer.entity.layers.LayerHeldItem;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.daikirai.module.render.WeaponModelModule;

/** Adds a left-hand item layer without replacing the native right-hand/cosmetic layers. */
@Mixin(LayerHeldItem.class)
public abstract class MixinLayerHeldItemOffhandVia {
    @Shadow @Final private RendererLivingEntity<?> livingEntityRenderer;
    @Unique private boolean boop$weaponModelRendered;

    @Inject(method = "doRenderLayer", at = @At("HEAD"))
    private void boop$renderWeaponModel(EntityLivingBase entity, float limbSwing, float limbSwingAmount,
                                       float partialTicks, float ageInTicks, float netHeadYaw,
                                       float headPitch, float scale, CallbackInfo callback) {
        WeaponModelModule module = WeaponModelModule.instance;
        boop$weaponModelRendered = module != null && entity instanceof AbstractClientPlayer
                && livingEntityRenderer.getMainModel() instanceof ModelBiped
                && module.renderThirdPerson((ModelBiped) livingEntityRenderer.getMainModel(),
                        (AbstractClientPlayer) entity, partialTicks);
    }

    @Redirect(method = "doRenderLayer", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/ItemRenderer;renderItem(Lnet/minecraft/entity/EntityLivingBase;Lnet/minecraft/item/ItemStack;Lnet/minecraft/client/renderer/block/model/ItemCameraTransforms$TransformType;)V"),
            require = 1, expect = 1, allow = 1)
    private void boop$rightShield(ItemRenderer renderer, EntityLivingBase entity, ItemStack stack,
                                  ItemCameraTransforms.TransformType transform) {
        if (boop$weaponModelRendered) return;
        if (ViaOffhandBridge.active() && ViaModernItemUsePhysics.isShield(stack)) {
            // Undo only native LayerHeldItem's translations, retaining its posed right arm.
            if (entity.isSneaking()) GlStateManager.translate(0F, -.203125F, 0F);
            GlStateManager.translate(.0625F, -.4375F, -.0625F);
            ViaModernShieldRenderer.handAnchor(false);
            ViaModernShieldRenderer.renderThirdPerson(entity, stack, false);
        } else if (ViaOffhandBridge.active() && entity instanceof EntityPlayer && ViaModernWeaponRenderer.handles(stack)) {
            if (entity.isSneaking()) GlStateManager.translate(0F, -.203125F, 0F);
            GlStateManager.translate(.0625F, -.4375F, -.0625F);
            ViaModernShieldRenderer.handAnchor(false);
            ViaModernWeaponRenderer.renderThirdPerson((EntityPlayer)entity, stack, false, 1F);
        } else renderer.renderItem(entity, stack, transform);
    }

    @Inject(method = "doRenderLayer", at = @At("RETURN"), require = 2, expect = 2, allow = 2)
    private void boop$renderLeftItem(EntityLivingBase entity, float limbSwing, float limbSwingAmount,
                                     float partialTicks, float ageInTicks, float netHeadYaw,
                                     float headPitch, float scale, CallbackInfo callback) {
        if (!ViaOffhandBridge.active() || !(entity instanceof EntityPlayer)
                || !(livingEntityRenderer.getMainModel() instanceof ModelBiped)) return;
        ItemStack stack = ViaOffhandState.get((EntityPlayer) entity);
        if (stack == null) return;
        ModelBiped model = (ModelBiped) livingEntityRenderer.getMainModel();
        GlStateManager.pushMatrix();
        try {
            if (model.isChild) {
                GlStateManager.translate(0.0F, 0.625F, 0.0F);
                GlStateManager.rotate(-20.0F, -1.0F, 0.0F, 0.0F);
                GlStateManager.scale(0.5F, 0.5F, 0.5F);
            }
            float armX = model.bipedLeftArm.rotationPointX;
            try {
                if (model instanceof ModelPlayerOffhandAccessor
                        && ((ModelPlayerOffhandAccessor) model).boop$offhandSmallArms()) {
                    model.bipedLeftArm.rotationPointX -= 1.0F;
                }
                model.bipedLeftArm.postRender(0.0625F);
            } finally {
                model.bipedLeftArm.rotationPointX = armX;
            }
            if (ViaModernItemUsePhysics.isShield(stack)) {
                ViaModernShieldRenderer.handAnchor(true);
                ViaModernShieldRenderer.renderThirdPerson(entity, stack, true);
                return;
            }
            if (ViaModernWeaponRenderer.handles(stack)) {
                ViaModernShieldRenderer.handAnchor(true);
                ViaModernWeaponRenderer.renderThirdPerson((EntityPlayer)entity, stack, true, partialTicks);
                return;
            }
            GlStateManager.translate(0.0625F, 0.4375F, 0.0625F);
            if (stack.getItem() instanceof ItemBlock
                    && Block.getBlockFromItem(stack.getItem()).getRenderType() == 2) {
                GlStateManager.translate(0.0F, 0.1875F, -0.3125F);
                GlStateManager.rotate(20.0F, 1.0F, 0.0F, 0.0F);
                GlStateManager.rotate(-45.0F, 0.0F, 1.0F, 0.0F);
                GlStateManager.scale(-0.375F, -0.375F, 0.375F);
            }
            if (entity.isSneaking()) GlStateManager.translate(0.0F, 0.203125F, 0.0F);
            Minecraft.getMinecraft().getItemRenderer().renderItem(entity, stack,
                    ItemCameraTransforms.TransformType.THIRD_PERSON);
        } finally {
            GlStateManager.popMatrix();
        }
    }
}
