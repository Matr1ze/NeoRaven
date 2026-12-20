package xyz.daikirai.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.multiplayer.GuiConnecting;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.resources.I18n;
import net.minecraft.network.NetworkManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.daikirai.gui.onyx.LoadingOverlay;
import xyz.daikirai.gui.onyx.Text;

@Mixin(GuiConnecting.class)
public class MixinGuiConnecting {
   @Shadow
   private NetworkManager field_146371_g;

   @Inject(method = "drawScreen", at = @At("HEAD"), cancellable = true)
   private void clickgui$loadingOverlay(int mouseX, int mouseY, float partialTicks, CallbackInfo ci) {
      Minecraft mc = Minecraft.func_71410_x();
      ScaledResolution resolution = new ScaledResolution(mc);
      ServerData server = mc.func_147104_D();
      String title = I18n.func_135052_a(this.field_146371_g == null ? "connect.connecting" : "connect.authorizing", new Object[0]);
      String subtitle = server == null ? "" : Text.strip(server.field_78845_b == null ? server.field_78847_a : server.field_78845_b);
      LoadingOverlay.renderConnecting(resolution.func_78326_a(), resolution.func_78328_b(), title, subtitle, mouseX, mouseY);
      ci.cancel();
   }
}
