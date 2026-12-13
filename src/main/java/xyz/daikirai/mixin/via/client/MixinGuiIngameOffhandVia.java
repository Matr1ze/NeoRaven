package xyz.daikirai.mixin.via.client;

import xyz.daikirai.gui.onyx.hud.Hotbar;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiIngame;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.entity.RenderItem;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Keeps the confirmed extra hand visible beside the existing nine-slot hotbar. */
@Mixin(GuiIngame.class)
public abstract class MixinGuiIngameOffhandVia {
    private static final ResourceLocation boop$offhandBackground = new ResourceLocation("minecraft:textures/gui/widgets.png");
    @Inject(method = "renderTooltip", at = @At("TAIL"), require = 1, expect = 1, allow = 1)
    private void boop$offhandSlot(ScaledResolution resolution, float partialTicks, CallbackInfo callback) {
        Minecraft minecraft = Minecraft.getMinecraft();
        ItemStack stack = Hotbar.offhandStack(false);
        if (stack == null) return;
        int x = resolution.getScaledWidth() / 2 - 120;
        int y = resolution.getScaledHeight() - 22;
        RenderItem renderer = minecraft.getRenderItem();
        float savedZ = renderer.zLevel;
        try {
            GlStateManager.color(1F, 1F, 1F, 1F);
            GlStateManager.enableBlend();
            GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
            minecraft.getTextureManager().bindTexture(boop$offhandBackground);
            // Join both ends of the active pack's hotbar into one matching 22x22 slot.
            Gui.drawModalRectWithCustomSizedTexture(x, y, 0, 0, 11, 22, 256F, 256F);
            Gui.drawModalRectWithCustomSizedTexture(x + 11, y, 171, 0, 11, 22, 256F, 256F);
            GlStateManager.enableRescaleNormal();
            RenderHelper.enableGUIStandardItemLighting();
            renderer.zLevel = 200.0F;
            renderer.renderItemAndEffectIntoGUI(stack, x + 3, y + 3);
            renderer.renderItemOverlays(minecraft.fontRendererObj, stack, x + 3, y + 3);
        } finally {
            renderer.zLevel = savedZ;
            RenderHelper.disableStandardItemLighting();
            GlStateManager.disableRescaleNormal();
            GlStateManager.disableBlend();
        }
    }
}
