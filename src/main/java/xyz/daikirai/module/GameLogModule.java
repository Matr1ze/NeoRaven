package xyz.daikirai.module;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.InputEvent;
import org.lwjgl.input.Keyboard;
import xyz.daikirai.client.GameLog;
import xyz.daikirai.gui.onyx.GameLogScreen;
import xyz.daikirai.module.setting.SliderSetting;

public final class GameLogModule extends Module {
    public static final String NAME = "Game Console";
    private SliderSetting windowMode;
    private GameLogScreen screen;
    private float floatingX = .5F;
    private float floatingY = .45F;

    public GameLogModule(int key) {
        super(NAME, Category.client, key);
    }

    @Override
    public void link() {
        windowMode = (SliderSetting) ModuleManager.setting(this, "Console window");
        GameLog.install();
        MinecraftForge.EVENT_BUS.register(new Object() {
            @SubscribeEvent
            public void onKey(InputEvent.KeyInputEvent event) {
                int key = getKeycode();
                if (key > 0 && Keyboard.getEventKey() == key && Keyboard.getEventKeyState()
                        && !Keyboard.isRepeatEvent() && mc.currentScreen == null
                        && mc.theWorld != null && mc.thePlayer != null) {
                    enable();
                }
            }
        });
    }

    @Override
    public boolean persistsEnabledState() { return false; }

    @Override
    public boolean supportsHoldBind() { return false; }

    /** Keyboard dispatch catches even presses that begin and end between module ticks. */
    @Override
    public boolean pollBind() { return getKeycode() < 0 && super.pollBind(); }

    @Override
    public void onEnable() {
        GameLog.install();
        GameLogScreen opened = new GameLogScreen(this, mc.currentScreen, windowMode.getInput() == 1);
        screen = opened;
        mc.displayGuiScreen(opened);
        if (mc.currentScreen != opened) screenClosed(opened);
    }

    @Override
    public void onDisable() {
        if (screen != null && mc.currentScreen == screen) screen.dismiss();
    }

    public void screenClosed(GameLogScreen closed) {
        if (screen != closed) return;
        screen = null;
        disable();
    }

    public float floatingX() { return floatingX; }
    public float floatingY() { return floatingY; }

    public void rememberPosition(float x, float y) {
        floatingX = x;
        floatingY = y;
    }
}
