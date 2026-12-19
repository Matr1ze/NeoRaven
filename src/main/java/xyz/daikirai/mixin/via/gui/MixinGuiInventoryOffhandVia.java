package xyz.daikirai.mixin.via.gui;

import xyz.daikirai.via.modern.ViaOffhandBridge;
import xyz.daikirai.via.modern.ViaOffhandInventory;
import xyz.daikirai.via.modern.ViaOffhandState;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.gui.inventory.GuiInventory;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.inventory.Container;
import net.minecraft.util.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** GuiContainer owns item rendering, tooltips, clicks, dragging, and keyboard interaction. */
@Mixin(GuiInventory.class)
public abstract class MixinGuiInventoryOffhandVia extends GuiContainer {
    private static final ResourceLocation boop$emptyOffhand = new ResourceLocation("minecraft:textures/gui/sprites/container/slot/shield.png");

    protected MixinGuiInventoryOffhandVia(Container container) { super(container); }

    @Inject(method = "initGui", at = @At("TAIL"), require = 1, expect = 1, allow = 1)
    private void boop$attachOffhand(CallbackInfo callback) {
        if (ViaOffhandBridge.active()) ViaOffhandInventory.attach(mc.thePlayer);
    }

    @Inject(method = "drawGuiContainerBackgroundLayer", at = @At("TAIL"), require = 1, expect = 1, allow = 1)
    private void boop$offhandBackground(float partialTicks, int mouseX, int mouseY, CallbackInfo callback) {
        if (!ViaOffhandBridge.active() || !ViaOffhandInventory.attached(mc.thePlayer)) return;
        GlStateManager.color(1F, 1F, 1F, 1F);
        mc.getTextureManager().bindTexture(inventoryBackground);
        // The crafting output is a complete slot even in packs with a continuous inventory panel.
        if (!xyz.daikirai.gui.onyx.render.ContainerGlass.styled(this)) {
            drawTexturedModalRect(guiLeft + ViaOffhandInventory.X - 1, guiTop + ViaOffhandInventory.Y - 1, 143, 35, 18, 18);
        }
        if (ViaOffhandState.get(mc.thePlayer) == null) {
            mc.getTextureManager().bindTexture(boop$emptyOffhand);
            GlStateManager.enableBlend();
            GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
            Gui.drawModalRectWithCustomSizedTexture(guiLeft + ViaOffhandInventory.X, guiTop + ViaOffhandInventory.Y, 0, 0, 16, 16, 16F, 16F);
            GlStateManager.disableBlend();
        }
    }
}
