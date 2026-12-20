package xyz.daikirai.mixin;

import java.io.IOException;
import net.minecraft.client.LoadingScreenRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.SoundHandler;
import net.minecraft.client.gui.GuiDownloadTerrain;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.multiplayer.GuiConnecting;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.renderer.EntityRenderer;
import net.minecraft.client.renderer.RenderGlobal;
import net.minecraft.client.renderer.texture.TextureManager;
import org.lwjgl.opengl.Display;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import xyz.daikirai.client.ImeCompatibility;
import xyz.daikirai.gui.onyx.menu.AndroidScreens;
import xyz.daikirai.gui.onyx.menu.EarlySplash;
import xyz.daikirai.gui.onyx.menu.StartupAnimation;
import xyz.daikirai.gui.onyx.render.GuiFont;
import xyz.daikirai.gui.onyx.render.GuiOpenAnimation;
import xyz.daikirai.hook.Hooks;
import xyz.daikirai.module.render.WarpTransitionModule;
import xyz.daikirai.render.victory.VictoryPlayback;
import xyz.daikirai.via.modern.ViaHooks;

@Mixin(Minecraft.class)
public class MixinMinecraft {
   private static final int HIDDEN_FPS = 20;
   private static final int MENU_FPS = 120;
   @Shadow
   public GuiScreen field_71462_r;

   @Redirect(
      method = "loadWorld(Lnet/minecraft/client/multiplayer/WorldClient;Ljava/lang/String;)V",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/client/audio/SoundHandler;stopSounds()V")
   )
   private void onyx$stopWorldSounds(SoundHandler sounds, WorldClient nextWorld, String loadingMessage) {
      VictoryPlayback.stopWorldSounds(sounds, nextWorld != null);
   }

   @Redirect(
      method = "loadWorld(Lnet/minecraft/client/multiplayer/WorldClient;Ljava/lang/String;)V",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/client/LoadingScreenRenderer;displayLoadingString(Ljava/lang/String;)V")
   )
   private void onyx$keepServerTransitionVisible(LoadingScreenRenderer screen, String text, WorldClient nextWorld, String loadingMessage) {
      if (!this.onyx$hasLoadingOverlay(nextWorld)) {
         screen.func_73719_c(text);
      }
   }

   @Inject(method = "loadWorld(Lnet/minecraft/client/multiplayer/WorldClient;Ljava/lang/String;)V", at = @At("HEAD"))
   private void clickgui$warpBeforeWorldSwitch(WorldClient nextWorld, String loadingMessage, CallbackInfo ci) {
      WarpTransitionModule.beforeLoadWorld(nextWorld);
   }

   @Redirect(
      method = "loadWorld(Lnet/minecraft/client/multiplayer/WorldClient;Ljava/lang/String;)V",
      at = @At(value = "INVOKE", target = "Ljava/lang/System;gc()V")
   )
   private void clickgui$warpSkipsFullGc() {
      Minecraft mc = (Minecraft)(Object)this;
      if (mc.func_71387_A() && !WarpTransitionModule.hidesLoadingScreen()) {
         System.gc();
      }
   }

   @Redirect(
      method = "loadWorld(Lnet/minecraft/client/multiplayer/WorldClient;Ljava/lang/String;)V",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/client/LoadingScreenRenderer;resetProgressAndMessage(Ljava/lang/String;)V")
   )
   private void clickgui$warpHidesLoadingReset(LoadingScreenRenderer screen, String text, WorldClient nextWorld, String loadingMessage) {
      if (!this.onyx$hasLoadingOverlay(nextWorld)) {
         screen.func_73721_b(text);
      }
   }

   private boolean onyx$hasLoadingOverlay(WorldClient nextWorld) {
      Minecraft mc = (Minecraft)(Object)this;
      return WarpTransitionModule.hidesLoadingScreen()
         || this.field_71462_r instanceof GuiConnecting
         || AndroidScreens.coversWorldLoading(mc, nextWorld == null);
   }

   @Inject(method = "displayGuiScreen", at = @At("HEAD"), cancellable = true)
   private void clickgui$warpSkipsTerrainScreen(GuiScreen screen, CallbackInfo ci) {
      if (screen instanceof GuiDownloadTerrain && WarpTransitionModule.hidesLoadingScreen()) {
         ci.cancel();
      }
   }

   @Redirect(
      method = "loadWorld(Lnet/minecraft/client/multiplayer/WorldClient;Ljava/lang/String;)V",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/renderer/RenderGlobal;setWorldAndLoadRenderers(Lnet/minecraft/client/multiplayer/WorldClient;)V"
      )
   )
   private void clickgui$warpKeepsRenderer(RenderGlobal renderer, WorldClient world, WorldClient nextWorld, String loadingMessage) {
      if (nextWorld == null || !WarpTransitionModule.keepsRenderer()) {
         renderer.func_72732_a(world);
      }
   }

   @Inject(method = "displayGuiScreen", at = @At("RETURN"))
   private void onyx$screenOpened(GuiScreen requested, CallbackInfo ci) {
      GuiOpenAnimation.opened(this.field_71462_r);
      ImeCompatibility.onScreenChanged();
   }

   @Inject(method = "drawSplashScreen", at = @At("HEAD"), cancellable = true)
   private void neoraven$earlySplash(TextureManager textures, CallbackInfo ci) {
      EarlySplash.draw(textures);
      ci.cancel();
   }

   @Inject(method = "createDisplay", at = @At("RETURN"))
   private void neoraven$splashPrepare(CallbackInfo ci) {
      StartupAnimation.prepare();
   }

   @Redirect(method = "runTick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiScreen;handleInput()V"))
   private void onyx$screenInput(GuiScreen screen) throws IOException {
      GuiFont.begin();

      try {
         screen.func_146269_k();
      } finally {
         GuiFont.end();
      }
   }

   @Redirect(method = "runTick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiScreen;handleMouseInput()V"))
   private void onyx$mouseInput(GuiScreen screen) throws IOException {
      GuiFont.begin();

      try {
         screen.func_146274_d();
      } finally {
         GuiFont.end();
      }
   }

   @Redirect(method = "runTick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiScreen;updateScreen()V"))
   private void onyx$screenTick(GuiScreen screen) {
      GuiFont.begin();

      try {
         screen.func_73876_c();
      } finally {
         GuiFont.end();
      }
   }

   @Redirect(
      method = {"displayGuiScreen", "resize"},
      at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiScreen;setWorldAndResolution(Lnet/minecraft/client/Minecraft;II)V")
   )
   private void onyx$screenInit(GuiScreen screen, Minecraft mc, int width, int height) {
      GuiFont.begin();

      try {
         screen.func_146280_a(mc, width, height);
      } finally {
         GuiFont.end();
      }
   }

   @Redirect(method = "runTick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/EntityRenderer;getMouseOver(F)V"))
   private void clickgui$getMouseOver(EntityRenderer renderer, float partialTicks) {
      Hooks.getMouseOver();
   }

   @Inject(method = "getLimitFramerate", at = @At("HEAD"), cancellable = true)
   private void onyx$menuFramerate(CallbackInfoReturnable<Integer> cir) {
      Minecraft minecraft = (Minecraft)(Object)this;
      if (!Display.isVisible()) {
         cir.setReturnValue(20);
      } else {
         int limit = minecraft.field_71474_y == null ? 120 : minecraft.field_71474_y.field_74350_i;
         if (minecraft.field_71441_e == null || minecraft.field_71462_r != null) {
            limit = Math.min(limit, 120);
         }

         cir.setReturnValue(limit);
      }
   }

   @Inject(method = "runTick", at = @At("RETURN"), require = 1)
   private void neoraven$finishViaClientTick(CallbackInfo ci) {
      ViaHooks.onClientTickEnd();
   }
}
