package xyz.daikirai.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.ItemRenderer;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms;
import net.minecraft.client.renderer.entity.RenderItem;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.gen.Invoker;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.daikirai.module.render.BlockAnimationModule;

/**
 * Block Animation: rewrites the vanilla {@code BLOCK} branch of {@code renderItemInFirstPerson} in place.
 *
 * <p>OpenMoon rewrites the whole first-person method; here only the two calls that make up the block
 * pose are redirected, so lightmap, hand rotation, rescale normal, the item render and every other
 * action (maps, eating, bows, empty hand, offhand, shields) stay vanilla. The hand transform of the
 * BLOCK branch is the third {@code transformFirstPersonItem} call in the method (NONE, EAT/DRINK,
 * BLOCK, BOW, unused) and {@code doBlockTransformations} has exactly one caller.</p>
 *
 * <p>When the module is off both redirects call straight through to vanilla.</p>
 */
@Mixin(ItemRenderer.class)
public abstract class MixinItemRendererBlockAnimation {
    @Shadow @Final private Minecraft mc;
    @Shadow private ItemStack itemToRender;

    /** The frame's partial ticks, so the block branch can read the real swing progress. */
    @Unique private float neoraven$partialTicks;

    @Invoker("transformFirstPersonItem")
    protected abstract void neoraven$transform(float equipProgress, float swingProgress);

    @Invoker("doBlockTransformations")
    protected abstract void neoraven$blockPose();

    @Inject(method = "renderItemInFirstPerson", at = @At("HEAD"), require = 1)
    private void neoraven$rememberPartialTicks(float partialTicks, CallbackInfo ci) {
        neoraven$partialTicks = partialTicks;
    }

    /** "Always translate" moves every held item, not just the blocking sword. Applied inside pushMatrix. */
    @Inject(method = "renderItemInFirstPerson", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/GlStateManager;pushMatrix()V", shift = At.Shift.AFTER),
            require = 1)
    private void neoraven$alwaysTranslate(float partialTicks, CallbackInfo ci) {
        BlockAnimationModule module = BlockAnimationModule.active();
        if (module == null || itemToRender == null) return;
        if (module.alwaysTranslate.isToggled()) module.translate();
    }

    /** Replaces the hand transform of the block branch with the style's own arguments. */
    @Redirect(method = "renderItemInFirstPerson", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/ItemRenderer;transformFirstPersonItem(FF)V", ordinal = 2),
            require = 1)
    private void neoraven$blockTransform(ItemRenderer self, float equip, float swing) {
        BlockAnimationModule module = BlockAnimationModule.active();
        if (module == null || mc.thePlayer == null) {
            neoraven$transform(equip, swing);
            return;
        }
        float progress = mc.thePlayer.getSwingProgress(neoraven$partialTicks);
        if (!module.alwaysTranslate.isToggled()) module.translate();
        module.beforeTransform(progress);
        neoraven$transform(module.equipArg(equip), module.swingArg(progress));
        module.afterTransform(progress);
    }

    /** Runs the vanilla block pose, then the style's own swing motion on top of it. */
    @Redirect(method = "renderItemInFirstPerson", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/ItemRenderer;doBlockTransformations()V"), require = 1)
    private void neoraven$blockPoseAndSwing(ItemRenderer self) {
        neoraven$blockPose();
        BlockAnimationModule module = BlockAnimationModule.active();
        if (module == null || mc.thePlayer == null) return;
        module.afterPose(mc.thePlayer.getSwingProgress(neoraven$partialTicks));
    }

    /**
     * "Scale" applies to flat item models only (swords, tools, ingots): blocks are drawn in 3D with
     * their own 2x transform, which OpenMoon never scales either.
     */
    @Redirect(method = "renderItem", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/entity/RenderItem;renderItemModelForEntity("
                    + "Lnet/minecraft/item/ItemStack;Lnet/minecraft/entity/EntityLivingBase;"
                    + "Lnet/minecraft/client/renderer/block/model/ItemCameraTransforms$TransformType;)V"),
            require = 1)
    private void neoraven$scaleHeldItem(RenderItem renderItem, ItemStack stack, EntityLivingBase owner,
                                        ItemCameraTransforms.TransformType transform) {
        BlockAnimationModule module = BlockAnimationModule.active();
        if (module != null && transform == ItemCameraTransforms.TransformType.FIRST_PERSON
                && !renderItem.shouldRenderItemIn3D(stack)) {
            float scale = module.scale();
            if (scale != 1.0F) GlStateManager.scale(scale, scale, scale);
        }
        renderItem.renderItemModelForEntity(stack, owner, transform);
    }
}
