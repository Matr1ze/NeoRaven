package xyz.daikirai.gui.onyx;

import net.minecraft.client.gui.GuiScreen;
import org.apache.logging.log4j.Level;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import xyz.daikirai.client.GameLog;
import xyz.daikirai.client.UiLanguage;
import xyz.daikirai.gui.onyx.hud.HudPass;
import xyz.daikirai.gui.onyx.hud.Island;
import xyz.daikirai.gui.onyx.material.Material;
import xyz.daikirai.gui.onyx.material.Scheme;
import xyz.daikirai.gui.onyx.material.Theme;
import xyz.daikirai.gui.onyx.render.Anim;
import xyz.daikirai.gui.onyx.render.Blur;
import xyz.daikirai.gui.onyx.render.Ease;
import xyz.daikirai.gui.onyx.render.Typeface;
import xyz.daikirai.gui.onyx.render.UI;
import xyz.daikirai.module.GameLogModule;
import xyz.daikirai.module.render.WatermarkModule;

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.Collections;
import java.util.List;

/** Log-only console: one HUD surface expands from the island, or opens as a movable window. */
public final class GameLogScreen extends GuiScreen {
    private static final float W = 510;
    private static final float H = 278;
    private static final float HEADER = 43;
    private static final float PAD = 14;
    private static final float SCREEN_PAD = 10;
    private static final float TEXT_X = 112;
    private static final float ROW_H = 14;
    private static final int ROWS = 15;
    private static final int SCROLL_STEP = 3;
    private static final float LIVE_X = W - 146;
    private static final float CLOSE_X = W - 31;
    private static final Typeface.Style BODY = Typeface.custom(9, 10, ROW_H, false);
    private static final Typeface.Style TIME = Typeface.google(9, ROW_H, true);

    private final GameLogModule module;
    private final GuiScreen parent;
    private final boolean floating;
    private final UI ui = new UI();
    private final Anim reveal = new Anim(0);
    private final ArrayDeque<Row> rows = new ArrayDeque<>();
    private List<GameLog.Entry> entries = Collections.emptyList();
    private long revision;
    private long scrollEnd = Long.MAX_VALUE;
    private long frameAt;
    private boolean rowsDirty = true;
    private boolean closing;
    private boolean dragging;
    private float dragX;
    private float dragY;
    private float scale;
    private float left;
    private float top;
    private float[] origin;

    public GameLogScreen(GameLogModule module, GuiScreen parent, boolean floating) {
        this.module = module;
        this.parent = parent;
        this.floating = floating;
    }

    @Override
    public void initGui() {
        if (parent != null && (parent.width != width || parent.height != height)) {
            parent.setWorldAndResolution(mc, width, height);
        }
        Island island = WatermarkModule.island();
        origin = island.measure();
        if (frameAt == 0) {
            if (island.width() > 0 && island.height() > 0) {
                origin = new float[]{island.left(), island.top(), island.width(), island.height()};
            }
            reveal.to(1, 360, Ease.EMPHASIZED);
        }
        frameAt = System.nanoTime();
        dragging = false;
        float fit = Math.min((width - 2 * SCREEN_PAD) / W, (height - 2 * SCREEN_PAD) / H);
        scale = Math.max(.04F, Theme.screenScale(fit));
        WatermarkModule watermark = WatermarkModule.instance;
        boolean samsara = WatermarkModule.samsaraMode();
        float x = watermark == null ? .5F : (samsara ? watermark.samsaraPositionX() : watermark.positionX()) / 100;
        float y = watermark == null ? 0 : (samsara ? watermark.samsaraPositionY() : watermark.positionY()) / 100;
        left = SCREEN_PAD + availableX() * (floating ? module.floatingX() : Material.clamp(x, 0, 1));
        top = SCREEN_PAD + availableY() * (floating ? module.floatingY() : Material.clamp(y, 0, 1));
        Blur.request();
    }

    @Override
    public boolean doesGuiPauseGame() { return false; }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        long now = System.nanoTime();
        reveal.update((now - frameAt) / 1_000_000F);
        frameAt = now;
        if (closing && reveal.isDone()) {
            if (parent instanceof OnyxClickGui) ((OnyxClickGui) parent).resumeAfterOverlay();
            mc.displayGuiScreen(parent);
            return;
        }
        if (parent != null) {
            parent.drawScreen(-1000, -1000, partialTicks);
            if (mc.currentScreen != this) return;
        }
        if (Theme.frost()) Blur.prepare();
        if (parent == null && !mc.gameSettings.hideGUI && !mc.gameSettings.showDebugInfo) {
            HudPass.render(partialTicks);
            if (floating) xyz.daikirai.gui.onyx.hud.HudViewMotion.render(
                    () -> WatermarkModule.renderHud(true, false));
        }
        refreshRows();
        float amount = reveal.value();
        float sx = floating ? left : mix(origin[0], left, amount);
        float sy = floating ? top + (1 - amount) * 9 : mix(origin[1], top, amount);
        float sw = floating ? W * scale : mix(origin[2], W * scale, amount);
        float sh = floating ? H * scale : mix(origin[3], H * scale, amount);
        float radius = floating ? 18 * scale : mix(origin[3] / 2, 20 * scale, amount);
        Scheme scheme = Theme.scheme();
        ui.begin();
        try {
            if (floating) ui.alphaPush(amount);
            ui.overlayBackground(sx, sy, sw, sh, radius, scheme.surfaceContainerHigh, true, .62F);
            ui.outline(sx, sy, sw, sh, radius, .65F * scale, Material.withAlpha(scheme.outline, .48F));
            if (!floating && amount < .35F) drawIsland(sx, sy, sw, sh, scheme, 1 - amount / .35F);
            ui.scissorPush(sx, sy, sw, sh);
            ui.push();
            ui.translate(sx + (sw - W * scale) / 2, sy);
            ui.scale(scale, 0, 0);
            ui.alphaPush(floating ? 1 : Material.clamp((amount - .25F) / .65F, 0, 1));
            drawContents(scheme, (mouseX - left) / scale, (mouseY - top) / scale);
            ui.alphaPop();
            ui.pop();
            ui.scissorPop();
            if (floating) ui.alphaPop();
        } finally {
            ui.end();
        }
    }

    private void drawIsland(float x, float y, float w, float h, Scheme scheme, float alpha) {
        Island island = WatermarkModule.island();
        float dw = island.designWidth();
        float dh = island.designHeight();
        if (dw <= 0 || dh <= 0 || WatermarkModule.instance == null || !WatermarkModule.instance.isEnabled()) return;
        float factor = Math.min(origin[2] / dw, origin[3] / dh);
        ui.push();
        ui.translate(x + (w - dw * factor) / 2, y + (h - dh * factor) / 2);
        ui.scale(factor, 0, 0);
        ui.alphaPush(alpha);
        island.snapshot(ui, scheme, WatermarkModule.instance.logo());
        ui.alphaPop();
        ui.pop();
    }

    private void drawContents(Scheme scheme, float mx, float my) {
        float middle = HEADER / 2;
        ui.circle(25, middle, 12, scheme.primaryContainer);
        ui.icon(Icons.KEYBOARD, 25, middle, 13, scheme.onPrimaryContainer);
        ui.text(Typeface.HEADLINE, UiLanguage.text(GameLogModule.NAME), 46, middle, scheme.onSurface, UI.ALIGN_LEFT);
        boolean following = scrollEnd == Long.MAX_VALUE;
        boolean hover = !closing && inside(mx, my, LIVE_X, 9, 105, 25);
        ui.rounded(LIVE_X, 9, 105, 25, 13, following ? scheme.secondaryContainer
                : hover ? scheme.surfaceContainerHighest : scheme.surfaceContainer);
        ui.text(Typeface.CAPTION, UiLanguage.text(following ? "Live log" : "Follow live"),
                LIVE_X + 52.5F, middle, following ? scheme.onSecondaryContainer : scheme.primary, UI.ALIGN_CENTER);
        if (!closing && inside(mx, my, CLOSE_X - 12, 9, 24, 25)) {
            ui.circle(CLOSE_X, middle, 12, Material.withAlpha(scheme.onSurface, .10F));
        }
        ui.icon(Icons.CLOSE, CLOSE_X, middle, 14, scheme.onSurfaceVariant);
        ui.rect(PAD, HEADER, W - PAD * 2, .65F, Material.withAlpha(scheme.outline, .45F));

        if (rows.isEmpty()) {
            ui.text(BODY, UiLanguage.text("Waiting for log messages…"), PAD, HEADER + 20,
                    scheme.onSurfaceVariant, UI.ALIGN_LEFT);
        }
        float y = HEADER + 13;
        for (Row row : rows) {
            if (row.first) {
                ui.text(TIME, row.entry.time, PAD, y, scheme.onSurfaceVariant, UI.ALIGN_LEFT);
                int levelInk = row.entry.level.intLevel() <= Level.ERROR.intLevel() ? scheme.error
                        : row.entry.level == Level.WARN ? scheme.tertiary : scheme.primary;
                ui.text(TIME, row.entry.level.name(), 69, y, levelInk, UI.ALIGN_LEFT);
            }
            ui.text(BODY, row.message, TEXT_X, y, scheme.onSurface, UI.ALIGN_LEFT);
            y += ROW_H;
        }
    }

    private void refreshRows() {
        List<GameLog.Entry> snapshot = GameLog.since(revision);
        if (snapshot != null && !snapshot.isEmpty()) {
            entries = snapshot;
            revision = entries.get(entries.size() - 1).sequence;
            rowsDirty = true;
        }
        if (!rowsDirty) return;
        rowsDirty = false;
        rows.clear();
        for (int i = endIndex(); i >= 0 && rows.size() < ROWS; i--) {
            GameLog.Entry entry = entries.get(i);
            float textWidth = W - TEXT_X - PAD;
            List<String> wrapped = ui.wrap(BODY, Text.strip(entry.text), textWidth, ROWS);
            for (int j = wrapped.size() - 1; j >= 0 && rows.size() < ROWS; j--) {
                rows.addFirst(new Row(entry, ui.truncate(BODY, wrapped.get(j), textWidth), j == 0));
            }
        }
    }

    private int endIndex() {
        if (entries.isEmpty()) return -1;
        long index = scrollEnd - entries.get(0).sequence;
        return (int) Math.max(0, Math.min(entries.size() - 1, index));
    }

    private void scroll(int direction) {
        if (entries.isEmpty()) return;
        int index = Material.clamp(endIndex() + direction, 0, entries.size() - 1);
        scrollEnd = index == entries.size() - 1 ? Long.MAX_VALUE : entries.get(index).sequence;
        rowsDirty = true;
    }

    private void follow() {
        scrollEnd = Long.MAX_VALUE;
        rowsDirty = true;
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int button) {
        if (closing || button != 0 || reveal.value() < .9F) return;
        float x = (mouseX - left) / scale;
        float y = (mouseY - top) / scale;
        if (inside(x, y, CLOSE_X - 12, 9, 24, 25)) dismiss();
        else if (inside(x, y, LIVE_X, 9, 105, 25)) follow();
        else if (floating && inside(x, y, 0, 0, W, HEADER)) {
            dragging = true;
            dragX = mouseX - left;
            dragY = mouseY - top;
        }
    }

    @Override
    protected void mouseClickMove(int mouseX, int mouseY, int button, long elapsed) {
        if (!dragging || button != 0 || closing) return;
        left = Material.clamp(mouseX - dragX, SCREEN_PAD, SCREEN_PAD + availableX());
        top = Material.clamp(mouseY - dragY, SCREEN_PAD, SCREEN_PAD + availableY());
        module.rememberPosition(availableX() > 0 ? (left - SCREEN_PAD) / availableX() : module.floatingX(),
                availableY() > 0 ? (top - SCREEN_PAD) / availableY() : module.floatingY());
    }

    @Override
    protected void mouseReleased(int mouseX, int mouseY, int button) {
        if (button == 0) dragging = false;
    }

    @Override
    public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        int wheel = Mouse.getEventDWheel();
        if (!closing && wheel != 0) {
            float x = Mouse.getEventX() * width / (float) mc.displayWidth;
            float y = height - Mouse.getEventY() * height / (float) mc.displayHeight - 1;
            if (inside(x, y, left, top, W * scale, H * scale)) scroll(Integer.signum(wheel) * -SCROLL_STEP);
        }
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) {
        if (keyCode == Keyboard.KEY_ESCAPE
                || keyCode != 0 && keyCode == module.getKeycode() && !Keyboard.isRepeatEvent()) dismiss();
        else if (!closing) {
            if (keyCode == Keyboard.KEY_PRIOR) scroll(-ROWS);
            if (keyCode == Keyboard.KEY_NEXT) scroll(ROWS);
            if (keyCode == Keyboard.KEY_END) follow();
        }
    }

    public void dismiss() {
        if (closing) return;
        closing = true;
        dragging = false;
        reveal.to(0, 230, Ease.STANDARD);
    }

    @Override
    public void onGuiClosed() { module.screenClosed(this); }

    private float availableX() { return Math.max(0, width - SCREEN_PAD * 2 - W * scale); }
    private float availableY() { return Math.max(0, height - SCREEN_PAD * 2 - H * scale); }

    private static float mix(float a, float b, float progress) { return a + (b - a) * progress; }

    private static boolean inside(float x, float y, float left, float top, float w, float h) {
        return x >= left && x < left + w && y >= top && y < top + h;
    }

    private static final class Row {
        final GameLog.Entry entry;
        final String message;
        final boolean first;

        Row(GameLog.Entry entry, String message, boolean first) {
            this.entry = entry;
            this.message = message;
            this.first = first;
        }
    }
}
