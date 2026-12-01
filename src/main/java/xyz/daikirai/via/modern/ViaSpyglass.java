package xyz.daikirai.via.modern;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL14;

/** Local visual half of SpyglassItem; use, release and inventory remain on the native path. */
public final class ViaSpyglass {
    private static final ResourceLocation SCOPE = new ResourceLocation("boop:textures/modern/spyglass_scope.png");
    private static float scopeScale = .5F;
    private static long previousFrame;
    private static Object previousWorld, previousPlayer;

    private ViaSpyglass() { }

    public static boolean firstPerson(Minecraft mc) {
        return mc != null && mc.theWorld != null && mc.thePlayer != null
                && mc.getRenderViewEntity() == mc.thePlayer && mc.gameSettings.thirdPersonView == 0
                && !mc.thePlayer.isDead && !mc.thePlayer.isSpectator() && ViaOffhandBridge.active()
                && mc.thePlayer.isUsingItem() && ViaModernItemUsePhysics.isSpyglass(mc.thePlayer.getItemInUse())
                && ViaModernItemUsePhysics.sameSourceItem(mc.thePlayer.getItemInUse(),
                    ViaOffhandState.using(mc.thePlayer) ? ViaOffhandState.get(mc.thePlayer) : mc.thePlayer.getHeldItem());
    }

    /** Same 0.5 * elapsed-ticks interpolation as the official GUI, independent of frame rate. */
    public static void beginFrame(Minecraft mc) {
        long now = System.nanoTime();
        boolean reset = mc == null || previousWorld != mc.theWorld || previousPlayer != mc.thePlayer;
        float delta = previousFrame == 0L || reset ? 0F : (now - previousFrame) / 50000000F;
        if (reset) scopeScale = .5F;
        if (mc != null) { previousWorld = mc.theWorld; previousPlayer = mc.thePlayer; }
        previousFrame = now;
        scopeScale = animateScale(scopeScale, delta, firstPerson(mc));
    }

    static float animateScale(float scale, float deltaTicks, boolean scoping) {
        if (!scoping) return .5F;
        if (Float.isNaN(scale) || Float.isInfinite(scale)) scale = .5F;
        if (Float.isNaN(deltaTicks) || deltaTicks < 0F) deltaTicks = 0F;
        float fraction = Math.min(1F, .5F * deltaTicks);
        return scale + fraction * (1.125F - scale);
    }

    static int[] bounds(int width, int height, float scale) {
        int size = (int)(Math.min(width, height) * scale);
        int left = (width - size) / 2, top = (height - size) / 2;
        return new int[]{left, top, left + size, top + size};
    }

    /** Runs in Forge's helmet layer, behind the hotbar, text and other HUD elements. */
    public static void render(ScaledResolution resolution) {
        Minecraft mc = Minecraft.getMinecraft();
        if (!firstPerson(mc) || mc.gameSettings.hideGUI) return;
        int width = resolution.getScaledWidth(), height = resolution.getScaledHeight();
        int[] b = bounds(width, height, scopeScale);
        boolean depth = GL11.glIsEnabled(GL11.GL_DEPTH_TEST), alpha = GL11.glIsEnabled(GL11.GL_ALPHA_TEST);
        boolean blend = GL11.glIsEnabled(GL11.GL_BLEND), mask = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
        int texture = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        int srcRgb = GL11.glGetInteger(GL14.GL_BLEND_SRC_RGB), dstRgb = GL11.glGetInteger(GL14.GL_BLEND_DST_RGB);
        int srcAlpha = GL11.glGetInteger(GL14.GL_BLEND_SRC_ALPHA), dstAlpha = GL11.glGetInteger(GL14.GL_BLEND_DST_ALPHA);
        try {
            GlStateManager.disableDepth();
            GlStateManager.depthMask(false);
            GlStateManager.disableAlpha();
            GlStateManager.enableBlend();
            GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
            GlStateManager.color(1F, 1F, 1F, 1F);
            mc.getTextureManager().bindTexture(SCOPE);
            Tessellator tessellator = Tessellator.getInstance();
            WorldRenderer vertices = tessellator.getWorldRenderer();
            vertices.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX);
            vertices.pos(b[0], b[3], -90).tex(0, 1).endVertex();
            vertices.pos(b[2], b[3], -90).tex(1, 1).endVertex();
            vertices.pos(b[2], b[1], -90).tex(1, 0).endVertex();
            vertices.pos(b[0], b[1], -90).tex(0, 0).endVertex();
            tessellator.draw();
            // The square grows beyond the short screen edge near the end of its animation.
            if (b[1] > 0) Gui.drawRect(0, 0, width, b[1], 0xFF000000);
            if (b[3] < height) Gui.drawRect(0, b[3], width, height, 0xFF000000);
            if (b[0] > 0) Gui.drawRect(0, Math.max(0, b[1]), b[0], Math.min(height, b[3]), 0xFF000000);
            if (b[2] < width) Gui.drawRect(b[2], Math.max(0, b[1]), width, Math.min(height, b[3]), 0xFF000000);
        } finally {
            GlStateManager.bindTexture(texture);
            GlStateManager.tryBlendFuncSeparate(srcRgb, dstRgb, srcAlpha, dstAlpha);
            if (depth) GlStateManager.enableDepth(); else GlStateManager.disableDepth();
            if (alpha) GlStateManager.enableAlpha(); else GlStateManager.disableAlpha();
            if (blend) GlStateManager.enableBlend(); else GlStateManager.disableBlend();
            GlStateManager.depthMask(mask);
            GlStateManager.color(1F, 1F, 1F, 1F);
        }
    }
}
