package xyz.daikirai.module.movement;

import net.minecraft.client.Minecraft;
import net.minecraft.util.BlockPos;
import xyz.daikirai.client.Chat;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.util.TeleportPath;

public class VClipModule extends Module {
   public static SliderSetting distance;
   public static ButtonSetting sendMessage;
   public static ButtonSetting sendPackets;

   public VClipModule(int key) {
      super("VClip", Category.movement, key);
   }

   @Override
   public void link() {
      distance = (SliderSetting)ModuleManager.setting(this, "Distance");
      sendMessage = (ButtonSetting)ModuleManager.setting(this, "Send message");
      sendPackets = (ButtonSetting)ModuleManager.setting(this, "Send packets");
   }

   private static String format(double d) {
      return d == Math.floor(d) ? Long.toString((long)d) : Double.toString(d);
   }

   @Override
   public void onEnable() {
      Minecraft mc = Minecraft.func_71410_x();
      double d = distance.getInput();
      if (d != 0.0) {
         if (sendPackets.enabled) {
            TeleportPath.teleport(new BlockPos(mc.field_71439_g.field_70165_t, mc.field_71439_g.field_70163_u + d, mc.field_71439_g.field_70161_v), false);
         } else {
            mc.field_71439_g.func_70107_b(mc.field_71439_g.field_70165_t, mc.field_71439_g.field_70163_u + d, mc.field_71439_g.field_70161_v);
         }

         if (sendMessage.enabled) {
            Chat.print("&7Teleported you " + (d > 0.0 ? "upwards" : "downwards") + " &b" + format(d) + " &7blocks.");
         }
      }

      this.disable();
   }
}
