package xyz.daikirai.gui.onyx.render;

import xyz.daikirai.client.FontPreference;

/**
 * The Material type scale used by the Onyx ClickGUI, ported from {@code theme.Util2} and
 * {@code render.font.Util}.
 *
 * <p>Onyx bundled Google Sans Flex at five optical sizes; the ClickGUI only ever used 9pt and
 * 24pt, so those are the two families shipped with this port. Weight and pixel size map exactly
 * to the original records.</p>
 *
 * <p>Two faces are bundled and the split is fixed: Latin comes from Google Sans Flex, Chinese from
 * MiSans. {@link FontPreference} only decides which of the two leads a run — see
 * {@link #font(boolean, float)}. {@link #google} and {@link #misans} pin one face regardless of that
 * preference, which is what the first-launch picker uses to show both at once.</p>
 */
public final class Typeface {

    private static final String ROOT = "/assets/onyx/font/ttf/googlesansflex_";
    private static final String ICONS_PATH = "/assets/onyx/font/ttf/materialicons-regular.ttf";
    /** The bundled CJK face: MiSans Medium, the same file the fallback and the music player use. */
    private static final String MISANS_PATH = "/assets/clickgui/font/misans-medium.ttf";

    /** Material Icons glyphs (16px reference size, drawn through {@link UI#icon}). */
    public static final TtfFont ICONS = TtfFont.load(ICONS_PATH, 16.0F);

    private static TtfFont regular9;
    private static TtfFont medium9;
    private static TtfFont regular24;
    private static TtfFont medium24;
    private static TtfFont misans24;

    /** Wallpaper clock: 24pt regular blown up to 42px (the atlas rasters at 96px, so it stays sharp). */
    public static final Style DISPLAY = new Style(24.0F, 42.0F, 48.0F, false);
    /** Android greeting: 24pt regular at 22px. */
    public static final Style HEADLINE_LARGE = new Style(24.0F, 22.0F, 28.0F, false);
    /** Heading / module name: 24pt medium at 14px with a 20px line box. */
    public static final Style HEADLINE = new Style(24.0F, 14.0F, 20.0F, true);
    /** Dialogue text: 24pt medium at 14px. */
    public static final Style TITLE = HEADLINE;
    /** Body text: 9pt regular at 12px, 16px line box. */
    public static final Style BODY = new Style(9.0F, 12.0F, 16.0F, false);
    /** Emphasised body text: 9pt medium at 12px. */
    public static final Style BODY_MEDIUM = new Style(9.0F, 12.0F, 16.0F, true);
    /** Labels (category names, card descriptions): 9pt medium at 11px. */
    public static final Style LABEL = new Style(9.0F, 11.0F, 16.0F, true);
    /** Tight labels (setting values): 9pt medium at 11px, 14px line box. */
    public static final Style LABEL_TIGHT = new Style(9.0F, 11.0F, 14.0F, true);
    /** Small captions: 9pt medium at 10px. */
    public static final Style CAPTION = new Style(9.0F, 10.0F, 12.0F, true);
    /** Micro text (badges): 9pt medium at 9px. */
    public static final Style MICRO = new Style(9.0F, 9.0F, 12.0F, true);
    /** Tiny text (numeric suffix): 9pt medium at 8px. */
    public static final Style TINY = new Style(9.0F, 8.0F, 10.0F, true);

    private static TtfFont fallback;
    private static boolean fallbackLoaded;

    /**
     * Adds an entry to the type scale for the screens that need sizes the ClickGUI never used
     * (the music player's lyric ramp). Same rasteriser and metrics as the fixed styles.
     */
    public static Style custom(float optical, float size, float lineHeight, boolean medium) {
        return new Style(optical, size, lineHeight, medium);
    }

    /**
     * An entry of the type scale pinned to one concrete face instead of a weight/optical pair.
     *
     * <p>Used by the music player, which draws everything in Microsoft YaHei: mixing Google Sans
     * with the CJK fallback inside one string shifted the two runs vertically, because each face
     * lays its glyphs out from its own em-box top.</p>
     */
    public static Style fromFont(TtfFont font, float size, float lineHeight) {
        return new Style(font, size, lineHeight);
    }

    /**
     * A style that keeps Google Sans for Latin but borrows another face for everything it cannot
     * draw, before falling back to the global CJK face.
     *
     * <p>The compact music card uses this: English stays Google Sans, while Chinese/Japanese
     * lyrics keep the player's own MiSans Medium instead of the heavier global fallback.</p>
     */
    public static Style mixed(float optical, float size, float lineHeight, boolean medium, TtfFont secondary) {
        return new Style(optical, size, lineHeight, medium, null, secondary);
    }

    /** Use the bundled MiSans face even when the device has no system CJK fonts. */
    public static synchronized TtfFont fallback() {
        if (!fallbackLoaded) {
            fallback = TtfFont.load("/assets/clickgui/font/misans-medium.ttf", 9.0F, 4.0F, 2048);
            fallbackLoaded = true;
        }
        return fallback;
    }

    private static TtfFont symbols;
    private static boolean symbolsLoaded;

    /**
     * System symbol fallback (Segoe UI Symbol on Windows). Google Sans Flex has no coverage for
     * dingbats used by server scoreboards (check marks / crosses), so those glyphs are borrowed
     * from a system font that does.
     */
    public static synchronized TtfFont symbols() {
        if (symbolsLoaded) {
            return symbols;
        }
        symbolsLoaded = true;
        String[] candidates = {
                "C:\\Windows\\Fonts\\seguisym.ttf",
                "C:\\Windows\\Fonts\\segoeui.ttf",
                "C:\\Windows\\Fonts\\arialuni.ttf",
                "/System/Library/Fonts/Apple Symbols.ttf",
                "/Library/Fonts/Arial Unicode.ttf"
        };
        for (String path : candidates) {
            java.io.File file = new java.io.File(path);
            if (!file.isFile()) {
                continue;
            }
            TtfFont loaded = TtfFont.loadFile(file, 9.0F);
            if (loaded != null && loaded.has('✔')) {
                symbols = loaded;
                break;
            }
        }
        return symbols;
    }

    /** Picks the first font that can actually render {@code c}. */
    static TtfFont runFont(TtfFont primary, char c) {
        if (c == ' ' || primary.has(c)) {
            return primary;
        }
        TtfFont cjk = fallback();
        if (cjk != null && cjk.has(c)) {
            return cjk;
        }
        TtfFont symbol = symbols();
        if (symbol != null && symbol.has(c)) {
            return symbol;
        }
        return primary;
    }

    private Typeface() {
    }

    /**
     * The face that leads a run of text, honouring {@link FontPreference}.
     *
     * <p>In {@code AUTO} this is Google Sans, and anything it cannot draw (Chinese) falls through to
     * MiSans via {@link #runFont}. In {@code MISANS} the lead face is MiSans itself, so Latin and
     * Chinese share one skeleton.</p>
     */
    private static TtfFont font(boolean medium, float optical) {
        if (FontPreference.current() == FontPreference.Face.MISANS) {
            return misansFace(optical > 16.0F);
        }
        return googleSans(medium, optical);
    }

    /**
     * Drops the cached faces so the next draw re-resolves them for a newly chosen
     * {@link FontPreference.Face}.
     *
     * <p>The shared MiSans CJK fallback survives on purpose: it is the same file in both modes, and
     * re-rasterising it would upload another 2048² atlas for nothing.</p>
     */
    public static synchronized void invalidate() {
        regular9 = null;
        medium9 = null;
        regular24 = null;
        medium24 = null;
        misans24 = null;
    }

    /**
     * The bundled Google Sans Flex face, ignoring {@link FontPreference}.
     *
     * <p>Public so a screen can show the Latin face even while the user runs the all-MiSans
     * option — the first-launch picker previews both.</p>
     */
    public static TtfFont googleSans(boolean medium, float optical) {
        if (optical > 16.0F) {
            if (medium) {
                if (medium24 == null) {
                    medium24 = TtfFont.load(ROOT + "24pt-medium.ttf", 24.0F);
                }
                return medium24;
            }
            if (regular24 == null) {
                regular24 = TtfFont.load(ROOT + "24pt-regular.ttf", 24.0F);
            }
            return regular24;
        }
        if (medium) {
            if (medium9 == null) {
                medium9 = TtfFont.load(ROOT + "9pt-medium.ttf", 9.0F);
            }
            return medium9;
        }
        if (regular9 == null) {
            regular9 = TtfFont.load(ROOT + "9pt-regular.ttf", 9.0F);
        }
        return regular9;
    }

    /** The bundled MiSans face for the 9pt optical sizes: the shared CJK instance. */
    public static TtfFont misansFace() {
        return misansFace(false);
    }

    /**
     * MiSans at the optical size the caller needs.
     *
     * <p>The small sizes reuse {@link #fallback()} instead of loading the 8 MB face again. Large
     * text gets its own 24pt instance with a 2048 atlas: CJK needs the explicit size or the packer
     * starts dropping glyphs once a screen shows a lot of distinct characters.</p>
     */
    private static TtfFont misansFace(boolean large) {
        if (!large) {
            TtfFont shared = fallback();
            return shared != null ? shared : TtfFont.load(MISANS_PATH, 9.0F);
        }
        if (misans24 == null) {
            misans24 = TtfFont.load(MISANS_PATH, 24.0F, 2.0F, 2048);
            if (misans24 == null) {
                misans24 = TtfFont.load(MISANS_PATH, 9.0F, 4.0F, 2048);
            }
        }
        return misans24;
    }

    /** A style pinned to Google Sans; Chinese inside it still falls back to MiSans. */
    public static Style google(float size, float lineHeight, boolean medium) {
        return fromFont(googleSans(medium, medium ? 24.0F : 9.0F), size, lineHeight);
    }

    /** High-resolution, regular Google Sans for large numeric readouts. */
    public static Style googleDisplay(float size, float lineHeight) {
        return fromFont(DisplayFace.FONT, size, lineHeight);
    }

    private static final class DisplayFace {
        private static final TtfFont FONT = load();

        private static TtfFont load() {
            TtfFont font = TtfFont.load(ROOT + "24pt-regular.ttf", 48.0F, 4.0F, 1024);
            return font == null ? googleSans(false, 24.0F) : font;
        }
    }

    /** A style pinned to MiSans, for Chinese copy that must stay MiSans in every mode. */
    public static Style misans(float size, float lineHeight) {
        // Same optical split as font(): rasterising the 9pt face up to 22px would blur the strokes.
        return fromFont(misansFace(size > 16.0F), size, lineHeight);
    }

    /** One entry of the type scale (Onyx's {@code OpticalWeightRecord}). */
    public static final class Style {
        private final float optical;
        private final float size;
        public final float lineHeight;
        private final boolean medium;
        private final TtfFont explicit;
        private final TtfFont secondary;

        private Style(float optical, float size, float lineHeight, boolean medium) {
            this(optical, size, lineHeight, medium, null, null);
        }

        private Style(TtfFont explicit, float size, float lineHeight) {
            this(0.0F, size, lineHeight, false, explicit, null);
        }

        private Style(float optical, float size, float lineHeight, boolean medium, TtfFont explicit) {
            this(optical, size, lineHeight, medium, explicit, null);
        }

        private Style(float optical, float size, float lineHeight, boolean medium, TtfFont explicit,
                      TtfFont secondary) {
            this.optical = optical;
            this.size = size;
            this.lineHeight = lineHeight;
            this.medium = medium;
            this.explicit = explicit;
            this.secondary = secondary;
        }

        public TtfFont font() {
            return explicit != null ? explicit : Typeface.font(medium, optical);
        }

        /** Resolves a glyph with the same fallback order as the style's regular text draw. */
        public TtfFont fontFor(char character) {
            return run(font(), character);
        }

        /** The face used for one character: primary, then this style's own second face, then the global fallbacks. */
        private TtfFont run(TtfFont primary, char c) {
            if (c == ' ' || primary.has(c)) {
                return primary;
            }
            if (secondary != null && secondary.has(c)) {
                return secondary;
            }
            return Typeface.runFont(primary, c);
        }

        /** Matrix scale from the rasterised optical size to the requested pixel size. */
        public float scale() {
            return size / font().size();
        }

        public float width(String text) {
            if (text == null || text.isEmpty()) {
                return 0.0F;
            }
            TtfFont primary = font();
            float total = 0.0F;
            int i = 0;
            while (i < text.length()) {
                TtfFont run = run(primary, text.charAt(i));
                int j = i;
                while (j < text.length() && run(primary, text.charAt(j)) == run) {
                    j++;
                }
                total += run.width(text.substring(i, j)) * (primary.size() / run.size());
                i = j;
            }
            return total * scale();
        }

        /**
         * Draws at the current origin, switching to the CJK or symbol fallback for unsupported
         * glyphs. Each fallback run is scaled relative to the primary raster so mixed text keeps
         * the requested pixel size (the ambient matrix was already scaled by {@link #scale()}).
         */
        public void draw(String text, int color) {
            TtfFont primary = font();
            float x = 0.0F;
            int i = 0;
            while (i < text.length()) {
                TtfFont run = run(primary, text.charAt(i));
                int j = i;
                while (j < text.length() && run(primary, text.charAt(j)) == run) {
                    j++;
                }
                String part = text.substring(i, j);
                float relative = primary.size() / run.size();
                net.minecraft.client.renderer.GlStateManager.pushMatrix();
                net.minecraft.client.renderer.GlStateManager.translate(x, 0.0F, 0.0F);
                if (relative != 1.0F) {
                    net.minecraft.client.renderer.GlStateManager.scale(relative, relative, 1.0F);
                }
                // The run matrix scales glyphs, but the line's baseline belongs to the primary face.
                run.draw(part, color, TtfFont.DRAW_BASELINE / relative);
                net.minecraft.client.renderer.GlStateManager.popMatrix();
                x += run.width(part) * relative;
                i = j;
            }
        }

        /** Digit-only Gaussian draw; the ordinary font path is unchanged. */
        public void drawBlurredDigit(char digit, int color, float sigma) {
            font().drawBlurredDigit(digit, color, sigma);
        }

        public float ascent() {
            return font().ascent() * scale();
        }

        public float descent() {
            return font().descent() * scale();
        }

        public float height() {
            return ascent() + descent();
        }

        public float size() {
            return size;
        }

        /** Whether every character can be rendered (primary, CJK fallback or symbol fallback). */
        public boolean supports(String text) {
            if (text == null || text.isEmpty()) {
                return true;
            }
            TtfFont primary = font();
            for (int i = 0; i < text.length(); i++) {
                char c = text.charAt(i);
                if (c == ' ') {
                    continue;
                }
                if (run(primary, c).has(c)) {
                    continue;
                }
                return false;
            }
            return true;
        }
    }
}
