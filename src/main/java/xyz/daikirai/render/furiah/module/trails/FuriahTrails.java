package xyz.daikirai.render.furiah.module.trails;

import java.util.EnumMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.RenderManager;
import xyz.daikirai.render.furiah.core.GameClock;
import xyz.daikirai.render.furiah.fx.pass.FxPass;
import xyz.daikirai.render.furiah.fx.trail.PathRecorder;
import xyz.daikirai.render.furiah.fx.trail.TrailAnchor;
import xyz.daikirai.render.furiah.fx.trail.TrailShape;
import xyz.daikirai.render.furiah.render.FuriahRender;
import xyz.daikirai.render.furiah.render.Textures;
import xyz.daikirai.render.furiah.render.Vfx;

public final class FuriahTrails {
   private final Minecraft mc = Minecraft.func_71410_x();
   private final EnumMap<TrailStyle, TrailStyleBase> styles = new EnumMap<>(TrailStyle.class);
   private final TrailFrame frame = new TrailFrame();
   private final TrailShape shape = new TrailShape();
   private final FuriahRender render = new FuriahRender();
   private final double[] anchorPoint = new double[3];
   private PlayerTrail player;
   private TrailStyle current;
   private double lastTime;

   public void clear() {
      this.current = null;
      this.player = null;
      this.frame.clearPieces(null);
      this.lastTime = 0.0;
   }

   public boolean piecesFull(TrailFrame frame) {
      return frame.allPieces() >= frame.pieceCapacity;
   }

   public void render(TrailStyle type, float pt, double length, double opacity, int color, boolean throughWalls, boolean visible) {
      if (this.mc.field_71439_g != null && this.mc.field_71441_e != null && this.mc.field_71439_g.func_70089_S() && !this.mc.field_71439_g.func_175149_v()) {
         double now = GameClock.seconds();
         float dt = this.lastTime != 0.0 && !this.mc.func_147113_T() ? (float)Math.min(0.1, now - this.lastTime) : 0.0F;
         this.renderFrame(type, this.mc.field_71439_g, pt, length, opacity, color, throughWalls, visible, now, dt, false);
      } else {
         this.clear();
      }
   }

   public void renderPreview(TrailStyle type, AbstractClientPlayer actor, double length, double opacity, int color, boolean throughWalls, double now, float dt) {
      this.renderFrame(type, actor, 1.0F, length, opacity, color, throughWalls, true, now, dt, true);
   }

   private void renderFrame(
      TrailStyle type,
      AbstractClientPlayer entity,
      float pt,
      double length,
      double opacity,
      int color,
      boolean throughWalls,
      boolean visible,
      double now,
      float dt,
      boolean preview
   ) {
      TrailStyleBase style = this.styles.computeIfAbsent(type, key -> key.create(this));
      if (this.current != type || this.player == null || this.player.entity != entity) {
         this.clear();
         this.current = type;
         this.player = new PlayerTrail(entity.func_145782_y(), true);
         this.player.entity = entity;
      }

      style.length.set(length);
      style.opacity.set(opacity);
      this.lastTime = now;
      this.update(entity, style, pt, now, dt, visible);
      this.frame.dt = dt;
      this.frame.now = now;
      this.frame.colorTime = now;
      this.frame.partialTicks = pt;
      this.frame.world = preview ? null : this.mc.field_71441_e;
      this.frame.preview = preview;
      style.update(this.frame);
      if (visible) {
         this.render.draw(this.frame.cam, color, throughWalls, () -> {
            RenderManager rm = this.mc.func_175598_ae();
            this.frame.viewX = rm.field_78730_l;
            this.frame.viewY = rm.field_78731_m;
            this.frame.viewZ = rm.field_78728_n;
            this.frame.eyeX = this.frame.viewX + this.frame.cam.posX;
            this.frame.eyeY = this.frame.viewY + this.frame.cam.posY;
            this.frame.eyeZ = this.frame.viewZ + this.frame.cam.posZ;
            this.frame.pixelsPerBlock = (float)((preview ? 360 : this.mc.field_71440_d) * this.frame.cam.projectionScaleY * 0.5);
            this.frame.nearInner = 0.2F;
            this.frame.nearOuter = 0.55F;
            Textures.ensureTrailsLoaded();
            Vfx.resetTextureBinding();
            if (style.passes() == 0) {
               this.draw(style, null);
               style.renderPieces(this.frame);
            } else {
               for (FxPass pass : FxPass.values()) {
                  if ((style.passes() & pass.bit()) != 0) {
                     FuriahRender.pass(pass);
                     this.draw(style, pass);
                     FuriahRender.pass(pass);
                     style.piecesState();
                     style.renderPiecesPass(this.frame, pass);
                     Vfx.flush();
                  }
               }
            }
         });
      }
   }

   private void update(AbstractClientPlayer e, TrailStyleBase style, float pt, double now, float dt, boolean visible) {
      this.player.pose.from(e, pt, false);
      this.player.skin = e.func_110306_p();
      this.player.slim = "slim".equals(e.func_175154_l());
      double dx = this.player.pose.x - this.player.lastX;
      double dy = this.player.pose.y - this.player.lastY;
      double dz = this.player.pose.z - this.player.lastZ;
      double distance = !this.player.hasLast ? 0.0 : Math.sqrt(dx * dx + dy * dy + dz * dz);
      boolean teleported = distance > 4.0;
      this.player.hasLast = true;
      this.player.lastX = this.player.pose.x;
      this.player.lastY = this.player.pose.y;
      this.player.lastZ = this.player.pose.z;
      float motion = (float)Math.sqrt(e.func_70092_e(e.field_70142_S, e.field_70137_T, e.field_70136_U)) * 20.0F;
      this.player.speed = this.player.speed + (motion - this.player.speed) * (1.0F - (float)Math.exp(-dt / 0.25F));
      this.player.moveSpeed = motion;
      this.player.state = (e.field_70122_E ? 1 : 0)
         | (e.func_70051_ag() ? 2 : 0)
         | (e.func_70093_af() ? 4 : 0)
         | (e.func_70090_H() ? 8 : 0)
         | (e.field_71075_bZ.field_75100_b ? 16 : 0)
         | (e.func_70115_ae() ? 32 : 0);
      this.player.growing = visible && !teleported && !e.func_82150_aj() && (motion >= 0.25F || distance > 0.008) && (!style.sprintOnly() || e.func_70051_ag());
      PlayerTrail.StyleState state = this.player.style(style.getType());
      if (teleported) {
         this.player.reset();
         this.frame.clearPieces(style.getType());
      } else if (this.player.growing) {
         state.maxAge = style.lengthNow(this.player.speed);
         state.alpha = 1.0F;
         state.head = Math.min(1.0F, state.head + dt / 0.15F);
      } else {
         state.head = Math.max(0.0F, state.head - dt / 0.4F);
         if (style.getType().isPath()) {
            state.alpha = Math.max(0.0F, state.alpha - dt / 0.4F);
         }
      }

      TrailAnchor anchor = style.anchor();

      for (int side = 0; side < anchor.sides(); side++) {
         anchor.place(this.player.pose, side, this.anchorPoint);
         PathRecorder path = this.player.path(anchor, side);
         if (this.player.growing) {
            path.feed(
               this.anchorPoint[0], this.anchorPoint[1], this.anchorPoint[2], now, this.player.speed, this.player.pose.bodyYaw, this.player.state, 0.1, true
            );
         } else if (path.attached()) {
            path.finish(this.anchorPoint[0], this.anchorPoint[1], this.anchorPoint[2], now, this.player.speed, this.player.pose.bodyYaw, this.player.state);
         }

         path.expire(now, style.length.getFloat() * 3.0F, 64.0, 0.0);
      }
   }

   private void draw(TrailStyleBase style, FxPass pass) {
      TrailAnchor anchor = style.anchor();
      PlayerTrail.StyleState state = this.player.style(style.getType());
      if (!(state.alpha <= 0.002F)) {
         float cap = style.maxLength == null ? 64.0F : style.maxLength.getFloat();
         float smoothing = style.smoothing == null ? 0.0F : style.smoothing.getFloat() / 100.0F;

         for (int side = 0; side < anchor.sides(); side++) {
            PathRecorder path = this.player.path(anchor, side);
            if (path.count() != 0) {
               anchor.place(this.player.pose, side, this.anchorPoint);
               boolean attached = this.player.growing && path.attached();
               if (style.getType().isPath()) {
                  this.shape
                     .build(
                        path,
                        this.anchorPoint[0],
                        this.anchorPoint[1],
                        this.anchorPoint[2],
                        attached,
                        this.player.speed,
                        this.frame.now,
                        Double.NEGATIVE_INFINITY,
                        Double.POSITIVE_INFINITY,
                        state.maxAge,
                        cap,
                        smoothing,
                        1,
                        this.frame.eyeX,
                        this.frame.eyeY,
                        this.frame.eyeZ
                     );
               } else {
                  this.shape.runs = 0;
                  this.shape.length = 0.0F;
               }

               this.player.shape = this.shape;
               this.player.path = path;
               this.player.side = side;
               this.player.headX = this.anchorPoint[0];
               this.player.headY = this.anchorPoint[1];
               this.player.headZ = this.anchorPoint[2];
               this.player.attached = attached;
               this.player.alpha = state.alpha;
               this.player.widthScale = 1.0F;
               this.player.maxAge = state.maxAge;
               this.player.style = state;
               style.piecesState();
               if (pass == null) {
                  style.render(this.player, this.frame);
               } else {
                  style.renderPass(this.player, this.frame, pass);
               }
            }
         }
      }
   }
}
