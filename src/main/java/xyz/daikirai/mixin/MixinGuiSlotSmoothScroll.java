package xyz.daikirai.mixin;

import net.minecraft.client.gui.GuiSlot;
import net.minecraft.util.MathHelper;
import org.lwjgl.input.Mouse;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.daikirai.gui.SmoothScroll;
import xyz.daikirai.gui.onyx.render.UI;

@Mixin(GuiSlot.class)
public abstract class MixinGuiSlotSmoothScroll {
    @Shadow protected float amountScrolled;
    @Shadow protected int initialClickY;
    @Shadow public abstract int func_148135_f();
    @Shadow public int left;
    @Shadow public int right;
    @Shadow public int top;
    @Shadow public int bottom;
    @Unique private final SmoothScroll clickgui$listScroll = new SmoothScroll();
    @Unique private float clickgui$listTarget;
    @Unique private float clickgui$lastListPosition;

    @Redirect(method = "handleMouseInput", at = @At(value = "INVOKE",
            target = "Lorg/lwjgl/input/Mouse;getEventDWheel()I", remap = false))
    private int clickgui$enqueueListWheel() {
        int wheel = Mouse.getEventDWheel();
        if (wheel != 0) {
            clickgui$syncListPosition();
            clickgui$listTarget = MathHelper.clamp_float(clickgui$listTarget - wheel / 120.0F * 30,
                    0, func_148135_f());
        }
        return 0;
    }

    @Inject(method = "bindAmountScrolled", at = @At("HEAD"))
    private void clickgui$animateList(CallbackInfo ci) {
        clickgui$syncListPosition();
        int maximum = func_148135_f();
        clickgui$listTarget = MathHelper.clamp_float(clickgui$listTarget, 0, maximum);
        amountScrolled = MathHelper.clamp_float(clickgui$listScroll.update(clickgui$listTarget), 0, maximum);
        if (amountScrolled != clickgui$listScroll.position()) clickgui$listScroll.snap(amountScrolled);
        clickgui$lastListPosition = amountScrolled;
    }

    @Inject(method = "drawSelectionBox", at = @At("HEAD"))
    private void clickgui$clipListRows(int x, int y, int mouseX, int mouseY, CallbackInfo ci) {
        UI.pushVanillaClip(left, top, right, bottom);
    }

    @Inject(method = "drawSelectionBox", at = @At("RETURN"))
    private void clickgui$restoreListClip(int x, int y, int mouseX, int mouseY, CallbackInfo ci) {
        UI.popVanillaClip();
    }

    @Unique
    private void clickgui$syncListPosition() {
        // Dragging, buttons and programmatic jumps write the vanilla position directly.
        if (amountScrolled != clickgui$lastListPosition || (initialClickY >= 0 && Mouse.isButtonDown(0))) {
            clickgui$listTarget = clickgui$lastListPosition =
                    MathHelper.clamp_float(amountScrolled, 0, func_148135_f());
            clickgui$listScroll.snap(clickgui$listTarget);
        }
    }
}
