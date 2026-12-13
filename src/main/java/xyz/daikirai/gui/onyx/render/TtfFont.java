package xyz.daikirai.gui.onyx.render;

import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;

import java.awt.Color;
import java.awt.Font;
import java.awt.font.FontRenderContext;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.font.GlyphVector;
import java.awt.font.LineMetrics;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.util.HashMap;
import java.util.Map;

/**
 * TrueType font renderer with a mip-mapped alpha atlas, ported from Onyx's {@code render.font.Ayg}.
 *
 * <p>Glyphs are rasterised at up to 192px through java.awt, packed into an atlas with the same
 * 8px margin the original used and simply downscaled by a matrix for smaller sizes. Keeping the
 * rasteriser, margin and scale identical is what makes the Material type metrics line up with
 * the reference client.</p>
 */
public final class TtfFont {

    private static final int PADDING = 8;
    static final float DRAW_BASELINE = PADDING - 1;
    private static final int MIP_LEVELS = 4;
    private static final int CELL_ALIGNMENT = 1 << (MIP_LEVELS - 1);
    private static final int SAMPLE_INSET = CELL_ALIGNMENT / 2;
    private static final Glyph EMPTY = new Glyph(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F);
    private static final Glyph NO_ATLAS = new Glyph(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F);

    private final Map<Character, Glyph> glyphs = new HashMap<Character, Glyph>();
    private final Map<Character, Float> advances = new HashMap<Character, Float>();
    private final FontRenderContext renderContext = new FontRenderContext(null, true, true);
    private final Font font;
    private final float size;
    private final float scale;
    private final int atlasSize;

    private float ascent;
    private float descent;
    private int texture = -1;
    private int penX;
    private int penY;
    private int rowHeight;
    private boolean full;

    private TtfFont(Font font, float size) {
        this(font, size, 4.0F, 0);
    }

    /**
     * @param size       nominal pixel size the glyph metrics are expressed in
     * @param supersample raster pixels per requested pixel (4 is Onyx's default)
     * @param atlasForce when positive, the atlas is exactly this many pixels; when zero the
     *                   original heuristic picks 512/1024/2048 from the raster size. A CJK face
     *                   needs the explicit 4096: at 48px cells that is ~4000 characters before
     *                   the packer starts dropping glyphs.
     */
    private TtfFont(Font font, float size, float supersample, int atlasForce) {
        this.size = size;
        float raster = Math.min(size * supersample, 192.0F);
        LineMetrics metrics = font.deriveFont(100.0F).getLineMetrics("Ayg", renderContext);
        float nominal = metrics.getAscent() + metrics.getDescent();
        float ratio = nominal <= 0.0F ? 1.0F : 100.0F / nominal;
        this.font = font.deriveFont(raster * ratio);
        this.scale = size / raster;

        int pad = (int) raster + 16;
        int heuristic = Math.max(512, Integer.highestOneBit(pad * 12 - 1) * 2);
        this.atlasSize = atlasForce > 0 ? atlasForce : Math.min(2048, heuristic);

        float capHeight = -pixelBounds('H').y * this.scale;
        float descender = (pixelBounds('p').y + pixelBounds('p').height) * this.scale;
        this.ascent = capHeight > 0.0F ? capHeight : size * 0.72F;
        this.descent = descender > 0.0F ? descender : size * 0.21F;
    }

    /** Loads a TTF from the classpath, falling back to a plain dialog font when missing. */
    public static TtfFont load(String resource, float size) {
        try {
            InputStream in = TtfFont.class.getResourceAsStream(resource);
            if (in == null) {
                throw new IOException("Missing font " + resource);
            }
            try {
                return new TtfFont(Font.createFont(Font.TRUETYPE_FONT, in), size);
            } finally {
                in.close();
            }
        } catch (Exception e) {
            System.err.println("[onyx] failed to load font '" + resource + "': " + e);
            return new TtfFont(new Font("SansSerif", Font.PLAIN, 1), size);
        }
    }

    /**
     * Loads a bundled TTF with an explicit raster ratio and atlas size.
     *
     * <p>Returns {@code null} instead of a dialog-font stand-in, so a caller that prefers the
     * bundled face can fall back to a file on disk.</p>
     */
    public static TtfFont load(String resource, float size, float supersample, int atlasForce) {
        try {
            InputStream in = TtfFont.class.getResourceAsStream(resource);
            if (in == null) {
                return null;
            }
            try {
                return new TtfFont(Font.createFont(Font.TRUETYPE_FONT, in), size, supersample, atlasForce);
            } finally {
                in.close();
            }
        } catch (Exception e) {
            System.err.println("[onyx] failed to load bundled font '" + resource + "': " + e);
            return null;
        }
    }

    /** Loads a TTF from disk; returns {@code null} when the file cannot be read. */
    public static TtfFont loadFile(java.io.File file, float size) {
        return loadFile(file, size, 4.0F, 0);
    }

    /** Loads a TTF from disk with an explicit raster ratio and (when positive) atlas size. */
    public static TtfFont loadFile(java.io.File file, float size, float supersample, int atlasForce) {
        try (InputStream in = new java.io.FileInputStream(file)) {
            return new TtfFont(Font.createFont(Font.TRUETYPE_FONT, in), size, supersample, atlasForce);
        } catch (Exception e) {
            System.err.println("[onyx] failed to load system font " + file + ": " + e);
            return null;
        }
    }

    public float size() {
        return size;
    }

    /** Distance from the top of a line to the baseline, in the requested pixel size. */
    public float ascent() {
        return ascent;
    }

    /** Distance from the baseline to the bottom of a line, in the requested pixel size. */
    public float descent() {
        return descent;
    }

    public float lineHeight() {
        return ascent + descent;
    }

    /** Width of a string at this font's pixel size. */
    public float width(String text) {
        float width = 0.0F;
        for (int i = 0; i < text.length(); i++) {
            width += advance(text.charAt(i));
        }
        return width;
    }

    public boolean has(char c) {
        return font.canDisplay(c);
    }

    /** Measures without allocating or uploading a glyph atlas. */
    public float advance(char c) {
        Float advance = advances.get(Character.valueOf(c));
        if (advance == null) {
            advance = Float.valueOf(font.canDisplay(c)
                    ? font.createGlyphVector(renderContext, new char[]{c}).getGlyphMetrics(0).getAdvanceX() * scale
                    : 0.0F);
            advances.put(Character.valueOf(c), advance);
        }
        return advance.floatValue();
    }

    public Glyph glyph(char c) {
        Glyph glyph = glyphs.get(Character.valueOf(c));
        if (glyph == null) {
            glyph = createGlyph(c);
            glyphs.put(Character.valueOf(c), glyph);
        }
        return glyph;
    }

    /** Keep Minecraft's cache and the driver in sync, even after raw GL calls or glPopAttrib. */
    public void bind() {
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
        OpenGlHelper.setActiveTexture(OpenGlHelper.defaultTexUnit);
        boolean create = texture == -1;
        if (create) {
            texture = GlStateManager.generateTexture();
        }
        GlStateManager.bindTexture(texture);
        // A cache hit can skip the actual bind. Uploading into another texture would leave
        // the newly cached glyphs blank for the rest of the session.
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture);
        if (create) {
            allocateTexture();
        }
    }

    private void bindForDraw() {
        bind();
        GlStateManager.disableTexture2D();
        GlStateManager.enableTexture2D();
    }

    private Rectangle pixelBounds(char c) {
        return font.createGlyphVector(renderContext, new char[]{c}).getPixelBounds(renderContext, 0.0F, 0.0F);
    }

    private Glyph createGlyph(char c) {
        if (!font.canDisplay(c)) {
            return EMPTY;
        }
        GlyphVector vector = font.createGlyphVector(renderContext, new char[]{c});
        float advance = advance(c);
        Rectangle bounds = vector.getPixelBounds(renderContext, 0.0F, 0.0F);

        if (bounds.width <= 0 || bounds.height <= 0) {
            return new Glyph(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, advance);
        }

        // Rasterise the full aligned slot, so every mip contains its transparent trailing pixels.
        int width = align(bounds.width + PADDING * 2);
        int height = align(bounds.height + PADDING * 2);
        if (width > atlasSize || height > atlasSize) {
            return NO_ATLAS;
        }

        // Upload the whole aligned slot, including transparent padding at every mip level.
        BufferedImage image = new BufferedImage(align(width), align(height), BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = image.createGraphics();
        graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        graphics.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        graphics.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        graphics.setColor(Color.WHITE);
        graphics.setFont(font);
        graphics.drawGlyphVector(vector, PADDING - bounds.x, PADDING - bounds.y);
        graphics.dispose();

        int[] slot = allocate(width, height);
        if (slot == null) {
            return NO_ATLAS;
        }
        upload(image, slot[0], slot[1]);

        // Keep bilinear sampling at least half a coarsest-level texel inside the uploaded slot.
        // Move the quad edges along with the UVs to preserve glyph positions and metrics.
        return new Glyph(
                (float) (slot[0] + SAMPLE_INSET) / atlasSize,
                (float) (slot[1] + SAMPLE_INSET) / atlasSize,
                (float) (slot[0] + width - SAMPLE_INSET) / atlasSize,
                (float) (slot[1] + height - SAMPLE_INSET) / atlasSize,
                (bounds.x - PADDING + SAMPLE_INSET) * scale,
                (bounds.y - PADDING + SAMPLE_INSET) * scale,
                (width - 2 * SAMPLE_INSET) * scale,
                (height - 2 * SAMPLE_INSET) * scale,
                advance);
    }

    private static int align(int value) {
        return (value + CELL_ALIGNMENT - 1) & -CELL_ALIGNMENT;
    }

    private int[] allocate(int width, int height) {
        if (full) {
            return null;
        }
        if (penX + width > atlasSize) {
            penX = 0;
            penY += rowHeight;
            rowHeight = 0;
        }
        if (penY + height > atlasSize) {
            full = true;
            System.err.println("[onyx] glyph atlas full at " + atlasSize + "px");
            return null;
        }
        int[] slot = {penX, penY};
        penX += width;
        rowHeight = Math.max(rowHeight, height);
        return slot;
    }

    private void allocateTexture() {
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR_MIPMAP_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_MAX_LEVEL, MIP_LEVELS - 1);
        for (int level = 0; level < MIP_LEVELS; level++) {
            int dimension = atlasSize >> level;
            // Only packed, padded glyph rectangles are sampled. Allocate storage without a
            // full-size Java buffer and upload white RGBA glyphs for desktop and GLES bridges.
            GL11.glTexImage2D(GL11.GL_TEXTURE_2D, level, GL11.GL_RGBA, dimension, dimension, 0,
                    GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, (ByteBuffer) null);
        }
    }

    private void upload(BufferedImage image, int x, int y) {
        int[] pixels = ((DataBufferInt) image.getRaster().getDataBuffer()).getData();
        byte[] alpha = new byte[pixels.length];
        for (int i = 0; i < pixels.length; i++) {
            alpha[i] = (byte) (pixels[i] >>> 24);
        }

        bind();
        int alignment = GL11.glGetInteger(GL11.GL_UNPACK_ALIGNMENT);
        int rowLength = GL11.glGetInteger(GL11.GL_UNPACK_ROW_LENGTH);
        int skipRows = GL11.glGetInteger(GL11.GL_UNPACK_SKIP_ROWS);
        int skipPixels = GL11.glGetInteger(GL11.GL_UNPACK_SKIP_PIXELS);
        try {
            GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT, 1);
            GL11.glPixelStorei(GL11.GL_UNPACK_ROW_LENGTH, 0);
            GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_ROWS, 0);
            GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_PIXELS, 0);
            int w = image.getWidth();
            int h = image.getHeight();
            for (int level = 0; level < MIP_LEVELS; level++) {
                uploadLevel(level, x >> level, y >> level, w, h, alpha);
                if (level < MIP_LEVELS - 1) {
                    alpha = downsample(alpha, w, h, w >> 1, h >> 1);
                    w >>= 1;
                    h >>= 1;
                }
            }
        } finally {
            GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT, alignment);
            GL11.glPixelStorei(GL11.GL_UNPACK_ROW_LENGTH, rowLength);
            GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_ROWS, skipRows);
            GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_PIXELS, skipPixels);
        }
    }

    private void uploadLevel(int level, int x, int y, int width, int height, byte[] data) {
        ByteBuffer buffer = BufferUtils.createByteBuffer(width * height * 4);
        for (byte coverage : data) {
            buffer.put((byte) 255).put((byte) 255).put((byte) 255).put(coverage);
        }
        buffer.flip();
        GL11.glTexSubImage2D(GL11.GL_TEXTURE_2D, level, x, y, width, height,
                GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, buffer);
    }

    private static byte[] downsample(byte[] source, int width, int height, int targetWidth, int targetHeight) {
        byte[] result = new byte[targetWidth * targetHeight];
        for (int y = 0; y < targetHeight; y++) {
            int s0 = Math.min(y * 2, height - 1);
            int s1 = Math.min(y * 2 + 1, height - 1);
            for (int x = 0; x < targetWidth; x++) {
                int c0 = Math.min(x * 2, width - 1);
                int c1 = Math.min(x * 2 + 1, width - 1);
                int sum = (source[s0 * width + c0] & 0xFF)
                        + (source[s0 * width + c1] & 0xFF)
                        + (source[s1 * width + c0] & 0xFF)
                        + (source[s1 * width + c1] & 0xFF);
                result[y * targetWidth + x] = (byte) (sum >> 2);
            }
        }
        return result;
    }

    /** Draws a string at the current matrix origin (baseline at {@code 7 * scale}). */
    public void draw(String text, int color) {
        draw(text, color, DRAW_BASELINE);
    }

    void draw(String text, int color, float baseline) {
        if (text == null || text.isEmpty() || color >>> 24 == 0) {
            return;
        }
        try {
            for (int i = 0; i < text.length(); i++) {
                glyph(text.charAt(i));
            }
            if (texture == -1) {
                return;
            }
            bindForDraw();
            GL11.glColor4f((color >> 16 & 0xFF) / 255.0F, (color >> 8 & 0xFF) / 255.0F,
                    (color & 0xFF) / 255.0F, (color >>> 24) / 255.0F);
            GL11.glBegin(GL11.GL_QUADS);
            float caret = 0.0F;
            for (int i = 0; i < text.length(); i++) {
                Glyph glyph = glyph(text.charAt(i));
                if (!glyph.isEmpty()) {
                    float x0 = caret + glyph.bearingX;
                    float y0 = baseline + glyph.bearingY;
                    float x1 = x0 + glyph.width;
                    float y1 = y0 + glyph.height;
                    GL11.glTexCoord2f(glyph.u0, glyph.v0);
                    GL11.glVertex2f(x0, y0);
                    GL11.glTexCoord2f(glyph.u0, glyph.v1);
                    GL11.glVertex2f(x0, y1);
                    GL11.glTexCoord2f(glyph.u1, glyph.v1);
                    GL11.glVertex2f(x1, y1);
                    GL11.glTexCoord2f(glyph.u1, glyph.v0);
                    GL11.glVertex2f(x1, y0);
                }
                caret += glyph.advance;
            }
            GL11.glEnd();
            GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
            GlStateManager.resetColor();
        } catch (Throwable t) {
            System.err.println("[onyx] font draw failed: " + t);
        }
    }

    /** Draws one GUI-font glyph against an explicit baseline, with Onyx's italic shear. */
    public void drawGlyph(char c, float x, float baseline, float factor, int color, boolean italic) {
        Glyph glyph = glyph(c);
        if (glyph.isEmpty() || texture == -1) {
            return;
        }
        bindForDraw();
        GlStateManager.color((color >> 16 & 255) / 255.0F, (color >> 8 & 255) / 255.0F,
                (color & 255) / 255.0F, (color >>> 24) / 255.0F);
        float x0 = x + glyph.bearingX * factor;
        float y0 = baseline + glyph.bearingY * factor;
        float x1 = x0 + glyph.width * factor;
        float y1 = y0 + glyph.height * factor;
        float topShear = italic ? (baseline - y0) * 0.2F : 0.0F;
        float bottomShear = italic ? (baseline - y1) * 0.2F : 0.0F;
        GL11.glBegin(GL11.GL_QUADS);
        GL11.glTexCoord2f(glyph.u0, glyph.v0);
        GL11.glVertex2f(x0 + topShear, y0);
        GL11.glTexCoord2f(glyph.u0, glyph.v1);
        GL11.glVertex2f(x0 + bottomShear, y1);
        GL11.glTexCoord2f(glyph.u1, glyph.v1);
        GL11.glVertex2f(x1 + bottomShear, y1);
        GL11.glTexCoord2f(glyph.u1, glyph.v0);
        GL11.glVertex2f(x1 + topShear, y0);
        GL11.glEnd();
        // Leave the ambient colour neutral: callers mix glyphs with quads of their own, and a
        // leftover glyph colour is exactly how untinted shapes end up dark.
        GlStateManager.resetColor();
    }

    private static Shader digitBlurShader;

    /** Gaussian coverage for the island's numeric animation, using this face's existing atlas. */
    public void drawBlurredDigit(char digit, int color, float sigma) {
        Glyph g = glyph(digit);
        if (g.isEmpty() || texture == -1 || color >>> 24 == 0) return;
        if (digitBlurShader == null) digitBlurShader = Shader.load("onyx_digit_blur", "onyx_image");
        if (!digitBlurShader.valid() || sigma <= .03F) { draw(String.valueOf(digit), color); return; }
        int program = GL11.glGetInteger(0x8B8D);
        bindForDraw();
        float unit = 1 / (scale * atlasSize), pad = sigma * 3;
        float x0 = g.bearingX - pad, y0 = PADDING - 1 + g.bearingY - pad;
        float x1 = g.bearingX + g.width + pad, y1 = PADDING - 1 + g.bearingY + g.height + pad;
        try {
            digitBlurShader.use(); digitBlurShader.uniform1i("uTexture", 0);
            digitBlurShader.uniform2f("uSigma", sigma * unit, sigma * unit);
            digitBlurShader.uniform4f("uBounds", g.u0, g.v0, g.u1, g.v1);
            GL11.glColor4f((color >> 16 & 255) / 255F, (color >> 8 & 255) / 255F,
                    (color & 255) / 255F, (color >>> 24) / 255F);
            GL11.glBegin(GL11.GL_QUADS);
            GL11.glTexCoord2f(g.u0-pad*unit, g.v0-pad*unit); GL11.glVertex2f(x0,y0);
            GL11.glTexCoord2f(g.u0-pad*unit, g.v1+pad*unit); GL11.glVertex2f(x0,y1);
            GL11.glTexCoord2f(g.u1+pad*unit, g.v1+pad*unit); GL11.glVertex2f(x1,y1);
            GL11.glTexCoord2f(g.u1+pad*unit, g.v0-pad*unit); GL11.glVertex2f(x1,y0);
            GL11.glEnd();
        } finally {
            OpenGlHelper.glUseProgram(program);
            GL11.glColor4f(1,1,1,1); GlStateManager.resetColor();
        }
    }

    /** A single atlas entry. */
    public static final class Glyph {
        public final float u0;
        public final float v0;
        public final float u1;
        public final float v1;
        public final float bearingX;
        public final float bearingY;
        public final float width;
        public final float height;
        public final float advance;

        Glyph(float u0, float v0, float u1, float v1, float bearingX, float bearingY,
              float width, float height, float advance) {
            this.u0 = u0;
            this.v0 = v0;
            this.u1 = u1;
            this.v1 = v1;
            this.bearingX = bearingX;
            this.bearingY = bearingY;
            this.width = width;
            this.height = height;
            this.advance = advance;
        }

        public boolean isEmpty() {
            return width <= 0.0F || height <= 0.0F;
        }
    }
}
