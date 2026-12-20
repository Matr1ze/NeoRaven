package xyz.daikirai.module.client;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.FMLCommonHandler;
import xyz.daikirai.client.ImeCompatibility;
import xyz.daikirai.client.ImeCompositionBridge;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.setting.ButtonSetting;

public final class ImeCompatibilityModule extends Module {
   private final ImeCompatibility.Events events = new ImeCompatibility.Events();
   public static ImeCompatibilityModule instance;
   private ButtonSetting renderIme;

   public ImeCompatibilityModule(int key) {
      super("IME Compatibility", Category.client, key);
      instance = this;
   }

   public boolean renderImeInGame() {
      return this.renderIme != null && this.renderIme.isToggled();
   }

   @Override
   public void onEnable() {
      this.renderIme = (ButtonSetting)ModuleManager.setting(this, "Render IME in game");
      ImeCompatibility.enable();
      MinecraftForge.EVENT_BUS.register(this.events);
      FMLCommonHandler.instance().bus().register(this.events);
   }

   @Override
   public void onDisable() {
      ImeCompositionBridge.setActive(false);
      MinecraftForge.EVENT_BUS.unregister(this.events);
      FMLCommonHandler.instance().bus().unregister(this.events);
      ImeCompatibility.disable();
   }
}
