package xyz.daikirai.mixin.via.client;

import xyz.daikirai.via.modern.ViaModernItemUsePhysics;
import xyz.daikirai.via.modern.ViaModernShieldRenderer;
import xyz.daikirai.via.modern.ViaModernWeaponRenderer;
import xyz.daikirai.via.modern.ViaOffhandBridge;
import xyz.daikirai.via.modern.ViaOffhandState;
import xyz.daikirai.via.modern.ViaSpyglass;
import xyz.daikirai.gui.BlockAnimationChatEditor;
import xyz.daikirai.module.render.HandOutlineModule;
import xyz.daikirai.module.render.WeaponModelModule;
import xyz.daikirai.render.HandOutlineRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.ItemRenderer;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms;
import net.minecraft.item.EnumAction;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
import org.lwjgl.opengl.GL11;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.gen.Invoker;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Renders the server-confirmed offhand using the native item renderer and its use transforms. */
@Mixin(ItemRenderer.class)
public abstract class MixinItemRendererOffhandVia {
    @Shadow private Minecraft mc;
    @Shadow private ItemStack itemToRender;
    @Shadow private float equippedProgress;
    @Shadow private float prevEquippedProgress;
    @Unique private ItemStack boop$offhandToRender;
    @Unique private float boop$offhandEquipped;
    @Unique private float boop$previousOffhandEquipped;
    @Unique private Object boop$offhandWorld;
    @Unique private AbstractClientPlayer boop$offhandOwner;

    @Invoker("transformFirstPersonItem")
    protected abstract void boop$offhandTransform(float equipProgress, float swingProgress);

    @Invoker("performDrinking")
    protected abstract void boop$offhandDrink(AbstractClientPlayer player, float partialTicks);

    @Invoker("doBlockTransformations")
    protected abstract void boop$offhandBlock();

    @Invoker("doBowTransformations")
    protected abstract void boop$offhandBow(float partialTicks, AbstractClientPlayer player);

    @Invoker("rotateArroundXAndY")
    protected abstract void boop$shieldViewRotation(float pitch, float yaw);

    @Invoker("setLightMapFromPlayer")
    protected abstract void boop$shieldLight(AbstractClientPlayer player);

    @Invoker("rotateWithPlayerRotations")
    protected abstract void boop$shieldPlayerRotation(EntityPlayerSP player, float partialTicks);

    /** A shield owns its hand transform; native sword/bow animations must not be accumulated. */
    @Inject(method = "renderItemInFirstPerson", at = @At("HEAD"), cancellable = true,
            require = 1, expect = 1, allow = 1)
    private void boop$renderUnfairMainShield(float partialTicks, CallbackInfo callback) {
        if (ViaSpyglass.firstPerson(mc)) {
            callback.cancel();
            return;
        }
        if (boop$renderWeaponModel(partialTicks)) {
            boop$renderOffhand(partialTicks, callback);
            HandOutlineModule outline = HandOutlineModule.instance;
            if (outline != null && outline.isEnabled() && !HandOutlineRenderer.capturing()) {
                outline.render((ItemRenderer) (Object) this, partialTicks);
            }
            callback.cancel();
            return;
        }
        if (!ViaOffhandBridge.active() || mc == null || mc.thePlayer == null
                || !(ViaModernItemUsePhysics.isShield(itemToRender) || ViaModernWeaponRenderer.handles(itemToRender)
                || !ViaModernWeaponRenderer.shouldRenderHand(mc.thePlayer, false))) return;
        EntityPlayerSP player = mc.thePlayer;
        boop$shieldViewRotation(player.prevRotationPitch + (player.rotationPitch - player.prevRotationPitch) * partialTicks,
                player.prevRotationYaw + (player.rotationYaw - player.prevRotationYaw) * partialTicks);
        boop$shieldLight(player);
        boop$shieldPlayerRotation(player, partialTicks);
        GlStateManager.enableRescaleNormal();
        GlStateManager.pushMatrix();
        try {
            boolean blocking = !ViaOffhandState.using(player)
                    && ViaModernShieldRenderer.isActivelyBlocking(player, itemToRender);
            float equip = 1F - (prevEquippedProgress + (equippedProgress - prevEquippedProgress) * partialTicks);
            if (!ViaModernWeaponRenderer.shouldRenderHand(player, false)) {
                // Charging a two-handed weapon in the offhand hides the main-hand item.
            } else if (ViaModernWeaponRenderer.handles(itemToRender)) {
                ViaModernWeaponRenderer.renderFirstPerson(player, itemToRender, false, equip,
                        player.getSwingProgress(partialTicks), partialTicks);
            } else ViaModernShieldRenderer.renderFirstPerson(player, itemToRender, false, blocking, equip,
                    blocking ? 0F : player.getSwingProgress(partialTicks));
        } finally {
            GlStateManager.popMatrix();
            GlStateManager.disableRescaleNormal();
            RenderHelper.disableStandardItemLighting();
        }
        boop$renderOffhand(partialTicks, callback);
        callback.cancel();
    }

    @Unique
    private boolean boop$renderWeaponModel(float partialTicks) {
        WeaponModelModule module = WeaponModelModule.instance;
        EntityPlayerSP player = mc.thePlayer;
        if (module == null || !module.canRenderFirstPerson(player)
                || ViaOffhandBridge.active() && !ViaModernWeaponRenderer.shouldRenderHand(player, false)) return false;
        boop$shieldViewRotation(player.prevRotationPitch + (player.rotationPitch - player.prevRotationPitch) * partialTicks,
                player.prevRotationYaw + (player.rotationYaw - player.prevRotationYaw) * partialTicks);
        boop$shieldLight(player);
        boop$shieldPlayerRotation(player, partialTicks);
        GlStateManager.enableRescaleNormal();
        try {
            return module.renderFirstPerson(player, partialTicks);
        } finally {
            GlStateManager.disableRescaleNormal();
            RenderHelper.disableStandardItemLighting();
        }
    }

    @Inject(method = "updateEquippedItem", at = @At("HEAD"), require = 1, expect = 1, allow = 1)
    private void boop$updateOffhandEquip(CallbackInfo callback) {
        boop$previousOffhandEquipped = boop$offhandEquipped;
        if (!ViaOffhandBridge.active() || mc == null || mc.thePlayer == null) {
            boop$offhandToRender = null;
            boop$offhandEquipped = boop$previousOffhandEquipped = 0.0F;
            boop$offhandOwner = null;
            boop$offhandWorld = null;
            return;
        }
        if (boop$offhandOwner != mc.thePlayer || boop$offhandWorld != mc.theWorld) {
            boop$offhandToRender = null;
            boop$offhandEquipped = boop$previousOffhandEquipped = 0.0F;
            boop$offhandOwner = mc.thePlayer;
            boop$offhandWorld = mc.theWorld;
        }
        ItemStack stack = ViaOffhandState.get(mc.thePlayer);
        boolean same = boop$offhandToRender == stack || boop$offhandToRender != null && stack != null
                && boop$offhandToRender.isItemEqual(stack)
                && ItemStack.areItemStackTagsEqual(boop$offhandToRender, stack);
        if (same) boop$offhandToRender = stack;
        float change = (same ? 1.0F : 0.0F) - boop$offhandEquipped;
        boop$offhandEquipped += Math.max(-0.4F, Math.min(0.4F, change));
        if (boop$offhandEquipped < 0.1F) boop$offhandToRender = stack;
    }

    // Only the main-hand branch is redirected: native drink/bow helpers still see the real use count.
    @Redirect(method = "renderItemInFirstPerson", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/entity/AbstractClientPlayer;getItemInUseCount()I"),
            require = 1, expect = 1, allow = 1)
    private int boop$mainHandUseCount(AbstractClientPlayer player) {
        if (ViaOffhandBridge.active() && ViaOffhandState.using(player)) return 0;
        // Preview the module's block pose without putting the player into an item-use state.
        if (BlockAnimationChatEditor.previewsSword(mc, itemToRender)) return 1;
        return player.getItemInUseCount();
    }

    @Inject(method = "renderItemInFirstPerson", at = @At("TAIL"), require = 1, expect = 1, allow = 1)
    private void boop$renderOffhand(float partialTicks, CallbackInfo callback) {
        if (!ViaOffhandBridge.active() || mc == null || mc.thePlayer == null
                || boop$offhandOwner != mc.thePlayer || boop$offhandWorld != mc.theWorld
                || mc.gameSettings.thirdPersonView != 0 || mc.thePlayer.isSpectator()
                || !ViaModernWeaponRenderer.shouldRenderHand(mc.thePlayer, true)) return;
        ItemStack stack = boop$offhandToRender;
        if (stack == null) return;
        ItemStack saved = itemToRender;
        boolean culling = GL11.glIsEnabled(GL11.GL_CULL_FACE);
        GlStateManager.enableRescaleNormal();
        RenderHelper.enableStandardItemLighting();
        GlStateManager.pushMatrix();
        try {
            itemToRender = stack;
            GlStateManager.disableCull();
            float equip = 1.0F - (boop$previousOffhandEquipped
                    + (boop$offhandEquipped - boop$previousOffhandEquipped) * partialTicks);
            boolean using = ViaOffhandState.using(mc.thePlayer)
                    && ViaOffhandState.get(mc.thePlayer) == stack;
            if (ViaModernItemUsePhysics.isShield(stack)) {
                ViaModernShieldRenderer.renderFirstPerson(mc.thePlayer, stack, true, using, equip,
                        using ? 0F : ViaOffhandState.swingProgress(mc.thePlayer, partialTicks));
                return;
            }
            if (ViaModernWeaponRenderer.handles(stack)) {
                ViaModernWeaponRenderer.renderFirstPerson(mc.thePlayer, stack, true, equip,
                        ViaOffhandState.swingProgress(mc.thePlayer, partialTicks), partialTicks);
                return;
            }
            GlStateManager.scale(-1.0F, 1.0F, 1.0F);
            EnumAction action = ViaModernItemUsePhysics.isShield(stack) ? EnumAction.BLOCK : stack.getItemUseAction();
            if (using && (action == EnumAction.EAT || action == EnumAction.DRINK)) {
                boop$offhandDrink(mc.thePlayer, partialTicks);
            }
            boop$offhandTransform(equip, using ? 0.0F : ViaOffhandState.swingProgress(mc.thePlayer, partialTicks));
            if (using && action == EnumAction.BLOCK) boop$offhandBlock();
            else if (using && action == EnumAction.BOW) boop$offhandBow(partialTicks, mc.thePlayer);
            ((ItemRenderer) (Object) this).renderItem(mc.thePlayer, stack,
                    ItemCameraTransforms.TransformType.FIRST_PERSON);
        } finally {
            itemToRender = saved;
            GlStateManager.popMatrix();
            if (culling) GlStateManager.enableCull();
            else GlStateManager.disableCull();
            GlStateManager.disableRescaleNormal();
            RenderHelper.disableStandardItemLighting();
        }
    }
}
