package xyz.daikirai.gui.onyx.render;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.texture.TextureUtil;
import net.minecraft.client.shader.Framebuffer;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.lwjgl.opengl.Display;
import org.lwjgl.opengl.EXTBlendColor;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL20;
import xyz.daikirai.gui.onyx.material.Theme;

/** Builds a small blur pyramid from the world before Forge starts drawing the HUD. */
public final class HudBlur {
    private static final int DOWN = 0, UP = 1, COPY = 2, HIGHLIGHTS = 3;
    private final Target[] levels = {new Target(), new Target(), new Target(), new Target(), new Target(), new Target()};
    private final Target highlights = new Target(), bloomScratch = new Target();
    private Shader shader;
    private boolean failed;
    private static int texture, bloom;
    private static boolean layered;

    static int bloomTexture() { return bloom; }

    public static boolean layered() { return layered && Theme.hudBlurBloom() && texture > 0; }

    public static int texture() {
        return Theme.softHudBlur() || Theme.hudBlurBloom() ? texture : 0;
    }

    @SubscribeEvent
    public void beginFrame(TickEvent.RenderTickEvent event) {
        if (event.phase != TickEvent.Phase.START) return;
        texture = bloom = 0;
        layered = false;
        if (!Theme.hudBlurBloom() && !Theme.softHudBlur()) {
            for (Target level : levels) level.release();
        } else {
            if (!Theme.hudBlurBloom() || Theme.hudBlurStrength() >= 0.2F) levels[0].release();
            if (!Theme.hudBlurBloom()) {
                levels[4].release();
                levels[5].release();
            }
        }
        if ((!Theme.hudBlurBloom() || Theme.hudBloomStrength() == 0F) && highlights.texture > 0) {
            highlights.release();
            bloomScratch.release();
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void capture(RenderGameOverlayEvent.Pre event) {
        if (event.type != RenderGameOverlayEvent.ElementType.ALL || texture() > 0 || failed
                || (!Theme.softHudBlur() && !Theme.hudBlurBloom()) || !OpenGlHelper.isFramebufferEnabled() || !Display.isVisible()) return;
        Framebuffer scene = Minecraft.getMinecraft().getFramebuffer();
        if (scene == null || scene.framebufferTexture <= 0) return;
        if (shader == null) shader = Shader.load("onyx_hud_blur", "onyx_hud_blur");
        if (!shader.valid()) return;

        int framebuffer = GL11.glGetInteger(Blur.FRAMEBUFFER_BINDING);
        int program = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
        int unit = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
        int binding = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_VIEWPORT_BIT | GL11.GL_COLOR_BUFFER_BIT);
        try {
            GL11.glDisable(GL11.GL_BLEND);
            GL11.glDisable(GL11.GL_ALPHA_TEST);
            GL11.glDisable(GL11.GL_DEPTH_TEST);
            GL11.glDisable(GL11.GL_SCISSOR_TEST);
            GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glColorMask(true, true, true, true);
            shader.use();
            shader.uniform1i("Sampler0", 0);
            layered = Theme.hudBlurBloom();
            if (layered && Theme.hudBloomStrength() > 0F) {
                // Extract highlights before the main blur. Bloom spread is independent of its depth.
                highlights.resize(scene.framebufferWidth / 4, scene.framebufferHeight / 4);
                bloomScratch.resize(scene.framebufferWidth / 8, scene.framebufferHeight / 8);
                pass(scene.framebufferTexture, scene.framebufferTextureWidth, scene.framebufferTextureHeight, highlights, HIGHLIGHTS);
                pass(highlights, bloomScratch, DOWN);
                pass(bloomScratch, highlights, UP);
                bloom = highlights.texture;
            }
            float amount = layered ? Theme.hudBlurStrength() * (levels.length - 1) : 3.0F;
            texture = pyramid(scene, amount);
        } catch (RuntimeException e) {
            failed = true;
            texture = bloom = 0;
            for (Target level : levels) level.release();
            highlights.release();
            bloomScratch.release();
            System.err.println("[onyx] HUD blur unavailable: " + e);
        } finally {
            OpenGlHelper.glBindFramebuffer(OpenGlHelper.GL_FRAMEBUFFER, framebuffer);
            GL11.glPopAttrib();
            OpenGlHelper.glUseProgram(program);
            GlStateManager.bindTexture(binding);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, binding);
            GlStateManager.setActiveTexture(unit);
        }
    }

    private int pyramid(Framebuffer scene, float amount) {
        int deepest = (int) Math.ceil(amount);
        int output = amount < 1F ? 0 : 1;
        for (int i = output; i <= deepest; i++) {
            levels[i].resize(scene.framebufferWidth >> i, scene.framebufferHeight >> i);
            if (i <= 1) {
                pass(scene.framebufferTexture, scene.framebufferTextureWidth, scene.framebufferTextureHeight,
                        levels[i], i == 0 ? COPY : DOWN);
            } else {
                pass(levels[i - 1], levels[i], DOWN);
            }
        }

        // Interpolate the two closest radii in the first reconstruction pass, before
        // overwriting the finer level. This keeps slider changes continuous at each octave.
        float fraction = amount - (int) amount;
        for (int i = deepest; i > output; --i) {
            if (i == deepest && fraction > 0F) {
                GL11.glEnable(GL11.GL_BLEND);
                GL14.glBlendColor(0F, 0F, 0F, fraction);
                GL11.glBlendFunc(EXTBlendColor.GL_CONSTANT_ALPHA_EXT, EXTBlendColor.GL_ONE_MINUS_CONSTANT_ALPHA_EXT);
            }
            // At level one the panel itself does the bilinear reconstruction. Match that
            // filter below the boundary instead of adding a second blur just before it.
            pass(levels[i], levels[i - 1], i == 1 ? COPY : UP);
            GL11.glDisable(GL11.GL_BLEND);
        }
        return levels[output].texture;
    }

    private void pass(Target source, Target target, int filter) {
        pass(source.texture, source.width, source.height, target, filter);
    }

    private void pass(int source, int width, int height, Target target, int filter) {
        OpenGlHelper.glBindFramebuffer(OpenGlHelper.GL_FRAMEBUFFER, target.framebuffer);
        GL11.glViewport(0, 0, target.width, target.height);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, source);
        shader.uniform2f("uTexel", 1.0F / width, 1.0F / height);
        shader.uniform1i("uFilter", filter);
        GL11.glBegin(GL11.GL_QUADS);
        GL11.glVertex2f(-1, -1);
        GL11.glVertex2f(1, -1);
        GL11.glVertex2f(1, 1);
        GL11.glVertex2f(-1, 1);
        GL11.glEnd();
    }

    private static final class Target {
        private int framebuffer;
        private int texture;
        private int width;
        private int height;

        private void resize(int w, int h) {
            w = Math.max(1, w);
            h = Math.max(1, h);
            if (texture > 0 && w == width && h == height) return;
            release();
            width = w;
            height = h;
            texture = Blur.createTexture(w, h);
            framebuffer = Blur.createFramebuffer(texture);
            if (framebuffer <= 0) throw new IllegalStateException("could not create HUD blur target");
        }

        private void release() {
            if (framebuffer > 0) OpenGlHelper.glDeleteFramebuffers(framebuffer);
            if (texture > 0) TextureUtil.deleteTexture(texture);
            framebuffer = texture = 0;
        }
    }
}
