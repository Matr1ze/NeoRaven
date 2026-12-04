package xyz.daikirai.render;

import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.util.Arrays;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.shader.Framebuffer;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.BlockPos;
import net.minecraft.util.MathHelper;
import net.minecraft.world.EnumSkyBlock;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import xyz.daikirai.gui.onyx.render.Shader;
import xyz.daikirai.module.render.HazeFilterModule;

/** Dreamy post filter: dispersion, overexposure and distance haze over a half/quarter-resolution blur chain. */
public final class HazeRenderer {
    private final Minecraft mc = Minecraft.getMinecraft();
    private Shader down, up, composite;
    private int scene = -1, half = -1, quarter = -1, depth = -1, halfFbo = -1, quarterFbo = -1;
    private int width, height;
    private boolean failed;
    private long previous;
    private final FloatBuffer matrixBuffer = BufferUtils.createFloatBuffer(16);

    public void reset() { failed = false; previous = 0L; lastScan = 0L; scan = env = adapted = 1.0F; flash = 0.0F; }

    public void dispose() {
        if (halfFbo != -1) OpenGlHelper.glDeleteFramebuffers(halfFbo);
        if (quarterFbo != -1) OpenGlHelper.glDeleteFramebuffers(quarterFbo);
        for (int texture : new int[]{scene, half, quarter, depth}) if (texture != -1) GL11.glDeleteTextures(texture);
        scene = half = quarter = depth = halfFbo = quarterFbo = -1;
        width = height = 0;
    }

    public void render(HazeFilterModule settings, float partialTicks) {
        Framebuffer target = mc.getFramebuffer();
        if (failed || !OpenGlHelper.shadersSupported || !OpenGlHelper.isFramebufferEnabled() || target == null) return;
        if (settings.intensity.getInput() <= 0) return;
        int previousFbo = GL11.glGetInteger(0x8CA6);
        if (previousFbo != target.framebufferObject) return;
        // Capture the projection before the fullscreen passes replace it; it is used to linearise depth.
        matrixBuffer.clear();
        GL11.glGetFloat(GL11.GL_PROJECTION_MATRIX, matrixBuffer);
        float proj22 = matrixBuffer.get(10), proj32 = matrixBuffer.get(14);
        updateEnvironment();
        float range = Math.max(32.0F, mc.gameSettings.renderDistanceChunks * 16.0F * 0.8F);
        int matrix = GL11.glGetInteger(GL11.GL_MATRIX_MODE);
        int[] previousTexture = new int[3];
        try (WorldRenderState state = new WorldRenderState(true)) {
            for (int unit = 0; unit < previousTexture.length; unit++) {
                GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit + unit);
                previousTexture[unit] = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
            }
            GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
            GL11.glMatrixMode(GL11.GL_PROJECTION);
            GL11.glPushMatrix();
            try {
                if (down == null) {
                    down = Shader.load("onyx_fog_down");
                    up = Shader.load("onyx_fog_up");
                    composite = Shader.load("onyx_haze", "onyx_fog_composite");
                }
                if (!down.valid() || !up.valid() || !composite.valid()) { failed = true; return; }
                ensure(target.framebufferWidth, target.framebufferHeight);
                OpenGlHelper.glBindFramebuffer(OpenGlHelper.GL_FRAMEBUFFER, previousFbo);
                bind(0, scene);
                GL11.glCopyTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, 0, 0, width, height);
                bind(0, depth);
                GL11.glCopyTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, 0, 0, width, height);
                GL11.glLoadIdentity();
                GL11.glOrtho(0, 1, 0, 1, -1, 1);
                GL11.glMatrixMode(GL11.GL_MODELVIEW);
                GL11.glLoadIdentity();
                GL11.glDisable(GL11.GL_BLEND);
                GL11.glDisable(GL11.GL_DEPTH_TEST);
                GL11.glEnable(GL11.GL_TEXTURE_2D);
                int hw = Math.max(1, width / 2), hh = Math.max(1, height / 2);
                int qw = Math.max(1, hw / 2), qh = Math.max(1, hh / 2);
                pass(down, scene, halfFbo, hw, hh, width, height);
                pass(down, half, quarterFbo, qw, qh, hw, hh);
                pass(up, quarter, halfFbo, hw, hh, qw, qh);
                OpenGlHelper.glBindFramebuffer(OpenGlHelper.GL_FRAMEBUFFER, previousFbo);
                GL11.glViewport(0, 0, width, height);
                composite.use();
                composite.uniform1i("SceneSampler", 0);
                composite.uniform1i("BlurSampler", 1);
                composite.uniform1i("DepthSampler", 2);
                composite.uniform4f("uParams", (float) settings.intensity.getInput(), (float) settings.dispersion.getInput(),
                        (float) settings.overexposure.getInput(), (float) settings.softness.getInput());
                composite.uniform4f("uAdapt", settings.adaptive.isToggled() ? 1.0F : 0.0F, env, range, flash);
                composite.uniform4f("uExtra", (float) settings.exitFlash.getInput(), 0.0F, 0.0F, 0.0F);
                composite.uniform2f("uProj", proj22, proj32);
                bind(2, depth);
                bind(1, half);
                bind(0, scene);
                GL11.glDisable(GL11.GL_BLEND);
                quad();
            } finally {
                OpenGlHelper.glBindFramebuffer(OpenGlHelper.GL_FRAMEBUFFER, previousFbo);
                GL11.glMatrixMode(GL11.GL_PROJECTION);
                GL11.glPopMatrix();
                GL11.glMatrixMode(matrix);
                restoreTextures(previousTexture);
            }
        } catch (RuntimeException error) {
            failed = true;
            dispose();
            System.err.println("[onyx] Haze Filter disabled after render failure: " + error);
        }
    }

    /**
     * Flood-fills the reachable air around the eyes (limited box) and weighs each cell by its sky
     * light. An open field reads ~1, a closed room ~0, a half-covered space lands in between.
     * Runs at most every {@link #SCAN_INTERVAL} ms; the result is smoothed into a continuous value.
     */
    private void updateEnvironment() {
        long now = System.nanoTime();
        double dt = previous == 0L ? 1.0 / 60.0 : Math.min(0.25, (now - previous) * 1e-9);
        previous = now;

        long clock = System.currentTimeMillis();
        if (clock - lastScan >= SCAN_INTERVAL) {
            lastScan = clock;
            scan = flood(mc.thePlayer);
        }
        BlockPos eye = new BlockPos(mc.thePlayer.posX, mc.thePlayer.posY + mc.thePlayer.getEyeHeight(), mc.thePlayer.posZ);
        float eyeSky = mc.theWorld.getLightFor(EnumSkyBlock.SKY, eye) / 15.0F;
        float target = Math.max(0.0F, Math.min(1.0F, scan * 0.75F + eyeSky * 0.25F));

        // Ramp of the environment itself: crossing a doorway never steps 0 to 1 in one frame.
        env += (target - env) * (float) (1.0 - Math.exp(-dt / 0.25));
        env = Math.max(0.0F, Math.min(1.0F, env));
        // Eye adaptation: the eye constricts quickly in bright light but dilates slowly in the dark.
        // The overexposure is the gap between what the eye is adapted to and how bright it is now,
        // so it climbs over ~0.4 s and then decays smoothly as the adaptation catches up.
        float tau = env > adapted ? 1.15F : 2.6F;
        adapted += (env - adapted) * (float) (1.0 - Math.exp(-dt / tau));
        flash = Math.max(0.0F, Math.min(1.0F, (env - adapted) * 1.7F));
    }

    private float flood(EntityPlayer player) {
        int ox = MathHelper.floor_double(player.posX);
        int oy = MathHelper.floor_double(player.posY + player.getEyeHeight());
        int oz = MathHelper.floor_double(player.posZ);
        int w = SCAN_RADIUS * 2 + 1;
        int h = SCAN_UP + SCAN_DOWN + 1;
        if (visited.length < ENCODE_SPACE) {
            visited = new boolean[ENCODE_SPACE];
            queue = new int[ENCODE_SPACE];
        }
        Arrays.fill(visited, 0, ENCODE_SPACE, false);
        int cy = -1;
        for (int dy = 0; dy >= -3; dy--) {
            if (skyAt(ox, oy + dy, oz) >= 0) { cy = dy; break; }
        }
        if (cy < 0) return 0.0F;
        int head = 0, tail = 0, nodes = 0;
        int start = encode(SCAN_RADIUS, cy + SCAN_DOWN, SCAN_RADIUS);
        visited[start] = true;
        queue[tail++] = start;
        double weighted = 0.0, weights = 0.0;
        while (head < tail && nodes++ < SCAN_NODES) {
            int packed = queue[head++];
            int zi = packed & 31, yi = (packed >> 5) & 15, xi = (packed >> 9) & 31;
            int x = ox + xi - SCAN_RADIUS, y = oy + yi - SCAN_DOWN, z = oz + zi - SCAN_RADIUS;
            int sky = skyAt(x, y, z);
            if (sky < 0) continue;
            // Nearer cells carry more weight, so crossing a doorway changes the reading promptly.
            int dist = Math.abs(xi - SCAN_RADIUS) + Math.abs(yi - cy - SCAN_DOWN) + Math.abs(zi - SCAN_RADIUS);
            double weight = 1.0 / (1.0 + dist * 0.3);
            weighted += sky / 15.0 * weight;
            weights += weight;
            for (int d = 0; d < 6; d++) {
                int nx = x + NEIGHBOR[d][0], ny = y + NEIGHBOR[d][1], nz = z + NEIGHBOR[d][2];
                int nxi = nx - ox + SCAN_RADIUS, nyi = ny - oy + SCAN_DOWN, nzi = nz - oz + SCAN_RADIUS;
                if (nxi < 0 || nxi >= w || nyi < 0 || nyi >= h || nzi < 0 || nzi >= w) continue;
                int neighbour = encode(nxi, nyi, nzi);
                if (visited[neighbour]) continue;
                visited[neighbour] = true;
                queue[tail++] = neighbour;
            }
        }
        return weights <= 0.0 ? 0.0F : (float) (weighted / weights);
    }

    /** Sky light at a cell, or -1 when the cell is not passable air. */
    private int skyAt(int x, int y, int z) {
        BlockPos pos = new BlockPos(x, y, z);
        if (mc.theWorld.getBlockState(pos).getBlock().getMaterial().blocksMovement()) return -1;
        return mc.theWorld.getLightFor(EnumSkyBlock.SKY, pos);
    }

    private static int encode(int xi, int yi, int zi) { return (xi << 9) | (yi << 5) | zi; }

    private static final long SCAN_INTERVAL = 120L;
    private static final int SCAN_RADIUS = 10, SCAN_UP = 7, SCAN_DOWN = 4, SCAN_NODES = 4500;
    // encode() packs 5 bits each for x and z and 4 bits for y.
    private static final int ENCODE_SPACE = 1 << 14;
    private static final int[][] NEIGHBOR = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};
    private boolean[] visited = new boolean[0];
    private int[] queue = new int[0];
    private long lastScan;
    private float scan = 1.0F;
    private float env = 1.0F, adapted = 1.0F, flash;

    /** Puts unit bindings back and keeps GlStateManager's per-unit texture cache in step with the driver. */
    private static void restoreTextures(int[] previous) {
        for (int unit = 0; unit < previous.length; unit++) {
            GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit + unit);
            GlStateManager.bindTexture(previous[unit]);
        }
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
    }

    private void ensure(int w, int h) {
        if (width == w && height == h && half != -1) return;
        dispose();
        scene = texture(w, h, false);
        half = texture(Math.max(1, w / 2), Math.max(1, h / 2), false);
        quarter = texture(Math.max(1, w / 4), Math.max(1, h / 4), false);
        depth = texture(w, h, true);
        halfFbo = framebuffer(half);
        quarterFbo = framebuffer(quarter);
        width = w;
        height = h;
    }

    private static int texture(int width, int height, boolean depth) {
        int texture = GL11.glGenTextures();
        bind(0, texture);
        GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, depth ? 33190 : 32856, width, height, 0,
                depth ? GL11.GL_DEPTH_COMPONENT : GL11.GL_RGBA, depth ? GL11.GL_FLOAT : GL11.GL_UNSIGNED_BYTE, (ByteBuffer) null);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, 0x812F);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, 0x812F);
        return texture;
    }

    private static int framebuffer(int texture) {
        int fbo = OpenGlHelper.glGenFramebuffers();
        OpenGlHelper.glBindFramebuffer(OpenGlHelper.GL_FRAMEBUFFER, fbo);
        OpenGlHelper.glFramebufferTexture2D(OpenGlHelper.GL_FRAMEBUFFER, OpenGlHelper.GL_COLOR_ATTACHMENT0, GL11.GL_TEXTURE_2D, texture, 0);
        if (OpenGlHelper.glCheckFramebufferStatus(OpenGlHelper.GL_FRAMEBUFFER) != OpenGlHelper.GL_FRAMEBUFFER_COMPLETE) {
            OpenGlHelper.glDeleteFramebuffers(fbo);
            throw new IllegalStateException("Incomplete haze framebuffer");
        }
        return fbo;
    }

    private static void bind(int unit, int texture) {
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit + unit);
        GlStateManager.bindTexture(texture);
    }

    private static void pass(Shader shader, int texture, int fbo, int w, int h, int sourceW, int sourceH) {
        OpenGlHelper.glBindFramebuffer(OpenGlHelper.GL_FRAMEBUFFER, fbo);
        GL11.glViewport(0, 0, w, h);
        bind(0, texture);
        shader.use();
        shader.uniform1i("Sampler0", 0);
        shader.uniform2f("uSourceSize", sourceW, sourceH);
        quad();
    }

    private static void quad() {
        GL11.glColor4f(1, 1, 1, 1);
        GL11.glBegin(GL11.GL_QUADS);
        GL11.glTexCoord2f(0, 0); GL11.glVertex2f(0, 0);
        GL11.glTexCoord2f(1, 0); GL11.glVertex2f(1, 0);
        GL11.glTexCoord2f(1, 1); GL11.glVertex2f(1, 1);
        GL11.glTexCoord2f(0, 1); GL11.glVertex2f(0, 1);
        GL11.glEnd();
    }
}
