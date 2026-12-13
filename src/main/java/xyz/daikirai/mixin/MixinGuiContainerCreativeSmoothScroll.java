package xyz.daikirai.mixin;

import net.minecraft.client.gui.inventory.GuiContainerCreative;
import net.minecraft.client.renderer.InventoryEffectRenderer;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.inventory.Container;
import net.minecraft.util.MathHelper;
import org.lwjgl.input.Mouse;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.daikirai.gui.CreativeCatalog;
import xyz.daikirai.gui.SmoothScroll;

@Mixin(GuiContainerCreative.class)
public abstract class MixinGuiContainerCreativeSmoothScroll extends InventoryEffectRenderer {
    @Shadow private float currentScroll;
    @Shadow private boolean isScrolling;
    @Shadow protected abstract boolean needsScrollBars();
    @Unique private final SmoothScroll clickgui$catalogScroll = new SmoothScroll();
    @Unique private float clickgui$catalogTarget;
    @Unique private int clickgui$catalogRow = -1;
    @Unique private int clickgui$catalogPixel = -1;

    protected MixinGuiContainerCreativeSmoothScroll(Container container) {
        super(container);
    }

    @ModifyConstant(method = "<clinit>", constant = @Constant(intValue = 45), require = 1)
    private static int clickgui$catalogCapacity(int slots) {
        return slots + 9;
    }

    @ModifyConstant(method = "handleMouseClick", constant = @Constant(intValue = 45), require = 1)
    private int clickgui$creativeHotbarStart(int slot) {
        return slot + 9;
    }

    @Redirect(method = "handleMouseInput", at = @At(value = "INVOKE",
            target = "Lorg/lwjgl/input/Mouse;getEventDWheel()I", remap = false))
    private int clickgui$enqueueCreativeWheel() {
        int wheel = Mouse.getEventDWheel();
        if (wheel != 0 && needsScrollBars() && !isScrolling) {
            clickgui$catalogTarget = MathHelper.clamp_float(
                    clickgui$catalogTarget - wheel / 120.0F, 0, clickgui$catalogMaximum());
        }
        return 0;
    }

    @Inject(method = {"setCurrentCreativeTab", "updateCreativeSearch"}, at = @At("RETURN"))
    private void clickgui$resetCreativeScroll(CallbackInfo ci) {
        clickgui$catalogTarget = 0;
        clickgui$catalogScroll.snap(0);
        clickgui$catalogRow = clickgui$catalogPixel = -1;
    }

    @Inject(method = "drawScreen", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/InventoryEffectRenderer;drawScreen(IIF)V"), require = 1)
    private void clickgui$animateCreativeRows(int mouseX, int mouseY, float partialTicks, CallbackInfo ci) {
        GuiContainerCreative gui = (GuiContainerCreative) (Object) this;
        if (gui.getSelectedTabIndex() == CreativeTabs.tabInventory.getTabIndex()) return;
        int maximum = needsScrollBars() ? clickgui$catalogMaximum() : 0;
        if (isScrolling) {
            clickgui$catalogTarget = Math.round(currentScroll * maximum);
            clickgui$catalogScroll.snap(clickgui$catalogTarget);
            // The vanilla drag path has already filled the current (rounded) row.
            clickgui$catalogRow = -1;
        }
        float position = MathHelper.clamp_float(clickgui$catalogScroll.update(clickgui$catalogTarget), 0, maximum);
        if (!isScrolling) currentScroll = maximum == 0 ? 0 : position / maximum;
        int pixel = Math.round(position * 18);
        int row = pixel / 18;
        if (row != clickgui$catalogRow) {
            ((CreativeCatalog) inventorySlots).clickgui$fillCreativeRows(maximum == 0 ? 0 : (float) row / maximum);
            clickgui$catalogRow = row;
        }
        if (pixel != clickgui$catalogPixel) {
            for (int slot = 0; slot < 54; slot++) {
                inventorySlots.getSlot(slot).yDisplayPosition = 18 + slot / 9 * 18 - pixel % 18;
            }
            clickgui$catalogPixel = pixel;
        }
    }

    @Unique
    private int clickgui$catalogMaximum() {
        int items = ((CreativeCatalog) inventorySlots).clickgui$catalogSize();
        return Math.max(0, (items + 8) / 9 - 5);
    }
}
