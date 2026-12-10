package xyz.daikirai.module.client;

import net.minecraftforge.common.MinecraftForge;
import xyz.daikirai.client.ImeCompatibility;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;

/** Automatically switches Windows IME mode between gameplay and text-entry screens. */
public final class ImeCompatibilityModule extends Module {
    private final ImeCompatibility.Events events = new ImeCompatibility.Events();
    public ImeCompatibilityModule(int key) { super("IME Compatibility", Category.client, key); }
    @Override public void onEnable() {
        ImeCompatibility.refresh();
        MinecraftForge.EVENT_BUS.register(events);
        net.minecraftforge.fml.common.FMLCommonHandler.instance().bus().register(events);
    }
    @Override public void onDisable() {
        MinecraftForge.EVENT_BUS.unregister(events);
        net.minecraftforge.fml.common.FMLCommonHandler.instance().bus().unregister(events);
        ImeCompatibility.disable();
    }
}
