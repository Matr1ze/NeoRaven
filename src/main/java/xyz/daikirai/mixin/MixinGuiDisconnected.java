package xyz.daikirai.mixin;

import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiDisconnected;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.I18n;
import net.minecraft.util.IChatComponent;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.daikirai.client.UiLanguage;
import xyz.daikirai.gui.onyx.menu.ConnectionDialog;

import java.io.IOException;

/** Server failures and kicks use GuiDisconnected. Voluntary exits bypass this screen. */
@Mixin(GuiDisconnected.class)
public abstract class MixinGuiDisconnected extends GuiScreen {
    @Shadow private String reason;
    @Shadow private IChatComponent message;
    @Unique private ConnectionDialog onyx$notice;

    @Inject(method = "initGui", at = @At("RETURN"))
    private void onyx$initNotice(CallbackInfo ci) {
        if (onyx$notice == null) {
            String title = reason;
            if (reason.equals(I18n.format("disconnect.lost"))) title = UiLanguage.text("Disconnected");
            else if (reason.equals(I18n.format("connect.failed"))) title = UiLanguage.text("Connection failed");
            onyx$notice = ConnectionDialog.disconnected(title, message.getUnformattedText());
        }
        for (GuiButton button : buttonList) {
            if (button.id == 0) onyx$notice.placeBack(button, width, height);
        }
    }

    @Inject(method = "drawScreen", at = @At("HEAD"), cancellable = true)
    private void onyx$drawNotice(int x, int y, float ticks, CallbackInfo ci) {
        onyx$notice.show(width, height, x, y);
        ci.cancel();
    }

    @Override
    public void handleMouseInput() throws IOException {
        int wheel = Mouse.getEventDWheel();
        super.handleMouseInput();
        if (wheel != 0) onyx$notice.scroll(wheel > 0 ? -2 : 2);
    }

    @Inject(method = "keyTyped", at = @At("HEAD"), cancellable = true)
    private void onyx$noticeKey(char c, int key, CallbackInfo ci) throws IOException {
        switch (key) {
            case Keyboard.KEY_UP: onyx$notice.scroll(-1); break;
            case Keyboard.KEY_DOWN: onyx$notice.scroll(1); break;
            case Keyboard.KEY_PRIOR: onyx$notice.scroll(-9); break;
            case Keyboard.KEY_NEXT: onyx$notice.scroll(9); break;
            case Keyboard.KEY_ESCAPE:
            case Keyboard.KEY_RETURN:
                for (GuiButton button : buttonList) {
                    if (button.id == 0 && button.enabled && button.visible) {
                        actionPerformed(button);
                        break;
                    }
                }
                break;
            default: return;
        }
        ci.cancel();
    }
}
