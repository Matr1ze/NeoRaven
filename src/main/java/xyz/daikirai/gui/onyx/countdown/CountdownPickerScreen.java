package xyz.daikirai.gui.onyx.countdown;

import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.input.Keyboard;
import xyz.daikirai.client.UiLanguage;
import xyz.daikirai.gui.onyx.Icons;
import xyz.daikirai.gui.onyx.material.Material;
import xyz.daikirai.gui.onyx.material.Scheme;
import xyz.daikirai.gui.onyx.material.Theme;
import xyz.daikirai.gui.onyx.render.Anim;
import xyz.daikirai.gui.onyx.render.Ease;
import xyz.daikirai.gui.onyx.render.Typeface;
import xyz.daikirai.gui.onyx.render.UI;
import xyz.daikirai.module.other.CountdownModule;

public final class CountdownPickerScreen extends GuiScreen {
    private static final int HOURS = 0;
    private static final int MINUTES = 1;
    private static final int SECONDS = 2;
    private static final String[] UNITS = {"Countdown hours", "Countdown minutes", "Countdown seconds"};
    private static final float CARD_WIDTH = 336;
    private static final float TILE_TOP = 24;
    private static final float TILE_WIDTH = 85;
    private static final float TILE_HEIGHT = 120;
    private static final float ACTION_HEIGHT = 48;
    private static final float DIAL_X = CARD_WIDTH / 2;
    private static final float DIAL_Y = 304;
    private static final float DIAL_RADIUS = 128;
    private static final float OUTER_RING = 101;
    private static final float INNER_RING = 69;
    private static final float HANDLE_RADIUS = 24;
    private static final float HUB_DEAD_ZONE = 20;
    private static final Typeface.Style DIAL_DIGITS = Typeface.googleDisplay(52, 64);
    private static final Typeface.Style INPUT_DIGITS = Typeface.googleDisplay(46, 56);
    private static final Typeface.Style DIAL_LABEL = Typeface.google(16, 20, false);
    private static final Typeface.Style INNER_LABEL = Typeface.google(14, 18, false);
    private static final Typeface.Style LABEL = Typeface.custom(9, 12, 16, false);
    private static final Typeface.Style ACTION = Typeface.custom(9, 14, 18, true);

    private final CountdownModule module;
    private final GuiScreen parent;
    private final UI ui = new UI();
    private final int[] values;
    private final GuiTextField[] inputs = new GuiTextField[UNITS.length];
    private final Anim handAngle = new Anim(0);
    private final Anim handLength = new Anim(OUTER_RING);
    private Scheme scheme;
    private int active = MINUTES;
    private int invalidField = -1;
    private boolean typing;
    private boolean zeroDuration;
    private boolean dialPressed;
    private boolean dragging;
    private float downX;
    private float downY;
    private float scale;
    private float left;
    private float top;
    private long shownAt;
    private long lastFrame;

    public CountdownPickerScreen(CountdownModule module, GuiScreen parent, int duration) {
        this.module = module;
        this.parent = parent;
        values = new int[] {duration / 3600, duration / 60 % 60, duration % 60};
        moveHand(true);
    }

    @Override
    public void initGui() {
        if (parent != null && (parent.width != width || parent.height != height)) {
            parent.setWorldAndResolution(mc, width, height);
        }
        scheme = Theme.translucent() ? Scheme.of(Theme.accent(), Theme.tint(), Theme.dark()) : Theme.scheme();
        layout();
        shownAt = lastFrame = System.nanoTime();
        for (int i = 0; i < inputs.length; i++) {
            if (inputs[i] != null) continue;
            GuiTextField field = new GuiTextField(i, fontRendererObj, 0, 0, 1, 1);
            field.setMaxStringLength(2);
            field.setValidator(text -> text.matches("[0-9]{0,2}"));
            inputs[i] = field;
        }
        Keyboard.enableRepeatEvents(typing);
    }

    private void layout() {
        float fit = Math.min((width - 16F) / CARD_WIDTH, (height - 16F) / cardHeight());
        scale = Math.max(0.03F, Theme.screenScale(fit));
        left = (width - CARD_WIDTH * scale) / 2F;
        top = (height - cardHeight() * scale) / 2F;
    }

    private float cardHeight() { return typing ? 242 : 510; }
    private float actionTop() { return cardHeight() - 20 - ACTION_HEIGHT; }
    private static float tileX(int field) { return 24 + field * 101.5F; }
    private static int limit(int field) { return field == HOURS ? 23 : 59; }

    @Override
    public boolean doesGuiPauseGame() { return false; }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        if (parent != null) {
            parent.drawScreen(-1000, -1000, partialTicks);
            if (mc.currentScreen != this) return;
        }
        long now = System.nanoTime();
        float delta = (now - lastFrame) / 1_000_000F;
        lastFrame = now;
        handAngle.update(delta);
        handLength.update(delta);
        float appear = Ease.EMPHASIZED_DECELERATE.get(Math.min(1F, (now - shownAt) / 220_000_000F));
        float x = (mouseX - left) / scale;
        float y = (mouseY - top) / scale;

        ui.begin();
        try {
            ui.rect(0, 0, width, height, Material.withAlpha(0xFF000000, .30F * appear));
            ui.push();
            ui.translate(left, top);
            ui.scale(scale, 0, 0);
            ui.translate(0, (1 - appear) * 6);
            ui.scale(.98F + appear * .02F, CARD_WIDTH / 2, cardHeight() / 2);
            ui.alphaPush(appear);
            ui.rounded(0, 0, CARD_WIDTH, cardHeight(), 28, scheme.surfaceContainer);
            for (int i = 0; i < values.length; i++) drawTile(i, x, y);
            for (int i = 0; i < 2; i++) {
                float separatorX = tileX(i) + TILE_WIDTH + 8.25F;
                ui.circle(separatorX, TILE_TOP + 51, 3, scheme.onSurface);
                ui.circle(separatorX, TILE_TOP + 69, 3, scheme.onSurface);
            }
            if (zeroDuration) {
                ui.text(LABEL, UiLanguage.text("Countdown duration must be at least one second."),
                        CARD_WIDTH / 2, 160, scheme.error, UI.ALIGN_CENTER);
            }
            if (!typing) drawDial();
            drawActions(x, y, now);
            ui.alphaPop();
            ui.pop();
        } finally {
            ui.end();
        }
    }

    private void drawTile(int field, float mouseX, float mouseY) {
        float x = tileX(field);
        float center = x + TILE_WIDTH / 2;
        float middle = TILE_TOP + TILE_HEIGHT / 2;
        boolean selected = active == field;
        boolean invalid = typing && (invalidField == field || (inputs[field].getText().length() == 2
                && inputValue(field) < 0));
        int fill = invalid ? scheme.errorContainer : scheme.surfaceContainerLowest;
        int ink = invalid ? scheme.onErrorContainer : selected ? scheme.primary : scheme.onSurface;
        if (!typing && inside(mouseX, mouseY, x, TILE_TOP, TILE_WIDTH, TILE_HEIGHT)) {
            fill = Material.mix(fill, ink, .08F);
        }
        ui.rounded(x, TILE_TOP, TILE_WIDTH, TILE_HEIGHT, 16, fill);
        if (selected || invalid) {
            ui.outline(x, TILE_TOP, TILE_WIDTH, TILE_HEIGHT, 16, 2, invalid ? scheme.error : scheme.primary);
        }

        String text = typing ? inputs[field].getText() : padded(values[field]);
        Typeface.Style face = typing ? INPUT_DIGITS : DIAL_DIGITS;
        if (typing && selected) drawCaret(inputs[field], text, center, middle, ink);
        ui.text(face, text, center, middle, ink, UI.ALIGN_CENTER);
        if (!zeroDuration) {
            String label = invalid ? UiLanguage.format("Enter 0–%d", limit(field)) : UiLanguage.text(UNITS[field]);
            ui.text(LABEL, label, center, 160, invalid ? scheme.error : scheme.onSurfaceVariant, UI.ALIGN_CENTER);
        }
    }

    private void drawCaret(GuiTextField field, String text, float center, float middle, int ink) {
        int cursor = field.getCursorPosition();
        int selection = field.getSelectionEnd();
        float start = center - INPUT_DIGITS.width(text) / 2;
        float caretX = start + INPUT_DIGITS.width(text.substring(0, cursor));
        if (cursor != selection) {
            float selectionX = start + INPUT_DIGITS.width(text.substring(0, selection));
            ui.rounded(Math.min(caretX, selectionX), middle - 25, Math.abs(caretX - selectionX), 50,
                    6, Material.withAlpha(ink, .18F));
        } else if (System.nanoTime() / 500_000_000L % 2 == 0) {
            ui.rect(caretX, middle - 21, 1.5F, 42, ink);
        }
    }

    private void drawDial() {
        ui.circle(DIAL_X, DIAL_Y, DIAL_RADIUS, scheme.surfaceContainerLowest);
        float angle = handAngle.value();
        float length = handLength.value();
        float endX = ringX(angle, length);
        float endY = ringY(angle, length);
        ui.push();
        ui.translate(DIAL_X, DIAL_Y);
        GlStateManager.rotate(angle, 0, 0, 1);
        ui.rect(-1, -length, 2, length, scheme.primary);
        ui.pop();
        ui.circle(DIAL_X, DIAL_Y, 4, scheme.primary);
        ui.circle(endX, endY, HANDLE_RADIUS, scheme.primary);

        for (int i = 0; i < 12; i++) {
            String text = active == HOURS && i != 0 ? Integer.toString(i) : padded(active == HOURS ? 0 : i * 5);
            dialLabel(text, i * 30, OUTER_RING, DIAL_LABEL, endX, endY);
            if (active == HOURS) {
                dialLabel(Integer.toString(i + 12), i * 30, INNER_RING, INNER_LABEL, endX, endY);
            }
        }
    }

    private void dialLabel(String text, float angle, float radius, Typeface.Style style, float endX, float endY) {
        float x = ringX(angle, radius);
        float y = ringY(angle, radius);
        int ink = Math.hypot(x - endX, y - endY) < HANDLE_RADIUS - 5 ? scheme.onPrimary : scheme.onSurface;
        ui.text(style, text, x, y, ink, UI.ALIGN_CENTER);
    }

    private static float ringX(float angle, float radius) {
        return DIAL_X + (float) Math.sin(Math.toRadians(angle)) * radius;
    }

    private static float ringY(float angle, float radius) {
        return DIAL_Y - (float) Math.cos(Math.toRadians(angle)) * radius;
    }

    private void drawActions(float x, float y, long now) {
        float top = actionTop();
        float middle = top + ACTION_HEIGHT / 2;
        boolean modeHover = inside(x, y, 12, top, 48, ACTION_HEIGHT);
        if (modeHover) {
            ui.circle(36, middle, 24, Material.withAlpha(scheme.onSurfaceVariant, .08F));
        }
        if (typing) {
            ui.outline(27, middle - 9, 18, 18, 9, 1.6F, scheme.onSurfaceVariant);
            ui.rect(35.25F, middle - 5, 1.5F, 6, scheme.onSurfaceVariant);
            ui.rect(36, middle, 4, 1.5F, scheme.onSurfaceVariant);
        } else {
            ui.icon(Icons.KEYBOARD, 36, middle, 22, scheme.onSurfaceVariant);
        }
        drawAction(UiLanguage.text("Cancel"), 171, 61, x, y);
        drawAction(UiLanguage.text("Start"), 240, 72, x, y);
        if (modeHover && now - shownAt > 220_000_000L) {
            String hint = UiLanguage.text(typing ? "Use clock dial" : "Use number input");
            ui.text(LABEL, hint, 66, middle, scheme.onSurfaceVariant, UI.ALIGN_LEFT);
        }
    }

    private void drawAction(String label, float x, float w, float mouseX, float mouseY) {
        float y = actionTop();
        if (inside(mouseX, mouseY, x, y, w, ACTION_HEIGHT)) {
            ui.rounded(x, y, w, ACTION_HEIGHT, 24, Material.withAlpha(scheme.primary, .08F));
        }
        ui.text(ACTION, label, x + w / 2, y + ACTION_HEIGHT / 2, scheme.primary, UI.ALIGN_CENTER);
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int button) {
        if (button != 0) return;
        float x = (mouseX - left) / scale;
        float y = (mouseY - top) / scale;
        if (!inside(x, y, 0, 0, CARD_WIDTH, cardHeight())) {
            close();
            return;
        }
        for (int i = 0; i < values.length; i++) {
            if (inside(x, y, tileX(i), TILE_TOP, TILE_WIDTH, TILE_HEIGHT)) {
                select(i);
                return;
            }
        }
        float actions = actionTop();
        if (inside(x, y, 12, actions, 48, ACTION_HEIGHT)) {
            switchMode();
        } else if (inside(x, y, 171, actions, 61, ACTION_HEIGHT)) {
            close();
        } else if (inside(x, y, 240, actions, 72, ACTION_HEIGHT)) {
            start();
        } else if (!typing) {
            double radius = Math.hypot(x - DIAL_X, y - DIAL_Y);
            if (radius >= HUB_DEAD_ZONE && radius <= DIAL_RADIUS) {
                dialPressed = true;
                downX = x;
                downY = y;
            }
        }
    }

    @Override
    protected void mouseClickMove(int mouseX, int mouseY, int button, long timeSinceLastClick) {
        if (button != 0 || !dialPressed) return;
        float x = (mouseX - left) / scale;
        float y = (mouseY - top) / scale;
        if (dragging || Math.hypot(x - downX, y - downY) >= 5) {
            dragging = true;
            pickPoint(x, y, true);
        }
    }

    @Override
    protected void mouseReleased(int mouseX, int mouseY, int button) {
        if (button != 0 || !dialPressed) return;
        dialPressed = false;
        boolean picked = pickPoint((mouseX - left) / scale, (mouseY - top) / scale, dragging);
        dragging = false;
        if (picked && active != SECONDS) select(active + 1);
    }

    private boolean pickPoint(float x, float y, boolean precise) {
        float dx = x - DIAL_X;
        float dy = y - DIAL_Y;
        double radius = Math.hypot(dx, dy);
        if (radius < HUB_DEAD_ZONE || (!precise && radius > DIAL_RADIUS)) return false;
        double turns = (Math.atan2(dx, -dy) / (2 * Math.PI) + 1) % 1;
        if (active == HOURS) {
            int hour = (int) Math.round(turns * 12) % 12;
            values[HOURS] = hour + (radius < (INNER_RING + OUTER_RING) / 2 ? 12 : 0);
        } else {
            int step = precise ? 1 : 5;
            values[active] = (int) Math.round(turns * 60 / step) * step % 60;
        }
        zeroDuration = false;
        moveHand(precise);
        return true;
    }

    private void select(int field) {
        active = field;
        if (typing) {
            for (GuiTextField input : inputs) input.setFocused(false);
            GuiTextField input = inputs[field];
            input.setFocused(true);
            input.setCursorPositionEnd();
            input.setSelectionPos(0);
        } else {
            moveHand(false);
        }
    }

    private void moveHand(boolean immediate) {
        float angle = active == HOURS ? values[active] % 12 * 30 : values[active] * 6;
        float length = active == HOURS && values[active] >= 12 ? INNER_RING : OUTER_RING;
        if (immediate) {
            handAngle.set(angle);
            handLength.set(length);
        } else {
            angle += 360 * Math.round((handAngle.value() - angle) / 360);
            handAngle.to(angle, 240, Ease.EMPHASIZED_DECELERATE);
            handLength.to(length, 240, Ease.EMPHASIZED_DECELERATE);
        }
    }

    private void switchMode() {
        if (typing) {
            readFields();
            moveHand(true);
        } else {
            for (int i = 0; i < inputs.length; i++) inputs[i].setText(padded(values[i]));
        }
        typing = !typing;
        zeroDuration = false;
        invalidField = -1;
        Keyboard.enableRepeatEvents(typing);
        if (typing) select(active);
        layout();
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) {
        if (keyCode == Keyboard.KEY_ESCAPE) {
            close();
        } else if (keyCode == Keyboard.KEY_RETURN || keyCode == Keyboard.KEY_NUMPADENTER) {
            start();
        } else if (keyCode == Keyboard.KEY_TAB) {
            select((active + (isShiftKeyDown() ? 2 : 1)) % values.length);
        } else if (typing) {
            GuiTextField input = inputs[active];
            if (typedChar >= '０' && typedChar <= '９') typedChar = (char) ('0' + typedChar - '０');
            String before = input.getText();
            input.textboxKeyTyped(typedChar, keyCode);
            if (!before.equals(input.getText())) {
                zeroDuration = false;
                if (invalidField == active && inputValue(active) >= 0) invalidField = -1;
                if (typedChar >= '0' && typedChar <= '9' && input.getText().length() == 2
                        && inputValue(active) >= 0 && active != SECONDS) {
                    select(active + 1);
                }
            }
        } else if (keyCode == Keyboard.KEY_LEFT || keyCode == Keyboard.KEY_RIGHT
                || keyCode == Keyboard.KEY_DOWN || keyCode == Keyboard.KEY_UP) {
            int offset = keyCode == Keyboard.KEY_UP || keyCode == Keyboard.KEY_RIGHT ? 1 : -1;
            values[active] = Material.clamp(values[active] + offset, 0, limit(active));
            zeroDuration = false;
            moveHand(false);
        }
    }

    private int inputValue(int field) {
        String text = inputs[field].getText();
        if (text.isEmpty()) return -1;
        int value = Integer.parseInt(text);
        return value <= limit(field) ? value : -1;
    }

    private int readFields() {
        int firstInvalid = -1;
        for (int i = 0; i < inputs.length; i++) {
            int value = inputValue(i);
            if (value >= 0) values[i] = value;
            else if (firstInvalid < 0) firstInvalid = i;
        }
        return firstInvalid;
    }

    private void start() {
        if (typing) {
            invalidField = readFields();
            if (invalidField >= 0) {
                select(invalidField);
                return;
            }
        }
        int seconds = values[HOURS] * 3600 + values[MINUTES] * 60 + values[SECONDS];
        zeroDuration = seconds == 0;
        if (!zeroDuration && module.start(this, seconds)) close();
    }

    public void close() { mc.displayGuiScreen(parent); }

    public GuiScreen parentScreen() { return parent; }

    @Override
    public void onGuiClosed() {
        Keyboard.enableRepeatEvents(false);
        module.pickerClosed(this);
    }

    private static boolean inside(float x, float y, float left, float top, float width, float height) {
        return x >= left && x < left + width && y >= top && y < top + height;
    }

    private static String padded(int value) { return value < 10 ? "0" + value : Integer.toString(value); }
}
