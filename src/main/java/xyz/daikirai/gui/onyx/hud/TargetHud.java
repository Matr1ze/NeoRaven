package xyz.daikirai.gui.onyx.hud;

import java.nio.Buffer;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import java.util.Locale;
import java.util.Random;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.Vec3;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.util.glu.GLU;
import xyz.daikirai.gui.onyx.material.Material;
import xyz.daikirai.gui.onyx.material.Scheme;
import xyz.daikirai.gui.onyx.material.Theme;
import xyz.daikirai.gui.onyx.render.Anim;
import xyz.daikirai.gui.onyx.render.Blur;
import xyz.daikirai.gui.onyx.render.Ease;
import xyz.daikirai.gui.onyx.render.HudTransition;
import xyz.daikirai.gui.onyx.render.Typeface;
import xyz.daikirai.gui.onyx.render.UI;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.combat.KillAuraModule;
import xyz.daikirai.module.render.TargetHudModule;
import xyz.daikirai.module.setting.ColorSetting;
import xyz.daikirai.util.Render3D;

public final class TargetHud {
   private static final float MARGIN = 10.0F;
   private static final float EDGE = 20.0F;
   private static final float PAD = 9.0F;
   private static final float AVATAR = 30.0F;
   private static final float AVATAR_RADIUS = 10.0F;
   private static final float AVATAR_GAP = 9.0F;
   private static final float MIN_WIDTH = 152.0F;
   private static final float MAX_WIDTH = 232.0F;
   private static final float MIN_BAR_WIDTH = 86.0F;
   private static final float HEIGHT = 48.0F;
   private static final float RADIUS = 16.0F;
   private static final float NAME_Y = 16.0F;
   private static final float CHIP_HEIGHT = 14.0F;
   private static final float BAR_Y = 24.0F;
   private static final float BAR_HEIGHT = 6.0F;
   private static final float STATS_Y = 37.0F;
   private static final float BLUR_COVERAGE = 0.62F;
   private static final float ANCHOR_GAP = 10.0F;
   private static final float OFF_SCREEN_MARGIN = 28.0F;
   private static final long SWITCH_HOLD_MS = 160L;
   private static final float AVATAR_CENTER = 24.0F;
   private static final float HIT_SHRINK = 0.16F;
   private static final int HIT_RED = -46261;
   private static final float BURST_PER_HIT = 6.9F;
   private static final FloatBuffer MODELVIEW = BufferUtils.createFloatBuffer(16);
   private static final FloatBuffer PROJECTION = BufferUtils.createFloatBuffer(16);
   private static final IntBuffer VIEWPORT = BufferUtils.createIntBuffer(16);
   private static final FloatBuffer SCREEN = BufferUtils.createFloatBuffer(3);
   private final UI ui = new UI();
   private final Anim visible = new Anim(0.0F);
   private final Anim width = new Anim(152.0F);
   private final Anim content = new Anim(1.0F);
   private final Anim healthFill = new Anim(0.0F);
   private final Anim healthLag = new Anim(0.0F);
   private final Anim lowHealth = new Anim(0.0F);
   private final TargetHudParticles particles = new TargetHudParticles();
   private final Random random = new Random();
   private float hitPulse;
   private float hitVisual;
   private int lastHurtTime;
   private EntityLivingBase entity;
   private long lostAt;
   private long switchedAt;
   private boolean placed;
   private String name = "";
   private float health;
   private float maxHealth = 20.0F;
   private float absorption;
   private int armor;
   private double distance;
   private ResourceLocation skin;
   private float x;
   private float y;
   private float w = 152.0F;
   private float h = 48.0F;
   private long lastFrame;
   private final HudTransition transition = new HudTransition();

   public void render(TargetHudModule module, boolean preview, float partialTicks) {
      if (module != null) {
         if (preview) {
            this.drawHud(module, true, partialTicks);
         } else {
            this.transition.render(module.isEnabled(), () -> this.drawHud(module, false, partialTicks));
            if (!module.isEnabled() && this.transition.reveal() <= 0.0F && this.entity != null) {
               this.reset();
            }
         }
      }
   }

   private void drawHud(TargetHudModule module, boolean preview, float partialTicks) {
      float delta = this.tick();
      Minecraft mc = Minecraft.func_71410_x();
      long now = System.currentTimeMillis();
      boolean chatOpen = mc.field_71462_r instanceof GuiChat;
      Scheme scheme = Theme.scheme();
      if (module.hitParticles()) {
         this.particles.update(delta);
      } else {
         this.particles.clear();
      }

      this.updateTarget(module, preview, scheme, now, delta, partialTicks);
      boolean active = this.entity != null;
      this.visible.to(active ? 1.0F : 0.0F, active ? 180.0F : 200.0F, active ? Ease.EMPHASIZED : Ease.EMPHASIZED_ACCELERATE);
      this.visible.update(delta);
      float fade = this.visible.value();
      if (fade <= 0.002F) {
         if (!preview) {
            this.particles.clear();
            this.clearContent();
            return;
         }

         fade = 1.0F;
      }

      ScaledResolution resolution = new ScaledResolution(mc);
      float screenW = resolution.func_78326_a();
      float screenH = resolution.func_78328_b();
      float targetWidth = this.cardWidth(module);
      this.width.to(targetWidth, 220.0F, Ease.EMPHASIZED_DECELERATE);
      this.width.update(delta);
      float layoutWidth = this.width.value();
      this.w = layoutWidth * module.scale();
      this.h = 48.0F * module.scale();
      this.updatePosition(module, mc, resolution, screenW, screenH, preview, chatOpen, now, delta, partialTicks);

      try {
         GlStateManager.func_179094_E();
         mc.field_71460_t.func_78478_c();
         if (Theme.frost() && module.frosted() && fade > 0.01F) {
            Blur.prepare();
         }

         this.ui.begin();
         this.ui.alphaPush(fade);
         this.ui.push();
         this.ui.translate(this.x + this.w / 2.0F, this.y + this.h / 2.0F);
         this.ui.scale(module.scale() * (0.96F + 0.04F * fade), 0.0F, 0.0F);
         this.ui.translate(-layoutWidth / 2.0F, -24.0F);
         this.drawCard(module, scheme, layoutWidth);
         this.ui.pop();
         this.ui.alphaPop();
      } finally {
         this.ui.end();
         GlStateManager.func_179121_F();
         restoreHudState();
      }
   }

   private void updateTarget(TargetHudModule module, boolean preview, Scheme scheme, long now, float delta, float partialTicks) {
      Minecraft mc = Minecraft.func_71410_x();
      EntityLivingBase target = (EntityLivingBase)(preview ? mc.field_71439_g : killAuraTarget());
      if (target != null) {
         if (target != this.entity) {
            boolean switching = this.entity != null;
            this.entity = target;
            this.switchedAt = now;
            this.content.set(switching ? 0.2F : 0.55F);
            this.content.to(1.0F, switching ? 180.0F : 220.0F, Ease.DECELERATE);
            this.healthFill.set(this.healthRatio(target));
            this.healthLag.set(this.healthRatio(target));
            this.resetHit();
            if (!switching) {
               this.placed = false;
            }
         }

         this.lostAt = 0L;
         this.refresh(target);
         this.trackHit(module, target, scheme, partialTicks, preview || module.isEnabled());
      } else if (this.entity != null) {
         this.hitPulse = 0.0F;
         if (this.lostAt == 0L) {
            this.lostAt = now;
         }

         if (now - this.lostAt >= (long)(module.linger() * 1000.0F)) {
            this.entity = null;
         }
      }

      float blend = 1.0F - (float)Math.exp(-delta / 38.0F);
      this.hitVisual = this.hitVisual + (this.hitPulse - this.hitVisual) * blend;
      if (this.hitVisual < 0.002F) {
         this.hitVisual = 0.0F;
      }

      this.content.update(delta);
      this.healthFill.update(delta);
      this.healthLag.update(delta);
      this.lowHealth.to(this.healthRatio() <= 0.3F ? 1.0F : 0.0F, 250.0F, Ease.DECELERATE);
      this.lowHealth.update(delta);
   }

   private void refresh(EntityLivingBase target) {
      Minecraft mc = Minecraft.func_71410_x();
      this.name = target.func_145748_c_().func_150260_c();
      this.health = target.func_110143_aJ();
      this.maxHealth = Math.max(target.func_110138_aP(), 1.0F);
      this.absorption = Math.max(target.func_110139_bj(), 0.0F);
      this.armor = target.func_70658_aO();
      this.skin = target instanceof AbstractClientPlayer ? ((AbstractClientPlayer)target).func_110306_p() : null;
      if (mc.field_71439_g != null && target != mc.field_71439_g) {
         this.distance = target.func_70032_d(mc.field_71439_g);
      } else {
         this.distance = 0.0;
      }

      this.healthFill.to(this.healthRatio(), 250.0F, Ease.DECELERATE);
      this.healthLag.to(this.healthRatio(), 650.0F, Ease.DECELERATE);
   }

   private void trackHit(TargetHudModule module, EntityLivingBase target, Scheme scheme, float partialTicks, boolean active) {
      int hurtTime = target.field_70737_aN;
      float hurt = Material.clamp((hurtTime - partialTicks) / 10.0F, 0.0F, 1.0F);
      this.hitPulse = active && module.hitAnimation() ? hurt : 0.0F;
      boolean freshHit = hurtTime > this.lastHurtTime;
      this.lastHurtTime = hurtTime;
      if (active && module.hitParticles() && freshHit) {
         int accent = scheme.primary;
         int accentAlt = scheme.tertiary;
         ColorSetting tint = TargetHudModule.particleTint;
         if (tint != null && !tint.followsTheme()) {
            accent = tint.color();
            accentAlt = mixSrgb(accent, -1, 0.45F);
         }

         float wanted = 6.9F * module.particleAmount();
         int count = (int)wanted;
         if (this.random.nextFloat() < wanted - count) {
            count++;
         }

         this.particles.burst(24.0F, 24.0F, count, module.burstForce(), accent, accentAlt);
      }
   }

   private void resetHit() {
      this.hitPulse = 0.0F;
      this.hitVisual = 0.0F;
      this.lastHurtTime = 0;
      this.particles.clear();
   }

   private static EntityLivingBase killAuraTarget() {
      EntityLivingBase living = living(ModuleManager.get("KillAura2"));
      if (living == null) {
         living = living(ModuleManager.get("KillAura"));
      }

      if (living != null) {
         return living;
      } else {
         KillAuraModule.Target legacy = KillAuraModule.target;
         if (legacy != null && legacy.entity instanceof EntityLivingBase) {
            EntityLivingBase entity = (EntityLivingBase)legacy.entity;
            return !entity.field_70128_L && entity.field_70170_p == Minecraft.func_71410_x().field_71441_e ? entity : null;
         } else {
            return null;
         }
      }
   }

   private static EntityLivingBase living(Module module) {
      if (module != null && module.isEnabled() && module.getTarget() instanceof EntityLivingBase) {
         EntityLivingBase entity = (EntityLivingBase)module.getTarget();
         return !entity.field_70128_L && entity.field_70170_p == Minecraft.func_71410_x().field_71441_e ? entity : null;
      } else {
         return null;
      }
   }

   private float healthRatio(EntityLivingBase target) {
      return Material.clamp(target.func_110143_aJ() / Math.max(target.func_110138_aP(), 1.0F), 0.0F, 1.0F);
   }

   private float healthRatio() {
      return Material.clamp(this.health / this.maxHealth, 0.0F, 1.0F);
   }

   private float cardWidth(TargetHudModule module) {
      float chipWidth = module.showDistance() ? this.distanceChipWidth() + 8.0F : 0.0F;
      float nameWidth = Math.min(Typeface.HEADLINE.width(this.name), 100.0F);
      float contentWidth = CONTENT_X() + Math.max(nameWidth + chipWidth, 86.0F) + 9.0F;
      return Material.clamp(contentWidth, 152.0F, 232.0F);
   }

   private static float CONTENT_X() {
      return 48.0F;
   }

   private float distanceChipWidth() {
      return Typeface.MICRO.width(this.distanceText()) + 10.0F;
   }

   private String distanceText() {
      return String.format(Locale.ROOT, "%.1fm", this.distance);
   }

   private void updatePosition(
      TargetHudModule module,
      Minecraft mc,
      ScaledResolution resolution,
      float screenW,
      float screenH,
      boolean preview,
      boolean chatOpen,
      long now,
      float delta,
      float partialTicks
   ) {
      float maxX = Math.max(0.0F, screenW - this.w - 20.0F);
      float maxY = Math.max(0.0F, screenH - this.h - 20.0F);
      float homeX = 10.0F + maxX * (Material.clamp(module.positionX(), 0.0F, 100.0F) / 100.0F);
      float homeY = 10.0F + maxY * (Material.clamp(module.positionY(), 0.0F, 100.0F) / 100.0F);
      float desiredX = homeX;
      float desiredY = homeY;
      boolean follow = false;
      if (!preview && !chatOpen && this.entity != null && this.lostAt == 0L) {
         float[] projected = project(this.entity, partialTicks, screenW, screenH);
         if (projected != null) {
            desiredX = Material.clamp(projected[0] - this.w / 2.0F, 10.0F, Math.max(10.0F, screenW - this.w - 10.0F));
            desiredY = Material.clamp(projected[1] - this.h / 2.0F, 10.0F, Math.max(10.0F, screenH - this.h - 10.0F));
            follow = true;
         }
      }

      boolean lingering = this.lostAt != 0L;
      boolean switching = now - this.switchedAt < 160L;
      boolean hidden = this.entity == null;
      if (!this.placed) {
         this.x = !preview && !chatOpen && follow ? desiredX : homeX;
         this.y = !preview && !chatOpen && follow ? desiredY : homeY;
         this.placed = true;
      } else if (!hidden && !lingering && !switching) {
         float blend = 1.0F - (float)Math.exp(-delta / 70.0F);
         this.x = this.x + (desiredX - this.x) * blend;
         this.y = this.y + (desiredY - this.y) * blend;
      }

      if (!preview) {
         ChatHudDrag.update(this, screenW, screenH, this.x, this.y, this.w, this.h, (left, top) -> this.dragTo(module, left, top));
      }
   }

   private static float[] project(EntityLivingBase target, float partialTicks, float screenW, float screenH) {
      Minecraft mc = Minecraft.func_71410_x();
      RenderManager manager = mc.func_175598_ae();
      double px = target.field_70142_S + (target.field_70165_t - target.field_70142_S) * partialTicks;
      double py = target.field_70137_T + (target.field_70163_u - target.field_70137_T) * partialTicks + target.field_70131_O * 0.5;
      double pz = target.field_70136_U + (target.field_70161_v - target.field_70136_U) * partialTicks;
      Entity view = mc.func_175606_aa();
      if (view != null
         && view.func_70676_i(partialTicks).func_72430_b(new Vec3(px - manager.field_78730_l, py - manager.field_78731_m, pz - manager.field_78728_n)) <= 0.1) {
         return null;
      } else {
         Render3D.setupCamera(partialTicks);
         ((Buffer)MODELVIEW).clear();
         ((Buffer)PROJECTION).clear();
         ((Buffer)VIEWPORT).clear();
         ((Buffer)SCREEN).clear();
         GL11.glGetFloat(2982, MODELVIEW);
         GL11.glGetFloat(2983, PROJECTION);
         GL11.glGetInteger(2978, VIEWPORT);
         ((Buffer)MODELVIEW).rewind();
         ((Buffer)PROJECTION).rewind();
         ((Buffer)VIEWPORT).rewind();
         boolean ok = GLU.gluProject(
            (float)(px - manager.field_78730_l),
            (float)(py - manager.field_78731_m),
            (float)(pz - manager.field_78728_n),
            MODELVIEW,
            PROJECTION,
            VIEWPORT,
            SCREEN
         );
         Render3D.setupOverlay();
         if (!ok) {
            return null;
         } else {
            float depth = SCREEN.get(2);
            if (!(depth < 0.0F) && !(depth > 1.0F)) {
               ScaledResolution resolution = new ScaledResolution(mc);
               float scale = resolution.func_78325_e();
               float sx = SCREEN.get(0) / scale;
               float sy = (mc.field_71440_d - SCREEN.get(1)) / scale;
               return !(sx < -28.0F) && !(sx > screenW + 28.0F) && !(sy < -28.0F) && !(sy > screenH + 28.0F) ? new float[]{sx, sy} : null;
            } else {
               return null;
            }
         }
      }
   }

   public void dragTo(TargetHudModule module, float desiredX, float desiredY) {
      Minecraft mc = Minecraft.func_71410_x();
      ScaledResolution resolution = new ScaledResolution(mc);
      float maxX = Math.max(1.0F, resolution.func_78326_a() - this.w - 20.0F);
      float maxY = Math.max(1.0F, resolution.func_78328_b() - this.h - 20.0F);
      float percentX = Material.clamp((desiredX - 10.0F) / maxX * 100.0F, 0.0F, 100.0F);
      float percentY = Material.clamp((desiredY - 10.0F) / maxY * 100.0F, 0.0F, 100.0F);
      module.setPosition(percentX, percentY);
      this.x = desiredX;
      this.y = desiredY;
   }

   private void drawCard(TargetHudModule module, Scheme scheme, float width) {
      int surface = Material.withAlpha(scheme.surfaceContainerHigh, 1.0F);
      this.ui.shadow(0.0F, 0.0F, width, 48.0F, 16.0F, 3);
      this.ui.hudBackground(0.0F, 0.0F, width, 48.0F, 16.0F, surface, module.frosted(), 0.62F);
      this.ui.alphaPush(this.content.value());
      this.drawAvatar(scheme);
      float contentX = CONTENT_X();
      float right = width - 9.0F;
      float chipWidth = module.showDistance() ? this.distanceChipWidth() : 0.0F;
      float nameWidth = right - contentX - (chipWidth > 0.0F ? chipWidth + 8.0F : 0.0F);
      String label = this.ui.truncate(Typeface.HEADLINE, this.name, Math.max(20.0F, nameWidth));
      this.ui.text(Typeface.HEADLINE, label, contentX, 16.0F, Theme.hudText(scheme.primary, scheme.onSurface), 0);
      if (chipWidth > 0.0F) {
         float chipX = right - chipWidth;
         this.ui.rounded(chipX, 9.0F, chipWidth, 14.0F, 7.0F, scheme.secondaryContainer);
         this.ui.text(Typeface.MICRO, this.distanceText(), chipX + chipWidth / 2.0F, 16.0F, scheme.onSecondaryContainer, 1);
      }

      this.drawHealthBar(scheme, contentX, right - contentX);
      this.drawStats(module, scheme, contentX, right);
      this.particles.render(this.ui);
      this.ui.alphaPop();
   }

   private void drawAvatar(Scheme scheme) {
      float hit = Material.clamp(this.hitVisual, 0.0F, 1.0F);
      float squash = 1.0F - 0.16F * hit;
      this.ui.push();
      if (squash < 0.999F) {
         this.ui.scale(squash, 24.0F, 24.0F);
      }

      this.ui.rounded(9.0F, 9.0F, 30.0F, 30.0F, 10.0F, scheme.secondaryContainer);
      if (this.skin != null) {
         this.ui.imageNearest(this.skin, 11.0F, 11.0F, 26.0F, 26.0F, 0.125F, 0.125F, 0.25F, 0.25F, hit > 0.01F ? mixSrgb(-1, -46261, hit * 0.85F) : -1);
      } else {
         String letter = this.name.isEmpty() ? "?" : this.name.substring(0, 1).toUpperCase(Locale.ROOT);
         this.ui
            .text(
               Typeface.HEADLINE,
               letter,
               24.0F,
               24.0F,
               hit > 0.01F ? mixSrgb(scheme.onSecondaryContainer, -46261, hit * 0.85F) : scheme.onSecondaryContainer,
               1
            );
      }

      if (hit > 0.01F) {
         TargetHudParticles.halo(24.0F, 24.0F, 15.0F, scheme.error, 0.2F * hit * this.ui.alpha());
      }

      this.ui.pop();
   }

   private void drawHealthBar(Scheme scheme, float barX, float barWidth) {
      float fill = Material.clamp(this.healthFill.value(), 0.0F, 1.0F);
      float lag = Material.clamp(this.healthLag.value(), 0.0F, 1.0F);
      float low = Material.clamp(this.lowHealth.value(), 0.0F, 1.0F);
      int fillColor = mixSrgb(scheme.primary, scheme.error, low);
      int track = Material.mix(scheme.surfaceContainerHigh, scheme.surfaceContainerHighest, 0.9F);
      this.ui.rounded(barX, 24.0F, barWidth, 6.0F, 3.0F, track);
      if (lag > fill + 0.002F) {
         this.ui.rounded(barX, 24.0F, barWidth * lag, 6.0F, 3.0F, Material.withAlpha(scheme.error, 0.55F));
      }

      if (fill > 0.002F) {
         this.ui.rounded(barX, 24.0F, barWidth * fill, 6.0F, 3.0F, fillColor);
      }

      float absorb = Material.clamp(this.absorption / this.maxHealth, 0.0F, 1.0F - fill);
      if (absorb > 0.002F) {
         this.ui.rounded(barX + barWidth * fill, 24.0F, barWidth * absorb, 6.0F, 3.0F, scheme.tertiary);
      }
   }

   static int mixSrgb(int from, int to, float t) {
      t = Material.clamp(t, 0.0F, 1.0F);
      return Material.argb(
         255,
         Math.round(Material.red(from) + (Material.red(to) - Material.red(from)) * t),
         Math.round(Material.green(from) + (Material.green(to) - Material.green(from)) * t),
         Math.round(Material.blue(from) + (Material.blue(to) - Material.blue(from)) * t)
      );
   }

   private void drawStats(TargetHudModule module, Scheme scheme, float contentX, float right) {
      if (module.showHealth()) {
         String text = String.format(Locale.ROOT, "%.1f / %d", this.health, Math.round(this.maxHealth));
         this.ui.text(Typeface.CAPTION, text, contentX, 37.0F, Material.withAlpha(Theme.hudText(scheme.primary, scheme.onSurfaceVariant), 0.82F), 0);
      }

      if (module.showArmor() && this.armor > 0) {
         String text = String.valueOf(this.armor);
         float textWidth = Typeface.CAPTION.width(text);
         this.ui.text(Typeface.CAPTION, text, right, 37.0F, Material.withAlpha(Theme.hudText(scheme.primary, scheme.onSurfaceVariant), 0.82F), 2);
         this.ui.icon("\ue9e0", right - textWidth - 8.0F, 37.0F, 10.0F, Material.withAlpha(Theme.hudText(scheme.primary, scheme.onSurfaceVariant), 0.82F));
      }
   }

   public boolean inside(float mouseX, float mouseY) {
      return mouseX >= this.x && mouseX < this.x + this.w && mouseY >= this.y && mouseY < this.y + this.h;
   }

   public float left() {
      return this.x;
   }

   public float top() {
      return this.y;
   }

   public float width() {
      return this.w;
   }

   public float height() {
      return this.h;
   }

   public void reset() {
      this.entity = null;
      this.lostAt = 0L;
      this.switchedAt = 0L;
      this.placed = false;
      ChatHudDrag.release(this);
      this.visible.set(0.0F);
      this.content.set(1.0F);
      this.healthFill.set(0.0F);
      this.healthLag.set(0.0F);
      this.lowHealth.set(0.0F);
      this.width.set(152.0F);
      this.lastFrame = 0L;
      this.resetHit();
   }

   private void clearContent() {
      if (this.entity == null && this.visible.isDone() && this.visible.value() <= 0.002F) {
         this.name = "";
         this.health = 0.0F;
         this.absorption = 0.0F;
         this.armor = 0;
         this.skin = null;
         this.placed = false;
      }
   }

   private float tick() {
      long now = System.nanoTime();
      float delta = this.lastFrame == 0L ? 16.0F : Math.min((float)(now - this.lastFrame) / 1000000.0F, 100.0F);
      this.lastFrame = now;
      return delta;
   }

   private static void restoreHudState() {
      GlStateManager.func_179098_w();
      GlStateManager.func_179147_l();
      GlStateManager.func_179120_a(770, 771, 1, 0);
      GlStateManager.func_179097_i();
      GlStateManager.func_179131_c(1.0F, 1.0F, 1.0F, 1.0F);
   }
}
