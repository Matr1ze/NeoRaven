package xyz.daikirai.module.render;

import net.minecraft.client.Minecraft;
import net.minecraft.network.INetHandler;
import net.minecraft.network.Packet;
import net.minecraft.network.play.server.S03PacketTimeUpdate;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent.ClientTickEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent.Phase;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.SliderSetting;

public final class AmbienceModule extends Module {
   private static final Minecraft mc = Minecraft.func_71410_x();
   public static AmbienceModule instance;
   public static SliderSetting mode;
   public static ButtonSetting timeEditor;
   public static SliderSetting time;
   public static ButtonSetting weatherEditor;
   public static SliderSetting weather;
   public static SliderSetting timeMode;
   public static SliderSetting staticTime;
   public static SliderSetting cycleSpeed;
   public static ButtonSetting reverseCycle;
   public static SliderSetting weatherMode;
   public static SliderSetting rainStrength;
   private int timeCycle;

   public AmbienceModule(int key) {
      super("Ambience", Category.render, key);
      instance = this;
   }

   @Override
   public void link() {
      mode = (SliderSetting)ModuleManager.setting(this, "Mode");
      timeEditor = (ButtonSetting)ModuleManager.setting(this, "Time editor");
      time = (SliderSetting)ModuleManager.setting(this, "Time");
      weatherEditor = (ButtonSetting)ModuleManager.setting(this, "Weather editor");
      weather = (SliderSetting)ModuleManager.setting(this, "Weather");
      timeMode = (SliderSetting)ModuleManager.setting(this, "Time mode");
      staticTime = (SliderSetting)ModuleManager.setting(this, "Static time");
      cycleSpeed = (SliderSetting)ModuleManager.setting(this, "Cycle speed");
      reverseCycle = (ButtonSetting)ModuleManager.setting(this, "Reverse cycle");
      weatherMode = (SliderSetting)ModuleManager.setting(this, "Weather mode");
      rainStrength = (SliderSetting)ModuleManager.setting(this, "Rain strength");
   }

   private static boolean xylitol() {
      return mode != null && Math.round(mode.getInput()) == 1L;
   }

   @Override
   public String getInfo() {
      return xylitol() ? "Ambience" : "Default";
   }

   @Override
   public void onEnable() {
      this.timeCycle = 0;
   }

   @Override
   public void onDisable() {
      this.timeCycle = 0;
   }

   @SubscribeEvent
   public void onTick(ClientTickEvent event) {
      if (event.phase == Phase.END && this.isEnabled() && mc.field_71441_e != null) {
         if (xylitol()) {
            if (Math.round(timeMode.getInput()) == 0L) {
               mc.field_71441_e.func_72877_b((long)staticTime.getInput());
            } else {
               mc.field_71441_e.func_72877_b(this.timeCycle);
               float speed = (float)cycleSpeed.getInput() * 10.0F;
               if (reverseCycle != null && reverseCycle.isToggled()) {
                  speed = -speed;
               }

               this.timeCycle += (int)speed;
               if (this.timeCycle > 24000) {
                  this.timeCycle = 0;
               } else if (this.timeCycle < 0) {
                  this.timeCycle = 24000;
               }
            }

            if (Math.round(weatherMode.getInput()) == 0L) {
               mc.field_71441_e.func_72894_k(0.0F);
            } else {
               mc.field_71441_e.func_72894_k((float)rainStrength.getInput());
            }
         } else {
            if (timeEditor != null && timeEditor.isToggled()) {
               mc.field_71441_e.func_72877_b((long)time.getInput());
            }

            if (weatherEditor != null && weatherEditor.isToggled()) {
               int index = (int)Math.round(weather.getInput());
               if (index == 1) {
                  mc.field_71441_e.func_72894_k(1.0F);
                  mc.field_71441_e.func_147442_i(0.0F);
               } else if (index == 2) {
                  mc.field_71441_e.func_72894_k(1.0F);
                  mc.field_71441_e.func_147442_i(1.0F);
               } else {
                  mc.field_71441_e.func_72894_k(0.0F);
                  mc.field_71441_e.func_147442_i(0.0F);
               }
            }
         }
      }
   }

   @Override
   public boolean onReceivePacket(Packet packet, INetHandler handler) {
      return this.isEnabled() && packet instanceof S03PacketTimeUpdate ? !xylitol() && (timeEditor == null || !timeEditor.isToggled()) : true;
   }
}
