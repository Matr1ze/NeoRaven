package xyz.daikirai.module.render;

import net.minecraft.client.gui.GuiChat;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.InputEvent;
import org.lwjgl.input.Keyboard;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.ChatCommandsModule;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.SliderSetting;

/** Komorebi's always-on chat. The two chat mixins share these settings after modules are linked. */
public final class ChatModule extends Module {
    private static ChatModule instance;
    private SliderSetting openHeight, width, closedHeight, disappear;
    private ButtonSetting background, hidePlayers;

    public ChatModule(int key) {
        super("Chat", Category.render, key);
    }

    @Override
    public void link() {
        openHeight = (SliderSetting) ModuleManager.setting(this, "Open Height");
        width = (SliderSetting) ModuleManager.setting(this, "Width");
        closedHeight = (SliderSetting) ModuleManager.setting(this, "Max Closed Height");
        disappear = (SliderSetting) ModuleManager.setting(this, "Message disappearance speed");
        background = (ButtonSetting) ModuleManager.setting(this, "Background");
        hidePlayers = (ButtonSetting) ModuleManager.setting(this, "Hide Player Source Messages");
        instance = this;
        MinecraftForge.EVENT_BUS.register(this);
    }

    @SubscribeEvent
    public void openCommand(InputEvent.KeyInputEvent event) {
        if (mc.currentScreen != null || mc.thePlayer == null || !Keyboard.getEventKeyState()
                || Keyboard.isRepeatEvent() || !ModuleManager.chatCommands.isEnabled()) return;
        String prefix = ChatCommandsModule.prefix;
        if (Keyboard.getEventCharacter() == prefix.charAt(0)) mc.displayGuiScreen(new GuiChat(prefix));
    }

    public static ChatModule get() { return instance; }

    @Override public boolean isEnabled() { return true; }
    @Override public boolean persistsEnabledState() { return false; }
    @Override public void disable() { }

    public int width(int screenWidth) { return Math.min((int) width.getInput(), screenWidth - 10); }
    public int height(boolean open) { return (int) (open ? openHeight : closedHeight).getInput(); }
    public int disappearanceMs() { return (int) disappear.getInput(); }
    public boolean background() { return background.isToggled(); }
    public boolean hidePlayers() { return hidePlayers.isToggled(); }
}
