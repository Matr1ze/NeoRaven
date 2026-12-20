package xyz.daikirai.via.modern;

import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.minecraft.item.Item;
import com.viaversion.viaversion.api.protocol.version.ProtocolVersion;
import com.viaversion.viaversion.api.type.Types;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.ContainerBrewingStand;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.Packet;
import net.minecraft.network.PacketBuffer;
import net.minecraft.network.play.client.C0EPacketClickWindow;

public final class ViaInventoryBridge {
   private ViaInventoryBridge() {
   }

   public static boolean active() {
      ViaSession session = ViaClient.currentSession();
      return ViaInventoryProtocol.installed() && session != null && session.user.isActive() && session.target.newerThanOrEqualTo(ProtocolVersion.v1_17);
   }

   public static int stackLimit(ItemStack stack, int nativeLimit) {
      NBTTagCompound tag = stack == null ? null : stack.func_77978_p();
      if (tag != null && tag.func_150297_b("VV|DataComponents", 10)) {
         NBTTagCompound components = tag.func_74775_l("VV|DataComponents");
         if (components.func_150297_b("max_stack_size", 3)) {
            return Math.max(1, Math.min(99, components.func_74762_e("max_stack_size")));
         }
      }

      String source = ViaPearlCooldown.identity(stack);
      if ("minecraft:wind_charge".equals(source)) {
         return 64;
      } else {
         return !"minecraft:shield".equals(source) && !"minecraft:goat_horn".equals(source) ? nativeLimit : 1;
      }
   }

   public static ItemStack[] before(Container container) {
      ItemStack[] before = new ItemStack[container.field_75151_b.size()];

      for (int i = 0; i < before.length; i++) {
         ItemStack item = container.func_75139_a(i).func_75211_c();
         before[i] = item == null ? null : item.func_77946_l();
      }

      return before;
   }

   public static ItemStack click(Container container, int index, int button, int mode, EntityPlayer player) {
      if (mode == 2 && index >= 0 && index < container.field_75151_b.size() && (button >= 0 && button < 9 || button == 40)) {
         Slot slot = container.func_75139_a(index);
         if (button == 40 ? !(slot.field_75224_c instanceof ViaOffhandInventory) : !slot.func_75217_a(player.field_71071_by, button)) {
            ItemStack hotbar = button == 40 ? ViaOffhandState.get(player) : player.field_71071_by.func_70301_a(button);
            ItemStack clicked = slot.func_75211_c();
            if (hotbar == null) {
               if (clicked != null && slot.func_82869_a(player)) {
                  ItemStack taken = slot.func_75209_a(clicked.field_77994_a);
                  setSwapItem(player, button, taken);
                  slot.func_75215_d(null);
                  slot.func_82870_a(player, taken);
               }
            } else if (slot.func_75214_a(hotbar) && (clicked == null || slot.func_82869_a(player))) {
               int limit = Math.min(hotbar.func_77976_d(), slot.func_178170_b(hotbar));
               if (limit <= 0) {
                  return null;
               }

               if (hotbar.field_77994_a > limit) {
                  slot.func_75215_d(hotbar.func_77979_a(limit));
                  if (clicked != null) {
                     slot.func_82870_a(player, clicked);
                     if (!player.field_71071_by.func_70441_a(clicked)) {
                        player.func_71019_a(clicked, true);
                     }
                  }
               } else {
                  setSwapItem(player, button, clicked);
                  slot.func_75215_d(hotbar);
                  if (clicked != null) {
                     slot.func_82870_a(player, clicked);
                  }
               }
            }

            return null;
         } else {
            return null;
         }
      } else {
         return container.func_75144_a(index, button, mode, player);
      }
   }

   private static void setSwapItem(EntityPlayer player, int button, ItemStack stack) {
      if (button == 40) {
         ViaOffhandState.set(player, stack);
      } else {
         player.field_71071_by.func_70299_a(button, stack);
      }

      player.field_71071_by.func_70296_d();
   }

   public static ViaInventoryBridge.Prediction after(Container container, EntityPlayer player, ItemStack[] before) {
      Map<Short, Item> changed = new LinkedHashMap<>();

      for (int i = 0; i < before.length; i++) {
         ItemStack now = container.func_75139_a(i).func_75211_c();
         if (!ItemStack.func_77989_b(before[i], now)) {
            int slot = container instanceof ContainerBrewingStand && i >= 4 ? i + 1 : i;
            changed.put((short)slot, encode(now));
         }
      }

      return new ViaInventoryBridge.Prediction(changed, encode(player.field_71071_by.func_70445_o()));
   }

   public static void attach(Packet<?> packet, ViaInventoryBridge.Prediction prediction) {
      if (prediction != null && packet instanceof C0EPacketClickWindow && active()) {
         record(ViaClient.currentSession().user, (C0EPacketClickWindow)packet, prediction);
      }
   }

   static void record(UserConnection user, C0EPacketClickWindow packet, ViaInventoryBridge.Prediction prediction) {
      ViaInventoryProtocol.storage(user).record(packet.func_149548_c(), packet.func_149547_f(), packet.func_149543_e(), packet.func_149542_h(), prediction);
   }

   private static Item encode(ItemStack stack) {
      ByteBuf bytes = Unpooled.buffer();

      try {
         new PacketBuffer(bytes).func_150788_a(stack == null ? null : stack.func_77946_l());
         return Types.ITEM1_8.read(bytes);
      } catch (Exception failure) {
         throw new IllegalStateException("Could not preserve a native inventory prediction", failure);
      } finally {
         bytes.release();
      }
   }

   public static final class Prediction {
      final Map<Short, Item> changed;
      final Item carried;

      Prediction(Map<Short, Item> changed, Item carried) {
         this.changed = changed;
         this.carried = carried;
      }
   }
}
