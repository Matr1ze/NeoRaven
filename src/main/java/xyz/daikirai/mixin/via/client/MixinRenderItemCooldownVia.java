package xyz.daikirai.mixin.via.client;

import xyz.daikirai.via.modern.ViaPearlCooldown;
import java.nio.FloatBuffer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.RenderItem;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Timer;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL14;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The modern 16-pixel cooldown sweep applies to every native item-overlay caller. */
@Mixin(RenderItem.class)
public abstract class MixinRenderItemCooldownVia {
    @Inject(method = "renderItemOverlayIntoGUI", at = @At("HEAD"),
            require = 1, expect = 1, allow = 1)
    private void boop$pearlCooldownOverlay(FontRenderer font, ItemStack stack, int x, int y,
                                          String count, CallbackInfo callback) {
        Minecraft minecraft = Minecraft.getMinecraft();
        if (minecraft == null || minecraft.thePlayer == null || stack == null) return;
        Timer timer = ((MinecraftTimerAccessor) minecraft).boop$getTimer();
        float fraction = ViaPearlCooldown.fraction(stack, timer == null ? 0F : timer.renderPartialTicks);
        if (!(fraction > 0F)) return;
        // Vanilla 26.3 draws its cover before the stack count, using this exact geometry/color.
        int top = y + (int) Math.floor(16F * (1F - fraction));
        int bottom = top + (int) Math.ceil(16F * fraction);
        boolean lighting = GL11.glIsEnabled(GL11.GL_LIGHTING);
        boolean depth = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        boolean alpha = GL11.glIsEnabled(GL11.GL_ALPHA_TEST);
        boolean texture = GL11.glIsEnabled(GL11.GL_TEXTURE_2D);
        boolean blend = GL11.glIsEnabled(GL11.GL_BLEND);
        int sourceRgb = GL11.glGetInteger(GL14.GL_BLEND_SRC_RGB);
        int destinationRgb = GL11.glGetInteger(GL14.GL_BLEND_DST_RGB);
        int sourceAlpha = GL11.glGetInteger(GL14.GL_BLEND_SRC_ALPHA);
        int destinationAlpha = GL11.glGetInteger(GL14.GL_BLEND_DST_ALPHA);
        // LWJGL 2 validates a 16-element buffer even though current color has four values.
        FloatBuffer color = BufferUtils.createFloatBuffer(16);
        GL11.glGetFloat(GL11.GL_CURRENT_COLOR, color);
        try {
            GlStateManager.disableLighting();
            GlStateManager.disableDepth();
            GlStateManager.disableAlpha();
            Gui.drawRect(x, top, x + 16, bottom, 0x7FFFFFFF);
        } finally {
            if (lighting) GlStateManager.enableLighting(); else GlStateManager.disableLighting();
            if (depth) GlStateManager.enableDepth(); else GlStateManager.disableDepth();
            if (alpha) GlStateManager.enableAlpha(); else GlStateManager.disableAlpha();
            if (texture) GlStateManager.enableTexture2D(); else GlStateManager.disableTexture2D();
            GlStateManager.tryBlendFuncSeparate(sourceRgb, destinationRgb, sourceAlpha, destinationAlpha);
            if (blend) GlStateManager.enableBlend(); else GlStateManager.disableBlend();
            GlStateManager.color(color.get(0), color.get(1), color.get(2), color.get(3));
        }
    }
}
