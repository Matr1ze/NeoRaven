package xyz.daikirai.module.movement;

import java.util.Timer;
import java.util.TimerTask;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.gui.GuiIngameMenu;
import net.minecraft.client.settings.GameSettings;
import net.minecraftforge.client.event.GuiOpenEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import org.lwjgl.input.Mouse;
import xyz.daikirai.client.Chat;
import xyz.daikirai.gui.ClickGui;
import xyz.daikirai.gui.HudEditor;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.util.MoveUtils;

public class TimerModule extends Module {
   public static TimerModule instance;
   public static SliderSetting multiplierSlider;
   public static SliderSetting sliderA;
   public static SliderSetting sliderB;
   public static SliderSetting sliderC;
   public static ButtonSetting disableChatMenu;
   public static ButtonSetting disableOnTeleport;
   public static ButtonSetting resetOnInput;
   public static ButtonSetting strafeOnly;
   public static float speed;
   private static int slider;
   private Timer timer;
   private boolean resetByInput;

   public TimerModule(int key) {
      super("Timer", Category.movement, key);
      instance = this;
   }

   @Override
   public void link() {
      multiplierSlider = (SliderSetting)ModuleManager.setting(this, "Multiplier slider");
      sliderA = (SliderSetting)ModuleManager.setting(this, "Slider A");
      sliderB = (SliderSetting)ModuleManager.setting(this, "Slider B");
      sliderC = (SliderSetting)ModuleManager.setting(this, "Slider C");
      disableChatMenu = (ButtonSetting)ModuleManager.setting(this, "Disable chat & menu");
      disableOnTeleport = (ButtonSetting)ModuleManager.setting(this, "Disable on teleport");
      resetOnInput = (ButtonSetting)ModuleManager.setting(this, "Reset on input");
      strafeOnly = (ButtonSetting)ModuleManager.setting(this, "Strafe only");
   }

   private static Minecraft mc() {
      return Minecraft.func_71410_x();
   }

   private static SliderSetting activeSlider() {
      return slider == 1 ? sliderB : (slider == 2 ? sliderC : sliderA);
   }

   private static boolean inClientGui() {
      return mc().field_71462_r instanceof ClickGui || mc().field_71462_r instanceof HudEditor;
   }

   public static boolean slowed() {
      return speed > 0.0F && speed < 0.25;
   }

   @Override
   public boolean canBeEnabled() {
      if (inClientGui()) {
         Chat.moduleMessage(this, "&cCannot be enabled from GUI.");
         return false;
      } else {
         return true;
      }
   }

   @Override
   public void onEnable() {
      this.timer = new Timer();
      this.timer.scheduleAtFixedRate(new TimerTask() {
         @Override
         public void run() {
            TimerModule t = TimerModule.this;
            if (Chat.inWorld() && (!TimerModule.slowed() || TimerModule.mc().field_71462_r == null || TimerModule.inClientGui())) {
               t.pollBind();
               if (t.isEnabled()) {
                  if (TimerModule.slowed()) {
                     Module scaffold = ModuleManager.get("Scaffold");
                     Module stasis = ModuleManager.get("Stasis");
                     if (scaffold != null) {
                        scaffold.pollBind();
                     }

                     if (stasis != null) {
                        stasis.pollBind();
                     }
                  }

                  if (TimerModule.resetOnInput.enabled) {
                     boolean input = false;
                     if (!Mouse.isButtonDown(0) && !Mouse.isButtonDown(1)) {
                        int held = -1;

                        for (int i = 0; i < 9; i++) {
                           if (GameSettings.func_100015_a(TimerModule.mc().field_71474_y.field_151456_ac[i])) {
                              held = i;
                              break;
                           }
                        }

                        if (held != -1 && held != TimerModule.mc().field_71439_g.field_71071_by.field_70461_c) {
                           input = true;
                        }
                     } else {
                        input = true;
                     }

                     if (input) {
                        MoveUtils.resetTimer();
                        t.resetByInput = true;
                     }
                  }
               }
            } else {
               t.disable();
            }
         }
      }, 0L, 50L);
   }

   @Override
   public void onDisable() {
      if (this.timer != null) {
         this.timer.cancel();
         this.timer.purge();
         this.timer = null;
      }

      MoveUtils.resetTimer();
      speed = 0.0F;
      this.resetByInput = false;
   }

   @Override
   public void onUpdate() {
      if (this.resetByInput) {
         this.resetByInput = false;
         MoveUtils.resetTimer();
      } else if (strafeOnly.enabled && mc().field_71439_g.field_70702_br == 0.0F) {
         MoveUtils.resetTimer();
      } else {
         double d = activeSlider().getInput();
         if (d == 0.0) {
            d = 5.0E-4;
         }

         speed = (float)d;
         MoveUtils.setTimer(speed);
      }
   }

   @Override
   public void guiUpdate() {
      slider = (int)multiplierSlider.getInput();
   }

   @SubscribeEvent
   public void onGuiOpen(GuiOpenEvent e) {
      if (disableChatMenu.enabled && (e.gui instanceof GuiChat || e.gui instanceof GuiIngameMenu)) {
         Chat.moduleMessage(ModuleManager.gui, "&cCannot open " + (e.gui instanceof GuiChat ? "chat" : "menu") + ".");
         e.setCanceled(true);
      }
   }

   public static void onS08() {
      if (speed > 0.0F && disableOnTeleport.enabled) {
         instance.disable();
      }
   }
}
