package xyz.daikirai.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiIngame;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.scoreboard.ScoreObjective;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.daikirai.gui.SmoothScroll;
import xyz.daikirai.gui.onyx.render.HudBlur;
import xyz.daikirai.gui.onyx.render.UI;
import xyz.daikirai.module.render.CustomGuiModule;

@Mixin(GuiIngame.class)
public abstract class MixinGuiIngame extends Gui {
   @Unique
   private boolean clickgui$scoreboardBlurred;
   @Unique
   private boolean clickgui$scoreboardBlurAttempted;
   @Unique
   private final SmoothScroll clickgui$hotbarSelection = new SmoothScroll();
   @Unique
   private Entity clickgui$hotbarPlayer;
   @Unique
   private int clickgui$lastHotbarSlot;

   @Inject(method = "renderScoreboard", at = @At("HEAD"), cancellable = true)
   private void clickgui$renderScoreboard(ScoreObjective objective, ScaledResolution scaledResolution, CallbackInfo ci) {
      this.clickgui$scoreboardBlurred = false;
      this.clickgui$scoreboardBlurAttempted = false;
      if (CustomGuiModule.replacesScoreboard()) {
         ci.cancel();
      }
   }

   @Redirect(method = "renderScoreboard", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiIngame;drawRect(IIIII)V"))
   private void clickgui$scoreboardBackground(int left, int top, int right, int bottom, int color, ScoreObjective objective, ScaledResolution resolution) {
      if (!this.clickgui$scoreboardBlurred) {
         if (!this.clickgui$scoreboardBlurAttempted && HudBlur.texture() > 0) {
            this.clickgui$scoreboardBlurAttempted = true;
            int rowHeight = bottom - top;
            int rows = Math.round((bottom - resolution.func_78328_b() / 2) * 3.0F / rowHeight);
            float panelHeight = (Math.max(1, rows) + 1) * rowHeight + 2.0F;
            this.clickgui$scoreboardBlurred = UI.drawSoftHudBackdrop(
               left - 1.0F, bottom - panelHeight, right - left + 1.0F, panelHeight + 1.0F, 4.0F, -15395555
            );
         }

         if (!this.clickgui$scoreboardBlurred) {
            func_73734_a(left, top, right, bottom, color);
         }
      }
   }

   @ModifyArg(
      method = "renderScoreboard",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/FontRenderer;drawString(Ljava/lang/String;III)I"),
      index = 3
   )
   private int clickgui$scoreboardText(int color) {
      return this.clickgui$scoreboardBlurred ? color | 0xFF000000 : color;
   }

   @Redirect(method = "renderTooltip", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiIngame;drawTexturedModalRect(IIIIII)V", ordinal = 1))
   private void clickgui$drawHotbarSelection(GuiIngame gui, int x, int y, int u, int v, int w, int h) {
      Entity player = Minecraft.func_71410_x().func_175606_aa();
      int slot = ((EntityPlayer)player).field_71071_by.field_70461_c;
      if (player != this.clickgui$hotbarPlayer) {
         this.clickgui$hotbarPlayer = player;
         this.clickgui$hotbarSelection.snap(slot);
      } else {
         int change = slot - this.clickgui$lastHotbarSlot;
         float visible = this.clickgui$hotbarSelection.position();
         if (change == 8 && visible < 1.0F) {
            this.clickgui$hotbarSelection.snap(visible + 9.0F);
         }

         if (change == -8 && visible > 7.0F) {
            this.clickgui$hotbarSelection.snap(visible - 9.0F);
         }
      }

      this.clickgui$lastHotbarSlot = slot;
      float position = this.clickgui$hotbarSelection.update(slot);
      int left = x - slot * 20;
      int selection = left + Math.round(position * 20.0F);
      if (position >= 0.0F && position <= 8.0F) {
         gui.func_73729_b(selection, y, u, v, w, h);
      } else {
         UI.pushVanillaClip(left, y, left + 184, y + h);

         try {
            gui.func_73729_b(selection, y, u, v, w, h);
            gui.func_73729_b(selection + (position < 0.0F ? 180 : -180), y, u, v, w, h);
         } finally {
            UI.popVanillaClip();
         }
      }
   }
}
