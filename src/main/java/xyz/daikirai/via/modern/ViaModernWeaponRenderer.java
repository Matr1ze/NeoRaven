package xyz.daikirai.via.modern;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.entity.RenderItem;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms;
import net.minecraft.client.renderer.block.model.ItemTransformVec3f;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.resources.model.IBakedModel;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.init.Items;
import net.minecraft.potion.Potion;
import net.minecraft.nbt.NBTTagCompound;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL14;

/** Hand and kinetic-use transforms from the local vanilla 26.3 client reference. */
public final class ViaModernWeaponRenderer {
    private static final float RAD = (float) Math.PI / 180F;
    private static final String SPEAR_ID = "VB|Protocol1_21_11To1_21_9|id";
    private static final String BACKUP = "VB|Protocol1_21_11To1_21_9|backup";
    private ViaModernWeaponRenderer() { }

    public static boolean handles(ItemStack stack) {
        return ViaModernItemUsePhysics.isCrossbow(stack) || ViaModernItemUsePhysics.isSpear(stack);
    }

    public static boolean shouldRenderHand(EntityPlayer player, boolean left) {
        ItemStack main = player.getHeldItem(), off = ViaOffhandState.get(player);
        if (player.getItemInUseCount() <= 0 && !ViaOffhandState.using(player))
            return !left || !ViaModernItemUsePhysics.isChargedCrossbow(main);
        boolean offUsing = ViaOffhandState.using(player);
        ItemStack active = offUsing ? off : player.getItemInUse();
        if (active != null && (active.getItem() == Items.bow || ViaModernItemUsePhysics.isCrossbow(active)))
            return left == offUsing;
        return !left || offUsing || !ViaModernItemUsePhysics.isChargedCrossbow(off);
    }

    public static int spearSwingDuration(EntityPlayer player, int ordinary) {
        ItemStack stack = player.getHeldItem();
        if (!ViaOffhandBridge.active() || !ViaModernItemUsePhysics.isSpear(stack)) return ordinary;
        int[] duration = {13, 15, 17, 19, 19, 21, 23};
        int index = Math.max(0, Math.min(6, stack.getTagCompound().getInteger(SPEAR_ID) - 1296));
        NBTTagCompound backup = stack.getTagCompound().getCompoundTag(BACKUP);
        int ticks = backup.hasKey("attack_animation", 10)
                ? backup.getCompoundTag("attack_animation").getInteger("duration") : duration[index];
        if (player.isPotionActive(Potion.digSpeed)) ticks -= 1 + player.getActivePotionEffect(Potion.digSpeed).getAmplifier();
        else if (player.isPotionActive(Potion.digSlowdown)) ticks += 2 * (1 + player.getActivePotionEffect(Potion.digSlowdown).getAmplifier());
        return Math.max(1, ticks);
    }

    public static boolean using(EntityPlayer player, ItemStack stack, boolean left) {
        return stack != null && (left ? ViaOffhandState.using(player)
                && ViaModernItemUsePhysics.sameSourceItem(ViaOffhandState.get(player), stack)
                && ViaOffhandState.useTicks(player) > 0
                : !ViaOffhandState.using(player) && player.getItemInUseCount() > 0
                && ViaModernItemUsePhysics.sameSourceItem(player.getItemInUse(), stack));
    }

    static float elapsed(EntityPlayer player, ItemStack stack, boolean left, float partial) {
        if (!using(player, stack, left)) return 0F;
        int remaining = left ? ViaOffhandState.useTicks(player) : player.getItemInUseCount();
        return Math.max(0F, ViaModernItemUsePhysics.continuousUseDuration(stack) - remaining + partial - 1F);
    }

    public static void renderFirstPerson(EntityPlayer player, ItemStack stack, boolean left,
                                          float equip, float swing, float partial) {
        int side = left ? -1 : 1;
        boolean using = using(player, stack, left);
        boolean spear = ViaModernItemUsePhysics.isSpear(stack);
        // A spear's custom use transform owns its complete arm anchor (no equip offset).
        GlStateManager.translate(side * .56F, -.52F - (spear && using ? 0F : equip * (spear ? 1.95F : 1F) * .6F), -.72F);
        if (!spear) {
            boolean charged = ViaModernItemUsePhysics.isChargedCrossbow(stack);
            if (using && !charged) {
                float time = elapsed(player, stack, left, partial);
                float power = clamp(time / ViaModernItemModels.crossbowChargeDuration(stack));
                GlStateManager.translate(side * -.4785682F, -.094387F, .05731531F);
                GlStateManager.rotate(-11.935F, 1F, 0F, 0F);
                GlStateManager.rotate(side * 65.3F, 0F, 1F, 0F);
                GlStateManager.rotate(side * -9.785F, 0F, 0F, 1F);
                if (power > .1F) GlStateManager.translate(0F, (float)Math.sin((time - .1F) * 1.3F) * (power - .1F) * .004F, 0F);
                GlStateManager.translate(0F, 0F, power * .04F);
                GlStateManager.scale(1F, 1F, 1F + power * .2F);
                GlStateManager.rotate(side * -45F, 0F, 1F, 0F);
            } else {
                swing(side, swing);
                if (charged && swing < .001F && !left) {
                    GlStateManager.translate(side * -.641864F, 0F, 0F);
                    GlStateManager.rotate(side * 10F, 0F, 1F, 0F);
                }
            }
        } else if (using) firstPersonUse(side, new SpearParams(stack, elapsed(player, stack, left, partial)));
        else firstPersonStab(side, swing);
        renderModel(player, stack, left, false);
    }

    private static void swing(int side, float swing) {
        float root = (float)Math.sqrt(swing);
        GlStateManager.translate(side * -.4F * (float)Math.sin(root * Math.PI),
                .2F * (float)Math.sin(root * Math.PI * 2), -.2F * (float)Math.sin(swing * Math.PI));
        GlStateManager.rotate(side * (45F - (float)Math.sin(swing * swing * Math.PI) * 20F), 0F, 1F, 0F);
        float amount = (float)Math.sin(root * Math.PI);
        GlStateManager.rotate(side * amount * -20F, 0F, 0F, 1F);
        GlStateManager.rotate(amount * -80F, 1F, 0F, 0F);
        GlStateManager.rotate(side * -45F, 0F, 1F, 0F);
    }

    private static void firstPersonStab(int side, float swing) {
        float prepare = inOutSine(progress(swing, 0F, .05F));
        float attack = outBack(progress(swing, .05F, .2F));
        float retract = inOutExpo(progress(swing, .4F, 1F));
        GlStateManager.translate(side * .1F * (prepare - attack), -.075F * (prepare - retract), .65F * (prepare - attack));
        GlStateManager.rotate(-70F * (prepare - retract), 1F, 0F, 0F);
        GlStateManager.translate(0F, 0F, -.25F * (retract - attack));
    }

    private static void firstPersonUse(int side, SpearParams p) {
        GlStateManager.translate(side * (p.raise * .15F - p.end * .05F - p.sway * .1F + p.slow * .005F),
                -p.raise * .075F + p.middle * .075F + p.fast * .01F,
                p.start * .05F - p.end * .05F + p.slow * .005F);
        around(-65F * inOutBack(p.raise) - 35F * p.lower + 100F * p.back - .5F * p.fast, 1F, 0F, 0F, 0F, .1F, 0F);
        around(side * (90F * progress(p.raise, .5F, .55F) - 90F * p.sway - 2F * p.slow), 0F, 1F, 0F, side * .15F, 0F, 0F);
    }

    /** Called after the modern hand anchor, before the item-model display transform. */
    public static void renderThirdPerson(EntityPlayer player, ItemStack stack, boolean left, float partial) {
        if (ViaModernItemUsePhysics.isSpear(stack)) {
            float swing = left ? ViaOffhandState.swingProgress(player, partial) : player.getSwingProgress(partial);
            float attack = square(progress(swing, .05F, .2F));
            float retract = inOutExpo(progress(swing, .4F, 1F));
            float forward = component(stack, "forward_movement", .38F);
            if (swing > 0F) {
                around(-70F * (attack - retract), 1F, 0F, 0F, 0F, -.125F, .125F);
                GlStateManager.translate(0F, forward * (attack - retract), 0F);
            }
            if (using(player, stack, left)) {
                SpearParams p = new SpearParams(stack, elapsed(player, stack, left, partial));
                GlStateManager.translate(0F, 0F, -forward * ((1F - outBack(1F - p.raise)) - p.back));
                around(-70F * (p.raise - p.back) + 40F * (attack - retract), 1F, 0F, 0F, 0F, -.03125F, .125F);
                around((left ? -1 : 1) * 90F * (p.raise - p.sway + 3F * retract + attack), 0F, 1F, 0F, 0F, 0F, .125F);
            }
        }
        renderModel(player, stack, left, true);
    }

    private static void renderModel(EntityPlayer player, ItemStack stack, boolean left, boolean third) {
        RenderItem renderer = Minecraft.getMinecraft().getRenderItem();
        IBakedModel base = renderer.getItemModelMesher().getItemModel(stack);
        IBakedModel model = ViaModernItemModels.selectEntityModel(stack, player,
                renderer.getItemModelMesher().getModelManager(), base);
        ItemTransformVec3f transform = model.getItemCameraTransforms().getTransform(third
                ? ItemCameraTransforms.TransformType.THIRD_PERSON : ItemCameraTransforms.TransformType.FIRST_PERSON);
        applyDisplay(transform, left, ViaModernItemUsePhysics.isCrossbow(stack), third);
        Minecraft.getMinecraft().getTextureManager().bindTexture(TextureMap.locationBlocksTexture);
        GlStateManager.color(1F, 1F, 1F, 1F);
        GlStateManager.enableAlpha();
        GlStateManager.alphaFunc(516, .1F);
        // 1.8 RenderItem.renderItem halves the geometry; modern models use full item coordinates.
        GlStateManager.scale(2F, 2F, 2F);
        renderLitModel(renderer, stack, model);
    }

    private static void renderLitModel(RenderItem renderer, ItemStack stack, IBakedModel model) {
        boolean frontLit = ViaModernItemUsePhysics.isSpear(stack);
        boolean lighting = frontLit && GL11.glIsEnabled(GL11.GL_LIGHTING);
        withItemBlending(new Runnable() {
            public void run() {
                withFrontLighting(frontLit, lighting, new Runnable() {
                    public void run() {
                        renderer.renderItem(stack, model);
                    }
                });
            }
        });
    }

    static void withItemBlending(Runnable draw) {
        boolean blending = GL11.glIsEnabled(GL11.GL_BLEND);
        int sourceRgb = GL11.glGetInteger(GL14.GL_BLEND_SRC_RGB);
        int destinationRgb = GL11.glGetInteger(GL14.GL_BLEND_DST_RGB);
        int sourceAlpha = GL11.glGetInteger(GL14.GL_BLEND_SRC_ALPHA);
        int destinationAlpha = GL11.glGetInteger(GL14.GL_BLEND_DST_ALPHA);
        GlStateManager.enableBlend();
        OpenGlHelper.glBlendFunc(770, 771, 1, 0);
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        try {
            // Match RenderItem.renderItemModelTransform: renderEffect changes the blend
            // function but never enables blending. Without it glint overwrites the texture.
            draw.run();
        } finally {
            // 1.8 blendFunc updates only its RGB cache although GL also changes alpha.
            // Restore actual factors first; then synchronize all four cached factors.
            OpenGlHelper.glBlendFunc(sourceRgb, destinationRgb, sourceAlpha, destinationAlpha);
            GlStateManager.tryBlendFuncSeparate(sourceRgb, destinationRgb, sourceAlpha, destinationAlpha);
            if (blending) GlStateManager.enableBlend();
            else GlStateManager.disableBlend();
        }
    }

    static void withFrontLighting(boolean frontLit, boolean lightingWasEnabled, Runnable draw) {
        if (frontLit) GlStateManager.disableLighting();
        try {
            // Modern generated spear sprites declare gui_light=front. 1.8's model baker
            // ignores that property, so skip directional diffuse shading for this flat sprite.
            draw.run();
        } finally {
            if (frontLit && lightingWasEnabled) GlStateManager.enableLighting();
        }
    }

    private static void applyDisplay(ItemTransformVec3f t, boolean left, boolean crossbow, boolean third) {
        float side = left ? -1F : 1F;
        GlStateManager.translate(side * t.translation.x, t.translation.y, t.translation.z);
        GlStateManager.rotate(t.rotation.x, 1F, 0F, 0F);
        // The crossbow's left display differs from mirroring the right JSON by exactly 90 degrees.
        GlStateManager.rotate(crossbow ? side * t.rotation.y : t.rotation.y, 0F, 1F, 0F);
        GlStateManager.rotate(crossbow ? (left ? -t.rotation.z - 90F : t.rotation.z) : t.rotation.z, 0F, 0F, 1F);
        GlStateManager.scale(t.scale.x, t.scale.y, t.scale.z);
    }

    public static void pose(ModelBiped model, EntityPlayer player, float partial) {
        ItemStack right = player.getHeldItem(), left = ViaOffhandState.get(player);
        if (ViaModernItemUsePhysics.isSpear(right)) spearArm(model, player, right, false, partial);
        if (ViaModernItemUsePhysics.isSpear(left)) spearArm(model, player, left, true, partial);
        boolean offUsing = ViaOffhandState.using(player);
        if (ViaModernItemUsePhysics.isCrossbow(offUsing ? left : right)
                && using(player, offUsing ? left : right, offUsing)) {
            crossbowArms(model, offUsing, true, elapsed(player, offUsing ? left : right, offUsing, partial),
                    ViaModernItemModels.crossbowChargeDuration(offUsing ? left : right));
        } else if (!player.isUsingItem() && !offUsing && player.getSwingProgress(partial) == 0F) {
            if (ViaModernItemUsePhysics.isChargedCrossbow(right)) crossbowArms(model, false, false, 0F, 1F);
            else if (ViaModernItemUsePhysics.isChargedCrossbow(left)) crossbowArms(model, true, false, 0F, 1F);
        }
    }

    private static void crossbowArms(ModelBiped model, boolean left, boolean charging, float ticks, float duration) {
        ModelRenderer holding = left ? model.bipedLeftArm : model.bipedRightArm;
        ModelRenderer other = left ? model.bipedRightArm : model.bipedLeftArm;
        int side = left ? -1 : 1;
        if (charging) {
            holding.rotateAngleY = side * -.8F;
            holding.rotateAngleX = -.97079635F;
            float p = clamp(ticks / duration);
            other.rotateAngleY = side * (.4F + .45F * p);
            other.rotateAngleX = holding.rotateAngleX + (-(float)Math.PI / 2F - holding.rotateAngleX) * p;
        } else {
            holding.rotateAngleY = side * -.3F + model.bipedHead.rotateAngleY;
            other.rotateAngleY = side * .6F + model.bipedHead.rotateAngleY;
            holding.rotateAngleX = -(float)Math.PI / 2F + model.bipedHead.rotateAngleX + .1F;
            other.rotateAngleX = -1.5F + model.bipedHead.rotateAngleX;
        }
    }

    private static void spearArm(ModelBiped model, EntityPlayer player, ItemStack stack, boolean left, float partial) {
        ModelRenderer arm = left ? model.bipedLeftArm : model.bipedRightArm;
        int side = left ? -1 : 1;
        arm.rotateAngleY = Math.max(-60F * RAD, Math.min(60F * RAD, -.1F * side + model.bipedHead.rotateAngleY));
        float x = -(float)Math.PI / 2F + model.bipedHead.rotateAngleX + .8F;
        if (ViaElytraState.flying(player) || ViaSwimmingVisuals.amount(player, partial) > 0F) x -= .9599311F;
        arm.rotateAngleX = Math.max(-120F * RAD, Math.min(30F * RAD, x));
        float swing = left ? ViaOffhandState.swingProgress(player, partial) : player.getSwingProgress(partial);
        if (swing > 0F) {
            // Remove native sword swing; the spear has a forward stab rather than a downward slash.
            arm.rotateAngleY -= model.bipedBody.rotateAngleY;
            arm.rotateAngleZ = 0F;
            arm.rotateAngleX += RAD * (90F * inOutSine(progress(swing, 0F, .05F))
                    - 120F * square(progress(swing, .05F, .2F)) + 30F * inOutExpo(progress(swing, .4F, 1F)));
        }
        if (using(player, stack, left)) {
            SpearParams p = new SpearParams(stack, elapsed(player, stack, left, partial));
            arm.rotateAngleY -= side * p.fast * RAD * p.intensity;
            arm.rotateAngleZ -= side * p.slow * RAD * p.intensity * .5F;
            arm.rotateAngleX += RAD * (-40F * p.start + 30F * p.middle - 20F * p.end
                    + 20F * p.lower + 10F * p.back + .6F * p.slow * p.intensity);
        }
    }

    private static void around(float angle, float x, float y, float z, float px, float py, float pz) {
        GlStateManager.translate(px, py, pz);
        GlStateManager.rotate(angle, x, y, z);
        GlStateManager.translate(-px, -py, -pz);
    }

    static final class SpearParams {
        final float raise, start, middle, end, sway, lower, back, intensity, slow, fast;
        SpearParams(ItemStack stack, float ticks) {
            int id = stack.getTagCompound().getInteger(SPEAR_ID) - 1296;
            int[] delays = {15, 14, 13, 12, 14, 10, 8};
            int[] dismounts = {100, 90, 80, 50, 70, 60, 50};
            int[] knockbacks = {200, 180, 165, 135, 170, 130, 110};
            int[] damages = {300, 275, 250, 225, 275, 200, 175};
            id = Math.max(0, Math.min(6, id));
            float delay = component(stack, "delay_ticks", delays[id]);
            float dismount = conditionDuration(stack, "dismount_conditions", dismounts[id]) + delay;
            float knockback = conditionDuration(stack, "knockback_conditions", knockbacks[id]) + delay;
            float damage = conditionDuration(stack, "damage_conditions", damages[id]) + delay;
            raise = progress(ticks, 0F, delay);
            start = progress(raise, 0F, .5F); middle = progress(raise, .5F, .8F); end = progress(raise, .8F, 1F);
            sway = progress(ticks, dismount - 20F, dismount);
            lower = outCubic(inOutElastic(progress(ticks - 20F, knockback - 40F, knockback)));
            back = progress(ticks, damage - 5F, damage);
            intensity = 2F * outCirc(sway) - 2F * inCirc(back);
            slow = (float)Math.sin(ticks * 19F * RAD) * intensity;
            fast = (float)Math.sin(ticks * 30F * RAD) * intensity;
        }
    }

    private static NBTTagCompound kinetic(ItemStack stack) {
        NBTTagCompound root = stack.getTagCompound();
        NBTTagCompound backup = root == null ? null : root.getCompoundTag(BACKUP);
        return backup != null && backup.hasKey("kinetic_weapon", 10) ? backup.getCompoundTag("kinetic_weapon") : null;
    }
    private static float component(ItemStack stack, String key, float fallback) {
        NBTTagCompound kinetic = kinetic(stack);
        float value = kinetic != null && kinetic.hasKey(key, 99) ? kinetic.getFloat(key) : fallback;
        return Float.isFinite(value) && value >= 0F ? value : fallback;
    }
    private static float conditionDuration(ItemStack stack, String key, float fallback) {
        NBTTagCompound kinetic = kinetic(stack);
        if (kinetic == null) return fallback;
        if (!kinetic.hasKey(key, 10)) return 0F;
        return Math.max(0, kinetic.getCompoundTag(key).getInteger("max_duration_ticks"));
    }
    static float progress(float value, float start, float end) { return end == start ? value >= end ? 1F : 0F : clamp((value - start) / (end - start)); }
    private static float clamp(float p) { return Math.max(0F, Math.min(1F, p)); }
    private static float square(float p) { return p * p; }
    private static float inOutSine(float p) { return -((float)Math.cos(Math.PI * p) - 1F) / 2F; }
    private static float outBack(float p) { float q = p - 1F; return 1F + 2.70158F * q * q * q + 1.70158F * q * q; }
    private static float inOutBack(float p) { float c = 1.70158F * 1.525F; return p < .5F ? square(2F*p) * ((c+1F)*2F*p-c) / 2F : (square(2F*p-2F)*((c+1F)*(p*2F-2F)+c)+2F)/2F; }
    private static float inOutExpo(float p) { return p == 0F || p == 1F ? p : p < .5F ? (float)Math.pow(2, 20F*p-10F)/2F : (2F-(float)Math.pow(2,-20F*p+10F))/2F; }
    private static float outCubic(float p) { return 1F - (float)Math.pow(1F-p, 3); }
    private static float outCirc(float p) { return (float)Math.sqrt(1F-square(p-1F)); }
    private static float inCirc(float p) { return 1F-(float)Math.sqrt(1F-square(p)); }
    private static float inOutElastic(float p) {
        if (p == 0F || p == 1F) return p;
        double wave = Math.sin((20F*p-11.125F)*(2*Math.PI/4.5));
        return p < .5F ? (float)(-Math.pow(2,20F*p-10F)*wave/2) : (float)(Math.pow(2,-20F*p+10F)*wave/2+1);
    }
}
