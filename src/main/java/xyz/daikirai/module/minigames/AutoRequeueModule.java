package xyz.daikirai.module.minigames;

import net.minecraft.event.ClickEvent;
import net.minecraft.event.ClickEvent.Action;
import net.minecraft.util.IChatComponent;
import net.minecraftforge.client.event.ClientChatReceivedEvent;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.util.MathUtils;
import xyz.daikirai.util.PlayerUtils;

public class AutoRequeueModule extends Module {
   public static AutoRequeueModule instance;
   public static SliderSetting delay;
   private static String command;
   private static int ticks;
   private static int waitTicks;

   public AutoRequeueModule(int key) {
      super("AutoRequeue", Category.minigames, key);
      instance = this;
   }

   @Override
   public void link() {
      delay = (SliderSetting)ModuleManager.setting(this, "Delay");
   }

   @Override
   public void onChat(ClientChatReceivedEvent e, String s) {
      if (s.charAt(0) == 'Y' && s.contains("Want to play again?")) {
         for (IChatComponent c : e.message.func_150253_a()) {
            ClickEvent click = c.func_150256_b().func_150235_h();
            if (click != null && click.func_150669_a() == Action.RUN_COMMAND) {
               command = click.func_150668_b();
               waitTicks = (int)(delay.getInput() * 20.0 + MathUtils.randomInt(1));
               break;
            }
         }
      }
   }

   @Override
   public void onPreUpdate() {
      if (command != null && ++ticks >= waitTicks) {
         PlayerUtils.sendChatMessage(command);
         instance.onDisable();
      }
   }

   @Override
   public void onDisable() {
      command = null;
      ticks = 0;
   }
}
