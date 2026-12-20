package xyz.daikirai.render.furiah.module.hit;

import java.util.EnumMap;
import java.util.EnumSet;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.potion.Potion;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.BlockPos;
import net.minecraft.util.MathHelper;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import xyz.daikirai.render.furiah.core.GameClock;
import xyz.daikirai.render.furiah.fx.Anchor;
import xyz.daikirai.render.furiah.fx.EffectEngine;
import xyz.daikirai.render.furiah.fx.FxFrame;
import xyz.daikirai.render.furiah.fx.FxParticles;
import xyz.daikirai.render.furiah.fx.Rng;
import xyz.daikirai.render.furiah.fx.Terrain;
import xyz.daikirai.render.furiah.fx.pass.FxPass;
import xyz.daikirai.render.furiah.render.Camera;
import xyz.daikirai.render.furiah.render.FuriahRender;
import xyz.daikirai.render.furiah.render.RenderState;
import xyz.daikirai.render.furiah.render.Vfx;
import xyz.daikirai.render.furiah.setting.ThemeTint;

public final class FuriahHitEffects {
   private static final Logger LOG = LogManager.getLogger("NeoRaven/Hit Effect");
   private final EnumMap<HitStyle, HitStyleBase> styles = new EnumMap<>(HitStyle.class);
   private final EnumSet<HitStyle> reported = EnumSet.noneOf(HitStyle.class);
   private final EffectEngine<HitFx> engine = new EffectEngine<>("Hit Effect");
   private final FxParticles particles = new FxParticles(2048);
   private final Camera camera = new Camera();
   private final FxFrame frame = new FxFrame();
   private final FuriahRender renderer = new FuriahRender();
   private final Minecraft mc = Minecraft.func_71410_x();
   private long lastFrame;
   private int seed;

   public FuriahHitEffects() {
      this.engine.setLimits(24, 4);
   }

   public void clear() {
      this.engine.clear();
      this.particles.clear();
      this.lastFrame = 0L;
   }

   public HitContext measure(EntityLivingBase target) {
      EntityPlayerSP me = this.mc.field_71439_g;
      HitContext hit = new HitContext();
      hit.target = target;
      hit.targetId = target.func_145782_y();
      hit.feetX = target.field_70165_t;
      hit.feetY = target.field_70163_u;
      hit.feetZ = target.field_70161_v;
      hit.width = target.field_70130_N;
      hit.height = target.field_70131_O;
      hit.time = GameClock.nanos();
      Vec3 eye = me.func_174824_e(1.0F);
      Vec3 look = me.func_70676_i(1.0F);
      AxisAlignedBB box = target.func_174813_aQ();
      MovingObjectPosition over = this.mc.field_71476_x;
      MovingObjectPosition intersection = box.func_72327_a(eye, eye.func_72441_c(look.field_72450_a * 8.0, look.field_72448_b * 8.0, look.field_72449_c * 8.0));
      Vec3 impact = over != null && over.field_72308_g == target && over.field_72307_f != null
         ? over.field_72307_f
         : (
            intersection != null
               ? intersection.field_72307_f
               : new Vec3(target.field_70165_t, target.field_70163_u + target.field_70131_O * 0.55, target.field_70161_v)
         );
      hit.offX = impact.field_72450_a - hit.feetX;
      hit.offY = impact.field_72448_b - hit.feetY;
      hit.offZ = impact.field_72449_c - hit.feetZ;
      Vec3 direction = impact.func_178788_d(eye).func_72432_b();
      hit.dirX = direction.field_72450_a;
      hit.dirY = direction.field_72448_b;
      hit.dirZ = direction.field_72449_c;
      hit.swipeX = look.field_72449_c;
      hit.swipeZ = -look.field_72450_a;
      float yawDelta = MathHelper.func_76142_g(me.field_70177_z - me.field_70126_B);
      hit.side = yawDelta < 0.0F ? -1 : 1;
      hit.swipeX = hit.swipeX * hit.side;
      hit.swipeZ = hit.swipeZ * hit.side;
      hit.screenSwipeX = hit.side;
      hit.crit = me.field_70143_R > 0.0F
         && !me.field_70122_E
         && !me.func_70617_f_()
         && !me.func_70090_H()
         && !me.func_70644_a(Potion.field_76440_q)
         && !me.func_70115_ae();
      double ground = Terrain.surfaceAt(this.mc.field_71441_e, target.field_70165_t, target.field_70161_v, target.field_70163_u, 0.3, 6.0);
      hit.groundY = Double.isNaN(ground) ? hit.feetY - 6.0 : ground;
      hit.pose.capture(target, 1.0F);
      return hit;
   }

   public void spawn(HitStyle type, HitContext hit, int color, float size, float speed, float opacity, boolean follow) {
      this.spawn(type, hit, color, size, speed, opacity, follow, false);
   }

   private void spawn(HitStyle type, HitContext hit, int color, float size, float speed, float opacity, boolean follow, boolean preview) {
      if (this.engine.hasRoom(hit.targetId)) {
         HitStyleBase style = this.styles.computeIfAbsent(type, HitStyle::create);
         Anchor anchor = follow
            ? Anchor.entity(hit.target, hit.offX, hit.offY, hit.offZ, true, 1.0F)
            : Anchor.fixed(hit.feetX, hit.feetY, hit.feetZ, hit.offX, hit.offY, hit.offZ);
         float scale = 1.0F / speed;
         HitFx effect = new HitFx(
            style, hit, anchor, style.baseSeconds() * scale, scale, Rng.mix(++this.seed), this.particles, size, opacity, 1.0F, hit.crit, preview
         );

         try (ThemeTint.Scope tint = ThemeTint.use(color)) {
            this.engine.add(effect);
         }
      }
   }

   public void render(float pt, int color, boolean throughWalls) {
      if (this.engine.isEmpty() && this.particles.isEmpty()) {
         this.lastFrame = 0L;
      } else {
         long now = GameClock.nanos();
         float dt = this.lastFrame != 0L && !this.mc.func_147113_T() ? Math.min(0.1F, (float)(now - this.lastFrame) / 1.0E9F) : 0.0F;
         this.lastFrame = now;
         this.renderFrame(pt, color, throughWalls, dt, now, false);
      }
   }

   public void previewSpawn(HitStyle type, int color, float size, float speed, float opacity, float yaw) {
      HitContext hit = new HitContext();
      hit.targetId = -2;
      hit.offY = 1.18;
      hit.offZ = 0.28;
      hit.dirX = -0.35;
      hit.dirY = -0.12;
      hit.dirZ = -0.92;
      hit.swipeX = 0.85;
      hit.swipeY = 0.3;
      hit.swipeZ = -0.35;
      hit.screenSwipeY = 0.3F;
      hit.pose.mannequin(yaw, false, 0.0);
      hit.crit = true;
      this.spawn(type, hit, color, size, speed, opacity, false, true);
   }

   public void renderPreview(int color, boolean throughWalls, float dt) {
      this.renderFrame(1.0F, color, throughWalls, dt, GameClock.nanos(), true);
   }

   private void renderFrame(float pt, int color, boolean throughWalls, float dt, long now, boolean preview) {
      if (!this.engine.isEmpty() || !this.particles.isEmpty()) {
         this.engine.update(dt, pt, preview ? null : this.mc.field_71441_e);
         this.particles.update(dt);
         this.renderer
            .draw(
               this.camera,
               color,
               throughWalls,
               () -> {
                  if (preview) {
                     this.renderer.fillPreview(this.frame, this.camera, dt, now);
                  } else {
                     this.renderer.fill(this.frame, this.camera, pt, dt, now);
                  }

                  for (HitFx effect : this.engine.list()) {
                     effect.passFrame = this.frame;
                     float light = preview ? 1.0F : this.frame.world.func_175724_o(new BlockPos(effect.cx(), effect.cy(), effect.cz()));
                     effect.light = 0.7F + 0.3F * light;
                     effect.night = 1.0F - light;
                     effect.keep
                        .set(
                           this.camera,
                           this.frame.rx(effect.cx()),
                           this.frame.ry(effect.cy() - effect.hit.height * 0.5),
                           this.frame.rz(effect.cz()),
                           effect.hit.width,
                           effect.hit.height,
                           true,
                           0.35F,
                           0.35F
                        );
                  }

                  for (FxPass pass : FxPass.values()) {
                     for (HitFx effect : this.engine.list()) {
                        if (!effect.isFinished() && (effect.passes() & pass.bit()) != 0) {
                           FuriahRender.pass(pass);

                           try {
                              effect.drawPass(pass);
                           } catch (RuntimeException | LinkageError error) {
                              if (this.reported.add(effect.style.getType())) {
                                 LOG.error("Hit effect failed: " + effect.style.getType(), error);
                              }

                              effect.passFailed();
                           }

                           Vfx.flush();
                        }
                     }
                  }

                  RenderState.decal(false);
                  RenderState.additive();
                  this.engine.render(this.frame);
                  this.particles.render(this.frame.viewX, this.frame.viewY, this.frame.viewZ);
               }
            );
      }
   }
}
