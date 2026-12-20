package xyz.daikirai.module.player;

import net.minecraft.client.Minecraft;
import net.minecraft.entity.EntityLivingBase;
import net.minecraftforge.fml.relauncher.ReflectionHelper;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.setting.ButtonSetting;

public class DelayRemoverModule extends Module {
   public static ButtonSetting hitreg;
   public static ButtonSetting jumpTicks;

   public DelayRemoverModule(int key) {
      super("Delay Remover", Category.player, key);
   }

   @Override
   public void link() {
      hitreg = (ButtonSetting)ModuleManager.setting(this, "1.7 hitreg");
      jumpTicks = (ButtonSetting)ModuleManager.setting(this, "Remove jump ticks");
   }

   @Override
   public void onUpdate() {
      Minecraft mc = Minecraft.func_71410_x();
      if (hitreg.enabled) {
         try {
            ReflectionHelper.setPrivateValue(Minecraft.class, mc, 0, new String[]{"leftClickCounter", "field_71429_W"});
         } catch (Exception var4) {
         }
      }

      if (jumpTicks.enabled) {
         try {
            int n = (Integer)ReflectionHelper.getPrivateValue(EntityLivingBase.class, mc.field_71439_g, new String[]{"jumpTicks", "field_70773_bE"});
            if (n > 3) {
               ReflectionHelper.setPrivateValue(EntityLivingBase.class, mc.field_71439_g, 3, new String[]{"jumpTicks", "field_70773_bE"});
            }
         } catch (Exception var3) {
         }
      }
   }
}
