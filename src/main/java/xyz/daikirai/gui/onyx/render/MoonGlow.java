package xyz.daikirai.gui.onyx.render;

import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.shader.Framebuffer;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import xyz.daikirai.util.RenderUtils;

/** Distance-based outer rim followed by Moon's half-size Kawase glow. */
public final class MoonGlow {
    private static Shader jump, edge, down, up;
    private final Framebuffer[] buffers = new Framebuffer[7];

    public void release() {
        for (int i = 0; i < buffers.length; i++) {
            if (buffers[i] != null) buffers[i].deleteFramebuffer();
            buffers[i] = null;
        }
    }

    private Framebuffer bind(int index, int w, int h) {
        Framebuffer fb = buffers[index];
        if (fb == null || fb.framebufferWidth != w || fb.framebufferHeight != h) {
            if (fb != null) fb.deleteFramebuffer();
            buffers[index] = fb = new Framebuffer(w, h, false);
            fb.setFramebufferFilter(index < 2 ? GL11.GL_NEAREST : GL11.GL_LINEAR);
            GlStateManager.bindTexture(fb.framebufferTexture);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
            GlStateManager.disableDepth();
        }
        fb.bindFramebuffer(true);
        return fb;
    }

    private static void draw(int texture) {
        GlStateManager.bindTexture(texture);
        RenderUtils.quad(-1, -1, 2, 2);
    }

    private static void restore(int output, int w, int h) {
        OpenGlHelper.glBindFramebuffer(OpenGlHelper.GL_FRAMEBUFFER, output);
        GlStateManager.viewport(0, 0, w, h);
        GlStateManager.enableBlend();
    }

    // Both callers provide an origin-aligned full target and standard source-alpha blending.
    public boolean render(int mask, int w, int h, int rgb, int radius, int passes, float offset,
                          float exposure, boolean cut) {
        if (jump == null) {
            jump = Shader.load("moon_glow_jump", "onyx_jump_glass");
            edge = Shader.load("moon_glow_edge", "onyx_jump_glass");
            down = Shader.load("clickgui_transition_blur", "box_blur");
            up = Shader.load("moon_glow_up", "onyx_jump_glass");
        }
        if (!jump.valid() || !edge.valid() || !down.valid() || !up.valid()) return false;
        int output = GL11.glGetInteger(0x8CA6);
        int mode = GL11.glGetInteger(GL11.GL_MATRIX_MODE);
        boolean dither = GL11.glIsEnabled(GL11.GL_DITHER);
        GlStateManager.setActiveTexture(OpenGlHelper.lightmapTexUnit);
        int lightmap = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        GlStateManager.bindTexture(mask);
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
        GlStateManager.matrixMode(GL11.GL_PROJECTION);
        GlStateManager.pushMatrix();
        GlStateManager.loadIdentity();
        // RenderUtils.quad uses GUI coordinates (v=0 on the bottom vertex).
        GlStateManager.ortho(-1, 1, 1, -1, -1, 1);
        GlStateManager.matrixMode(GL11.GL_MODELVIEW);
        GlStateManager.pushMatrix();
        GlStateManager.loadIdentity();
        try {
            GL11.glDisable(GL11.GL_DITHER);
            GlStateManager.disableBlend();
            jump.use();
            jump.uniform1i("source", 0);
            jump.uniform2f("pixel", 1F / w, 1F / h);
            int src = mask;
            int next = 0;
            for (int step = Integer.highestOneBit(radius); step > 0; step >>= 1) {
                Framebuffer dest = bind(next, w, h);
                jump.uniform1i("first", src == mask ? 1 : 0);
                jump.uniform1f("stride", step);
                draw(src);
                src = dest.framebufferTexture;
                next ^= 1;
            }
            edge.use();
            edge.uniform1i("source", 0);
            edge.uniform1f("radius", radius);
            Framebuffer rim = bind(next, w, h);
            draw(src);

            down.use();
            down.uniform1i("Sampler0", 0);
            Framebuffer half = bind(2, w / 2, h / 2);
            down.uniform2f("uStep", offset * .5F / half.framebufferWidth, offset * .5F / half.framebufferHeight);
            draw(rim.framebufferTexture);
            src = half.framebufferTexture;

            up.use();
            up.uniform1i("source", 0);
            up.uniform1i("mask", 1);
            up.uniform1i("cut", 0);
            up.uniform1f("exposure", 1);
            up.uniform3f("tint", (rgb >> 16 & 255) / 255F, (rgb >> 8 & 255) / 255F, (rgb & 255) / 255F);
            for (int i = passes - 1; i > 0; --i) {
                Framebuffer dest = bind(2 + i, Math.max(1, w >> i), Math.max(1, h >> i));
                up.uniform2f("delta", .5F * offset / dest.framebufferWidth, .5F * offset / dest.framebufferHeight);
                draw(src);
                src = dest.framebufferTexture;
            }
            restore(output, w, h);
            up.uniform2f("delta", .5F * offset / w, .5F * offset / h);
            up.uniform1f("exposure", exposure);
            up.uniform1i("cut", cut ? 1 : 0);
            draw(src);
            return true;
        } finally {
            Shader.unbind();
            restore(output, w, h);
            GlStateManager.bindTexture(0);
            GlStateManager.setActiveTexture(OpenGlHelper.lightmapTexUnit);
            GlStateManager.bindTexture(lightmap);
            GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
            if (dither) GL11.glEnable(GL11.GL_DITHER);
            GlStateManager.popMatrix();
            GlStateManager.matrixMode(GL11.GL_PROJECTION);
            GlStateManager.popMatrix();
            GlStateManager.matrixMode(mode);
        }
    }
}
