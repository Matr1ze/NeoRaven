package xyz.daikirai.lua;

import java.io.IOException;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import org.lwjgl.input.Keyboard;
import xyz.daikirai.client.Profiles;
import xyz.daikirai.module.setting.ButtonSetting;

public final class LuaTextSetting extends ButtonSetting {
    private String value;

    LuaTextSetting(String name, String value) {
        super(name);
        saved = true;
        setValue(value);
    }

    public String value() {
        return value;
    }

    public void setValue(String value) {
        this.value = value.length() <= 512 ? value : value.substring(0, 512);
    }

    void edit() {
        Minecraft mc = Minecraft.getMinecraft();
        mc.displayGuiScreen(new Editor(mc.currentScreen));
    }

    private final class Editor extends GuiScreen {
        private final GuiScreen parent;
        private GuiTextField field;

        Editor(GuiScreen parent) {
            this.parent = parent;
        }

        @Override
        public void initGui() {
            String draft = field == null ? value : field.getText();
            int x = width / 2;
            int y = height / 2;
            field = new GuiTextField(0, fontRendererObj, x - 100, y - 18, 200, 20);
            field.setMaxStringLength(512);
            field.setText(draft);
            field.setFocused(true);
            buttonList.add(new GuiButton(1, x - 100, y + 12, 98, 20, "Save"));
            buttonList.add(new GuiButton(2, x + 2, y + 12, 98, 20, "Cancel"));
        }

        @Override
        public void updateScreen() {
            field.updateCursorCounter();
        }

        @Override
        public void drawScreen(int x, int y, float partialTicks) {
            drawDefaultBackground();
            drawCenteredString(fontRendererObj, onyxLabel(), width / 2, height / 2 - 38, 0xFFFFFF);
            field.drawTextBox();
            super.drawScreen(x, y, partialTicks);
        }

        @Override
        protected void keyTyped(char character, int key) throws IOException {
            if (key == Keyboard.KEY_RETURN || key == Keyboard.KEY_NUMPADENTER) finish(true);
            else if (key == Keyboard.KEY_ESCAPE) finish(false);
            else field.textboxKeyTyped(character, key);
        }

        @Override
        protected void mouseClicked(int x, int y, int button) throws IOException {
            field.mouseClicked(x, y, button);
            super.mouseClicked(x, y, button);
        }

        @Override
        protected void actionPerformed(GuiButton button) {
            finish(button.id == 1);
        }

        private void finish(boolean save) {
            if (save) {
                setValue(field.getText());
                Profiles.markModified();
            }
            mc.displayGuiScreen(parent);
        }
    }
}
