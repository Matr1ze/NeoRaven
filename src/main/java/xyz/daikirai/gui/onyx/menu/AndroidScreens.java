package xyz.daikirai.gui.onyx.menu;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiDisconnected;
import net.minecraft.client.gui.GuiIngameMenu;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.gui.GuiMultiplayer;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiSelectWorld;
import net.minecraft.client.multiplayer.GuiConnecting;

public final class AndroidScreens {
   private static AndroidMultiplayerScreen serverList;

   private AndroidScreens() {
   }

   static void rememberServerList(AndroidMultiplayerScreen list) {
      serverList = list;
   }

   public static boolean coversWorldLoading(Minecraft mc, boolean unloading) {
      return unloading && mc.field_71462_r instanceof AndroidMultiplayerScreen && ((AndroidMultiplayerScreen)mc.field_71462_r).handingOffToConnection()
         ? true
         : serverList != null && serverList.ownsConnection(mc.func_147104_D()) && (unloading || mc.field_71462_r instanceof GuiConnecting);
   }

   public static GuiScreen wrap(GuiScreen requested) {
      if (requested == null) {
         return null;
      }

      Minecraft mc = Minecraft.func_71410_x();
      if (requested.getClass() == GuiIngameMenu.class && mc.field_71441_e == null) {
         return MenuStyle.current() == MenuStyle.ANDROID ? new AndroidMainMenu() : new GuiMainMenu();
      }

      if (mc.field_71441_e != null && requested instanceof GuiMainMenu) {
         return new GuiIngameMenu();
      }

      if (MenuStyle.current() != MenuStyle.ANDROID) {
         serverList = null;
         return requested;
      }

      if (serverList != null && mc.field_71441_e == null) {
         boolean leftFromPause = requested.getClass() == GuiMultiplayer.class && mc.field_71462_r instanceof GuiIngameMenu;
         if (requested == serverList || leftFromPause) {
            AndroidMultiplayerScreen returning = serverList;
            serverList = null;
            returning.prepareServerReturn();
            return returning;
         }

         if (requested instanceof GuiMainMenu || requested instanceof GuiConnecting) {
            serverList = null;
         }
      }

      GuiScreen parent = parentFor(mc);
      if (requested.getClass() == GuiSelectWorld.class) {
         return new AndroidSelectWorldScreen(parent);
      } else {
         return requested.getClass() == GuiMultiplayer.class ? new AndroidMultiplayerScreen(parent) : requested;
      }
   }

   public static GuiScreen backgroundPicker(GuiScreen parent) {
      return new BackgroundScreen(parent);
   }

   public static boolean needsWorld(GuiScreen screen) {
      return screen instanceof GuiIngameMenu
         || screen instanceof GuiDisconnected
         || screen.getClass() == GuiMultiplayer.class
         || screen.getClass() == GuiSelectWorld.class;
   }

   private static GuiScreen parentFor(Minecraft mc) {
      GuiScreen current = mc.field_71462_r;
      if (current == null) {
         return null;
      } else if (needsWorld(current) || current instanceof AndroidListScreen) {
         return null;
      } else {
         return mc.field_71441_e == null && !(current instanceof GuiMainMenu) ? null : current;
      }
   }
}
