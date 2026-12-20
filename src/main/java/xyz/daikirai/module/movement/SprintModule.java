package xyz.daikirai.module.movement;

import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.client.settings.KeyBinding;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent.Phase;
import net.minecraftforge.fml.common.gameevent.TickEvent.RenderTickEvent;
import xyz.daikirai.client.Chat;
import xyz.daikirai.client.Overlay;
import xyz.daikirai.event.MotionEvent;
import xyz.daikirai.gui.SprintTextEditor;
import xyz.daikirai.gui.onyx.render.UI;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.combat.KillAuraModule;
import xyz.daikirai.module.combat.WTapModule;
import xyz.daikirai.module.player.ScaffoldModule;
import xyz.daikirai.module.player.TowerModule;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.util.PlayerUtils;
import xyz.daikirai.util.RenderUtils;

public class SprintModule extends Module {
   public static SprintModule instance;
   public static ButtonSetting editPosition;
   public static ButtonSetting disableBackwards;
   public static ButtonSetting displayText;
   public static ButtonSetting rainbow;
   public static String text = "[Sprint (Toggled)]";
   public static int posX = 5;
   public static int posY = 5;
   private static boolean stopBackwards;
   public static boolean sprinting;

   public SprintModule(int key) {
      super("Sprint", Category.movement, key);
      instance = this;
   }

   @Override
   public void link() {
      editPosition = (ButtonSetting)ModuleManager.setting(this, "Edit text position");
      disableBackwards = (ButtonSetting)ModuleManager.setting(this, "Disable backwards");
      displayText = (ButtonSetting)ModuleManager.setting(this, "Display text");
      rainbow = (ButtonSetting)ModuleManager.setting(this, "Rainbow");
   }

   private static Minecraft mc() {
      return Minecraft.func_71410_x();
   }

   @Override
   public void guiButtonToggled(ButtonSetting b) {
      if (b == editPosition) {
         mc().func_147108_a(new SprintTextEditor());
      }
   }

   public static void setText(String s) {
      text = Chat.color(s);
   }

   public static String storedText() {
      return text.replace("§", "&");
   }

   private static void setSprintKey(boolean down) {
      KeyBinding.func_74510_a(mc().field_71474_y.field_151444_V.func_151463_i(), down);
   }

   private static void stop() {
      setSprintKey(false);
      PlayerUtils.resetSprintToggleTimer();
      mc().field_71439_g.func_70031_b(false);
   }

   @Override
   public void onPreUpdate() {
      boolean sprint = true;
      if (stopBackwards) {
         stopBackwards = false;
         sprint = false;
      } else if (WTapModule.reset && !WTapModule.silent.enabled) {
         WTapModule.reset = false;
         sprint = false;
      } else if (ScaffoldModule.active && !TowerModule.vanillaTowering() && !ScaffoldModule.fastScaffold.canSprint()) {
         sprint = false;
      } else if (ModuleManager.enabled("NoSlow") == null
         || NoSlowModule.tickSlow == -1.0F && (!NoSlowModule.disableSprint.isToggled() || NoSlowModule.useTicks <= 0)) {
         if (ModuleManager.enabled("InvMove") == null
            || !InvMoveModule.busy() && (InvMoveModule.allowSprinting.isToggled() || !InvMoveModule.inInventory() && !InvMoveModule.inChestLike())) {
            if (KillAuraModule.target != null && KillAuraModule.disableSprintMidair.isToggled() && !mc().field_71439_g.field_70122_E) {
               sprint = false;
            }
         } else {
            sprint = false;
         }
      } else {
         sprint = false;
      }

      if (sprint) {
         setSprintKey(true);
         if (PlayerUtils.isMoving() && NoSlowModule.useTicks > 0) {
            mc().field_71439_g.func_70031_b(true);
         }
      } else {
         stop();
      }

      sprinting = sprint;
   }

   @Override
   public void onPreMotion(MotionEvent e) {
      if (disableBackwards.enabled
         && (mc().field_71439_g.field_70177_z != e.yaw || mc().field_71439_g.field_71158_b.field_78900_b > 0.0F)
         && !ScaffoldModule.active
         && PlayerUtils.direction(e).backward) {
         stopBackwards = true;
      }
   }

   @Override
   public void onDisable() {
      stopBackwards = false;
      if (!GameSettings.func_100015_a(mc().field_71474_y.field_151444_V)) {
         setSprintKey(false);
      }
   }

   @SubscribeEvent
   public void onRenderTick(RenderTickEvent e) {
      if (e.phase == Phase.END && displayText.enabled && Overlay.canRender()) {
         float var10002 = posX;
         float var10003 = posY;
         UI.drawHudLabelBackdrop(mc().field_71466_p, text, var10002, var10003, 255);
         var10002 = posX;
         var10003 = posY;
         int var10004 = rainbow.enabled ? RenderUtils.rainbow(2L, 0L) : -1;
         mc().field_71466_p.func_175063_a(text, var10002, var10003, var10004);
      }
   }
}
