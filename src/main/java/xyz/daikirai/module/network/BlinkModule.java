package xyz.daikirai.module.network;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityOtherPlayerMP;
import net.minecraft.item.ItemBlock;
import net.minecraft.network.Packet;
import net.minecraft.network.play.client.C02PacketUseEntity;
import net.minecraft.network.play.client.C07PacketPlayerDigging;
import net.minecraft.network.play.client.C08PacketPlayerBlockPlacement;
import net.minecraft.network.play.client.C0EPacketClickWindow;
import net.minecraft.network.play.client.C02PacketUseEntity.Action;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import xyz.daikirai.client.Chat;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.SettingsModule;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.util.PacketQueue;
import xyz.daikirai.util.Render3D;
import xyz.daikirai.util.Theme;

public class BlinkModule extends Module {
   public static BlinkModule instance;
   public static SliderSetting autoDisable;
   public static ButtonSetting cancelKnockback;
   public static ButtonSetting disableOnAttack;
   public static ButtonSetting disableOnInventory;
   public static ButtonSetting disableOnMine;
   public static ButtonSetting disableOnPlace;
   public static ButtonSetting showBlinkTicks;
   public static ButtonSetting showInitialPosition;
   public static boolean blinking;
   private static int ticks;
   public static String text;
   private static long stoppedAt;
   public static EntityOtherPlayerMP ghost;

   public BlinkModule(int key) {
      super("Blink", Category.network, key);
      instance = this;
   }

   @Override
   public void link() {
      autoDisable = (SliderSetting)ModuleManager.setting(this, "Auto-disable");
      cancelKnockback = (ButtonSetting)ModuleManager.setting(this, "Cancel knockback");
      disableOnAttack = (ButtonSetting)ModuleManager.setting(this, "Disable on attack");
      disableOnInventory = (ButtonSetting)ModuleManager.setting(this, "Disable on inventory");
      disableOnMine = (ButtonSetting)ModuleManager.setting(this, "Disable on mine");
      disableOnPlace = (ButtonSetting)ModuleManager.setting(this, "Disable on place");
      showBlinkTicks = (ButtonSetting)ModuleManager.setting(this, "Show blink ticks");
      showInitialPosition = (ButtonSetting)ModuleManager.setting(this, "Show initial position");
   }

   @Override
   public void onPacketHeld(Packet<?> p) {
      if (p instanceof C02PacketUseEntity) {
         if (disableOnAttack.enabled && ((C02PacketUseEntity)p).func_149565_c() == Action.ATTACK) {
            instance.disable();
         }
      } else if (p instanceof C0EPacketClickWindow) {
         if (disableOnInventory.enabled) {
            instance.disable();
         }
      } else if (p instanceof C07PacketPlayerDigging) {
         C07PacketPlayerDigging d;
         if (disableOnMine.enabled
            && (
               (d = (C07PacketPlayerDigging)p).func_180762_c() == net.minecraft.network.play.client.C07PacketPlayerDigging.Action.START_DESTROY_BLOCK
                  || d.func_180762_c() == net.minecraft.network.play.client.C07PacketPlayerDigging.Action.STOP_DESTROY_BLOCK
            )) {
            instance.disable();
         }
      } else if (p instanceof C08PacketPlayerBlockPlacement && disableOnPlace.enabled) {
         C08PacketPlayerBlockPlacement c = (C08PacketPlayerBlockPlacement)p;
         if (c.func_149574_g() != null && c.func_149574_g().func_77973_b() instanceof ItemBlock && c.func_149568_f() != 255) {
            instance.disable();
         }
      }
   }

   @Override
   public void onEnable() {
      Minecraft mc = Minecraft.func_71410_x();
      setBlinking(true);
      if (showInitialPosition.enabled) {
         ghost = new EntityOtherPlayerMP(mc.field_71441_e, mc.field_71439_g.func_146103_bH());
         ghost.func_145769_d(-170);
         ghost.func_82149_j(mc.field_71439_g);
      }
   }

   @Override
   public void onPacketQueueTick() {
      boolean timed = hasAutoDisable();
      int duration = timed ? autoDisableTicks() : 0;
      if (timed && ticks >= duration) {
         text = "0";
         instance.disable();
      } else {
         ticks++;
         text = String.valueOf(timed ? Math.max(0, duration - ticks + 1) : ticks);
      }
   }

   @Override
   public boolean isBlinking() {
      return blinking;
   }

   @Override
   public String getInfo() {
      return String.valueOf(ticks);
   }

   @SubscribeEvent
   public void onRenderWorld(RenderWorldLastEvent e) {
      Minecraft mc = Minecraft.func_71410_x();
      if (ghost != null && Chat.inWorld()) {
         if (!SettingsModule.hideFirstPersonSelfEsp.enabled || mc.field_71474_y.field_74320_O != 0) {
            Render3D.entityBox(ghost, 2, Theme.defaultTheme.getRGB(0.0), e.partialTicks);
         }
      }
   }

   @Override
   public void onDisable() {
      setBlinking(false);
      ghost = null;
   }

   @Override
   public boolean canBeEnabled() {
      if (blinking) {
         return false;
      } else if (Minecraft.func_71410_x().func_71356_B()) {
         Chat.moduleMessage(this, "&cCan't enable in singleplayer.");
         return false;
      } else {
         return true;
      }
   }

   public static void setBlinking(boolean b) {
      if (b) {
         if (!blinking) {
            blinking = true;
            ticks = 0;
            text = "0";
            PacketQueue.open();
         }
      } else if (blinking) {
         blinking = false;
         stoppedAt = System.currentTimeMillis();
         PacketQueue.close();
      }
   }

   public static int displayTicks() {
      return Math.max(0, ticks);
   }

   public static boolean hasAutoDisable() {
      return autoDisable != null && autoDisable.isNotDefault();
   }

   public static float autoDisableProgress() {
      if (!hasAutoDisable()) {
         return 0.0F;
      }

      int total = autoDisableTicks();
      return total <= 0 ? 0.0F : Math.min(1.0F, (float)ticks / total);
   }

   private static int autoDisableTicks() {
      return Math.max(1, (int)(autoDisable.getInput() * 20.0));
   }

   public static void updateDisplayState() {
      if (!blinking && System.currentTimeMillis() - stoppedAt >= 125L) {
         text = null;
      }
   }

   public static boolean displayEnabled() {
      return showBlinkTicks != null && showBlinkTicks.enabled;
   }
}
