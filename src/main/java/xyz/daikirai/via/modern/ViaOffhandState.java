package xyz.daikirai.via.modern;

import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;

public final class ViaOffhandState {
   private static final Map<EntityPlayer, ViaOffhandState.Entry> PLAYERS = new WeakHashMap<>();

   private ViaOffhandState() {
   }

   public static ItemStack get(EntityPlayer player) {
      ViaOffhandState.Entry entry = PLAYERS.get(player);
      return entry == null ? null : entry.item;
   }

   public static boolean using(EntityPlayer player) {
      ViaOffhandState.Entry entry = PLAYERS.get(player);
      return entry != null && entry.using && entry.item != null;
   }

   public static ItemStack useStack(EntityPlayer player) {
      return using(player) ? get(player) : null;
   }

   public static int useTicks(EntityPlayer player) {
      ViaOffhandState.Entry entry = PLAYERS.get(player);
      if (entry != null && entry.using) {
         return player.func_71039_bw() ? player.func_71052_bv() : entry.remaining;
      } else {
         return 0;
      }
   }

   public static float swingProgress(EntityPlayer player, float partialTicks) {
      ViaOffhandState.Entry entry = PLAYERS.get(player);
      if (entry == null) {
         return 0.0F;
      }

      float difference = entry.swing - entry.previousSwing;
      if (difference < 0.0F) {
         difference++;
      }

      return entry.previousSwing + difference * partialTicks;
   }

   public static void swing(EntityPlayer player) {
      ViaOffhandState.Entry entry = entry(player);
      if (entry.swingTicks < 0 || entry.swingTicks >= 3) {
         entry.swingTicks = 0;
      }
   }

   public static void begin(EntityPlayer player, int duration) {
      ViaOffhandState.Entry entry = entry(player);
      if (entry.item != null) {
         entry.using = true;
         entry.remaining = duration;
         player.func_71008_a(entry.item, duration);
      }
   }

   public static void stop(EntityPlayer player) {
      ViaOffhandState.Entry entry = PLAYERS.get(player);
      if (entry != null && entry.using) {
         entry.using = false;
         entry.remaining = 0;
         player.func_71041_bz();
      }
   }

   public static void released(EntityPlayer player) {
      ViaOffhandState.Entry entry = PLAYERS.get(player);
      if (entry != null) {
         entry.using = false;
         entry.remaining = 0;
      }
   }

   static void shieldCooldown(EntityPlayer player, int ticks) {
      entry(player).shieldCooldown = Math.max(0, ticks);
   }

   public static boolean shieldCoolingDown(EntityPlayer player) {
      ViaOffhandState.Entry entry = PLAYERS.get(player);
      return entry != null && entry.shieldCooldown > 0;
   }

   static void set(EntityPlayer player, ItemStack item) {
      ViaOffhandState.Entry entry = entry(player);
      ItemStack previous = entry.item;
      entry.item = item != null && item.field_77994_a > 0 ? item : null;
      if (entry.using
         && (
            !ViaModernItemUsePhysics.sameSourceItem(previous, entry.item)
               || ViaModernItemUsePhysics.awaitsServerCompletion(previous) && entry.item.field_77994_a < previous.field_77994_a
         )) {
         stop(player);
      }
   }

   static void setRemote(EntityPlayer player, ItemStack item) {
      ViaOffhandState.Entry entry = entry(player);
      if (entry.using && entry.item == null && item != null) {
         entry.remaining = ViaModernItemUsePhysics.continuousUseDuration(item);
      }

      entry.item = item != null && item.field_77994_a > 0 ? item : null;
   }

   static void remoteUse(EntityPlayer player, boolean using) {
      ViaOffhandState.Entry entry = entry(player);
      if (entry.using != using) {
         entry.using = using;
         entry.remaining = entry.using ? (entry.item == null ? 72000 : ViaModernItemUsePhysics.continuousUseDuration(entry.item)) : 0;
      }
   }

   static void tick(EntityPlayer localPlayer) {
      for (Map.Entry<EntityPlayer, ViaOffhandState.Entry> value : PLAYERS.entrySet()) {
         ViaOffhandState.Entry entry = value.getValue();
         entry.previousSwing = entry.swing;
         if (entry.swingTicks >= 0 && ++entry.swingTicks >= 6) {
            entry.swingTicks = -1;
         }

         entry.swing = entry.swingTicks < 0 ? 0.0F : entry.swingTicks / 6.0F;
         if (entry.using && entry.remaining > 0) {
            entry.remaining--;
         }

         if (entry.shieldCooldown > 0) {
            entry.shieldCooldown--;
         }

         if (value.getKey() == localPlayer && entry.using && !localPlayer.func_71039_bw()) {
            entry.using = false;
            entry.remaining = 0;
         }
      }
   }

   static void remove(EntityPlayer player) {
      if (player != null) {
         stop(player);
         PLAYERS.remove(player);
      }
   }

   static void clear() {
      PLAYERS.clear();
   }

   private static ViaOffhandState.Entry entry(EntityPlayer player) {
      ViaOffhandState.Entry entry = PLAYERS.get(player);
      if (entry == null) {
         entry = new ViaOffhandState.Entry();
         PLAYERS.put(player, entry);
      }

      return entry;
   }

   private static final class Entry {
      ItemStack item;
      boolean using;
      int remaining;
      int shieldCooldown;
      int swingTicks = -1;
      float swing;
      float previousSwing;

      private Entry() {
      }
   }
}
