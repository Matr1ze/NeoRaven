package xyz.daikirai.module.render;

import net.minecraft.network.play.server.S1DPacketEntityEffect;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.StatCollector;
import xyz.daikirai.client.Chat;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.util.Strings;

public class AntiDebuffModule extends Module {
   public static ButtonSetting alertInChat;
   public static ButtonSetting removeBlindness;
   public static ButtonSetting removeNausea;

   public AntiDebuffModule(int key) {
      super("AntiDebuff", Category.render, key);
   }

   @Override
   public void link() {
      alertInChat = (ButtonSetting)ModuleManager.setting(this, "Alert in chat");
      removeBlindness = (ButtonSetting)ModuleManager.setting(this, "Remove blindness");
      removeNausea = (ButtonSetting)ModuleManager.setting(this, "Remove nausea");
   }

   private void removeEffects() {
      if (Chat.inWorld()) {
         PotionEffect e;
         if (removeBlindness.isToggled() && (e = mc.field_71439_g.func_70660_b(Potion.field_76440_q)) != null) {
            mc.field_71439_g.func_70618_n(Potion.field_76440_q.field_76415_H);
            if (alertInChat.isToggled()) {
               alert(e.func_76456_a(), e.func_76458_c(), e.func_76459_b());
            }
         }

         if (removeNausea.isToggled() && (e = mc.field_71439_g.func_70660_b(Potion.field_76431_k)) != null) {
            mc.field_71439_g.func_70618_n(Potion.field_76431_k.field_76415_H);
            if (alertInChat.isToggled()) {
               alert(e.func_76456_a(), e.func_76458_c(), e.func_76459_b());
            }
         }
      }
   }

   private static void alert(int id, int amplifier, int duration) {
      String name = StatCollector.func_74838_a(Potion.field_76425_a[id].func_76393_a());
      Chat.print(
         "&b"
            + ModuleManager.get("AntiDebuff").getName()
            + "&7: &r&7Removing &d"
            + name
            + " "
            + (amplifier + 1)
            + " &7for &b"
            + SliderSetting.formatNumber(Strings.round(duration / 20.0, 1))
            + "&7s."
      );
   }

   @Override
   public void onEnable() {
      this.removeEffects();
   }

   @Override
   public void guiButtonToggled(ButtonSetting b) {
      if (b.isToggled() && (b == removeBlindness || b == removeNausea)) {
         this.removeEffects();
      }
   }

   public static boolean onEffect(S1DPacketEntityEffect p) {
      boolean drop = false;
      byte id = p.func_149427_e();
      if (id == Potion.field_76440_q.field_76415_H) {
         if (removeBlindness.isToggled()) {
            drop = true;
         }
      } else if (id == Potion.field_76431_k.field_76415_H && removeNausea.isToggled()) {
         drop = true;
      }

      if (drop) {
         if (alertInChat.isToggled()) {
            alert(id, p.func_149428_f(), p.func_180755_e());
         }

         return true;
      } else {
         return false;
      }
   }
}
