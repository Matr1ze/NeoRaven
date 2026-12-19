package xyz.daikirai.gui.onyx.menu;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import xyz.daikirai.client.UiLanguage;
import xyz.daikirai.gui.ColorEditor;
import xyz.daikirai.gui.onyx.Icons;
import xyz.daikirai.gui.onyx.Widgets;
import xyz.daikirai.gui.onyx.material.Material;
import xyz.daikirai.gui.onyx.material.Theme;
import xyz.daikirai.gui.onyx.render.Anim;
import xyz.daikirai.gui.onyx.render.Blur;
import xyz.daikirai.gui.onyx.render.Ease;
import xyz.daikirai.gui.onyx.render.Spring;
import xyz.daikirai.gui.onyx.render.Typeface;
import xyz.daikirai.gui.onyx.render.UI;
import xyz.daikirai.module.setting.ColorSetting;

import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

/** Desktop context menu, measured in a 304-unit wide design space. */
final class AndroidWallpaperPicker {
    private static final float WIDTH = 304;
    private static final float INSET = 7;
    private static final float TILE_HEIGHT = 105;
    private static final float ROW_TOP = TILE_HEIGHT + 2 * INSET;
    private static final float ROW_HEIGHT = 46;
    private static final float GAP = 2;
    private static final float HEIGHT = ROW_TOP + 4 * ROW_HEIGHT + 3 * GAP;
    private static final float MENU_WIDTH = 148;
    private static final float MENU_X = WIDTH - MENU_WIDTH - 8;
    private static final String[] LABELS = {"Dock colour", "Dark mode", "Background blur", "Clock face"};
    private static final String[] ICONS = {Icons.PALETTE, "\ue51c", "\ue3a5", "\ue8b5"};

    private final MenuBackground.Style[] styles = MenuBackground.styles();
    private final Spring[] expansion = new Spring[styles.length];
    private final Anim reveal = new Anim(0);
    private final Anim lift = new Anim(0);
    private final Spring dark = new Spring(0);
    private boolean open;
    private float scale;
    private int anchorX = -1;
    private int anchorY;
    private float left;
    private float top;
    private int pressed = -1;
    private Choice choice;
    private ColorSetting editing;

    private enum Choice {
        BLUR(2, MenuTheme.BLUR_OPTIONS, MenuTheme::blurMode, MenuTheme::setBlurMode),
        CLOCK(3, MenuTheme.CLOCK_OPTIONS, MenuTheme::clockStyle, MenuTheme::setClockStyle);

        final String[] labels;
        final IntSupplier selected;
        final IntConsumer select;
        final float top;

        Choice(int row, String[] labels, IntSupplier selected, IntConsumer select) {
            this.labels = labels;
            this.selected = selected;
            this.select = select;
            this.top = rowTop(row) - Widgets.menuFullHeight(labels.length) - 4;
        }

        int optionAt(float x, float y) {
            if (x < MENU_X || x >= MENU_X + MENU_WIDTH) return -1;
            return Widgets.menuOptionAt(y - top, labels.length);
        }
    }

    AndroidWallpaperPicker() {
        for (int i = 0; i < styles.length; i++) {
            expansion[i] = new Spring(0);
        }
    }

    void init() {
        if (editing != null) {
            // ColorEditor only changes the setting on Save. Cancel returns the initial value.
            if (editing.followsTheme() != MenuTheme.dockFollows()
                    || !editing.followsTheme() && editing.color() != MenuTheme.dockColor()) {
                MenuTheme.setDock(editing.color(), editing.followsTheme());
            }
            editing = null;
            open = true;
            reveal.set(1);
            lift.set(0);
        }
        dark.set(MenuTheme.dark() ? 1 : 0);
        for (int i = 0; i < styles.length; i++) {
            expansion[i].set(styles[i] == MenuBackground.current() ? 1 : 0);
        }
    }

    void open(int width, int height) {
        open = true;
        layout(width, height);
    }

    void openAt(int x, int y, int width, int height) {
        if (!open && progress() == 0) lift.set(44);
        lift.to(0, 320, Ease.EMPHASIZED_DECELERATE);
        anchorX = x;
        anchorY = y;
        choice = null;
        open(width, height);
    }

    boolean isOpen() {
        return open;
    }

    float progress() {
        return reveal.value();
    }

    private void close() {
        if (anchorX >= 0) lift.to(-32, 220, Ease.EMPHASIZED_ACCELERATE);
        open = false;
        choice = null;
        pressed = -1;
    }

    void reset() {
        close();
        reveal.set(0);
        lift.set(0);
        MenuBackground.releasePreviews();
    }

    void update(float dt) {
        if (!open && progress() == 0) return;
        if (anchorX >= 0) {
            // Both transitions travel upwards. Retarget from the current offset on quick reopens.
            dt = Math.min(dt, 34);
            lift.update(dt);
            reveal.to(open ? 1 : 0, open ? 240 : 220, open ? Ease.STANDARD : Ease.EMPHASIZED_ACCELERATE);
        } else {
            reveal.to(open ? 1 : 0, open ? 190 : 130, Ease.EMPHASIZED_DECELERATE);
        }
        reveal.update(dt);
        if (!open && reveal.isDone()) {
            if (anchorX < 0) reset();
            return;
        }
        if (!Mouse.isButtonDown(0)) pressed = -1;
        dark.target(MenuTheme.dark() ? 1 : 0).update(dt);
        for (int i = 0; i < styles.length; i++) {
            float target = styles[i] == MenuBackground.current() ? 1 : 0;
            expansion[i].target(target + (pressed == i ? 0.24F : 0)).update(dt);
        }
    }

    private static float anchored(float pointer, float length, float limit) {
        if (pointer + length > limit - 4 && pointer - length >= 4) return pointer - length;
        return Material.clamp(pointer, 4, limit - length - 4);
    }

    private void layout(int width, int height) {
        if (anchorX >= 0) {
            // Use the same animated origin for drawing, hovering and clicks.
            float fit = Math.min((width - 8) / WIDTH, (height - 8) / HEIGHT);
            float size = Math.min(fit, Theme.screenScale(height / 480.0F));
            left = anchored(anchorX, WIDTH * size, width);
            top = anchored(anchorY, HEIGHT * size, height) + lift.value() * size;
            scale = size;
            return;
        }
        float fit = Math.min(width * 0.8855F / WIDTH, height * 0.8443F / WIDTH);
        scale = Theme.screenScale(fit) * (0.94F + 0.06F * progress());
        left = (width - WIDTH * scale) / 2;
        top = (height - HEIGHT * scale) / 2;
    }

    void draw(UI ui, int width, int height, int mouseX, int mouseY) {
        if (progress() <= 0) return;
        layout(width, height);
        float x = (mouseX - left) / scale;
        float y = (mouseY - top) / scale;
        Blur.prepare();
        if (anchorX >= 0) ui.scissorPush(0, 0, width, height);
        ui.push();
        ui.translate(left, top);
        ui.scale(scale, 0, 0);
        ui.alphaPush(progress());
        int surface = MenuTheme.dark() ? 0xFF373850 : 0xFFECEBFA;
        int ink = MenuTheme.dark() ? 0xFFE6E6FA : 0xFF202037;
        ui.shadow(0, 0, WIDTH, HEIGHT, 20, 3);
        for (int i = 0; i < LABELS.length; i++) {
            float row = rowTop(i);
            float start = i == 0 ? 0 : row;
            float r1 = i == 0 ? 20 : 3;
            float r2 = i == LABELS.length - 1 ? 20 : 3;
            float h = row + ROW_HEIGHT - start;
            if (Blur.ready()) {
                ui.frostCorners(0, start, WIDTH, h, r1, r1, r2, r2, surface, 0.76F);
            } else {
                ui.roundedCorners(0, start, WIDTH, h, r1, r1, r2, r2, Material.withAlpha(surface, 0.92F));
            }
            boolean hover = choice == null && rowAt(x, y) == i;
            if (hover) {
                ui.roundedCorners(0, row, WIDTH, ROW_HEIGHT, 3, 3, r2, r2, Material.withAlpha(ink, 0.07F));
            }
            drawRow(ui, i, row + ROW_HEIGHT / 2, ink, hover);
        }
        drawTiles(ui, x, y);
        if (choice != null) {
            Widgets.menu(ui, Theme.scheme(), MENU_X, choice.top, MENU_WIDTH, choice.labels,
                    choice.selected.getAsInt(), choice.optionAt(x, y), 1);
        }
        ui.alphaPop();
        ui.pop();
        if (anchorX >= 0) ui.scissorPop();
    }

    private int dockColor() {
        return anchorX >= 0 ? TabletDesktop.dockColor() : AndroidWallpaper.dock();
    }

    private void drawRow(UI ui, int row, float cy, int ink, boolean hover) {
        ui.icon(ICONS[row], 21, cy, 20, ink);
        ui.text(Typeface.BODY, UiLanguage.text(LABELS[row]), 40, cy, ink, UI.ALIGN_LEFT);
        if (row == 0) {
            ui.rounded(WIDTH - 52, cy - 10, 38, 20, 10, dockColor());
            ui.outline(WIDTH - 52, cy - 10, 38, 20, 10, 1, Material.withAlpha(ink, 0.35F));
        } else if (row == 1) {
            Widgets.toggle(ui, Theme.scheme(), WIDTH - 14 - Widgets.SWITCH_WIDTH, cy - Widgets.SWITCH_HEIGHT / 2,
                    Material.clamp(dark.value(), 0, 1), hover, false);
        } else {
            Choice setting = row == 2 ? Choice.BLUR : Choice.CLOCK;
            String value = setting.labels[setting.selected.getAsInt()];
            ui.text(Typeface.LABEL, UiLanguage.text(value), WIDTH - 36, cy, Material.withAlpha(ink, 0.8F), UI.ALIGN_RIGHT);
            ui.icon(Icons.EXPAND_MORE, WIDTH - 21, cy, 18, ink);
        }
    }

    // Both rendering and hit testing use the current spring widths, including during a reversal.
    private float tileUnit() {
        float total = 0;
        for (Spring spring : expansion) total += 1 + spring.value();
        return (WIDTH - (styles.length + 1) * INSET) / total;
    }

    private void drawTiles(UI ui, float x, float y) {
        float unit = tileUnit();
        float tx = INSET;
        for (int i = 0; i < styles.length; i++) {
            float amount = expansion[i].value();
            float w = unit * (1 + amount);
            MenuBackground.thumbnail(ui, styles[i], tx, INSET, w, TILE_HEIGHT, 10);
            if (choice == null && x >= tx && x < tx + w && y >= INSET && y < INSET + TILE_HEIGHT) {
                ui.rounded(tx, INSET, w, TILE_HEIGHT, 10, 0x16FFFFFF);
            }
            if (styles[i] == MenuBackground.current() && amount > 0.1F) {
                float size = 14 * (0.48F + 0.52F * amount);
                float cx = tx + w / 2;
                float cy = INSET + TILE_HEIGHT / 2;
                ui.alphaPush(Material.clamp((amount - 0.1F) * 1.6F, 0, 1));
                ui.circle(cx, cy, size, 0xDEBCC4E8);
                ui.icon(Icons.CHECK, cx, cy, size * 1.25F, 0xFF111E47);
                ui.alphaPop();
            }
            tx += w + INSET;
        }
    }

    private static float rowTop(int i) {
        return ROW_TOP + i * (ROW_HEIGHT + GAP);
    }

    private static int rowAt(float x, float y) {
        if (x < 0 || x >= WIDTH) return -1;
        for (int i = 0; i < LABELS.length; i++) {
            if (y >= rowTop(i) && y < rowTop(i) + ROW_HEIGHT) return i;
        }
        return -1;
    }

    boolean click(GuiScreen parent, int mouseX, int mouseY, int button) {
        float x = (mouseX - left) / scale;
        float y = (mouseY - top) / scale;
        if (button == 1 || x < 0 || x >= WIDTH || y < 0 || y >= HEIGHT) {
            close();
            return false;
        }
        if (button != 0) return false;
        if (choice != null) {
            int index = choice.optionAt(x, y);
            if (index >= 0) choice.select.accept(index);
            choice = null;
            return index >= 0;
        }
        if (y >= INSET && y < INSET + TILE_HEIGHT) {
            float unit = tileUnit();
            float tx = INSET;
            for (int i = 0; i < styles.length; i++) {
                float w = unit * (1 + expansion[i].value());
                if (x >= tx && x < tx + w) {
                    pressed = i;
                    MenuBackground.selectPreview(styles[i]);
                    return true;
                }
                tx += w + INSET;
            }
        }
        switch (rowAt(x, y)) {
            case 0:
                editing = new ColorSetting("Dock colour", dockColor());
                if (!MenuTheme.dockFollows()) editing.setColor(MenuTheme.dockColor());
                Minecraft.getMinecraft().displayGuiScreen(new ColorEditor(parent, editing));
                break;
            case 1:
                MenuTheme.toggle();
                break;
            case 2:
                choice = Choice.BLUR;
                break;
            case 3:
                choice = Choice.CLOCK;
                break;
            default:
                return false;
        }
        return true;
    }

    void keyTyped(int key) {
        if (key == Keyboard.KEY_ESCAPE) {
            if (choice != null) choice = null;
            else close();
        } else if (choice == null && (key == Keyboard.KEY_LEFT || key == Keyboard.KEY_RIGHT)) {
            for (int i = 0; i < styles.length; i++) {
                if (styles[i] == MenuBackground.current()) {
                    int step = key == Keyboard.KEY_LEFT ? -1 : 1;
                    MenuBackground.selectPreview(styles[(i + step + styles.length) % styles.length]);
                    break;
                }
            }
        }
    }
}
