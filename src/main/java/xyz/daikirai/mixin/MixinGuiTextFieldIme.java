package xyz.daikirai.mixin;

import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.MathHelper;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.daikirai.gui.SmoothScroll;
import xyz.daikirai.gui.onyx.render.ImeOverlay;
import xyz.daikirai.gui.onyx.render.UI;

@Mixin(GuiTextField.class)
public abstract class MixinGuiTextFieldIme {
   @Shadow
   private int field_146225_q;
   @Shadow
   private int field_146223_s;
   @Shadow
   @Final
   private FontRenderer field_146211_a;
   @Shadow
   private int field_146219_i;
   @Unique
   private final SmoothScroll clickgui$textScroll = new SmoothScroll();
   @Unique
   private int clickgui$textTarget;
   @Unique
   private float clickgui$targetTextPixels;
   @Unique
   private float clickgui$renderedTextPixels;
   @Unique
   private float clickgui$textInset;
   @Unique
   private boolean clickgui$textClip;

   @Inject(method = "drawTextBox", at = @At(value = "FIELD", target = "Lnet/minecraft/client/gui/GuiTextField;lineScrollOffset:I", ordinal = 0))
   private void clickgui$animateTextScroll(CallbackInfo ci) {
      GuiTextField field = (GuiTextField)(Object)this;
      String text = field.func_146179_b();
      this.clickgui$textTarget = this.field_146225_q;
      this.clickgui$targetTextPixels = this.field_146211_a.func_78256_a(text.substring(0, this.field_146225_q));
      if (!field.func_146206_l() || this.field_146211_a.func_78260_a()) {
         this.clickgui$textScroll.snap(this.clickgui$targetTextPixels);
      }

      this.clickgui$renderedTextPixels = MathHelper.func_76131_a(
         this.clickgui$textScroll.update(this.clickgui$targetTextPixels), 0.0F, this.field_146211_a.func_78256_a(text)
      );
      if (this.clickgui$renderedTextPixels != this.clickgui$targetTextPixels) {
         int visible = this.field_146211_a.func_78269_a(text, (int)this.clickgui$renderedTextPixels).length();
         this.field_146225_q = Math.min(visible, Math.min(field.func_146198_h(), this.field_146223_s));
         this.clickgui$textInset = this.clickgui$renderedTextPixels - this.field_146211_a.func_78256_a(text.substring(0, this.field_146225_q));
         int x = field.field_146209_f + (field.func_146181_i() ? 4 : 0);
         UI.pushVanillaClip(x, field.field_146210_g - 1, x + field.func_146200_o(), field.field_146210_g + this.field_146219_i + 1);
         GlStateManager.func_179094_E();
         GlStateManager.func_179109_b(-this.clickgui$textInset, 0.0F, 0.0F);
         this.clickgui$textClip = true;
      }
   }

   @Redirect(
      method = "drawTextBox",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/FontRenderer;trimStringToWidth(Ljava/lang/String;I)Ljava/lang/String;")
   )
   private String clickgui$drawPartialCharacter(FontRenderer font, String text, int width) {
      if (!this.clickgui$textClip) {
         return font.func_78269_a(text, width);
      }

      String visible = font.func_78269_a(text, width + (int)Math.ceil(this.clickgui$textInset));
      return visible.length() == text.length() ? visible : text.substring(0, visible.length() + 1);
   }

   @Redirect(method = "mouseClicked", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiTextField;setCursorPosition(I)V"))
   private void clickgui$alignTextClick(GuiTextField field, int position, int mouseX, int mouseY, int button) {
      if (field.func_146176_q() && this.clickgui$renderedTextPixels != this.clickgui$targetTextPixels && !this.field_146211_a.func_78260_a()) {
         int left = field.field_146209_f + (field.func_146181_i() ? 4 : 0);
         int pixel = Math.max(0, Math.round(mouseX - left + this.clickgui$renderedTextPixels));
         position = this.field_146211_a.func_78269_a(field.func_146179_b(), pixel).length();
      }

      field.func_146190_e(position);
   }

   @Inject(method = "drawTextBox", at = @At("RETURN"))
   private void onyx$imeCaret(CallbackInfo ci) {
      GuiTextField field = (GuiTextField)(Object)this;
      if (this.clickgui$textClip) {
         GlStateManager.func_179121_F();
         UI.popVanillaClip();
         this.field_146225_q = this.clickgui$textTarget;
         this.clickgui$textClip = false;
      }

      if (field.func_146176_q() && field.func_146206_l()) {
         String text = field.func_146179_b();
         int inset = field.func_146181_i() ? 4 : 0;
         int cursor = Math.min(text.length(), field.func_146198_h());
         int width = this.field_146211_a.func_78256_a(text.substring(0, cursor));
         int offset = MathHelper.func_76125_a(Math.round(width - this.clickgui$renderedTextPixels), 0, field.func_146200_o());
         ImeOverlay.anchor(field.field_146209_f + inset + offset, field.field_146210_g, this.field_146219_i);
      }
   }
}
