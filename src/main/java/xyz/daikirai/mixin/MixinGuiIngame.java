package xyz.daikirai.mixin;

import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiIngame;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.scoreboard.ScoreObjective;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.daikirai.module.render.CustomGuiModule;
import xyz.daikirai.gui.onyx.render.HudBlur;
import xyz.daikirai.gui.onyx.render.UI;
import xyz.daikirai.gui.SmoothScroll;

/**
 * Cancels the vanilla sidebar while the ported scoreboard module is enabled.
 *
 * <p>1.8.9 Forge has no {@code RenderGameOverlayEvent} element for the scoreboard (it is drawn by
 * {@code GuiIngame.renderScoreboard} from inside the overlay), so the port replaces it here.</p>
 */
@Mixin(GuiIngame.class)
public abstract class MixinGuiIngame extends Gui {

    @Unique private boolean clickgui$scoreboardBlurred;
    @Unique private boolean clickgui$scoreboardBlurAttempted;
    @Unique private final SmoothScroll clickgui$hotbarSelection = new SmoothScroll();
    @Unique private Entity clickgui$hotbarPlayer;
    @Unique private int clickgui$lastHotbarSlot;

    @Inject(method = "renderScoreboard", at = @At("HEAD"), cancellable = true)
    private void clickgui$renderScoreboard(ScoreObjective objective, ScaledResolution scaledResolution,
                                           CallbackInfo ci) {
        clickgui$scoreboardBlurred = false;
        clickgui$scoreboardBlurAttempted = false;
        if (CustomGuiModule.replacesScoreboard()) {
            ci.cancel();
        }
    }

    @Redirect(method = "renderScoreboard", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiIngame;drawRect(IIIII)V"))
    private void clickgui$scoreboardBackground(int left, int top, int right, int bottom, int color,
                                                ScoreObjective objective, ScaledResolution resolution) {
        if (clickgui$scoreboardBlurred) return;
        if (!clickgui$scoreboardBlurAttempted && HudBlur.texture() > 0) {
            clickgui$scoreboardBlurAttempted = true;
            // The first row is the bottom row. Vanilla places its bottom at screen center plus
            // one third of the total row height. Recover that height from the layout itself.
            int rowHeight = bottom - top;
            int rows = Math.round((bottom - resolution.getScaledHeight() / 2) * 3.0F / rowHeight);
            float panelHeight = (Math.max(1, rows) + 1) * rowHeight + 2.0F;
            clickgui$scoreboardBlurred = UI.drawSoftHudBackdrop(left - 1.0F, bottom - panelHeight,
                    right - left + 1.0F, panelHeight + 1.0F, 4.0F, 0xFF15151D);
        }
        if (!clickgui$scoreboardBlurred) drawRect(left, top, right, bottom, color);
    }

    @ModifyArg(method = "renderScoreboard", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/FontRenderer;drawString(Ljava/lang/String;III)I"), index = 3)
    private int clickgui$scoreboardText(int color) {
        return clickgui$scoreboardBlurred ? color | 0xFF000000 : color;
    }

    @Redirect(method = "renderTooltip", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiIngame;drawTexturedModalRect(IIIIII)V", ordinal = 1))
    private void clickgui$drawHotbarSelection(GuiIngame gui, int x, int y, int u, int v, int w, int h) {
        Entity player = Minecraft.getMinecraft().getRenderViewEntity();
        int slot = ((EntityPlayer) player).inventory.currentItem;
        if (player != clickgui$hotbarPlayer) {
            clickgui$hotbarPlayer = player;
            clickgui$hotbarSelection.snap(slot);
        } else {
            int change = slot - clickgui$lastHotbarSlot;
            float visible = clickgui$hotbarSelection.position();
            if (change == 8 && visible < 1) clickgui$hotbarSelection.snap(visible + 9);
            if (change == -8 && visible > 7) clickgui$hotbarSelection.snap(visible - 9);
        }
        clickgui$lastHotbarSlot = slot;
        float position = clickgui$hotbarSelection.update(slot);
        int left = x - slot * 20;
        int selection = left + Math.round(position * 20);
        if (position >= 0 && position <= 8) {
            gui.drawTexturedModalRect(selection, y, u, v, w, h);
            return;
        }
        UI.pushVanillaClip(left, y, left + 184, y + h);
        try {
            gui.drawTexturedModalRect(selection, y, u, v, w, h);
            gui.drawTexturedModalRect(selection + (position < 0 ? 180 : -180), y, u, v, w, h);
        } finally {
            UI.popVanillaClip();
        }
    }
}
