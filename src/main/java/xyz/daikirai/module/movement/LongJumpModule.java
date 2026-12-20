package xyz.daikirai.module.movement;

import net.minecraft.client.Minecraft;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.network.INetHandler;
import net.minecraft.network.Packet;
import net.minecraft.network.play.server.S27PacketExplosion;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.MovingObjectPosition.MovingObjectType;
import xyz.daikirai.client.Chat;
import xyz.daikirai.event.MotionEvent;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.util.MathUtils;
import xyz.daikirai.util.MoveUtils;
import xyz.daikirai.util.PacketUtils;
import xyz.daikirai.util.PlayerUtils;
import xyz.daikirai.util.RotationUtils;

public class LongJumpModule extends Module {
   public static LongJumpModule instance;
   public static SliderSetting modeSetting;
   public static SliderSetting horizontalBoost;
   public static SliderSetting verticalMotion;
   public static SliderSetting motionTicks;
   public static ButtonSetting addMotion;
   public static ButtonSetting allowStrafe;
   public static ButtonSetting invertYaw;
   public static ButtonSetting jump;
   public static ButtonSetting stopMotionOnDisable;
   public static LongJumpModule.Mode mode = LongJumpModule.Mode.Fireball_Auto;
   public static int throwTicks;
   public static int stage = -1;
   public static long fireballAt;
   public static int previousSlot = -1;
   private static int jumpTicks;

   public LongJumpModule(int key) {
      super("Long Jump", Category.movement, key);
      instance = this;
   }

   private static Minecraft mc() {
      return Minecraft.func_71410_x();
   }

   @Override
   public void link() {
      modeSetting = (SliderSetting)ModuleManager.setting(this, "Mode");
      horizontalBoost = (SliderSetting)ModuleManager.setting(this, "Horizontal boost");
      verticalMotion = (SliderSetting)ModuleManager.setting(this, "Vertical motion");
      motionTicks = (SliderSetting)ModuleManager.setting(this, "Motion ticks");
      addMotion = (ButtonSetting)ModuleManager.setting(this, "Add motion");
      allowStrafe = (ButtonSetting)ModuleManager.setting(this, "Allow strafe");
      invertYaw = (ButtonSetting)ModuleManager.setting(this, "Invert yaw");
      jump = (ButtonSetting)ModuleManager.setting(this, "Jump");
      stopMotionOnDisable = (ButtonSetting)ModuleManager.setting(this, "Stop motion on disable");
   }

   @Override
   public int spoofedSlot() {
      return previousSlot;
   }

   private static void boost() {
      if (!horizontalBoost.isAtMin()) {
         double d = horizontalBoost.getInput() - MathUtils.randomTimes(1.0E-4);
         MoveUtils.strafe(d);
      }
   }

   @Override
   public boolean onReceivePacket(Packet packet, INetHandler handler) {
      if (!(packet instanceof S27PacketExplosion)) {
         return true;
      } else {
         S27PacketExplosion p = (S27PacketExplosion)packet;
         if (fireballAt != 0L && !(mc().field_71439_g.func_70092_e(p.func_149148_f(), p.func_149143_g(), p.func_149145_h()) > 9.0)) {
            fireballAt = 0L;
            restoreSlot();
            stage = 0;
            return false;
         } else {
            return true;
         }
      }
   }

   @Override
   public void onPreUpdate() {
      if (stage == -1) {
         if (!mode.waitsForExplosion) {
            stage = 1;
         }
      } else if (++stage > motionTicks.getInput()) {
         this.disable();
         return;
      }

      if (mode == LongJumpModule.Mode.Fireball_Auto) {
         if (fireballAt > 0L && Math.abs(System.currentTimeMillis() - fireballAt) > 750L) {
            Chat.moduleMessage(this, "&cFireball timed out.");
            this.disable();
            return;
         }

         if (stage > 0) {
            vertical();
            if (allowStrafe.isToggled()) {
               MoveUtils.strafe(MoveUtils.speed());
            }
         }
      }
   }

   @Override
   public void guiUpdate() {
      mode = LongJumpModule.Mode.values()[(int)modeSetting.getInput()];
      if (this.isEnabled()) {
         this.disable();
      }
   }

   private static void restoreSlot() {
      if (previousSlot != -1) {
         mc().field_71439_g.field_71071_by.field_70461_c = previousSlot;
         previousSlot = -1;
      }
   }

   private static void vertical() {
      if (!verticalMotion.isAtMin()) {
         double d = verticalMotion.getInput();
         mc().field_71439_g.field_70181_x = addMotion.isToggled() ? (mc().field_71439_g.field_70181_x += d) : d;
      }
   }

   @Override
   public void onPostPlayerInput() {
      if (jumpTicks > 0 && --jumpTicks == 0) {
         PlayerUtils.setJump(true);
      }
   }

   @Override
   public float[] getRotations(float yaw, float pitch) {
      return throwTicks <= 0 ? null : throwRotation();
   }

   private static float[] throwRotation() {
      float y;
      float p;
      if (invertYaw.isToggled()) {
         y = mc().field_71439_g.field_70177_z - 180.0F + RotationUtils.randomOffset();
         p = 85.0F;
      } else {
         y = mc().field_71439_g.field_70177_z;
         p = 90.0F;
      }

      return new float[]{y, p};
   }

   @Override
   public void onEnable() {
      int n;
      if (mode == LongJumpModule.Mode.Fireball_Auto && (n = findThrowable(true)) != -1) {
         previousSlot = mc().field_71439_g.field_71071_by.field_70461_c;
         mc().field_71439_g.field_71071_by.field_70461_c = n;
         throwTicks = 1;
      }
   }

   @Override
   public void onDisable() {
      if (stopMotionOnDisable.isToggled()) {
         MoveUtils.strafe(0.0);
      }

      jumpTicks = 0;
      throwTicks = 0;
      fireballAt = 0L;
      stage = -1;
      restoreSlot();
   }

   private static int fireballSlot() {
      for (int i = 0; i < InventoryPlayer.func_70451_h(); i++) {
         ItemStack itemStack = mc().field_71439_g.field_71071_by.func_70301_a(i);
         if (itemStack != null && itemStack.func_77973_b() == Items.field_151059_bz) {
            return i;
         }
      }

      return -1;
   }

   private static int findThrowable(boolean onEnable) {
      int n = fireballSlot();
      if (n == -1) {
         Chat.moduleMessage(instance, "&cFireball not found.");
         instance.disable();
      } else if (mc().field_71439_g.func_110143_aJ() < 3.0F || onEnable && PlayerUtils.heightAboveGround() > 3.0 || !onEnable && !PacketUtils.noInteraction()) {
         Chat.moduleMessage(instance, "&cCan't throw fireball right now.");
         instance.disable();
         n = -1;
      }

      return n;
   }

   @Override
   public void onPreMotion(MotionEvent e) {
      Minecraft mc = mc();
      switch (mode) {
         case Vanilla:
            boost();
            vertical();
            break;
         case Fireball_Auto:
            if (throwTicks > 0 && ++throwTicks >= 3) {
               throwTicks = 0;
               int n = findThrowable(false);
               if (n != -1) {
                  mc.field_71439_g.field_71071_by.field_70461_c = n;
                  float[] rot = throwRotation();
                  MovingObjectPosition hit = PlayerUtils.rayTraceBlocks(3.0, rot[0], rot[1]);
                  MovingObjectPosition saved = null;
                  if (hit != null && hit.field_72313_a == MovingObjectType.BLOCK) {
                     saved = mc.field_71476_x;
                     mc.field_71476_x = hit;
                  }

                  fireballAt = System.currentTimeMillis();
                  PlayerUtils.rightClickMouse();
                  if (saved != null) {
                     mc.field_71476_x = saved;
                  }

                  if (jump.isToggled()) {
                     jumpTicks = 2;
                  }
               }
            } else if (stage == 1 && !horizontalBoost.isAtMin()) {
               if (invertYaw.isToggled()) {
                  mc.field_71439_g.field_70181_x += 0.025;
               }

               boost();
            }
      }
   }

   public enum Mode {
      Vanilla(false),
      Fireball_Auto(true);

      public final boolean waitsForExplosion;

      Mode(boolean waitsForExplosion) {
         this.waitsForExplosion = waitsForExplosion;
      }
   }
}
