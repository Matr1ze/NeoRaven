package xyz.daikirai.music;

import java.util.Arrays;
import java.util.List;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import xyz.daikirai.gui.onyx.material.Material;
import xyz.daikirai.gui.onyx.render.Shader;
import xyz.daikirai.gui.onyx.render.TtfFont;
import xyz.daikirai.gui.onyx.render.Typeface;
import xyz.daikirai.gui.onyx.render.UI;

/** Draws the existing glyph atlases with a feathered fill and playback-timed glyph movement. */
final class FullscreenLyricText {
    private static Shader shader;

    private FullscreenLyricText() {
    }

    static final class Line {
        final String text;
        final Typeface.Style style;
        final float size;
        final float[] caret;
        final TtfFont[] fonts;
        final Timing[] timings;
        final boolean exactTimings;

        Line(String text, Typeface.Style style, List<LyricWord> words, boolean exactTimings) {
            this.text = text;
            this.style = style;
            this.exactTimings = exactTimings;
            size = style.font().size() * style.scale();
            fonts = new TtfFont[text.length()];
            caret = new float[text.length() + 1];
            for (int i = 0; i < text.length(); i++) {
                char character = text.charAt(i);
                TtfFont font = style.fontFor(character);
                fonts[i] = font;
                caret[i + 1] = caret[i] + font.advance(character) * size / font.size();
            }
            timings = matchTimings(words);
        }

        float width(int start, int end) {
            return caret[end] - caret[start];
        }

        private Timing[] matchTimings(List<LyricWord> words) {
            if (words.isEmpty()) return null;
            StringBuilder source = new StringBuilder();
            for (LyricWord word : words) source.append(word.text);
            if (!source.toString().trim().equals(text)) return null;

            // YRC fragments can include the whitespace that the lyric parser trimmed off the line.
            int leading = 0;
            while (leading < source.length() && source.charAt(leading) <= ' ') leading++;
            int offset = -leading;
            Timing[] result = new Timing[text.length()];
            for (LyricWord word : words) {
                int start = Math.max(0, offset);
                offset += word.text.length();
                int end = Math.min(offset, text.length());
                if (start < end) {
                    Timing timing = new Timing(word, caret[start], width(start, end));
                    Arrays.fill(result, start, end, timing);
                }
            }
            return result;
        }
    }

    static final class Run {
        final Line line;
        final int start;
        final int end;
        final String text;
        private TtfFont.Glyph[] glyphs;

        Run(Line line, int start, int end) {
            this.line = line;
            this.start = start;
            this.end = end;
            this.text = line.text.substring(start, end);
        }

        void draw(UI ui, float x, float centerY, int ink, float opacity, float softness,
                  long position, boolean highlight, boolean animated) {
            if (opacity < 0.005F) return;
            Timing[] timings = highlight ? line.timings : null;
            if (timings == null && softness < 0.035F) {
                ui.text(line.style, text, x, centerY, Material.withAlpha(ink, opacity), UI.ALIGN_LEFT);
                return;
            }

            if (shader == null) shader = Shader.load("onyx_music_lyrics");
            boolean shaderReady = shader.valid();
            GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
            if (glyphs == null) {
                glyphs = new TtfFont.Glyph[end - start];
                for (int i = start; i < end; i++) glyphs[i - start] = line.fonts[i].glyph(line.text.charAt(i));
            }

            float baseline = centerY + line.style.ascent() * 0.5F;
            float alpha = opacity * ui.alpha();
            float red = Material.red(ink) / 255.0F;
            float green = Material.green(ink) / 255.0F;
            float blue = Material.blue(ink) / 255.0F;
            float feather = line.size * 0.43F;
            TtfFont bound = null;
            GlStateManager.enableTexture2D();
            if (shaderReady) {
                shader.use();
                shader.uniform1i("uAtlas", 0);
            }
            try {
                for (int i = start; i < end; i++) {
                    TtfFont.Glyph glyph = glyphs[i - start];
                    if (glyph.isEmpty()) continue;
                    TtfFont font = line.fonts[i];
                    if (bound != font) {
                        if (bound != null) GL11.glEnd();
                        font.bind();
                        GL11.glBegin(GL11.GL_QUADS);
                        bound = font;
                    }

                    Timing timing = timings == null ? null : timings[i];
                    float glyphCenter = (line.caret[i] + line.caret[i + 1]) * 0.5F;
                    float wipe = 1.0F;
                    float lift = 0.0F;
                    float grow = 1.0F;
                    float glow = 0.0F;
                    if (timing != null) {
                        wipe = timing.front(position, feather);
                        if (animated) {
                            float motion = timing.motion(position, glyphCenter);
                            float sustain = line.exactTimings ? timing.sustain : 0.0F;
                            float emphasis = motion * (line.exactTimings ? 1.0F : 0.64F);
                            lift = line.size * emphasis * (0.070F + 0.115F * sustain);
                            grow += emphasis * (0.030F + 0.075F * sustain);
                            glow = emphasis * (0.13F + 0.82F * sustain);
                        }
                    }

                    float fontScale = line.size / font.size();
                    float inkLeft = line.caret[i] + glyph.bearingX * fontScale;
                    float inkTop = glyph.bearingY * fontScale;
                    float glyphW = glyph.width * fontScale;
                    float glyphH = glyph.height * fontScale;
                    float sigma = !shaderReady ? 0.0F : glow > 0.005F ? line.size * 0.079F : softness;
                    float padding = sigma * 2.25F;
                    float left = x + glyphCenter - line.caret[start] + (inkLeft - glyphCenter) * grow - padding;
                    float right = left + glyphW * grow + 2.0F * padding;
                    // Scale around the middle of the glyph's em box, keeping its reading baseline steady.
                    float top = baseline - lift + inkTop * grow + (grow - 1.0F) * line.size * 0.28F - padding;
                    float bottom = top + glyphH * grow + 2.0F * padding;
                    float du = (glyph.u1 - glyph.u0) / (glyphW * grow);
                    float dv = (glyph.v1 - glyph.v0) / (glyphH * grow);
                    float from = timing == null ? 1.0F : (wipe - inkLeft + padding / grow) / feather;
                    float to = timing == null ? 1.0F : (wipe - inkLeft - glyphW - padding / grow) / feather;

                    float brightness = shaderReady || timing == null ? 1.0F : 0.49F + 0.51F * smooth((from + to) * 0.5F);
                    GL11.glColor4f(red, green, blue, alpha * brightness);
                    if (shaderReady) GL13.glMultiTexCoord4f(GL13.GL_TEXTURE1, glyph.u0, glyph.v0, glyph.u1, glyph.v1);
                    vertex(left, top, glyph.u0 - padding * du, glyph.v0 - padding * dv, from, sigma * du, sigma * dv, glow, shaderReady);
                    vertex(left, bottom, glyph.u0 - padding * du, glyph.v1 + padding * dv, from, sigma * du, sigma * dv, glow, shaderReady);
                    vertex(right, bottom, glyph.u1 + padding * du, glyph.v1 + padding * dv, to, sigma * du, sigma * dv, glow, shaderReady);
                    vertex(right, top, glyph.u1 + padding * du, glyph.v0 - padding * dv, to, sigma * du, sigma * dv, glow, shaderReady);
                }
            } finally {
                if (bound != null) GL11.glEnd();
                if (shaderReady) Shader.unbind();
                GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
                GlStateManager.resetColor();
                GlStateManager.disableTexture2D();
            }
        }
    }

    private static void vertex(float x, float y, float u, float v, float wipe,
                               float du, float dv, float glow, boolean shaderReady) {
        GL11.glTexCoord2f(u, v);
        if (shaderReady) GL13.glMultiTexCoord4f(GL13.GL_TEXTURE2, wipe, du, dv, glow);
        GL11.glVertex2f(x, y);
    }

    static float smooth(float fraction) {
        float t = Material.clamp(fraction, 0.0F, 1.0F);
        return t * t * (3.0F - 2.0F * t);
    }

    private static final class Timing {
        final LyricWord word;
        final float left;
        final float width;
        final float sustain;

        Timing(LyricWord word, float left, float width) {
            this.word = word;
            this.left = left;
            this.width = width;
            this.sustain = smooth((word.duration() - 490.0F) / 910.0F);
        }

        float front(long position, float feather) {
            return left + (width + feather) * word.progress(position);
        }

        float motion(long position, float glyphCenter) {
            float character = Material.clamp((glyphCenter - left) / Math.max(width, 1.0F), 0.0F, 1.0F);
            double start = word.startMs + word.duration() * (0.08 + character * 0.75);
            float rise = smooth((float) (position - start) / 165.0F);
            float settle = 1.0F - smooth((position - word.endMs - 45.0F) / 395.0F);
            return rise * settle;
        }
    }
}
