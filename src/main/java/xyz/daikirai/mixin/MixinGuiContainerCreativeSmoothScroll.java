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
   @Shadow
   private float field_147067_x;
   @Shadow
   private boolean field_147066_y;
   @Unique
   private final SmoothScroll clickgui$catalogScroll = new SmoothScroll();
   @Unique
   private float clickgui$catalogTarget;
   @Unique
   private int clickgui$catalogRow = -1;
   @Unique
   private int clickgui$catalogPixel = -1;

   @Shadow
   protected abstract boolean func_147055_p();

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

   @Redirect(method = "handleMouseInput", at = @At(value = "INVOKE", target = "Lorg/lwjgl/input/Mouse;getEventDWheel()I", remap = false))
   private int clickgui$enqueueCreativeWheel() {
      int wheel = Mouse.getEventDWheel();
      if (wheel != 0 && this.func_147055_p() && !this.field_147066_y) {
         this.clickgui$catalogTarget = MathHelper.func_76131_a(this.clickgui$catalogTarget - wheel / 120.0F, 0.0F, this.clickgui$catalogMaximum());
      }

      return 0;
   }

   @Inject(method = {"setCurrentCreativeTab", "updateCreativeSearch"}, at = @At("RETURN"))
   private void clickgui$resetCreativeScroll(CallbackInfo ci) {
      this.clickgui$catalogTarget = 0.0F;
      this.clickgui$catalogScroll.snap(0.0F);
      this.clickgui$catalogRow = this.clickgui$catalogPixel = -1;
   }

   @Inject(method = "drawScreen", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/InventoryEffectRenderer;drawScreen(IIF)V"), require = 1)
   private void clickgui$animateCreativeRows(int mouseX, int mouseY, float partialTicks, CallbackInfo ci) {
      GuiContainerCreative gui = (GuiContainerCreative)(Object)this;
      if (gui.func_147056_g() != CreativeTabs.field_78036_m.func_78021_a()) {
         int maximum = this.func_147055_p() ? this.clickgui$catalogMaximum() : 0;
         if (this.field_147066_y) {
            this.clickgui$catalogTarget = Math.round(this.field_147067_x * maximum);
            this.clickgui$catalogScroll.snap(this.clickgui$catalogTarget);
            this.clickgui$catalogRow = -1;
         }

         float position = MathHelper.func_76131_a(this.clickgui$catalogScroll.update(this.clickgui$catalogTarget), 0.0F, maximum);
         if (!this.field_147066_y) {
            this.field_147067_x = maximum == 0 ? 0.0F : position / maximum;
         }

         int pixel = Math.round(position * 18.0F);
         int row = pixel / 18;
         if (row != this.clickgui$catalogRow) {
            ((CreativeCatalog)this.field_147002_h).clickgui$fillCreativeRows(maximum == 0 ? 0.0F : (float)row / maximum);
            this.clickgui$catalogRow = row;
         }

         if (pixel != this.clickgui$catalogPixel) {
            for (int slot = 0; slot < 54; slot++) {
               this.field_147002_h.func_75139_a(slot).field_75221_f = 18 + slot / 9 * 18 - pixel % 18;
            }

            this.clickgui$catalogPixel = pixel;
         }
      }
   }

   @Unique
   private int clickgui$catalogMaximum() {
      int items = ((CreativeCatalog)this.field_147002_h).clickgui$catalogSize();
      return Math.max(0, (items + 8) / 9 - 5);
   }
}
