package xyz.daikirai.module.client;

import net.minecraftforge.common.MinecraftForge;
import xyz.daikirai.client.ImeCompatibility;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.setting.ButtonSetting;

/** Automatically switches Windows IME mode between gameplay and text-entry screens. */
public final class ImeCompatibilityModule extends Module {
    private final ImeCompatibility.Events events = new ImeCompatibility.Events();
    public static ImeCompatibilityModule instance;
    private ButtonSetting renderIme;
    public ImeCompatibilityModule(int key) { super("IME Compatibility", Category.client, key); instance = this; }
    public boolean renderImeInGame() { return renderIme != null && renderIme.isToggled(); }
    @Override public void onEnable() {
        renderIme = (ButtonSetting) ModuleManager.setting(this, "Render IME in game");
        ImeCompatibility.enable();
        xyz.daikirai.client.ImeCompositionBridge.setActive(renderImeInGame());
        MinecraftForge.EVENT_BUS.register(events);
        net.minecraftforge.fml.common.FMLCommonHandler.instance().bus().register(events);
    }
    @Override public void onDisable() {
        xyz.daikirai.client.ImeCompositionBridge.setActive(false);
        MinecraftForge.EVENT_BUS.unregister(events);
        net.minecraftforge.fml.common.FMLCommonHandler.instance().bus().unregister(events);
        ImeCompatibility.disable();
    }
}
