package xyz.daikirai.via.modern;

import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiSlot;
import net.minecraft.client.renderer.Tessellator;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Picks the version to join servers with.
 *
 * <p>Every version a 1.8 client can reach through Via, newest first, grouped the way the catalogue
 * groups them. Choosing one stores it as the global choice and returns to the screen that opened this.
 *
 * <p>Sizes come from {@code GuiScreen} at {@link #initGui()} rather than being fixed, because the
 * window can be resized while this screen is open. {@code ViaUi} is safe to call before Via has
 * finished loading: {@link ViaUi#versionGroups()} then returns an empty map and the list simply shows
 * the status line, which is why there is no loading spinner to get stuck behind.</p>
 */
public final class GuiVersionPicker extends GuiScreen {
    private final GuiScreen parent;
    private VersionList list;
    private String status;

    public GuiVersionPicker(GuiScreen parent) {
        this.parent = parent;
    }

    @Override
    public void initGui() {
        list = new VersionList();
        // GuiSlot is positioned by its constructor; these two calls are the 1.8.9 names for showing
        // the selection highlight and hooking the list into this screen's input.
        list.setShowSelectionBox(true);
        buttonList.add(new GuiButton(0, width / 2 - 100, height - 28, 200, 20, "返回"));
        status = ViaUi.status();
    }

    @Override
    public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        list.handleMouseInput();
    }

    @Override
    protected void actionPerformed(GuiButton button) throws IOException {
        if (button.id == 0) {
            mc.displayGuiScreen(parent);
        }
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawDefaultBackground();
        list.drawScreen(mouseX, mouseY, partialTicks);

        drawCenteredString(fontRendererObj, "跨版本 · 选择要连接的版本", width / 2, 12, 0xFFFFFF);
        String hint = status != null
                ? status
                : ViaUi.versionCount() + " 个版本可用 · 选“自动”按服务器实际版本决定";
        drawCenteredString(fontRendererObj, hint, width / 2, 24, status != null ? 0xFF5555 : 0xA0A0A0);

        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }

    /** One row per version, plus the two non-version choices at the top. */
    private final class VersionList extends GuiSlot {
        private final List<ViaUi.Choice> rows = new ArrayList<ViaUi.Choice>();

        VersionList() {
            super(GuiVersionPicker.this.mc, GuiVersionPicker.this.width, GuiVersionPicker.this.height,
                    38, GuiVersionPicker.this.height - 40, 22);
            // "自动" and "1.8 原生" first, then everything the catalogue offers.
            rows.add(new ViaUi.Choice(ViaSettings.AUTO, "自动", "按服务器状态ping里报的版本决定"));
            rows.add(new ViaUi.Choice(ViaSettings.NATIVE, "1.8 原生", "不转换"));
            for (Map.Entry<String, List<ViaUi.Choice>> group : ViaUi.versionGroups().entrySet()) {
                for (ViaUi.Choice choice : group.getValue()) {
                    // Skip the duplicate 1.8 entry the catalogue also lists.
                    if (ViaSettings.NATIVE.equals(choice.choice)) continue;
                    rows.add(choice);
                }
            }
        }

        @Override
        protected int getSize() {
            return rows.size();
        }

        @Override
        protected void elementClicked(int index, boolean doubleClick, int mouseX, int mouseY) {
            if (index < 0 || index >= rows.size()) return;
            ViaUi.setGlobal(rows.get(index).choice);
            // A global change invalidates every cached ping, and the list has to re-ping to show the
            // new compatibility. Closing the screen is what the caller expects after a pick anyway.
            mc.displayGuiScreen(parent);
        }

        @Override
        protected boolean isSelected(int index) {
            return index >= 0 && index < rows.size()
                    && rows.get(index).choice.equals(ViaSettings.global());
        }

        @Override
        protected void drawBackground() {
            drawDefaultBackground();
        }

        @Override
        protected void drawSlot(int index, int x, int y, int height, int mouseX, int mouseY) {
            if (index < 0 || index >= rows.size()) return;
            ViaUi.Choice choice = rows.get(index);
            int colour = isSelected(index) ? 0x55FF55 : 0xFFFFFF;
            drawString(fontRendererObj, choice.label, x + 4, y + 2, colour);
            drawString(fontRendererObj, choice.detail, x + 4, y + 12, 0x808080);
        }
    }
}