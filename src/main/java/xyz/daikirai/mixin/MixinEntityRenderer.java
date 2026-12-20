package xyz.daikirai.mixin;

import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.renderer.EntityRenderer;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.entity.Entity;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.Vec3;
import net.minecraft.world.World;
import net.minecraft.world.biome.BiomeGenBase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import xyz.daikirai.gui.onyx.hud.HudViewMotion;
import xyz.daikirai.gui.onyx.render.GuiFont;
import xyz.daikirai.gui.onyx.render.GuiOpenAnimation;
import xyz.daikirai.module.render.CameraModule;
import xyz.daikirai.module.render.CameraModules;
import xyz.daikirai.module.render.FreelookModule;
import xyz.daikirai.module.render.WeatherColorModule;
import xyz.daikirai.module.render.WhiteDrizzleModule;
import xyz.daikirai.module.render.ZoomModule;
import xyz.daikirai.module.world.RainModule;
import xyz.daikirai.render.WhiteDrizzleRenderer;

@Mixin(EntityRenderer.class)
public class MixinEntityRenderer {
   @Unique
   private int raven$weatherTexture;
   @Unique
   private WhiteDrizzleRenderer raven$drizzle;

   @Redirect(method = "updateCameraAndRender", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/entity/EntityPlayerSP;setAngles(FF)V"))
   private void onyx$mouse(EntityPlayerSP player, float yaw, float pitch) {
      FreelookModule module = FreelookModule.instance;
      if (module == null || !module.isEnabled() || !module.mouse(yaw, pitch)) {
         player.func_70082_c(yaw, pitch);
      }
   }

   @Inject(method = "orientCamera", at = @At("HEAD"))
   private void onyx$prepareCamera(float partialTicks, CallbackInfo ci) {
      if (FreelookModule.instance != null && FreelookModule.instance.isEnabled()) {
         FreelookModule.instance.prepareCamera();
      }
   }

   @Redirect(method = "orientCamera", at = @At(value = "FIELD", target = "Lnet/minecraft/entity/Entity;rotationYaw:F", opcode = 180))
   private float onyx$cameraYaw(Entity entity) {
      return CameraModule.cameraAngle(entity, entity.field_70177_z, false, false);
   }

   @Redirect(method = "orientCamera", at = @At(value = "FIELD", target = "Lnet/minecraft/entity/Entity;prevRotationYaw:F", opcode = 180))
   private float onyx$previousCameraYaw(Entity entity) {
      return CameraModule.cameraAngle(entity, entity.field_70126_B, false, true);
   }

   @Redirect(method = "orientCamera", at = @At(value = "FIELD", target = "Lnet/minecraft/entity/Entity;rotationPitch:F", opcode = 180))
   private float onyx$cameraPitch(Entity entity) {
      return CameraModule.cameraAngle(entity, entity.field_70125_A, true, false);
   }

   @Redirect(method = "orientCamera", at = @At(value = "FIELD", target = "Lnet/minecraft/entity/Entity;prevRotationPitch:F", opcode = 180))
   private float onyx$previousCameraPitch(Entity entity) {
      return CameraModule.cameraAngle(entity, entity.field_70127_C, true, true);
   }

   @Inject(method = "updateCameraAndRender", at = @At("HEAD"))
   private void onyx$fontScopeBegin(float partialTicks, long nanoTime, CallbackInfo ci) {
      GuiFont.begin();
   }

   @Inject(method = "updateCameraAndRender", at = @At("RETURN"))
   private void onyx$fontScopeEnd(float partialTicks, long nanoTime, CallbackInfo ci) {
      GuiOpenAnimation.drawClosing();
      GuiFont.end();
   }

   @ModifyConstant(method = "hurtCameraEffect", constant = @Constant(floatValue = 14.0F))
   private float clickgui$hurtCam(float f) {
      return CameraModules.hurtCam();
   }

   @Inject(method = "setupCameraTransform", at = @At("HEAD"))
   private void clickgui$zoomFrame(float partialTicks, int pass, CallbackInfo ci) {
      ZoomModule.tickStatic();
   }

   @Inject(method = "setupOverlayRendering", at = @At("RETURN"))
   private void clickgui$hudViewTransform(CallbackInfo ci) {
      HudViewMotion.afterOverlaySetup();
   }

   @Inject(method = "getFOVModifier", at = @At("RETURN"), cancellable = true)
   private void clickgui$zoomFov(float partialTicks, boolean useFOVSetting, CallbackInfoReturnable<Float> cir) {
      if (useFOVSetting) {
         cir.setReturnValue(ZoomModule.applyStatic(cir.getReturnValueF()));
      }
   }

   @Redirect(
      method = "orientCamera",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/multiplayer/WorldClient;rayTraceBlocks(Lnet/minecraft/util/Vec3;Lnet/minecraft/util/Vec3;)Lnet/minecraft/util/MovingObjectPosition;"
      )
   )
   private MovingObjectPosition clickgui$clip(WorldClient world, Vec3 from, Vec3 to) {
      return CameraModules.shouldCameraClip() ? world.func_72933_a(from, to) : null;
   }

   @Inject(method = "orientCamera", at = @At("RETURN"))
   private void clickgui$cameraTrail(float partialTicks, CallbackInfo ci) {
      CameraModule.applyTrail(partialTicks);
   }

   @Redirect(
      method = "addRainParticles",
      require = 0,
      at = @At(value = "INVOKE", target = "Lnet/minecraft/world/biome/BiomeGenBase;getFloatTemperature(Lnet/minecraft/util/BlockPos;)F")
   )
   private float raven$rainSplashTemperature(BiomeGenBase biome, BlockPos pos) {
      float temperature = biome.func_180626_a(pos);
      return RainModule.isForcingRain() && temperature < 0.15F ? 0.15F : temperature;
   }

   @Redirect(
      method = "addRainParticles",
      require = 0,
      at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/WorldClient;spawnParticle(Lnet/minecraft/util/EnumParticleTypes;DDDDDD[I)V")
   )
   private void raven$rainSplash(WorldClient world, EnumParticleTypes type, double x, double y, double z, double vx, double vy, double vz, int[] args) {
      if (type == EnumParticleTypes.WATER_DROP && WhiteDrizzleModule.active()) {
         WhiteDrizzleRenderer.splash(world, x, y, z);
      } else {
         world.func_175688_a(type, x, y, z, vx, vy, vz, args);
      }
   }

   @Inject(method = "renderRainSnow", at = @At("HEAD"))
   private void raven$resetWeatherTexture(float partialTicks, CallbackInfo ci) {
      this.raven$weatherTexture = 0;
      this.raven$drizzle = WhiteDrizzleModule.begin(partialTicks);
   }

   @Redirect(
      method = "renderRainSnow",
      require = 0,
      at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/texture/TextureManager;bindTexture(Lnet/minecraft/util/ResourceLocation;)V")
   )
   private void raven$trackWeatherTexture(TextureManager manager, ResourceLocation location) {
      manager.func_110577_a(location);
      String path = location == null ? "" : location.func_110623_a();
      this.raven$weatherTexture = path.endsWith("rain.png") ? 1 : (path.endsWith("snow.png") ? 2 : 0);
      if (this.raven$drizzle != null) {
         this.raven$drizzle.startBatch();
      }
   }

   @Redirect(
      method = "renderRainSnow",
      require = 0,
      at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;getCombinedLight(Lnet/minecraft/util/BlockPos;I)I")
   )
   private int raven$rainColumn(World world, BlockPos pos, int minimum) {
      int light = world.func_175626_b(pos, minimum);
      if (this.raven$weatherTexture == 1 && this.raven$drizzle != null) {
         this.raven$drizzle.column(pos, light);
      }

      return light;
   }

   @Redirect(
      method = "renderRainSnow",
      require = 0,
      at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/WorldRenderer;pos(DDD)Lnet/minecraft/client/renderer/WorldRenderer;")
   )
   private WorldRenderer raven$rainVertex(WorldRenderer buffer, double x, double y, double z) {
      return this.raven$weatherTexture == 1 && this.raven$drizzle != null && this.raven$drizzle.hasColumn()
         ? this.raven$drizzle.vertex(buffer, y)
         : buffer.func_181662_b(x, y, z);
   }

   @Inject(method = "renderRainSnow", at = @At("RETURN"))
   private void raven$endDrizzle(float partialTicks, CallbackInfo ci) {
      if (this.raven$drizzle != null) {
         this.raven$drizzle.endBatch();
      }

      this.raven$drizzle = null;
   }

   @Redirect(
      method = "renderRainSnow",
      require = 0,
      at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/WorldRenderer;color(FFFF)Lnet/minecraft/client/renderer/WorldRenderer;")
   )
   private WorldRenderer raven$weatherColor(WorldRenderer renderer, float red, float green, float blue, float alpha) {
      int tint = WeatherColorModule.tint(this.raven$weatherTexture == 2);
      return this.raven$weatherTexture != 0 && tint != -1
         ? renderer.func_181666_a((tint >> 16 & 0xFF) / 255.0F, (tint >> 8 & 0xFF) / 255.0F, (tint & 0xFF) / 255.0F, alpha)
         : renderer.func_181666_a(red, green, blue, alpha);
   }
}
