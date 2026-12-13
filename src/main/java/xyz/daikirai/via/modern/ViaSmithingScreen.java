package xyz.daikirai.via.modern;

import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.resources.I18n;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.inventory.Slot;
import net.minecraft.util.IChatComponent;
import net.minecraft.util.ResourceLocation;

/** Uses native GuiContainer clicks, dragging, hotkeys, tooltips and server window ownership. */
public final class ViaSmithingScreen extends GuiContainer {
    private static final ResourceLocation TEXTURE = new ResourceLocation("textures/gui/container/inventory.png");
    private final String title;
    public ViaSmithingScreen(InventoryPlayer inventory, IChatComponent title) {
        super(new ViaSmithingContainer(inventory));
        this.title = title.getUnformattedText();
        this.ySize = 166;
    }
    @Override protected void drawGuiContainerBackgroundLayer(float partialTicks, int mouseX, int mouseY) {
        drawRect(guiLeft, guiTop, guiLeft + xSize, guiTop + ySize, 0xFF373737);
        drawRect(guiLeft + 1, guiTop + 1, guiLeft + xSize - 1, guiTop + ySize - 1, 0xFFF0F0F0);
        drawRect(guiLeft + 3, guiTop + 3, guiLeft + xSize - 3, guiTop + ySize - 3, 0xFFC6C6C6);
        GlStateManager.color(1F, 1F, 1F, 1F);
        mc.getTextureManager().bindTexture(TEXTURE);
        for (Object value : inventorySlots.inventorySlots) {
            Slot slot = (Slot) value;
            drawTexturedModalRect(guiLeft + slot.xDisplayPosition - 1, guiTop + slot.yDisplayPosition - 1, 143, 35, 18, 18);
        }
    }
    @Override protected void drawGuiContainerForegroundLayer(int mouseX, int mouseY) {
        fontRendererObj.drawString(title, 8, 6, 0x404040);
        fontRendererObj.drawString(I18n.format("container.inventory"), 8, 72, 0x404040);
        String[] labels = {"boop.smithing.template", "boop.smithing.base", "boop.smithing.addition", "boop.smithing.result"};
        for (int i = 0; i < labels.length; i++) {
            String label = I18n.format(labels[i]);
            int center = (i == 3 ? 144 : 26 + i * 36) + 8;
            fontRendererObj.drawString(label, center - fontRendererObj.getStringWidth(label) / 2, 23, 0x404040);
        }
    }
}
