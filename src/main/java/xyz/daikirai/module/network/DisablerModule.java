package xyz.daikirai.module.network;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.client.Minecraft;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
import net.minecraft.network.Packet;
import net.minecraft.network.play.client.C0DPacketCloseWindow;
import net.minecraft.network.play.client.C0EPacketClickWindow;
import net.minecraft.network.play.client.C16PacketClientStatus;
import net.minecraft.network.play.client.C16PacketClientStatus.EnumState;
import xyz.daikirai.client.Chat;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.util.ItemUtils;
import xyz.daikirai.util.PacketUtils;

public final class DisablerModule extends Module {
   private static final Minecraft mc = Minecraft.func_71410_x();
   private static final Random RANDOM = new Random();
   public static DisablerModule instance;
   private static SliderSetting mode;
   private static ButtonSetting inventory;
   private static ButtonSetting c09;
   private static SliderSetting secondSwordSlot;
   private final List<Packet<?>> inventoryPackets = new ArrayList<>();
   private static boolean c09Warned;

   public DisablerModule(int key) {
      super("Disabler", Category.other, key);
      instance = this;
   }

   @Override
   public void link() {
      mode = (SliderSetting)ModuleManager.setting(this, "Mode");
      inventory = (ButtonSetting)ModuleManager.setting(this, "Inventory");
      c09 = (ButtonSetting)ModuleManager.setting(this, "C09");
      secondSwordSlot = (SliderSetting)ModuleManager.setting(this, "SecondSwordSlot");
   }

   private static boolean prediction() {
      return mode == null || Math.round(mode.getInput()) == 0L;
   }

   @Override
   public String getInfo() {
      return mode == null ? "Prediction" : mode.options[(int)Math.round(mode.getInput())];
   }

   @Override
   public void onEnable() {
      if (prediction() && inventory != null && inventory.isToggled()) {
         Chat.print("§dDisabler: §7inventory packets are now predicted; Vanilla InvWalk is safe to use.");
      }

      c09Warned = false;
      this.reset();
   }

   @Override
   public void onDisable() {
      this.flush();
      this.reset();
   }

   private void reset() {
      this.inventoryPackets.clear();
      c09Warned = false;
   }

   private static boolean hasCompass() {
      if (mc.field_71439_g != null && mc.field_71439_g.field_71071_by != null) {
         for (int i = 0; i < 9; i++) {
            ItemStack stack = mc.field_71439_g.field_71071_by.func_70301_a(i);
            if (stack != null && stack.func_77977_a() != null && stack.func_77977_a().toLowerCase().contains("compass")) {
               return true;
            }
         }

         return false;
      } else {
         return false;
      }
   }

   @Override
   public boolean onSendPacket(Packet<?> packet) {
      if (!this.isEnabled() || mc.field_71439_g == null || mc.field_71439_g.field_71071_by == null) {
         return true;
      }

      if (!prediction() || inventory == null || !inventory.isToggled() || hasCompass()) {
         return true;
      }

      if (packet instanceof C16PacketClientStatus) {
         C16PacketClientStatus status = (C16PacketClientStatus)packet;
         if (status.func_149435_c() == EnumState.PERFORM_RESPAWN) {
            this.flush();
            return true;
         } else {
            this.inventoryPackets.add(packet);
            return false;
         }
      } else if (packet instanceof C0DPacketCloseWindow) {
         this.flush();
         return true;
      } else if (packet instanceof C0EPacketClickWindow) {
         this.inventoryPackets.add(packet);
         return false;
      } else {
         return true;
      }
   }

   private void flush() {
      if (!this.inventoryPackets.isEmpty()) {
         for (Packet<?> packet : this.inventoryPackets) {
            PacketUtils.sendNoEvent(packet);
         }

         this.inventoryPackets.clear();
      }
   }

   public static int getC09TargetSlot() {
      if (mode == null) {
         return -1;
      }

      if (instance != null && instance.isEnabled() && c09 != null && c09.isToggled()) {
         int preferredSlot = (int)Math.round(secondSwordSlot.getInput()) - 1;
         if (preferredSlot < 0 || preferredSlot > 8) {
            return -1;
         }

         if (mc.field_71439_g != null && mc.field_71439_g.field_71071_by != null && preferredSlot != mc.field_71439_g.field_71071_by.field_70461_c) {
            ItemStack stack = mc.field_71439_g.field_71071_by.func_70301_a(preferredSlot);
            if (stack != null && stack.func_77973_b() instanceof ItemSword) {
               c09Warned = false;
               return preferredSlot;
            }

            if (!c09Warned) {
               int mainSword = findMainSwordSlot();
               int secondSword = findSecondSwordSlot(mainSword);
               if (secondSword == -1) {
                  c09Warned = true;
                  Chat.print("§dDisabler: §7no second sword in the inventory, C09 swaps use the fallback slot.");
               }
            }

            return -1;
         } else {
            return -1;
         }
      } else {
         c09Warned = false;
         return -1;
      }
   }

   public static int getSwapSlot() {
      int target = getC09TargetSlot();
      if (target >= 0) {
         return target;
      }

      if (mc.field_71439_g != null && mc.field_71439_g.field_71071_by != null) {
         int slot = RANDOM.nextInt(9);

         while (slot == mc.field_71439_g.field_71071_by.field_70461_c) {
            slot = RANDOM.nextInt(9);
         }

         return slot;
      } else {
         return 0;
      }
   }

   public static int getAltSlot(int handle) {
      int target = getC09TargetSlot();
      return target >= 0 ? target : handle % 8 + 1;
   }

   private static int findMainSwordSlot() {
      if (mc.field_71439_g != null && mc.field_71439_g.field_71071_by != null) {
         for (int i = 0; i < 9; i++) {
            ItemStack stack = mc.field_71439_g.field_71071_by.func_70301_a(i);
            if (stack != null && ItemUtils.isSword(stack)) {
               return i;
            }
         }

         return -1;
      } else {
         return -1;
      }
   }

   public static int findSecondSwordSlot(int excludeSlot) {
      if (mc.field_71439_g != null && mc.field_71439_g.field_71071_by != null) {
         double bestDamage = 0.0;
         List<Integer> bestSlots = new ArrayList<>();

         for (int i = 0; i < 36; i++) {
            if (i != excludeSlot) {
               ItemStack stack = mc.field_71439_g.field_71071_by.func_70301_a(i);
               if (stack != null && ItemUtils.isSword(stack)) {
                  double damage = ItemUtils.attackDamage(stack);
                  if (damage >= bestDamage && damage > 0.0) {
                     if (damage > bestDamage) {
                        bestDamage = damage;
                        bestSlots.clear();
                     }

                     bestSlots.add(i);
                  }
               }
            }
         }

         if (bestSlots.isEmpty()) {
            return -1;
         } else {
            return bestSlots.size() == 1 ? bestSlots.get(0) : bestSlots.get(RANDOM.nextInt(bestSlots.size()));
         }
      } else {
         return -1;
      }
   }
}
