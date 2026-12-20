package xyz.daikirai.module.player;

import net.minecraft.client.Minecraft;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.MovingObjectPosition.MovingObjectType;
import org.lwjgl.input.Mouse;
import xyz.daikirai.client.BotCheck;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.util.PlayerUtils;

public class GhostHandModule extends Module {
   public static GhostHandModule instance;
   public static ButtonSetting allowMining;
   public static ButtonSetting allowPlacing;
   public static ButtonSetting disableWithWeapon;
   public static ButtonSetting disableOnBots;
   public static ButtonSetting onlyTools;
   public static ButtonSetting onlySneaking;

   public GhostHandModule(int key) {
      super("GhostHand", Category.player, key);
      instance = this;
   }

   @Override
   public void link() {
      allowMining = (ButtonSetting)ModuleManager.setting(this, "Allow mining");
      allowPlacing = (ButtonSetting)ModuleManager.setting(this, "Allow placing");
      disableWithWeapon = (ButtonSetting)ModuleManager.setting(this, "Disable with weapon");
      disableOnBots = (ButtonSetting)ModuleManager.setting(this, "Disable on bots");
      onlyTools = (ButtonSetting)ModuleManager.setting(this, "Only while holding tools");
      onlySneaking = (ButtonSetting)ModuleManager.setting(this, "Only while sneaking");
   }

   @Override
   public boolean overrideMouseOver() {
      Minecraft mc = Minecraft.func_71410_x();
      if (mc.field_71476_x == null || mc.field_71476_x.field_72313_a != MovingObjectType.ENTITY) {
         return false;
      } else if (!allowMining.enabled && Mouse.isButtonDown(0)) {
         return false;
      } else if (!allowPlacing.enabled && Mouse.isButtonDown(1)) {
         return false;
      } else if (disableWithWeapon.enabled && PlayerUtils.holdingWeapon()) {
         return false;
      } else if (onlyTools.enabled && !PlayerUtils.holdingTool()) {
         return false;
      } else if (onlySneaking.enabled && !mc.field_71439_g.func_70093_af()) {
         return false;
      } else if (disableOnBots.enabled && BotCheck.isBot(mc.field_71476_x.field_72308_g, false)) {
         return false;
      } else {
         MovingObjectPosition hit = BotCheck.rayTraceBlocks(mc.field_71442_b.func_78757_d());
         if (hit != null && hit.field_72313_a == MovingObjectType.BLOCK) {
            mc.field_71476_x = hit;
            return true;
         } else {
            return false;
         }
      }
   }
}
