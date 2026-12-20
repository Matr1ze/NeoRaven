package xyz.daikirai.module.player;

import java.lang.reflect.Field;
import net.minecraft.client.Minecraft;
import net.minecraft.item.ItemBlock;
import net.minecraft.network.Packet;
import net.minecraft.network.play.client.C03PacketPlayer;
import net.minecraft.network.play.client.C07PacketPlayerDigging;
import net.minecraft.network.play.client.C08PacketPlayerBlockPlacement;
import net.minecraft.network.play.client.C0APacketAnimation;
import net.minecraft.network.play.client.C07PacketPlayerDigging.Action;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.MovingObjectPosition.MovingObjectType;
import net.minecraftforge.client.event.DrawBlockHighlightEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import org.lwjgl.input.Mouse;
import xyz.daikirai.client.Chat;
import xyz.daikirai.event.MotionEvent;
import xyz.daikirai.gui.onyx.hud.ScaffoldBlockHud;
import xyz.daikirai.gui.onyx.render.HudTransition;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.util.BlockUtils;
import xyz.daikirai.util.KeyUtils;
import xyz.daikirai.util.PacketUtils;
import xyz.daikirai.util.PlayerUtils;

public class AutoPlaceModule extends Module {
   public static SliderSetting frameDelay;
   public static SliderSetting minPlaceDelay;
   public static SliderSetting minPostDelay;
   public static SliderSetting motion;
   public static ButtonSetting delayUntilPre;
   public static ButtonSetting disableLeft;
   public static ButtonSetting holdRight;
   public static ButtonSetting fastPlaceOnJump;
   public static ButtonSetting pitchCheck;
   public static ButtonSetting showBlockCount;
   public static ButtonSetting silentSwing;
   private BlockPos lastPos;
   private int frames;
   private double lastFrameDelay;
   private static MovingObjectPosition lastHit;
   private static long lastPlace;
   private static long lastPost;
   private static boolean placing;
   private static C08PacketPlayerBlockPlacement heldPlace;
   private static boolean dropSwing;
   private static boolean digging;
   private static boolean active;
   private static long fadeInStart;
   private static long fadeOutStart;
   public static String countText;
   private static final HudTransition COUNT_TRANSITION = new HudTransition();

   public AutoPlaceModule(int key) {
      super("AutoPlace", Category.player, key);
   }

   private static Minecraft mc() {
      return Minecraft.func_71410_x();
   }

   @Override
   public void link() {
      frameDelay = (SliderSetting)ModuleManager.setting(this, "Frame delay");
      minPlaceDelay = (SliderSetting)ModuleManager.setting(this, "Min place delay");
      minPostDelay = (SliderSetting)ModuleManager.setting(this, "Min post delay");
      motion = (SliderSetting)ModuleManager.setting(this, "Motion");
      delayUntilPre = (ButtonSetting)ModuleManager.setting(this, "Delay until pre");
      disableLeft = (ButtonSetting)ModuleManager.setting(this, "Disable left");
      holdRight = (ButtonSetting)ModuleManager.setting(this, "Hold right");
      fastPlaceOnJump = (ButtonSetting)ModuleManager.setting(this, "Fast place on jump");
      pitchCheck = (ButtonSetting)ModuleManager.setting(this, "Pitch check");
      showBlockCount = (ButtonSetting)ModuleManager.setting(this, "Show block count");
      silentSwing = (ButtonSetting)ModuleManager.setting(this, "Silent swing");
   }

   @Override
   public boolean onSendPacket(Packet<?> packet) {
      if (packet instanceof C03PacketPlayer) {
         onPlayer();
         return true;
      } else if (packet instanceof C07PacketPlayerDigging) {
         return onDig((C07PacketPlayerDigging)packet);
      } else if (packet instanceof C08PacketPlayerBlockPlacement) {
         return onPlace((C08PacketPlayerBlockPlacement)packet);
      } else {
         return packet instanceof C0APacketAnimation ? onSwing() : true;
      }
   }

   private static boolean onDig(C07PacketPlayerDigging p) {
      if (!disableLeft.isToggled()) {
         if (canPlace() && Mouse.isButtonDown(0)) {
            if (p.func_180762_c() == Action.START_DESTROY_BLOCK) {
               dropSwing = true;
               digging = true;
               return false;
            }

            if (p.func_180762_c() == Action.STOP_DESTROY_BLOCK || p.func_180762_c() == Action.ABORT_DESTROY_BLOCK) {
               digging = false;
               return false;
            }
         } else if (digging && p.func_180762_c() == Action.ABORT_DESTROY_BLOCK) {
            digging = false;
            return false;
         }
      }

      return true;
   }

   @SubscribeEvent(priority = EventPriority.HIGHEST)
   public void onDrawBlockHighlight(DrawBlockHighlightEvent e) {
      Minecraft mc = mc();
      if (!canPlace()) {
         setActive(false);
      } else {
         setActive(true);
         MovingObjectPosition hit = mc.field_71476_x;
         if (hit != null && hit.field_72313_a == MovingObjectType.BLOCK && hit.field_178784_b != EnumFacing.UP && hit.field_178784_b != EnumFacing.DOWN) {
            long now = System.currentTimeMillis();
            if (!(now - lastPost < minPostDelay.getInput())) {
               if (lastHit != null && this.frames < frameDelay.getInput()) {
                  this.frames++;
               } else {
                  lastHit = hit;
                  if (!(now - lastPlace < minPlaceDelay.getInput())) {
                     BlockPos pos = hit.func_178782_a();
                     if (this.lastPos == null || !BlockUtils.samePos(pos, this.lastPos)) {
                        if (mc.field_71439_g.func_70093_af() || !BlockUtils.isInteractable(BlockUtils.getBlock(pos))) {
                           lastPlace = now;
                           placing = true;
                           if (mc.field_71442_b
                              .func_178890_a(mc.field_71439_g, mc.field_71441_e, mc.field_71439_g.func_70694_bm(), pos, hit.field_178784_b, hit.field_72307_f)) {
                              KeyUtils.simulateMouse(1, true);
                              if (!delayUntilPre.isToggled()) {
                                 PlayerUtils.swing(silentSwing.isToggled(), true);
                              }

                              KeyUtils.simulateMouse(1, false);
                              this.lastPos = pos;
                              this.frames = 0;
                           }

                           placing = false;
                        }
                     }
                  }
               }
            }
         }
      }
   }

   public static boolean canPlace() {
      Minecraft mc = mc();
      if (!Chat.inWorld() || mc.field_71462_r != null || mc.field_71439_g.field_71075_bZ.field_75100_b) {
         return false;
      } else if (delayUntilPre.isToggled() && placing) {
         return false;
      } else if (pitchCheck.isToggled() && mc.field_71439_g.field_70125_A < 65.0F) {
         return false;
      } else if (!PlayerUtils.holdingScaffoldBlock()) {
         return false;
      } else {
         return disableLeft.isToggled() && Mouse.isButtonDown(0) ? false : !holdRight.isToggled() || Mouse.isButtonDown(1);
      }
   }

   private void reset() {
      this.lastPos = null;
      lastHit = null;
      lastPlace = 0L;
      this.frames = 0;
      lastPost = 0L;
      dropSwing = false;
      digging = false;
      placing = false;
      heldPlace = null;
   }

   private static boolean onPlace(C08PacketPlayerBlockPlacement p) {
      if (p.func_149574_g() != null && p.func_149574_g().func_77973_b() instanceof ItemBlock) {
         if (p.func_149568_f() == 255) {
            if (System.currentTimeMillis() - lastPlace <= 50L || Math.random() > 0.5) {
               return false;
            }
         } else if (placing && delayUntilPre.isToggled()) {
            heldPlace = p;
            return false;
         }
      }

      return true;
   }

   private static boolean onSwing() {
      if (dropSwing) {
         dropSwing = false;
         return false;
      } else {
         return true;
      }
   }

   @Override
   public void onDisable() {
      if (holdRight.isToggled()) {
         setRightClickDelay(4);
      }

      this.reset();
      setActive(false);
   }

   @Override
   public void guiUpdate() {
      if (this.lastFrameDelay != frameDelay.getInput()) {
         this.reset();
         this.lastFrameDelay = frameDelay.getInput();
      }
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

   private static void setRightClickDelay(int n) {
      Field f = FastPlaceModule.rightClickDelayField();
      if (f != null) {
         try {
            f.set(mc(), n);
         } catch (IllegalAccessException | IndexOutOfBoundsException var3) {
         }
      }
   }

   private static void onPlayer() {
      if (minPostDelay.getInput() > 0.0) {
         lastPost = System.currentTimeMillis();
      }
   }

   @Override
   public void onPreMotion(MotionEvent e) {
      Minecraft mc = mc();
      if (mc.field_71462_r == null && !mc.field_71439_g.field_71075_bZ.field_75100_b) {
         if (PlayerUtils.holdingScaffoldBlock()) {
            if (showBlockCount.isToggled()) {
               updateCount();
            }

            if (delayUntilPre.isToggled() && heldPlace != null) {
               if (PacketUtils.noUseOrDig()) {
                  PacketUtils.sendThroughLag(heldPlace);
                  PlayerUtils.swing(silentSwing.isToggled(), true);
               }

               heldPlace = null;
            }

            if (fastPlaceOnJump.isToggled() && ModuleManager.enabled("FastPlace") == null && Mouse.isButtonDown(1)) {
               if (mc.field_71439_g.field_70181_x > 0.0) {
                  setRightClickDelay(1);
               } else if (!pitchCheck.isToggled()) {
                  setRightClickDelay(1000);
               }
            }

            if (motion.isNotDefault()
               && mc.field_71439_g.field_70122_E
               && PlayerUtils.isMoving()
               && (!pitchCheck.isToggled() || mc.field_71439_g.field_70125_A >= 70.0F)) {
               PlayerUtils.multiplyMotion(motion.getInput());
            }
         }
      }
   }

   public static void renderCount() {
      boolean requested = ModuleManager.enabled("AutoPlace") != null
         && showBlockCount != null
         && showBlockCount.isToggled()
         && countText != null
         && ScaffoldModule.countText == null
         && FastPlaceModule.countText() == null;
      COUNT_TRANSITION.render(requested, AutoPlaceModule::drawCount);
      if (!requested && COUNT_TRANSITION.reveal() <= 0.0F) {
         countText = null;
      }
   }

   private static void drawCount() {
      if (countText != null) {
         Minecraft mc = mc();
         long now = System.currentTimeMillis();
         int alpha;
         if (ModuleManager.enabled("AutoPlace") == null || !showBlockCount.isToggled()) {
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

   private static void updateCount() {
      int n = mc().field_71439_g.func_70694_bm().field_77994_a;
      String color = null;
      if (n <= 5) {
         color = "§c";
      } else if (n <= 15) {
         color = "§6";
      } else if (n <= 25) {
         color = "§e";
      }

      countText = color == null ? n + " blocks" : color + n + "§f blocks";
   }
}
