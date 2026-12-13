package xyz.daikirai.gui.onyx.hud;

import xyz.daikirai.client.UiLanguage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.input.Mouse;
import xyz.daikirai.gui.onyx.material.Material;
import xyz.daikirai.gui.onyx.material.Scheme;
import xyz.daikirai.gui.onyx.material.Theme;
import xyz.daikirai.gui.onyx.render.Anim;
import xyz.daikirai.gui.onyx.render.Blur;
import xyz.daikirai.gui.onyx.render.Ease;
import xyz.daikirai.gui.onyx.render.Typeface;
import xyz.daikirai.gui.onyx.render.HudTransition;
import xyz.daikirai.gui.onyx.render.UI;
import xyz.daikirai.module.InfoSuffix;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.render.ArrayListModule;
import xyz.daikirai.module.render.SilenceFixModule;
import xyz.daikirai.module.setting.Setting;
import xyz.daikirai.module.setting.SliderSetting;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Material 3 Expressive module list, ported from OpenOnyx's {@code StyleModule} ("Array List").
 *
 * <p>Onyx drew one compact row per enabled module: an accent bar on the outer edge of the list, a
 * right-aligned name with the module's mode as a trailing suffix, and four ways of settling the
 * rows in (slide, fade, slide + fade, scale). The row colours could follow the theme, a static
 * colour, a two-colour gradient, a pulse, a rainbow or the module's category. This port keeps the
 * layout, all three row styles (accent bar / pills / text), the four animations, all six colour
 * modes and the category filter.</p>
 *
 * <p>Added relative to Onyx: the same scale slider, percentage position + "Edit position" screen
 * and chat dragging the other ported cards have, and the frosted-glass backdrop is now a toggle
 * that uses the shared {@link Blur} pipeline (Onyx called it "Blur" and required the ClickGUI's
 * frosted glass; the material here matches the keybind and scoreboard cards).</p>
 */
public final class ArrayListHud {

    public static final int STYLE_ACCENT_BAR = 0;
    public static final int STYLE_PILLS = 1;
    public static final int STYLE_TEXT = 2;

    private static final float ROW_H = 16.0F;
    private static final float MOON_ROW_H = 13.0F;
    private static final Typeface.Style MOON_NAME = Typeface.BODY_MEDIUM;
    private static final Typeface.Style MOON_SUFFIX = Typeface.CAPTION;
    private static final float BAR = 2.0F;
    private static final float PAD = 6.0F;
    private static final float PILL_RADIUS = 8.0F;
    private static final float BLOCK_RADIUS = 6.0F;
    /** "Rows" backdrop: the same frosted surface the other HUD cards use, but hugging each row. */
    private static final float STRIPE_PAD = 3.0F;
    private static final float MAX_NAME = 140.0F;
    private static final float SUFFIX_GAP = 4.0F;
    private static final float BLUR_COVERAGE = 0.55F;
    private static final float SLIDE = 14.0F;
    private static final float ENTER_MS = 250.0F;
    private static final float MOVE_MS = 100.0F;
    /** Soft drop shadow for text drawn straight over the world (no background behind it). */
    private static final int TEXT_SHADOW = 0x73000000;

    private final UI ui = new UI();
    private final Anim visible = new Anim(0.0F);
    private final Anim cardWidth = new Anim(60.0F);
    private final Anim cardHeight = new Anim(ROW_H);
    private final Map<Module, Row> rows = new IdentityHashMap<Module, Row>();
    private final List<Module> order = new ArrayList<Module>();

    private long lastFrame;
    private float x;
    private float y;
    private float w = 60.0F;
    private float h = ROW_H;

    private boolean dragging;
    private float dragOffsetX;
    private float dragOffsetY;

    private final HudTransition transition = new HudTransition();
    private boolean moonMode;

    /** Draws (and updates) the list; {@code preview} keeps it visible for the position editor. */
    public void render(ArrayListModule module, boolean preview) {
        if (module == null) return;
        if (moonMode != module.isMoon()) {
            reset();
            moonMode = module.isMoon();
        }
        if (preview) drawHud(module, true);
        else transition.render(module.isEnabled(), () -> drawHud(module, false));
    }

    private void drawHud(ArrayListModule module, boolean preview) {
        float delta = tick();
        Minecraft mc = Minecraft.getMinecraft();
        boolean chatOpen = mc.currentScreen instanceof GuiChat;
        refresh(module, delta);

        boolean active = !order.isEmpty();
        visible.to(active ? 1.0F : 0.0F, active ? 260.0F : 180.0F,
                active ? Ease.EMPHASIZED : Ease.DECELERATE);
        visible.update(delta);
        float fade = visible.value();
        if (fade <= 0.002F) {
            if (!preview) {
                return;
            }
            fade = 1.0F;
        }

        Scheme scheme = Theme.scheme();
        ScaledResolution resolution = new ScaledResolution(mc);
        int style = module.style();
        float rowHeight = moonMode ? MOON_ROW_H : ROW_H;
        float rowH = rowHeight + module.rowSpacing();
        boolean rowStripes = style == STYLE_ACCENT_BAR && module.background() && module.backgroundStyle() == 1;
        float inset;
        if (moonMode) {
            inset = (float) module.moon.padding.getInput();
        } else if (style == STYLE_PILLS) {
            inset = PAD;
        } else if (rowStripes) {
            // The stripe layout hugs the text: only the bar plus a couple of pixels of padding.
            inset = BAR + STRIPE_PAD;
        } else {
            inset = style == STYLE_ACCENT_BAR ? BAR + PAD : PAD;
        }

        float textMax = 0.0F;
        for (Module entry : order) {
            textMax = Math.max(textMax, rows.get(entry).textWidth);
        }
        float targetWidth = textMax + inset * 2.0F;
        float targetHeight = order.size() * rowH - (moonMode && moonStepped(module) ? 0.0F : module.rowSpacing());
        cardWidth.to(targetWidth, 300.0F, Ease.EMPHASIZED_DECELERATE);
        cardHeight.to(targetHeight, 300.0F, Ease.EMPHASIZED_DECELERATE);
        cardWidth.update(delta);
        cardHeight.update(delta);

        float base = module.scale();
        float scale = base * (0.94F + 0.06F * fade);
        float layoutWidth = cardWidth.value();
        float layoutHeight = Math.max(cardHeight.value(), rowHeight);
        this.w = layoutWidth * base;
        this.h = layoutHeight * base;

        // 0% and 100% sit exactly on the screen edges: the list is the one HUD element users line up
        // against the border, and a hard margin made "flush right" impossible to reach (the old
        // MARGIN = 10 / EDGE = 20 pair left a 10-unit gap at both ends that read as ~1 cm).
        float maxX = Math.max(0.0F, resolution.getScaledWidth() - w);
        float maxY = Math.max(0.0F, resolution.getScaledHeight() - h);
        this.x = maxX * (Material.clamp(module.positionX(), 0.0F, 100.0F) / 100.0F);
        this.y = maxY * (Material.clamp(module.positionY(), 0.0F, 100.0F) / 100.0F);

        if (!preview) {
            handleDrag(module, mc, resolution, chatOpen);
        }

        boolean rightAnchored = module.positionX() > 50.0F;
        boolean frost = Theme.frost() && (moonMode
                ? module.moon.background.isToggled() && module.moon.blur.isToggled()
                        && module.moon.backgroundOpacity.getInput() > 0.0D
                : module.background() && style != STYLE_TEXT
                        && (module.blur() || Theme.hudDispersion() && module.dispersionBlur()));
        try {
            if (!preview) {
                GlStateManager.pushMatrix();
                mc.entityRenderer.setupOverlayRendering();
            }
            if (frost && fade > 0.01F) {
                Blur.prepare();
            }
            ui.begin();
            ui.alphaPush(fade);
            ui.push();
            ui.translate(x, y);
            ui.scale(scale, 0.0F, 0.0F);

            if (moonMode) {
                if (moonStepped(module)) {
                    drawMoonSteps(module, scheme, inset, layoutWidth, rightAnchored, frost);
                } else {
                    boolean separateBackdrops = frost && Theme.hudDispersion();
                    if (separateBackdrops) {
                        drawMoonRows(module, scheme, inset, layoutWidth, rightAnchored, frost, true, true);
                    }
                    drawMoonRows(module, scheme, inset, layoutWidth, rightAnchored, frost, !separateBackdrops, false);
                }
            } else {
                drawList(module, scheme, style, inset, layoutWidth, layoutHeight, rightAnchored, frost);
            }

            ui.pop();
            ui.alphaPop();
        } finally {
            ui.end();
            if (!preview) {
                GlStateManager.popMatrix();
            }
            restoreHudState();
        }
    }

    // ------------------------------------------------------------------ //
    // Content
    // ------------------------------------------------------------------ //

    private void refresh(ArrayListModule module, float delta) {
        order.clear();
        Module pinned = null;
        float speed = Math.max(0.25F, module.animationSpeed());
        Typeface.Style nameFont = moonMode ? MOON_NAME : Typeface.HEADLINE;
        Typeface.Style suffixFont = moonMode ? moonSuffixFont(module) : Typeface.BODY;
        int suffixStyle = moonMode ? (int) module.moon.suffixStyle.getInput() : (module.suffix() ? 0 : 3);
        boolean lowercase = moonMode ? module.moon.lowercase.isToggled() : module.lowercase();
        for (Module candidate : ModuleManager.modules) {
            boolean pin = candidate instanceof SilenceFixModule;
            if (!candidate.isEnabled() || (!pin && !module.includes(candidate))) {
                continue;
            }
            Row row = rows.get(candidate);
            if (row == null) {
                row = new Row(candidate);
                rows.put(candidate, row);
            }
            String base = pin ? SilenceFixModule.ARRAY_LIST_LABEL : UiLanguage.moduleName(candidate);
            if (base == null) {
                continue;
            }
            if (moonMode && lowercase && !pin) base = base.toLowerCase(Locale.ROOT);
            row.name = pin ? base : ui.truncate(nameFont, base, MAX_NAME);
            String suffix = !pin && suffixStyle != 3 ? UiLanguage.text(suffix(candidate)) : null;
            if (suffix != null && lowercase) {
                suffix = suffix.toLowerCase(Locale.ROOT);
            }
            if (suffix != null && !suffix.isEmpty()) {
                if (suffixStyle == 1) suffix = "– " + suffix;
                if (suffixStyle == 2) suffix = "(" + suffix + ")";
                row.suffix = suffix;
            } else {
                row.suffix = null;
            }
            row.textWidth = nameFont.width(row.name)
                    + (row.suffix == null ? 0.0F : SUFFIX_GAP + suffixFont.width(row.suffix));
            row.visible.to(1.0F, ENTER_MS / speed, Ease.EMPHASIZED_DECELERATE);
            if (pin) {
                pinned = candidate;
            } else {
                order.add(candidate);
            }
        }

        for (Module candidate : new ArrayList<Module>(rows.keySet())) {
            if (candidate != pinned && !order.contains(candidate)) {
                rows.remove(candidate);
            }
        }

        sort(module);
        float rowH = (moonMode ? MOON_ROW_H : ROW_H) + module.rowSpacing();
        for (int i = 0; i < order.size(); i++) {
            Row row = rows.get(order.get(i));
            row.offset.to(i * rowH, MOVE_MS / speed, Ease.DECELERATE);
        }
        if (pinned != null) {
            order.add(0, pinned);
        }
        for (Row row : rows.values()) {
            row.visible.update(delta);
            row.offset.update(delta);
        }
    }

    private void sort(ArrayListModule module) {
        int mode = moonMode ? 0 : module.sortMode();
        if (mode == 1) {
            order.sort((a, b) -> Float.compare(rows.get(a).textWidth, rows.get(b).textWidth));
        } else if (mode == 2) {
            order.sort((a, b) -> a.getName().compareToIgnoreCase(b.getName()));
        } else {
            order.sort((a, b) -> Float.compare(rows.get(b).textWidth, rows.get(a).textWidth));
        }
    }

    /** The module's own mode string, falling back to its first mode setting like Onyx did. */
    private static String suffix(Module module) {
        String info = InfoSuffix.get(module);
        if (info != null && !info.isEmpty()) {
            return info;
        }
        for (Setting setting : module.getSettings()) {
            if (setting instanceof SliderSetting && ((SliderSetting) setting).isMode()) {
                return ((SliderSetting) setting).getDisplay(false);
            }
        }
        return null;
    }

    // ------------------------------------------------------------------ //
    // Drawing
    // ------------------------------------------------------------------ //

    private static boolean moonStepped(ArrayListModule module) {
        return module.moon.backgroundShape.getInput() == 0;
    }

    private static Typeface.Style moonSuffixFont(ArrayListModule module) {
        return moonStepped(module) ? MOON_NAME : MOON_SUFFIX;
    }

    private void drawMoonRows(ArrayListModule module, Scheme scheme, float inset,
                              float layoutWidth, boolean rightAnchored, boolean frost,
                              boolean drawBackgrounds, boolean backgroundOnly) {
        ArrayListModule.MoonSettings moon = module.moon;
        int sidebar = (int) moon.sidebar.getInput();
        float thickness = (float) moon.sidebarWidth.getInput();
        float radius = (float) moon.cornerRadius.getInput();
        float opacity = (float) moon.backgroundOpacity.getInput() / 100.0F;
        float pinnedHeight = !order.isEmpty() && order.get(0) instanceof SilenceFixModule
                ? MOON_ROW_H + module.rowSpacing() : 0.0F;
        double colorClock = System.nanoTime() / 1.0E9D * moon.colorSpeed.getInput();
        for (int i = 0; i < order.size(); i++) {
            Row row = rows.get(order.get(i));
            float alpha = row.visible.value();
            if (alpha <= 0.004F) continue;
            float top = row.offset.value() + (i == 0 ? 0.0F : pinnedHeight);
            float width = row.textWidth + inset * 2.0F;
            float left = rightAnchored ? layoutWidth - width : 0.0F;
            float center = top + MOON_ROW_H / 2.0F;
            int ink = moonColor(moon, row, i, colorClock);
            int marker = moon.sidebarSync.isToggled() ? ink : moon.sidebarColor.color();

            ui.alphaPush(alpha);
            ui.push();
            try {
                ui.translate((rightAnchored ? SLIDE : -SLIDE) * (1.0F - alpha), 0);
                if (drawBackgrounds && moon.background.isToggled()) {
                    int fill = Material.withAlpha(mix(moon.backgroundColor.color(), ink, 0.12F), opacity);
                    if (!(frost && (ui.hudDispersion(left, top, width, MOON_ROW_H, radius, fill)
                            || ui.hudFrost(left, top, width, MOON_ROW_H, radius, fill, BLUR_COVERAGE)))) {
                        ui.rounded(left, top, width, MOON_ROW_H, radius, fill);
                    }
                }
                if (backgroundOnly) continue;
                if (sidebar == 3) {
                    ui.outline(left, top, width, MOON_ROW_H, radius, thickness, marker);
                } else if (sidebar != 0) {
                    float edge = sidebar == 1 ? left + width - thickness : left;
                    ui.rounded(edge, top + 2.5F, thickness, MOON_ROW_H - 5.0F, thickness / 2.0F, marker);
                }
                drawMoonLabel(module, scheme, row, left + inset, center, ink);
            } finally {
                ui.pop();
                ui.alphaPop();
            }
        }
    }

    private void drawMoonSteps(ArrayListModule module, Scheme scheme, float inset,
                               float layoutWidth, boolean rightAnchored, boolean frost) {
        ArrayListModule.MoonSettings moon = module.moon;
        int count = order.size();
        int sidebar = (int) moon.sidebar.getInput();
        float thickness = (float) moon.sidebarWidth.getInput();
        float radius = (float) moon.cornerRadius.getInput();
        float opacity = (float) moon.backgroundOpacity.getInput() / 100.0F;
        float rowHeight = MOON_ROW_H + module.rowSpacing();
        float anchor = rightAnchored ? layoutWidth : 0.0F;
        boolean alignedBar = sidebar == (rightAnchored ? 1 : 2);
        double clock = System.nanoTime() / 1.0E9D * moon.colorSpeed.getInput();
        int fill = Material.withAlpha(moon.backgroundColor.color(), opacity);

        float[] widths = new float[count];
        int[] inks = new int[count];
        for (int i = 0; i < count; i++) {
            Row row = rows.get(order.get(i));
            widths[i] = row.textWidth + inset * 2.0F;
            inks[i] = moonColor(moon, row, i, clock);
        }

        for (int i = 0; i < count; i++) {
            float width = widths[i];
            float top = i * rowHeight;
            float height = (i + 1) * rowHeight - top;
            float left = rightAnchored ? anchor - width : anchor;
            int marker = moon.sidebarSync.isToggled() ? inks[i] : moon.sidebarColor.color();
            if (moon.background.isToggled()) {
                float previous = i == 0 ? 0.0F : widths[i - 1];
                float next = i + 1 == count ? 0.0F : widths[i + 1];
                ui.steppedRow(anchor, top, height, width, previous, next, radius, rightAnchored,
                        fill, frost, BLUR_COVERAGE, count * rowHeight);
            }
            if (alignedBar) {
                float edge = rightAnchored ? anchor - thickness : anchor;
                ui.roundedCorners(edge, top, thickness, height, 0, 0, 0, 0, marker,
                        i > 0, i + 1 < count);
            } else if (sidebar == 3) {
                ui.outline(left, top, width, height, radius, thickness, marker);
            } else if (sidebar != 0) {
                float edge = sidebar == 1 ? left + width - thickness : left;
                ui.rounded(edge, top + 2.5F, thickness, height - 5.0F, thickness / 2.0F, marker);
            }
        }

        for (int i = 0; i < count; i++) {
            Row row = rows.get(order.get(i));
            float alpha = row.visible.value();
            float left = rightAnchored ? anchor - widths[i] : anchor;
            // Reveal the label toward its settled position without moving the shared border.
            float offset = (rightAnchored ? SLIDE : -SLIDE) * (1.0F - alpha);
            ui.alphaPush(alpha);
            drawMoonLabel(module, scheme, row, left + inset + offset, (i + 0.5F) * rowHeight, inks[i]);
            ui.alphaPop();
        }
    }

    private void drawMoonLabel(ArrayListModule module, Scheme scheme, Row row, float x, float y, int ink) {
        boolean shadow = module.moon.shadow.isToggled();
        drawMoonText(MOON_NAME, row.name, x, y, ink, shadow);
        if (row.suffix != null) {
            drawMoonText(moonSuffixFont(module), row.suffix, x + MOON_NAME.width(row.name) + SUFFIX_GAP, y,
                    Material.withAlpha(scheme.onSurface, 0.79F), shadow);
        }
    }

    private void drawMoonText(Typeface.Style font, String text, float x, float y, int color, boolean shadow) {
        if (shadow) ui.text(font, text, x + 0.6F, y + 0.6F, TEXT_SHADOW, UI.ALIGN_LEFT);
        ui.text(font, text, x, y, color, UI.ALIGN_LEFT);
    }

    private int moonColor(ArrayListModule.MoonSettings moon, Row row, int index, double clock) {
        int primary = moon.color.color();
        float phase = (float) (0.5 + 0.5 * Math.sin(clock * 2.0 + index * 0.48));
        switch ((int) moon.colors.getInput()) {
            case 1: return mix(primary, moon.secondColor.color(), phase);
            case 2: return mix(primary, 0xFF252533, phase * 0.55F);
            case 3: return java.awt.Color.HSBtoRGB((float) ((clock * 0.15 + index * 0.045) % 1.0), 0.57F, 1.0F);
            case 4: return categoryColor(row);
            default: return primary;
        }
    }

    private void drawList(ArrayListModule module, Scheme scheme, int style, float inset,
                          float layoutWidth, float layoutHeight, boolean rightAnchored,
                          boolean frost) {
        boolean background = module.background() && style != STYLE_TEXT;
        boolean blurred = frost && module.blur() && Blur.ready();
        // "Rows" gives every row its own block that hugs its own text, so short rows no longer sit
        // on a slab that is as wide as the longest module name.
        boolean rowBlocks = background && style == STYLE_ACCENT_BAR && module.backgroundStyle() == 1;
        UI.Dispersion dispersion = frost && Theme.hudDispersion() && module.dispersionBlur() && ui.dispersionReady()
                ? new UI.Dispersion(layoutHeight, module.dispersionStrength(),
                        module.firstColor().color(), module.secondColor().color(),
                        rowBlocks && module.rowSpacing() == 0.0F ? settledRowWidths(inset) : null, rightAnchored)
                : null;

        if (background && style == STYLE_ACCENT_BAR && !rowBlocks) {
            drawBackdrop(scheme, 0.0F, 0.0F, layoutWidth, layoutHeight, 0.0F, BLOCK_RADIUS,
                    0.55F, blurred, dispersion, false, false);
        }

        boolean separateBackdrops = dispersion != null && (rowBlocks || style == STYLE_PILLS);
        if (separateBackdrops) {
            // Wider halos can reach the previous row. Draw them all before painting the labels.
            drawRows(module, scheme, style, inset, layoutWidth, rightAnchored, background,
                    rowBlocks, blurred, dispersion, true);
        }
        drawRows(module, scheme, style, inset, layoutWidth, rightAnchored, background,
                rowBlocks, blurred, separateBackdrops ? dispersion : null, false);
    }

    private float[] settledRowWidths(float inset) {
        int count = order.size();
        if (count < 2) {
            return null;
        }
        // Moving or fading rows are individual surfaces until their shared edges line up.
        for (Module entry : order) {
            Row row = rows.get(entry);
            if (!row.offset.isDone() || !row.visible.isDone()) {
                return null;
            }
        }
        float[] widths = new float[count];
        for (int i = 0; i < count; i++) {
            widths[i] = rows.get(order.get(i)).textWidth + inset * 2.0F;
        }
        return widths;
    }

    private void drawRows(ArrayListModule module, Scheme scheme, int style, float inset,
                          float layoutWidth, boolean rightAnchored, boolean background,
                          boolean rowBlocks, boolean blurred, UI.Dispersion dispersion,
                          boolean backdropOnly) {
        boolean drawBackdrops = dispersion == null || backdropOnly;
        boolean joinRows = module.rowSpacing() == 0.0F;
        boolean shadowText = module.textShadow() && !background;
        int count = order.size();
        float pinnedHeight = count > 0 && order.get(0) instanceof SilenceFixModule
                ? ROW_H + module.rowSpacing() : 0.0F;
        for (int i = 0; i < count; i++) {
            Row row = rows.get(order.get(i));
            float alpha = Material.clamp(row.visible.value(), 0.0F, 1.0F);
            if (alpha <= 0.004F) {
                continue;
            }
            float top = row.offset.value() + (i == 0 ? 0.0F : pinnedHeight);
            float rowWidth = row.textWidth + inset * 2.0F;
            float left = rightAnchored ? layoutWidth - rowWidth : 0.0F;
            float centerY = top + ROW_H / 2.0F;

            ui.alphaPush(alpha);
            ui.push();
            int animation = module.animation();
            if (animation == 0 || animation == 2) {
                ui.translate(rightAnchored ? (1.0F - alpha) * SLIDE : -(1.0F - alpha) * SLIDE, 0.0F);
            }
            if (animation == 3) {
                float pivotX = rightAnchored ? layoutWidth : 0.0F;
                ui.scale(0.9F + 0.1F * alpha, pivotX, centerY);
            }

            boolean joinTop = joinRows && i > 0;
            boolean joinBottom = joinRows && i < count - 1;
            if (drawBackdrops && rowBlocks) {
                float bottomRadius = i == count - 1 ? BLOCK_RADIUS : 0.0F;
                if (dispersion != null) {
                    ui.dispersionGlass(left, top, rowWidth, ROW_H, 0.0F, bottomRadius, dispersion, i);
                } else {
                    drawBackdrop(scheme, left, top, rowWidth, ROW_H, 0.0F, bottomRadius,
                            0.55F, blurred, null, joinTop, joinBottom);
                }
            } else if (drawBackdrops && background && style == STYLE_PILLS) {
                drawBackdrop(scheme, left, top, rowWidth, ROW_H, PILL_RADIUS, PILL_RADIUS,
                        0.72F, blurred, dispersion, false, false);
            }
            if (backdropOnly) {
                ui.pop();
                ui.alphaPop();
                continue;
            }

            int accent = accentColor(module, scheme, row, i, count);
            int nameColor = Theme.hudText(accent, style == STYLE_ACCENT_BAR ? scheme.onSurface : accent);
            int suffixColor = Material.withAlpha(
                    Theme.hudText(accent, style == STYLE_TEXT ? accent : scheme.onSurface),
                    style == STYLE_TEXT ? 1.0F : 0.72F);

            if (background && style == STYLE_PILLS) {
                if (dispersion == null) {
                    ui.rounded(left, top, rowWidth, ROW_H, PILL_RADIUS, Material.withAlpha(accent, 0.22F));
                }
                if (module.outline()) {
                    ui.outline(left, top, rowWidth, ROW_H, PILL_RADIUS, 1.0F, Material.withAlpha(accent, 0.5F));
                }
            }

            if (background && style == STYLE_ACCENT_BAR) {
                float barX = rightAnchored ? layoutWidth - BAR : 0.0F;
                // Keep the card's last bar inside its rounded bottom corner.
                float bottomInset = !rowBlocks && i == count - 1 ? 3.0F : 0.0F;
                ui.roundedCorners(barX, top, BAR, ROW_H - bottomInset,
                        0.0F, 0.0F, 0.0F, 0.0F, accent, joinTop, joinBottom);
            }

            float textRight = layoutWidth - inset;
            float textLeft = inset;
            if (rightAnchored) {
                float cursor = textRight;
                if (row.suffix != null) {
                    if (shadowText) {
                        ui.text(Typeface.BODY, row.suffix, cursor + 1.0F, centerY + 1.0F, shadow(), UI.ALIGN_RIGHT);
                    }
                    ui.text(Typeface.BODY, row.suffix, cursor, centerY, suffixColor, UI.ALIGN_RIGHT);
                    cursor -= Typeface.BODY.width(row.suffix) + SUFFIX_GAP;
                }
                if (shadowText) {
                    ui.text(Typeface.HEADLINE, row.name, cursor + 1.0F, centerY + 1.0F, shadow(), UI.ALIGN_RIGHT);
                }
                ui.text(Typeface.HEADLINE, row.name, cursor, centerY, nameColor, UI.ALIGN_RIGHT);
            } else {
                float cursor = textLeft;
                if (shadowText) {
                    ui.text(Typeface.HEADLINE, row.name, cursor + 1.0F, centerY + 1.0F, shadow(), UI.ALIGN_LEFT);
                }
                ui.text(Typeface.HEADLINE, row.name, cursor, centerY, nameColor, UI.ALIGN_LEFT);
                cursor += Typeface.HEADLINE.width(row.name) + SUFFIX_GAP;
                if (row.suffix != null) {
                    if (shadowText) {
                        ui.text(Typeface.BODY, row.suffix, cursor + 1.0F, centerY + 1.0F, shadow(), UI.ALIGN_LEFT);
                    }
                    ui.text(Typeface.BODY, row.suffix, cursor, centerY, suffixColor, UI.ALIGN_LEFT);
                }
            }

            ui.pop();
            ui.alphaPop();
        }
    }

    private void drawBackdrop(Scheme scheme, float x, float y, float width, float height,
                              float topRadius, float bottomRadius, float fillOpacity,
                              boolean blurred, UI.Dispersion dispersion, boolean joinTop, boolean joinBottom) {
        if (dispersion != null) {
            ui.dispersionGlass(x, y, width, height, topRadius, bottomRadius, dispersion, -1);
            return;
        }
        if (!(blurred && ui.hudFrostCorners(x, y, width, height, topRadius, topRadius, bottomRadius, bottomRadius,
                Material.withAlpha(scheme.surface, 1.0F), BLUR_COVERAGE, joinTop, joinBottom))) {
            ui.roundedCorners(x, y, width, height, topRadius, topRadius, bottomRadius, bottomRadius,
                    Material.withAlpha(scheme.surface, fillOpacity), joinTop, joinBottom);
        }
    }

    private int accentColor(ArrayListModule module, Scheme scheme, Row row, int index, int count) {
        switch (module.colors()) {
            case 1:
                return module.color().color();
            case 2: {
                float phase = (float) (Math.sin(System.nanoTime() / 1.0E9D * module.colorSpeed()
                        + Math.toRadians(index * module.colorSpread())) * 0.5D + 0.5D);
                return mix(module.firstColor().color(), module.secondColor().color(), phase);
            }
            case 3: {
                float t = count <= 1 ? 0.0F : index / (float) (count - 1);
                return mix(module.firstColor().color(), module.secondColor().color(), t);
            }
            case 4: {
                float hue = (float) ((System.nanoTime() / 1.0E9D * 60.0D * module.colorSpeed()
                        + index * module.colorSpread()) % 360.0D);
                return java.awt.Color.HSBtoRGB((hue < 0.0F ? hue + 360.0F : hue) / 360.0F, 0.75F, 1.0F);
            }
            case 5:
                return categoryColor(row);
            default:
                return scheme.primary;
        }
    }

    private static int categoryColor(Row row) {
        float hue = (row.module.moduleCategory().ordinal() * 67.0F) % 360.0F;
        return java.awt.Color.HSBtoRGB(hue / 360.0F, 0.7F, 1.0F);
    }

    private static int shadow() {
        return TEXT_SHADOW;
    }

    private static int mix(int from, int to, float t) {
        t = Material.clamp(t, 0.0F, 1.0F);
        return Material.argb(255,
                Math.round(Material.red(from) + (Material.red(to) - Material.red(from)) * t),
                Math.round(Material.green(from) + (Material.green(to) - Material.green(from)) * t),
                Math.round(Material.blue(from) + (Material.blue(to) - Material.blue(from)) * t));
    }

    // ------------------------------------------------------------------ //
    // Position and dragging
    // ------------------------------------------------------------------ //

    private void handleDrag(ArrayListModule module, Minecraft mc, ScaledResolution resolution,
                            boolean chatOpen) {
        if (!chatOpen || !Mouse.isButtonDown(0)) {
            dragging = false;
            return;
        }
        float mouseX = Mouse.getX() * resolution.getScaledWidth() / (float) mc.displayWidth;
        float mouseY = resolution.getScaledHeight()
                - Mouse.getY() * resolution.getScaledHeight() / (float) mc.displayHeight - 1.0F;
        if (dragging) {
            dragTo(module, mouseX - dragOffsetX, mouseY - dragOffsetY);
        } else if (inside(mouseX, mouseY)) {
            dragging = true;
            dragOffsetX = mouseX - x;
            dragOffsetY = mouseY - y;
        }
    }

    public void dragTo(ArrayListModule module, float desiredX, float desiredY) {
        Minecraft mc = Minecraft.getMinecraft();
        ScaledResolution resolution = new ScaledResolution(mc);
        // Same range the renderer uses, so a drag can reach the screen edge and stays there.
        float maxX = Math.max(1.0F, resolution.getScaledWidth() - w);
        float maxY = Math.max(1.0F, resolution.getScaledHeight() - h);
        float percentX = Material.clamp(desiredX / maxX * 100.0F, 0.0F, 100.0F);
        float percentY = Material.clamp(desiredY / maxY * 100.0F, 0.0F, 100.0F);
        module.setPosition(percentX, percentY);
        // Snap the hit box to the clamped spot too, so the list stops at the edge instead of
        // overshooting it for a frame while the cursor keeps moving.
        this.x = maxX * (percentX / 100.0F);
        this.y = maxY * (percentY / 100.0F);
    }

    public boolean inside(float mouseX, float mouseY) {
        return mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
    }

    public float left() {
        return x;
    }

    public float top() {
        return y;
    }

    public float width() {
        return w;
    }

    public float height() {
        return h;
    }

    public void reset() {
        rows.clear();
        order.clear();
        visible.set(0.0F);
        cardWidth.set(60.0F);
        cardHeight.set(ROW_H);
        dragging = false;
        lastFrame = 0L;
    }

    private float tick() {
        long now = System.nanoTime();
        float delta = lastFrame == 0L ? 16.0F : Math.min((now - lastFrame) / 1000000.0F, 100.0F);
        lastFrame = now;
        return delta;
    }

    private static void restoreHudState() {
        GlStateManager.enableTexture2D();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GlStateManager.disableDepth();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
    }

    /** One list row: the drawn text plus the two animations that place and reveal it. */
    private static final class Row {
        private final Module module;
        private final Anim visible = new Anim(0.0F);
        private final Anim offset = new Anim(0.0F);
        private String name = "";
        private String suffix;
        private float textWidth;

        private Row(Module module) {
            this.module = module;
        }
    }
}
