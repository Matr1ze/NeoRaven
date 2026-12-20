package xyz.daikirai.module.combat;

import java.awt.AWTException;
import java.awt.Robot;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraftforge.client.event.MouseEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import org.lwjgl.input.Mouse;
import xyz.daikirai.client.Chat;
import xyz.daikirai.client.Hypixel;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.util.ClickUtils;
import xyz.daikirai.util.PlayerUtils;

public class ClickAssistModule extends Module {
   public static SliderSetting chanceLeft;
   public static SliderSetting chanceRight;
   public static ButtonSetting disableInCreative;
   public static ButtonSetting disableInReplays;
   public static ButtonSetting leftClick;
   public static ButtonSetting weaponOnly;
   public static ButtonSetting onlyWhileTargeting;
   public static ButtonSetting rightClick;
   public static ButtonSetting blocksOnly;
   public static ButtonSetting above5Cps;
   private Robot robot;
   private boolean robotLeft;
   private boolean robotRight;

   public ClickAssistModule(int key) {
      super("ClickAssist", Category.combat, key);
   }

   @Override
   public void link() {
      disableInCreative = (ButtonSetting)ModuleManager.setting(this, "Disable in creative");
      disableInReplays = (ButtonSetting)ModuleManager.setting(this, "Disable in replays");
      leftClick = (ButtonSetting)ModuleManager.setting(this, "Left click");
      chanceLeft = (SliderSetting)ModuleManager.setting(this, "Chance left");
      weaponOnly = (ButtonSetting)ModuleManager.setting(this, "Weapon only");
      onlyWhileTargeting = (ButtonSetting)ModuleManager.setting(this, "Only while targeting");
      rightClick = (ButtonSetting)ModuleManager.setting(this, "Right click");
      chanceRight = (SliderSetting)ModuleManager.setting(this, "Chance right");
      blocksOnly = (ButtonSetting)ModuleManager.setting(this, "Blocks only");
      above5Cps = (ButtonSetting)ModuleManager.setting(this, "Above 5 cps");
   }

   private void release(int button) {
      if (button == 0) {
         if (this.robotLeft && !Mouse.isButtonDown(0)) {
            this.robot.mouseRelease(16);
         }
      } else if (button == 1 && this.robotRight && !Mouse.isButtonDown(1)) {
         this.robot.mouseRelease(4);
      }
   }

   @Override
   public void onDisable() {
      this.robotRight = false;
      this.robotLeft = false;
      this.robot = null;
   }

   @Override
   public void onEnable() {
      try {
         this.robot = new Robot();
      } catch (AWTException e) {
         this.disable();
      }
   }

   @SubscribeEvent(priority = EventPriority.HIGH)
   public void onMouse(MouseEvent e) {
      Minecraft mc = Minecraft.func_71410_x();
      if (e.button >= 0 && e.buttonstate && Chat.inWorld() && !AutoClickerModule.clicking()) {
         if (!disableInCreative.enabled || !mc.field_71439_g.field_71075_bZ.field_75098_d) {
            if (!disableInReplays.enabled || Hypixel.state != Hypixel.State.REPLAY) {
               if (mc.field_71462_r == null && !mc.field_71439_g.func_70113_ah()) {
                  if (e.button == 0 && leftClick.enabled) {
                     if (this.robotLeft) {
                        this.robotLeft = false;
                     } else {
                        if (weaponOnly.enabled && !PlayerUtils.holdingWeapon()) {
                           return;
                        }

                        if (onlyWhileTargeting.enabled && (mc.field_71476_x == null || !(mc.field_71476_x.field_72308_g instanceof EntityLivingBase))) {
                           return;
                        }

                        if (chanceLeft.getInput() != 100.0 && Math.random() >= chanceLeft.getInput() / 100.0) {
                           this.release(0);
                           return;
                        }

                        this.robot.mouseRelease(16);
                        this.robot.mousePress(16);
                        this.robotLeft = true;
                     }
                  } else if (e.button == 1 && rightClick.enabled) {
                     if (this.robotRight) {
                        this.robotRight = false;
                     } else {
                        if (blocksOnly.enabled) {
                           ItemStack s = mc.field_71439_g.func_70694_bm();
                           if (s == null || !(s.func_77973_b() instanceof ItemBlock)) {
                              this.release(1);
                              return;
                           }
                        }

                        if (above5Cps.enabled && ClickUtils.rightCps() <= 5) {
                           this.release(1);
                           return;
                        }

                        if (chanceRight.getInput() != 100.0 && Math.random() >= chanceRight.getInput() / 100.0) {
                           this.release(1);
                           return;
                        }

                        this.robot.mouseRelease(4);
                        this.robot.mousePress(4);
                        this.robotRight = true;
                     }
                  }

                  this.release(0);
                  this.release(1);
               } else {
                  this.release(0);
                  this.release(1);
               }
            }
         }
      }
   }
}
