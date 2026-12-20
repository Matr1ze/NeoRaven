package xyz.daikirai.client;

import java.lang.ref.WeakReference;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.entity.DataWatcher.WatchableObject;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBow;
import net.minecraft.item.ItemFood;
import net.minecraft.item.ItemPotion;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
import net.minecraft.network.play.server.S1CPacketEntityMetadata;

public final class BlockRateTracker {
   private static final int WINDOW_TICKS = 20;
   private static final int WINDOW_MASK = 1048575;
   private static final int USING_ITEM_FLAG = 16;
   private static WeakReference<EntityPlayerSP> player = new WeakReference<>(null);
   private static boolean usingItem;
   private static int samples;
   private static int sampleCount;

   private BlockRateTracker() {
   }

   public static void sample(EntityPlayerSP current) {
      track(current);
      int blocking = usingItem && holdsSword(current) ? 1 : 0;
      samples = (samples << 1 | blocking) & 1048575;
      sampleCount = Math.min(sampleCount + 1, 20);
   }

   public static float fraction(EntityPlayerSP current) {
      track(current);
      return sampleCount == 0 ? 0.0F : (float)Integer.bitCount(samples) / sampleCount;
   }

   public static boolean holdsSword(EntityPlayerSP current) {
      ItemStack held = current.func_70694_bm();
      return held != null && held.func_77973_b() instanceof ItemSword;
   }

   public static void metadataReceived(S1CPacketEntityMetadata packet) {
      EntityPlayerSP current = Minecraft.func_71410_x().field_71439_g;
      if (current != null && current.func_145782_y() == packet.func_149375_d()) {
         List<WatchableObject> updates = packet.func_149376_c();
         if (updates != null) {
            for (WatchableObject entry : updates) {
               if (entry.func_75672_a() == 0 && entry.func_75674_c() == 0) {
                  track(current);
                  ItemStack held = current.func_70694_bm();
                  Item item = held == null ? null : held.func_77973_b();
                  usingItem = ((Byte)entry.func_75669_b() & 16) != 0
                     && (item instanceof ItemSword || item instanceof ItemBow || item instanceof ItemFood || item instanceof ItemPotion);
                  return;
               }
            }
         }
      }
   }

   public static void equipmentReceived(int entityId) {
      EntityPlayerSP current = Minecraft.func_71410_x().field_71439_g;
      if (current != null && current.func_145782_y() == entityId) {
         track(current);
         usingItem = false;
      }
   }

   private static void track(EntityPlayerSP current) {
      if (current != player.get()) {
         player = new WeakReference<>(current);
         usingItem = false;
         samples = 0;
         sampleCount = 0;
      }
   }
}
