package xyz.daikirai.module.combat;

import net.minecraft.client.Minecraft;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraftforge.event.entity.living.LivingEvent.LivingUpdateEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import xyz.daikirai.client.BotCheck;
import xyz.daikirai.client.Chat;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.module.world.AntiBotModule;
import xyz.daikirai.util.MathUtils;
import xyz.daikirai.util.PlayerUtils;

public class TPAuraModule extends Module {
   public static SliderSetting range;
   public static ButtonSetting weaponOnly;
   private double offX;
   private double offY;
   private double offZ;

   public TPAuraModule(int key) {
      super("TPAura", Category.combat, key);
   }

   @Override
   public void link() {
      range = (SliderSetting)ModuleManager.setting(this, "Range");
      weaponOnly = (ButtonSetting)ModuleManager.setting(this, "Weapon only");
   }

   @Override
   public void onEnable() {
      if (range.getInput() == 0.0) {
         Chat.print("&cTPAura range values are set to 0.");
         this.disable();
      } else {
         this.newOffset();
      }
   }

   @SubscribeEvent
   public void onLivingUpdate(LivingUpdateEvent e) {
      Minecraft mc = Minecraft.func_71410_x();
      if (Chat.inWorld() && mc.field_71439_g.field_70738_aO > 0 && mc.field_71439_g.field_70737_aN == mc.field_71439_g.field_70738_aO) {
         this.newOffset();
      }
   }

   @Override
   public void onUpdate() {
      Minecraft mc = Minecraft.func_71410_x();
      if (!weaponOnly.enabled || PlayerUtils.holdingWeapon()) {
         for (EntityPlayer p : mc.field_71441_e.field_73010_i) {
            if (p != mc.field_71439_g
               && p.field_70725_aQ == 0
               && !(mc.field_71439_g.func_70032_d(p) > range.getInput())
               && !AntiBotModule.ignored(p)
               && !BotCheck.isBot(p)) {
               mc.field_71439_g.func_70107_b(p.field_70165_t + this.offX, p.field_70163_u + this.offY, p.field_70161_v + this.offZ);
               PlayerUtils.attack(p, false);
               break;
            }
         }
      }
   }

   private void newOffset() {
      this.offX = randomInt(-15, 15) / 10.0;
      this.offY = randomInt(10, 15) / 10.0;
      this.offZ = randomInt(-15, 15) / 10.0;
   }

   private static int randomInt(int a, int b) {
      return MathUtils.RANDOM.nextInt(b - a + 1) + a;
   }
}
