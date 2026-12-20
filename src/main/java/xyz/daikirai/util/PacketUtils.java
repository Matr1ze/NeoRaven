package xyz.daikirai.util;

import net.minecraft.client.Minecraft;
import net.minecraft.network.Packet;
import net.minecraft.network.play.client.C02PacketUseEntity;
import net.minecraft.network.play.client.C03PacketPlayer;
import net.minecraft.network.play.client.C07PacketPlayerDigging;
import net.minecraft.network.play.client.C08PacketPlayerBlockPlacement;
import net.minecraft.network.play.client.C09PacketHeldItemChange;
import net.minecraft.network.play.client.C0APacketAnimation;
import net.minecraft.network.play.client.C0DPacketCloseWindow;
import net.minecraft.network.play.client.C0EPacketClickWindow;
import net.minecraft.network.play.client.C16PacketClientStatus;
import net.minecraft.network.play.client.C02PacketUseEntity.Action;
import net.minecraft.network.play.client.C16PacketClientStatus.EnumState;
import net.minecraft.network.play.server.S09PacketHeldItemChange;
import net.minecraft.network.play.server.S12PacketEntityVelocity;
import net.minecraft.network.play.server.S27PacketExplosion;
import xyz.daikirai.hook.Hooks;

public final class PacketUtils {
   private static final Minecraft mc = Minecraft.func_71410_x();
   public static Packet<?> sending;
   public static Packet<?> sendingNoEvent;
   public static Packet<?> sendingQueued;
   public static Packet<?> sendingSkipScripts;
   public static volatile Packet<?> reprocessing;
   public static boolean sentCloseWindow;
   public static boolean sentOpenInventory;
   public static boolean sentClickWindow;
   public static boolean sentDigging;
   public static boolean sentAnyDigging;
   public static boolean sentBlockPlace;
   public static boolean sentAnyPlacement;
   public static boolean sentInteractAt;
   public static boolean sentUseEntity;
   public static boolean sentAttack;
   public static boolean sentSwing;
   public static int slotChanges;
   public static int serverSlot;
   public static int previousServerSlot;
   public static int lastUse = -1;
   public static boolean sentPlacementPost;
   public static boolean sentUseEntityPost;
   public static int slotPost;
   public static int previousSlotPost;
   public static int slotChangesPost;
   public static long lastPosLook;
   public static long lastExplosion;
   public static long lastVelocity;

   private PacketUtils() {
   }

   public static void send(Packet<?> packet) {
      sending = packet;
      mc.func_147114_u().func_147297_a(sending);
      sending = null;
   }

   public static void sendNoEvent(Packet<?> packet) {
      sendingNoEvent = packet;
      send(sendingNoEvent);
      sendingNoEvent = null;
   }

   public static void sendQueued(Packet<?> packet) {
      sendingQueued = packet;
      sendNoEvent(sendingQueued);
      sendingQueued = null;
   }

   public static void sendSkipScripts(Packet<?> packet) {
      sendingSkipScripts = packet;
      send(sendingSkipScripts);
      sendingSkipScripts = null;
   }

   public static void sendThroughLag(Packet<?> packet) {
      if (Hooks.lagPassesOutbound(packet)) {
         sendNoEvent(packet);
      }
   }

   public static void receive(Packet<?> packet) {
      Hooks.onReceive(packet, mc.func_147114_u().func_147298_b().func_150729_e());
   }

   public static void receiveNoEvent(Packet packet) {
      try {
         packet.func_148833_a(mc.func_147114_u().func_147298_b().func_150729_e());
      } catch (Exception var2) {
      }
   }

   public static void resetLastUse() {
      slotChangesPost = 0;
      lastUse = -1;
   }

   public static void track(Packet<?> packet) {
      if (packet instanceof C03PacketPlayer) {
         sentCloseWindow = false;
         sentOpenInventory = false;
         sentClickWindow = false;
         sentDigging = false;
         sentAnyDigging = false;
         sentBlockPlace = false;
         sentAnyPlacement = false;
         sentInteractAt = false;
         sentUseEntity = false;
         sentAttack = false;
         sentSwing = false;
         slotChanges = 0;
      } else if (packet instanceof C0APacketAnimation) {
         sentSwing = true;
      } else if (packet instanceof C02PacketUseEntity) {
         sentUseEntity = true;
         Action action = ((C02PacketUseEntity)packet).func_149565_c();
         if (action == Action.ATTACK) {
            sentAttack = true;
         } else if (action == Action.INTERACT_AT) {
            sentInteractAt = true;
         }
      } else if (packet instanceof C08PacketPlayerBlockPlacement) {
         sentAnyPlacement = true;
         if (((C08PacketPlayerBlockPlacement)packet).func_149568_f() == 255) {
            lastUse = 1;
         } else {
            sentBlockPlace = true;
         }
      } else if (packet instanceof C07PacketPlayerDigging) {
         sentAnyDigging = true;
         net.minecraft.network.play.client.C07PacketPlayerDigging.Action action = ((C07PacketPlayerDigging)packet).func_180762_c();
         if (action == net.minecraft.network.play.client.C07PacketPlayerDigging.Action.RELEASE_USE_ITEM) {
            lastUse = 2;
         } else if (action == net.minecraft.network.play.client.C07PacketPlayerDigging.Action.START_DESTROY_BLOCK
            || action == net.minecraft.network.play.client.C07PacketPlayerDigging.Action.STOP_DESTROY_BLOCK
            || action == net.minecraft.network.play.client.C07PacketPlayerDigging.Action.ABORT_DESTROY_BLOCK) {
            sentDigging = true;
         }
      } else if (packet instanceof C09PacketHeldItemChange) {
         previousServerSlot = serverSlot;
         serverSlot = ((C09PacketHeldItemChange)packet).func_149614_c();
         lastUse = 3;
         slotChanges++;
      } else if (packet instanceof C0DPacketCloseWindow) {
         sentCloseWindow = true;
      } else if (packet instanceof C0EPacketClickWindow) {
         sentClickWindow = true;
      } else if (packet instanceof C16PacketClientStatus && ((C16PacketClientStatus)packet).func_149435_c() == EnumState.OPEN_INVENTORY_ACHIEVEMENT) {
         sentOpenInventory = true;
      }
   }

   public static void trackPost(Packet<?> packet) {
      if (packet instanceof C03PacketPlayer) {
         sentPlacementPost = false;
         sentUseEntityPost = false;
      } else if (packet instanceof C02PacketUseEntity) {
         sentUseEntityPost = true;
      } else if (packet instanceof C08PacketPlayerBlockPlacement) {
         sentPlacementPost = true;
      } else if (packet instanceof C09PacketHeldItemChange) {
         previousSlotPost = slotPost;
         slotPost = ((C09PacketHeldItemChange)packet).func_149614_c();
         slotChangesPost++;
      }
   }

   public static void trackReceived(Packet<?> packet) {
      if (packet instanceof S09PacketHeldItemChange) {
         previousServerSlot = serverSlot;
         serverSlot = ((S09PacketHeldItemChange)packet).func_149385_c();
      } else if (packet instanceof S27PacketExplosion) {
         S27PacketExplosion p = (S27PacketExplosion)packet;
         if (mc.field_71439_g.func_70092_e(p.func_149148_f(), p.func_149143_g(), p.func_149145_h()) <= 25.0) {
            lastExplosion = System.currentTimeMillis();
         }
      }
   }

   public static boolean noUseOrDig() {
      return !sentUseEntity && !sentAnyDigging;
   }

   public static boolean noInteraction() {
      return !sentUseEntity && !sentAnyPlacement && !sentAnyDigging;
   }

   public static boolean noInteractionOrBreak() {
      return !sentUseEntity && !sentAnyPlacement && !sentDigging;
   }

   public static boolean noAttackPlaceOrDig() {
      return !sentAttack && !sentAnyPlacement && !sentAnyDigging;
   }

   public static boolean isKnockback(S12PacketEntityVelocity p) {
      return p.func_149410_e() > 0 && p.func_149410_e() < 4500;
   }
}
