package xyz.daikirai.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiChat;
import xyz.daikirai.gui.ClickGui;
import xyz.daikirai.gui.HudEditor;
import xyz.daikirai.module.SettingsModule;
import xyz.daikirai.module.render.WatermarkModule;

public final class Overlay {
   private static final Minecraft mc = Minecraft.func_71410_x();

   private Overlay() {
   }

   public static boolean canRender() {
      return Chat.inWorld()
         && !mc.field_71474_y.field_74330_P
         && !mc.field_71474_y.field_74319_N
         && (
            mc.field_71462_r == null
               || WatermarkModule.replacesChestScreen()
               || !SettingsModule.chatAsInventory.isToggled() && mc.field_71462_r instanceof GuiChat
         );
   }

   public static boolean screenOpen() {
      return mc.field_71462_r != null && !ownScreen() && (SettingsModule.chatAsInventory.isToggled() || !(mc.field_71462_r instanceof GuiChat));
   }

   public static boolean ownScreen() {
      return mc.field_71462_r instanceof ClickGui || mc.field_71462_r instanceof HudEditor;
   }
}
