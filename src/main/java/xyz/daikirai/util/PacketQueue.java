package xyz.daikirai.util;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGameOver;
import net.minecraft.network.Packet;
import xyz.daikirai.hook.Hooks;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;

public final class PacketQueue {
   private static final Minecraft mc = Minecraft.func_71410_x();
   public static boolean active;
   private static int holders;
   private static final List<Packet<?>> held = new ArrayList<>();
   public static int ticks;

   private PacketQueue() {
   }

   public static void flush() {
      if (!held.isEmpty()) {
         for (Packet<?> p : held) {
            PacketUtils.sendQueued(p);
         }

         held.clear();
      }
   }

   public static void drop() {
      held.clear();
   }

   public static void open() {
      if (!active) {
         active = true;
         ticks = 0;
      }

      holders++;
   }

   public static void close() {
      if (active) {
         if (--holders <= 0) {
            if (blinking()) {
               holders = 1;
            } else {
               active = false;
               flush();
            }
         }
      }
   }

   public static void closeAll() {
      if (active) {
         holders = 1;
         close();
         Module blink = ModuleManager.get("Blink");
         if (blinking()) {
            blink.disable();
         }
      }
   }

   public static void onJoinWorld() {
      held.clear();
      closeAll();
   }

   public static void tick() {
      if (mc.field_71439_g != null && mc.field_71441_e != null && !(mc.field_71462_r instanceof GuiGameOver)) {
         ticks++;
         Module blink = ModuleManager.get("Blink");
         if (blinking()) {
            blink.onPacketQueueTick();
         }
      } else {
         held.clear();
         closeAll();
      }
   }

   public static boolean hold(Packet<?> packet) {
      if (mc.field_71439_g == null || mc.field_71441_e == null || mc.func_71356_B()) {
         return true;
      }

      if (!Hooks.finalSendCheck(packet)) {
         return false;
      }

      held.add(packet);
      Module blink = ModuleManager.get("Blink");
      if (blinking()) {
         blink.onPacketHeld(packet);
      }

      return false;
   }

   private static boolean blinking() {
      Module blink = ModuleManager.get("Blink");
      return blink != null && blink.isBlinking();
   }
}
