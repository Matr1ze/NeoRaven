package xyz.daikirai.module.movement;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.gui.inventory.GuiBeacon;
import net.minecraft.client.gui.inventory.GuiBrewingStand;
import net.minecraft.client.gui.inventory.GuiChest;
import net.minecraft.client.gui.inventory.GuiContainerCreative;
import net.minecraft.client.gui.inventory.GuiCrafting;
import net.minecraft.client.gui.inventory.GuiDispenser;
import net.minecraft.client.gui.inventory.GuiFurnace;
import net.minecraft.client.gui.inventory.GuiInventory;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.network.Packet;
import net.minecraft.network.play.client.C0DPacketCloseWindow;
import net.minecraft.network.play.client.C0EPacketClickWindow;
import net.minecraft.network.play.client.C16PacketClientStatus;
import net.minecraft.network.play.client.C16PacketClientStatus.EnumState;
import net.minecraft.util.MathHelper;
import net.minecraftforge.client.event.GuiOpenEvent;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import org.lwjgl.input.Keyboard;
import xyz.daikirai.client.Overlay;
import xyz.daikirai.event.MotionEvent;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.player.InvManager2Module;
import xyz.daikirai.module.player.InvManagerModule;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.util.PacketQueue;
import xyz.daikirai.util.PacketUtils;
import xyz.daikirai.util.PlayerUtils;
import xyz.daikirai.util.RotationManager;

public class InvMoveModule extends Module {
   public static InvMoveModule instance;
   public static SliderSetting inventorySetting;
   public static SliderSetting chestSetting;
   public static SliderSetting motion;
   public static ButtonSetting modifyMotionAfterClick;
   public static ButtonSetting slowMotionWhenNecessary;
   public static ButtonSetting allowJumping;
   public static ButtonSetting allowMovement;
   public static ButtonSetting allowMidair;
   public static ButtonSetting allowRotating;
   public static ButtonSetting allowSpeedPotion;
   public static ButtonSetting allowSprinting;
   public static ButtonSetting onlyWithInventoryManager;
   public static InvMoveModule.Inventory inventory = InvMoveModule.Inventory.Vanilla;
   public static InvMoveModule.Chest chest = InvMoveModule.Chest.Vanilla;
   private static InvMoveModule.State state = InvMoveModule.State.IDLE;
   private static final LinkedHashMap<Integer, List<C0EPacketClickWindow>> queued = new LinkedHashMap<>();
   private static final Map<Integer, Boolean> emptyCursor = new HashMap<>();
   private static boolean closeQueued;
   private static int slowTicks;
   private static boolean clickedThisTick;
   private static boolean clicked;
   private static boolean blinking;
   private static int releaseTicks;
   private static boolean sendClose;
   private static C0DPacketCloseWindow ownClose;
   private static boolean closed;
   private static final float[] screenRotation = new float[]{0.0F, 100.0F};
   private static List<KeyBinding> keys;

   public InvMoveModule(int key) {
      super("InvMove", Category.movement, key);
      instance = this;
   }

   private static Minecraft mc() {
      return Minecraft.func_71410_x();
   }

   private static boolean inventoryManagerActs() {
      if (InvManager2Module.handlesInventory()) {
         return true;
      } else {
         return ModuleManager.enabled("InvManager") == null
            ? false
            : InvManagerModule.autoArmor != null
               && (
                  InvManagerModule.autoArmor.isNotDefault()
                     || InvManagerModule.autoSort.isNotDefault()
                     || InvManagerModule.chestStealer.isNotDefault()
                     || InvManagerModule.inventoryCleaner.isNotDefault()
               );
      }
   }

   private static List<KeyBinding> keys() {
      if (keys == null) {
         Minecraft mc = mc();
         keys = Arrays.asList(
            mc.field_71474_y.field_74351_w,
            mc.field_71474_y.field_74368_y,
            mc.field_71474_y.field_74366_z,
            mc.field_71474_y.field_74370_x,
            mc.field_71474_y.field_74314_A,
            mc.field_71474_y.field_74311_E
         );
      }

      return keys;
   }

   @Override
   public void link() {
      inventorySetting = (SliderSetting)ModuleManager.setting(this, "Inventory");
      chestSetting = (SliderSetting)ModuleManager.setting(this, "Chest & others");
      motion = (SliderSetting)ModuleManager.setting(this, "Motion");
      modifyMotionAfterClick = (ButtonSetting)ModuleManager.setting(this, "Modify motion after click");
      slowMotionWhenNecessary = (ButtonSetting)ModuleManager.setting(this, "Slow motion when necessary");
      allowJumping = (ButtonSetting)ModuleManager.setting(this, "Allow jumping");
      allowMovement = (ButtonSetting)ModuleManager.setting(this, "Allow movement");
      allowMidair = (ButtonSetting)ModuleManager.setting(this, "Allow midair");
      allowRotating = (ButtonSetting)ModuleManager.setting(this, "Allow rotating");
      allowSpeedPotion = (ButtonSetting)ModuleManager.setting(this, "Allow speed potion");
      allowSprinting = (ButtonSetting)ModuleManager.setting(this, "Allow sprinting");
      onlyWithInventoryManager = (ButtonSetting)ModuleManager.setting(this, "Only with inventory manager");
   }

   @Override
   public void onPostPlayerInput() {
      if (!inventory.isLegitMode() || slowTicks <= 0 && (state != InvMoveModule.State.ACTIVE || !waiting())) {
         if (clickedThisTick && (inventory == InvMoveModule.Inventory.Pause && inInventory() || chest == InvMoveModule.Chest.Pause && inChest())) {
            PlayerUtils.setForward(0.0F);
            PlayerUtils.setStrafe(0.0F);
         }
      } else {
         PlayerUtils.setForward(0.0F);
         PlayerUtils.setStrafe(0.0F);
         PlayerUtils.setJump(false);
         PlayerUtils.setSneak(false);
      }
   }

   private static boolean inCreative() {
      return mc().field_71462_r instanceof GuiContainerCreative;
   }

   @Override
   public void onPostMotion() {
      clickedThisTick = false;
      if (inventory.isLegitMode()) {
         if (state == InvMoveModule.State.FINISH) {
            state = queued.isEmpty() ? InvMoveModule.State.IDLE : InvMoveModule.State.OPEN;
         }

         if (slowTicks > 0) {
            slowTicks--;
         }
      }
   }

   public static boolean busy() {
      return inventory.isLegitMode() && (slowTicks > 0 || state == InvMoveModule.State.OPEN || state == InvMoveModule.State.ACTIVE && waiting());
   }

   @Override
   public boolean onSendPacket(Packet<?> packet) {
      if (packet instanceof C16PacketClientStatus) {
         return onOpen((C16PacketClientStatus)packet);
      } else if (packet instanceof C0DPacketCloseWindow) {
         return onClose((C0DPacketCloseWindow)packet);
      } else {
         return packet instanceof C0EPacketClickWindow ? onClick((C0EPacketClickWindow)packet) : true;
      }
   }

   private static boolean onOpen(C16PacketClientStatus p) {
      if (p.func_149435_c() == EnumState.OPEN_INVENTORY_ACHIEVEMENT) {
         if (inventory.isLegitMode()) {
            return false;
         }

         if (inventory == InvMoveModule.Inventory.Blink) {
            if (!blinking) {
               blinking = true;
               PacketQueue.open();
            }
         } else if (inventory == InvMoveModule.Inventory.Close) {
            return false;
         }
      }

      return true;
   }

   private static boolean onClick(C0EPacketClickWindow p) {
      Minecraft mc = mc();
      if (inventory.isLegitMode() && inInventory()) {
         boolean holding = mc.field_71439_g.field_71071_by.func_70445_o() != null;
         if (!holding) {
            int mode = p.func_149542_h();
            if (mode == 3) {
               return false;
            }

            if (mode == 0 && p.func_149543_e() == 1) {
               int slot = p.func_149544_d();
               if (slot >= 0
                  && slot < mc.field_71439_g.field_71069_bz.field_75151_b.size()
                  && mc.field_71439_g.field_71069_bz.func_75139_a(slot).func_75211_c() == null) {
                  return false;
               }
            } else if (mode == 4 && p.func_149544_d() == -999) {
               return false;
            }
         }

         int tick = mc.field_71439_g.field_70173_aa;
         queued.computeIfAbsent(tick, k -> new ArrayList<>()).add(p);
         emptyCursor.put(tick, !holding);
         clicked = true;
         clickedThisTick = true;
         if (state == InvMoveModule.State.IDLE) {
            state = InvMoveModule.State.OPEN;
         }

         return false;
      } else {
         if (inventory == InvMoveModule.Inventory.Close && !inChestLike()) {
            sendClose = true;
            if (!blinking) {
               blinking = true;
               PacketQueue.open();
               releaseTicks = 3;
            }
         }

         clickedThisTick = true;
         clicked = true;
         return true;
      }
   }

   @Override
   public String getInfo() {
      if (inventory != InvMoveModule.Inventory.Disabled) {
         return inventory.isLegitMode() ? "Legit" : inventory.name();
      } else {
         return chest != InvMoveModule.Chest.Disabled ? chest.name() : null;
      }
   }

   public static boolean inInventory() {
      return mc().field_71462_r instanceof GuiInventory;
   }

   private static void sendCloseNow() {
      PacketUtils.sendThroughLag(new C0DPacketCloseWindow(0));
      if (inventory == InvMoveModule.Inventory.Legit_pa1Slowpa2) {
         slowTicks = 1;
      }

      closeQueued = false;
      state = InvMoveModule.State.FINISH;
   }

   private static boolean inChest() {
      return mc().field_71462_r instanceof GuiChest;
   }

   public static boolean inChestLike() {
      Minecraft mc = mc();
      return inChest()
         || mc.field_71462_r instanceof GuiCrafting
         || mc.field_71462_r instanceof GuiFurnace
         || mc.field_71462_r instanceof GuiBeacon
         || mc.field_71462_r instanceof GuiBrewingStand
         || mc.field_71462_r instanceof GuiDispenser;
   }

   @SubscribeEvent
   public void onJoin(EntityJoinWorldEvent e) {
      if (e.entity == mc().field_71439_g) {
         this.onDisable();
      }
   }

   public static void arrowRotate() {
      Minecraft mc = mc();
      float yaw = 0.0F;
      float pitch = 0.0F;
      if (Keyboard.isKeyDown(205)) {
         yaw += 8.0F;
      }

      if (Keyboard.isKeyDown(203)) {
         yaw -= 8.0F;
      }

      if (Keyboard.isKeyDown(200)) {
         pitch -= 5.0F;
      }

      if (Keyboard.isKeyDown(208)) {
         pitch += 5.0F;
      }

      if (yaw != 0.0F) {
         yaw = (float)(yaw + (Math.random() - 0.5));
         mc.field_71439_g.field_70177_z += yaw;
      }

      if (pitch != 0.0F) {
         pitch = (float)(pitch + (Math.random() - 0.5));
         mc.field_71439_g.field_70125_A = MathHelper.func_76131_a(mc.field_71439_g.field_70125_A + pitch, -90.0F, 90.0F);
      }
   }

   @Override
   public void onDisable() {
      if (blinking) {
         blinking = false;
         PacketQueue.close();
      }

      sendClose = false;
      closed = false;
      clickedThisTick = false;
      clicked = false;
      releaseTicks = 0;
      screenRotation[1] = 100.0F;
      ownClose = null;
      resetLegit();
   }

   private static boolean onClose(C0DPacketCloseWindow p) {
      clicked = false;
      if (!inventory.isLegitMode() || !inInventory() && state == InvMoveModule.State.IDLE && queued.isEmpty()) {
         if (inventory != InvMoveModule.Inventory.Blink && chest != InvMoveModule.Chest.Blink) {
            if (inventory == InvMoveModule.Inventory.Close && inInventory() && p != ownClose) {
               return false;
            }
         } else if (blinking) {
            releaseTicks = 2;
         }

         return true;
      } else {
         if (state != InvMoveModule.State.IDLE || !queued.isEmpty()) {
            closeQueued = true;
         }

         return false;
      }
   }

   private static void resetLegit() {
      state = InvMoveModule.State.IDLE;
      queued.clear();
      emptyCursor.clear();
      closeQueued = false;
   }

   @Override
   public void guiUpdate() {
      inventory = InvMoveModule.Inventory.values()[(int)inventorySetting.getInput()];
      chest = InvMoveModule.Chest.values()[(int)chestSetting.getInput()];
   }

   @Override
   public void onPreMotion(MotionEvent e) {
      Minecraft mc = mc();
      if (releaseTicks > 0 && --releaseTicks == 0) {
         blinking = false;
         PacketQueue.close();
      }

      if (inventory.isLegitMode()) {
         if (state == InvMoveModule.State.OPEN) {
            PacketUtils.sendThroughLag(new C16PacketClientStatus(EnumState.OPEN_INVENTORY_ACHIEVEMENT));
            state = InvMoveModule.State.ACTIVE;
         } else if (state == InvMoveModule.State.ACTIVE) {
            if (!queued.isEmpty()) {
               Entry<Integer, List<C0EPacketClickWindow>> entry = queued.entrySet().iterator().next();
               int tick = entry.getKey();

               for (C0EPacketClickWindow p : entry.getValue()) {
                  PacketUtils.sendThroughLag(p);
               }

               boolean empty = Boolean.TRUE.equals(emptyCursor.remove(tick));
               queued.remove(tick);
               if (queued.isEmpty() && (empty || closeQueued)) {
                  sendCloseNow();
               }
            } else if (closeQueued) {
               sendCloseNow();
            }
         }
      } else if (state != InvMoveModule.State.IDLE || !queued.isEmpty() || closeQueued) {
         resetLegit();
      }

      if (closed) {
         closed = false;
         screenRotation[1] = 100.0F;
      }

      if (sendClose) {
         sendClose = false;
         ownClose = new C0DPacketCloseWindow(0);
         PacketUtils.send(ownClose);
         e.yaw = RotationManager.lastYaw;
         e.pitch = RotationManager.lastPitch;
      }

      if (mc.field_71462_r != null && !(mc.field_71462_r instanceof GuiChat) && !Overlay.ownScreen()) {
         if (allowMidair.isToggled() || PlayerUtils.groundTicks > 2L) {
            if (allowSpeedPotion.isToggled() || PlayerUtils.speedLevel() <= 0) {
               if (!onlyWithInventoryManager.isToggled() || inInventory() && inventoryManagerActs()) {
                  boolean container = true;
                  if (inInventory()) {
                     if (inventory == InvMoveModule.Inventory.Disabled) {
                        return;
                     }
                  } else if (inChestLike()) {
                     if (chest == InvMoveModule.Chest.Disabled) {
                        return;
                     }

                     if (chest == InvMoveModule.Chest.Blink && !blinking) {
                        blinking = true;
                        PacketQueue.open();
                     }
                  } else {
                     if (inCreative()) {
                        return;
                     }

                     container = false;
                  }

                  if (container) {
                     if (screenRotation[1] == 100.0F) {
                        screenRotation[0] = mc.field_71439_g.field_70177_z;
                        screenRotation[1] = mc.field_71439_g.field_70125_A;
                     }

                     if (motion.isNotDefault() && (!modifyMotionAfterClick.isToggled() || clicked) && PlayerUtils.isMoving()) {
                        double d = motion.getInput();
                        if (slowMotionWhenNecessary.isToggled()) {
                           if (!mc.field_71439_g.field_70122_E) {
                              d -= 0.2;
                              if (!allowSprinting.isToggled()) {
                                 d -= 0.05;
                              }
                           }

                           d -= PlayerUtils.perSpeedLevel(0.25);
                           d = Math.max(0.0, d);
                        }

                        PlayerUtils.multiplyMotion(d);
                     }
                  }

                  if (allowMovement.isToggled()) {
                     setKeys(false, false, container);
                  }

                  if (allowRotating.isToggled()) {
                     arrowRotate();
                  }
               }
            }
         }
      }
   }

   public static void setKeys(boolean release, boolean all, boolean container) {
      for (KeyBinding k : keys()) {
         if (all || !container || k != mc().field_71474_y.field_74311_E && (k != mc().field_71474_y.field_74314_A || allowJumping.isToggled())) {
            KeyBinding.func_74510_a(k.func_151463_i(), !release && GameSettings.func_100015_a(k));
         }
      }
   }

   private static boolean waiting() {
      if (inventory == InvMoveModule.Inventory.Legit_pa1Slowpa2) {
         return true;
      }

      if (closeQueued) {
         return queued.size() > 1;
      }

      if (queued.size() != 1) {
         return true;
      }

      Entry<Integer, List<C0EPacketClickWindow>> entry = queued.entrySet().iterator().next();
      return !Boolean.TRUE.equals(emptyCursor.get(entry.getKey()));
   }

   @Override
   public float[] getRotations(float yaw, float pitch) {
      return screenRotation[1] != 100.0F ? screenRotation : null;
   }

   @SubscribeEvent
   public void onGuiOpen(GuiOpenEvent e) {
      if (e.gui == null && (inInventory() || inChestLike() || inCreative())) {
         closed = true;
         setKeys(false, true, false);
      }
   }

   public enum Chest {
      Disabled,
      Vanilla,
      Pause,
      Blink;
   }

   public enum Inventory {
      Disabled,
      Vanilla,
      Legit,
      Legit_pa1Slowpa2,
      Pause,
      Blink,
      Close;

      public boolean isLegitMode() {
         return this == Legit || this == Legit_pa1Slowpa2;
      }
   }

   public enum State {
      IDLE,
      OPEN,
      ACTIVE,
      FINISH;
   }
}
