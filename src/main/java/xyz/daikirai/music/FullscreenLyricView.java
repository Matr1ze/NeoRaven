package xyz.daikirai.music;

import java.text.BreakIterator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import xyz.daikirai.client.UiLanguage;
import xyz.daikirai.gui.onyx.material.Material;
import xyz.daikirai.gui.onyx.material.Theme;
import xyz.daikirai.gui.onyx.render.Anim;
import xyz.daikirai.gui.onyx.render.Ease;
import xyz.daikirai.gui.onyx.render.Spring;
import xyz.daikirai.gui.onyx.render.Typeface;
import xyz.daikirai.gui.onyx.render.UI;

/** Shared lyric animation. Each viewport owns its clock, line measurements and springs. */
final class FullscreenLyricView {
    private static final long ROW_DELAY_NANOS = 24_000_000L;
    private static final long MIN_INTERLUDE_MS = 4_800L;
    /** An MP3 seek may align to the sample frame immediately before the lyric timestamp. */
    private static final long CUE_TOLERANCE_MS = 24L;
    private static final int INK = 0xFFF9F6FF;

    private final Anim interlude = new Anim(0.0F);
    private final List<Row> rows = new ArrayList<>();
    private List<LyricLine> sheet = Collections.emptyList();
    private float measuredWidth;
    private float measuredScale;
    private float clarity;
    private int activeIndex = -1;
    private int focusIndex = -1;
    private long focusChangedAt;
    private boolean stagger;
    private int browseIndex;
    private long browseUntil;
    private long lastPosition = -1L;
    private int interludeBefore = -1;
    private long interludeStart;
    private long interludeEnd;
    private float anchor;
    private Song clockSong;
    private long clockSample;
    private long clockSampleAt;
    private long lyricClock;
    private final boolean compact;

    FullscreenLyricView() {
        this(false);
    }

    FullscreenLyricView(boolean compact) {
        this.compact = compact;
    }

    /** Interpolate between decoder frames. A stalled decoder can only advance the view by one frame. */
    long lyricPosition(Song song, long position, boolean advancing, long now) {
        if (clockSong != song || !advancing || position < clockSample || position - clockSample > 250L) {
            clockSong = song;
            lyricClock = position;
            clockSampleAt = now;
        }
        if (clockSample != position) {
            clockSample = position;
            clockSampleAt = now;
        }
        if (advancing) lyricClock = Math.max(lyricClock, position + Math.min(28L, (now - clockSampleAt) / 1_000_000L));
        return lyricClock;
    }

    void draw(UI ui, List<LyricLine> lines, long position, boolean hasTrack, boolean loading,
              float scale, boolean animated, boolean scrubbing, float x, float top, float w, float h,
              float mouseX, float mouseY, long now, float delta) {
        boolean rebuilt = prepare(lines, w - 32.0F, scale);
        anchor = top + h * (compact ? 0.5F : 0.29F);
        if (rows.isEmpty()) {
            activeIndex = focusIndex = -1;
            lastPosition = -1L;
            browseUntil = 0L;
            if (hasTrack) {
                String message = loading ? "Loading lyrics…" : "No lyrics available";
                ui.text(MusicTypeface.HEADLINE, UiLanguage.text(message), x + w / 2.0F, top + h * 0.46F,
                        0xFFC1BEC7, UI.ALIGN_CENTER);
            }
            return;
        }

        int current = lineAt(position);
        boolean jumped = lastPosition < 0L || position + 80L < lastPosition || position - lastPosition > 650L;
        if (rebuilt || jumped || scrubbing) browseUntil = 0L;
        boolean browsing = now < browseUntil;
        boolean inBreak = updateInterlude(current, position, !animated || rebuilt || scrubbing, delta);
        activeIndex = inBreak ? -1 : current;
        int reading = browsing ? browseIndex : inBreak ? current + 1 : Math.max(0, current);

        // Large seeks and previews place all lines immediately. Adjacent playback changes let the
        // new focus move first while the lines beneath it catch up one at a time.
        boolean snap = !animated || rebuilt || scrubbing || lastPosition < 0L
                || jumped && Math.abs(reading - focusIndex) > 3;
        lastPosition = position;
        if (snap || reading != focusIndex) {
            stagger = !snap && !jumped && !browsing && focusIndex >= 0 && reading == focusIndex + 1;
            focusIndex = reading;
            focusChangedAt = now;
        }

        boolean overLyrics = mouseX >= x && mouseX < x + w && mouseY >= top && mouseY < top + h;
        float focusRate = animated && !snap ? 1.0F - (float) Math.exp(-delta / 115.0F) : 1.0F;
        float clarityRate = animated && !snap ? 1.0F - (float) Math.exp(-delta / 125.0F) : 1.0F;
        clarity += ((overLyrics ? 1.0F : 0.0F) - clarity) * clarityRate;
        Row focus = rows.get(focusIndex);
        float shift = -focus.top;
        float reserved = 46.0F * scale * interlude.value();
        if (compact) {
            // Keep the sung line and its translation together. Pan exceptionally tall verses
            // through the viewport as they are sung, leaving room for the edge fade.
            float overflow = Math.max(0.0F, focus.height - (h - 76.0F));
            float offset = focus.height * 0.5F + overflow * (focus.line.progress(position) - 0.5F);
            shift -= offset * (1.0F - interlude.value()) + reserved * 0.45F;
        }

        for (int i = 0; i < rows.size(); i++) {
            Row row = rows.get(i);
            float targetFocus = i == activeIndex ? 1.0F : 0.0F;
            row.focus += (targetFocus - row.focus) * focusRate;
            if (snap) row.motion.set(shift);
            else {
                long staggerDelay = stagger ? Math.min(5, Math.max(0, i - focusIndex)) * ROW_DELAY_NANOS : 0L;
                if (now - focusChangedAt >= staggerDelay) row.motion.target(shift);
                row.motion.update(delta);
            }
            float gapSpace = interludeBefore >= 0 && i >= interludeBefore ? reserved : 0.0F;
            row.y = anchor + row.top + row.motion.value() + gapSpace - row.focus * 2.0F;
            row.zoom = animated ? 1.0F + row.focus * 0.042F : 1.0F;
        }

        int ink = compact ? Theme.scheme().onSurface : INK;
        ui.scissorPush(x, top, w, h);
        try {
            for (int i = 0; i < rows.size(); i++) {
                Row row = rows.get(i);
                float bottom = row.y + row.height * row.zoom;
                if (bottom < top || row.y >= top + h) continue;
                boolean hovered = overLyrics && mouseY >= row.y && mouseY < bottom;
                float hoverStrength = hovered ? 1.0F : 0.0F;
                row.hover += (hoverStrength - row.hover) * clarityRate;
                float distance = Math.abs(i - Math.max(0, current));
                float idle = Math.max(0.26F, 0.62F - 0.10F * distance);
                float opacity = idle + (1.0F - idle) * Math.max(row.focus, row.hover * 0.88F);
                float softness = Math.min(2.5F, 1.04F + distance * 0.32F) * scale
                        * (1.0F - row.focus) * (1.0F - clarity);
                if (compact) softness *= 0.65F;
                if (row.hover > 0.015F) {
                    float visible = edgeFade((row.y + bottom) / 2.0F, Math.min(row.height, 38.0F), top, top + h);
                    ui.rounded(x, row.y - 3.0F, w, bottom - row.y + 6.0F, 12.0F,
                            Material.withAlpha(INK, 0.14F * row.hover * visible));
                }
                drawRow(ui, row, x + 8.0F + row.focus * 2.0F, position, ink, opacity, softness,
                        i == activeIndex || i == current - 1 && row.focus > 0.08F, animated, top, top + h);
            }
            if (interludeBefore >= 0 && reserved > 0.2F) {
                float center = rows.get(interludeBefore).y - reserved * 0.55F;
                drawInterlude(ui, x + 11.0F, center, scale, position, animated, top, top + h, ink);
            }
        } finally {
            ui.scissorPop();
        }
    }

    void browse(int steps, long now) {
        if (rows.isEmpty()) return;
        int start = now < browseUntil ? browseIndex : Math.max(0, focusIndex);
        browseIndex = Math.max(0, Math.min(rows.size() - 1, start + steps));
        browseUntil = now + 3_500_000_000L;
    }

    void follow() {
        browseUntil = 0L;
    }

    long timeAt(float y, List<LyricLine> currentSheet) {
        if (sheet != currentSheet) return -1L;
        // Draw order matters while lines are moving toward a new reading position.
        for (int i = rows.size() - 1; i >= 0; i--) {
            Row row = rows.get(i);
            if (y >= row.y && y < row.y + row.height * row.zoom) return row.line.timeMs;
        }
        return -1L;
    }

    private int lineAt(long position) {
        int low = 0;
        int high = rows.size() - 1;
        while (low <= high) {
            int mid = (low + high) >>> 1;
            if (rows.get(mid).line.timeMs <= position + CUE_TOLERANCE_MS) low = mid + 1;
            else high = mid - 1;
        }
        return high;
    }

    private boolean updateInterlude(int current, long position, boolean snap, float delta) {
        int next = current + 1;
        long start = current < 0 ? 0L : rows.get(current).voiceEnd + 470L;
        long end = next < rows.size() ? rows.get(next).line.timeMs : 0L;
        boolean visible = end - start >= MIN_INTERLUDE_MS && position >= start && position < end;
        if (visible) {
            if (interludeBefore != next) {
                interlude.set(0.0F);
                interludeBefore = next;
            }
            interludeStart = start;
            interludeEnd = end;
        }
        if (snap) interlude.set(visible ? 1.0F : 0.0F);
        else interlude.to(visible ? 1.0F : 0.0F, visible ? 260.0F : 320.0F, Ease.STANDARD).update(delta);
        if (!visible && interlude.isDone()) interludeBefore = -1;
        return visible;
    }

    private boolean prepare(List<LyricLine> lines, float width, float scale) {
        if (sheet == lines && measuredWidth == width && measuredScale == scale) return false;
        sheet = lines;
        measuredWidth = width;
        measuredScale = scale;
        Typeface.Style mainStyle = MusicTypeface.style(33.0F * scale, 41.0F * scale, true);
        Typeface.Style translationStyle = compact ? MusicTypeface.style(21.0F * scale, 27.0F * scale, false)
                : MusicTypeface.style(16.0F * scale, 22.0F * scale, false);
        BreakIterator breaks = BreakIterator.getLineInstance(Locale.ROOT);
        rows.clear();
        interludeBefore = -1;
        interlude.set(0.0F);
        float top = 0.0F;
        for (LyricLine line : lines) {
            FullscreenLyricText.Line main = new FullscreenLyricText.Line(line.text, mainStyle,
                    line.words, line.sourceWordTimings);
            String subtitle = line.translation.isEmpty() ? line.romanisation : line.translation;
            FullscreenLyricText.Line sub = new FullscreenLyricText.Line(subtitle, translationStyle,
                    Collections.emptyList(), false);
            List<FullscreenLyricText.Run> primary = wrap(main, width, breaks);
            List<FullscreenLyricText.Run> secondary = wrap(sub, width, breaks);
            float height = Math.max(1, primary.size()) * mainStyle.lineHeight
                    + secondary.size() * translationStyle.lineHeight;
            long voiceEnd = line.endMs;
            if (line.sourceWordTimings) {
                voiceEnd = line.timeMs + 400L;
                for (LyricWord word : line.words) voiceEnd = Math.max(voiceEnd, word.endMs);
            }
            rows.add(new Row(line, primary, secondary, top, height, voiceEnd));
            top += height + (compact ? 16.0F : 26.0F) * scale;
        }
        return true;
    }

    private static List<FullscreenLyricText.Run> wrap(FullscreenLyricText.Line line, float width,
                                                        BreakIterator breaks) {
        String text = line.text;
        if (text.isEmpty()) return Collections.emptyList();
        List<FullscreenLyricText.Run> runs = new ArrayList<>();
        breaks.setText(text);
        int start = 0;
        while (start < text.length()) {
            if (Character.isWhitespace(text.charAt(start))) {
                start++;
                continue;
            }
            int end = start;
            for (int next = breaks.following(start); next != BreakIterator.DONE; next = breaks.next()) {
                if (line.width(start, trimEnd(text, start, next)) > width) break;
                end = next;
            }
            if (end == start) {
                // A long unbroken phrase must still make progress at narrow GUI scales.
                end += Character.charCount(text.codePointAt(end));
                while (end < text.length()) {
                    int next = end + Character.charCount(text.codePointAt(end));
                    if (line.width(start, next) > width) break;
                    end = next;
                }
            }
            runs.add(new FullscreenLyricText.Run(line, start, trimEnd(text, start, end)));
            start = end;
        }
        return runs;
    }

    private static int trimEnd(String text, int start, int end) {
        while (end > start && Character.isWhitespace(text.charAt(end - 1))) end--;
        return end;
    }

    private static void drawRow(UI ui, Row row, float x, long position, int ink, float opacity, float softness,
                                boolean highlight, boolean animated, float top, float bottom) {
        ui.push();
        try {
            ui.scale(row.zoom, x, row.y);
            float y = row.y;
            for (FullscreenLyricText.Run run : row.main) {
                float pitch = run.line.style.lineHeight;
                float center = y + pitch / 2.0F;
                run.draw(ui, x, center, ink, opacity * rowFade(row, center, pitch, top, bottom), softness,
                        position, highlight, animated);
                y += pitch;
            }
            for (FullscreenLyricText.Run run : row.subtitle) {
                float pitch = run.line.style.lineHeight;
                float center = y + pitch / 2.0F;
                run.draw(ui, x, center, ink, opacity * 0.77F * rowFade(row, center, pitch, top, bottom),
                        softness * 0.63F, position, false, animated);
                y += pitch;
            }
        } finally {
            ui.pop();
        }
    }

    private void drawInterlude(UI ui, float x, float y, float scale, long position,
                               boolean animated, float top, float bottom, int ink) {
        float opacity = interlude.value() * edgeFade(y, 14.0F * scale, top, bottom);
        float progress = Material.clamp((position - interludeStart) / (float) (interludeEnd - interludeStart), 0.0F, 1.0F);
        for (int i = 0; i < 3; i++) {
            float fill = FullscreenLyricText.smooth(progress * 3.0F - i);
            float wave = animated ? 0.5F + 0.5F * (float) Math.sin(position * 0.0055 - i * 1.7F) : 0.0F;
            ui.circle(x + i * 16.0F * scale, y - wave * 1.7F * scale,
                    (3.6F + wave * 0.9F) * scale, Material.withAlpha(ink, opacity * (0.24F + 0.56F * fill + 0.14F * wave)));
        }
    }

    private static float rowFade(Row row, float center, float height, float top, float bottom) {
        return edgeFade(row.y + (center - row.y) * row.zoom, height * row.zoom, top, bottom);
    }

    private static float edgeFade(float center, float height, float top, float bottom) {
        float margin = Math.min(center - top, bottom - center) - height * 0.5F;
        return FullscreenLyricText.smooth(margin / 38.0F);
    }

    private static final class Row {
        final LyricLine line;
        final List<FullscreenLyricText.Run> main;
        final List<FullscreenLyricText.Run> subtitle;
        final float top;
        final float height;
        final long voiceEnd;
        final Spring motion = new Spring(0.0F);
        float y;
        float focus;
        float hover;
        float zoom;

        Row(LyricLine line, List<FullscreenLyricText.Run> main, List<FullscreenLyricText.Run> subtitle,
            float top, float height, long voiceEnd) {
            this.line = line;
            this.main = main;
            this.subtitle = subtitle;
            this.top = top;
            this.height = height;
            this.voiceEnd = voiceEnd;
        }
    }
}
