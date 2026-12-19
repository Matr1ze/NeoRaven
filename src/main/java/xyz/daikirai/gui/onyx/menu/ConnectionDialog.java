package xyz.daikirai.gui.onyx.menu;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiDownloadTerrain;
import net.minecraft.client.gui.GuiDisconnected;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.multiplayer.GuiConnecting;
import net.minecraft.client.multiplayer.ServerData;
import xyz.daikirai.client.UiLanguage;
import xyz.daikirai.gui.onyx.Text;
import xyz.daikirai.gui.onyx.material.Material;
import xyz.daikirai.gui.onyx.render.Anim;
import xyz.daikirai.gui.onyx.render.Blur;
import xyz.daikirai.gui.onyx.render.Ease;
import xyz.daikirai.gui.onyx.render.M3ShapeMorphProgress;
import xyz.daikirai.gui.onyx.render.Typeface;
import xyz.daikirai.gui.onyx.render.UI;
import xyz.daikirai.module.render.WarpTransitionModule;

import java.text.BreakIterator;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Shared surface for connecting and reporting a lost connection. Vanilla owns both button actions. */
public final class ConnectionDialog {
    private static final float FADE_IN = 460, FADE_OUT = 380, CHANGE_STATUS = 360;
    private static final int MAX_LINES = 10;
    private static final float LINE = 22;
    private static final float WIDTH = 320, HEIGHT = 178;
    private static final float BUTTON_X = 212, BUTTON_Y = 113, BUTTON_W = 92, BUTTON_H = 42;
    private static ConnectionDialog active;

    private final UI ui = new UI();
    private M3ShapeMorphProgress indicator;
    private final Typeface.Style heading = Typeface.custom(24, 28, 34, true);
    private final Typeface.Style body = Typeface.custom(9, 19, 24, false);
    private final Typeface.Style action = Typeface.custom(9, 16, 22, true);
    private Anim opacity = new Anim(0);
    private final Anim handoff = new Anim(0);
    private long frame;
    private String title, status;
    private boolean cancel;
    private List<String> reason;
    private int firstLine;
    private ConnectionDialog previous;

    private ConnectionDialog() {}

    /** Keep the complete server message, including line breaks, CJK and unbroken identifiers. */
    public static ConnectionDialog disconnected(String title, String message) {
        ConnectionDialog d = new ConnectionDialog();
        d.title = Text.strip(title);
        d.reason = new ArrayList<>();
        String value = Text.strip(message).replace("\r", "").trim();
        if (value.isEmpty()) value = UiLanguage.text("No reason provided");
        else if ("Disconnected".equals(value)) value = UiLanguage.text("Disconnected");
        for (String paragraph : value.split("\n", -1)) d.wrapReason(paragraph);
        return d;
    }

    private void wrapReason(String paragraph) {
        if (paragraph.isEmpty()) {
            reason.add("");
            return;
        }
        BreakIterator breaks = BreakIterator.getLineInstance(Locale.CHINESE);
        breaks.setText(paragraph);
        int start = 0;
        while (start < paragraph.length()) {
            int end = start, clause = -1;
            while (end < paragraph.length()) {
                int next = paragraph.offsetByCodePoints(end, 1);
                if (end > start && body.width(paragraph.substring(start, next)) > WIDTH - 100) break;
                if ("，。！？；".indexOf(paragraph.charAt(end)) >= 0) clause = next;
                end = next;
            }
            if (end < paragraph.length() && !Character.isWhitespace(paragraph.charAt(end))) {
                // Prefer a clause break to leaving a few characters or punctuation on their own.
                if (clause > start && clause - start >= (end - start) / 2 && paragraph.length() - end <= 3) {
                    end = clause;
                } else if (!breaks.isBoundary(end)) {
                    int boundary = breaks.preceding(end);
                    if (boundary > start) end = boundary;
                }
            }
            reason.add(paragraph.substring(start, end).trim());
            start = end;
            while (start < paragraph.length() && Character.isWhitespace(paragraph.charAt(start))) start++;
        }
    }

    public void scroll(int rows) {
        firstLine = Material.clamp(firstLine + rows, 0, Math.max(0, reason.size() - MAX_LINES));
    }

    private float extraHeight() {
        return reason == null ? 0 : Math.max(0, Math.min(MAX_LINES, reason.size()) - 2) * LINE;
    }

    private static float scale(int w, int h) {
        return 0.74F * Math.min(w / 560F, h / 440F);
    }

    /** Use the same design-space rectangle for rendering, hover and native button input. */
    public static void placeCancel(GuiButton button, int w, int h) {
        placeButton(button, w, h, 0);
    }

    public void placeBack(GuiButton button, int w, int h) {
        placeButton(button, w, h, extraHeight());
        button.displayString = UiLanguage.text("Back");
    }

    private static void placeButton(GuiButton button, int w, int h, float extra) {
        float u = scale(w, h);
        button.xPosition = Math.round(w / 2F + (BUTTON_X - WIDTH / 2) * u);
        button.yPosition = Math.round(h / 2F + (BUTTON_Y - HEIGHT / 2 + extra / 2) * u);
        button.width = Math.round(BUTTON_W * u);
        button.height = Math.round(BUTTON_H * u);
    }

    public static void render(int width, int height, int x, int y, String status, boolean cancel) {
        if (active != null && active.reason != null) active.release();
        if (active == null) active = new ConnectionDialog();
        ConnectionDialog dialog = active;
        ServerData server = Minecraft.getMinecraft().getCurrentServerData();
        String name = server == null ? "" : server.serverName;
        if (server != null && (name == null || name.trim().isEmpty() || "Direct Connect".equals(name))) {
            name = server.serverIP;
        }
        dialog.title = name == null || name.trim().isEmpty() ? UiLanguage.text("Multiplayer") : Text.strip(name);
        dialog.status = status;
        dialog.cancel = cancel;
        dialog.show(width, height, x, y);
    }

    public void show(int width, int height, int x, int y) {
        if (active != this) {
            if (active != null && active.reason == null) {
                // Keep the backdrop on its original timeline, even for an immediate login failure.
                previous = active;
                opacity = previous.opacity;
                frame = previous.frame;
                handoff.to(1, CHANGE_STATUS, Ease.DIALOG_ENTER);
            } else if (active != null) active.release();
            active = this;
        }
        opacity.to(1, FADE_IN, Ease.DIALOG_ENTER);
        advance();
        AndroidScreens.connectionBackground(ui, width, height, x, y);
        draw(width, height, x, y, true);
    }

    /** Composite the last status over the destination. Do not delay joining, cancel or world rendering. */
    public static void drawClosing() {
        if (active == null) return;
        Minecraft mc = Minecraft.getMinecraft();
        GuiScreen screen = mc.currentScreen;
        if (screen instanceof GuiConnecting || screen instanceof GuiDisconnected) return;
        if (WarpTransitionModule.hidesLoadingScreen()) {
            active.release();
            return;
        }
        if (screen instanceof GuiDownloadTerrain && !mc.isIntegratedServerRunning()) return;
        active.opacity.to(0, FADE_OUT, Ease.DIALOG_EXIT);
        active.advance();
        if (active.opacity.isDone()) {
            active.release();
            return;
        }
        ScaledResolution resolution = new ScaledResolution(mc);
        mc.entityRenderer.setupOverlayRendering();
        active.draw(resolution.getScaledWidth(), resolution.getScaledHeight(), -1, -1,
                screen instanceof AndroidMultiplayerScreen);
    }

    private void release() {
        if (indicator != null) indicator.close();
        if (previous != null) previous.release();
        if (active == this) active = null;
    }

    private void advance() {
        long now = System.nanoTime();
        float elapsed = frame == 0 ? 0 : Math.min(50, (now - frame) / 1e6F);
        opacity.update(elapsed);
        if (previous != null) handoff.update(elapsed);
        frame = now;
    }

    private void draw(int w, int h, int mouseX, int mouseY, boolean blur) {
        float alpha = opacity.value();
        if (previous != null && handoff.isDone()) {
            previous.release();
            previous = null;
        }
        if (blur) Blur.prepareMenu(0.7F);
        ui.begin();
        try {
            ui.alphaPush(alpha);
            if (blur && Blur.ready()) {
                ui.imageRounded(Blur.texture(), 0, 0, w, h, 0, 0, 1, 1, 0, 0xF0FFFFFF);
                Blur.request();
            }
            ui.rect(0, 0, w, h, MenuTheme.dark() ? 0x89000000 : 0x63000000);
            ui.alphaPop();
            float mix = previous == null ? 1 : handoff.value();
            if (mix < 1) {
                // Source-over compositing: keep the combined card opacity at alpha throughout
                // the handoff, including when Back is pressed before the message finishes fading in.
                float under = alpha * (1 - mix) / (1 - alpha * mix);
                previous.panel(ui, w, h, -1, -1, under, 1 - mix);
            }
            panel(ui, w, h, mouseX, mouseY, alpha * mix, mix);
        } finally {
            ui.end();
        }
    }

    private void panel(UI ui, int w, int h, int mouseX, int mouseY, float alpha, float content) {
        float u = scale(w, h), extra = extraHeight();
        float left = (w - WIDTH * u) / 2, top = (h - (HEIGHT + extra) * u) / 2;
        int ink = AndroidWallpaper.ink(), primary = AndroidWallpaper.primary();
        ui.alphaPush(alpha);
        ui.shadow(left, top, WIDTH * u, (HEIGHT + extra) * u, 26 * u, 4);
        ui.rounded(left, top, WIDTH * u, (HEIGHT + extra) * u, 26 * u,
                MenuTheme.dark() ? 0xFF1D1A21 : 0xFFFCF8FF);
        // Let the surface establish contrast before the text and indicator become prominent.
        ui.alphaPush(content * (0.6F + 0.4F * alpha));
        ui.push();
        ui.translate(left, top);
        ui.scale(u, 0, 0);
        ui.text(heading, ui.truncate(heading, title, WIDTH - 48), 24, 39, ink, UI.ALIGN_LEFT);
        List<String> lines = reason == null ? ui.wrap(body, status, WIDTH - 100, 2) : reason;
        int visible = Math.min(MAX_LINES, lines.size());
        float firstY = 89 + extra / 2 - (visible - 1) * LINE / 2;
        if (reason != null) {
            ui.icon("\ue88e", 41, firstY, 32, primary);
            if (lines.size() > visible) {
                float length = visible * LINE;
                float thumb = Math.max(18, length * visible / lines.size());
                float y = firstY - LINE / 2 + (length - thumb) * firstLine / (lines.size() - visible);
                ui.rounded(WIDTH - 15, y, 3, thumb, 1.5F, Material.withAlpha(ink, 0.36F));
            }
        }
        for (int i = 0; i < visible; i++) {
            ui.text(body, lines.get(firstLine + i), 76, firstY + i * LINE, ink, UI.ALIGN_LEFT);
        }
        if (cancel || reason != null) {
            float x = (mouseX - left) / u, y = (mouseY - top) / u;
            float by = BUTTON_Y + extra;
            if (x >= BUTTON_X && x < BUTTON_X + BUTTON_W && y >= by && y < by + BUTTON_H) {
                ui.rounded(BUTTON_X, by, BUTTON_W, BUTTON_H, BUTTON_H / 2, Material.withAlpha(primary, 0.1F));
            }
            ui.text(action, UiLanguage.text(cancel ? "Cancel" : "Back"), BUTTON_X + BUTTON_W / 2,
                    by + BUTTON_H / 2, primary, UI.ALIGN_CENTER);
        }
        ui.pop();
        if (reason == null) {
            if (indicator == null) indicator = new M3ShapeMorphProgress();
            indicator.draw(ui, left + 41 * u, top + 89 * u, 31 * u, primary, 1.3F);
        }
        ui.alphaPop();
        ui.alphaPop();
    }
}
