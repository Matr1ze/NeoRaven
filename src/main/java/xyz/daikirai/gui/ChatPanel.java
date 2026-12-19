package xyz.daikirai.gui;

import net.minecraft.client.gui.ChatLine;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.util.IChatComponent;
import xyz.daikirai.gui.onyx.render.UI;
import xyz.daikirai.module.render.ChatModule;

import java.util.List;

/** The visible portion of Komorebi chat, with all positions measured from the bottom of the HUD. */
public final class ChatPanel {
    public static final int BOTTOM = 30;
    public static final float LEFT = 4.5F;
    private static final float TEXT_LEFT = LEFT + 5;
    private static final float TEXT_BOTTOM = -BOTTOM - 1.5F;
    private final SmoothScroll scroll = new SmoothScroll();
    private int recent, width, lineHeight;
    private long lastExpiry, slideStart, resizeStart;
    private float slide, height, fromHeight, targetHeight, offset;

    public void reset() {
        resetScroll();
        recent = 0;
        slide = height = fromHeight = targetHeight = 0;
    }

    public void resetScroll() { scroll.snap(0); }

    public void arrived(int count, int rowHeight, boolean readingHistory, long now) {
        if (count == 0) return;
        if (readingHistory) {
            scroll.snap(scroll.position() + count);
        } else {
            slide = slide * remaining(now - slideStart) + count * rowHeight;
            slideStart = now;
        }
        if (recent == 0) lastExpiry = now;
        recent += count;
    }

    private static float remaining(long elapsed) {
        return elapsed >= 500 ? 0 : (float) Math.pow(2, -elapsed / 50.0);
    }

    public void draw(ChatModule settings, FontRenderer font, List<ChatLine> lines, int panelWidth,
                     int screenHeight, boolean open, int scrollPos, long now) {
        width = panelWidth;
        lineHeight = font.FONT_HEIGHT;
        recent = Math.min(recent, Math.min(lines.size(), settings.height(false) / lineHeight));
        int interval = settings.disappearanceMs();
        if (recent > 0 && now - lastExpiry >= interval) {
            int expired = interval == 0 ? 1 : (int) Math.min(recent, (now - lastExpiry) / interval);
            recent -= expired;
            lastExpiry = interval == 0 ? now : lastExpiry + (long) expired * interval;
        }
        int rows = open ? lines.size() : recent;
        int limit = Math.min(settings.height(open), screenHeight - BOTTOM - 5);
        float next = rows == 0 ? 0 : Math.min(limit, rows * lineHeight + 7);
        height = targetHeight + (fromHeight - targetHeight) * remaining(now - resizeStart);
        if (next != targetHeight) {
            fromHeight = height;
            targetHeight = next;
            resizeStart = now;
        }
        if (height < 0.1F || lines.isEmpty()) return;

        float maxScroll = Math.max(0, lines.size() * lineHeight + 7 - height);
        float pixels = Math.min(maxScroll, scroll.update(open ? scrollPos : 0) * lineHeight);
        offset = pixels + slide * remaining(now - slideStart);
        float top = -BOTTOM - height;
        if (settings.background()) {
            UI.drawChatBackdrop(LEFT, top, width, height, Math.min(6, height / 5), 0x6E000000);
        }
        UI.pushVanillaClip(LEFT, top, LEFT + width, -BOTTOM);
        try {
            int first = Math.max(0, (int) ((offset - 1.5F) / lineHeight));
            for (int row = first; row < lines.size(); row++) {
                float y = TEXT_BOTTOM + offset - (row + 1) * lineHeight;
                if (y + lineHeight <= top) break;
                font.drawStringWithShadow(lines.get(row).getChatComponent().getFormattedText(), TEXT_LEFT, y, -1);
            }
            if (open && settings.background() && maxScroll > 0 && height > 10) {
                float track = height - 10;
                float thumb = Math.min(track, Math.max(2, track * track / (track + maxScroll)));
                int x = Math.round(LEFT + width - 5);
                int y = Math.round(top + 5 + (track - thumb) * (1 - pixels / maxScroll));
                Gui.drawRect(x, y, x + 1, y + Math.round(thumb), 0x3CFFFFFF);
            }
        } finally {
            UI.popVanillaClip();
        }
    }

    /** Use the rendered offsets, even mid-animation, for both vanilla hover and click events. */
    public IChatComponent hit(FontRenderer font, List<ChatLine> lines, float x, float y) {
        if (lineHeight == 0 || x < TEXT_LEFT || x >= LEFT + width || y < -BOTTOM - height || y >= -BOTTOM) return null;
        int row = (int) Math.ceil((TEXT_BOTTOM + offset - y) / lineHeight) - 1;
        if (row < 0 || row >= lines.size()) return null;
        float right = TEXT_LEFT;
        for (IChatComponent part : lines.get(row).getChatComponent()) {
            right += font.getStringWidth(part.getChatStyle().getFormattingCode() + part.getUnformattedTextForChat());
            if (x < right) return part;
        }
        return null;
    }
}
