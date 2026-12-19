package xyz.daikirai.gui.onyx.menu;

import xyz.daikirai.client.UiLanguage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.SoundCategory;
import net.minecraft.client.gui.GuiControls;
import net.minecraft.client.gui.GuiCustomizeSkin;
import net.minecraft.client.gui.GuiLanguage;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.gui.GuiScreenResourcePacks;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.settings.GameSettings;
import net.minecraftforge.fml.client.GuiModList;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import xyz.daikirai.gui.onyx.material.Material;
import xyz.daikirai.gui.onyx.material.Theme;
import xyz.daikirai.gui.onyx.render.Anim;
import xyz.daikirai.gui.onyx.render.Ease;
import xyz.daikirai.gui.onyx.render.Spring;
import xyz.daikirai.gui.onyx.render.Typeface;
import xyz.daikirai.gui.onyx.render.UI;

import java.util.ArrayList;
import java.util.List;

/**
 * Tablet style rewrite of the vanilla options screen: categories on the left rail, the selected
 * category's settings on the right as a Material 3 Expressive card of switch / chip / slider rows.
 *
 * <p>Every row is bound to {@link GameSettings} through {@code GameSettings.Options}, so values,
 * ranges, snapping and localisation all come from the game itself - the screen only replaces the
 * chrome. Structural screens (key binds, resource packs, skin, language) are one chevron row each
 * and open the originals.</p>
 */
public final class AndroidSettingsScreen extends GuiScreen {

    private final M3Page page = new M3Page();
    private static final float ROW = 50, SLIDER_ROW = 62;
    private static final int[] CATEGORY_COLORS = {0, 2, 1, 3, 0};

    private static final int SWITCH = 0;
    private static final int CYCLE = 1;
    private static final int SLIDER = 2;
    private static final int LINK = 3;
    private static final int ACTION = 4;

    private static final String[] CATEGORY_LABELS = {"Video", "Sound", "Controls", "Chat", "Appearance"};
    private static final String[] CATEGORY_HINTS = {"Graphics, distance, FOV", "Music, blocks, mobs",
            "Sensitivity, key binds", "Visibility, opacity", "Packs, skin, language"};
    private static final String[] CATEGORY_ICONS = {"\ue30b", "\ue050", "\ue323", "\ue0ca", "\ue40a"};

    private static final String ICON_EXTENSION = "\ue87b";
    private static final String ICON_CHEVRON = "\ue5cc";

    private final GuiScreen parent;
    private final UI ui = new UI();
    private final MenuMotion motion;
    private final Spring opening = new Spring(0.0F);
    private final Spring scrollSpring = new Spring(0.0F);
    private final Spring[] selection = new Spring[CATEGORY_LABELS.length];
    private final Spring[] railHover = new Spring[CATEGORY_LABELS.length];

    private final Anim paneAnim = new Anim(0.0F);

    private float scale = 1.0F;
    private float mx;
    private float my;
    private float dt;
    private long lastFrame;

    private float cardX, cardY, cardWidth, cardHeight;
    private float modsY, styleY;
    private float contentHeight;

    private int category;
    private float scrollTarget;
    private Row dragging;
    private final List<Row> rows = new ArrayList<Row>();

    public AndroidSettingsScreen(GuiScreen parent) {
        this.parent = parent;
        motion = parent instanceof TabletMainMenu || parent instanceof AndroidMainMenu
                ? new MenuMotion(parent, MenuMotion.App.SETTINGS) : null;
        for (int i = 0; i < railHover.length; i++) {
            railHover[i] = new Spring(0.0F);
            selection[i] = new Spring(i == category ? 1 : 0);
        }
    }

    private GameSettings gs() {
        return mc.gameSettings;
    }

    // ------------------------------------------------------------------ //
    // Layout
    // ------------------------------------------------------------------ //

    @Override
    public void initGui() {
        page.layout(width, height);
        scale = page.scale;
        cardX = page.content;
        cardY = 58;
        cardWidth = page.span;
        cardHeight = page.height - cardY - 8;
        modsY = categoryY(CATEGORY_LABELS.length - 1) + M3Page.PITCH + 12;
        styleY = modsY + M3Page.PITCH;
        Keyboard.enableRepeatEvents(true);
        rebuild(false);
        lastFrame = 0;
        opening.set(motion != null ? 1 : 0);
        opening.target(1);
        paneAnim.set(1);
    }

    private float categoryY(int index) {
        return M3Page.TOP + index * M3Page.PITCH + (index >= 2 ? 10 : 0);
    }

    private void selectCategory(int index) {
        if (index == category && page.query().isEmpty()) return;
        page.clear();
        category = index;
        rebuild(true);
        paneAnim.set(0);
        paneAnim.to(1, 240, Ease.STANDARD);
    }

    // ------------------------------------------------------------------ //
    // Rows
    // ------------------------------------------------------------------ //

    private static final class Row {
        final Spring hover = new Spring(0);
        String section;
        float offset;
        final int kind;
        float height() { return kind == SLIDER ? SLIDER_ROW : ROW; }
        final GameSettings.Options option;
        final SoundCategory sound;
        final String label;
        final String hint;
        final Runnable action;

        Row(int kind, GameSettings.Options option, SoundCategory sound, String label, String hint, Runnable action) {
            this.kind = kind;
            this.option = option;
            this.sound = sound;
            this.label = label;
            this.hint = hint;
            this.action = action;
        }
    }

    private Row toggle(GameSettings.Options option) {
        return new Row(SWITCH, option, null, I18n.format(option.getEnumString()), null, null);
    }

    private Row cycle(GameSettings.Options option) {
        return new Row(CYCLE, option, null, I18n.format(option.getEnumString()), null, null);
    }

    private Row slider(GameSettings.Options option) {
        return new Row(SLIDER, option, null, I18n.format(option.getEnumString()), null, null);
    }

    private Row volume(SoundCategory category) {
        String name = I18n.format("soundCategory." + category.getCategoryName());
        return new Row(SLIDER, null, category, name, null, null);
    }

    private Row link(String label, String hint, Runnable action) {
        return new Row(LINK, null, null, label, hint, action);
    }

    private Row action(String label, Runnable action) {
        return new Row(ACTION, null, null, label, null, action);
    }

    // Layout, clicks and keyboard probes all use the same offsets, including section labels.
    private void rebuild(boolean reset) {
        dragging = null;
        rows.clear();
        String query = page.query();
        for (int i = 0; i < CATEGORY_LABELS.length; i++) {
            if (query.isEmpty() && i != category) continue;
            int start = rows.size();
            buildRows(i);
            for (int j = rows.size() - 1; j >= start; j--) {
                Row row = rows.get(j);
                String group = section(i, j - start);
                row.section = query.isEmpty() ? group : CATEGORY_LABELS[i];
                if (!query.isEmpty() && !matches(row.label, query) && !matches(row.hint, query)
                        && !matches(group, query) && !matches(row.section, query)) rows.remove(j);
            }
        }
        contentHeight = 0;
        for (int i = 0; i < rows.size(); i++) {
            if (starts(i)) contentHeight += i == 0 ? 30 : 39;
            Row row = rows.get(i);
            row.offset = contentHeight;
            contentHeight += row.height() + M3Page.GAP;
        }
        scrollTarget = reset ? 0 : Math.min(scrollTarget, maxScroll());
        scrollSpring.set(scrollTarget);
    }

    private static boolean matches(String label, String query) {
        return label != null && (label.toLowerCase(java.util.Locale.ROOT).contains(query)
                || UiLanguage.text(label).toLowerCase(java.util.Locale.ROOT).contains(query));
    }

    private boolean starts(int i) {
        return i == 0 || !rows.get(i).section.equals(rows.get(i - 1).section);
    }

    private static String section(int category, int i) {
        switch (category) {
            case 0: return i < 2 ? "View" : i < 4 ? "Performance" : i < 8 ? "Graphics" : "Camera and display";
            case 1: return i < 3 ? "Volume" : i < 7 ? "Game sounds" : "Environment";
            case 2: return i < 3 ? "Mouse and touch" : "Keyboard";
            case 3: return i < 2 ? "Visibility" : i < 6 ? "Chat layout" : "Messages";
            default: return i < 3 ? "Personalization" : "Language and rendering";
        }
    }

    private void buildRows(int category) {
        switch (category) {
            case 0:
                rows.add(slider(GameSettings.Options.FOV));
                rows.add(slider(GameSettings.Options.GAMMA));
                rows.add(slider(GameSettings.Options.RENDER_DISTANCE));
                rows.add(slider(GameSettings.Options.FRAMERATE_LIMIT));
                rows.add(cycle(GameSettings.Options.GRAPHICS));
                rows.add(cycle(GameSettings.Options.AMBIENT_OCCLUSION));
                rows.add(cycle(GameSettings.Options.RENDER_CLOUDS));
                rows.add(cycle(GameSettings.Options.PARTICLES));
                rows.add(toggle(GameSettings.Options.VIEW_BOBBING));
                rows.add(toggle(GameSettings.Options.ENTITY_SHADOWS));
                rows.add(action("Fullscreen", mc::toggleFullscreen));
                break;
            case 1:
                rows.add(volume(SoundCategory.MASTER));
                rows.add(volume(SoundCategory.MUSIC));
                rows.add(volume(SoundCategory.RECORDS));
                rows.add(volume(SoundCategory.BLOCKS));
                rows.add(volume(SoundCategory.MOBS));
                rows.add(volume(SoundCategory.ANIMALS));
                rows.add(volume(SoundCategory.PLAYERS));
                rows.add(volume(SoundCategory.WEATHER));
                rows.add(volume(SoundCategory.AMBIENT));
                break;
            case 2:
                rows.add(slider(GameSettings.Options.SENSITIVITY));
                rows.add(toggle(GameSettings.Options.INVERT_MOUSE));
                rows.add(toggle(GameSettings.Options.TOUCHSCREEN));
                rows.add(link("Key bindings", "Movement, inventory, chat", () -> mc.displayGuiScreen(new GuiControls(this, gs()))));
                break;
            case 3:
                rows.add(cycle(GameSettings.Options.CHAT_VISIBILITY));
                rows.add(slider(GameSettings.Options.CHAT_OPACITY));
                rows.add(slider(GameSettings.Options.CHAT_SCALE));
                rows.add(slider(GameSettings.Options.CHAT_WIDTH));
                rows.add(slider(GameSettings.Options.CHAT_HEIGHT_FOCUSED));
                rows.add(slider(GameSettings.Options.CHAT_HEIGHT_UNFOCUSED));
                rows.add(toggle(GameSettings.Options.CHAT_COLOR));
                rows.add(toggle(GameSettings.Options.CHAT_LINKS));
                rows.add(toggle(GameSettings.Options.CHAT_LINKS_PROMPT));
                rows.add(toggle(GameSettings.Options.REDUCED_DEBUG_INFO));
                break;
            default:
                rows.add(cycle(GameSettings.Options.GUI_SCALE));
                rows.add(link("Resource packs", "Textures and sounds", () -> mc.displayGuiScreen(new GuiScreenResourcePacks(this))));
                rows.add(link("Skin customization", "Cape, jacket, sleeves", () -> mc.displayGuiScreen(new GuiCustomizeSkin(this))));
                rows.add(link("Language", mc.getLanguageManager().getCurrentLanguage().getLanguageCode(),
                        () -> mc.displayGuiScreen(new GuiLanguage(this, gs(), mc.getLanguageManager()))));
                rows.add(toggle(GameSettings.Options.FORCE_UNICODE_FONT));
                rows.add(toggle(GameSettings.Options.USE_VBO));
                break;
        }
    }

    // ------------------------------------------------------------------ //
    // Values
    // ------------------------------------------------------------------ //

    private boolean enabled(Row row) {
        return row.option != null && gs().getOptionOrdinalValue(row.option);
    }

    private String value(Row row) {
        if (row.sound != null) {
            return Math.round(gs().getSoundLevel(row.sound) * 100.0F) + "%";
        }
        if (row.kind == CYCLE) {
            // getKeyBinding() returns "Label: value"; the row already prints the label.
            String text = gs().getKeyBinding(row.option);
            int separator = text.indexOf(": ");
            return UiLanguage.text(separator > 0 ? text.substring(separator + 2) : text);
        }
        float value = gs().getOptionFloatValue(row.option);
        if (row.option == GameSettings.Options.FRAMERATE_LIMIT) {
            if (value <= 0 && gs().enableVsync) return UiLanguage.text("VSync");
            return value >= 260.0F ? UiLanguage.text("Unlimited") : Math.round(value) + " fps";
        }
        if (row.option == GameSettings.Options.RENDER_DISTANCE) {
            return UiLanguage.format("%d chunks", Math.round(value));
        }
        if (row.option == GameSettings.Options.FOV) {
            return Math.round(value) + "\u00b0";
        }
        if (row.option.getValueMax() <= 1.001F) {
            return Math.round(value * 100.0F) + "%";
        }
        return String.valueOf(Math.round(value));
    }

    private float fraction(Row row) {
        if (row.sound != null) {
            return Material.clamp(gs().getSoundLevel(row.sound), 0.0F, 1.0F);
        }
        return Material.clamp(row.option.normalizeValue(gs().getOptionFloatValue(row.option)), 0.0F, 1.0F);
    }

    private void clickRow(Row row) {
        if (row.kind == LINK || row.kind == ACTION) {
            row.action.run();
            return;
        }
        if (row.kind == SWITCH) {
            gs().setOptionValue(row.option, 1);
            return;
        }
        if (row.kind == CYCLE) {
            gs().setOptionValue(row.option, 1);
            if (row.option == GameSettings.Options.GUI_SCALE) {
                ScaledResolution resolution = new ScaledResolution(mc);
                setWorldAndResolution(mc, resolution.getScaledWidth(), resolution.getScaledHeight());
            }
        }
    }

    private void setFraction(Row row, float normalized) {
        float value = Material.clamp(normalized, 0.0F, 1.0F);
        if (row.sound != null) {
            gs().setSoundLevel(row.sound, value);
            return;
        }
        gs().setOptionFloatValue(row.option, row.option.denormalizeValue(value));
    }

    // ------------------------------------------------------------------ //
    // Rendering
    // ------------------------------------------------------------------ //

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        long now = System.nanoTime();
        dt = lastFrame == 0L ? 16.0F : Math.min(100.0F, (now - lastFrame) / 1.0E6F);
        lastFrame = now;
        opening.update(dt);
        paneAnim.update(dt);
        scrollSpring.target(scrollTarget);
        scrollSpring.update(dt);
        mx = mouseX / scale;
        my = canvasY(mouseY);
        if (moving()) mx = my = -1;
        else updateDrag();

        float enter = Material.clamp(opening.value(), 0.0F, 1.0F);
        boolean wallpaper = mc.theWorld == null && (MenuStyle.current() == MenuStyle.TABLET
                || MenuStyle.current() == MenuStyle.ANDROID);
        if (motion != null) motion.begin(ui, this, mouseX, mouseY, dt);
        else {
            ui.begin();
            if (wallpaper) M3Page.wallpaper(ui, mouseX, mouseY, width, height);
        }
        ui.push();
        ui.scale(scale, 0, 0);
        page.background(ui, wallpaper, motion == null ? 0 : motion.cornerRadius());
        ui.translate(0, openingOffset());
        ui.alphaPush(Material.clamp(enter * 1.4F, 0, 1));
        drawRail();
        drawPane();
        ui.alphaPop();
        ui.pop();
        if (motion != null) motion.end(ui, this);
        else ui.end();
    }

    private boolean moving() {
        return motion != null && motion.moving();
    }

    private void drawRail() {
        page.search(ui, "Search settings");
        boolean searching = !page.query().isEmpty();
        for (int i = 0; i < CATEGORY_LABELS.length; i++) {
            float y = categoryY(i);
            railHover[i].target(page.navHit(y, mx, my) ? 1 : 0).update(dt);
            selection[i].target(!searching && i == category ? 1 : 0).update(dt);
            page.nav(ui, y, i == 0 || i == 2, i == 1 || i == 4, selection[i].value(),
                    railHover[i].value(), CATEGORY_ICONS[i], CATEGORY_COLORS[i], CATEGORY_LABELS[i], CATEGORY_HINTS[i], true);
        }
        page.nav(ui, modsY, true, false, 0, page.navHit(modsY, mx, my) ? 1 : 0,
                ICON_EXTENSION, 1, "Mods", "Installed Forge mods", true);
        page.nav(ui, styleY, false, true, 0, page.navHit(styleY, mx, my) ? 1 : 0,
                "\ue40a", 5, "Settings style", "Switch to Minecraft", true);
    }

    private void drawPane() {
        page.heading(ui, page.query().isEmpty() ? CATEGORY_LABELS[category] : "Search results", "Done", page.done(mx, my));
        float fade = paneAnim.value();
        ui.scissorPush(cardX, cardY, cardWidth, cardHeight);
        ui.push();
        ui.translate((1 - fade) * 12, 0);
        ui.alphaPush(fade);
        if (rows.isEmpty()) {
            ui.text(Typeface.BODY, UiLanguage.text("No matches"), cardX + 10, cardY + 20,
                    AndroidWallpaper.softInk(), UI.ALIGN_LEFT);
        }
        for (int i = 0; i < rows.size(); i++) {
            Row row = rows.get(i);
            float y = rowY(row);
            if (y + row.height() <= cardY) continue;
            if (y > cardY + cardHeight + 32) break;
            if (starts(i)) {
                ui.text(Typeface.LABEL, UiLanguage.text(row.section), cardX + 9, y - 16,
                        AndroidWallpaper.primary(), UI.ALIGN_LEFT);
            }
            drawRow(row, i, y, row.height());
        }
        ui.alphaPop();
        ui.pop();
        ui.scissorPop();
        drawScrollbar();
    }

    private float rowY(Row row) { return cardY + row.offset - scrollSpring.value(); }

    private void drawRow(Row row, int index, float y, float height) {
        Spring hover = row.hover;
        hover.target(rowHit(row, mx, my) ? 1 : 0).update(dt);
        M3Page.cell(ui, cardX, y, cardWidth, height, starts(index), index == rows.size() - 1 || starts(index + 1),
                0, hover.value());
        float left = sliderX(), right = cardX + cardWidth - 16;
        float cy = y + height / 2;
        String label = UiLanguage.text(row.label);
        if (row.kind == SLIDER) {
            String detail = value(row);
            ui.text(Typeface.BODY_MEDIUM, ui.truncate(Typeface.BODY_MEDIUM, label, sliderWidth() - ui.width(Typeface.LABEL, detail) - 12),
                    left, y + 18, AndroidWallpaper.ink(), UI.ALIGN_LEFT);
            ui.text(Typeface.LABEL, detail, right, y + 18, AndroidWallpaper.softInk(), UI.ALIGN_RIGHT);
            drawSlider(left, y + 42, sliderWidth(), fraction(row), hover.value() > 0.5F || row == dragging);
            return;
        }
        float space = cardWidth - (row.kind == CYCLE ? chipWidth(row) + 52 : 105);
        ui.text(Typeface.BODY_MEDIUM, ui.truncate(Typeface.BODY_MEDIUM, label, space), left,
                cy - (row.kind == LINK ? 7 : 0), AndroidWallpaper.ink(), UI.ALIGN_LEFT);
        if (row.kind == LINK) {
            ui.text(Typeface.CAPTION, ui.truncate(Typeface.CAPTION, UiLanguage.text(row.hint), space),
                    left, cy + 9, AndroidWallpaper.softInk(), UI.ALIGN_LEFT);
            ui.icon(ICON_CHEVRON, right - 8, cy, 18, AndroidWallpaper.softInk());
        } else if (row.kind == SWITCH) {
            drawSwitch(right - 44, cy - 13, enabled(row));
        } else if (row.kind == CYCLE) {
            float w = chipWidth(row);
            ui.rounded(right - w, cy - 14, w, 28, 14, AndroidWallpaper.primaryContainer());
            ui.text(Typeface.LABEL, ui.truncate(Typeface.LABEL, value(row), w - 20), right - w / 2, cy,
                    AndroidWallpaper.onPrimaryContainer(), UI.ALIGN_CENTER);
        } else {
            drawSwitch(right - 44, cy - 13, gs().fullScreen);
        }
    }

    private float chipWidth(Row row) {
        return Math.min(cardWidth * 0.45F, Math.max(58, Typeface.LABEL.width(value(row)) + 28));
    }

    private void drawSwitch(float x, float y, boolean on) {
        float w = 44.0F;
        float h = 26.0F;
        float radius = h / 2.0F;
        ui.rounded(x, y, w, h, radius, on ? AndroidWallpaper.primary() : trackColor());
        if (!on) {
            ui.outline(x, y, w, h, radius, 1.5F, AndroidWallpaper.outlineVariant());
        }
        float knob = on ? 18.0F : 16.0F;
        float cx = on ? x + w - radius : x + radius;
        ui.circle(cx, y + radius, knob / 2.0F, on ? AndroidWallpaper.onPrimary() : AndroidWallpaper.outline());
    }

    /** Inactive slider / switch track: just dark enough to read on the white card. */
    private static int trackColor() {
        return Material.mix(AndroidWallpaper.surfaceHigh(), AndroidWallpaper.outlineVariant(), 0.55F);
    }

    private void drawSlider(float x, float y, float width, float fraction, boolean active) {
        float center = x + width * fraction;
        float r = active ? 7 : 6;
        if (center - x > 6) {
            ui.roundedCorners(x, y - r, center - x - 5, r * 2, r, 2, 2, r, AndroidWallpaper.primary());
        }
        if (x + width - center > 6) {
            ui.roundedCorners(center + 5, y - r, x + width - center - 5, r * 2, 2, r, r, 2,
                    AndroidWallpaper.primaryContainer());
            if (x + width - center > 15) ui.circle(x + width - 6, y, 2, AndroidWallpaper.primary());
        }
        ui.rounded(center - 2, y - 12, 4, 24, 2, AndroidWallpaper.primary());
    }

    private void drawScrollbar() {
        if (contentHeight <= cardHeight) return;
        float thumb = Math.max(24, cardHeight * cardHeight / contentHeight);
        float t = Material.clamp(scrollSpring.value() / maxScroll(), 0, 1);
        ui.rounded(cardX + cardWidth + 4, cardY + (cardHeight - thumb) * t, 3, thumb, 1.5F,
                Material.withAlpha(AndroidWallpaper.ink(), 0.32F));
    }

    private boolean rowHit(Row row, float x, float y) {
        return x >= cardX && x < cardX + cardWidth && y >= cardY && y < cardY + cardHeight
                && y >= rowY(row) && y < rowY(row) + row.height();
    }

    private float sliderX() { return cardX + 16; }
    private float sliderWidth() { return cardWidth - 32; }

    private float openingOffset() {
        return (1.0F - Material.clamp(opening.value(), 0.0F, 1.0F)) * 26.0F;
    }

    private float canvasY(int mouseY) {
        return mouseY / scale - openingOffset();
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int button) {
        if (button != 0 || moving()) {
            return;
        }
        float x = mouseX / scale;
        float y = canvasY(mouseY);
        String old = page.query();
        if (page.click(x, y)) {
            if (!old.equals(page.query())) rebuild(true);
            return;
        }
        if (page.done(x, y)) {
            close();
            return;
        }
        if (page.navHit(styleY, x, y)) {
            SettingsStyle.toggle();
            return;
        }
        if (page.navHit(modsY, x, y)) {
            mc.displayGuiScreen(new GuiModList(this));
            return;
        }
        for (int i = 0; i < CATEGORY_LABELS.length; i++) {
            if (page.navHit(categoryY(i), x, y)) {
                mc.getSoundHandler().playSound(net.minecraft.client.audio.PositionedSoundRecord.create(
                        new net.minecraft.util.ResourceLocation("gui.button.press"), 1));
                selectCategory(i);
                return;
            }
        }
        x -= (1 - paneAnim.value()) * 12;
        for (Row row : rows) {
            if (!rowHit(row, x, y)) continue;
            if (row.kind == SLIDER) {
                dragging = row;
                setFraction(row, (x - sliderX()) / sliderWidth());
            } else clickRow(row);
            return;
        }
    }

    private void updateDrag() {
        if (dragging == null) {
            return;
        }
        if (!Mouse.isButtonDown(0)) {
            dragging = null;
            return;
        }
        setFraction(dragging, (mx - sliderX()) / sliderWidth());
    }

    @Override
    public void handleMouseInput() throws java.io.IOException {
        // The wheel value has to be read before the click loop consumes the event buffer.
        int wheel = Mouse.getEventDWheel();
        super.handleMouseInput();
        if (wheel != 0 && !moving()) {
            scrollTarget = Math.max(0.0F, Math.min(maxScroll(), scrollTarget - wheel * 0.55F));
        }
    }

    private float maxScroll() { return Math.max(0, contentHeight - cardHeight); }

    @Override
    protected void keyTyped(char typedChar, int keyCode) {
        if (moving()) {
            if (keyCode == Keyboard.KEY_ESCAPE) close();
            return;
        }
        String old = page.query();
        if (page.key(typedChar, keyCode)) {
            if (!old.equals(page.query())) rebuild(true);
            return;
        }
        if (keyCode == Keyboard.KEY_ESCAPE) {
            close();
            return;
        }
        int step = 0;
        if (keyCode == Keyboard.KEY_DOWN) {
            step = 1;
        } else if (keyCode == Keyboard.KEY_UP) {
            step = -1;
        }
        if (step != 0) {
            scrollTarget = Math.max(0.0F, Math.min(maxScroll(), scrollTarget + step * 32.0F));
            return;
        }
        int digit = keyCode - Keyboard.KEY_1;
        if (digit >= 0 && digit < CATEGORY_LABELS.length) {
            selectCategory(digit);
        }
    }

    private void close() {
        dragging = null;
        if (motion != null) motion.close(this::returnToParent);
        else returnToParent();
    }

    private void returnToParent() {
        // Never drop to "no screen" (that leaves a world-less pause menu one keystroke away) and
        // never return to a parent that needs the world once it is gone. In a world the safe
        // fallback is the pause menu: the title screen would strand the client mid-game.
        GuiScreen target = parent;
        if (target == null || (AndroidScreens.needsWorld(target) && mc.theWorld == null)) {
            target = mc.theWorld != null
                    ? new net.minecraft.client.gui.GuiIngameMenu()
                    : new net.minecraft.client.gui.GuiMainMenu();
        }
        mc.displayGuiScreen(target);
    }

    @Override
    public void onGuiClosed() {
        gs().saveOptions();
        if (mc.thePlayer != null) {
            gs().sendSettingsToServer();
        }
        Keyboard.enableRepeatEvents(false);
    }

    @Override
    public void updateScreen() {
    }

    @Override
    public boolean doesGuiPauseGame() {
        return mc.theWorld == null || super.doesGuiPauseGame();
    }

    // ------------------------------------------------------------------ //
    // Automation hooks (design-space coordinates; used for automated UI checks)
    // ------------------------------------------------------------------ //

    public String[] categoryLabels() {
        return CATEGORY_LABELS.clone();
    }

    public int rowCount() {
        return rows.size();
    }

    public float[] categoryCenter(int index) {
        return new float[]{M3Page.SIDE + 40, categoryY(index) + 26};
    }

    public float[] rowCenter(int index) {
        Row row = rows.get(index);
        return new float[]{cardX + 40, rowY(row) + row.height() / 2};
    }

    public float[] sliderPoint(int index, float fraction) {
        return new float[]{sliderX() + sliderWidth() * fraction, rowY(rows.get(index)) + 42};
    }

    public float scroll() {
        return scrollTarget;
    }
}
