package xyz.daikirai.gui.onyx.render;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiIngameMenu;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.shader.Framebuffer;
import net.minecraftforge.client.ForgeHooksClient;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL14;
import xyz.daikirai.gui.onyx.hud.FloatingChest;
import xyz.daikirai.module.render.CustomGuiModule;
import xyz.daikirai.module.render.WatermarkModule;

import java.nio.IntBuffer;

/** Animates the GUI foreground while keeping its world background full-screen. */
public final class GuiOpenAnimation {
    private static final IntBuffer VIEWPORT = BufferUtils.createIntBuffer(16);
    private static final Anim OPEN = new Anim(1.0F);
    private static GuiScreen screen;
    private static Framebuffer target;
    private static final int MAX_LEVELS = 8;
    private static final float OFFSET = 2.5F;
    private static final Framebuffer[] levels = new Framebuffer[MAX_LEVELS];
    private static Shader mixShader;
    private static Shader clickBlurShader;
    private static boolean blurTargetFailed;
    private static long lastFrame;
    private static float scale = 1.0F;
    private static boolean targetFailed;
    private static GuiScreen foreground;
    private static float backgroundAlpha = 1.0F;

    private GuiOpenAnimation() {
    }

    private static boolean supported(GuiScreen screen) {
        return screen instanceof GuiContainer || screen instanceof GuiIngameMenu;
    }

    // Keep only pixels after vanilla closes the container. Never call into the closed screen.
    private static Framebuffer panelTarget;
    private static boolean captured;
    private static Class<?> panelType;
    private static java.lang.ref.WeakReference<net.minecraft.world.World> panelWorld;
    private static long closingAt;
    private static float closingFrom, closingDuration;

    private static float closingProgress(long now) {
        return closingAt == 0L ? 0.0F : Math.max(0.0F,
                closingFrom - (now - closingAt) / (closingDuration * 1000000.0F));
    }

    public static void drawClosing() {
        if (closingAt == 0L) return;
        Minecraft mc = Minecraft.getMinecraft();
        float raw = closingProgress(System.nanoTime());
        if (raw <= 0 || mc.currentScreen != null || mc.theWorld == null || panelWorld.get() != mc.theWorld
                || !CustomGuiModule.animatesScreens() || !CustomGuiModule.blurOpening()
                || !OpenGlHelper.isFramebufferEnabled() || panelTarget == null
                || panelTarget.framebufferWidth != mc.displayWidth || panelTarget.framebufferHeight != mc.displayHeight) {
            closingAt = 0L;
            return;
        }
        float visible = ClickGuiBlur.eased(raw);
        Framebuffer previous = target;
        target = panelTarget;
        try {
            boolean glass = panelType != null && GuiContainer.class.isAssignableFrom(panelType)
                    && CustomGuiModule.containerGlass();
            if (glass) {
                net.minecraft.client.gui.ScaledResolution size = new net.minecraft.client.gui.ScaledResolution(mc);
                mc.entityRenderer.setupOverlayRendering();
                ContainerGlass.backdrop(size.getScaledWidth(), size.getScaledHeight(), visible);
            }
            compositeBlurred(mc.displayWidth, mc.displayHeight, visible, ClickGuiBlur.zoom(visible), !glass);
        } finally {
            target = previous;
        }
    }

    private static final class Scrim extends net.minecraft.client.gui.Gui {
        void draw(int width, int height, float alpha) {
            drawGradientRect(0, 0, width, height, Math.round(192 * alpha) << 24 | 0x101010,
                    Math.round(208 * alpha) << 24 | 0x101010);
        }
    }

    private static final Scrim SCRIM = new Scrim();

    public static void opened(GuiScreen next) {
        if (next == screen) return;
        long now = System.nanoTime();
        boolean animate = CustomGuiModule.animatesScreens();
        boolean blur = animate && CustomGuiModule.blurOpening();
        float resume = blur && next != null && next.getClass() == panelType
                && panelWorld.get() == Minecraft.getMinecraft().theWorld ? closingProgress(now) : 0.0F;
        closingAt = 0L;
        if (next == null && captured && blur && screen != null && CustomGuiModule.openDuration() > 0) {
            closingFrom = OPEN.progress();
            closingDuration = CustomGuiModule.openDuration();
            closingAt = now;
        }
        captured = false;
        screen = next;
        scale = 1.0F;
        lastFrame = 0L;
        animate &= supported(next);
        OPEN.set(animate ? 0.0F : 1.0F);
        if (animate) {
            OPEN.to(1.0F, CustomGuiModule.openDuration(), Ease.EMPHASIZED);
            if (resume > 0) {
                OPEN.update(resume * CustomGuiModule.openDuration());
                scale = ClickGuiBlur.zoom(ClickGuiBlur.eased(resume));
                lastFrame = now;
            }
        }
    }

    public static void reset() {
        closingAt = 0L;
        captured = false;
        panelType = null;
        panelWorld = null;
        if (panelTarget != null) panelTarget.deleteFramebuffer();
        panelTarget = null;
        screen = null;
        scale = 1.0F;
        lastFrame = 0L;
        OPEN.set(1.0F);
        if (target != null) {
            target.deleteFramebuffer();
            target = null;
        }
        releaseLevels();
        targetFailed = false;
        blurTargetFailed = false;
    }

    /** The inner draw runs Forge's normal Pre/Post events once, inside the foreground transform. */
    public static boolean drawTransition(GuiScreen gui, int mouseX, int mouseY, float partialTicks) {
        if (foreground != null) return false;
        if (ClickGuiBlur.enabled(gui)) {
            drawForeground(gui, mouseX(gui, mouseX), mouseY(gui, mouseY), partialTicks);
            return true;
        }
        if (!supported(gui) || !CustomGuiModule.animatesScreens()) return false;
        if (screen != gui) opened(gui);
        captured = false;
        boolean blur = CustomGuiModule.blurOpening();
        if (OPEN.isDone() && !blur) return false;
        // Replacement cards own their animation and do not dim the world.
        if (gui == Minecraft.getMinecraft().currentScreen && (WatermarkModule.replacesChestScreen()
                || FloatingChest.replacesScreen())) {
            scale = 1.0F;
            OPEN.set(1.0F);
            return false;
        }
        Framebuffer previous = target;
        if (blur) target = panelTarget;
        GuiFont.begin();
        try {
            long now = System.nanoTime();
            OPEN.update(lastFrame == 0L ? 16.0F : Math.min((now - lastFrame) / 1000000.0F, 100.0F));
            lastFrame = now;
            if (OPEN.isDone() && !blur) {
                scale = 1.0F;
                return false;
            }
            float progress = blur ? ClickGuiBlur.eased(OPEN.progress()) : OPEN.value();
            scale = blur ? ClickGuiBlur.zoom(progress)
                    : CustomGuiModule.openScale() + (1.0F - CustomGuiModule.openScale()) * progress;
            int x = mouseX(gui, mouseX);
            int y = mouseY(gui, mouseY);
            boolean fade = (blur || CustomGuiModule.openFade()) && !targetFailed && OpenGlHelper.isFramebufferEnabled();
            drawBackground(gui, fade ? progress : 1.0F);
            if (!fade || !capture(() -> drawForeground(gui, x, y, partialTicks))) {
                drawScaled(gui, x, y, partialTicks);
            } else if (blur) {
                if (screen == gui) {
                    captured = true;
                    panelType = gui.getClass();
                    Minecraft mc = Minecraft.getMinecraft();
                    if (panelWorld == null || panelWorld.get() != mc.theWorld)
                        panelWorld = new java.lang.ref.WeakReference<>(mc.theWorld);
                }
                compositeBlurred(gui.width, gui.height, progress, scale, false);
            } else {
                composite(gui.width, gui.height, scale, progress, 0.0F, 0.0F);
            }
            return true;
        } finally {
            if (blur) {
                panelTarget = target;
                target = previous;
            }
            GuiFont.end();
        }
    }

    private static void drawBackground(GuiScreen gui, float alpha) {
        float previous = backgroundAlpha;
        backgroundAlpha = alpha;
        try {
            gui.drawWorldBackground(0);
        } finally {
            backgroundAlpha = previous;
        }
    }

    /** Draw the container backdrop once, outside the animated foreground capture. */
    public static boolean skipsBackground(GuiScreen gui) {
        if (gui == foreground) return true;
        if (!(gui instanceof GuiContainer) || Minecraft.getMinecraft().theWorld == null) return false;
        if (gui == Minecraft.getMinecraft().currentScreen && xyz.daikirai.client.Overlay.chestHud()) return true;
        if (!CustomGuiModule.containerGlass()) return false;
        ContainerGlass.backdrop(gui.width, gui.height, backgroundAlpha);
        return true;
    }

    public static int backgroundColor(int color) {
        return color & 0xFFFFFF | Math.round((color >>> 24) * backgroundAlpha) << 24;
    }

    private static void drawForeground(GuiScreen gui, int mouseX, int mouseY, float partialTicks) {
        GuiScreen previous = foreground;
        foreground = gui;
        try {
            ForgeHooksClient.drawScreen(gui, mouseX, mouseY, partialTicks);
        } finally {
            foreground = previous;
        }
    }

    private static void drawScaled(GuiScreen gui, int mouseX, int mouseY, float partialTicks) {
        GlStateManager.pushMatrix();
        try {
            GlStateManager.translate(gui.width / 2.0F, gui.height / 2.0F, 0.0F);
            GlStateManager.scale(scale, scale, 1.0F);
            GlStateManager.translate(-gui.width / 2.0F, -gui.height / 2.0F, 0.0F);
            drawForeground(gui, mouseX, mouseY, partialTicks);
        } finally {
            GlStateManager.popMatrix();
        }
    }

    static void drawBlurred(int width, int height, Runnable drawPanels, float visibility, float zoom) {
        if (!OpenGlHelper.isFramebufferEnabled() || targetFailed || !capture(drawPanels)) {
            drawPanels.run();
            return;
        }
        compositeBlurred(width, height, visibility, zoom, false);
    }

    private static void compositeBlurred(int width, int height, float visibility, float zoom, boolean closing) {
        float alpha = Math.min(1.0F, 1.5F * visibility);
        float amount = MAX_LEVELS * (float) Math.sqrt(Math.max(0.0F, 1.0F - visibility));
        composite(width, height, zoom, alpha, amount, closing ? visibility : 0.0F);
    }

    private static boolean capture(Runnable draw) {
        Minecraft mc = Minecraft.getMinecraft();
        int previous = GL11.glGetInteger(0x8CA6);
        VIEWPORT.clear();
        GL11.glGetInteger(GL11.GL_VIEWPORT, VIEWPORT);
        int vx = VIEWPORT.get(0), vy = VIEWPORT.get(1), vw = VIEWPORT.get(2), vh = VIEWPORT.get(3);
        boolean ready = false;
        try {
            try {
                if (target == null) {
                    target = new Framebuffer(mc.displayWidth, mc.displayHeight, true);
                    target.setFramebufferColor(0, 0, 0, 0);
                    target.setFramebufferFilter(GL11.GL_LINEAR);
                } else if (target.framebufferWidth != mc.displayWidth || target.framebufferHeight != mc.displayHeight) {
                    releaseLevels();
                    target.createBindFramebuffer(mc.displayWidth, mc.displayHeight);
                    target.setFramebufferFilter(GL11.GL_LINEAR);
                }
                boolean scissor = GL11.glIsEnabled(GL11.GL_SCISSOR_TEST);
                if (scissor) GL11.glDisable(GL11.GL_SCISSOR_TEST);
                try {
                    target.framebufferClear();
                } finally {
                    if (scissor) GL11.glEnable(GL11.GL_SCISSOR_TEST);
                }
                target.bindFramebuffer(true);
                ready = true;
            } catch (Throwable error) {
                targetFailed = true;
                System.err.println("[onyx] GUI animation fell back to scaling: " + error);
                if (target != null) {
                    target.deleteFramebuffer();
                    target = null;
                }
            }
            if (ready) draw.run();
        } finally {
            OpenGlHelper.glBindFramebuffer(OpenGlHelper.GL_FRAMEBUFFER, previous);
            GlStateManager.viewport(vx, vy, vw, vh);
        }
        return ready;
    }

    private static void releaseLevels() {
        for (int i = 0; i < levels.length; i++) {
            if (levels[i] != null) {
                levels[i].deleteFramebuffer();
                levels[i] = null;
            }
        }
    }

    private static Framebuffer level(int index) {
        return index == 0 ? target : levels[index - 1];
    }

    // OpenMoon's radius is a fractional pyramid depth. Each pass halves both dimensions.
    private static float downsample(int width, int height, float amount) {
        int side = Math.min(target.framebufferWidth, target.framebufferHeight);
        int limit = 0;
        while (limit < levels.length && (side >> (limit + 1)) >= 4) limit++;
        amount = Math.min(amount, limit);
        if (amount < 0.001F || blurTargetFailed) return 0.0F;
        if (clickBlurShader == null) {
            clickBlurShader = Shader.load("clickgui_transition_blur", "box_blur");
            mixShader = Shader.load("clickgui_transition_mix", "box_blur");
        }
        if (!clickBlurShader.valid() || !mixShader.valid()) return 0.0F;

        int previous = GL11.glGetInteger(0x8CA6);
        boolean scissor = GL11.glIsEnabled(GL11.GL_SCISSOR_TEST);
        VIEWPORT.clear();
        GL11.glGetInteger(GL11.GL_VIEWPORT, VIEWPORT);
        try {
            if (scissor) GL11.glDisable(GL11.GL_SCISSOR_TEST);
            GlStateManager.disableBlend();
            clickBlurShader.use();
            clickBlurShader.uniform1i("Sampler0", 0);
            for (int i = 0; i < amount; i++) {
                int w = target.framebufferWidth >> (i + 1);
                int h = target.framebufferHeight >> (i + 1);
                if (levels[i] == null) {
                    Framebuffer buffer = levels[i] = new Framebuffer(w, h, false);
                    buffer.setFramebufferFilter(GL11.GL_LINEAR);
                    GlStateManager.bindTexture(buffer.framebufferTexture);
                    GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
                    GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
                    // Minecraft enables depth testing during framebuffer creation.
                    GlStateManager.disableDepth();
                }
                levels[i].bindFramebuffer(true);
                GlStateManager.bindTexture(level(i).framebufferTexture);
                clickBlurShader.uniform2f("uStep", 0.5F * OFFSET / w, 0.5F * OFFSET / h);
                quad(width, height, 1.0F);
            }
            return amount;
        } catch (RuntimeException error) {
            blurTargetFailed = true;
            System.err.println("[onyx] GUI blur fell back to a foreground fade: " + error);
            releaseLevels();
            return 0.0F;
        } finally {
            Shader.unbind();
            if (scissor) GL11.glEnable(GL11.GL_SCISSOR_TEST);
            OpenGlHelper.glBindFramebuffer(OpenGlHelper.GL_FRAMEBUFFER, previous);
            GlStateManager.viewport(VIEWPORT.get(0), VIEWPORT.get(1), VIEWPORT.get(2), VIEWPORT.get(3));
        }
    }

    private static void quad(int width, int height, float zoom) {
        float x = width * (1.0F - zoom) / 2.0F;
        float y = height * (1.0F - zoom) / 2.0F;
        GL11.glBegin(GL11.GL_QUADS);
        GL11.glTexCoord2f(0, 1);
        GL11.glVertex2f(x, y);
        GL11.glTexCoord2f(0, 0);
        GL11.glVertex2f(x, height - y);
        GL11.glTexCoord2f(1, 0);
        GL11.glVertex2f(width - x, height - y);
        GL11.glTexCoord2f(1, 1);
        GL11.glVertex2f(width - x, y);
        GL11.glEnd();
    }

    private static void composite(int width, int height, float zoom, float alpha, float amount, float scrim) {
        boolean blend = GL11.glIsEnabled(GL11.GL_BLEND);
        boolean depth = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        boolean alphaTest = GL11.glIsEnabled(GL11.GL_ALPHA_TEST);
        boolean lighting = GL11.glIsEnabled(GL11.GL_LIGHTING);
        int activeTexture = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
        boolean texture = GL11.glIsEnabled(GL11.GL_TEXTURE_2D);
        int bound = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        int srcRgb = GL11.glGetInteger(GL14.GL_BLEND_SRC_RGB);
        int dstRgb = GL11.glGetInteger(GL14.GL_BLEND_DST_RGB);
        int srcAlpha = GL11.glGetInteger(GL14.GL_BLEND_SRC_ALPHA);
        int dstAlpha = GL11.glGetInteger(GL14.GL_BLEND_DST_ALPHA);
        int secondBinding = -1;
        // Use a single orthographic projection for every level and the final foreground.
        int matrixMode = GL11.glGetInteger(GL11.GL_MATRIX_MODE);
        GlStateManager.matrixMode(GL11.GL_PROJECTION);
        GlStateManager.pushMatrix();
        GlStateManager.loadIdentity();
        GL11.glOrtho(0, width, height, 0, -1, 1);
        GlStateManager.matrixMode(GL11.GL_MODELVIEW);
        GlStateManager.pushMatrix();
        GlStateManager.loadIdentity();
        try {
            GlStateManager.disableLighting();
            GlStateManager.disableDepth();
            GlStateManager.disableAlpha();
            GlStateManager.enableTexture2D();
            if (scrim > 0.0F) {
                SCRIM.draw(width, height, scrim);
                GlStateManager.disableAlpha();
            }
            float depthLevel = amount > 0.0F ? downsample(width, height, amount) : 0.0F;
            int base = (int) depthLevel;
            float fraction = depthLevel - base;
            GlStateManager.enableBlend();
            // Interpolate premultiplied RGBA before blending with the world, including level zero.
            GlStateManager.tryBlendFuncSeparate(1, 771, 1, 771);
            GlStateManager.bindTexture(level(base).framebufferTexture);
            GlStateManager.color(alpha, alpha, alpha, alpha);
            if (fraction > 0.0F) {
                GlStateManager.setActiveTexture(OpenGlHelper.lightmapTexUnit);
                secondBinding = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
                GlStateManager.bindTexture(level(base + 1).framebufferTexture);
                GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
                mixShader.use();
                mixShader.uniform1i("Sampler0", 0);
                mixShader.uniform1i("Sampler1", 1);
                mixShader.uniform1f("uFraction", fraction);
                mixShader.uniform1f("uOpacity", alpha);
            }
            quad(width, height, zoom);
        } finally {
            if (secondBinding != -1) {
                Shader.unbind();
                GlStateManager.setActiveTexture(OpenGlHelper.lightmapTexUnit);
                GlStateManager.bindTexture(secondBinding);
                GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
            }
            GlStateManager.popMatrix();
            GlStateManager.matrixMode(GL11.GL_PROJECTION);
            GlStateManager.popMatrix();
            GlStateManager.matrixMode(matrixMode);
            GlStateManager.bindTexture(bound);
            GlStateManager.tryBlendFuncSeparate(srcRgb, dstRgb, srcAlpha, dstAlpha);
            if (blend) GlStateManager.enableBlend();
            else GlStateManager.disableBlend();
            if (!texture) GlStateManager.disableTexture2D();
            if (depth) GlStateManager.enableDepth();
            if (alphaTest) GlStateManager.enableAlpha();
            if (lighting) GlStateManager.enableLighting();
            GlStateManager.color(1, 1, 1, 1);
            GlStateManager.setActiveTexture(activeTexture);
        }
    }

    private static float inputScale(GuiScreen gui) {
        if (ClickGuiBlur.enabled(gui)) return ClickGuiBlur.scale(gui);
        return gui == screen && CustomGuiModule.animatesScreens() && supported(gui) ? Math.max(0.01F, scale) : 1.0F;
    }

    public static int mouseX(GuiScreen gui, int x) {
        return Math.round((x - gui.width / 2.0F) / inputScale(gui) + gui.width / 2.0F);
    }

    public static int mouseY(GuiScreen gui, int y) {
        return Math.round((y - gui.height / 2.0F) / inputScale(gui) + gui.height / 2.0F);
    }

}
