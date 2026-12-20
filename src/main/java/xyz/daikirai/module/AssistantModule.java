package xyz.daikirai.module;

import xyz.daikirai.module.setting.SliderSetting;

public class AssistantModule extends Module {
   public static AssistantModule.Assistant assistant = AssistantModule.Assistant.Daisy;
   public static SliderSetting assistantSetting;

   public AssistantModule(int key) {
      super("Assistant", Category.client, key);
   }

   @Override
   public void link() {
      assistantSetting = (SliderSetting)ModuleManager.setting(this, "Assistant");
   }

   @Override
   public void guiUpdate() {
      assistant = AssistantModule.Assistant.values()[(int)assistantSetting.getInput()];
   }

   public enum Assistant {
      Daisy("&d", 2.5F),
      Jamal("&6", 0.8F),
      Simon("&3", 1.0F);

      public final String color;
      public final float pitch;

      Assistant(String color, float pitch) {
         this.color = color;
         this.pitch = pitch;
      }
   }
}
