package xyz.daikirai.gui.onyx.menu;

import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.Display;
import org.lwjgl.opengl.GL12;
import xyz.daikirai.gui.onyx.menu.splash.dungeons.Chime;
import xyz.daikirai.gui.onyx.menu.splash.dungeons.LogoAnimation;
import xyz.daikirai.gui.onyx.menu.splash.pixel.PixelAnimation;

import java.io.IOException;
import java.nio.IntBuffer;

import static org.lwjgl.opengl.GL11.*;

/** Shared LWJGL 2 presentation for the DungeonsSplash and PixelSplash rasterizers. */
final class SplashOverlay {
    private final LogoAnimation dungeons;
    private final PixelAnimation pixel;
    private final Texture[] textures;
    private final int textureLimit;
    private long started;
    private final boolean fade;
    private Chime chime;
    private IntBuffer upload;
    private long ending;
    private boolean blackPresented;

    SplashOverlay(MenuStyle style) throws IOException {
        textureLimit = glGetInteger(GL_MAX_TEXTURE_SIZE);
        if (style == MenuStyle.MINECRAFT) {
            if (textureLimit < 384) throw new IllegalStateException("Dungeons texture too large");
            dungeons = new LogoAnimation();
            pixel = null;
            fade = !"false".equalsIgnoreCase(System.getProperty("dungeonsSplash.fade"));
        } else {
            dungeons = null;
            pixel = new PixelAnimation(pixelScale(), !"false".equalsIgnoreCase(System.getProperty("pixelSplash.android")));
            for (PixelAnimation.Tile tile : pixel.tiles()) {
                if (Math.max(tile.width, tile.height) > textureLimit) {
                    throw new IllegalStateException("Pixel texture too large");
                }
            }
            fade = false;
        }
        textures = new Texture[pixel == null ? 1 : pixel.tiles().length];
        for (int i = 0; i < textures.length; i++) textures[i] = new Texture();
    }

    private static double pixelScale() {
        try {
            return Double.parseDouble(System.getProperty("pixelSplash.scale", "1"));
        } catch (NumberFormatException ignored) {
            return 1;
        }
    }

    /** Let Forge keep swapping frames during the five-frame fade, even on a short load. */
    boolean allowExit() {
        if (!fade || started == 0 || blackPresented) return true;
        long now = System.nanoTime();
        if (ending == 0) ending = now;
        // Bound the wait if the display was minimized and no frame can be presented.
        return (now - ending) * 1e-9 >= LogoAnimation.FADE_SECONDS + 0.04;
    }

    void draw() {
        int width = Display.getWidth();
        int height = Display.getHeight();
        if (width <= 0 || height <= 0) return;
        long now = System.nanoTime();
        double time = started == 0 ? 0 : (now - started) * 1e-9;
        glPushAttrib(GL_ALL_ATTRIB_BITS);
        glPushClientAttrib(GL_CLIENT_PIXEL_STORE_BIT);
        glMatrixMode(GL_PROJECTION);
        glPushMatrix();
        glLoadIdentity();
        glOrtho(0, width, height, 0, -1, 1);
        glMatrixMode(GL_MODELVIEW);
        glPushMatrix();
        glLoadIdentity();
        glMatrixMode(GL_TEXTURE);
        glPushMatrix();
        glLoadIdentity();
        try {
            glDisable(GL_DEPTH_TEST);
            glDisable(GL_ALPHA_TEST);
            glDisable(GL_LIGHTING);
            glDisable(GL_CULL_FACE);
            glDisable(GL_BLEND);
            glDisable(GL_SCISSOR_TEST);
            glDisable(GL_FOG);
            glColorMask(true, true, true, true);
            glViewport(0, 0, width, height);
            glEnable(GL_TEXTURE_2D);
            glTexEnvi(GL_TEXTURE_ENV, GL_TEXTURE_ENV_MODE, GL_REPLACE);
            glPixelStorei(GL_UNPACK_ALIGNMENT, 4);
            glPixelStorei(GL_UNPACK_ROW_LENGTH, 0);
            glPixelStorei(GL_UNPACK_SKIP_ROWS, 0);
            glPixelStorei(GL_UNPACK_SKIP_PIXELS, 0);
            if (dungeons != null) {
                double exit = ending == 0 ? -1 : (now - ending) * 1e-9;
                drawDungeons(width, height, time, exit);
            } else {
                drawPixel(width, height, time);
            }
        } finally {
            glPopMatrix();
            glMatrixMode(GL_MODELVIEW);
            glPopMatrix();
            glMatrixMode(GL_PROJECTION);
            glPopMatrix();
            glPopClientAttrib();
            glPopAttrib();
        }
        // Lazy class loading, the first rasterization and the GL upload can all stall at boot.
        // Start the timeline only once the opening frame is ready to present.
        if (started == 0) {
            started = System.nanoTime();
            if (dungeons != null && Boolean.getBoolean("dungeonsSplash.sound")) {
                chime = Chime.start(started);
            }
        }
    }

    private void drawDungeons(int width, int height, double time, double exit) {
        int renderWidth = Math.min(width, (textureLimit / 24) * 40);
        if (dungeons.renderLoading(time, exit, renderWidth, height)) {
            upload(textures[0], dungeons.width(), dungeons.height(), dungeons.pixels());
        }
        int rgb = dungeons.background();
        glClearColor((rgb >> 16 & 255) / 255F, (rgb >> 8 & 255) / 255F, (rgb & 255) / 255F, 1);
        glClear(GL_COLOR_BUFFER_BIT);
        float scale = (float) LogoAnimation.fit(width, height);
        float w = 768 * scale;
        float h = 224 * scale;
        textures[0].draw((width - w) / 2, (height - h) / 2, w, h);
        blackPresented = exit >= LogoAnimation.FADE_SECONDS;
    }

    private void drawPixel(int width, int height, double time) {
        pixel.render(time, width, height);
        glClearColor(0, 0, 0, 1);
        glClear(GL_COLOR_BUFFER_BIT);
        PixelAnimation.Tile[] tiles = pixel.tiles();
        for (int i = 0; i < tiles.length; i++) {
            PixelAnimation.Tile tile = tiles[i];
            if (!tile.visible) continue;
            Texture texture = textures[i];
            if (texture.revision != tile.revision) {
                upload(texture, tile.width, tile.height, tile.pixels);
                texture.revision = tile.revision;
            }
            texture.draw(tile.left, tile.top, tile.drawWidth, tile.drawHeight);
        }
    }

    private void upload(Texture texture, int width, int height, int[] pixels) {
        if (upload == null || upload.capacity() < pixels.length) {
            upload = BufferUtils.createIntBuffer(pixels.length);
        }
        upload.clear();
        upload.put(pixels);
        upload.flip();
        if (texture.id == 0) {
            texture.id = glGenTextures();
            if (texture.id == 0) throw new IllegalStateException("Could not allocate splash texture");
            glBindTexture(GL_TEXTURE_2D, texture.id);
            glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR);
            glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR);
            glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
            glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
        } else {
            glBindTexture(GL_TEXTURE_2D, texture.id);
        }
        if (texture.width != width || texture.height != height) {
            glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA8, width, height, 0,
                    GL12.GL_BGRA, GL12.GL_UNSIGNED_INT_8_8_8_8_REV, upload);
            texture.width = width;
            texture.height = height;
        } else {
            glTexSubImage2D(GL_TEXTURE_2D, 0, 0, 0, width, height,
                    GL12.GL_BGRA, GL12.GL_UNSIGNED_INT_8_8_8_8_REV, upload);
        }
    }

    void close() {
        if (chime != null) chime.stop();
        for (Texture texture : textures) {
            if (texture.id != 0) glDeleteTextures(texture.id);
        }
    }

    private static final class Texture {
        int id;
        int width;
        int height;
        int revision = -1;

        void draw(float x, float y, float w, float h) {
            glBindTexture(GL_TEXTURE_2D, id);
            glBegin(GL_QUADS);
            glTexCoord2f(0, 0);
            glVertex2f(x, y);
            glTexCoord2f(1, 0);
            glVertex2f(x + w, y);
            glTexCoord2f(1, 1);
            glVertex2f(x + w, y + h);
            glTexCoord2f(0, 1);
            glVertex2f(x, y + h);
            glEnd();
        }
    }
}
