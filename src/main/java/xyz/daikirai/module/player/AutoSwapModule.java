package xyz.daikirai.module.player;

import net.minecraft.client.Minecraft;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import xyz.daikirai.client.Overlay;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.util.ItemUtils;
import xyz.daikirai.util.PlayerUtils;
import xyz.daikirai.util.SwapSlot;

public class AutoSwapModule extends Module {
   public static SliderSetting switchAt;
   public static ButtonSetting onlySameType;
   public static ButtonSetting spoofItem;
   public static ButtonSetting swapToGreater;
   public static boolean swapped;

   public AutoSwapModule(int key) {
      super("AutoSwap", Category.player, key);
   }

   @Override
   public void link() {
      switchAt = (SliderSetting)ModuleManager.setting(this, "Switch at");
      onlySameType = (ButtonSetting)ModuleManager.setting(this, "Only same type");
      spoofItem = (ButtonSetting)ModuleManager.setting(this, "Spoof item");
      swapToGreater = (ButtonSetting)ModuleManager.setting(this, "Swap to greater stack");
   }

   public static void swap(SwapSlot origin) {
      Minecraft mc = Minecraft.func_71410_x();
      swapped = false;
      if (!Overlay.screenOpen()) {
         ItemStack held = mc.field_71439_g.func_70694_bm();
         boolean isBlock = ItemUtils.isScaffoldBlock(held);
         if (swapToGreater.enabled || !isBlock || !(held.field_77994_a > switchAt.getInput())) {
            PlayerUtils.clearEmptyStacks();
            int best = -1;
            int slot = -1;

            for (int i = InventoryPlayer.func_70451_h() - 1; i >= 0; i--) {
               if (i != mc.field_71439_g.field_71071_by.field_70461_c) {
                  ItemStack s = mc.field_71439_g.field_71071_by.func_70301_a(i);
                  if (s != null
                     && s.func_77973_b() instanceof ItemBlock
                     && best < s.field_77994_a
                     && (!isBlock || held.field_77994_a < s.field_77994_a && (!onlySameType.enabled || held.func_77973_b() == s.func_77973_b()))
                     && ItemUtils.isScaffoldBlock(s)) {
                     best = s.field_77994_a;
                     slot = i;
                  }
               }
            }

            if (slot != -1 && mc.field_71439_g.field_71071_by.field_70461_c != slot) {
               PlayerUtils.setSlot(slot, false);
               swapped = true;
            }
         }
      }
   }

   public static void restore(SwapSlot origin, boolean swapBack) {
      swapped = false;
      if (origin.slot != -1) {
         int n = origin.slot;
         origin.slot = -1;
         if (swapBack && !Overlay.screenOpen()) {
            Minecraft.func_71410_x().field_71439_g.field_71071_by.field_70461_c = n;
         }
      }
   }

   public static int countBlocks() {
      int n = 0;

      for (int i = 0; i < InventoryPlayer.func_70451_h(); i++) {
         ItemStack s = Minecraft.func_71410_x().field_71439_g.field_71071_by.func_70301_a(i);
         if (ItemUtils.isScaffoldBlock(s)) {
            n += s.field_77994_a;
         }
      }

      return n;
   }

   public static void remember(SwapSlot origin) {
      origin.slot = Minecraft.func_71410_x().field_71439_g.field_71071_by.field_70461_c;
      if (AutoToolModule.previousSlot != -1) {
         origin.slot = AutoToolModule.previousSlot;
      }
   }
}
