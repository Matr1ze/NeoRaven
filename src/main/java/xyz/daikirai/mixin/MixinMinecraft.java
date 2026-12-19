package xyz.daikirai.mixin;

import xyz.daikirai.hook.Hooks;
import net.minecraft.client.LoadingScreenRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.GuiConnecting;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.renderer.EntityRenderer;
import net.minecraft.client.gui.GuiScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.lwjgl.opengl.Display;
import xyz.daikirai.gui.onyx.menu.AndroidScreens;
import xyz.daikirai.gui.onyx.render.GuiFont;
import xyz.daikirai.gui.onyx.render.GuiOpenAnimation;
import xyz.daikirai.module.render.WarpTransitionModule;

import java.io.IOException;

@Mixin(Minecraft.class)
public class MixinMinecraft {
    /** Frame rate used while the window is unfocused or minimized. */
    private static final int HIDDEN_FPS = 20;
    /** Ceiling for the title screen and any open screen, whatever Max Framerate says. */
    private static final int MENU_FPS = 120;

    @Shadow public GuiScreen currentScreen;

    @Redirect(method = "loadWorld(Lnet/minecraft/client/multiplayer/WorldClient;Ljava/lang/String;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/audio/SoundHandler;stopSounds()V"))
    private void onyx$stopWorldSounds(net.minecraft.client.audio.SoundHandler sounds,
                                      WorldClient nextWorld, String loadingMessage) {
        xyz.daikirai.render.victory.VictoryPlayback.stopWorldSounds(sounds, nextWorld != null);
    }

    @Redirect(method = "loadWorld(Lnet/minecraft/client/multiplayer/WorldClient;Ljava/lang/String;)V",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/LoadingScreenRenderer;displayLoadingString(Ljava/lang/String;)V"))
    private void onyx$keepServerTransitionVisible(LoadingScreenRenderer screen, String text,
                                                  WorldClient nextWorld, String loadingMessage) {
        // This call swaps a vanilla dirt frame immediately, before the next GUI can draw.
        if (!onyx$hasLoadingOverlay(nextWorld)) {
            screen.displayLoadingString(text);
        }
    }

    /** Lets Warp Transition keep the departure world at the exact moment of a world switch, whatever path caused it. */
    @Inject(method = "loadWorld(Lnet/minecraft/client/multiplayer/WorldClient;Ljava/lang/String;)V", at = @At("HEAD"))
    private void clickgui$warpBeforeWorldSwitch(WorldClient nextWorld, String loadingMessage, CallbackInfo ci) {
        xyz.daikirai.gui.onyx.WorldTransferScreen.beforeLoad((Minecraft) (Object) this, nextWorld);
        WarpTransitionModule.beforeLoadWorld(nextWorld);
    }

    /** A full GC here stalls the client before it can render the next multiplayer loading frame. */
    @Redirect(method = "loadWorld(Lnet/minecraft/client/multiplayer/WorldClient;Ljava/lang/String;)V",
            at = @At(value = "INVOKE", target = "Ljava/lang/System;gc()V"))
    private void clickgui$warpSkipsFullGc() {
        Minecraft mc = (Minecraft) (Object) this;
        if (mc.isIntegratedServerRunning() && !WarpTransitionModule.hidesLoadingScreen()) {
            System.gc();
        }
    }

    /** The other direct-to-screen loading frame in loadWorld (the texture-pack background); hidden during a warp. */
    @Redirect(method = "loadWorld(Lnet/minecraft/client/multiplayer/WorldClient;Ljava/lang/String;)V",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/LoadingScreenRenderer;resetProgressAndMessage(Ljava/lang/String;)V"))
    private void clickgui$warpHidesLoadingReset(LoadingScreenRenderer screen, String text,
                                               WorldClient nextWorld, String loadingMessage) {
        if (!onyx$hasLoadingOverlay(nextWorld)) {
            screen.resetProgressAndMessage(text);
        }
    }

    private boolean onyx$hasLoadingOverlay(WorldClient nextWorld) {
        Minecraft mc = (Minecraft) (Object) this;
        return WarpTransitionModule.hidesLoadingScreen()
                || currentScreen instanceof GuiConnecting
                || AndroidScreens.coversWorldLoading(mc, nextWorld == null);
    }

    /**
     * No terrain screen during a warp: the animation covers the screen, and keeping the screen closed
     * keeps the mouse grabbed so the view can still turn while the new world loads in the background.
     */
    @Inject(method = "displayGuiScreen", at = @At("HEAD"), cancellable = true)
    private void clickgui$warpSkipsTerrainScreen(GuiScreen screen, CallbackInfo ci) {
        if (screen instanceof net.minecraft.client.gui.GuiDownloadTerrain
                && WarpTransitionModule.hidesLoadingScreen()) {
            ci.cancel();
        }
    }

    /** During a cross-world Warp Transition the renderer stays on the departure (fake) world. */
    @Redirect(method = "loadWorld(Lnet/minecraft/client/multiplayer/WorldClient;Ljava/lang/String;)V",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/RenderGlobal;setWorldAndLoadRenderers(Lnet/minecraft/client/multiplayer/WorldClient;)V"))
    private void clickgui$warpKeepsRenderer(net.minecraft.client.renderer.RenderGlobal renderer, WorldClient world,
                                           WorldClient nextWorld, String loadingMessage) {
        if (nextWorld != null && WarpTransitionModule.keepsRenderer()) return;
        renderer.setWorldAndLoadRenderers(world);
    }

    @Inject(method = "displayGuiScreen", at = @At("RETURN"))
    private void onyx$screenOpened(GuiScreen requested, CallbackInfo ci) {
        GuiOpenAnimation.opened(currentScreen);
        xyz.daikirai.client.ImeCompatibility.onScreenChanged();
    }

    /** Replaces the vanilla Mojang splash with the animated NeoRaven loading screen. */
    @Inject(method = "drawSplashScreen", at = @At("HEAD"), cancellable = true)
    private void neoraven$earlySplash(net.minecraft.client.renderer.texture.TextureManager textures,
                                      CallbackInfo ci) {
        xyz.daikirai.gui.onyx.menu.EarlySplash.draw(textures);
        ci.cancel();
    }

    /** Prepares the loading screen as soon as the display exists, before Forge's splash worker. */
    @Inject(method = "createDisplay", at = @At("RETURN"))
    private void neoraven$splashPrepare(CallbackInfo ci) {
        xyz.daikirai.gui.onyx.menu.StartupAnimation.prepare();
    }

    @Redirect(method = "runTick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiScreen;handleInput()V"))
    private void onyx$screenInput(GuiScreen screen) throws IOException {
        GuiFont.begin();
        try {
            screen.handleInput();
        } finally {
            GuiFont.end();
        }
    }

    @Redirect(method = "runTick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiScreen;handleMouseInput()V"))
    private void onyx$mouseInput(GuiScreen screen) throws IOException {
        GuiFont.begin();
        try {
            screen.handleMouseInput();
        } finally {
            GuiFont.end();
        }
    }

    @Redirect(method = "runTick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiScreen;updateScreen()V"))
    private void onyx$screenTick(GuiScreen screen) {
        GuiFont.begin();
        try {
            screen.updateScreen();
        } finally {
            GuiFont.end();
        }
    }

    @Redirect(method = {"displayGuiScreen", "resize"}, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiScreen;setWorldAndResolution(Lnet/minecraft/client/Minecraft;II)V"))
    private void onyx$screenInit(GuiScreen screen, Minecraft mc, int width, int height) {
        GuiFont.begin();
        try {
            screen.setWorldAndResolution(mc, width, height);
        } finally {
            GuiFont.end();
        }
    }

    @Redirect(method = "runTick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/EntityRenderer;getMouseOver(F)V"))
    private void clickgui$getMouseOver(EntityRenderer renderer, float partialTicks) {
        Hooks.getMouseOver();
    }

    /**
     * Caps menus and screens so they cannot drive the render loop at "unlimited" speed.
     *
     * <p>Vanilla's {@code Minecraft#getLimitFramerate()} is
     * {@code theWorld == null && currentScreen != null ? 30 : gameSettings.limitFramerate}, and the
     * render loop feeds it to {@code Display.sync}. The rewritten menu is fully animated (dock
     * springs, sheet transitions, wallpaper parallax, frosted-glass capture), so the 30 fps clamp was
     * lifted - but following Max Framerate exactly means a player who picked 260 ("unlimited") gets
     * the title screen rendered at several hundred frames per second. Nothing there needs those
     * frames: they only drive the glass capture, and on a desktop GPU the card and PSU audibly whine
     * while the player is still sitting in the menu.</p>
     *
     * <p>Out-of-world frames and frames with an open screen therefore stop at {@value #MENU_FPS},
     * while a lower Max Framerate keeps its own value. In-world frames with no screen still follow
     * the player setting untouched, and a minimized window stays at {@value #HIDDEN_FPS}.</p>
     */
    @Inject(method = "getLimitFramerate", at = @At("HEAD"), cancellable = true)
    private void onyx$menuFramerate(CallbackInfoReturnable<Integer> cir) {
        Minecraft minecraft = (Minecraft) (Object) this;
        if (!Display.isVisible()) {
            cir.setReturnValue(Integer.valueOf(HIDDEN_FPS));
            return;
        }
        int limit = minecraft.gameSettings == null ? MENU_FPS : minecraft.gameSettings.limitFramerate;
        if (minecraft.theWorld == null || minecraft.currentScreen != null) {
            limit = Math.min(limit, MENU_FPS);
        }
        cir.setReturnValue(Integer.valueOf(limit));
    }

    @Inject(method = "runGameLoop", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/shader/Framebuffer;unbindFramebuffer()V"))
    private void onyx$floatingChestAboveHud(CallbackInfo ci) {
        xyz.daikirai.gui.onyx.hud.FloatingChest.drawAboveHud();
    }

    /** Flush translated protocol tasks once after the actual client tick, including menus. */
    @Inject(method = "runTick", at = @At("RETURN"), require = 1)
    private void neoraven$finishViaClientTick(CallbackInfo ci) {
        xyz.daikirai.via.modern.ViaHooks.onClientTickEnd();
        xyz.daikirai.gui.onyx.WorldTransferScreen.tick((Minecraft) (Object) this);
    }

}
