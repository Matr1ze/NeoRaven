package xyz.daikirai.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiDownloadTerrain;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.resources.I18n;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.daikirai.gui.onyx.LoadingOverlay;
import xyz.daikirai.gui.onyx.Text;
import xyz.daikirai.module.render.WarpTransitionModule;

@Mixin(GuiDownloadTerrain.class)
public class MixinGuiDownloadTerrain {
   @Inject(method = "drawScreen", at = @At("HEAD"), cancellable = true)
   private void clickgui$loadingOverlay(int mouseX, int mouseY, float partialTicks, CallbackInfo ci) {
      if (WarpTransitionModule.hidesLoadingScreen()) {
         ci.cancel();
      } else {
         Minecraft mc = Minecraft.func_71410_x();
         ScaledResolution resolution = new ScaledResolution(mc);
         ServerData server = mc.func_147104_D();
         LoadingOverlay.render(
            resolution.func_78326_a(),
            resolution.func_78328_b(),
            I18n.func_135052_a("multiplayer.downloadingTerrain", new Object[0]),
            server == null ? "" : Text.strip(server.field_78847_a)
         );
      }
   }

   @Redirect(method = "drawScreen", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiDownloadTerrain;drawBackground(I)V"))
   private void clickgui$ownBackdrop(GuiDownloadTerrain screen, int tint) {
   }

   @Redirect(
      method = "drawScreen",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/gui/GuiDownloadTerrain;drawCenteredString(Lnet/minecraft/client/gui/FontRenderer;Ljava/lang/String;III)V"
      )
   )
   private void clickgui$ownStatus(GuiDownloadTerrain screen, FontRenderer font, String text, int x, int y, int color) {
   }
}
