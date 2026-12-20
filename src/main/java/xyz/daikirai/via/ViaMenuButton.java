package xyz.daikirai.via;

import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiMultiplayer;
import net.minecraftforge.client.event.GuiScreenEvent.ActionPerformedEvent.Pre;
import net.minecraftforge.client.event.GuiScreenEvent.InitGuiEvent.Post;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

public final class ViaMenuButton {
   private static final int BUTTON_ID = 39218;

   @SubscribeEvent
   public void addButton(Post event) {
      if (event.gui instanceof GuiMultiplayer) {
         event.buttonList.add(new GuiButton(39218, event.gui.field_146294_l - 142, 5, 136, 20, ViaCompatibility.protocolLabel()));
      }
   }

   @SubscribeEvent
   public void openSelector(Pre event) {
      if (event.gui instanceof GuiMultiplayer && event.button != null && event.button.field_146127_k == 39218) {
         event.setCanceled(true);
         ViaCompatibility.openSelector(event.gui);
      }
   }
}
