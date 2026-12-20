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
   @Shadow
   protected float field_148169_q;
   @Shadow
   protected int field_148157_o;
   @Shadow
   public int field_148152_e;
   @Shadow
   public int field_148151_d;
   @Shadow
   public int field_148153_b;
   @Shadow
   public int field_148154_c;
   @Unique
   private final SmoothScroll clickgui$listScroll = new SmoothScroll();
   @Unique
   private float clickgui$listTarget;
   @Unique
   private float clickgui$lastListPosition;

   @Shadow
   public abstract int func_148135_f();

   @Redirect(method = "handleMouseInput", at = @At(value = "INVOKE", target = "Lorg/lwjgl/input/Mouse;getEventDWheel()I", remap = false))
   private int clickgui$enqueueListWheel() {
      int wheel = Mouse.getEventDWheel();
      if (wheel != 0) {
         this.clickgui$syncListPosition();
         this.clickgui$listTarget = MathHelper.func_76131_a(this.clickgui$listTarget - wheel / 120.0F * 30.0F, 0.0F, this.func_148135_f());
      }

      return 0;
   }

   @Inject(method = "bindAmountScrolled", at = @At("HEAD"))
   private void clickgui$animateList(CallbackInfo ci) {
      this.clickgui$syncListPosition();
      int maximum = this.func_148135_f();
      this.clickgui$listTarget = MathHelper.func_76131_a(this.clickgui$listTarget, 0.0F, maximum);
      this.field_148169_q = MathHelper.func_76131_a(this.clickgui$listScroll.update(this.clickgui$listTarget), 0.0F, maximum);
      if (this.field_148169_q != this.clickgui$listScroll.position()) {
         this.clickgui$listScroll.snap(this.field_148169_q);
      }

      this.clickgui$lastListPosition = this.field_148169_q;
   }

   @Inject(method = "drawSelectionBox", at = @At("HEAD"))
   private void clickgui$clipListRows(int x, int y, int mouseX, int mouseY, CallbackInfo ci) {
      UI.pushVanillaClip(this.field_148152_e, this.field_148153_b, this.field_148151_d, this.field_148154_c);
   }

   @Inject(method = "drawSelectionBox", at = @At("RETURN"))
   private void clickgui$restoreListClip(int x, int y, int mouseX, int mouseY, CallbackInfo ci) {
      UI.popVanillaClip();
   }

   @Unique
   private void clickgui$syncListPosition() {
      if (this.field_148169_q != this.clickgui$lastListPosition || this.field_148157_o >= 0 && Mouse.isButtonDown(0)) {
         this.clickgui$listTarget = this.clickgui$lastListPosition = MathHelper.func_76131_a(this.field_148169_q, 0.0F, this.func_148135_f());
         this.clickgui$listScroll.snap(this.clickgui$listTarget);
      }
   }
}
