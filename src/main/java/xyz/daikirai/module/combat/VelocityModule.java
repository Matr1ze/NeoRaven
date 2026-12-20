package xyz.daikirai.module.combat;

import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.GameSettings;
import net.minecraftforge.event.entity.living.LivingEvent.LivingUpdateEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import xyz.daikirai.client.Chat;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.util.PlayerUtils;

public class VelocityModule extends Module {
   public static SliderSetting horizontal;
   public static SliderSetting vertical;
   public static SliderSetting chance;
   public static ButtonSetting onlyWhileTargeting;
   public static ButtonSetting disableWhileHoldingS;

   public VelocityModule(int key) {
      super("Velocity", Category.combat, key);
   }

   @Override
   public void link() {
      horizontal = (SliderSetting)ModuleManager.setting(this, "Horizontal");
      vertical = (SliderSetting)ModuleManager.setting(this, "Vertical");
      chance = (SliderSetting)ModuleManager.setting(this, "Chance");
      onlyWhileTargeting = (ButtonSetting)ModuleManager.setting(this, "Only while targeting");
      disableWhileHoldingS = (ButtonSetting)ModuleManager.setting(this, "Disable while holding S");
   }

   @SubscribeEvent
   public void onLivingUpdate(LivingUpdateEvent e) {
      Minecraft mc = Minecraft.func_71410_x();
      if (e.entity == mc.field_71439_g && Chat.inWorld()) {
         if (ModuleManager.enabled("AntiKnockback") == null) {
            if (mc.field_71439_g.field_70738_aO > 0 && mc.field_71439_g.field_70737_aN == mc.field_71439_g.field_70738_aO) {
               if (Math.abs(System.currentTimeMillis() - PlayerUtils.lastFireballOnBlock) >= 400L) {
                  if (!onlyWhileTargeting.enabled || PlayerUtils.targetMatches(1)) {
                     if (!disableWhileHoldingS.enabled || !GameSettings.func_100015_a(mc.field_71474_y.field_74368_y)) {
                        if (chance.getInput() == 100.0 || Math.random() < chance.getInput() / 100.0) {
                           if (horizontal.getInput() != 100.0) {
                              double d = horizontal.getInput() / 100.0;
                              mc.field_71439_g.field_70159_w *= d;
                              mc.field_71439_g.field_70179_y *= d;
                           }

                           if (vertical.getInput() != 100.0) {
                              mc.field_71439_g.field_70181_x = mc.field_71439_g.field_70181_x * (vertical.getInput() / 100.0);
                           }
                        }
                     }
                  }
               }
            }
         }
      }
   }
}
