package xyz.daikirai.render;

import java.nio.ByteBuffer;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.entity.RenderManager;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

/** Translucent water often leaves the riverbed in the depth buffer in 1.8.9.
 * Rasterize exposed source blocks only into the SSR depth copy, merging level runs. */
final class WaterSurfaceDepth {
    private int framebuffer;
    private boolean unavailable;
    private int[] spans = new int[0];
    private int size;

    void update(ByteBuffer columns, int side, int minX, int minZ) {
        size = 0;
        for (int z = 0; z < side; z++) {
            for (int x = 0; x < side; x++) {
                int index = 2 * (z * side + x);
                if ((columns.get(index + 1) & 255) != 128) continue;
                int start = x;
                int y = columns.get(index) & 255;
                while (x + 1 < side && (columns.get(index + 3) & 255) == 128
                        && (columns.get(index + 2) & 255) == y) {
                    x++;
                    index += 2;
                }
                if (size == spans.length) spans = java.util.Arrays.copyOf(spans, size * 2 + 256);
                spans[size++] = minX + start;
                spans[size++] = minX + x + 1;
                spans[size++] = y;
                spans[size++] = minZ + z;
            }
        }
    }

    void draw(int depth, RenderManager origin) {
        if (size == 0 || unavailable) return;
        if (framebuffer == 0) {
            framebuffer = OpenGlHelper.glGenFramebuffers();
            OpenGlHelper.glBindFramebuffer(OpenGlHelper.GL_FRAMEBUFFER, framebuffer);
            GL11.glDrawBuffer(GL11.GL_NONE);
            GL11.glReadBuffer(GL11.GL_NONE);
            OpenGlHelper.glFramebufferTexture2D(OpenGlHelper.GL_FRAMEBUFFER, GL30.GL_DEPTH_ATTACHMENT,
                    GL11.GL_TEXTURE_2D, depth, 0);
            if (OpenGlHelper.glCheckFramebufferStatus(OpenGlHelper.GL_FRAMEBUFFER) != OpenGlHelper.GL_FRAMEBUFFER_COMPLETE) {
                unavailable = true;
                return;
            }
        } else {
            OpenGlHelper.glBindFramebuffer(OpenGlHelper.GL_FRAMEBUFFER, framebuffer);
        }
        GL11.glPushAttrib(GL11.GL_DEPTH_BUFFER_BIT);
        GL11.glEnable(GL11.GL_DEPTH_TEST);
        GL11.glDepthFunc(GL11.GL_LESS);
        GL11.glDepthMask(true);
        GL11.glBegin(GL11.GL_QUADS);
        for (int i = 0; i < size; i += 4) {
            double left = spans[i] - origin.viewerPosX;
            double right = spans[i + 1] - origin.viewerPosX;
            double y = spans[i + 2] + 8.0 / 9.0 - origin.viewerPosY;
            double z = spans[i + 3] - origin.viewerPosZ;
            GL11.glVertex3d(left, y, z);
            GL11.glVertex3d(right, y, z);
            GL11.glVertex3d(right, y, z + 1);
            GL11.glVertex3d(left, y, z + 1);
        }
        GL11.glEnd();
        GL11.glPopAttrib();
    }

    void dispose() {
        if (framebuffer > 0) OpenGlHelper.glDeleteFramebuffers(framebuffer);
        framebuffer = 0;
        unavailable = false;
    }
}
