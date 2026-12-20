package xyz.daikirai.module.player;

import java.lang.reflect.Field;
import net.minecraft.client.Minecraft;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.network.Packet;
import net.minecraft.network.play.client.C08PacketPlayerBlockPlacement;
import net.minecraftforge.fml.relauncher.ReflectionHelper;
import org.lwjgl.input.Mouse;
import xyz.daikirai.gui.onyx.hud.ScaffoldBlockHud;
import xyz.daikirai.gui.onyx.render.HudTransition;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.util.PlayerUtils;
import xyz.daikirai.util.SwapSlot;

public class FastPlaceModule extends Module {
   public static FastPlaceModule instance;
   public static SliderSetting delay;
   public static SliderSetting minimumHoldTime;
   public static ButtonSetting allowLadders;
   public static ButtonSetting autoSwapBlocks;
   public static ButtonSetting blocksOnly;
   public static ButtonSetting pitchCheck;
   public static ButtonSetting showBlockCount;
   private static Field rightClickDelay;
   private static boolean active;
   private static long fadeInStart;
   private static long fadeOutStart;
   private static long holdStart;
   private static String countText;
   private static int lastSlot = -1;
   private static boolean lastHeldBlocks;
   private static final HudTransition COUNT_TRANSITION = new HudTransition();

   public FastPlaceModule(int key) {
      super("FastPlace", Category.player, key);
      instance = this;

      try {
         rightClickDelay = ReflectionHelper.findField(Minecraft.class, new String[]{"rightClickDelayTimer", "field_71467_ac"});
      } catch (Exception var3) {
      }
   }

   @Override
   public void link() {
      delay = (SliderSetting)ModuleManager.setting(this, "Delay");
      minimumHoldTime = (SliderSetting)ModuleManager.setting(this, "Minimum hold time");
      allowLadders = (ButtonSetting)ModuleManager.setting(this, "Allow ladders");
      autoSwapBlocks = (ButtonSetting)ModuleManager.setting(this, "Auto swap blocks");
      blocksOnly = (ButtonSetting)ModuleManager.setting(this, "Blocks only");
      pitchCheck = (ButtonSetting)ModuleManager.setting(this, "Pitch check");
      showBlockCount = (ButtonSetting)ModuleManager.setting(this, "Show block count");
   }

   public static String countText() {
      return countText;
   }

   public static Field rightClickDelayField() {
      return rightClickDelay;
   }

   @Override
   public boolean onSendPacket(Packet<?> packet) {
      if (!(packet instanceof C08PacketPlayerBlockPlacement)) {
         return true;
      }

      C08PacketPlayerBlockPlacement p = (C08PacketPlayerBlockPlacement)packet;
      return p.func_149568_f() != 255 || p.func_149574_g() == null || !(p.func_149574_g().func_77973_b() instanceof ItemBlock) || !(Math.random() > 0.4);
   }

   private static void setActive(boolean b) {
      if (b) {
         if (!active) {
            active = true;
            fadeInStart = System.currentTimeMillis();
         }
      } else if (active) {
         active = false;
         fadeOutStart = System.currentTimeMillis();
      }
   }

   private static void updateCount() {
      Minecraft mc = Minecraft.func_71410_x();
      int n = autoSwapBlocks.enabled ? AutoSwapModule.countBlocks() : mc.field_71439_g.func_70694_bm().field_77994_a;
      String color = null;
      if (n <= 5) {
         color = "§c";
      } else if (n <= 15) {
         color = "§6";
      } else if (n <= 25) {
         color = "§e";
      }

      if (color == null) {
         countText = n + " blocks";
      } else {
         countText = color + n + "§f blocks";
      }
   }

   public static void renderCount() {
      boolean requested = ModuleManager.enabled("FastPlace") != null
         && showBlockCount != null
         && showBlockCount.isToggled()
         && countText != null
         && ScaffoldModule.countText == null
         && !SafeWalkModule.scaffoldActive;
      COUNT_TRANSITION.render(requested, FastPlaceModule::drawCount);
      if (!requested && COUNT_TRANSITION.reveal() <= 0.0F) {
         countText = null;
      }
   }

   private static void drawCount() {
      if (countText != null) {
         Minecraft mc = Minecraft.func_71410_x();
         long now = System.currentTimeMillis();
         int alpha;
         if (ModuleManager.enabled("FastPlace") == null || !showBlockCount.isToggled()) {
            alpha = 240;
         } else if (active) {
            long l = now - fadeInStart;
            alpha = l < 125L ? (int)((float)l / 125.0F * 240.0F) : 240;
         } else {
            long l = now - fadeOutStart;
            if (l < 125L) {
               alpha = (int)(240.0F - (float)l / 125.0F * 240.0F);
            } else {
               alpha = 0;
               countText = null;
            }
         }

         if (alpha > 0) {
            ScaffoldBlockHud.drawClassic(mc, countText, alpha);
         }
      }
   }

   @Override
   public void onDisable() {
      setActive(false);
      lastHeldBlocks = false;
      holdStart = 0L;
   }

   @Override
   public void onUpdate() {
      Minecraft mc = Minecraft.func_71410_x();
      if (pitchCheck.enabled && mc.field_71439_g.field_70125_A < 65.0F) {
         setActive(false);
      } else {
         int slot = mc.field_71439_g.field_71071_by.field_70461_c;
         boolean blocks = PlayerUtils.holdingScaffoldBlock();
         if (autoSwapBlocks.enabled
            && (!blocks || mc.field_71439_g.func_70694_bm().field_77994_a <= AutoSwapModule.switchAt.getInput())
            && lastHeldBlocks
            && slot == lastSlot) {
            AutoSwapModule.swap(SwapSlot.FastPlace);
            blocks = PlayerUtils.holdingScaffoldBlock();
         }

         lastSlot = slot;
         lastHeldBlocks = blocks;
         if (blocks) {
            if (showBlockCount.enabled) {
               updateCount();
            }
         } else {
            ItemStack held = mc.field_71439_g.func_70694_bm();
            boolean ladder = held != null
               && held.func_77973_b() instanceof ItemBlock
               && ((ItemBlock)held.func_77973_b()).func_179223_d() == Blocks.field_150468_ap;
            if (blocksOnly.enabled && (!allowLadders.enabled || !ladder)) {
               setActive(false);
               return;
            }

            countText = null;
         }

         if (minimumHoldTime.isNotDefault()) {
            long now = System.currentTimeMillis();
            if (!Mouse.isButtonDown(1)) {
               holdStart = 0L;
               setActive(false);
               return;
            }

            if (holdStart == 0L) {
               holdStart = now;
            }

            if (now - holdStart < minimumHoldTime.getInput() - 10.0) {
               setActive(false);
               return;
            }
         }

         setActive(true);

         try {
            int d = (int)delay.getInput();
            if (d > 1) {
               if (rightClickDelay.getInt(mc) == 4) {
                  rightClickDelay.set(mc, d);
               }
            } else {
               rightClickDelay.set(mc, 1);
            }
         } catch (IllegalAccessException | IndexOutOfBoundsException var6) {
         }
      }
   }
}
