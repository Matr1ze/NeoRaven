package xyz.daikirai.client;

import net.minecraft.entity.EntityLivingBase;
import net.minecraftforge.client.event.MouseEvent;
import xyz.daikirai.module.SettingsModule;

public final class MiddleClickFriends {
   private MiddleClickFriends() {
   }

   public static void onMouse(MouseEvent event) {
      if (event.buttonstate && event.button == 2 && SettingsModule.middleClickFriends.isToggled()) {
         EntityLivingBase e = BotCheck.lookingAt(100.0);
         if (!BotCheck.isBot(e) && !Friends.addFriend(e.func_70005_c_())) {
            Friends.removeFriend(e.func_70005_c_());
         }
      }
   }
}
