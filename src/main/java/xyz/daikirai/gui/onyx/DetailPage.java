package xyz.daikirai.gui.onyx;

import org.lwjgl.input.Keyboard;
import xyz.daikirai.client.Sounds;
import xyz.daikirai.client.UiLanguage;
import xyz.daikirai.gui.onyx.material.Material;
import xyz.daikirai.gui.onyx.material.Scheme;
import xyz.daikirai.gui.onyx.render.Anim;
import xyz.daikirai.gui.onyx.render.Ease;
import xyz.daikirai.gui.onyx.render.Typeface;
import xyz.daikirai.gui.onyx.render.UI;
import xyz.daikirai.module.ClickGuiModule;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.ColorSetting;
import xyz.daikirai.module.setting.DescriptionSetting;
import xyz.daikirai.module.setting.Setting;
import xyz.daikirai.module.setting.SliderSetting;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/** Scrollable inspector for NeoRaven's live module settings. */
public final class DetailPage {
    private static final float COLUMN_WIDTH = 492.0F;
    private static final float INSET = 14.0F;
    private static final float RAIL_INSET = 4.0F;
    private static final Typeface.Style LABEL = Typeface.custom(9, 11, 15, false);
    private static final Typeface.Style HELP = Typeface.custom(9, 10, 13, false);
    private static final Typeface.Style VALUE = Typeface.LABEL_TIGHT;

    private final List<Row> rows = new ArrayList<>();
    private final List<Setting> builtFrom = new ArrayList<>();
    private UiLanguage.Language builtLanguage;
    private final List<Setting> visible = new ArrayList<>();
    private final Anim scroll = new Anim(0.0F);

    private Module module;
    private float x, y, w, h;
    private float contentHeight;
    private float scrollTarget;
    private boolean binding;
    private Row activeRow;
    private ModeRow popup;
    private boolean popupOpen;
    private final Anim popupTop = new Anim(0);
    private final Anim popupBottom = new Anim(0);
    private float popupScroll;
    private float popupExitY;

    public Module module() { return module; }

    public void bounds(float x, float y, float w, float h) {
        this.x = x;
        this.y = y;
        this.w = w;
        this.h = h;
    }

    public void open(Module module) {
        cancelInput();
        this.module = module;
        builtFrom.clear();
        rows.clear();
        scrollTarget = 0;
        scroll.set(0);
        if (module != null) rebuild(visibleSettings());
    }

    public void cancelInput() {
        release();
        binding = false;
        popupOpen = false;
        popup = null;
    }

    private void showPopup(ModeRow row) {
        if (popup != row) {
            popup = row;
            popupTop.set(0);
            popupBottom.set(0);
            popupScroll = Material.clamp((int) row.slider.getInput() * 32 - row.menuHeight() / 2,
                    0, row.menuMaxScroll());
        }
        popupOpen = true;
        popupTop.to(0, 180, Ease.STANDARD);
        popupBottom.to(1, 220, Ease.EMPHASIZED_DECELERATE);
    }

    private void hidePopup() {
        if (!popupOpen) return;
        popupExitY = popup.menuY();
        popupOpen = false;
        // Freeze the opening edge so dismissing mid-entrance cannot uncover more options.
        popupBottom.set(popupBottom.value());
        popupTop.to(popupBottom.value(), 180, Ease.STANDARD);
    }

    private List<Setting> visibleSettings() {
        visible.clear();
        for (Setting setting : module.getSettings()) {
            if (setting.isVisibleInOnyx()) visible.add(setting);
        }
        return visible;
    }

    private void rebuild(List<Setting> settings) {
        release();
        hidePopup();
        builtFrom.clear();
        builtFrom.addAll(settings);
        builtLanguage = UiLanguage.current();
        rows.clear();
        String help = xyz.daikirai.client.UiLanguage.moduleHelp(module);
        if (!help.isEmpty()) rows.add(new DescriptionRow(new DescriptionSetting(help)));
        if (module.canBeBound()) rows.add(new BindRow());

        String group = null;
        for (int i = 0; i < settings.size(); i++) {
            Setting setting = settings.get(i);
            String nextGroup = setting.onyxGroup();
            if (!isToggle(setting) && nextGroup != null && !nextGroup.equals(group) && nextGroup.equals(setting.getName())
                    && (i + 1 == settings.size() || !nextGroup.equals(settings.get(i + 1).onyxGroup()))) {
                nextGroup = null;
            }
            if (nextGroup != null && !nextGroup.equals(group)) {
                if (isToggle(setting) && nextGroup.equals(setting.getName())) {
                    rows.add(new ToggleRow((ButtonSetting) setting, true));
                    group = nextGroup;
                    continue;
                }
                rows.add(new SectionRow(nextGroup));
            }
            group = nextGroup;
            Row row;
            if (isChip(setting)) {
                List<ButtonSetting> buttons = new ArrayList<>();
                buttons.add((ButtonSetting) setting);
                while (i + 1 < settings.size() && isChip(settings.get(i + 1))
                        && Objects.equals(group, settings.get(i + 1).onyxGroup())) {
                    buttons.add((ButtonSetting) settings.get(++i));
                }
                row = new ChipRow(buttons);
            } else if (setting instanceof SliderSetting) {
                SliderSetting slider = (SliderSetting) setting;
                row = slider.isMode() ? new ModeRow(slider) : new SliderRow(slider);
            } else if (isToggle(setting)) {
                row = new ToggleRow((ButtonSetting) setting, false);
            } else if (setting instanceof ButtonSetting) {
                row = new ActionRow((ButtonSetting) setting);
            } else if (setting instanceof DescriptionSetting) {
                row = new DescriptionRow((DescriptionSetting) setting);
            } else {
                continue;
            }
            row.nested = group != null;
            rows.add(row);
        }
    }

    private static boolean isToggle(Setting setting) {
        return setting instanceof ButtonSetting && !((ButtonSetting) setting).isMethodButton();
    }

    private static boolean isChip(Setting setting) {
        return setting.onyxControl() == Setting.OnyxControl.CHIP && isToggle(setting);
    }

    public void update(float delta, float mouseX, float mouseY, boolean interactive) {
        if (module == null) return;
        if (interactive) {
            List<Setting> settings = visibleSettings();
            if (!builtFrom.equals(settings) || builtLanguage != UiLanguage.current()) rebuild(settings);
        }
        float columnWidth = Math.min(COLUMN_WIDTH, w - 12);
        float columnX = x + (w - columnWidth) / 2;
        float top = y - scroll.value();
        float rowY = top;
        for (Row row : rows) {
            float inset = row.nested ? INSET : 0;
            row.layout(columnX + inset, rowY, columnWidth - inset);
            rowY += row.height;
        }
        contentHeight = rowY - top;
        scrollTarget = Material.clamp(scrollTarget, 0, maxScroll());
        float previousScroll = scroll.value();
        if (previousScroll > maxScroll()) scroll.set(maxScroll());
        scroll.to(scrollTarget, 220, Ease.DECELERATE);
        scroll.update(delta);

        boolean pointer = interactive && inside(x, y, w, h, mouseX, mouseY);
        for (Row row : rows) {
            row.y += previousScroll - scroll.value();
            row.update(delta, pointer && !popupOpen && row.contains(mouseX, mouseY));
        }
        if (popupOpen && (popup.y + popup.height <= y || popup.y >= y + h)) hidePopup();
        popupTop.update(delta);
        popupBottom.update(delta);
        if (!popupOpen && popupTop.isDone()) popup = null;
    }

    public void draw(UI ui, Scheme scheme, float mouseX, float mouseY) {
        if (module == null) return;
        ui.scissorPush(x, y, w, h);
        try {
            for (int i = 0; i < rows.size(); i++) {
                Row row = rows.get(i);
                if (row.y + row.height <= y || row.y >= y + h) continue;
                if (row.nested) {
                    ui.rect(row.x - INSET + RAIL_INSET, row.y, 1, row.height,
                            Material.withAlpha(scheme.primary, 0.28F));
                }
                row.draw(ui, scheme, mouseX, mouseY);
                if (!row.section && i + 1 < rows.size()) {
                    ui.rect(row.x, row.y + row.height - 0.5F, row.w, 0.5F,
                            Material.withAlpha(scheme.outlineVariant, 0.8F));
                }
            }
            if (builtFrom.isEmpty()) {
                ui.text(Typeface.BODY, xyz.daikirai.client.UiLanguage.text("This module has no settings"),
                        x + w / 2, y + h / 2, scheme.onSurfaceVariant, UI.ALIGN_CENTER);
            }

            if (maxScroll() > 0.5F) {
                float barHeight = Math.max(20, h * h / contentHeight);
                float barY = y + (h - barHeight) * scroll.value() / maxScroll();
                ui.rounded(x + w - 4, barY, 2, barHeight, 1,
                        Material.withAlpha(scheme.onSurfaceVariant, 0.28F));
            }
            if (popup != null) popup.drawMenu(ui, scheme, mouseX, mouseY);
        } finally {
            ui.scissorPop();
        }
    }

    public boolean click(float mouseX, float mouseY, int button) {
        if (module == null) return false;
        if (binding && button >= 0 && button < 16) {
            module.setBind(button - 100);
            binding = false;
            return true;
        }
        if (popupOpen) {
            if (button == 0 && popup.insideMenu(mouseX, mouseY) && !popup.insideReveal(mouseX, mouseY)) {
                return true;
            }
            int index = popup.menuIndexAt(mouseX, mouseY);
            hidePopup();
            if (button == 0 && index >= 0) popup.select(index);
            return true;
        }
        if (popup != null && popup.insideReveal(mouseX, mouseY)) {
            // Long menus can overlap their trigger; still let it reverse the closing animation.
            if (button == 0 && rows.contains(popup) && popup.overTrigger(mouseX, mouseY)) showPopup(popup);
            return true;
        }
        if (button != 0 || !inside(x, y, w, h, mouseX, mouseY)) return false;
        for (Row row : rows) {
            if (row.contains(mouseX, mouseY) && row.click(mouseX, mouseY)) {
                activeRow = row;
                return true;
            }
        }
        return false;
    }

    public void drag(float mouseX, float mouseY, int button) {
        if (activeRow != null && button == 0) activeRow.drag(mouseX);
    }

    public void release() {
        if (activeRow != null) {
            activeRow.release();
            activeRow = null;
        }
    }

    public boolean wheel(float mouseX, float mouseY, double amount) {
        if (!inside(x, y, w, h, mouseX, mouseY)) return false;
        if (popupOpen && popup.insideReveal(mouseX, mouseY)) {
            popupScroll = Material.clamp(popupScroll - (float) amount * 32, 0, popup.menuMaxScroll());
            return true;
        }
        if (maxScroll() <= 0) return false;
        hidePopup();
        scrollTarget = Material.clamp(scrollTarget - (float) amount * 32, 0, maxScroll());
        return true;
    }

    public boolean key(char typed, int key) {
        if (binding && module != null) {
            if (key > 0 && key < 256) {
                module.setBind(key == Keyboard.KEY_ESCAPE ? 0 : key);
                binding = false;
            }
            return true;
        }
        if (popupOpen && key == Keyboard.KEY_ESCAPE) {
            hidePopup();
            return true;
        }
        return false;
    }

    private float maxScroll() { return Math.max(0, contentHeight - h); }

    private static boolean inside(float x, float y, float w, float h, float mx, float my) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private abstract static class Row {
        float x, y, w, height;
        boolean nested;
        boolean section;

        void layout(float x, float y, float w) {
            this.x = x;
            this.y = y;
            this.w = w;
        }

        final boolean contains(float mx, float my) { return inside(x, y, w, height, mx, my); }

        void update(float delta, boolean hovered) {}
        abstract void draw(UI ui, Scheme scheme, float mx, float my);
        boolean click(float mx, float my) { return false; }
        void drag(float mx) {}
        void release() {}
    }

    /** Shared label/description layout for a control or a standalone note. */
    private static final class HelpText {
        private String text;
        private float width = -1;
        private List<String> lines = Collections.emptyList();

        float measure(String description, float maxWidth) {
            String visible = Text.strip(xyz.daikirai.client.UiLanguage.text(description));
            if (!visible.equals(text) || width != maxWidth) {
                text = visible;
                width = maxWidth;
                lines = wrap(visible, maxWidth);
            }
            return lines.size() * HELP.lineHeight;
        }

        void draw(UI ui, Scheme scheme, float x, float y) {
            for (String line : lines) {
                ui.text(HELP, ui.truncate(HELP, line, width), x, y, scheme.onSurfaceVariant, UI.ALIGN_LEFT);
                y += HELP.lineHeight;
            }
        }

        private static List<String> wrap(String text, float width) {
            if (text.isEmpty()) return Collections.emptyList();
            List<String> lines = new ArrayList<>();
            for (String paragraph : text.split("\\R")) {
                String current = "";
                java.text.BreakIterator breaks = java.text.BreakIterator.getLineInstance(Locale.CHINA);
                breaks.setText(paragraph);
                int start = breaks.first();
                for (int end = breaks.next(); end != java.text.BreakIterator.DONE;
                     start = end, end = breaks.next()) {
                    String word = paragraph.substring(start, end);
                    String next = current + word;
                    if (!current.isEmpty() && HELP.width(next.trim()) > width) {
                        lines.add(current.trim());
                        current = word;
                    } else {
                        current = next;
                    }
                }
                if (!current.isEmpty()) lines.add(current);
            }
            return lines;
        }
    }

    private abstract static class SettingRow extends Row {
        final Setting setting;
        final HelpText help = new HelpText();
        float helpHeight;

        SettingRow(Setting setting) { this.setting = setting; }

        void measureHelp(float reserve) {
            helpHeight = help.measure(setting.onyxDescription(), w - reserve);
        }

        void label(UI ui, Scheme scheme, float centerY, float inset, float reserve) {
            Typeface.Style style = section ? Typeface.BODY_MEDIUM : LABEL;
            ui.text(style, ui.truncate(style, xyz.daikirai.client.UiLanguage.text(setting.onyxLabel()), w - inset - reserve), x + inset, centerY,
                    scheme.onSurface, UI.ALIGN_LEFT);
            help.draw(ui, scheme, x + inset, centerY + 13);
        }
    }

    private final class BindRow extends Row {
        private static final float KEY_WIDTH = 82;
        private static final float SEGMENT_WIDTH = 54;
        private final String[] modes = {"Toggle", "Hold"};

        @Override
        void layout(float x, float y, float w) {
            super.layout(x, y, w);
            height = 36;
        }

        private float keyX() { return x + w - KEY_WIDTH; }
        private float modeX() { return keyX() - 8 - SEGMENT_WIDTH * modes.length; }
        private boolean hasModes() { return module.supportsHoldBind(); }

        @Override
        void draw(UI ui, Scheme scheme, float mx, float my) {
            ui.text(LABEL, xyz.daikirai.client.UiLanguage.text("Bind"), x, y + 18, scheme.onSurface, UI.ALIGN_LEFT);
            if (hasModes()) {
                segments(ui, scheme, modeX(), y + 7, SEGMENT_WIDTH * modes.length,
                        modes, module.isHoldBind() ? 1 : 0, mx, my);
            }
            boolean hover = inside(keyX(), y + 7, KEY_WIDTH, 22, mx, my);
            int outline = binding || hover ? scheme.primary : scheme.outline;
            if (hover || binding) {
                ui.rounded(keyX(), y + 7, KEY_WIDTH, 22, 8, scheme.surfaceContainerHigh);
            }
            ui.outline(keyX(), y + 7, KEY_WIDTH, 22, 8, 1, outline);
            ui.text(VALUE, binding ? xyz.daikirai.client.UiLanguage.text("Press a key...") : module.getKeycode() == 0 ? xyz.daikirai.client.UiLanguage.text("Unbound") : keyName(module.getKeycode()),
                    keyX() + KEY_WIDTH / 2, y + 18, binding ? scheme.primary : scheme.onSurface, UI.ALIGN_CENTER);
        }

        @Override
        boolean click(float mx, float my) {
            if (inside(keyX(), y + 7, KEY_WIDTH, 22, mx, my)) {
                binding = true;
                return true;
            }
            if (hasModes() && inside(modeX(), y + 7, 2 * SEGMENT_WIDTH, 22, mx, my)) {
                module.setHoldBind(mx >= modeX() + SEGMENT_WIDTH);
                return true;
            }
            return false;
        }

        private String keyName(int key) {
            if (key == 0 || key == -1) return "None";
            if (key < 0) return "Mouse " + (key + 101);
            String name = Keyboard.getKeyName(key);
            return name == null ? xyz.daikirai.client.UiLanguage.text("None") : name;
        }
    }

    private static final class SliderRow extends SettingRow {
        private final SliderSetting slider;
        private final Anim visual = new Anim(0);
        private boolean dragging;

        SliderRow(SliderSetting setting) {
            super(setting);
            this.slider = setting;
            visual.set(fraction());
        }

        @Override
        void layout(float x, float y, float w) {
            super.layout(x, y, w);
            measureHelp(4);
            height = 47 + helpHeight;
        }

        private float fraction() {
            double range = slider.getMax() - slider.getMin();
            return range <= 0 ? 0 : (float) ((slider.getVisualInput() - slider.getMin()) / range);
        }

        private float trackY() { return y + 33 + helpHeight; }

        @Override
        void update(float delta, boolean hovered) {
            if (dragging) visual.set(fraction());
            else visual.to(fraction(), 120, Ease.DECELERATE);
            visual.update(delta);
        }

        @Override
        void draw(UI ui, Scheme scheme, float mx, float my) {
            String value = xyz.daikirai.client.UiLanguage.text(slider.getDisplay(false));
            label(ui, scheme, y + 13, 0, VALUE.width(value) + 14);
            ui.text(VALUE, value, x + w, y + 13, scheme.onSurfaceVariant, UI.ALIGN_RIGHT);
            float thumbX = x + 3 + (w - 6) * Material.clamp(visual.value(), 0, 1);
            float trackY = trackY();
            float leftWidth = thumbX - x - 6;
            float rightX = thumbX + 6;
            if (leftWidth > 0) ui.rounded(x, trackY - 1.5F, leftWidth, 3, 1.5F, scheme.primary);
            if (rightX < x + w) ui.rounded(rightX, trackY - 1.5F, x + w - rightX, 3, 1.5F,
                    scheme.surfaceContainerHighest);
            float handleWidth = dragging || Math.abs(my - trackY) <= 9 && contains(mx, my) ? 5 : 3;
            ui.rounded(thumbX - handleWidth / 2, trackY - 8, handleWidth, 16, 1.5F, scheme.primary);
        }

        @Override
        boolean click(float mx, float my) {
            if (Math.abs(my - trackY()) > 10) return false;
            dragging = true;
            drag(mx);
            return true;
        }

        @Override
        void drag(float mx) {
            if (!dragging) return;
            float fraction = Material.clamp((mx - x - 3) / (w - 6), 0, 1);
            slider.setValue(slider.getMin() + fraction * (slider.getMax() - slider.getMin()));
        }

        @Override
        void release() { dragging = false; }
    }

    private final class ModeRow extends SettingRow {
        private final SliderSetting slider;

        ModeRow(SliderSetting slider) {
            super(slider);
            this.slider = slider;
        }

        private boolean segmented() {
            return slider.onyxControl() == Setting.OnyxControl.SEGMENTED && slider.options.length > 0;
        }

        private float optionsY() { return y + 24 + helpHeight; }

        @Override
        void layout(float x, float y, float w) {
            super.layout(x, y, w);
            measureHelp(segmented() ? 4 : 150);
            height = (segmented() ? 54 : 38) + helpHeight;
        }

        @Override
        void draw(UI ui, Scheme scheme, float mx, float my) {
            int selected = (int) slider.getInput();
            label(ui, scheme, y + 14, 0, segmented() ? 0 : 150);
            if (segmented()) {
                segments(ui, scheme, x, optionsY(), w, slider.options, selected, mx, my);
            } else {
                float buttonX = x + w - 144;
                int border = popupOpen && popup == this ? scheme.primary : scheme.outlineVariant;
                ui.rounded(buttonX, y + 4, 144, 22, 7, scheme.surfaceContainerHigh);
                ui.outline(buttonX, y + 4, 144, 22, 7, 1, border);
                String display = selected >= 0 && selected < slider.options.length ? xyz.daikirai.client.UiLanguage.text(slider.options[selected]) : "";
                ui.text(VALUE, ui.truncate(VALUE, display, 113), buttonX + 9, y + 15,
                        scheme.onSurface, UI.ALIGN_LEFT);
                ui.icon(Icons.EXPAND_MORE, x + w - 12, y + 15, 14, scheme.onSurfaceVariant);
            }
        }

        @Override
        boolean click(float mx, float my) {
            if (slider.options.length == 0) return false;
            if (segmented()) {
                if (!inside(x, optionsY(), w, 22, mx, my)) return false;
                select((int) ((mx - x) * slider.options.length / w));
            } else {
                showPopup(this);
            }
            return true;
        }

        private void select(int index) {
            if (index < 0 || index >= slider.options.length) return;
            boolean changed = (int) Math.round(slider.getInput()) != index;
            slider.setValue(index);
            if (changed && slider == ClickGuiModule.soundStyle) Sounds.preview();
        }

        private boolean overTrigger(float mx, float my) {
            return inside(x + w - 144, y + 4, 144, 22, mx, my);
        }

        private float menuWidth() { return 198; }
        private float menuX() { return x + w - menuWidth(); }

        private float menuHeight() {
            return Math.min(Widgets.menuFullHeight(slider.options.length), DetailPage.this.h - 12);
        }

        private float menuMaxScroll() {
            return Widgets.menuFullHeight(slider.options.length) - menuHeight();
        }

        private float menuY() {
            float pageTop = DetailPage.this.y + 6;
            float limit = DetailPage.this.y + DetailPage.this.h - 6;
            float below = y + height + 3;
            float wanted = below + menuHeight() <= limit ? below : y - menuHeight() - 3;
            return Material.clamp(wanted, pageTop, limit - menuHeight());
        }

        private boolean insideMenu(float mx, float my) {
            return inside(menuX(), menuY(), menuWidth(), menuHeight(), mx, my);
        }

        private boolean insideReveal(float mx, float my) {
            float height = menuHeight();
            float top = (popupOpen ? menuY() : popupExitY) + height * popupTop.value();
            return inside(menuX(), top, menuWidth(), height * (popupBottom.value() - popupTop.value()), mx, my);
        }

        private int menuIndexAt(float mx, float my) {
            return insideReveal(mx, my)
                    ? Widgets.menuOptionAt(my - menuY() + popupScroll, slider.options.length) : -1;
        }

        private void drawMenu(UI ui, Scheme scheme, float mx, float my) {
            Widgets.menu(ui, scheme, menuX(), popupOpen ? menuY() : popupExitY, menuWidth(), slider.options,
                    (int) slider.getInput(), popupOpen ? menuIndexAt(mx, my) : -1, 1, menuHeight(), popupScroll,
                    popupTop.value(), popupBottom.value());
        }
    }

    private final class ToggleRow extends SettingRow {
        private final ButtonSetting toggle;
        private final Anim animation;
        private final Anim hover = new Anim(0);

        ToggleRow(ButtonSetting toggle, boolean section) {
            super(toggle);
            this.toggle = toggle;
            this.section = section;
            animation = new Anim(toggle.isToggled() ? 1 : 0);
        }

        @Override
        void layout(float x, float y, float w) {
            super.layout(x, y, w);
            measureHelp(section ? 55 : 27);
            height = (section ? 37 : 34) + helpHeight;
        }

        @Override
        void update(float delta, boolean hovered) {
            hover.to(hovered ? 1 : 0, 120, Ease.DECELERATE);
            hover.update(delta);
            animation.to(toggle.isToggled() ? 1 : 0, 190, Ease.DECELERATE);
            animation.update(delta);
        }

        @Override
        void draw(UI ui, Scheme scheme, float mx, float my) {
            float center = y + (section ? 18 : 16);
            if (section) sectionBackground(ui, scheme, this, hover.value());
            else Widgets.stateLayer(ui, scheme, x, y + 1, w, height - 2, 6, hover.value(), 0, scheme.onSurface);
            if (section) {
                label(ui, scheme, center, 9, 55);
                Widgets.toggle(ui, scheme, x + w - Widgets.SWITCH_WIDTH - 6, center - Widgets.SWITCH_HEIGHT / 2,
                        animation.value(), hover.value() > 0.5F, false);
            } else {
                label(ui, scheme, center, 0, 27);
                float checkX = x + w - 15;
                float t = animation.value();
                if (t > 0.001F) {
                    ui.rounded(checkX, center - 7.5F, 15, 15, 3, Material.withAlpha(scheme.primary, t));
                    ui.icon(Icons.CHECK, checkX + 7.5F, center, 12, Material.withAlpha(scheme.onPrimary, t));
                }
                if (t < 0.999F) ui.outline(checkX, center - 7.5F, 15, 15, 3, 1.5F,
                        Material.withAlpha(scheme.onSurfaceVariant, 1 - t));
            }
        }

        @Override
        boolean click(float mx, float my) {
            toggle.toggle();
            module.guiButtonToggled(toggle);
            return true;
        }
    }

    private final class ChipRow extends Row {
        private static final float CHIP_HEIGHT = 23;
        private static final float GAP = 5;
        private final List<ButtonSetting> buttons;
        private final float[] left;
        private final float[] top;
        private final float[] widths;
        private float measuredWidth = -1;

        ChipRow(List<ButtonSetting> buttons) {
            this.buttons = buttons;
            left = new float[buttons.size()];
            top = new float[buttons.size()];
            widths = new float[buttons.size()];
        }

        @Override
        void layout(float x, float y, float w) {
            super.layout(x, y, w);
            if (measuredWidth == w) return;
            measuredWidth = w;
            float cursor = 0;
            float line = 7;
            for (int i = 0; i < buttons.size(); i++) {
                float width = Math.min(w, Math.max(48, VALUE.width(xyz.daikirai.client.UiLanguage.text(buttons.get(i).getName())) + 34));
                if (cursor > 0 && cursor + width > w) {
                    cursor = 0;
                    line += CHIP_HEIGHT + GAP;
                }
                left[i] = cursor;
                top[i] = line;
                widths[i] = width;
                cursor += width + GAP;
            }
            height = line + CHIP_HEIGHT + 7;
        }

        @Override
        void draw(UI ui, Scheme scheme, float mx, float my) {
            for (int i = 0; i < buttons.size(); i++) {
                ButtonSetting button = buttons.get(i);
                float chipX = x + left[i];
                float chipY = y + top[i];
                float width = widths[i];
                boolean selected = button.isToggled();
                boolean hover = inside(chipX, chipY, width, CHIP_HEIGHT, mx, my);
                if (selected || hover) ui.rounded(chipX, chipY, width, CHIP_HEIGHT, 8,
                        selected ? scheme.secondaryContainer : scheme.surfaceContainerHigh);
                if (!selected || hover) ui.outline(chipX, chipY, width, CHIP_HEIGHT, 8, 1,
                        hover ? scheme.primary : scheme.outline);
                int color = selected ? scheme.onSecondaryContainer : scheme.onSurfaceVariant;
                if (selected) ui.icon(Icons.CHECK, chipX + 11, chipY + CHIP_HEIGHT / 2, 12, scheme.primary);
                float textX = selected ? chipX + 21 : chipX + 10;
                ui.text(VALUE, ui.truncate(VALUE, xyz.daikirai.client.UiLanguage.text(button.getName()), chipX + width - textX - 6),
                        textX, chipY + CHIP_HEIGHT / 2, color, UI.ALIGN_LEFT);
            }
        }

        @Override
        boolean click(float mx, float my) {
            for (int i = 0; i < buttons.size(); i++) {
                if (inside(x + left[i], y + top[i], widths[i], CHIP_HEIGHT, mx, my)) {
                    ButtonSetting button = buttons.get(i);
                    button.toggle();
                    module.guiButtonToggled(button);
                    return true;
                }
            }
            return false;
        }
    }

    private final class ActionRow extends SettingRow {
        private final ButtonSetting button;

        ActionRow(ButtonSetting button) {
            super(button);
            this.button = button;
        }

        @Override
        void layout(float x, float y, float w) {
            super.layout(x, y, w);
            measureHelp(button instanceof ColorSetting ? 106 : 24);
            height = 34 + helpHeight;
        }

        @Override
        void draw(UI ui, Scheme scheme, float mx, float my) {
            if (contains(mx, my)) ui.rounded(x, y + 1, w, height - 2, 6,
                    Material.withAlpha(scheme.onSurface, 0.06F));
            boolean colorRow = button instanceof ColorSetting;
            label(ui, scheme, y + 16, 0, colorRow ? 106 : 24);
            ui.icon(colorRow ? Icons.EXPAND_MORE : Icons.CHEVRON_RIGHT, x + w - 6, y + 16, 13, scheme.onSurfaceVariant);
            if (colorRow) {
                int color = ((ColorSetting) button).color();
                ui.text(VALUE, String.format(Locale.ROOT, "#%06X", color & 0xFFFFFF), x + w - 37, y + 16,
                        scheme.onSurfaceVariant, UI.ALIGN_RIGHT);
                ui.circle(x + w - 23, y + 16, 8, color);
                ui.outline(x + w - 31, y + 8, 16, 16, 8, 1, scheme.outline);
            }
        }

        @Override
        boolean click(float mx, float my) {
            button.toggle();
            module.guiButtonToggled(button);
            return true;
        }
    }

    private static final class SectionRow extends Row {
        private final String title;

        SectionRow(String title) {
            this.title = title;
            this.section = true;
            this.height = 30;
        }

        @Override
        void draw(UI ui, Scheme scheme, float mx, float my) {
            sectionBackground(ui, scheme, this, 0);
            ui.text(Typeface.BODY_MEDIUM, xyz.daikirai.client.UiLanguage.text(title), x + 9, y + height / 2,
                    scheme.onSurface, UI.ALIGN_LEFT);
        }
    }

    private static final class DescriptionRow extends Row {
        private final DescriptionSetting setting;
        private final HelpText help = new HelpText();

        DescriptionRow(DescriptionSetting setting) { this.setting = setting; }

        @Override
        void layout(float x, float y, float w) {
            super.layout(x, y, w);
            height = help.measure(setting.getDesc(), w - 6) + 15;
        }

        @Override
        void draw(UI ui, Scheme scheme, float mx, float my) {
            help.draw(ui, scheme, x, y + 12);
        }
    }

    private static void sectionBackground(UI ui, Scheme scheme, Row row, float hover) {
        ui.rounded(row.x, row.y + 3, row.w, row.height - 6, 7,
                Material.mix(scheme.surfaceContainerHigh, scheme.surfaceContainerHighest, hover * 0.45F));
    }

    private static void segments(UI ui, Scheme scheme, float x, float y, float w,
                                 String[] options, int selected, float mx, float my) {
        float cell = w / options.length;
        ui.rounded(x, y, w, 22, 9, scheme.surfaceContainerLow);
        ui.outline(x, y, w, 22, 9, 1, scheme.outline);
        for (int i = 0; i < options.length; i++) {
            float start = x + i * cell;
            boolean active = i == selected;
            boolean hovered = inside(start, y, cell, 22, mx, my);
            if (active || hovered) ui.rounded(start + 2, y + 2, cell - 4, 18, 7,
                    active ? scheme.secondaryContainer : scheme.surfaceContainerHighest);
            if (i > 0 && !active && i - 1 != selected) {
                ui.rect(start, y + 5, 0.5F, 12, scheme.outlineVariant);
            }
            ui.text(VALUE, ui.truncate(VALUE, xyz.daikirai.client.UiLanguage.text(options[i]), cell - 12), start + cell / 2, y + 11,
                    active ? scheme.onSecondaryContainer : scheme.onSurfaceVariant, UI.ALIGN_CENTER);
        }
    }
}
