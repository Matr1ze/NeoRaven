package xyz.daikirai.gui.onyx.hud;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.input.Mouse;
import xyz.daikirai.gui.onyx.material.Material;
import xyz.daikirai.gui.onyx.material.Scheme;
import xyz.daikirai.gui.onyx.material.Theme;
import xyz.daikirai.gui.onyx.render.Blur;
import xyz.daikirai.gui.onyx.render.HudTransition;
import xyz.daikirai.gui.onyx.render.UI;
import xyz.daikirai.module.render.HealthHeartsModule;

import java.util.ArrayList;
import java.util.List;

/**
 * The second health row.
 *
 * <p>Two styles draw the same data:</p>
 * <ul>
 *   <li><b>Material</b>: every heart is one silhouette — a 64x64 white-alpha mask generated from a
 *       heart signed-distance field ({@code assets/onyx/textures/hud/heart_solid.png}) — filled with
 *       a single Material colour role. The empty hearts use the muted container role, the filled
 *       ones the accent ({@code Heart color}, theme primary by default) and the absorption row the
 *       tertiary role, so the row picks up the theme instead of keeping vanilla red. Because the
 *       colour is a tint on the mask, a half heart is simply the left half of the same quad.</li>
 *   <li><b>Vanilla</b>: the original {@code textures/gui/icons.png} sprites, drawn with nearest
 *       sampling on vanilla's 8px stride so it reads exactly like the built-in row.</li>
 * </ul>
 *
 * <p>The row is placed by percentage across the usable screen area and scaled by {@code Scale}; the
 * defaults put it dead centre. An optional frosted pill sits behind it, and below four hearts the
 * filled part pulses instead of blinking like vanilla.</p>
 */
public final class HealthHearts {

    /** Material heart mask: white RGB, anti-aliased alpha. */
    private static final ResourceLocation HEART =
            new ResourceLocation("onyx", "textures/hud/heart_solid.png");
    /** Vanilla status icons; the heart sprites live in the first row. */
    private static final ResourceLocation ICONS = new ResourceLocation("textures/gui/icons.png");

    /** Sprite size inside {@code icons.png}. */
    private static final float SPRITE = 9.0F;
    private static final float ICONS_SIZE = 256.0F;
    private static final int UV_EMPTY = 16;
    private static final int UV_FULL = 52;
    private static final int UV_HALF = 61;
    private static final int UV_ABSORB_FULL = 88;
    private static final int UV_ABSORB_HALF = 97;

    /** Design units: one vanilla heart is 9 GUI units. */
    private static final float HEART_UNITS = 9.0F;
    private static final float GAP_MATERIAL = 1.4F;
    private static final float GAP_VANILLA = -1.0F;
    private static final float ROW_GAP_MATERIAL = 1.6F;
    private static final float ROW_GAP_VANILLA = 1.0F;
    private static final float BACKDROP_PAD = 5.0F;
    private static final float EDGE = 8.0F;
    private static final float BLUR_COVERAGE = 0.55F;
    private static final int PER_ROW = 10;
    private static final float LOW_HEALTH = 8.0F;
    private static final long PULSE_MS = 850L;

    private final UI ui = new UI();
    private final HudTransition transition = new HudTransition();

    private float x;
    private float y;
    private float w;
    private float h;

    private boolean dragging;
    private float dragOffsetX;
    private float dragOffsetY;

    /** Draws (and updates) the row; {@code preview} keeps the sample data for the position editor. */
    public void render(HealthHeartsModule module, boolean preview) {
        if (module == null) {
            return;
        }
        if (preview) {
            drawHud(module, true);
        } else {
            transition.render(module.isEnabled(), () -> drawHud(module, false));
        }
    }

    private void drawHud(HealthHeartsModule module, boolean preview) {
        Minecraft mc = Minecraft.getMinecraft();
        if (!preview && (mc.thePlayer == null || mc.theWorld == null)) {
            return;
        }
        List<Row> rows = collect(module, preview);
        if (rows.isEmpty()) {
            return;
        }

        Scheme scheme = Theme.scheme();
        ScaledResolution resolution = new ScaledResolution(mc);
        boolean vanilla = module.vanillaHearts();
        float scale = Math.max(0.1F, module.scale());
        float reveal = preview ? 1.0F : Math.max(0.0F, Math.min(1.0F, transition.reveal()));
        if (reveal <= 0.001F) {
            return;
        }
        scale *= 0.94F + 0.06F * reveal;

        float heart = HEART_UNITS * scale;
        float gap = (vanilla ? GAP_VANILLA : GAP_MATERIAL) * scale;
        float rowGap = (vanilla ? ROW_GAP_VANILLA : ROW_GAP_MATERIAL) * scale;
        int widest = 1;
        for (Row row : rows) {
            widest = Math.max(widest, row.fractions.length);
        }
        float contentWidth = heart * widest + gap * (widest - 1);
        float contentHeight = heart * rows.size() + rowGap * (rows.size() - 1);

        boolean backdrop = module.backdrop();
        float pad = backdrop ? BACKDROP_PAD * scale : 0.0F;
        float elementWidth = contentWidth + pad * 2.0F;
        float elementHeight = contentHeight + pad * 2.0F;

        float availableX = Math.max(0.0F, resolution.getScaledWidth() - elementWidth - EDGE * 2.0F);
        float availableY = Math.max(0.0F, resolution.getScaledHeight() - elementHeight - EDGE * 2.0F);
        this.w = elementWidth;
        this.h = elementHeight;
        this.x = EDGE + availableX * (Material.clamp(module.positionX(), 0.0F, 100.0F) / 100.0F);
        this.y = EDGE + availableY * (Material.clamp(module.positionY(), 0.0F, 100.0F) / 100.0F);

        if (!preview) {
            handleDrag(module, mc, resolution);
        }

        int accent = module.heartColor() == null ? scheme.primary : module.heartColor().color();
        // Empty hearts are a solid muted copy of the silhouette: a translucent one disappears into
        // bright skies, and the HUD has no card to fall back on.
        int container = Material.withAlpha(
                Material.mix(scheme.surfaceContainerHighest, scheme.onSurfaceVariant, 0.55F), 0.90F);
        // Absorption takes the theme's tertiary role: still the same palette, one step to the side
        // from the accent, instead of vanilla's unrelated gold.
        int absorption = scheme.tertiary;
        float pulse = module.lowHealthPulse() ? pulse(mc, preview) : 1.0F;

        try {
            if (!preview) {
                GlStateManager.pushMatrix();
                mc.entityRenderer.setupOverlayRendering();
            }
            if (Theme.frost() && backdrop && module.frosted() && reveal > 0.01F) {
                Blur.prepare();
            }
            ui.begin();
            ui.alphaPush(reveal);
            ui.push();
            ui.translate(x, y);

            if (backdrop) {
                ui.hudBackground(0.0F, 0.0F, elementWidth, elementHeight, elementHeight / 2.0F,
                        Material.withAlpha(scheme.surfaceContainerHigh, 1.0F), module.frosted(), BLUR_COVERAGE);
            }

            float top = pad;
            for (int index = 0; index < rows.size(); index++) {
                Row row = rows.get(index);
                int rowWidth = row.fractions.length;
                float left = pad + (contentWidth - (heart * rowWidth + gap * (rowWidth - 1))) / 2.0F;
                float rowTop = top + index * (heart + rowGap);
                int fill = row.absorption ? absorption : accent;
                float fillAlpha = row.absorption ? 1.0F : pulse;
                for (int i = 0; i < rowWidth; i++) {
                    float heartX = left + i * (heart + gap);
                    float fraction = row.fractions[i];
                    if (vanilla) {
                        vanillaHeart(heartX, rowTop, heart, fraction, row.absorption);
                    } else {
                        materialHeart(heartX, rowTop, heart, fraction, container, fill, fillAlpha);
                    }
                }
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
    // Hearts
    // ------------------------------------------------------------------ //

    /** Container silhouette plus the filled part, both tinted from the same mask. */
    private void materialHeart(float x, float y, float size, float fraction, int container, int fill,
                               float fillAlpha) {
        ui.image(HEART, x, y, size, size, 0.0F, 0.0F, 1.0F, 1.0F, container);
        if (fraction <= 0.0F) {
            return;
        }
        int colour = Material.scaleAlpha(fill, fillAlpha);
        if (fraction >= 1.0F) {
            ui.image(HEART, x, y, size, size, 0.0F, 0.0F, 1.0F, 1.0F, colour);
        } else {
            // The mask is symmetric around u = 0.5, so half a heart is half the quad.
            ui.image(HEART, x, y, size / 2.0F, size, 0.0F, 0.0F, 0.5F, 1.0F, colour);
        }
    }

    private void vanillaHeart(float x, float y, float size, float fraction, boolean absorption) {
        sprite(x, y, size, UV_EMPTY);
        if (fraction >= 1.0F) {
            sprite(x, y, size, absorption ? UV_ABSORB_FULL : UV_FULL);
        } else if (fraction >= 0.5F) {
            sprite(x, y, size, absorption ? UV_ABSORB_HALF : UV_HALF);
        }
    }

    /** Blits one 9x9 sprite out of the vanilla icon sheet, nearest-sampled like the game does. */
    private void sprite(float x, float y, float size, int u) {
        float u0 = u / ICONS_SIZE;
        float v0 = 0.0F;
        float step = SPRITE / ICONS_SIZE;
        ui.imageNearest(ICONS, x, y, size, size, u0, v0, u0 + step, v0 + step, 0xFFFFFFFF);
    }

    // ------------------------------------------------------------------ //
    // Data
    // ------------------------------------------------------------------ //

    private List<Row> collect(HealthHeartsModule module, boolean preview) {
        List<Row> rows = new ArrayList<Row>();
        if (preview) {
            rows.add(row(14.5F, 10, 0));
            if (module.showAbsorption()) {
                // One full and one half, so the editor shows every absorption state at once.
                rows.add(0, absorptionRow(3.0F, 2));
            }
            return rows;
        }
        Minecraft mc = Minecraft.getMinecraft();
        EntityPlayerSP player = mc.thePlayer;
        if (player == null) {
            return rows;
        }
        float maxHealth = Math.max(1.0F, player.getMaxHealth());
        float health = Math.max(0.0F, player.getHealth());
        int hearts = (int) Math.ceil(maxHealth / 2.0D);
        for (int start = 0; start < hearts; start += PER_ROW) {
            rows.add(row(health, Math.min(PER_ROW, hearts - start), start));
        }
        float absorption = player.getAbsorptionAmount();
        if (module.showAbsorption() && absorption > 0.0F) {
            int count = Math.min(PER_ROW, (int) Math.ceil(absorption / 2.0F));
            // Vanilla stacks absorption above the health row.
            rows.add(0, absorptionRow(absorption, count));
        }
        return rows;
    }

    /** One heart row; {@code start} is the first heart's index in health points (2 HP each). */
    private static Row row(float health, int count, int start) {
        float[] fractions = new float[count];
        for (int i = 0; i < count; i++) {
            float points = health - (start + i) * 2.0F;
            fractions[i] = points >= 2.0F ? 1.0F : (points >= 1.0F ? 0.5F : 0.0F);
        }
        return new Row(fractions, false);
    }

    private static Row absorptionRow(float absorption, int count) {
        float[] fractions = new float[count];
        for (int i = 0; i < count; i++) {
            float points = absorption - i * 2.0F;
            fractions[i] = points >= 2.0F ? 1.0F : (points >= 1.0F ? 0.5F : 0.0F);
        }
        return new Row(fractions, true);
    }

    /** Vanilla's low-health reminder, re-expressed as a Material pulse instead of a blink. */
    private static float pulse(Minecraft mc, boolean preview) {
        float health = preview ? 6.0F : (mc.thePlayer == null ? 20.0F : mc.thePlayer.getHealth());
        if (health <= 0.0F || health > LOW_HEALTH) {
            return 1.0F;
        }
        float phase = (System.currentTimeMillis() % PULSE_MS) / (float) PULSE_MS;
        return 0.65F + 0.35F * (float) Math.sin(phase * Math.PI * 2.0);
    }

    // ------------------------------------------------------------------ //
    // Position and dragging
    // ------------------------------------------------------------------ //

    private void handleDrag(HealthHeartsModule module, Minecraft mc, ScaledResolution resolution) {
        boolean chat = mc.currentScreen instanceof GuiChat;
        if (!chat || !Mouse.isButtonDown(0)) {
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

    public void dragTo(HealthHeartsModule module, float desiredX, float desiredY) {
        Minecraft mc = Minecraft.getMinecraft();
        ScaledResolution resolution = new ScaledResolution(mc);
        float availableX = Math.max(1.0F, resolution.getScaledWidth() - w - EDGE * 2.0F);
        float availableY = Math.max(1.0F, resolution.getScaledHeight() - h - EDGE * 2.0F);
        float percentX = Material.clamp((desiredX - EDGE) / availableX * 100.0F, 0.0F, 100.0F);
        float percentY = Material.clamp((desiredY - EDGE) / availableY * 100.0F, 0.0F, 100.0F);
        module.setPosition(percentX, percentY);
        this.x = desiredX;
        this.y = desiredY;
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
        dragging = false;
    }

    private static void restoreHudState() {
        GlStateManager.enableTexture2D();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GlStateManager.disableDepth();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
    }

    /** One drawn row: the fill fraction per heart plus whether it is the absorption row. */
    private static final class Row {
        private final float[] fractions;
        private final boolean absorption;

        private Row(float[] fractions, boolean absorption) {
            this.fractions = fractions;
            this.absorption = absorption;
        }
    }
}
