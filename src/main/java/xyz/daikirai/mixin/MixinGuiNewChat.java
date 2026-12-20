package xyz.daikirai.mixin;

import java.util.List;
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

@Mixin(GuiNewChat.class)
public abstract class MixinGuiNewChat extends Gui {
   @Shadow
   private boolean field_146251_k;
   @Shadow
   @Final
   private Minecraft field_146247_f;
   @Shadow
   @Final
   private List<ChatLine> field_146253_i;
   @Shadow
   private int field_146250_j;
   private float clickgui$percentComplete;
   private int clickgui$newLines;
   private long clickgui$prevMillis = System.currentTimeMillis();
   private float clickgui$animationPercent;
   private int clickgui$lineBeingDrawn;
   @Unique
   private boolean clickgui$blurredPanel;
   @Unique
   private final SmoothScroll clickgui$chatScroll = new SmoothScroll();
   @Unique
   private final SmoothScroll clickgui$chatHeight = new SmoothScroll();
   @Unique
   private int clickgui$chatTarget;
   @Unique
   private int clickgui$visibleChatRow;
   @Unique
   private float clickgui$chatOffset;
   @Unique
   private float clickgui$visibleChatHeight;
   @Unique
   private boolean clickgui$chatClip;

   @Shadow
   public abstract float func_146244_h();

   @Shadow
   public abstract int func_146232_i();

   @Shadow
   public abstract boolean func_146241_e();

   private void clickgui$updatePercentage(long diff) {
      if (this.clickgui$percentComplete < 1.0F) {
         this.clickgui$percentComplete += 0.004F * (float)diff;
      }

      this.clickgui$percentComplete = Math.max(0.0F, Math.min(1.0F, this.clickgui$percentComplete));
   }

   @Inject(method = "drawChat", at = @At("HEAD"))
   private void clickgui$tickAnimation(int updateCounter, CallbackInfo ci) {
      this.clickgui$blurredPanel = false;
      long current = System.currentTimeMillis();
      long diff = current - this.clickgui$prevMillis;
      this.clickgui$prevMillis = current;
      this.clickgui$updatePercentage(diff);
      float t = this.clickgui$percentComplete;
      this.clickgui$animationPercent = Math.max(0.0F, Math.min(1.0F, 1.0F - --t * t * t * t));
      this.clickgui$chatTarget = this.field_146250_j;
      int page = this.func_146232_i();
      if (!this.func_146241_e()) {
         this.clickgui$chatScroll.snap(this.field_146250_j);
         this.clickgui$chatHeight.snap(page * 9);
      }

      this.clickgui$visibleChatHeight = this.clickgui$chatHeight.update(page * 9);
      int maximum = Math.max(0, this.field_146253_i.size() - page);
      float position = MathHelper.func_76131_a(this.clickgui$chatScroll.update(Math.min(this.field_146250_j, maximum)), 0.0F, maximum);
      this.clickgui$visibleChatRow = (int)position;
      this.clickgui$chatOffset = (position - this.clickgui$visibleChatRow) * 9.0F;
      this.field_146250_j = this.clickgui$visibleChatRow;
   }

   @Inject(method = "drawChat", at = @At("RETURN"))
   private void clickgui$restoreChatTarget(int updateCounter, CallbackInfo ci) {
      if (this.clickgui$chatClip) {
         UI.popVanillaClip();
         this.clickgui$chatClip = false;
      }

      this.field_146250_j = this.clickgui$chatTarget;
   }

   @Redirect(method = "drawChat", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiNewChat;getLineCount()I"))
   private int clickgui$drawPartialChatLine(GuiNewChat chat) {
      return chat.func_146232_i() + (this.clickgui$chatOffset > 0.0F ? 1 : 0);
   }

   @Inject(method = "drawChat", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GlStateManager;scale(FFF)V", shift = At.Shift.AFTER))
   private void clickgui$translateChatRows(int updateCounter, CallbackInfo ci) {
      if (this.clickgui$chatOffset != 0.0F || this.clickgui$visibleChatHeight != this.func_146232_i() * 9) {
         float right = MathHelper.func_76123_f(this.func_146228_f() / this.func_146244_h()) + 4;
         UI.pushVanillaClip(-4.0F, -this.clickgui$visibleChatHeight, right, 0.0F);
         this.clickgui$chatClip = true;
         GlStateManager.func_179109_b(0.0F, this.clickgui$chatOffset, 0.0F);
      }
   }

   @Shadow
   public abstract int func_146228_f();

   @Redirect(method = "drawChat", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GlStateManager;translate(FFF)V", ordinal = 1))
   private void clickgui$endChatRows(float x, float y, float z) {
      if (this.clickgui$chatClip) {
         GlStateManager.func_179109_b(0.0F, -this.clickgui$chatOffset, 0.0F);
         UI.popVanillaClip();
         this.clickgui$chatClip = false;
      }

      GlStateManager.func_179109_b(x, y, z);
   }

   @Inject(method = {"resetScroll", "clearChatMessages"}, at = @At("RETURN"))
   private void clickgui$resetChatScroll(CallbackInfo ci) {
      this.clickgui$chatScroll.snap(0.0F);
      this.clickgui$visibleChatRow = 0;
      this.clickgui$chatOffset = 0.0F;
   }

   @Redirect(method = "setChatLine", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiNewChat;scroll(I)V"))
   private void clickgui$keepChatHistoryInPlace(GuiNewChat chat, int lines) {
      chat.func_146229_b(lines);
      this.clickgui$chatScroll.snap(this.clickgui$chatScroll.position() + lines);
   }

   @Inject(method = "getChatComponent", at = @At("HEAD"), cancellable = true)
   private void clickgui$clipChatHit(int mouseX, int mouseY, CallbackInfoReturnable<IChatComponent> cir) {
      if (this.func_146241_e()
         && this.clickgui$visibleChatHeight < this.func_146232_i() * 9
         && this.clickgui$chatMouseY(mouseY) >= this.clickgui$visibleChatHeight) {
         cir.setReturnValue(null);
      }
   }

   @Redirect(method = "getChatComponent", at = @At(value = "FIELD", target = "Lnet/minecraft/client/gui/GuiNewChat;scrollPos:I"))
   private int clickgui$chatHitIndex(GuiNewChat chat, int mouseX, int mouseY) {
      if (this.clickgui$chatOffset == 0.0F) {
         return this.clickgui$visibleChatRow;
      }

      float y = this.clickgui$chatMouseY(mouseY);
      return this.clickgui$visibleChatRow + MathHelper.func_76141_d(y + this.clickgui$chatOffset) / 9 - MathHelper.func_76141_d(y) / 9;
   }

   @Unique
   private float clickgui$chatMouseY(int mouseY) {
      int scale = new ScaledResolution(this.field_146247_f).func_78325_e();
      return (mouseY / scale - 27 + (int)BetterChatModule.appliedYOffset()) / this.func_146244_h();
   }

   @Inject(
      method = "drawChat",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GlStateManager;pushMatrix()V", ordinal = 0, shift = At.Shift.AFTER)
   )
   private void clickgui$translate(int updateCounter, CallbackInfo ci) {
      float y = BetterChatModule.appliedYOffset();
      if (BetterChatModule.smooth()
         && !this.field_146251_k
         && this.clickgui$chatTarget == 0
         && this.clickgui$visibleChatRow == 0
         && this.clickgui$chatOffset == 0.0F) {
         y += (9.0F - 9.0F * this.clickgui$animationPercent) * this.func_146244_h();
      }

      GlStateManager.func_179109_b(BetterChatModule.appliedXOffset(), y, 0.0F);
   }

   @Redirect(method = "drawChat", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiNewChat;drawRect(IIIII)V", ordinal = 0))
   private void clickgui$transparentBackground(int left, int top, int right, int bottom, int color, int updateCounter) {
      if (!BetterChatModule.clear() && !this.clickgui$blurredPanel) {
         if (HudBlur.texture() > 0) {
            int line = -bottom / 9;
            int visible = this.func_146232_i() + (this.clickgui$chatOffset > 0.0F ? 1 : 0);
            int last = Math.min(visible, this.field_146253_i.size() - this.field_146250_j) - 1;
            if (!this.func_146241_e()) {
               float opacity = this.field_146247_f.field_71474_y.field_74357_r * 0.9F + 0.1F;

               while (last > line) {
                  ChatLine candidate = this.field_146253_i.get(this.field_146250_j + last);
                  if (candidate != null) {
                     double fade = MathHelper.func_151237_a((200 - (updateCounter - candidate.func_74540_b())) / 20.0, 0.0, 1.0);
                     if ((int)(255.0 * fade * fade) * opacity >= 4.0F) {
                        break;
                     }
                  }

                  last--;
               }
            }

            int panelColor = (color >>> 24) * 2 << 24 | 1381661;
            this.clickgui$blurredPanel = UI.drawSoftHudBackdrop(left, top - 9 * (last - line), right - left, 9 * (last - line + 1), 4.0F, panelColor);
         }

         if (!this.clickgui$blurredPanel) {
            func_73734_a(left, top, right, bottom, color);
         }
      }
   }

   @ModifyArg(method = "drawChat", at = @At(value = "INVOKE", target = "Ljava/util/List;get(I)Ljava/lang/Object;", ordinal = 0, remap = false), index = 0)
   private int clickgui$lineBeingDrawn(int line) {
      this.clickgui$lineBeingDrawn = line;
      return line;
   }

   @ModifyArg(
      method = "drawChat",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/FontRenderer;drawStringWithShadow(Ljava/lang/String;FFI)I"),
      index = 3
   )
   private int clickgui$textOpacity(int original) {
      if (BetterChatModule.smooth() && this.clickgui$lineBeingDrawn <= this.clickgui$newLines) {
         int opacity = original >> 24 & 0xFF;
         opacity = (int)(opacity * this.clickgui$animationPercent);
         return original & 16777215 | opacity << 24;
      } else {
         return original;
      }
   }

   @Inject(method = "printChatMessageWithOptionalDeletion", at = @At("HEAD"))
   private void clickgui$resetPercentage(IChatComponent component, int id, CallbackInfo ci) {
      this.clickgui$percentComplete = 0.0F;
   }

   @ModifyVariable(method = "setChatLine", at = @At("STORE"), ordinal = 0)
   private List<IChatComponent> clickgui$setNewLines(List<IChatComponent> original) {
      this.clickgui$newLines = original.size() - 1;
      return original;
   }

   @ModifyVariable(method = "getChatComponent", at = @At(value = "STORE", ordinal = 0), ordinal = 3)
   private int clickgui$modifyX(int original) {
      return original - (int)BetterChatModule.appliedXOffset();
   }

   @ModifyVariable(method = "getChatComponent", at = @At(value = "STORE", ordinal = 0), ordinal = 4)
   private int clickgui$modifyY(int original) {
      return original + (int)BetterChatModule.appliedYOffset();
   }
}
