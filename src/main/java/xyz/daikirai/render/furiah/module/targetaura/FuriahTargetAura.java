package xyz.daikirai.render.furiah.module.targetaura;

import java.util.EnumMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.BlockPos;
import net.minecraft.util.MathHelper;
import xyz.daikirai.render.furiah.core.GameClock;
import xyz.daikirai.render.furiah.fx.pass.FxPass;
import xyz.daikirai.render.furiah.render.Camera;
import xyz.daikirai.render.furiah.render.Easing;
import xyz.daikirai.render.furiah.render.FuriahRender;
import xyz.daikirai.render.furiah.render.ParticleSystem;
import xyz.daikirai.render.furiah.render.RenderState;
import xyz.daikirai.render.furiah.render.Vfx;

public final class FuriahTargetAura {
   private final Minecraft mc = Minecraft.func_71410_x();
   private final EnumMap<EffectType, AuraEffect> styles = new EnumMap<>(EffectType.class);
   private final ParticleSystem particles = new ParticleSystem(768);
   private final EffectContext context = new EffectContext();
   private final Camera camera = new Camera();
   private final FuriahRender renderer = new FuriahRender();
   private AuraState state;
   private EffectType current;
   private double elapsed;

   public void clear() {
      this.state = null;
      this.current = null;
      this.elapsed = 0.0;
      this.particles.clear();
   }

   public void render(EffectType type, EntityLivingBase target, float pt, float dt, float fade, boolean fading, float scale, float speed, float glow, int color) {
      this.render(type, target, pt, dt, fade, fading, scale, speed, glow, color, false);
   }

   public void renderPreview(EffectType type, EntityLivingBase target, float dt, float scale, float speed, float glow, int color) {
      this.render(type, target, 1.0F, dt, 1.0F, false, scale, speed, glow, color, true);
   }

   private void render(
      EffectType type,
      EntityLivingBase target,
      float pt,
      float dt,
      float fade,
      boolean fading,
      float scale,
      float speed,
      float glow,
      int color,
      boolean preview
   ) {
      long now = GameClock.nanos();
      if (this.state == null || this.state.entity != target || this.current != type) {
         this.clear();
         this.current = type;
         this.state = new AuraState(target, now);
      }

      AuraEffect style = this.styles.computeIfAbsent(type, EffectType::create);
      this.elapsed += dt * speed;
      this.particles.update(dt);
      if (preview) {
         this.state.groundTarget = 0.0;
      } else {
         this.state.updateGround(this.mc.field_71441_e);
      }

      this.renderer.draw(this.camera, color, false, () -> {
         this.fillContext(target, pt, dt, fade, fading, scale, glow, now, preview);

         for (FxPass pass : FxPass.values()) {
            FuriahRender.pass(pass);
            style.render(this.context, pass);
            Vfx.flush();
         }

         RenderState.decal(false);
         RenderState.additive();
         RenderManager rm = this.mc.func_175598_ae();
         this.particles.render(rm.field_78730_l, rm.field_78731_m, rm.field_78728_n);
      });
   }

   private void fillContext(EntityLivingBase target, float pt, float dt, float fade, boolean fading, float scale, float glow, long now, boolean preview) {
      EffectContext c = this.context;
      RenderManager rm = this.mc.func_175598_ae();
      c.worldX = target.field_70142_S + (target.field_70165_t - target.field_70142_S) * pt;
      c.worldY = target.field_70137_T + (target.field_70163_u - target.field_70137_T) * pt;
      c.worldZ = target.field_70136_U + (target.field_70161_v - target.field_70136_U) * pt;
      if (Double.isNaN(this.state.groundSmooth)) {
         this.state.groundSmooth = this.state.groundTarget;
      } else {
         this.state.groundSmooth = this.state.groundSmooth + (this.state.groundTarget - this.state.groundSmooth) * (1.0 - Math.exp(-14.0F * dt));
      }

      c.worldGroundY = Math.min(c.worldY, this.state.groundSmooth);
      c.x = c.worldX - rm.field_78730_l;
      c.y = c.worldY - rm.field_78731_m;
      c.z = c.worldZ - rm.field_78728_n;
      c.groundY = c.worldGroundY - rm.field_78731_m;
      c.groundAlpha = 1.0F - Easing.smoothstep(0.6F, 3.0F, (float)(c.worldY - c.worldGroundY));
      c.width = target.field_70130_N;
      c.height = target.field_70131_O;
      c.headTop = target.field_70131_O + 0.075F;
      c.nameBottom = c.headTop + 0.25F;
      c.nameTop = c.nameBottom + 0.2F;
      c.bodyYaw = target.field_70760_ar + MathHelper.func_76142_g(target.field_70761_aq - target.field_70760_ar) * pt;
      c.lightLevel = preview ? 1.0F : this.mc.field_71441_e.func_175724_o(new BlockPos(c.worldX, c.worldY + c.height * 0.5, c.worldZ));
      c.light = 0.7F + 0.3F * c.lightLevel;
      c.night = 1.0F - c.lightLevel;
      c.alpha = fade * (0.45F + 0.55F * glow);
      c.scale = scale;
      c.intro = fade;
      c.time = this.elapsed;
      c.globalTime = now / 1.0E9;
      c.dt = dt;
      c.seed = this.state.seed;
      c.state = this.state;
      c.cam = this.camera;
      c.particles = this.particles;
      c.fadingOut = fading;
      c.outro = fading ? 1.0F - fade : 0.0F;
      c.spawnParticles = !fading;
      c.preview = preview;
      c.distanceSq = this.camera.distanceSq(c.x, c.y + c.height * 0.5, c.z);
      c.keep.set(this.camera, c.x, c.y, c.z, c.width, c.height, true, 0.35F, 0.35F);
   }
}
