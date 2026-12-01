package xyz.daikirai.gui.onyx.render;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiButtonRealmsProxy;
import net.minecraft.client.gui.GuiIngameMenu;
import net.minecraft.client.gui.GuiOptionSlider;
import net.minecraft.client.gui.GuiScreenOptionsSounds;
import net.minecraft.client.gui.GuiSlider;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.realms.RealmsSliderButton;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL20;
import xyz.daikirai.gui.onyx.LegacyText;
import xyz.daikirai.gui.onyx.Text;
import xyz.daikirai.gui.onyx.material.Material;
import xyz.daikirai.gui.onyx.material.Scheme;
import xyz.daikirai.gui.onyx.material.Theme;

import java.util.Map;
import java.util.WeakHashMap;

/** Material rendering for vanilla controls. Input stays with the original widgets. */
public final class VanillaButtons {
    private static final Typeface.Style LABEL = Typeface.custom(24.0F, 10.5F, 14.0F, true);
    private static final Typeface.Style SLIDER_LABEL = Typeface.custom(24.0F, 9.0F, 11.0F, true);
    /** Corner radius (as a fraction of the button height) the pill morphs to while hovered. */
    private static final float SQUARED_RADIUS = 0.24F;
    private static final Map<GuiButton, Motion> MOTION = new WeakHashMap<>();
    private static UI ui;

    private VanillaButtons() {
    }

    public static boolean textButton(GuiButton button) {
        String name = button.getClass().getName();
        return name.startsWith("net.minecraft.client.gui.") || name.equals("net.optifine.gui.GuiButtonOF")
                || name.equals("net.optifine.gui.GuiOptionButtonOF") || name.equals("net.optifine.gui.GuiOptionSliderOF")
                // Via's protocol selector is injected into the vanilla multiplayer screen, but it
                // belongs to the same Material control family as the Android list's footer actions.
                // Keep its input/position vanilla while routing its surface and label through this
                // renderer; otherwise it remains the one rectangular gray control on that screen.
                || name.equals("xyz.daikirai.via.ViaMenuButton$ProtocolButton");
    }

    public static boolean sliderButton(GuiButton button) {
        return button instanceof GuiOptionSlider || button instanceof GuiSlider
                || button.getClass().getEnclosingClass() == GuiScreenOptionsSounds.class
                || button instanceof GuiButtonRealmsProxy
                && ((GuiButtonRealmsProxy) button).getRealmsButton() instanceof RealmsSliderButton;
    }

    public static void groupDifficulty(GuiButton difficulty, GuiButton lock) {
        MOTION.computeIfAbsent(difficulty, ignored -> new Motion()).segment = Segment.LEADING;
        MOTION.computeIfAbsent(lock, ignored -> new Motion()).segment = Segment.TRAILING;
    }

    private static boolean primary(GuiButton button) {
        return button.id == 4 && Minecraft.getMinecraft().currentScreen instanceof GuiIngameMenu;
    }

    public static void surface(GuiButton button, boolean hovered, boolean selected, float z) {
        Motion motion = MOTION.computeIfAbsent(button, ignored -> new Motion());
        boolean active = button.enabled && hovered;
        float amount = motion.update(button.enabled, active, active && Mouse.isButtonDown(0));
        float outerInset = 1.35F;
        float leftInset = motion.segment == Segment.TRAILING ? 0.75F : outerInset;
        float rightInset = motion.segment == Segment.LEADING ? 0.75F : outerInset;
        float verticalInset = 0.65F;
        float width = button.width - leftInset - rightInset;
        float height = button.height - verticalInset * 2;
        float pillRadius = height * 0.5F;
        float squaredRadius = height * SQUARED_RADIUS;
        // Material 3 Expressive shape morph: a full pill at rest that squares off while hovered.
        float radius = pillRadius + (squaredRadius - pillRadius) * Math.min(amount, 1.0F);
        float leftRadius = motion.segment == Segment.TRAILING ? 1.0F : radius;
        float rightRadius = motion.segment == Segment.LEADING ? 1.0F : radius;
        float x = button.xPosition + leftInset;
        float y = button.yPosition + verticalInset;
        Scheme scheme = Theme.scheme();
        boolean primary = primary(button) || selected;
        int base = primary ? scheme.primary : scheme.secondaryContainer;
        int ink = primary ? scheme.onPrimary : scheme.onSecondaryContainer;
        int fill = button.enabled ? Material.mix(base, ink, amount * 0.10F)
                : Material.mix(scheme.surfaceContainerHigh, scheme.onSurface, 0.09F);
        paint(z, () -> renderer().roundedCorners(x, y, width, height,
                leftRadius, rightRadius, rightRadius, leftRadius, fill));
    }

    public static void label(GuiButton button, FontRenderer font, String text, int vanillaColor, float z) {
        if (text == null || text.isEmpty()) return;
        Scheme scheme = Theme.scheme();
        boolean slider = sliderButton(button);
        int foreground = slider ? (button.enabled ? 0xFFF3EFF8 : 0xFFA6A0AF)
                : button.enabled ? (primary(button) ? scheme.onPrimary : scheme.onSecondaryContainer)
                : Material.mix(scheme.onSurface, scheme.surfaceContainerHigh, 0.50F);
        int color = button.packedFGColour != 0 ? vanillaColor | 0xFF000000 : foreground;
        Typeface.Style style = slider ? SLIDER_LABEL : LABEL;
        float x = button.xPosition + (slider ? 4.0F : button.width / 2.0F);
        float y = button.yPosition + (slider ? 4.75F : button.height / 2.0F);
        paint(z, () -> {
            if (!style.supports(Text.strip(text))) {
                float textX = slider ? x : x - font.getStringWidth(text) / 2.0F;
                font.drawString(text, textX, y - font.FONT_HEIGHT / 2.0F, color, false);
                return;
            }
            UI canvas = renderer();
            float fit = Math.min(1.0F, (button.width - (slider ? 8.0F : 6.0F))
                    / Math.max(1.0F, LegacyText.width(style, text)));
            canvas.push();
            try {
                canvas.scale(Math.max(0.3F, fit), x, y);
                canvas.text(style, text, x, y, color, slider ? UI.ALIGN_LEFT : UI.ALIGN_CENTER);
            } finally {
                canvas.pop();
            }
        });
    }

    public static void slider(GuiButton button, float value, boolean dragging, float z) {
        // Match the native sliders' four-pixel inset so the thumb follows the mouse position.
        float x = button.xPosition + 4.0F;
        float right = button.xPosition + button.width - 4.0F;
        float centerY = button.yPosition + button.height - 5.65F;
        float thumbX = x + (right - x) * Material.clamp(value, 0.0F, 1.0F);
        float trackHeight = 5.5F;
        float trackY = centerY - trackHeight * 0.5F;
        float outer = trackHeight * 0.5F;
        float inner = 0.75F;
        boolean pressed = button.enabled && dragging;
        boolean hovered = button.enabled && button.isMouseOver();
        float thumbWidth = pressed ? 1.5F : hovered ? 2.6F : 2.0F;
        float gap = thumbWidth * 0.5F + 2.2F;
        float activeWidth = thumbX - gap - x;
        float inactiveX = thumbX + gap;
        Scheme scheme = Theme.scheme();
        int inactive = Material.mix(scheme.secondaryContainer, scheme.onSecondaryContainer, 0.16F);
        int active = button.enabled ? scheme.primary : Material.mix(inactive, scheme.onSurface, 0.38F);
        int thumb = hovered || pressed ? Material.mix(active, scheme.onPrimary, 0.13F) : active;
        paint(z, () -> {
            UI canvas = renderer();
            if (activeWidth > 0.0F) {
                canvas.roundedCorners(x, trackY, activeWidth, trackHeight, outer, inner, inner, outer, active);
            }
            if (inactiveX < right) {
                canvas.roundedCorners(inactiveX, trackY, right - inactiveX, trackHeight,
                        inner, outer, outer, inner, inactive);
            }
            if (right - inactiveX >= 5.0F) {
                canvas.circle(right - 2.5F, centerY, 0.8F, scheme.onSurfaceVariant);
            }
            canvas.rounded(thumbX - thumbWidth * 0.5F, centerY - 5.1F, thumbWidth, 10.2F,
                    thumbWidth * 0.5F, thumb);
        });
    }

    public static void icon(GuiButton button, boolean hovered, String glyph, float z) {
        surface(button, hovered, false, z);
        Scheme scheme = Theme.scheme();
        int foreground = button.enabled ? scheme.onSecondaryContainer
                : Material.mix(scheme.onSurface, scheme.surfaceContainerHigh, 0.50F);
        float size = Math.min(15.0F, Math.min(button.width, button.height) - 3.0F);
        paint(z, () -> renderer().icon(glyph, button.xPosition + button.width / 2.0F,
                button.yPosition + button.height / 2.0F, size, foreground));
    }

    private static UI renderer() {
        if (ui == null) ui = new UI();
        return ui;
    }

    private static void paint(float z, Runnable draw) {
        int unit = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
        int boundTexture = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        boolean textured = GL11.glIsEnabled(GL11.GL_TEXTURE_2D);
        boolean alpha = GL11.glIsEnabled(GL11.GL_ALPHA_TEST);
        boolean blend = GL11.glIsEnabled(GL11.GL_BLEND);
        int src = GL11.glGetInteger(GL14.GL_BLEND_SRC_RGB);
        int dst = GL11.glGetInteger(GL14.GL_BLEND_DST_RGB);
        int srcAlpha = GL11.glGetInteger(GL14.GL_BLEND_SRC_ALPHA);
        int dstAlpha = GL11.glGetInteger(GL14.GL_BLEND_DST_ALPHA);
        int program = OpenGlHelper.shadersSupported ? GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM) : 0;
        GlStateManager.pushMatrix();
        try {
            GlStateManager.translate(0.0F, 0.0F, z);
            GlStateManager.disableAlpha();
            GlStateManager.enableBlend();
            GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA,
                    GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA);
            draw.run();
        } finally {
            GlStateManager.popMatrix();
            GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
            GlStateManager.bindTexture(boundTexture);
            if (textured) GlStateManager.enableTexture2D(); else GlStateManager.disableTexture2D();
            if (alpha) GlStateManager.enableAlpha(); else GlStateManager.disableAlpha();
            GlStateManager.tryBlendFuncSeparate(src, dst, srcAlpha, dstAlpha);
            if (blend) GlStateManager.enableBlend(); else GlStateManager.disableBlend();
            if (OpenGlHelper.shadersSupported) OpenGlHelper.glUseProgram(program);
            GlStateManager.setActiveTexture(unit);
            GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        }
    }

    private enum Segment { NONE, LEADING, TRAILING }

    private static final class Motion {
        private final Spring shape = new Spring(0);
        private Segment segment = Segment.NONE;
        private long lastFrame;

        /** {@code 0} while at rest, {@code 1} while hovered: drives the pill-to-square morph. */
        float update(boolean enabled, boolean hovered, boolean pressed) {
            long now = System.nanoTime();
            float delta = lastFrame == 0 ? 16.0F : (now - lastFrame) / 1_000_000.0F;
            lastFrame = now;
            if (!enabled || delta > 250.0F) shape.set(0.0F);
            shape.target(!hovered ? 0.0F : pressed ? 1.24F : 1.0F);
            shape.update(delta);
            return Material.clamp(shape.value(), 0.0F, 1.32F);
        }
    }
}
