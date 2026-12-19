package xyz.daikirai.gui.onyx.render;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL20;
import org.lwjgl.util.glu.GLU;
import xyz.daikirai.gui.onyx.material.Material;
import xyz.daikirai.gui.onyx.material.Scheme;
import xyz.daikirai.gui.onyx.material.Theme;
import xyz.daikirai.module.render.RainGlassModule;

import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Immediate-mode GUI renderer, ported from Onyx's {@code render.Sampler0}.
 *
 * <p>Everything the ClickGUI draws goes through here: SDF rounded rectangles (through the shipped
 * {@code onyx_shape} shader, so anti-aliasing and stroke widths match the original exactly),
 * shadows, scissor stacks, the frosted-glass panel, Material icons and the Google Sans type
 * scale. Colors are multiplied by a stack-based alpha, which is how the original faded whole
 * groups in and out during page transitions.</p>
 */
public final class UI {

    public static final int ALIGN_LEFT = 0;
    public static final int ALIGN_CENTER = 1;
    public static final int ALIGN_RIGHT = 2;

    /** Base tint coverage for the ClickGUI's glass panels. */
    public static final float DEFAULT_TINT_COVERAGE = 0.88F;
    private static final float DISPERSION_HALO = 12.0F;

    public static final class Dispersion {
        private final float listHeight;
        private final float strength;
        private final int firstColor;
        private final int secondColor;
        private final float[] joinedRowWidths;
        private final boolean rightAnchored;
        private final boolean hudSurface;
        private final boolean clockFace;

        public Dispersion(float listHeight, float strength, int firstColor, int secondColor,
                          float[] joinedRowWidths, boolean rightAnchored) {
            this(listHeight, strength, firstColor, secondColor, joinedRowWidths, rightAnchored, false, false);
        }

        private Dispersion(float listHeight, float strength, int firstColor, int secondColor,
                           float[] joinedRowWidths, boolean rightAnchored, boolean hudSurface, boolean clockFace) {
            this.listHeight = listHeight;
            this.strength = strength;
            this.firstColor = firstColor;
            this.secondColor = secondColor;
            this.joinedRowWidths = joinedRowWidths;
            this.rightAnchored = rightAnchored;
            this.hudSurface = hudSurface;
            this.clockFace = clockFace;
        }

        private float rowWidth(int index) {
            return index >= 0 && index < joinedRowWidths.length ? joinedRowWidths[index] : 0.0F;
        }
    }

    private static final class SteppedBand {
        private final float previousWidth;
        private final float nextWidth;
        private final float radius;
        private final float direction;

        private SteppedBand(float previousWidth, float nextWidth, float radius, boolean rightAnchored) {
            this.previousWidth = previousWidth;
            this.nextWidth = nextWidth;
            this.radius = radius;
            this.direction = rightAnchored ? -1.0F : 1.0F;
        }

        private void upload(Shader shader) {
            shader.uniform1f("uBandDirection", direction);
            shader.uniform3f("uBandShape", previousWidth, nextWidth, radius);
        }
    }

    private static final FloatBuffer PROJECTION_BUFFER = BufferUtils.createFloatBuffer(16);
    private static final FloatBuffer MODELVIEW_BUFFER = BufferUtils.createFloatBuffer(16);
    private static final IntBuffer VIEWPORT_BUFFER = BufferUtils.createIntBuffer(16);
    private static final FloatBuffer SCREEN_BUFFER = BufferUtils.createFloatBuffer(3);

    private static Shader shapeShader;
    private static Shader steppedShader;
    private static Shader frostShader;
    private static Shader hudFrostShader;
    private static Shader hudBloomShader;
    private static UI vanillaHud;
    private static Shader rainGlassShader;
    private static Shader liquidWaveShader;
    private static Shader imageShader;
    private static boolean shapeFailed;
    private static boolean frostFailed;
    private static boolean imageFailed;

    private final Deque<int[]> scissors = new ArrayDeque<int[]>();
    private final Deque<Float> savedAlphas = new ArrayDeque<Float>();
    private final Deque<Float> savedPixels = new ArrayDeque<Float>();

    private float alpha = 1.0F;
    private float pixel = 1.0F;
    /** Extra alpha for surface fills only (translucent ClickGUI); text and icons ignore it. */
    private float surfaceAlpha = 1.0F;
    private boolean hudReturnTransform;

    public UI() {
        if (shapeShader == null && !shapeFailed) {
            shapeShader = Shader.load("onyx_shape");
            shapeFailed = !shapeShader.valid();
        }
        if (frostShader == null && !frostFailed) {
            frostShader = Shader.load("onyx_frost");
            frostFailed = !frostShader.valid();
        }
        if (imageShader == null && !imageFailed) {
            imageShader = Shader.load("onyx_image");
            imageFailed = !imageShader.valid();
        }
    }

    // ------------------------------------------------------------------ //
    // Frame / state handling
    // ------------------------------------------------------------------ //

    public void begin() {
        xyz.daikirai.gui.onyx.hud.HudViewMotion.beginElement();
        Minecraft mc = Minecraft.getMinecraft();
        this.pixel = 1.0F / Math.max(1, new ScaledResolution(mc).getScaleFactor());
        this.alpha = 1.0F;
        this.savedAlphas.clear();
        this.savedPixels.clear();

        GlStateManager.disableLighting();
        GlStateManager.disableFog();
        GlStateManager.setActiveTexture(OpenGlHelper.lightmapTexUnit);
        // GlStateManager caches the GL caps it has switched, while several world renderers poke
        // glEnable/glDisable directly. Toggling through the cache forces both back into agreement,
        // so a leaked GL_TEXTURE_2D or GL_BLEND from the world pass cannot reach the GUI.
        GlStateManager.enableTexture2D();
        GlStateManager.disableTexture2D();
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
        GL11.glTexEnvi(8960, 8704, 8448);
        GlStateManager.disableBlend();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 771);
        GlStateManager.disableAlpha();
        GlStateManager.disableDepth();
        GlStateManager.shadeModel(7425);
        float returning = xyz.daikirai.gui.onyx.hud.HudReturn.elapsed();
        if (returning >= 0) {
            float displacement = xyz.daikirai.gui.onyx.hud.HudReturn.displacement(returning);
            ScaledResolution resolution = new ScaledResolution(mc);
            float cx = resolution.getScaledWidth() / 2.0F, cy = resolution.getScaledHeight() / 2.0F;
            GlStateManager.pushMatrix(); hudReturnTransform = true;
            GlStateManager.translate(cx, cy + 16 * displacement, 0);
            float size = 1 - 0.10F * displacement;
            GlStateManager.scale(size, size, 1);
            GlStateManager.translate(-cx, -cy, 0);
            alpha = Math.min(1, 0.25F + returning / 0.16F);
        }
    }

    public void end() {
        if (hudReturnTransform) { GlStateManager.popMatrix(); hudReturnTransform = false; }
        while (!scissors.isEmpty()) {
            scissorPop();
        }
        Shader.unbind();
        GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
        GlStateManager.resetColor();
        GlStateManager.shadeModel(7424);
        // Restore with a toggle so the caches and the driver agree again for whoever draws next
        // (chat, tooltips, the vanilla bitmap font).
        GlStateManager.disableTexture2D();
        GlStateManager.enableTexture2D();
        GlStateManager.disableDepth();
        GlStateManager.enableDepth();
        // Leave the fixed-pipeline item contract behind: vanilla item passes (the enchantment
        // glint mask in particular) read depth write/compare and the alpha test from here.
        GlStateManager.depthMask(true);
        GlStateManager.depthFunc(515);
        GlStateManager.disableAlpha();
        GlStateManager.enableAlpha();
        GlStateManager.alphaFunc(516, 0.1F);
        GlStateManager.disableBlend();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 771);
        this.alpha = 1.0F;
        this.pixel = 1.0F;
    }

    public float alpha() {
        return alpha;
    }

    /** Multiplies the current alpha and remembers the previous value. */
    public void alphaPush(float factor) {
        savedAlphas.push(Float.valueOf(alpha));
        this.alpha = Material.clamp(alpha * factor, 0.0F, 1.0F);
    }

    /** Restores the alpha saved by the matching {@link #alphaPush(float)}. */
    public void alphaPop() {
        if (!savedAlphas.isEmpty()) {
            this.alpha = savedAlphas.pop().floatValue();
        }
    }

    public void push() {
        savedPixels.push(Float.valueOf(pixel));
        GlStateManager.pushMatrix();
    }

    public void pop() {
        GlStateManager.popMatrix();
        if (!savedPixels.isEmpty()) {
            this.pixel = savedPixels.pop().floatValue();
        }
    }

    public void translate(float x, float y) {
        xyz.daikirai.gui.onyx.hud.HudViewMotion.orientElement(x);
        GlStateManager.translate(x, y, 0.0F);
    }

    /** Draws one perspective-projected album sheet in GUI coordinates. */
    public void albumQuad(ResourceLocation texture, float x1, float y1, float x2, float y2,
                          float x3, float y3, float x4, float y4, float alpha) {
        if (texture == null || alpha <= 0.001F) return;
        Minecraft.getMinecraft().getTextureManager().bindTexture(texture);
        GlStateManager.enableTexture2D();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 771);
        GL11.glColor4f(1.0F, 1.0F, 1.0F, Material.clamp(alpha, 0.0F, 1.0F));
        GL11.glBegin(GL11.GL_QUADS);
        GL11.glTexCoord2f(1.0F, 0.0F); GL11.glVertex2f(x1, y1);
        GL11.glTexCoord2f(1.0F, 1.0F); GL11.glVertex2f(x2, y2);
        GL11.glTexCoord2f(0.0F, 1.0F); GL11.glVertex2f(x3, y3);
        GL11.glTexCoord2f(0.0F, 0.0F); GL11.glVertex2f(x4, y4);
        GL11.glEnd();
        GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
        GlStateManager.disableTexture2D();
    }

    /** Scales everything drawn afterwards around a point, keeping AA pixel size constant. */
    public void scale(float factor, float centerX, float centerY) {
        GlStateManager.translate(centerX, centerY, 0.0F);
        GlStateManager.scale(factor, factor, 1.0F);
        GlStateManager.translate(-centerX, -centerY, 0.0F);
        if (factor > 0.0F) {
            this.pixel /= factor;
        }
    }

    // ------------------------------------------------------------------ //
    // Scissor stack (logical coordinates, converted to window pixels)
    // ------------------------------------------------------------------ //

    public void scissorPush(float x, float y, float w, float h) {
        int[] rect = windowRect(x, y, x + w, y + h);
        int[] parent = scissors.peek();
        if (parent != null) {
            rect = intersect(rect, parent);
        }
        scissors.push(rect);
        applyScissor(rect);
    }

    public void scissorPop() {
        if (!scissors.isEmpty()) {
            scissors.pop();
            int[] parent = scissors.peek();
            if (parent == null) {
                GL11.glDisable(GL11.GL_SCISSOR_TEST);
            } else {
                applyScissor(parent);
            }
        }
    }

    private static void applyScissor(int[] rect) {
        GL11.glEnable(GL11.GL_SCISSOR_TEST);
        GL11.glScissor(rect[0], rect[1], rect[2], rect[3]);
    }

    /** Clips vanilla draws in the current model-view coordinates and preserves the caller's clip. */
    public static void pushVanillaClip(float left, float top, float right, float bottom) {
        int[] rect = windowRect(left, top, right, bottom);
        GL11.glPushAttrib(GL11.GL_SCISSOR_BIT);
        if (GL11.glIsEnabled(GL11.GL_SCISSOR_TEST)) {
            VIEWPORT_BUFFER.clear();
            GL11.glGetInteger(GL11.GL_SCISSOR_BOX, VIEWPORT_BUFFER);
            rect = intersect(rect, new int[]{VIEWPORT_BUFFER.get(0), VIEWPORT_BUFFER.get(1),
                    VIEWPORT_BUFFER.get(2), VIEWPORT_BUFFER.get(3)});
        }
        applyScissor(rect);
    }

    public static void popVanillaClip() {
        GL11.glPopAttrib();
    }

    private static int[] intersect(int[] a, int[] b) {
        int x = Math.max(a[0], b[0]);
        int y = Math.max(a[1], b[1]);
        int right = Math.min(a[0] + a[2], b[0] + b[2]);
        int top = Math.min(a[1] + a[3], b[1] + b[3]);
        return new int[]{x, y, Math.max(0, right - x), Math.max(0, top - y)};
    }

    private static int[] windowRect(float x0, float y0, float x1, float y1) {
        float[] a = project(x0, y0);
        float[] b = project(x1, y1);
        int x = Math.round(Math.min(a[0], b[0]));
        int y = Math.round(Math.min(a[1], b[1]));
        int right = Math.round(Math.max(a[0], b[0]));
        int top = Math.round(Math.max(a[1], b[1]));
        return new int[]{x, y, Math.max(0, right - x), Math.max(0, top - y)};
    }

    private static float[] project(float x, float y) {
        MODELVIEW_BUFFER.clear();
        PROJECTION_BUFFER.clear();
        VIEWPORT_BUFFER.clear();
        SCREEN_BUFFER.clear();
        GL11.glGetFloat(2982, MODELVIEW_BUFFER);
        GL11.glGetFloat(2983, PROJECTION_BUFFER);
        GL11.glGetInteger(2978, VIEWPORT_BUFFER);
        GLU.gluProject(x, y, 0.0F, MODELVIEW_BUFFER, PROJECTION_BUFFER, VIEWPORT_BUFFER, SCREEN_BUFFER);
        return new float[]{SCREEN_BUFFER.get(0), SCREEN_BUFFER.get(1)};
    }

    // ------------------------------------------------------------------ //
    // Shapes
    // ------------------------------------------------------------------ //

    public void rect(float x, float y, float w, float h, int color) {
        shape(x, y, w, h, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, color, color, color, color);
    }

    public void rounded(float x, float y, float w, float h, float radius, int color) {
        float r = Theme.radius(radius, w, h);
        shape(x, y, w, h, r, r, r, r, 0.0F, 0.0F, color, color, color, color);
    }

    public void roundedCorners(float x, float y, float w, float h,
                               float topLeft, float topRight, float bottomRight, float bottomLeft,
                               int color) {
        roundedCorners(x, y, w, h, topLeft, topRight, bottomRight, bottomLeft, color, false, false);
    }

    /** Fills the same bounds with no vertical feathering at joined row edges. */
    public void roundedCorners(float x, float y, float w, float h,
                               float topLeft, float topRight, float bottomRight, float bottomLeft,
                               int color, boolean joinTop, boolean joinBottom) {
        shape(x, y, w, h,
                Theme.radius(topLeft, w, h), Theme.radius(topRight, w, h),
                Theme.radius(bottomRight, w, h), Theme.radius(bottomLeft, w, h),
                0.0F, 0.0F, color, color, color, color, joinTop, joinBottom);
    }

    /** Draws a band of a stepped list. A zero adjacent width marks the end of the list. */
    public void steppedRow(float anchor, float top, float height, float width, float previousWidth,
                           float nextWidth, float radius, boolean rightAnchored, int color,
                           boolean frosted, float coverage, float listHeight) {
        float left = rightAnchored ? anchor - width : anchor;
        SteppedBand band = new SteppedBand(previousWidth, nextWidth, radius, rightAnchored);
        // Keep the joined contour when the HUD material changes.
        if (frosted && rainBackdrop() != null && glass(rainGlassShader(), left, top, width, height,
                0, 0, 0, 0, color, coverage, false, false, Blur.texture(), 0F, null, -1, band)) return;
        if (frosted && softHudBackdrop(left, top, width, height, 0, 0, 0, 0, color, false, false, band)) return;
        if (frosted && Theme.frost() && Blur.ready()) {
            Dispersion dispersion = Theme.hudDispersion() ? hudDispersionEffect(listHeight, false) : null;
            Shader shader = dispersion == null ? translucentHudShader() : null;
            if (shader == null) shader = frostShader;
            if (glass(shader, left, top, width, height, 0, 0, 0, 0, color,
                    dispersion == null ? coverage : 0.76F, false, false,
                    Blur.texture(), 0.0F, dispersion, -1, band)) return;
        }

        if (steppedShader == null) {
            steppedShader = Shader.load("onyx_step", "onyx_shape");
        }
        if (!steppedShader.valid()) {
            roundedCorners(left, top, width, height, 0, 0, 0, 0, color,
                    previousWidth > 0.0F, nextWidth > 0.0F);
            return;
        }
        int fill = applySurfaceAlpha(color);
        if (fill >>> 24 == 0) return;

        float outset = Math.max(0.0F, Math.max(previousWidth, nextWidth) - width);
        float x0 = left - pixel * 2.0F - (rightAnchored ? outset : 0.0F);
        float x1 = left + width + pixel * 2.0F + (rightAnchored ? 0.0F : outset);
        float y0 = previousWidth == 0.0F ? top - pixel * 2.0F : top;
        float y1 = nextWidth == 0.0F ? top + height + pixel * 2.0F : top + height;
        float centerX = left + width / 2.0F;
        float centerY = top + height / 2.0F;

        GlStateManager.disableTexture2D();
        steppedShader.use();
        band.upload(steppedShader);
        steppedShader.uniform2f("uHalfExtents", width / 2.0F, height / 2.0F);
        steppedShader.uniform1f("uPixel", pixel);

        GL11.glBegin(GL11.GL_QUADS);
        vertex(x0, y0, centerX, centerY, fill);
        vertex(x0, y1, centerX, centerY, fill);
        vertex(x1, y1, centerX, centerY, fill);
        vertex(x1, y0, centerX, centerY, fill);
        GL11.glEnd();

        Shader.unbind();
        GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
        GlStateManager.resetColor();
    }

    /** Stroked rounded rectangle (thickness inside the bounds), like Material's outline. */
    public void outline(float x, float y, float w, float h, float radius, float thickness, int color) {
        if (thickness <= 0.0F) {
            return;
        }
        float r = Theme.radius(radius, w, h);
        shape(x, y, w, h, r, r, r, r, -thickness, 0.75F, color, color, color, color);
    }

    /** Draws a texture quad with a tint (used by the island logo). */
    public void image(ResourceLocation texture, float x, float y, float w, float h,
                      float u0, float v0, float u1, float v1, int color) {
        image(texture, x, y, w, h, u0, v0, u1, v1, color, true);
    }

    /**
     * Draws a pixel-art texture (player skins) without smoothing. Player skins are shared with the
     * world renderer, so sampling them with {@code GL_LINEAR} both blurs the face and bleeds the
     * transparent texels of the hat layer into dark seam lines.
     */
    public void imageNearest(ResourceLocation texture, float x, float y, float w, float h,
                             float u0, float v0, float u1, float v1, int color) {
        image(texture, x, y, w, h, u0, v0, u1, v1, color, false);
    }

    private void image(ResourceLocation texture, float x, float y, float w, float h,
                       float u0, float v0, float u1, float v1, int color, boolean smooth) {
        int c = applyAlpha(color);
        if (c >>> 24 == 0) {
            return;
        }
        // Bind on unit 0 explicitly: the frosted-glass passes switch the active unit, and a
        // stale unit makes the shader sample whatever texture was left there (covers from the
        // previous row), which reads as flickering artwork.
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
        Minecraft.getMinecraft().getTextureManager().bindTexture(texture);
        drawImage(x, y, w, h, u0, v0, u1, v1, c, smooth);
    }

    private void drawImage(float x, float y, float w, float h, float u0, float v0, float u1, float v1, int c) {
        drawImage(x, y, w, h, u0, v0, u1, v1, c, true);
    }

    private void drawImage(float x, float y, float w, float h, float u0, float v0, float u1, float v1, int c,
                           boolean smooth) {
        GlStateManager.enableTexture2D();
        // The bound texture may be a player skin shared with the world renderer, so the filter this
        // quad needs must not outlive it: restore min/mag afterwards or every player model turns
        // blurry the first time a HUD draws an avatar.
        int previousMinFilter = GL11.glGetTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER);
        int previousMagFilter = GL11.glGetTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER);
        int filter = smooth ? GL11.GL_LINEAR : GL11.GL_NEAREST;
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, filter);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, filter);
        GL11.glColor4f((c >> 16 & 0xFF) / 255.0F, (c >> 8 & 0xFF) / 255.0F,
                (c & 0xFF) / 255.0F, (c >>> 24) / 255.0F);
        GL11.glBegin(GL11.GL_QUADS);
        GL11.glTexCoord2f(u0, v0);
        GL11.glVertex2f(x, y);
        GL11.glTexCoord2f(u0, v1);
        GL11.glVertex2f(x, y + h);
        GL11.glTexCoord2f(u1, v1);
        GL11.glVertex2f(x + w, y + h);
        GL11.glTexCoord2f(u1, v0);
        GL11.glVertex2f(x + w, y);
        GL11.glEnd();
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, previousMinFilter);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, previousMagFilter);
        GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
        GlStateManager.resetColor();
        GlStateManager.disableTexture2D();
    }

    /**
     * Draws a texture with rounded corners. Album art is the reason this exists: a plain
     * {@link #image} quad keeps square corners and visibly pokes out of a rounded card.
     *
     * <p>The mask runs through {@code onyx_image}, the same SDF the shapes use, so the corner
     * keeps the panel's anti-aliasing at any scale. When the program cannot be built the call
     * falls back to the plain textured quad rather than drawing nothing.</p>
     */
    public void imageRounded(ResourceLocation texture, float x, float y, float w, float h,
                             float radius, int color) {
        if (texture == null || w <= 0.0F || h <= 0.0F) {
            return;
        }
        int c = applyAlpha(color);
        if (c >>> 24 == 0) {
            return;
        }
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
        Minecraft.getMinecraft().getTextureManager().bindTexture(texture);
        drawRoundedImage(x, y, w, h, radius, 0.0F, 0.0F, 1.0F, 1.0F, c);
    }

    /** Masks a framebuffer texture with the same rounded corners as the card below it. */
    public void imageRounded(int texture, float x, float y, float w, float h, float radius,
                             float u0, float v0, float u1, float v1, int color) {
        int c = applyAlpha(color);
        if (texture <= 0 || w <= 0.0F || h <= 0.0F || c >>> 24 == 0) {
            return;
        }
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
        GlStateManager.bindTexture(texture);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
        drawRoundedImage(x, y, w, h, radius, u0, v0, u1, v1, c);
    }

    private void drawRoundedImage(float x, float y, float w, float h, float radius,
                                  float u0, float v0, float u1, float v1, int c) {
        Shader shader = imageShader;
        float r = Theme.radius(radius, w, h);
        if (shader == null || !shader.valid() || r <= 0.01F) {
            drawImage(x, y, w, h, u0, v0, u1, v1, c);
            return;
        }
        GlStateManager.enableTexture2D();
        // Same shared-texture rule as drawImage: the rounded path also wants smooth sampling, so
        // put the caller's min/mag filters back before the texture is used by world rendering.
        int previousMinFilter = GL11.glGetTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER);
        int previousMagFilter = GL11.glGetTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);

        shader.use();
        shader.uniform1i("Sampler0", 0);
        shader.uniform2f("uHalfExtents", w / 2.0F, h / 2.0F);
        shader.uniform4f("uCornerRadii", r, r, r, r);
        shader.uniform1f("uPixel", pixel);
        GL11.glColor4f((c >> 16 & 0xFF) / 255.0F, (c >> 8 & 0xFF) / 255.0F,
                (c & 0xFF) / 255.0F, (c >>> 24) / 255.0F);

        float centerX = x + w / 2.0F;
        float centerY = y + h / 2.0F;
        GL11.glBegin(GL11.GL_QUADS);
        imageVertex(x, y, centerX, centerY, u0, v0);
        imageVertex(x, y + h, centerX, centerY, u0, v1);
        imageVertex(x + w, y + h, centerX, centerY, u1, v1);
        imageVertex(x + w, y, centerX, centerY, u1, v0);
        GL11.glEnd();
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, previousMinFilter);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, previousMagFilter);

        Shader.unbind();
        GlStateManager.disableTexture2D();
        GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
        GlStateManager.resetColor();
    }

    private static void imageVertex(float x, float y, float centerX, float centerY, float u, float v) {
        GL13.glMultiTexCoord2f(GL13.GL_TEXTURE1, x - centerX, y - centerY);
        GL11.glTexCoord2f(u, v);
        GL11.glVertex2f(x, y);
    }

    /** Vertical two-colour gradient (used for the title-screen backdrop). */
    public void gradient(float x, float y, float w, float h, int top, int bottom) {
        shape(x, y, w, h, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, top, bottom, bottom, top);
    }

    /**
     * Four-corner gradient confined to a rounded rectangle (the colour picker's HSV plane and its
     * hue ramp). It goes through the same SDF pipeline as {@link #rounded}, so the edge keeps the
     * anti-aliasing every other surface in the GUI has; a raw {@code glBegin} quad would give the
     * plane a stair-stepped corner.
     */
    public void gradient4(float x, float y, float w, float h, float radius,
                          int topLeft, int bottomLeft, int bottomRight, int topRight) {
        float r = Theme.radius(radius, w, h);
        shape(x, y, w, h, r, r, r, r, 0.0F, 0.0F, topLeft, bottomLeft, bottomRight, topRight);
    }

    public void circle(float centerX, float centerY, float radius, int color) {
        rounded(centerX - radius, centerY - radius, radius * 2.0F, radius * 2.0F, radius, color);
    }

    /**
     * Material drop shadow — deliberately draws nothing.
     *
     * <p>The previous implementation stacked two SDF rounded rectangles with {@code softness =
     * spread} and {@code expansion = 0}. The feather is centred on the shape edge, so the outer half
     * of every gradient fell outside the quad and was clipped: instead of a soft shadow it produced
     * a hard dark band hugging the card, and on a bright sky that reads as a black border around
     * every HUD capsule, panel and toast.</p>
     *
     * <p>The call sites are kept so all the layout maths stays untouched. A real elevation shadow
     * belongs in a padded gaussian pass (the {@code onyx_shadow} program), not in this SDF path —
     * without that padding the interior cannot be kept transparent and the halo comes straight
     * back.</p>
     */
    public void shadow(float x, float y, float w, float h, float radius, int elevation) {
        // Intentionally empty: see the javadoc above.
    }

    /** Draws a soft shadow with enough padding for the entire feather outside the surface. */
    public void softShadow(float x, float y, float w, float h, float radius, float spread, int color) {
        if (shapeShader == null || !shapeShader.valid()) return;
        float r = Theme.radius(radius, w, h);
        shape(x, y, w, h, r, r, r, r, spread, spread, color, color, color, color);
    }

    /** Fills a rounded rectangle with the (already blurred) backdrop, tinted by {@code tint}. */
    public void frost(float x, float y, float w, float h, float radius, int tint) {
        frost(x, y, w, h, radius, tint, DEFAULT_TINT_COVERAGE);
    }

    /**
     * Fills a rounded rectangle with the (already blurred) backdrop.
     *
     * @param coverage base tint strength, with the glass shader adapting it to scene brightness
     */
    public void frost(float x, float y, float w, float h, float radius, int tint, float coverage) {
        frostCorners(x, y, w, h, radius, radius, radius, radius, tint, coverage);
    }

    /** Frosted fill with one radius per corner (top-left, top-right, bottom-right, bottom-left). */
    public void frostCorners(float x, float y, float w, float h,
                             float topLeft, float topRight, float bottomRight, float bottomLeft,
                             int tint, float coverage) {
        frostCorners(x, y, w, h, topLeft, topRight, bottomRight, bottomLeft, tint, coverage, false, false);
    }

    /** Frosted fill with no vertical feathering at joined row edges. */
    public void frostCorners(float x, float y, float w, float h,
                             float topLeft, float topRight, float bottomRight, float bottomLeft,
                             int tint, float coverage, boolean joinTop, boolean joinBottom) {
        if (!Blur.ready()) {
            return;
        }
        if (!glass(x, y, w, h, topLeft, topRight, bottomRight, bottomLeft,
                tint, coverage, joinTop, joinBottom, Blur.texture(), 0.0F, null, -1)) {
            roundedCorners(x, y, w, h, topLeft, topRight, bottomRight, bottomLeft,
                    tint, joinTop, joinBottom);
        }
    }

    public boolean dispersionReady() {
        return Blur.ready() && Blur.texture() > 0 && frostShader.valid();
    }

    /** Composites one HUD background, using the existing dispersion preference and flat fallback. */
    public void hudBackground(float x, float y, float w, float h, float radius, int surface,
                              boolean frosted, float coverage) {
        if (softHudBackdrop(x, y, w, h, radius, surface)) return;
        if (frosted && hudRainGlass(x, y, w, h, radius, surface, coverage)) return;
        overlayBackground(x, y, w, h, radius, surface, frosted, coverage);
    }

    /** One glass capsule whose liquid occupies the given fraction from the selected edge. */
    public void liquidWave(float x, float y, float w, float h, float remaining, float phase,
                           Scheme scheme, int accent, boolean fromRight, boolean frosted) {
        if (w <= 0.0F || h <= 0.0F) return;
        float radius = Math.min(w, h) / 2.0F;
        float fraction = Material.clamp(remaining, 0.0F, 1.0F);
        int surface = scheme.surfaceContainerHigh;
        int fill = Material.mix(surface, accent, 0.58F);
        shadow(x, y, w, h, radius, 2);
        if (liquidWaveShader == null) liquidWaveShader = Shader.load("onyx_liquid_wave", "onyx_frost");
        if (!liquidWaveShader.valid()) {
            rounded(x, y, w, h, radius, surface);
            if (fraction > 0.0F) {
                float filledWidth = w * fraction;
                scissorPush(fromRight ? x + w - filledWidth : x, y, filledWidth, h);
                rounded(x, y, w, h, radius, fill);
                scissorPop();
            }
            return;
        }

        int softTexture = HudBlur.texture();
        boolean backdrop = softTexture > 0 || frosted && Theme.frost() && Blur.ready();
        RainGlassModule rain = backdrop && softTexture == 0 ? rainBackdrop() : null;
        Minecraft mc = Minecraft.getMinecraft();
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
        if (backdrop) GlStateManager.bindTexture(softTexture > 0 ? softTexture : Blur.texture());
        liquidWaveShader.use();
        int previousSharpBinding = rain == null ? 0 : bindRainBackdrop(liquidWaveShader, rain);
        liquidWaveShader.uniform1i("Sampler0", 0);
        liquidWaveShader.uniform1i("uBackdrop", rain != null ? 2 : backdrop ? 1 : 0);
        liquidWaveShader.uniform2f("uResolution", mc.displayWidth, mc.displayHeight);
        liquidWaveShader.uniformColor("uSurface", surface);
        liquidWaveShader.uniformColor("uHighlight", Material.mix(scheme.onSurface, accent, 0.25F));
        liquidWaveShader.uniform2f("uHalfExtents", w / 2.0F, h / 2.0F);
        liquidWaveShader.uniform1f("uRadius", radius);
        liquidWaveShader.uniform1f("uFraction", fraction);
        liquidWaveShader.uniform1f("uPhase", phase);
        liquidWaveShader.uniform1f("uDirection", fromRight ? -1.0F : 1.0F);
        float cx = x + w / 2.0F;
        float cy = y + h / 2.0F;
        float outset = Math.max(1.0F, pixel);
        int color = applyAlpha(fill);
        GL11.glBegin(GL11.GL_QUADS);
        vertex(x - outset, y - outset, cx, cy, color);
        vertex(x - outset, y + h + outset, cx, cy, color);
        vertex(x + w + outset, y + h + outset, cx, cy, color);
        vertex(x + w + outset, y - outset, cx, cy, color);
        GL11.glEnd();
        Shader.unbind();
        if (rain != null) restoreSharpBinding(previousSharpBinding);
        GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
        GlStateManager.resetColor();
    }

    /** Paints a screen overlay using the regular glass materials. */
    public void overlayBackground(float x, float y, float w, float h, float radius, int surface,
                                  boolean frosted, float coverage) {
        if (!(frosted && Blur.ready() && hudDispersion(x, y, w, h, radius, surface, Blur.texture(), 0F))) {
            hudFrostOverBacking(x, y, w, h, radius, surface, surface, frosted, coverage);
        }
    }

    /** The original frost composites over a backing. The translucent shader uses the live scene. */
    public void hudFrostOverBacking(float x, float y, float w, float h, float radius, int tint, int backing,
                                    boolean frosted, float coverage) {
        boolean useFrost = frosted && Theme.frost();
        Shader shader = useFrost ? translucentHudShader() : null;
        if (shader != null && glass(shader, x, y, w, h, radius, radius, radius, radius,
                tint, coverage, false, false, Blur.texture(), 0.0F, null, -1)) {
            return;
        }
        rounded(x, y, w, h, radius, backing);
        if (useFrost) frost(x, y, w, h, radius, tint, coverage);
    }

    public boolean hudFrost(float x, float y, float w, float h, float radius, int tint, float coverage) {
        return hudFrostCorners(x, y, w, h, radius, radius, radius, radius, tint, coverage, false, false);
    }

    public boolean hudFrostCorners(float x, float y, float w, float h,
                                   float topLeft, float topRight, float bottomRight, float bottomLeft,
                                   int tint, float coverage, boolean joinTop, boolean joinBottom) {
        if (softHudBackdrop(x, y, w, h, topLeft, topRight, bottomRight, bottomLeft,
                tint, joinTop, joinBottom, null)) return true;
        if (!Theme.frost() || !Blur.ready()) return false;
        if (hudRainGlass(x, y, w, h, topLeft, topRight, bottomRight, bottomLeft,
                tint, coverage, joinTop, joinBottom)) return true;
        Shader shader = translucentHudShader();
        if (shader != null && glass(shader, x, y, w, h, topLeft, topRight, bottomRight, bottomLeft,
                tint, coverage, joinTop, joinBottom, Blur.texture(), 0.0F, null, -1)) {
            return true;
        }
        frostCorners(x, y, w, h, topLeft, topRight, bottomRight, bottomLeft, tint, coverage, joinTop, joinBottom);
        return true;
    }

    private static Shader translucentHudShader() {
        if (!Theme.translucentHudBlur() || Theme.liquidGlass() || !Blur.ready()) return null;
        return hudFrostShader();
    }

    private static Shader hudFrostShader() {
        if (hudFrostShader == null) hudFrostShader = Shader.load("onyx_hud_frost", "onyx_frost");
        return hudFrostShader.valid() ? hudFrostShader : null;
    }

    public boolean softHudBackdrop(float x, float y, float w, float h, float radius, int tint) {
        return softHudBackdrop(x, y, w, h, radius, radius, radius, radius, tint, false, false, null);
    }

    private boolean softHudBackdrop(float x, float y, float w, float h,
                                    float topLeft, float topRight, float bottomRight, float bottomLeft,
                                    int tint, boolean joinTop, boolean joinBottom, SteppedBand band) {
        int texture = HudBlur.texture();
        if (texture <= 0) return false;
        if (HudBlur.layered() && hudBloomShader == null) {
            hudBloomShader = Shader.load("onyx_hud_bloom", "onyx_frost");
        }
        Shader shader = HudBlur.layered() && hudBloomShader.valid() ? hudBloomShader : hudFrostShader();
        return shader != null && glass(shader, x, y, w, h, topLeft, topRight, bottomRight, bottomLeft,
                tint, 0.64F, joinTop, joinBottom, texture, 0.0F, null, -1, band);
    }

    /** Paints within vanilla's current transform without resetting chat or HUD render state. */
    public static boolean drawSoftHudBackdrop(float x, float y, float w, float h, float radius, int tint) {
        if (HudBlur.texture() <= 0 || w <= 0 || h <= 0) return false;
        return vanillaBackdrop(x, y, w, h, radius, tint, false);
    }

    /** Chat keeps its rounded, translucent panels even when the optional HUD blur is off. */
    public static void drawChatBackdrop(float x, float y, float w, float h, float radius, int tint) {
        if (w > 0 && h > 0) vanillaBackdrop(x, y, w, h, radius, tint, true);
    }

    private static boolean vanillaBackdrop(float x, float y, float w, float h, float radius, int tint, boolean chat) {
        if (vanillaHud == null) vanillaHud = new UI();
        vanillaHud.pixel = 1.0F / new ScaledResolution(Minecraft.getMinecraft()).getScaleFactor();
        int program = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
        int unit = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
        int binding = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        boolean texturing = GL11.glIsEnabled(GL11.GL_TEXTURE_2D);
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_CURRENT_BIT | GL11.GL_DEPTH_BUFFER_BIT);
        try {
            GL11.glEnable(GL11.GL_BLEND);
            OpenGlHelper.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA);
            GL11.glDisable(GL11.GL_ALPHA_TEST);
            GL11.glDisable(GL11.GL_DEPTH_TEST);
            GL11.glDepthMask(false);
            if (chat) {
                int glow = (tint >>> 24) / 3 << 24 | (Theme.accent() & 0xFFFFFF);
                vanillaHud.softShadow(x, y, w, h, radius, 5, glow);
            }
            if (vanillaHud.softHudBackdrop(x, y, w, h, radius, tint)) return true;
            if (chat) vanillaHud.rounded(x, y, w, h, radius, tint);
            return chat;
        } finally {
            if (texturing) GlStateManager.enableTexture2D();
            else GlStateManager.disableTexture2D();
            GlStateManager.bindTexture(binding);
            GL11.glPopAttrib();
            GlStateManager.resetColor();
            GlStateManager.setActiveTexture(unit);
            OpenGlHelper.glUseProgram(program);
        }
    }

    public static void drawHudLabelBackdrop(FontRenderer font, String text, float x, float y, int alpha) {
        if (HudBlur.texture() <= 0 || text == null || text.isEmpty()) return;
        drawSoftHudBackdrop(x - 3.0F, y - 2.0F, font.getStringWidth(text) + 6.0F,
                font.FONT_HEIGHT + 4.0F, 4.0F, alpha << 24 | 0x15151D);
    }

    /** Paints the shared HUD material using the card's own surface tone for text contrast. */
    public boolean hudDispersion(float x, float y, float w, float h, float radius, int surface) {
        if (softHudBackdrop(x, y, w, h, radius, surface)) return true;
        if (Theme.hudDispersion() && hudRainGlass(x, y, w, h, radius, surface, .76F)) return true;
        return Blur.ready() && hudDispersion(x, y, w, h, radius, surface, Blur.texture(), 0.0F);
    }

    public boolean hudRainGlass(float x, float y, float w, float h, float radius, int tint, float coverage) {
        return hudRainGlass(x, y, w, h, radius, radius, radius, radius, tint, coverage, false, false);
    }

    private boolean hudRainGlass(float x, float y, float w, float h,
                                 float topLeft, float topRight, float bottomRight, float bottomLeft,
                                 int tint, float coverage, boolean joinTop, boolean joinBottom) {
        if (softHudBackdrop(x, y, w, h, topLeft, topRight, bottomRight, bottomLeft,
                tint, joinTop, joinBottom, null)) return true;
        return rainLayer(x, y, w, h, topLeft, topRight, bottomRight, bottomLeft, tint, coverage, joinTop, joinBottom);
    }

    public boolean rainLayer(float x, float y, float w, float h, float radius, int tint, float coverage) {
        return rainLayer(x, y, w, h, radius, radius, radius, radius, tint, coverage, false, false);
    }

    private boolean rainLayer(float x, float y, float w, float h, float topLeft, float topRight,
                              float bottomRight, float bottomLeft, int tint, float coverage, boolean joinTop, boolean joinBottom) {
        if (rainBackdrop() == null) return false;
        return glass(rainGlassShader(), x, y, w, h, topLeft, topRight, bottomRight, bottomLeft,
                tint, coverage, joinTop, joinBottom, Blur.texture(), 0F, null, -1);
    }

    private static Shader rainGlassShader() {
        if (rainGlassShader == null) rainGlassShader = Shader.load("onyx_rain_glass", "onyx_frost");
        return rainGlassShader;
    }

    private static RainGlassModule rainBackdrop() {
        return Theme.frost() && Blur.sharpTexture() > 0 ? RainGlassModule.active() : null;
    }

    /** Uses the same captured blur and sharp textures for each Rain Glass contour. */
    private static int bindRainBackdrop(Shader shader, RainGlassModule rain) {
        GlStateManager.setActiveTexture(OpenGlHelper.lightmapTexUnit);
        int previousSharpBinding = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        GlStateManager.bindTexture(Blur.sharpTexture());
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
        GlStateManager.bindTexture(Blur.texture());
        shader.uniform1i("Sampler0", 0);
        shader.uniform1i("Sampler2", 1);
        Minecraft mc = Minecraft.getMinecraft();
        shader.uniform2f("uResolution", mc.displayWidth, mc.displayHeight);
        rain.upload(shader);
        return previousSharpBinding;
    }

    private static void restoreSharpBinding(int previousSharpBinding) {
        GlStateManager.setActiveTexture(OpenGlHelper.lightmapTexUnit);
        GlStateManager.bindTexture(previousSharpBinding);
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
    }

    public boolean hudDispersion(float x, float y, float w, float h, float radius, int surface,
                                 int texture, float offset) {
        return hudDispersion(x, y, w, h, radius, surface, texture, offset, false);
    }

    public boolean hudClockDispersion(float diameter, int surface) {
        return Blur.ready() && hudDispersion(0.0F, 0.0F, diameter, diameter, 0.0F, surface,
                Blur.texture(), 0.0F, true);
    }

    private boolean hudDispersion(float x, float y, float w, float h, float radius,
                                  int surface, int texture, float offset, boolean clockFace) {
        if (!Theme.hudDispersion() || w <= 0.0F || h <= 0.0F) {
            return false;
        }
        return glass(x, y, w, h, radius, radius, radius, radius, surface, 0.76F,
                false, false, texture, offset, hudDispersionEffect(h, clockFace), -1);
    }

    private static Dispersion hudDispersionEffect(float height, boolean clockFace) {
        return new Dispersion(height, 1.0F, Theme.scheme().primary, Theme.hudHighlight(),
                null, false, true, clockFace);
    }

    /** Chromatic backdrop, optionally evaluated as one contour across touching rows. */
    public void dispersionGlass(float x, float y, float w, float h,
                                float topRadius, float bottomRadius, Dispersion effect,
                                int rowIndex) {
        boolean joined = rowIndex >= 0 && effect.joinedRowWidths != null;
        if (hudRainGlass(x, y, w, h, topRadius, topRadius, bottomRadius, bottomRadius,
                Theme.scheme().surface, .55F, joined && effect.rowWidth(rowIndex - 1) > 0F,
                joined && effect.rowWidth(rowIndex + 1) > 0F)) return;
        glass(x, y, w, h, topRadius, topRadius, bottomRadius, bottomRadius,
                0xFFFFFFFF, 0.39F, false, false, Blur.texture(), 0.0F, effect, rowIndex);
    }

    /** Draws the selected glass material from a screen-aligned backdrop. */
    public boolean glass(float x, float y, float w, float h, float radius, int texture,
                         float offset, int tint, float coverage) {
        return glass(x, y, w, h, radius, radius, radius, radius,
                tint, coverage, false, false, texture, offset, null, -1);
    }

    private boolean glass(float x, float y, float w, float h,
                          float topLeft, float topRight, float bottomRight, float bottomLeft,
                          int tint, float coverage, boolean joinTop, boolean joinBottom,
                          int texture, float offset, Dispersion dispersion, int rowIndex) {
        return glass(frostShader, x, y, w, h, topLeft, topRight, bottomRight, bottomLeft,
                tint, coverage, joinTop, joinBottom, texture, offset, dispersion, rowIndex);
    }

    private boolean glass(Shader shader, float x, float y, float w, float h,
                          float topLeft, float topRight, float bottomRight, float bottomLeft,
                          int tint, float coverage, boolean joinTop, boolean joinBottom,
                          int texture, float offset, Dispersion dispersion, int rowIndex) {
        return glass(shader, x, y, w, h, topLeft, topRight, bottomRight, bottomLeft, tint, coverage,
                joinTop, joinBottom, texture, offset, dispersion, rowIndex, null);
    }

    private boolean glass(Shader shader, float x, float y, float w, float h,
                          float topLeft, float topRight, float bottomRight, float bottomLeft,
                          int tint, float coverage, boolean joinTop, boolean joinBottom,
                          int texture, float offset, Dispersion dispersion, int rowIndex, SteppedBand band) {
        if (!shader.valid() || texture <= 0) {
            return false;
        }
        int color = applyAlpha(tint);
        if (w <= 0.0F || h <= 0.0F || Material.alpha(color) == 0) {
            return true;
        }
        float tl = Theme.radius(topLeft, w, h);
        float tr = Theme.radius(topRight, w, h);
        float br = Theme.radius(bottomRight, w, h);
        float bl = Theme.radius(bottomLeft, w, h);
        Minecraft mc = Minecraft.getMinecraft();
        float topExtension = joinedEdgeExtension(joinTop);
        float bottomExtension = joinedEdgeExtension(joinBottom);

        RainGlassModule rain = shader == rainGlassShader ? rainBackdrop() : null;
        boolean layered = shader == hudBloomShader;

        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
        GlStateManager.bindTexture(texture);
        GlStateManager.enableTexture2D();
        shader.use();
        int previousSharpBinding = rain == null ? 0 : bindRainBackdrop(shader, rain);
        int previousBloom = -1;
        if (layered) {
            int bloom = HudBlur.bloomTexture();
            if (bloom > 0) {
                GlStateManager.setActiveTexture(OpenGlHelper.lightmapTexUnit);
                previousBloom = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
                GlStateManager.bindTexture(bloom);
                GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
            }
            shader.uniform1i("uBloomMap", bloom > 0 ? 1 : 0);
            shader.uniform1f("uBloom", bloom > 0 ? Theme.hudBloomStrength() : 0F);
            shader.uniform1f("uShadow", Theme.hudShadowStrength());
        }
        shader.uniform1i("Sampler0", 0);
        shader.uniform2f("uHalfExtents", w / 2.0F, (h + topExtension + bottomExtension) / 2.0F);
        shader.uniform4f("uCornerRadii", tl, tr, br, bl);
        shader.uniform1f("uPixel", pixel);
        shader.uniform2f("uResolution", mc.displayWidth, mc.displayHeight);
        shader.uniform1f("uTint", Material.clamp(coverage, 0.0F, 1.0F));
        if (band == null) {
            shader.uniform1f("uBandDirection", 0.0F);
        } else {
            band.upload(shader);
        }
        if (shader == frostShader) {
            shader.uniform1f("uBackdropOffset", offset);
            shader.uniform1i("uLiquidGlass", Theme.liquidGlass() ? 1 : 0);
            shader.uniform2f("uJoinedEdges", joinTop ? 1.0F : 0.0F, joinBottom ? 1.0F : 0.0F);
        } else if (rain == null) {
            shader.uniform1f("uOpacity", Theme.hudBlurOpacity());
        }
        float centerX = x + w / 2.0F;
        float centerY = y + (h + bottomExtension - topExtension) / 2.0F;
        float halo = dispersion == null ? 0.0F : DISPERSION_HALO * (float) Math.sqrt(dispersion.strength);
        if (layered) {
            // Keep joined list rows in their own scanlines and give outside edges room to fade.
            halo = Math.min(20F, Math.max(8F, h * 0.72F));
        }
        float left = x - halo;
        float right = x + w + halo;
        float top = joinTop ? y : y - halo;
        float bottom = joinBottom ? y + h : y + h + halo;
        if (shader == frostShader) shader.uniform1f("uDispersionHalo", halo);
        if (dispersion != null) {
            // Use list-space Y so consecutive rows share the same tint at their join.
            float inverseHeight = 1.0F / dispersion.listHeight;
            frostShader.uniform2f("uDispersionGradient", centerY * inverseHeight, inverseHeight);
            frostShader.uniform1f("uDispersionStrength", dispersion.strength);
            frostShader.uniformColor("uDispersionFirst", dispersion.firstColor);
            frostShader.uniformColor("uDispersionSecond", dispersion.secondColor);
            frostShader.uniform1f("uDispersionSurfaceMix", dispersion.hudSurface ? 0.78F : 0.0F);
            frostShader.uniform1i("uDispersionClock", dispersion.clockFace ? 1 : 0);
            boolean stepped = rowIndex >= 0 && dispersion.joinedRowWidths != null;
            frostShader.uniform1f("uSteppedSide", stepped ? (dispersion.rightAnchored ? -1.0F : 1.0F) : 0.0F);
            if (stepped) {
                // The halo is shorter than two rows. Each strip evaluates the same nearby
                // outline, including the wider rows whose glow reaches into this strip.
                float above2 = dispersion.rowWidth(rowIndex - 2);
                float above = dispersion.rowWidth(rowIndex - 1);
                float below = dispersion.rowWidth(rowIndex + 1);
                float below2 = dispersion.rowWidth(rowIndex + 2);
                frostShader.uniform4f("uNeighborWidths", above2, above, below, below2);
                float extra = Math.max(w, Math.max(Math.max(above2, above), Math.max(below, below2))) - w;
                if (dispersion.rightAnchored) {
                    left -= extra;
                } else {
                    right += extra;
                }
                top = above > 0.0F ? y : top;
                bottom = below > 0.0F ? y + h : bottom;
            }
        }

        if (band != null) {
            // Neighboring bands own their own scanlines. Only the outer caps extend vertically.
            float padding = Math.max(halo, pixel * 2.0F);
            float extra = Math.max(0.0F, Math.max(band.previousWidth, band.nextWidth) - w);
            left = x - padding - (band.direction < 0.0F ? extra : 0.0F);
            right = x + w + padding + (band.direction > 0.0F ? extra : 0.0F);
            top = band.previousWidth > 0.0F ? y : y - padding;
            bottom = band.nextWidth > 0.0F ? y + h : y + h + padding;
        }

        GL11.glBegin(GL11.GL_QUADS);
        vertex(left, top, centerX, centerY, color);
        vertex(left, bottom, centerX, centerY, color);
        vertex(right, bottom, centerX, centerY, color);
        vertex(right, top, centerX, centerY, color);
        GL11.glEnd();

        Shader.unbind();
        if (rain != null) restoreSharpBinding(previousSharpBinding);
        if (previousBloom >= 0) {
            GlStateManager.setActiveTexture(OpenGlHelper.lightmapTexUnit);
            GlStateManager.bindTexture(previousBloom);
            GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
        }
        GlStateManager.disableTexture2D();
        GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
        GlStateManager.resetColor();
        return true;
    }

    private void shape(float x, float y, float w, float h,
                       float radiusTopLeft, float radiusTopRight, float radiusBottomRight,
                       float radiusBottomLeft, float softness, float expansion,
                       int colorTopLeft, int colorBottomLeft, int colorBottomRight, int colorTopRight) {
        shape(x, y, w, h, radiusTopLeft, radiusTopRight, radiusBottomRight, radiusBottomLeft,
                softness, expansion, colorTopLeft, colorBottomLeft, colorBottomRight, colorTopRight, false, false);
    }

    private void shape(float x, float y, float w, float h,
                       float radiusTopLeft, float radiusTopRight, float radiusBottomRight,
                       float radiusBottomLeft, float softness, float expansion,
                       int colorTopLeft, int colorBottomLeft, int colorBottomRight, int colorTopRight,
                       boolean joinTop, boolean joinBottom) {
        if (w <= 0.0F || h <= 0.0F) {
            return;
        }
        Shader shader = shapeShader;
        if (shader == null || !shader.valid()) {
            fallbackQuad(x, y, w, h, colorTopLeft);
            return;
        }

        int c0 = applySurfaceAlpha(colorTopLeft);
        int c1 = applySurfaceAlpha(colorBottomLeft);
        int c2 = applySurfaceAlpha(colorBottomRight);
        int c3 = applySurfaceAlpha(colorTopRight);
        if ((c0 | c1 | c2 | c3) == 0) {
            return;
        }

        float topExtension = joinedEdgeExtension(joinTop);
        float bottomExtension = joinedEdgeExtension(joinBottom);
        float centerX = x + w / 2.0F;
        float centerY = y + (h + bottomExtension - topExtension) / 2.0F;

        GlStateManager.disableTexture2D();
        shader.use();
        shader.uniform2f("uHalfExtents", w / 2.0F, (h + topExtension + bottomExtension) / 2.0F);
        shader.uniform4f("uCornerRadii", radiusTopLeft, radiusTopRight, radiusBottomRight, radiusBottomLeft);
        shader.uniform1f("uSoftness", softness);
        shader.uniform1f("uPixel", pixel);

        float x0 = x - expansion;
        float y0 = y - expansion;
        float x1 = x + w + expansion;
        float y1 = y + h + expansion;

        GL11.glBegin(GL11.GL_QUADS);
        vertex(x0, y0, centerX, centerY, c0);
        vertex(x0, y1, centerX, centerY, c1);
        vertex(x1, y1, centerX, centerY, c2);
        vertex(x1, y0, centerX, centerY, c3);
        GL11.glEnd();

        Shader.unbind();
        GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
        GlStateManager.resetColor();
    }

    private float joinedEdgeExtension(boolean joined) {
        // Move the shader's edge beyond its feather while keeping the quad at the row bounds.
        return joined ? 2.0F * pixel : 0.0F;
    }

    private static void vertex(float x, float y, float centerX, float centerY, int color) {
        GL11.glColor4f((color >> 16 & 0xFF) / 255.0F, (color >> 8 & 0xFF) / 255.0F,
                (color & 0xFF) / 255.0F, (color >>> 24) / 255.0F);
        GL11.glTexCoord2f(x - centerX, y - centerY);
        GL11.glVertex2f(x, y);
    }

    private void fallbackQuad(float x, float y, float w, float h, int color) {
        int c = applySurfaceAlpha(color);
        if (c >>> 24 == 0) {
            return;
        }
        GlStateManager.disableTexture2D();
        GL11.glColor4f((c >> 16 & 0xFF) / 255.0F, (c >> 8 & 0xFF) / 255.0F,
                (c & 0xFF) / 255.0F, (c >>> 24) / 255.0F);
        GL11.glBegin(GL11.GL_QUADS);
        GL11.glVertex2f(x, y);
        GL11.glVertex2f(x, y + h);
        GL11.glVertex2f(x + w, y + h);
        GL11.glVertex2f(x + w, y);
        GL11.glEnd();
        GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
    }

    // ------------------------------------------------------------------ //
    // Text and icons
    // ------------------------------------------------------------------ //

    /** Draws a string with the given alignment, vertically centred on {@code y}. */
    public void text(Typeface.Style style, String text, float x, float y, int color, int align) {
        if (text == null || text.isEmpty()) {
            return;
        }
        if (text.indexOf('\u00a7') >= 0) {
            legacy(style, text, x, y, color, align, false);
            return;
        }
        float width = style.width(text);
        if (align == ALIGN_CENTER) {
            x -= width / 2.0F;
        } else if (align == ALIGN_RIGHT) {
            x -= width;
        }
        draw(style, text, x, y + style.ascent() / 2.0F - 7.0F * style.scale(), color);
    }

    /** Draws a string with its top at {@code y} (matches Onyx's leading-anchored text). */
    public void textTop(Typeface.Style style, String text, float x, float y, int color, int align) {
        if (text == null || text.isEmpty()) {
            return;
        }
        if (text.indexOf('\u00a7') >= 0) {
            legacy(style, text, x, y, color, align, true);
            return;
        }
        float width = style.width(text);
        if (align == ALIGN_CENTER) {
            x -= width / 2.0F;
        } else if (align == ALIGN_RIGHT) {
            x -= width;
        }
        draw(style, text, x, y + style.ascent() - 7.0F * style.scale(), color);
    }

    /**
     * Draws a string that still carries Minecraft {@code §} formatting.
     *
     * <p>Settings hand their display value around with the codes baked in (a slider sitting at its
     * minimum says {@code §cDisabled}), and server strings keep theirs too. The typefaces have no
     * colour support, so the codes are split into runs: the visible glyphs are measured without
     * them and each run keeps its own colour. Without this the code characters themselves were
     * rasterised - the "§" fell through to the CJK fallback and showed up as a stray ideograph.</p>
     */
    private void legacy(Typeface.Style style, String text, float x, float y, int color, int align,
                        boolean top) {
        java.util.List<xyz.daikirai.gui.onyx.LegacyText.Run> runs =
                xyz.daikirai.gui.onyx.LegacyText.parse(text, color);
        if (runs.isEmpty()) {
            return;
        }
        float total = 0.0F;
        for (xyz.daikirai.gui.onyx.LegacyText.Run run : runs) {
            total += style.width(run.text);
        }
        float cursor = align == ALIGN_CENTER ? x - total / 2.0F
                : align == ALIGN_RIGHT ? x - total : x;
        float shift = top ? style.ascent() / 2.0F : 0.0F;
        for (xyz.daikirai.gui.onyx.LegacyText.Run run : runs) {
            float runWidth = style.width(run.text);
            if (top) {
                textTop(style, run.text, cursor, y, run.color, ALIGN_LEFT);
            } else {
                text(style, run.text, cursor, y, run.color, ALIGN_LEFT);
            }
            if (run.strikethrough) {
                rect(cursor, y - 0.5F + shift, runWidth, 1.0F, run.color);
            }
            if (run.underline) {
                rect(cursor, y + style.ascent() * 0.5F + 1.0F + shift, runWidth, 1.0F, run.color);
            }
            cursor += runWidth;
        }
    }

    /**
     * Draws a string on an explicit baseline. The type scale's own vertical maths assumes a
     * 14px line box, which is meaningless for the 42px wallpaper clock, so oversized text is
     * positioned by its baseline instead.
     */
    public void textBaseline(Typeface.Style style, String text, float x, float baseline, int color, int align) {
        if (text == null || text.isEmpty()) {
            return;
        }
        float width = style.width(text);
        if (align == ALIGN_CENTER) {
            x -= width / 2.0F;
        } else if (align == ALIGN_RIGHT) {
            x -= width;
        }
        draw(style, text, x, baseline, color);
    }

    private void draw(Typeface.Style style, String text, float x, float baseline, int color) {
        int c = applyAlpha(color);
        if (c >>> 24 == 0) {
            return;
        }
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, baseline, 0.0F);
        float scale = style.scale();
        GlStateManager.scale(scale, scale, 1.0F);
        style.draw(text, c);
        GlStateManager.popMatrix();
    }

    /** Draws a Material Icons glyph centred on {@code x}, baseline-relative to {@code y}. */
    public void icon(String codepoint, float x, float y, float size, int color) {
        TtfFont icons = Typeface.ICONS;
        float scale = size / 16.0F;
        float width = icons.width(codepoint) * scale;
        int c = applyAlpha(color);
        if (c >>> 24 == 0) {
            return;
        }
        GlStateManager.pushMatrix();
        GlStateManager.translate(x - width / 2.0F, y + scale, 0.0F);
        GlStateManager.scale(scale, scale, 1.0F);
        icons.draw(codepoint, c);
        GlStateManager.popMatrix();
    }

    public float width(Typeface.Style style, String text) {
        return style.width(text);
    }

    /** Shortens text with an ellipsis so it fits into {@code maxWidth}. */
    public String truncate(Typeface.Style style, String text, float maxWidth) {
        if (text == null || text.isEmpty()) {
            return text;
        }
        if (text.indexOf('\u00a7') >= 0) {
            // Keep the colour codes intact and measure only the visible glyphs.
            return xyz.daikirai.gui.onyx.LegacyText.truncate(style, text, maxWidth);
        }
        // A hair of tolerance: layout code arrives here with budgets built from the same widths, so
        // floating point rounding used to ellipsise text that fits exactly (Chinese labels in the
        // island lost their last glyph this way).
        if (style.width(text) <= maxWidth + 0.05F) {
            return text;
        }
        String ellipsis = "...";
        maxWidth -= style.width(ellipsis);
        int low = 0;
        int high = text.length();
        while (low < high) {
            int mid = (low + high + 1) / 2;
            if (style.width(text.substring(0, mid)) <= maxWidth) {
                low = mid;
            } else {
                high = mid - 1;
            }
        }
        return text.substring(0, low) + ellipsis;
    }

    /** Wraps text into at most {@code maxLines} lines of {@code maxWidth}. */
    public java.util.List<String> wrap(Typeface.Style style, String text, float maxWidth, int maxLines) {
        java.util.List<String> lines = new java.util.ArrayList<String>();
        StringBuilder current = new StringBuilder();
        for (String word : text.split(" ")) {
            if (word.isEmpty()) {
                continue;
            }
            String candidate = current.length() == 0 ? word : current + " " + word;
            if (style.width(candidate) > maxWidth && current.length() > 0) {
                lines.add(current.toString());
                current.setLength(0);
                current.append(word);
                if (lines.size() == maxLines) {
                    current.setLength(0);
                    break;
                }
            } else {
                current.setLength(0);
                current.append(candidate);
            }
        }
        if (lines.size() < maxLines && current.length() > 0) {
            lines.add(current.toString());
        }
        return lines;
    }

    private int applyAlpha(int color) {
        return Material.withAlpha(color, Material.alpha(color) / 255.0F * alpha);
    }

    /**
     * Alpha for filled surfaces (rounded rects, circles, shadows). Kept apart from
     * {@link #applyAlpha(int)} so a translucent panel fades while its labels stay readable.
     *
     * @param value 1 for opaque surfaces, lower for the translucent "glass" look
     */
    public void surfaceAlpha(float value) {
        this.surfaceAlpha = Material.clamp(value, 0.0F, 1.0F);
    }

    private int applySurfaceAlpha(int color) {
        int c = applyAlpha(color);
        if (surfaceAlpha >= 0.999F) {
            return c;
        }
        return Material.withAlpha(c, Material.alpha(c) / 255.0F * surfaceAlpha);
    }

    /** Convenience for drawing the current scheme's shadow colour. */
    public Scheme scheme() {
        return Theme.scheme();
    }
}
