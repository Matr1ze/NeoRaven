package xyz.daikirai.module.player;

import net.minecraft.client.Minecraft;
import net.minecraft.network.play.client.C03PacketPlayer;
import net.minecraft.network.play.client.C03PacketPlayer.C04PacketPlayerPosition;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.MovingObjectPosition.MovingObjectType;
import net.minecraftforge.client.event.ClientChatReceivedEvent;
import xyz.daikirai.client.Hypixel;
import xyz.daikirai.event.MotionEvent;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.util.MoveUtils;
import xyz.daikirai.util.PacketUtils;
import xyz.daikirai.util.PlayerUtils;

public class NoFallModule extends Module {
   public static NoFallModule instance;
   public static SliderSetting modeSlider;
   public static SliderSetting minimumFallDistance;
   public static ButtonSetting disableAdventure;
   public static ButtonSetting ignoreVoid;
   public static NoFallModule.Mode mode = NoFallModule.Mode.SPOOF;
   private static boolean timerSlowed;
   private static int counter;
   private static double triggerHeight = -1.0;
   private static boolean sent;
   private static long cagesOpened;
   private static long exemptFor;

   public NoFallModule(int key) {
      super("NoFall", Category.player, key);
      instance = this;
   }

   @Override
   public void link() {
      modeSlider = (SliderSetting)ModuleManager.setting(this, "Mode");
      minimumFallDistance = (SliderSetting)ModuleManager.setting(this, "Minimum fall distance");
      disableAdventure = (ButtonSetting)ModuleManager.setting(this, "Disable adventure");
      ignoreVoid = (ButtonSetting)ModuleManager.setting(this, "Ignore void");
   }

   @Override
   public void onDisable() {
      if (timerSlowed) {
         timerSlowed = false;
         MoveUtils.setTimer(1.0F);
      }

      counter = 0;
      exemptFor = 0L;
      cagesOpened = 0L;
      sent = false;
      triggerHeight = -1.0;
   }

   @Override
   public void guiUpdate() {
      mode = NoFallModule.Mode.values()[(int)modeSlider.getInput()];
   }

   @Override
   public String getInfo() {
      return mode != NoFallModule.Mode.NOGROUND_A && mode != NoFallModule.Mode.NOGROUND_B ? modeSlider.getDisplay(false) : "NoGround";
   }

   @Override
   public void onChat(ClientChatReceivedEvent e, String s) {
      if (mode != NoFallModule.Mode.NOGROUND_A && s.equals("Cages opened! FIGHT!")) {
         cagesOpened = System.currentTimeMillis();
         exemptFor = 1500L;
      }
   }

   private static boolean falling() {
      return Minecraft.func_71410_x().field_71439_g.field_70143_R >= minimumFallDistance.getInput()
         && (!ignoreVoid.enabled || PlayerUtils.heightAboveGround() > -1.0);
   }

   @Override
   public void onPreMotion(MotionEvent e) {
      Minecraft mc = Minecraft.func_71410_x();
      boolean active = true;
      if (mc.field_71439_g.field_71075_bZ.field_75101_c
         || mc.field_71439_g.field_71075_bZ.field_75098_d
         || disableAdventure.enabled && !mc.field_71439_g.field_71075_bZ.field_75099_e
         || Hypixel.state == Hypixel.State.BRIDGE_PRACTICE) {
         active = false;
      }

      if (exemptFor > 0L) {
         if (Math.abs(System.currentTimeMillis() - cagesOpened) > exemptFor) {
            exemptFor = 0L;
         } else {
            active = false;
         }
      }

      if (!active) {
         if (timerSlowed) {
            timerSlowed = false;
            MoveUtils.setTimer(1.0F);
         }
      } else {
         switch (mode) {
            case SPOOF:
               if (falling()) {
                  e.onGround = true;
               }
               break;
            case SINGLE:
               if (falling()) {
                  if (minimumFallDistance.getInput() == 0.0) {
                     e.onGround = true;
                  } else {
                     double d = PlayerUtils.heightAboveGround();
                     if (triggerHeight == -1.0) {
                        triggerHeight = (d + minimumFallDistance.getInput()) / 2.0;
                     }

                     if (triggerHeight != -2.0 && d <= triggerHeight) {
                        triggerHeight = -2.0;
                        e.onGround = true;
                     }
                  }
               } else {
                  triggerHeight = -1.0;
               }
               break;
            case EXTRA:
               float f = 0.75F;
               if (falling()) {
                  PacketUtils.send(new C03PacketPlayer(true));
                  mc.field_71439_g.field_70143_R = 0.0F;
                  counter = 1;
                  MoveUtils.setTimer(f);
                  timerSlowed = true;
               }

               if (counter > 0 && ++counter >= 5) {
                  counter = 0;
                  MoveUtils.setTimer(1.0F);
                  timerSlowed = false;
               }
               break;
            case NOGROUND_A:
               e.onGround = false;
               break;
            case NOGROUND_B:
               if (falling()) {
                  counter = 1;
               } else if (counter == 1 && PlayerUtils.airTicks >= 7L) {
                  counter = 0;
               }

               if (counter == 1) {
                  e.onGround = false;
               }
               break;
            case PRECISION:
               if (falling()) {
                  double d = 0.07;
                  double floor = Math.floor(mc.field_71439_g.field_70163_u);
                  double frac = Math.abs(mc.field_71439_g.field_70163_u - floor);
                  if (frac <= d || frac >= 1.0 - d) {
                     e.y = floor;
                     e.onGround = true;
                  }
               }
               break;
            case POSITION:
               if (!sent && falling()) {
                  MovingObjectPosition m = PlayerUtils.rayTraceBlocks(3.5, mc.field_71439_g.field_70177_z, 90.0F);
                  if (m != null && m.field_72313_a == MovingObjectType.BLOCK) {
                     PacketUtils.send(new C03PacketPlayer(false));
                     PacketUtils.send(
                        new C04PacketPlayerPosition(mc.field_71439_g.field_70165_t, mc.field_71439_g.field_70163_u - 20.0, mc.field_71439_g.field_70161_v, true)
                     );
                     PacketUtils.send(
                        new C04PacketPlayerPosition(
                           mc.field_71439_g.field_70165_t, mc.field_71439_g.field_70163_u, mc.field_71439_g.field_70161_v, mc.field_71439_g.field_70122_E
                        )
                     );
                     sent = true;
                  }
               } else if (mc.field_71439_g.field_70122_E) {
                  sent = false;
               }
         }
      }
   }

   public enum Mode {
      SPOOF,
      SINGLE,
      EXTRA,
      NOGROUND_A,
      NOGROUND_B,
      PRECISION,
      POSITION;
   }
}
