package xyz.daikirai.gui.onyx.menu;

import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.gui.GuiMultiplayer;
import net.minecraft.client.gui.GuiOptions;
import net.minecraft.client.gui.GuiSelectWorld;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.input.Keyboard;
import xyz.daikirai.gui.onyx.render.UI;
import xyz.daikirai.module.ClickGuiModule;

/** Tablet title screen. Only this screen owns the desktop's interactive controls. */
public final class TabletMainMenu extends GuiMainMenu {
    private final TabletDesktop desktop = new TabletDesktop();
    private final AndroidWallpaperPicker picker = new AndroidWallpaperPicker();
    private final UI ui = new UI();

    @Override
    public void initGui() {
        ClickGuiModule.sync();
        MenuStyleSwitch.reset();
        picker.init();
        MenuBackground.prepareTabletPreviews();
        desktop.reset(width, height);
    }

    @Override
    public void drawScreen(int x, int y, float ticks) {
        ClickGuiModule.sync();
        int hot = picker.isOpen() || MenuStyleSwitch.isOpen() ? -1 : desktop.hit(x, y);
        float dt = desktop.draw(x, y, hot);
        picker.update(dt);
        float u = desktop.unit();
        ui.begin();
        // Keep the idle desktop clear. The usual switcher appears in the lower right or on Esc.
        if (!picker.isOpen() && (MenuStyleSwitch.isOpen() || (x > width - 128 * u && y > height - 128 * u))) {
            MenuStyleSwitch.draw(ui, !MenuTheme.dark(), width, height, x, y, dt);
        }
        picker.draw(ui, width, desktop.desktopHeight(), x, y);
        ui.end();
    }

    @Override
    protected void mouseClicked(int x, int y, int button) {
        if (button == 1 && y < desktop.desktopHeight()) {
            MenuStyleSwitch.reset();
            picker.openAt(x, y, width, desktop.desktopHeight());
            return;
        }
        if (picker.isOpen()) {
            if (picker.click(this, x, y, button)) sound();
            return;
        }
        if (button != 0) return;
        boolean switching = MenuStyleSwitch.isOpen();
        if (MenuStyleSwitch.click(x, y, width, height) || switching) return;
        int index = desktop.hit(x, y);
        if (index < 0) return;
        sound();
        switch (index) {
            case 0:
                if (ClickGuiModule.instance != null) ClickGuiModule.instance.enable();
                break;
            case 1:
                mc.displayGuiScreen(new GuiSelectWorld(this));
                break;
            case 2:
                mc.displayGuiScreen(new GuiMultiplayer(this));
                break;
            case 3:
                mc.displayGuiScreen(new AccountsScreen(this));
                break;
            case 4:
                mc.displayGuiScreen(new ProxyScreen(this));
                break;
            case 5:
                mc.displayGuiScreen(new GuiOptions(this, mc.gameSettings));
                break;
        }
    }

    private void sound() {
        mc.getSoundHandler().playSound(PositionedSoundRecord.create(new ResourceLocation("gui.button.press"), 1F));
    }

    @Override
    protected void keyTyped(char typedChar, int key) {
        if (picker.isOpen()) {
            picker.keyTyped(key);
            return;
        }
        if (MenuStyleSwitch.keyTyped(key)) return;
        if (key == Keyboard.KEY_ESCAPE) MenuStyleSwitch.open();
        else if (ClickGuiModule.instance != null && key != 0 && key == ClickGuiModule.instance.getKeycode()) {
            ClickGuiModule.instance.enable();
        }
    }

    @Override public void updateScreen() { }

    @Override
    public void onGuiClosed() {
        picker.reset();
        MenuStyleSwitch.reset();
    }
}
