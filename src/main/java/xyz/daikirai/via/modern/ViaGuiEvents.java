package xyz.daikirai.via.modern;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiMultiplayer;
import net.minecraftforge.client.event.GuiScreenEvent.ActionPerformedEvent.Pre;
import net.minecraftforge.client.event.GuiScreenEvent.InitGuiEvent.Post;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

public final class ViaGuiEvents {
   private static final int BUTTON_ID = 22089;

   @SubscribeEvent
   public void onInitGui(Post event) {
      if (event.gui instanceof GuiMultiplayer) {
         event.buttonList.add(new GuiButton(22089, 6, 6, 100, 20, label()));
      }
   }

   @SubscribeEvent
   public void onAction(Pre event) {
      if (event.gui instanceof GuiMultiplayer) {
         GuiButton button = event.button;
         if (button != null && button.field_146127_k == 22089) {
            event.setCanceled(true);
            Minecraft.func_71410_x().func_147108_a(new GuiVersionPicker(event.gui));
         }
      }
   }

   private static String label() {
      return "版本: " + ViaUi.globalLabel();
   }
}
