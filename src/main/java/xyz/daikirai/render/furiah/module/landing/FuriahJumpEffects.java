package xyz.daikirai.render.furiah.module.landing;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.BlockPos;
import net.minecraft.util.Vec3;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import xyz.daikirai.module.render.JumpCirclesModule;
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

public final class FuriahJumpEffects {
   private static final Logger LOG = LogManager.getLogger("NeoRaven/JumpCircles");
   private static final Minecraft MC = Minecraft.func_71410_x();
   private static final int MAX_EFFECTS = 24;
   private static final int MAX_EFFECTS_PER_PLAYER = 4;
   private final EnumMap<LandingStyle, LandingStyleBase> styles = new EnumMap<>(LandingStyle.class);
   private final EnumSet<LandingStyle> failedPasses = EnumSet.noneOf(LandingStyle.class);
   private final EffectEngine<LandingFx> engine = new EffectEngine<>("JumpCircles");
   private final FxParticles particles = new FxParticles(2048);
   private final Camera camera = new Camera();
   private final FxFrame frame = new FxFrame();
   private final FuriahRender renderer = new FuriahRender();
   private final List<LandingFx> ordered = new ArrayList<>();
   private long lastFrame;
   private int spawnIndex;

   public FuriahJumpEffects() {
      this.engine.setLimits(24, 4);
   }

   public void clear() {
      this.engine.clear();
      this.particles.clear();
      this.ordered.clear();
      this.lastFrame = 0L;
   }

   public void spawn(LandingStyle type, EntityPlayer player, Vec3 at, boolean jump, float fallHeight, JumpCirclesModule settings) {
      int id = player.func_145782_y();
      if (this.engine.hasRoom(id)
         && MC.field_71439_g != null
         && !(MC.field_71439_g.func_70092_e(at.field_72450_a, at.field_72448_b, at.field_72449_c) > 1024.0)) {
         LandingStyleBase style = this.styles.computeIfAbsent(type, LandingStyle::create);
         LandingContext land = new LandingContext();
         land.player = player;
         land.playerId = id;
         land.self = player == MC.field_71439_g;
         land.jump = jump;
         land.x = at.field_72450_a;
         land.y = at.field_72448_b;
         land.z = at.field_72449_c;
         land.fallHeight = fallHeight;
         land.fallScale = jump
            ? (player.func_70051_ag() ? 1.06F : 0.85F)
            : 0.85F + 0.75F * (float)Math.sqrt(Math.min(1.0F, Math.max(0.0F, (fallHeight - 1.25F) / 8.75F)));
         land.pose.capture(player, 1.0F);
         land.pose.x = land.x;
         land.pose.y = land.y;
         land.pose.z = land.z;
         land.yaw = land.pose.bodyYaw;
         land.blockColor = Terrain.mapColor(MC.field_71441_e, land.x, land.y, land.z, land.blockColor);
         float lifetime = (float)settings.lifetime() / 1000.0F;
         float scale = settings.radius() / 1.5F * land.fallScale;
         float opacity = settings.opacity() * Math.min(1.0F, 0.75F + 0.18F * land.fallScale);
         LandingFx effect = new LandingFx(
            style,
            land,
            Anchor.world(land.x, land.y, land.z),
            lifetime,
            lifetime / style.baseSeconds(),
            Rng.mix(++this.spawnIndex ^ (int)GameClock.nanos()),
            this.particles,
            scale,
            opacity,
            Math.max(1.0F, land.fallScale),
            false
         );
         effect.ground = Terrain.HeightField.sample(MC.field_71441_e, land.x, land.y, land.z, style.reach() * scale + 0.6, 2);
         Entity view = MC.func_175606_aa();
         effect.lod = view != null && view.func_70092_e(land.x, land.y, land.z) > 256.0;

         try (ThemeTint.Scope tint = ThemeTint.use(settings.color())) {
            this.engine.add(effect);
         }
      }
   }

   public void render(JumpCirclesModule settings, float partialTicks) {
      Entity view = MC.func_175606_aa();
      if (view != null && (!this.engine.isEmpty() || !this.particles.isEmpty())) {
         long now = GameClock.nanos();
         float dt = this.lastFrame != 0L && !MC.func_147113_T() ? Math.min(0.1F, (float)(now - this.lastFrame) / 1.0E9F) : 0.0F;
         this.lastFrame = now;
         this.renderFrame(settings, partialTicks, dt, now, false);
      } else {
         this.lastFrame = 0L;
      }
   }

   public void previewSpawn(LandingStyle type, JumpCirclesModule settings, boolean jump, float yaw) {
      LandingStyleBase style = this.styles.computeIfAbsent(type, LandingStyle::create);
      LandingContext land = new LandingContext();
      land.jump = jump;
      land.self = true;
      land.yaw = yaw;
      land.pose.mannequin(yaw, false, 0.0);
      float lifetime = (float)settings.lifetime() / 1000.0F;
      LandingFx effect = new LandingFx(
         style,
         land,
         Anchor.world(0.0, 0.0, 0.0),
         lifetime,
         lifetime / style.baseSeconds(),
         Rng.mix(++this.spawnIndex),
         this.particles,
         settings.radius() / 1.5F * (jump ? 0.85F : 1.0F),
         settings.opacity(),
         1.0F,
         true
      );
      effect.ground = Terrain.HeightField.flat(0.0);

      try (ThemeTint.Scope tint = ThemeTint.use(settings.color())) {
         this.engine.add(effect);
      }
   }

   public void renderPreview(JumpCirclesModule settings, float dt) {
      this.renderFrame(settings, 1.0F, dt, GameClock.nanos(), true);
   }

   private void renderFrame(JumpCirclesModule settings, float partialTicks, float dt, long now, boolean preview) {
      this.engine.update(dt, partialTicks, preview ? null : MC.field_71441_e);
      this.particles.update(dt);
      if (!this.engine.isEmpty() || !this.particles.isEmpty()) {
         this.renderer.draw(this.camera, settings.color(), settings.throughWalls(), () -> {
            if (preview) {
               this.renderer.fillPreview(this.frame, this.camera, dt, now);
            } else {
               this.renderer.fill(this.frame, this.camera, partialTicks, dt, now);
            }

            for (LandingFx effect : this.engine.list()) {
               effect.passFrame = this.frame;
               float light = preview ? 1.0F : this.frame.world.func_175724_o(new BlockPos(effect.x(), effect.y() + 0.5, effect.z()));
               effect.light = 0.7F + 0.3F * light;
               effect.night = 1.0F - light;
            }

            this.drawPasses();
            this.engine.render(this.frame);
            this.particles.render(this.frame.viewX, this.frame.viewY, this.frame.viewZ);
         });
      }
   }

   private void drawPasses() {
      this.ordered.addAll(this.engine.list());
      this.ordered.sort(Comparator.comparingDouble(LandingFx::passDistanceSq).reversed());

      try {
         for (FxPass pass : FxPass.values()) {
            for (LandingFx effect : pass == FxPass.TRANSLUCENT ? this.ordered : this.engine.list()) {
               if (!effect.isFinished() && (effect.passes() & pass.bit()) != 0) {
                  FuriahRender.pass(pass);

                  try {
                     effect.drawPass(pass);
                  } catch (RuntimeException | LinkageError error) {
                     if (this.failedPasses.add(effect.style.getType())) {
                        LOG.error("Furiah effect failed in " + pass + ": " + effect.style.getType(), error);
                     }

                     effect.passFailed();
                  }

                  Vfx.flush();
               }
            }
         }
      } finally {
         this.ordered.clear();
         RenderState.decal(false);
         RenderState.additive();
      }
   }
}
