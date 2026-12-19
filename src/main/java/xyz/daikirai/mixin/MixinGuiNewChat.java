package xyz.daikirai.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ChatLine;
import net.minecraft.client.gui.GuiNewChat;
import net.minecraft.client.gui.GuiUtilRenderComponents;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.IChatComponent;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import xyz.daikirai.gui.ChatInput;
import xyz.daikirai.gui.ChatPanel;
import xyz.daikirai.module.render.ChatModule;

import java.util.List;

/** Keep Forge's chat object (including sent history and events), replacing its layout and drawing. */
@Mixin(GuiNewChat.class)
public abstract class MixinGuiNewChat {
    @Shadow @Final private Minecraft mc;
    @Shadow @Final private List<ChatLine> drawnChatLines;
    @Shadow @Final private List<ChatLine> chatLines;
    @Shadow @Final private List<String> sentMessages;
    @Shadow private int scrollPos;
    @Shadow private boolean isScrolled;
    @Shadow public abstract boolean getChatOpen();
    @Shadow public abstract void deleteChatLine(int id);
    @Shadow public abstract void refreshChat();
    @Shadow public abstract void scroll(int amount);

    @Unique private final ChatPanel clickgui$panel = new ChatPanel();
    @Unique private int clickgui$width;
    @Unique private boolean clickgui$hidePlayers;

    @Inject(method = "setChatLine", at = @At("HEAD"), cancellable = true)
    private void clickgui$wrap(IChatComponent message, int id, int counter, boolean displayOnly, CallbackInfo ci) {
        ChatModule settings = ChatModule.get();
        if (settings == null) return;
        ci.cancel();
        // Rewrapping history must never delete the original message, including lines with a replace id.
        if (!displayOnly) {
            if (id != 0) deleteChatLine(id);
            chatLines.add(0, new ChatLine(counter, message, id));
            clickgui$trim(chatLines);
        }
        if (settings.hidePlayers() && message.getUnformattedText().contains(":")) return;
        int width = settings.width(new ScaledResolution(mc).getScaledWidth());
        List<IChatComponent> parts = GuiUtilRenderComponents.splitText(message, width - 19, mc.fontRendererObj, false, false);
        boolean readingHistory = getChatOpen() && scrollPos > 0;
        for (IChatComponent part : parts) drawnChatLines.add(0, new ChatLine(counter, part, id));
        clickgui$trim(drawnChatLines);
        if (!displayOnly) {
            if (readingHistory) {
                isScrolled = true;
                scroll(parts.size());
            }
            clickgui$panel.arrived(parts.size(), mc.fontRendererObj.FONT_HEIGHT, readingHistory, Minecraft.getSystemTime());
        }
    }

    @Unique
    private static void clickgui$trim(List<ChatLine> lines) {
        if (lines.size() > 200) lines.subList(200, lines.size()).clear();
    }

    @Inject(method = "addToSentMessages", at = @At("HEAD"))
    private void clickgui$recentMessages(String text, CallbackInfo ci) {
        if (ChatModule.get() == null) return;
        sentMessages.remove(text);
        if (sentMessages.size() >= 20) sentMessages.subList(0, sentMessages.size() - 19).clear();
    }

    @Inject(method = "getLineCount", at = @At("HEAD"), cancellable = true)
    private void clickgui$pageSize(CallbackInfoReturnable<Integer> cir) {
        ChatModule settings = ChatModule.get();
        if (settings != null) cir.setReturnValue(Math.max(1, (settings.height(getChatOpen()) - 7) / mc.fontRendererObj.FONT_HEIGHT));
    }

    @Inject(method = "drawChat", at = @At("HEAD"), cancellable = true)
    private void clickgui$draw(int counter, CallbackInfo ci) {
        ChatModule settings = ChatModule.get();
        if (settings == null) return;
        ci.cancel();
        if (mc.gameSettings.chatVisibility == EntityPlayer.EnumChatVisibility.HIDDEN) return;
        ScaledResolution screen = new ScaledResolution(mc);
        int width = settings.width(screen.getScaledWidth());
        if (clickgui$width != width || clickgui$hidePlayers != settings.hidePlayers()) {
            clickgui$width = width;
            clickgui$hidePlayers = settings.hidePlayers();
            refreshChat();
        }
        boolean open = getChatOpen();
        long now = Minecraft.getSystemTime();
        GlStateManager.pushMatrix();
        try {
            // GuiIngameForge translates to (0, screenHeight - 48) before drawChat.
            GlStateManager.translate(0, 48, 0);
            GlStateManager.enableBlend();
            GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
            clickgui$panel.draw(settings, mc.fontRendererObj, drawnChatLines, width, screen.getScaledHeight(), open, scrollPos, now);
            if (!open) ChatInput.drawClosing(width, mc.fontRendererObj.FONT_HEIGHT, now);
        } finally {
            GlStateManager.color(1, 1, 1, 1);
            GlStateManager.disableBlend();
            GlStateManager.popMatrix();
        }
    }

    @Inject(method = "getChatComponent", at = @At("HEAD"), cancellable = true)
    private void clickgui$component(int mouseX, int mouseY, CallbackInfoReturnable<IChatComponent> cir) {
        if (ChatModule.get() == null) return;
        ScaledResolution screen = new ScaledResolution(mc);
        int scale = screen.getScaleFactor();
        cir.setReturnValue(getChatOpen() && mc.gameSettings.chatVisibility != EntityPlayer.EnumChatVisibility.HIDDEN
                ? clickgui$panel.hit(mc.fontRendererObj, drawnChatLines, mouseX / (float) scale,
                        (mc.displayHeight - mouseY - 1) / (float) scale - screen.getScaledHeight()) : null);
    }

    @Inject(method = "resetScroll", at = @At("RETURN"))
    private void clickgui$resetScroll(CallbackInfo ci) { clickgui$panel.resetScroll(); }

    @Inject(method = "clearChatMessages", at = @At("RETURN"))
    private void clickgui$clear(CallbackInfo ci) { clickgui$panel.reset(); }
}
