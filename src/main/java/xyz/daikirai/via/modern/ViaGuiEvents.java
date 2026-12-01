package xyz.daikirai.via.modern;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiMultiplayer;
import net.minecraftforge.client.event.GuiScreenEvent.ActionPerformedEvent;
import net.minecraftforge.client.event.GuiScreenEvent.InitGuiEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/**
 * Cross-version on the vanilla multiplayer screen: a "version" button next to "Accounts" opens a
 * picker listing every version a 1.8 client can reach through Via.
 *
 * <p>Ported from BetterMyau, where the button is a glass-styled component from that client's own UI
 * toolkit and the picker is a full glass screen. Boop has neither, so this uses a vanilla
 * {@link GuiButton} and {@link GuiVersionPicker}. The behaviour the rest of the port depends on is
 * unchanged: same button id, same position, and the click is cancelled so the vanilla screen does not
 * also act on it.</p>
 */
public final class ViaGuiEvents {
    private static final int BUTTON_ID = 0x5649; // "VI"

    @SubscribeEvent
    public void onInitGui(InitGuiEvent.Post event) {
        if (!(event.gui instanceof GuiMultiplayer)) return;
        // Left edge, level with the title bar. BetterMyau places this at width-212 (top right); here
        // it sits at x=6 so it does not cover the server list's own top-right cell, which already
        // carries a status icon on this screen.
        event.buttonList.add(new GuiButton(BUTTON_ID, 6, 6, 100, 20, label()));
    }

    @SubscribeEvent
    public void onAction(ActionPerformedEvent.Pre event) {
        if (!(event.gui instanceof GuiMultiplayer)) return;
        GuiButton button = event.button;
        if (button == null || button.id != BUTTON_ID) return;
        event.setCanceled(true);
        Minecraft.getMinecraft().displayGuiScreen(new GuiVersionPicker(event.gui));
    }

    private static String label() {
        return "版本: " + ViaUi.globalLabel();
    }
}
