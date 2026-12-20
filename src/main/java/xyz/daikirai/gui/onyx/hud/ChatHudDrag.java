package xyz.daikirai.gui.onyx.hud;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraftforge.client.event.GuiOpenEvent;
import net.minecraftforge.client.event.GuiScreenEvent.MouseInputEvent.Pre;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent.Phase;
import net.minecraftforge.fml.common.gameevent.TickEvent.RenderTickEvent;
import org.lwjgl.input.Mouse;

public final class ChatHudDrag {
   private static GuiScreen screen;
   private static Object owner;
   private static boolean pressPending;
   private static int pressX;
   private static int pressY;
   private static float offsetX;
   private static float offsetY;

   @SubscribeEvent(priority = EventPriority.HIGHEST, receiveCanceled = true)
   public void onMouse(Pre event) {
      if (Mouse.getEventButton() == 0 && event.gui == Minecraft.func_71410_x().field_71462_r) {
         clear();
         if (event.gui instanceof GuiChat && Mouse.getEventButtonState()) {
            screen = event.gui;
            pressX = Mouse.getEventX();
            pressY = Mouse.getEventY();
            pressPending = true;
         }
      }
   }

   @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
   public void onMouseAfterControls(Pre event) {
      if (event.gui == screen && event.isCanceled() && Mouse.getEventButton() == 0 && owner == null) {
         pressPending = false;
      }
   }

   @SubscribeEvent(priority = EventPriority.LOWEST)
   public void onGuiOpen(GuiOpenEvent event) {
      if (event.gui != screen) {
         clear();
      }
   }

   @SubscribeEvent(priority = EventPriority.LOWEST)
   public void onRenderTick(RenderTickEvent event) {
      if (event.phase == Phase.END && screen != null) {
         pressPending = false;
         if (screen != Minecraft.func_71410_x().field_71462_r || !Mouse.isButtonDown(0)) {
            clear();
         }
      }
   }

   public static void update(Object widget, ScaledResolution resolution, float x, float y, float width, float height, ChatHudDrag.Move move) {
      update(widget, resolution.func_78326_a(), resolution.func_78328_b(), x, y, width, height, move);
   }

   public static void update(Object widget, float screenWidth, float screenHeight, float x, float y, float width, float height, ChatHudDrag.Move move) {
      Minecraft mc = Minecraft.func_71410_x();
      if (screen != null && screen == mc.field_71462_r && Mouse.isButtonDown(0)) {
         if (owner == widget) {
            float mouseX = Mouse.getX() * screenWidth / mc.field_71443_c;
            float mouseY = screenHeight - Mouse.getY() * screenHeight / mc.field_71440_d - 1.0F;
            move.to(mouseX - offsetX, mouseY - offsetY);
         } else if (pressPending) {
            float startX = pressX * screenWidth / mc.field_71443_c;
            float startY = screenHeight - pressY * screenHeight / mc.field_71440_d - 1.0F;
            if (startX >= x && startX < x + width && startY >= y && startY < y + height && claim(widget, mc.field_71462_r)) {
               offsetX = startX - x;
               offsetY = startY - y;
            }
         }
      }
   }

   public static boolean claim(Object widget, GuiScreen currentScreen) {
      if (pressPending && owner == null && screen == currentScreen) {
         owner = widget;
         pressPending = false;
         return true;
      } else {
         return false;
      }
   }

   public static boolean owns(Object widget) {
      return owner == widget && screen == Minecraft.func_71410_x().field_71462_r && Mouse.isButtonDown(0);
   }

   public static void release(Object widget) {
      if (owner == widget) {
         owner = null;
      }
   }

   private static void clear() {
      screen = null;
      owner = null;
      pressPending = false;
   }

   @FunctionalInterface
   public interface Move {
      void to(float var1, float var2);
   }
}
