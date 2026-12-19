package xyz.daikirai.gui.onyx.menu;

import static xyz.daikirai.client.UiLanguage.text;
import static xyz.daikirai.client.UiLanguage.format;
import xyz.daikirai.client.UiLanguage;
import net.minecraft.client.gui.GuiCreateWorld;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.storage.SaveFormatComparator;
import xyz.daikirai.gui.onyx.material.Material;
import xyz.daikirai.gui.onyx.render.Typeface;
import xyz.daikirai.gui.onyx.render.UI;

import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** Android-style singleplayer screen: the saved worlds as a Material list of cards. */
public final class AndroidSelectWorldScreen extends AndroidListScreen {

    private final List<SaveFormatComparator> worlds = new ArrayList<SaveFormatComparator>();
    private String loadError;

    public AndroidSelectWorldScreen(GuiScreen parent) {
        super(parent, MenuMotion.App.WORLDS);
    }

    @Override
    protected void onShown() {
        reload();
    }

    private void reload() {
        worlds.clear();
        try {
            worlds.addAll(mc.getSaveLoader().getSaveList());
            loadError = null;
        } catch (Exception error) {
            loadError = error.getMessage() == null ? "Could not read the world list" : error.getMessage();
        }
        selected = -1;
        scrollTarget = 0.0F;
    }

    @Override
    protected String title() {
        return "Singleplayer";
    }

    @Override
    protected String caption() {
        if (loadError != null) {
            return text(loadError);
        }
        return format(worlds.size() == 1 ? "%d world" : "%d worlds", worlds.size());
    }

    @Override
    protected int rowCount() {
        return worlds.size();
    }

    @Override
    protected String emptyText() {
        return "No worlds yet - create one to start";
    }

    @Override
    protected float rowHeight() {
        return 54.0F;
    }

    @Override
    protected void drawRow(int index, float x, float y, float width, float height) {
        SaveFormatComparator world = worlds.get(index);
        float cy = y + height / 2;
        M3Page.badge(ui, "\ue80b", 1, x + 14, cy);
        String name = world.getDisplayName();
        if (name == null || name.isEmpty()) name = world.getFileName();
        ui.text(Typeface.BODY_MEDIUM, ui.truncate(Typeface.BODY_MEDIUM, name, width - 72),
                x + 40, cy - 7, AndroidWallpaper.ink(), UI.ALIGN_LEFT);
        ui.text(Typeface.CAPTION, meta(world), x + 40, cy + 9, AndroidWallpaper.softInk(), UI.ALIGN_LEFT);
        ui.icon(index == selected ? "\ue5ca" : "\ue5cc", x + width - 8, cy, 18,
                index == selected ? AndroidWallpaper.primary() : AndroidWallpaper.softInk());
    }

    @Override protected String searchHint() { return "Search worlds"; }
    @Override protected String emptyIcon() { return "\ue80b"; }
    @Override protected String searchText(int index) {
        SaveFormatComparator world = worlds.get(index);
        return world.getDisplayName() + " " + world.getFileName() + " " + meta(world);
    }

    private String meta(SaveFormatComparator world) {
        StringBuilder text = new StringBuilder(world.getFileName());
        DateFormat format = DateFormat.getDateInstance(DateFormat.MEDIUM, UiLanguage.isChinese() ? Locale.SIMPLIFIED_CHINESE : Locale.US);
        text.append("  \u00b7  ").append(format.format(new Date(world.getLastTimePlayed())));
        String mode = world.getEnumGameType().getName();
        if (!mode.isEmpty()) {
            text.append("  \u00b7  ").append(text(Character.toUpperCase(mode.charAt(0)) + mode.substring(1)));
        }
        if (world.isHardcoreModeEnabled()) {
            text.append("  \u00b7  ").append(text("Hardcore"));
        }
        if (world.getCheatsEnabled()) {
            text.append("  \u00b7  ").append(text("Cheats"));
        }
        return ui.truncate(Typeface.CAPTION, text.toString(), cardWidth() - 130.0F);
    }

    @Override
    protected void activate(int index) {
        play(index);
    }

    private void play(int index) {
        if (index < 0 || index >= worlds.size() || busy) {
            return;
        }
        SaveFormatComparator world = worlds.get(index);
        busy = true;
        mc.displayGuiScreen(null);
        mc.setIngameFocus();
        mc.launchIntegratedServer(world.getFileName(), world.getDisplayName(), (WorldSettings) null);
    }

    @Override
    protected void buildActions(List<Action> actions) {
        actions.add(new Action(Tone.PRIMARY, "\ue037", "Play", () -> play(selected), selected >= 0));
        actions.add(new Action(selected < 0 ? Tone.PRIMARY : Tone.NORMAL, "\ue145", "Create New World",
                () -> mc.displayGuiScreen(createScreen()), true));
        actions.add(new Action(Tone.NORMAL, "\ue14d", "Re-Create", this::recreate, selected >= 0));
        actions.add(new Action(Tone.DELETE, "\ue872", "Delete", this::askDelete, selected >= 0));
    }

    private GuiCreateWorld createScreen() {
        return new GuiCreateWorld(this) {
            private int cursorX, cursorY;

            @Override
            public void drawScreen(int x, int y, float ticks) {
                cursorX = x;
                cursorY = y;
                super.drawScreen(x, y, ticks);
            }

            @Override
            public void drawDefaultBackground() {
                AndroidListScreen.beginLayer(ui, AndroidSelectWorldScreen.this, width, height, cursorX, cursorY, 0);
                // Keep vanilla's white text legible above the list, including More World Options.
                float panel = Math.min(width - 4, 344);
                ui.rounded((width - panel) / 2, 4, panel, height - 8, 14, 0xFF24232D);
                ui.end();
            }
        };
    }

    private void recreate() {
        if (selected < 0 || selected >= worlds.size()) {
            return;
        }
        SaveFormatComparator world = worlds.get(selected);
        GuiCreateWorld screen = createScreen();
        if (mc.getSaveLoader().getWorldInfo(world.getFileName()) != null) {
            screen.recreateFromExistingWorld(mc.getSaveLoader().getWorldInfo(world.getFileName()));
        }
        mc.displayGuiScreen(screen);
    }

    private void askDelete() {
        if (selected < 0 || selected >= worlds.size()) {
            return;
        }
        final SaveFormatComparator world = worlds.get(selected);
        confirm("Delete world?", format("\"%s\" and its folder will be deleted permanently.", world.getDisplayName()),
                "Delete", () -> delete(world));
    }

    private void delete(SaveFormatComparator world) {
        mc.getSaveLoader().deleteWorldDirectory(world.getFileName());
        int keep = selected;
        reload();
        if (keep < worlds.size()) {
            selected = Math.max(0, keep);
        }
    }
}
