package xyz.daikirai.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ChatLine;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiNewChat;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.IChatComponent;
import net.minecraft.util.MathHelper;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import xyz.daikirai.gui.SmoothScroll;
import xyz.daikirai.gui.onyx.render.HudBlur;
import xyz.daikirai.gui.onyx.render.UI;
import xyz.daikirai.module.render.BetterChatModule;

import java.util.List;

/**
 * Better Chat 1.8.9's {@code MixinGuiNewChat}, ported onto this client's module settings.
 *
 * <p>Each new message restarts a 250 ms timer; the newest lines fade in (<code>0.004</code> per
 * millisecond, clamped) and slide up the last 9 px, scaled by the chat scale. The {@code Clear}
 * option drops the backdrop, and the two offsets move both the rendering and the click hitbox
 * ({@code getChatComponent}). The math is the original's; only the settings source changed.</p>
 */
@Mixin(GuiNewChat.class)
public abstract class MixinGuiNewChat extends Gui {

    @Shadow
    private boolean isScrolled;

    @Shadow
    public abstract float getChatScale();

    @Shadow @Final private Minecraft mc;
    @Shadow @Final private List<ChatLine> drawnChatLines;
    @Shadow private int scrollPos;
    @Shadow public abstract int getLineCount();
    @Shadow public abstract boolean getChatOpen();

    private float clickgui$percentComplete;
    private int clickgui$newLines;
    private long clickgui$prevMillis = System.currentTimeMillis();
    private float clickgui$animationPercent;
    private int clickgui$lineBeingDrawn;
    @Unique private boolean clickgui$blurredPanel;
    @Unique private final SmoothScroll clickgui$chatScroll = new SmoothScroll();
    @Unique private final SmoothScroll clickgui$chatHeight = new SmoothScroll();
    @Unique private int clickgui$chatTarget;
    @Unique private int clickgui$visibleChatRow;
    @Unique private float clickgui$chatOffset;
    @Unique private float clickgui$visibleChatHeight;
    @Unique private boolean clickgui$chatClip;

    private void clickgui$updatePercentage(long diff) {
        if (clickgui$percentComplete < 1.0F) {
            clickgui$percentComplete += 0.004F * diff;
        }
        clickgui$percentComplete = Math.max(0.0F, Math.min(1.0F, clickgui$percentComplete));
    }

    @Inject(method = "drawChat", at = @At("HEAD"))
    private void clickgui$tickAnimation(int updateCounter, CallbackInfo ci) {
        clickgui$blurredPanel = false;
        long current = System.currentTimeMillis();
        long diff = current - clickgui$prevMillis;
        clickgui$prevMillis = current;
        clickgui$updatePercentage(diff);
        float t = clickgui$percentComplete;
        clickgui$animationPercent = Math.max(0.0F, Math.min(1.0F, 1.0F - (--t) * t * t * t));
        clickgui$chatTarget = scrollPos;
        int page = getLineCount();
        if (!getChatOpen()) {
            clickgui$chatScroll.snap(scrollPos);
            clickgui$chatHeight.snap(page * 9);
        }
        clickgui$visibleChatHeight = clickgui$chatHeight.update(page * 9);
        int maximum = Math.max(0, drawnChatLines.size() - page);
        float position = MathHelper.clamp_float(clickgui$chatScroll.update(Math.min(scrollPos, maximum)), 0, maximum);
        clickgui$visibleChatRow = (int) position;
        clickgui$chatOffset = (position - clickgui$visibleChatRow) * 9;
        scrollPos = clickgui$visibleChatRow;
    }

    @Inject(method = "drawChat", at = @At("RETURN"))
    private void clickgui$restoreChatTarget(int updateCounter, CallbackInfo ci) {
        if (clickgui$chatClip) {
            UI.popVanillaClip();
            clickgui$chatClip = false;
        }
        scrollPos = clickgui$chatTarget;
    }

    @Redirect(method = "drawChat", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiNewChat;getLineCount()I"))
    private int clickgui$drawPartialChatLine(GuiNewChat chat) {
        return chat.getLineCount() + (clickgui$chatOffset > 0 ? 1 : 0);
    }

    @Inject(method = "drawChat", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/GlStateManager;scale(FFF)V", shift = At.Shift.AFTER))
    private void clickgui$translateChatRows(int updateCounter, CallbackInfo ci) {
        if (clickgui$chatOffset == 0 && clickgui$visibleChatHeight == getLineCount() * 9) return;
        float right = MathHelper.ceiling_float_int(getChatWidth() / getChatScale()) + 4;
        UI.pushVanillaClip(-4, -clickgui$visibleChatHeight, right, 0);
        clickgui$chatClip = true;
        GlStateManager.translate(0, clickgui$chatOffset, 0);
    }

    @Shadow public abstract int getChatWidth();

    @Redirect(method = "drawChat", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/GlStateManager;translate(FFF)V", ordinal = 1))
    private void clickgui$endChatRows(float x, float y, float z) {
        if (clickgui$chatClip) {
            GlStateManager.translate(0, -clickgui$chatOffset, 0);
            UI.popVanillaClip();
            clickgui$chatClip = false;
        }
        GlStateManager.translate(x, y, z);
    }

    @Inject(method = {"resetScroll", "clearChatMessages"}, at = @At("RETURN"))
    private void clickgui$resetChatScroll(CallbackInfo ci) {
        clickgui$chatScroll.snap(0);
        clickgui$visibleChatRow = 0;
        clickgui$chatOffset = 0;
    }

    @Redirect(method = "setChatLine", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiNewChat;scroll(I)V"))
    private void clickgui$keepChatHistoryInPlace(GuiNewChat chat, int lines) {
        chat.scroll(lines);
        clickgui$chatScroll.snap(clickgui$chatScroll.position() + lines);
    }

    @Inject(method = "getChatComponent", at = @At("HEAD"), cancellable = true)
    private void clickgui$clipChatHit(int mouseX, int mouseY, CallbackInfoReturnable<IChatComponent> cir) {
        if (getChatOpen() && clickgui$visibleChatHeight < getLineCount() * 9
                && clickgui$chatMouseY(mouseY) >= clickgui$visibleChatHeight) cir.setReturnValue(null);
    }

    @Redirect(method = "getChatComponent", at = @At(value = "FIELD",
            target = "Lnet/minecraft/client/gui/GuiNewChat;scrollPos:I"))
    private int clickgui$chatHitIndex(GuiNewChat chat, int mouseX, int mouseY) {
        if (clickgui$chatOffset == 0) return clickgui$visibleChatRow;
        float y = clickgui$chatMouseY(mouseY);
        return clickgui$visibleChatRow + MathHelper.floor_float(y + clickgui$chatOffset) / 9
                - MathHelper.floor_float(y) / 9;
    }

    @Unique
    private float clickgui$chatMouseY(int mouseY) {
        int scale = new ScaledResolution(mc).getScaleFactor();
        return (mouseY / scale - 27 + (int) BetterChatModule.appliedYOffset()) / getChatScale();
    }

    @Inject(method = "drawChat", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/GlStateManager;pushMatrix()V", ordinal = 0,
            shift = At.Shift.AFTER))
    private void clickgui$translate(int updateCounter, CallbackInfo ci) {
        float y = BetterChatModule.appliedYOffset();
        if (BetterChatModule.smooth() && !this.isScrolled && clickgui$chatTarget == 0
                && clickgui$visibleChatRow == 0 && clickgui$chatOffset == 0) {
            y += (9.0F - 9.0F * clickgui$animationPercent) * this.getChatScale();
        }
        GlStateManager.translate(BetterChatModule.appliedXOffset(), y, 0.0F);
    }

    @Redirect(method = "drawChat", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiNewChat;drawRect(IIIII)V", ordinal = 0))
    private void clickgui$transparentBackground(int left, int top, int right, int bottom, int color, int updateCounter) {
        if (BetterChatModule.clear() || clickgui$blurredPanel) return;
        if (HudBlur.texture() > 0) {
            int line = -bottom / 9;
            int visible = getLineCount() + (clickgui$chatOffset > 0 ? 1 : 0);
            int last = Math.min(visible, drawnChatLines.size() - scrollPos) - 1;
            if (!getChatOpen()) {
                float opacity = mc.gameSettings.chatOpacity * 0.9F + 0.1F;
                while (last > line) {
                    ChatLine candidate = drawnChatLines.get(scrollPos + last);
                    if (candidate != null) {
                        double fade = MathHelper.clamp_double((200 - (updateCounter - candidate.getUpdatedCounter())) / 20.0, 0.0, 1.0);
                        if ((int) (255.0 * fade * fade) * opacity >= 4.0F) break;
                    }
                    last--;
                }
            }
            int panelColor = ((color >>> 24) * 2 << 24) | 0x15151D;
            clickgui$blurredPanel = UI.drawSoftHudBackdrop(left, top - 9 * (last - line),
                    right - left, 9 * (last - line + 1), 4.0F, panelColor);
        }
        if (!clickgui$blurredPanel) drawRect(left, top, right, bottom, color);
    }

    @ModifyArg(method = "drawChat", at = @At(value = "INVOKE",
            target = "Ljava/util/List;get(I)Ljava/lang/Object;", ordinal = 0, remap = false), index = 0)
    private int clickgui$lineBeingDrawn(int line) {
        clickgui$lineBeingDrawn = line;
        return line;
    }

    @ModifyArg(method = "drawChat", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/FontRenderer;drawStringWithShadow(Ljava/lang/String;FFI)I"), index = 3)
    private int clickgui$textOpacity(int original) {
        if (BetterChatModule.smooth() && clickgui$lineBeingDrawn <= clickgui$newLines) {
            int opacity = (original >> 24) & 0xFF;
            opacity *= clickgui$animationPercent;
            return (original & ~(0xFF << 24)) | (opacity << 24);
        }
        return original;
    }

    @Inject(method = "printChatMessageWithOptionalDeletion", at = @At("HEAD"))
    private void clickgui$resetPercentage(IChatComponent component, int id, CallbackInfo ci) {
        clickgui$percentComplete = 0.0F;
    }

    @ModifyVariable(method = "setChatLine", at = @At("STORE"), ordinal = 0)
    private List<IChatComponent> clickgui$setNewLines(List<IChatComponent> original) {
        clickgui$newLines = original.size() - 1;
        return original;
    }

    @ModifyVariable(method = "getChatComponent", at = @At(value = "STORE", ordinal = 0), ordinal = 3)
    private int clickgui$modifyX(int original) {
        return original - (int) BetterChatModule.appliedXOffset();
    }

    @ModifyVariable(method = "getChatComponent", at = @At(value = "STORE", ordinal = 0), ordinal = 4)
    private int clickgui$modifyY(int original) {
        return original + (int) BetterChatModule.appliedYOffset();
    }
}
