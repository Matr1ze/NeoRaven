package xyz.daikirai.module.player;

import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.MovingObjectPosition.MovingObjectType;
import org.lwjgl.input.Mouse;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.util.BlockUtils;
import xyz.daikirai.util.ItemUtils;
import xyz.daikirai.util.PlayerUtils;

public class AutoToolModule extends Module {
   public static SliderSetting hoverDelay;
   public static ButtonSetting disableOnInteractable;
   public static ButtonSetting disableHoldingBlocks;
   public static ButtonSetting disableRightClick;
   public static ButtonSetting enableHoldingTools;
   public static ButtonSetting enableSneaking;
   public static ButtonSetting requireMouseDown;
   public static ButtonSetting spoofItem;
   public static ButtonSetting swapToPrevious;
   public static int previousSlot = -1;
   private boolean swapped;
   private long hoverTicks;

   @Override
   public int spoofedSlot() {
      return previousSlot;
   }

   public AutoToolModule(int key) {
      super("AutoTool", Category.player, key);
   }

   @Override
   public void link() {
      hoverDelay = (SliderSetting)ModuleManager.setting(this, "Hover delay");
      disableOnInteractable = (ButtonSetting)ModuleManager.setting(this, "Disable on interactable");
      disableHoldingBlocks = (ButtonSetting)ModuleManager.setting(this, "Disable while holding blocks");
      disableRightClick = (ButtonSetting)ModuleManager.setting(this, "Disable while right click");
      enableHoldingTools = (ButtonSetting)ModuleManager.setting(this, "Enable when holding tools");
      enableSneaking = (ButtonSetting)ModuleManager.setting(this, "Enable when sneaking");
      requireMouseDown = (ButtonSetting)ModuleManager.setting(this, "Require mouse down");
      spoofItem = (ButtonSetting)ModuleManager.setting(this, "Spoof item");
      swapToPrevious = (ButtonSetting)ModuleManager.setting(this, "Swap to previous slot");
   }

   @Override
   public void onUpdate() {
      Minecraft mc = Minecraft.func_71410_x();
      if (mc.field_71415_G
         && mc.field_71462_r == null
         && !ScaffoldModule.active
         && !AutoBlockinModule.active
         && (!disableHoldingBlocks.enabled || !PlayerUtils.holdingScaffoldBlock())
         && (!requireMouseDown.enabled || Mouse.isButtonDown(0))
         && (!disableRightClick.enabled || !Mouse.isButtonDown(1))) {
         boolean tools = enableHoldingTools.enabled;
         boolean sneak = enableSneaking.enabled;
         boolean ok = !tools && !sneak || sneak && mc.field_71439_g.func_70093_af() || tools && PlayerUtils.holdingTool();
         if (!ok) {
            swapBack();
            this.swapped = false;
         } else {
            MovingObjectPosition mop = mc.field_71476_x;
            if (mop == null || mop.field_72313_a != MovingObjectType.BLOCK) {
               this.hoverTicks = 0L;
               this.reset();
            } else if (hoverDelay.isAtMin() || !(++this.hoverTicks < hoverDelay.getInput())) {
               Block block = mc.field_71441_e.func_180495_p(mop.func_178782_a()).func_177230_c();
               if (disableOnInteractable.enabled && BlockUtils.isInteractable(block)) {
                  this.reset();
               } else {
                  if (!this.swapped && swapToPrevious.enabled) {
                     previousSlot = mc.field_71439_g.field_71071_by.field_70461_c;
                  }

                  this.swapped = true;
                  setSlot(ItemUtils.bestToolSlot(block));
               }
            }
         }
      } else {
         swapBack();
         this.swapped = false;
      }
   }

   public static void swapBack() {
      if (previousSlot != -1) {
         setSlot(previousSlot);
         previousSlot = -1;
      }
   }

   public static boolean setSlot(int n) {
      if (n == -1) {
         return false;
      }

      Minecraft.func_71410_x().field_71439_g.field_71071_by.field_70461_c = n;
      return true;
   }

   private void reset() {
      swapBack();
      this.swapped = false;
   }

   @Override
   public void onDisable() {
      this.hoverTicks = 0L;
      this.reset();
   }
}
