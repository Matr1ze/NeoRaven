package xyz.daikirai.via;

import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiMultiplayer;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

public final class ViaMenuButton {
    private static final int BUTTON_ID = 39218;

    @SubscribeEvent
    public void addButton(GuiScreenEvent.InitGuiEvent.Post event) {
        if (event.gui instanceof GuiMultiplayer) {
            // Keep this as the vanilla GuiButton class. MixinGuiButton recognizes vanilla
            // controls and gives them the same Material pill surface as the footer actions;
            // the old private subclass bypassed that renderer and stayed a square texture.
            event.buttonList.add(new GuiButton(BUTTON_ID, event.gui.width - 142, 5, 136, 20,
                    ViaCompatibility.protocolLabel()));
        }
    }

    @SubscribeEvent
    public void openSelector(GuiScreenEvent.ActionPerformedEvent.Pre event) {
        if (event.gui instanceof GuiMultiplayer && event.button != null && event.button.id == BUTTON_ID) {
            event.setCanceled(true);
            ViaCompatibility.openSelector(event.gui);
        }
    }
}
