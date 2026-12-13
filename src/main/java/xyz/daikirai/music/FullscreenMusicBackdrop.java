package xyz.daikirai.music;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import javax.imageio.ImageIO;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.texture.DynamicTexture;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import xyz.daikirai.gui.onyx.material.Material;
import xyz.daikirai.gui.onyx.render.Anim;
import xyz.daikirai.gui.onyx.render.Ease;
import xyz.daikirai.gui.onyx.render.Shader;
import xyz.daikirai.gui.onyx.render.UI;

/** Pre-filters one small cover texture per track and crossfades it on the render thread. */
final class FullscreenMusicBackdrop implements AutoCloseable {
    private static final int SIZE = 128;
    private static final int RADIUS = 38;
    private static final float[] KERNEL = gaussianKernel();
    private static final float[] LINEAR = linearChannels();
    private static Shader shader;

    private final Anim fade = new Anim(1.0F);
    private String requested = "";
    private CompletableFuture<BufferedImage> pending;
    private DynamicTexture current;
    private DynamicTexture previous;
    private boolean submitted;
    private float waitingMs;
    private float drift;

    void draw(UI ui, float width, float height, String url, int seed,
              boolean tintArtwork, boolean moving, boolean playing, float delta) {
        ui.gradient4(0, 0, width, height, 0,
                Material.mix(0xFF14121B, seed, 0.14F), 0xFF111018, 0xFF090A10, 0xFF15131B);
        if (shader == null) shader = Shader.load("onyx_music_ambient", "onyx_clouds");
        if (!shader.valid()) return;

        update(url, delta);
        if (current == null && previous == null) return;
        if (moving && playing) drift += delta / 1000.0F;
        float aspect = width / Math.max(1.0F, height);
        float breathing = 0.79F + 0.034F * (float) Math.sin(drift * 0.27F);
        float cropX = breathing * Math.min(1.0F, aspect);
        float cropY = breathing * Math.min(1.0F, 1.0F / aspect);
        float centerX = 0.50F + 0.042F * (float) Math.sin(drift * 0.29F);
        float centerY = 0.50F + 0.046F * (float) Math.sin(drift * 0.21F);

        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
        GlStateManager.enableTexture2D();
        shader.use();
        shader.uniform1i("Sampler0", 0);
        shader.uniform1f("uSaturation", tintArtwork ? 0.83F : 0.0F);
        shader.uniform2f("uCrop", cropX, cropY);
        shader.uniform2f("uCenter", centerX, centerY);
        try {
            float blend = fade.value();
            if (previous != null) drawLayer(previous, width, height, current != null ? 1.0F : 1.0F - blend);
            if (current != null) drawLayer(current, width, height, blend);
        } finally {
            Shader.unbind();
            GlStateManager.disableTexture2D();
        }
    }

    private void update(String url, float delta) {
        if (!requested.equals(url)) {
            if (pending != null) pending.cancel(false);
            pending = null;
            submitted = false;
            requested = url;
            waitingMs = 0.0F;
            if (url.isEmpty()) crossfade(null);
        }
        if (!url.isEmpty() && !submitted) {
            byte[] encoded = CoverCache.encodedCover(url);
            if (encoded != null) {
                submitted = true;
                pending = CompletableFuture.supplyAsync(() -> filter(encoded));
            }
        }
        if (pending != null && pending.isDone()) {
            BufferedImage filtered;
            try {
                filtered = pending.join();
            } catch (CompletionException failure) {
                filtered = null;
            }
            pending = null;
            crossfade(filtered == null ? null : upload(filtered));
        } else if (!url.isEmpty() && (!submitted || pending != null)) {
            waitingMs += delta;
            if (waitingMs >= 1150.0F && current != null) crossfade(null);
        }
        fade.update(delta);
        if (fade.isDone() && previous != null) {
            previous.deleteGlTexture();
            previous = null;
        }
    }

    private void crossfade(DynamicTexture replacement) {
        if (replacement == current) return;
        if (previous != null) previous.deleteGlTexture();
        previous = current;
        current = replacement;
        fade.set(0.0F);
        fade.to(1.0F, previous == null ? 450.0F : 760.0F, Ease.STANDARD);
    }

    private static DynamicTexture upload(BufferedImage image) {
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
        DynamicTexture texture = new DynamicTexture(image);
        GlStateManager.bindTexture(texture.getGlTextureId());
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
        return texture;
    }

    private static void drawLayer(DynamicTexture texture, float width, float height, float opacity) {
        GlStateManager.bindTexture(texture.getGlTextureId());
        shader.uniform1f("uOpacity", opacity);
        GL11.glBegin(GL11.GL_QUADS);
        GL11.glTexCoord2f(0, 0); GL11.glVertex2f(0, 0);
        GL11.glTexCoord2f(0, 1); GL11.glVertex2f(0, height);
        GL11.glTexCoord2f(1, 1); GL11.glVertex2f(width, height);
        GL11.glTexCoord2f(1, 0); GL11.glVertex2f(width, 0);
        GL11.glEnd();
    }

    /** Contiguous Gaussian taps in linear light, run once at a small resolution off the GL thread. */
    private static BufferedImage filter(byte[] encoded) {
        BufferedImage source;
        try {
            source = ImageIO.read(new ByteArrayInputStream(encoded));
        } catch (IOException unreadable) {
            return null;
        }
        if (source == null) return null;
        BufferedImage image = new BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_RGB);
        double scale = SIZE / (double) Math.min(source.getWidth(), source.getHeight());
        int width = (int) Math.ceil(source.getWidth() * scale);
        int height = (int) Math.ceil(source.getHeight() * scale);
        Graphics2D graphics = image.createGraphics();
        try {
            graphics.setColor(new Color(0x15131B));
            graphics.fillRect(0, 0, SIZE, SIZE);
            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            graphics.drawImage(source, (SIZE - width) / 2, (SIZE - height) / 2, width, height, null);
        } finally {
            graphics.dispose();
        }

        int[] pixels = image.getRGB(0, 0, SIZE, SIZE, null, 0, SIZE);
        float[] horizontal = new float[pixels.length * 3];
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                int output = 3 * (y * SIZE + x);
                for (int k = -RADIUS; k <= RADIUS; k++) {
                    int rgb = pixels[y * SIZE + edge(x + k)];
                    float weight = KERNEL[k + RADIUS];
                    horizontal[output] += LINEAR[(rgb >> 16) & 255] * weight;
                    horizontal[output + 1] += LINEAR[(rgb >> 8) & 255] * weight;
                    horizontal[output + 2] += LINEAR[rgb & 255] * weight;
                }
            }
        }
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                float red = 0.0F, green = 0.0F, blue = 0.0F;
                for (int k = -RADIUS; k <= RADIUS; k++) {
                    int input = 3 * (edge(y + k) * SIZE + x);
                    float weight = KERNEL[k + RADIUS];
                    red += horizontal[input] * weight;
                    green += horizontal[input + 1] * weight;
                    blue += horizontal[input + 2] * weight;
                }
                pixels[y * SIZE + x] = 0xFF000000 | (displayChannel(red) << 16)
                        | (displayChannel(green) << 8) | displayChannel(blue);
            }
        }
        image.setRGB(0, 0, SIZE, SIZE, pixels, 0, SIZE);
        return image;
    }

    private static int edge(int p) {
        return Math.max(0, Math.min(SIZE - 1, p));
    }

    private static int displayChannel(float linear) {
        float srgb = linear <= 0.0031308F ? 12.92F * linear
                : 1.055F * (float) Math.pow(linear, 1.0 / 2.4) - 0.055F;
        return Math.min(255, Math.round(srgb * 255.0F));
    }

    private static float[] linearChannels() {
        float[] channels = new float[256];
        for (int i = 0; i < channels.length; i++) {
            float s = i / 255.0F;
            channels[i] = s <= 0.04045F ? s / 12.92F : (float) Math.pow((s + 0.055F) / 1.055F, 2.4);
        }
        return channels;
    }

    private static float[] gaussianKernel() {
        float[] weights = new float[2 * RADIUS + 1];
        float sum = 0.0F;
        for (int i = -RADIUS; i <= RADIUS; i++) {
            float weight = (float) Math.exp(-0.5 * (i / 15.0) * (i / 15.0));
            weights[i + RADIUS] = weight;
            sum += weight;
        }
        for (int i = 0; i < weights.length; i++) weights[i] /= sum;
        return weights;
    }

    @Override
    public void close() {
        if (pending != null) pending.cancel(false);
        if (previous != null) previous.deleteGlTexture();
        if (current != null) current.deleteGlTexture();
        pending = null;
        previous = current = null;
        requested = "";
        submitted = false;
    }
}
