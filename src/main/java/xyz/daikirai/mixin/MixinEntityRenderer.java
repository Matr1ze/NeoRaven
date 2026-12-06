package xyz.daikirai.mixin;

import xyz.daikirai.module.render.CameraModule;
import xyz.daikirai.module.render.CameraModules;
import xyz.daikirai.module.render.FreelookModule;
import xyz.daikirai.module.render.ZoomModule;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.entity.Entity;
import xyz.daikirai.gui.onyx.render.GuiOpenAnimation;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.renderer.EntityRenderer;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EntityRenderer.class)
public class MixinEntityRenderer {
    @Redirect(method = "updateCameraAndRender", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/entity/EntityPlayerSP;setAngles(FF)V"))
    private void onyx$mouse(EntityPlayerSP player, float yaw, float pitch) {
        FreelookModule module = FreelookModule.instance;
        if (module == null || !module.isEnabled() || !module.mouse(yaw, pitch)) player.setAngles(yaw, pitch);
    }

    @Inject(method = "orientCamera", at = @At("HEAD"))
    private void onyx$prepareCamera(float partialTicks, CallbackInfo ci) {
        if (FreelookModule.instance != null && FreelookModule.instance.isEnabled())
            FreelookModule.instance.prepareCamera();
    }

    @Redirect(method = "orientCamera", at = @At(value = "FIELD", target = "Lnet/minecraft/entity/Entity;rotationYaw:F", opcode = 180))
    private float onyx$cameraYaw(Entity entity) {
        return CameraModule.cameraAngle(entity, entity.rotationYaw, false, false);
    }

    @Redirect(method = "orientCamera", at = @At(value = "FIELD", target = "Lnet/minecraft/entity/Entity;prevRotationYaw:F", opcode = 180))
    private float onyx$previousCameraYaw(Entity entity) {
        return CameraModule.cameraAngle(entity, entity.prevRotationYaw, false, true);
    }

    @Redirect(method = "orientCamera", at = @At(value = "FIELD", target = "Lnet/minecraft/entity/Entity;rotationPitch:F", opcode = 180))
    private float onyx$cameraPitch(Entity entity) {
        return CameraModule.cameraAngle(entity, entity.rotationPitch, true, false);
    }

    @Redirect(method = "orientCamera", at = @At(value = "FIELD", target = "Lnet/minecraft/entity/Entity;prevRotationPitch:F", opcode = 180))
    private float onyx$previousCameraPitch(Entity entity) {
        return CameraModule.cameraAngle(entity, entity.prevRotationPitch, true, true);
    }

    @Redirect(method = "updateCameraAndRender", at = @At(value = "INVOKE",
            target = "Lnet/minecraftforge/client/ForgeHooksClient;drawScreen(Lnet/minecraft/client/gui/GuiScreen;IIF)V", remap = false))
    private void onyx$drawScreen(GuiScreen screen, int mouseX, int mouseY, float partialTicks) {
        GuiOpenAnimation.drawScreen(screen, mouseX, mouseY, partialTicks);
    }

    /**
     * One custom-font scope per rendered frame. {@code updateCameraAndRender} contains the RenderTick
     * events (where the HUD modules draw), the world, the screen and the chat, so every vanilla
     * {@code FontRenderer} call inside it - chat lines, tab-list header/footer, F3, tooltips - gets
     * the ported font. Loading screens draw text outside this method and keep the bitmap font.
     */
    @Inject(method = "updateCameraAndRender", at = @At("HEAD"))
    private void onyx$fontScopeBegin(float partialTicks, long nanoTime, CallbackInfo ci) {
        xyz.daikirai.gui.onyx.render.GuiFont.begin();
    }

    @Inject(method = "updateCameraAndRender", at = @At("RETURN"))
    private void onyx$fontScopeEnd(float partialTicks, long nanoTime, CallbackInfo ci) {
        xyz.daikirai.gui.onyx.render.GuiFont.end();
    }

    @ModifyConstant(method = "hurtCameraEffect", constant = @Constant(floatValue = 14.0F))
    private float clickgui$hurtCam(float f) {
        return CameraModules.hurtCam();
    }

    /** Frame boundary for the smooth zoom: one camera setup per frame, and it keeps ticking after the module is released. */
    @Inject(method = "setupCameraTransform", at = @At("HEAD"))
    private void clickgui$zoomFrame(float partialTicks, int pass, CallbackInfo ci) {
        ZoomModule.tickStatic();
    }

    @Inject(method = "setupOverlayRendering", at = @At("RETURN"))
    private void clickgui$hudViewTransform(CallbackInfo ci) {
        xyz.daikirai.gui.onyx.hud.HudViewMotion.afterOverlaySetup();
    }

    @Inject(method = "getFOVModifier", at = @At("RETURN"), cancellable = true)
    private void clickgui$zoomFov(float partialTicks, boolean useFOVSetting, CallbackInfoReturnable<Float> cir) {
        // Only the world camera zooms: the hand pass asks for the FOV with useFOVSetting = false.
        if (!useFOVSetting) {
            return;
        }
        cir.setReturnValue(ZoomModule.applyStatic(cir.getReturnValueF()));
    }

    @Redirect(method = "orientCamera", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/WorldClient;rayTraceBlocks(Lnet/minecraft/util/Vec3;Lnet/minecraft/util/Vec3;)Lnet/minecraft/util/MovingObjectPosition;"))
    private MovingObjectPosition clickgui$clip(WorldClient world, Vec3 from, Vec3 to) {
        return CameraModules.shouldCameraClip() ? world.rayTraceBlocks(from, to) : null;
    }
    /**
     * Onyx Camera: the trailing third-person position. 1.8.9 keeps the third-person distance in
     * {@code thirdPersonDistance} rather than a literal, so the distance itself is written by the
     * module; what is left here is the camera-space translate that lets the lens follow behind.
     */
    @Inject(method = "orientCamera", at = @At("RETURN"))
    private void clickgui$cameraTrail(float partialTicks, CallbackInfo ci) {
        CameraModule.applyTrail(partialTicks);
    }

    /**
     * Rain splash particles (and the rain sound chance) are gated on the biome temperature being at
     * least 0.15; the Rain module forces the sky to rain, so a snowy biome must spawn rain drops too.
     * `require = 0` keeps the client usable if another transformer rewrites this method.
     */
    @Redirect(method = "addRainParticles", require = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/biome/BiomeGenBase;getFloatTemperature(Lnet/minecraft/util/BlockPos;)F"))
    private float raven$rainSplashTemperature(net.minecraft.world.biome.BiomeGenBase biome,
                                              net.minecraft.util.BlockPos pos) {
        float temperature = biome.getFloatTemperature(pos);
        return xyz.daikirai.module.world.RainModule.isForcingRain() && temperature < 0.15F ? 0.15F : temperature;
    }

    /** 0 = neither weather texture, 1 = rain.png, 2 = snow.png. */
    @Unique
    private int raven$weatherTexture;

    @Inject(method = "renderRainSnow", at = @At("HEAD"))
    private void raven$resetWeatherTexture(float partialTicks, CallbackInfo ci) {
        raven$weatherTexture = 0;
    }

    @Redirect(method = "renderRainSnow", require = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/texture/TextureManager;bindTexture(Lnet/minecraft/util/ResourceLocation;)V"))
    private void raven$trackWeatherTexture(net.minecraft.client.renderer.texture.TextureManager manager,
                                           net.minecraft.util.ResourceLocation location) {
        manager.bindTexture(location);
        String path = location == null ? "" : location.getResourcePath();
        raven$weatherTexture = path.endsWith("rain.png") ? 1 : path.endsWith("snow.png") ? 2 : 0;
    }

    /**
     * Replaces the fixed white weather vertex colour with the Weather Color module's tint. The
     * shimmer alpha passed by the renderer is kept, so the streaks fade exactly as before.
     */
    @Redirect(method = "renderRainSnow", require = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/WorldRenderer;color(FFFF)Lnet/minecraft/client/renderer/WorldRenderer;"))
    private net.minecraft.client.renderer.WorldRenderer raven$weatherColor(
            net.minecraft.client.renderer.WorldRenderer renderer, float red, float green, float blue, float alpha) {
        int tint = xyz.daikirai.module.render.WeatherColorModule.tint(raven$weatherTexture == 2);
        if (raven$weatherTexture == 0 || tint == -1) {
            return renderer.color(red, green, blue, alpha);
        }
        return renderer.color((float) (tint >> 16 & 255) / 255.0F, (float) (tint >> 8 & 255) / 255.0F,
                (float) (tint & 255) / 255.0F, alpha);
    }
}
