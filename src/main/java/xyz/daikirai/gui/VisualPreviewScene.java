package xyz.daikirai.gui;

import com.mojang.authlib.GameProfile;
import java.nio.ByteBuffer;
import java.util.Collections;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityOtherPlayerMP;
import net.minecraft.client.model.ModelPlayer;
import net.minecraft.client.multiplayer.ChunkProviderClient;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.RenderGlobal;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms.TransformType;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.BlockPos;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.Vec3;
import net.minecraft.world.World;
import net.minecraft.world.WorldProviderSurface;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import net.minecraft.world.WorldSettings.GameType;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraft.world.storage.WorldInfo;
import org.apache.logging.log4j.LogManager;
import org.lwjgl.opengl.GL11;
import org.lwjgl.util.glu.GLU;
import xyz.daikirai.gui.onyx.material.Material;
import xyz.daikirai.gui.onyx.material.Scheme;
import xyz.daikirai.gui.onyx.render.MoonGlow;
import xyz.daikirai.gui.onyx.render.Shader;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.render.BedESPModule;
import xyz.daikirai.module.render.EspModule;
import xyz.daikirai.module.render.GlowEspModule;
import xyz.daikirai.module.render.JumpCirclesModule;
import xyz.daikirai.module.render.MobESPModule;
import xyz.daikirai.module.render.PlayerESPModule;
import xyz.daikirai.module.render.TrailsModule;
import xyz.daikirai.module.render.WingsModule;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.ColorSetting;
import xyz.daikirai.module.setting.Setting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.render.HitAfterimageRenderer;
import xyz.daikirai.render.HitAfterimageSnapshot;
import xyz.daikirai.render.JumpCircleRenderer;
import xyz.daikirai.render.TargetEspRenderer;
import xyz.daikirai.render.WorldRenderState;
import xyz.daikirai.render.furiah.module.hit.FuriahHitEffects;
import xyz.daikirai.render.furiah.module.hit.HitStyle;
import xyz.daikirai.render.furiah.module.landing.FuriahJumpEffects;
import xyz.daikirai.render.furiah.module.landing.LandingStyle;
import xyz.daikirai.render.furiah.module.targetaura.EffectType;
import xyz.daikirai.render.furiah.module.targetaura.FuriahTargetAura;
import xyz.daikirai.render.furiah.module.trails.FuriahTrails;
import xyz.daikirai.render.furiah.module.trails.TrailStyle;
import xyz.daikirai.render.furiah.render.GlSave;
import xyz.daikirai.util.EspShaders;
import xyz.daikirai.util.Render3D;
import xyz.daikirai.util.RenderUtils;

final class VisualPreviewScene {
   private static final int WIDTH = 256;
   private static final int HEIGHT = 320;
   static final float ASPECT = 0.8F;
   private static final Vec3 ORIGIN = new Vec3(0.0, 0.0, 0.0);
   private static final HitStyle[] HIT = HitStyle.values();
   private static final LandingStyle[] LAND = LandingStyle.values();
   private static final EffectType[] AURA = EffectType.values();
   private static final TrailStyle[] TRAIL = TrailStyle.values();
   private static final GameProfile DEFAULT_PROFILE = new GameProfile(new UUID(0L, 0L), "Steve");
   private final Minecraft mc = Minecraft.func_71410_x();
   private final GlSave gl = new GlSave();
   private final ModelPlayer wide = new ModelPlayer(0.0F, false);
   private final ModelPlayer slim = new ModelPlayer(0.0F, true);
   private final JumpCircleRenderer rings = new JumpCircleRenderer();
   private final TargetEspRenderer mark = new TargetEspRenderer();
   private final HitAfterimageRenderer ghosts = new HitAfterimageRenderer();
   private FuriahJumpEffects landing;
   private FuriahHitEffects hit;
   private FuriahTargetAura aura;
   private FuriahTrails trails;
   private VisualPreviewScene.Target target;
   private VisualPreviewScene.Target mask;
   private Shader halo;
   private final MoonGlow moonGlow = new MoonGlow();
   private Module module;
   private int style = -1;
   private double time;
   private int cycle = -1;
   private int fired;
   private long circleAt = -1L;
   private EntityOtherPlayerMP actor;
   private World displayWorld;
   private boolean failed;

   int render(Module selected, Scheme scheme, float dt) {
      if (!OpenGlHelper.field_148823_f) {
         return 0;
      }

      int currentStyle = style(selected);
      if (this.module != selected || this.style != currentStyle) {
         this.reset(selected, currentStyle);
      }

      if (this.failed) {
         return 0;
      }

      dt = Math.max(0.0F, Math.min(dt, 0.075F));
      this.time += dt;
      GameProfile profile = this.mc.field_71439_g == null ? DEFAULT_PROFILE : this.mc.field_71439_g.func_146103_bH();
      RenderManager manager = this.mc.func_175598_ae();
      double oldX = manager.field_78730_l;
      double oldY = manager.field_78731_m;
      double oldZ = manager.field_78728_n;
      float oldYaw = manager.field_78735_i;
      this.gl.save();
      GL11.glPushAttrib(1048575);
      pushMatrices();

      try {
         if (this.displayWorld == null) {
            this.displayWorld = new VisualPreviewScene.DisplayWorld();
         }

         if (this.actor == null || !this.actor.func_146103_bH().equals(profile)) {
            this.actor = new VisualPreviewScene.DisplayPlayer(this.displayWorld, profile);
         }

         if (this.target == null) {
            this.target = new VisualPreviewScene.Target();
         }

         this.target.bind();
         clear(scheme.surfaceContainerLow, 1.0F);
         if (OpenGlHelper.field_148824_g) {
            OpenGlHelper.func_153161_d(0);
         }

         GlStateManager.func_179138_g(OpenGlHelper.field_77476_b);
         GlStateManager.func_179090_x();
         GlStateManager.func_179138_g(OpenGlHelper.field_77478_a);
         GlStateManager.func_179106_n();
         GlStateManager.func_179143_c(515);
         manager.field_78730_l = manager.field_78731_m = manager.field_78728_n = 0.0;
         manager.field_78735_i = 28.0F;
         double zoom = this.zoom(selected);
         GL11.glMatrixMode(5889);
         GL11.glLoadIdentity();
         GLU.gluPerspective(33.0F, 0.8F, 0.06F, 120.0F);
         GL11.glMatrixMode(5888);
         GL11.glLoadIdentity();
         boolean trailsMoving = selected instanceof TrailsModule;
         GLU.gluLookAt((float)(zoom * (trailsMoving ? 0.2 : 0.44)), (float)(1.04 + zoom * 0.26), (float)zoom, 0.0F, 0.95F, 0.0F, 0.0F, 1.0F, 0.0F);
         Vec3 position = this.pose(selected);
         drawStage(scheme);
         this.drawActor();
         this.drawEffect(selected, position, dt, scheme);
         return this.target.texture;
      } catch (RuntimeException | LinkageError error) {
         this.failed = true;
         LogManager.getLogger("NeoRaven").warn("Visual preview failed for " + selected.getName(), error);
         return 0;
      } finally {
         manager.field_78730_l = oldX;
         manager.field_78731_m = oldY;
         manager.field_78728_n = oldZ;
         manager.field_78735_i = oldYaw;
         popMatrices();

         try {
            this.gl.restore();
         } finally {
            GL11.glPopAttrib();
         }
      }
   }

   private void reset(Module selected, int currentStyle) {
      this.module = selected;
      this.style = currentStyle;
      this.cycle = -1;
      this.fired = 0;
      this.circleAt = -1L;
      this.time = 0.0;
      this.failed = false;
      if (this.landing != null) {
         this.landing.clear();
      }

      if (this.hit != null) {
         this.hit.clear();
      }

      if (this.trails != null) {
         this.trails.clear();
      }

      if (this.aura != null) {
         this.aura.clear();
      }

      this.rings.reset();
      this.mark.reset();
   }

   void close() {
      this.reset(null, -1);
      if (this.target != null) {
         this.target.close();
      }

      if (this.mask != null) {
         this.mask.close();
      }

      this.target = this.mask = null;
      this.rings.dispose();
      this.moonGlow.release();
      this.actor = null;
      this.displayWorld = null;
   }

   private double zoom(Module selected) {
      switch (selected.getName()) {
         case "Wings":
            return Math.max(6.0, 4.6 * value(selected, "Scale", 1.0));
         case "JumpCircles":
            return Math.max(5.8, value(selected, "Radius", 1.5) * 3.4);
         case "Hit Effect":
            return Math.max(5.6, value(selected, "Size", 1.0) * 4.2);
         case "Target ESP":
            return Math.max(5.6, value(selected, "Size", 1.0) * 3.8);
         case "Trails":
         case "BedESP":
         case "ChestESP":
         case "ItemESP":
            return 7.3;
         default:
            return 5.3;
      }
   }

   private Vec3 pose(Module selected) {
      Vec3 p = ORIGIN;
      Vec3 before = ORIGIN;
      boolean walking = selected instanceof TrailsModule;
      float yaw = (float)(Math.sin(this.time * 0.72) * 19.0 + 6.0);
      if (walking) {
         p = trailPath(this.time);
         before = trailPath(this.time - 0.05);
         Vec3 next = trailPath(this.time + 0.02);
         yaw = (float)Math.toDegrees(Math.atan2(p.field_72450_a - next.field_72450_a, next.field_72449_c - p.field_72449_c));
      } else if (selected instanceof WingsModule) {
         yaw = (float)(Math.sin(this.time * 0.75) * 24.0 - 12.0);
      } else if (selected instanceof JumpCirclesModule) {
         double local = this.time % jumpPeriod((JumpCirclesModule)selected);
         double t = Math.max(0.0, Math.min(1.0, (local - 0.14) / 0.62));
         p = new Vec3(0.0, 2.8 * t * (1.0 - t), 0.0);
         before = p;
      } else if (isProp(selected)) {
         p = before = new Vec3(-0.57, 0.0, -0.35);
      }

      this.actor.func_70107_b(p.field_72450_a, p.field_72448_b, p.field_72449_c);
      this.actor.field_70142_S = this.actor.field_70169_q = before.field_72450_a;
      this.actor.field_70137_T = this.actor.field_70167_r = before.field_72448_b;
      this.actor.field_70136_U = this.actor.field_70166_s = before.field_72449_c;
      this.actor.field_70126_B = this.actor.field_70177_z = yaw;
      this.actor.field_70760_ar = this.actor.field_70761_aq = yaw;
      this.actor.field_70758_at = this.actor.field_70759_as = yaw;
      this.actor.field_70754_ba = walking ? (float)this.time * 8.0F : 0.0F;
      this.actor.field_70722_aY = this.actor.field_70721_aZ = walking ? 0.75F : 0.0F;
      this.actor.field_70122_E = p.field_72448_b < 0.01;
      if (this.actor.func_70051_ag() != walking) {
         this.actor.func_70031_b(walking);
      }

      return p;
   }

   private static boolean isProp(Module m) {
      return m.getName().equals("BedESP") || m.getName().equals("ChestESP") || m.getName().equals("ItemESP");
   }

   private static Vec3 trailPath(double time) {
      double t = time * 1.9 - 1.0;
      return new Vec3(Math.sin(t) * 1.27, 0.0, Math.cos(t) * 0.53);
   }

   private void drawActor() {
      RenderHelper.func_74519_b();
      GlStateManager.func_179126_j();
      GlStateManager.func_179132_a(true);
      GlStateManager.func_179141_d();
      GlStateManager.func_179092_a(516, 0.1F);
      GlStateManager.func_179098_w();
      GlStateManager.func_179129_p();
      GlStateManager.func_179084_k();
      GlStateManager.func_179131_c(1.0F, 1.0F, 1.0F, 1.0F);
      this.mc
         .func_110434_K()
         .func_110577_a(this.mc.field_71439_g == null ? DefaultPlayerSkin.func_177334_a(DEFAULT_PROFILE.getId()) : this.mc.field_71439_g.func_110306_p());
      ModelPlayer model = this.mc.field_71439_g != null && "slim".equals(this.mc.field_71439_g.func_175154_l()) ? this.slim : this.wide;
      GlStateManager.func_179094_E();

      try {
         GlStateManager.func_179137_b(this.actor.field_70165_t, this.actor.field_70163_u, this.actor.field_70161_v);
         GlStateManager.func_179114_b(180.0F - this.actor.field_70761_aq, 0.0F, 1.0F, 0.0F);
         GlStateManager.func_179152_a(-1.0F, -1.0F, 1.0F);
         GlStateManager.func_179109_b(0.0F, -1.5078125F, 0.0F);
         model.func_78088_a(this.actor, this.actor.field_70754_ba, this.actor.field_70721_aZ, (float)this.time * 20.0F, 0.0F, 0.0F, 0.0625F);
      } finally {
         GlStateManager.func_179121_F();
         RenderHelper.func_74518_a();
      }
   }

   private static void drawStage(Scheme s) {
      GlStateManager.func_179090_x();
      GlStateManager.func_179140_f();
      GlStateManager.func_179129_p();
      GlStateManager.func_179126_j();
      GlStateManager.func_179132_a(true);
      WorldRenderState.color(s.surfaceContainer, 1.0);
      GL11.glBegin(7);
      GL11.glVertex3d(-9.0, -0.028, -9.0);
      GL11.glVertex3d(9.0, -0.028, -9.0);
      GL11.glVertex3d(9.0, -0.028, 9.0);
      GL11.glVertex3d(-9.0, -0.028, 9.0);
      GL11.glEnd();
      WorldRenderState.color(Material.mix(s.surfaceContainer, s.outlineVariant, 0.48F), 1.0);
      GL11.glLineWidth(1.0F);
      GL11.glBegin(1);

      for (int i = -8; i <= 8; i++) {
         GL11.glVertex3d(i, -0.025, -9.0);
         GL11.glVertex3d(i, -0.025, 9.0);
         GL11.glVertex3d(-9.0, -0.025, i);
         GL11.glVertex3d(9.0, -0.025, i);
      }

      GL11.glEnd();
      GlStateManager.func_179117_G();
   }

   private void drawEffect(Module m, Vec3 position, float dt, Scheme scheme) {
      int rgb = color(m, scheme.primary);
      switch (m.getName()) {
         case "ESP":
            ((EspModule)m).preview(this.actor);
            break;
         case "PlayerESP":
            int type = PlayerESPModule.Type.values()[this.style].mode;
            int playerColor = toggle(m, "Team color", false) ? -11141291 : rgbSetting(m);
            if (toggle(m, "Red on damage", false) && this.time % 2.4 < 0.35) {
               playerColor = -1092250;
            }

            if (type < 0) {
               this.glow(playerColor, type == -1 ? 0.0F : (type == -2 ? 4.0F : 9.0F), true);
            } else if (type != 0) {
               Render3D.entityBox(this.actor, type, playerColor, 1.0F);
            }

            if (toggle(m, "Health bar", false)) {
               Render3D.entityBox(this.actor, 4, playerColor, 1.0F);
            }
            break;
         case "MobESP":
            int mobColor = mobColor();
            if (MobESPModule.shaded.isToggled()) {
               Render3D.shadedBox(this.actor, mobColor & 16777215 | 1509949440, 1.0F);
            }

            if (MobESPModule.outline.isToggled()) {
               Render3D.entityBox(this.actor, 1, mobColor, 1.0F);
            }

            if (MobESPModule.healthBar.isToggled()) {
               Render3D.entityBox(this.actor, 4, mobColor, 1.0F);
            }
            break;
         case "Glow ESP":
            this.glow(rgb, (float)value(m, "Glow radius", 7.0), false);
            break;
         case "Target ESP":
            this.target(m, rgb, dt);
            break;
         case "Trails":
            if (this.style < 2) {
               ((TrailsModule)m).previewLegacy(VisualPreviewScene::trailPath, this.time);
            } else {
               if (this.trails == null) {
                  this.trails = new FuriahTrails();
               }

               this.trails
                  .renderPreview(
                     TRAIL[this.style - 2],
                     this.actor,
                     value(m, "Length", 1.0),
                     value(m, "Opacity", 60.0),
                     rgb,
                     toggle(m, "Through walls", false),
                     this.time,
                     dt
                  );
            }
            break;
         case "JumpCircles":
            this.jump((JumpCirclesModule)m, dt);
            break;
         case "Hit Effect":
            this.strike(m, rgb, dt);
            break;
         case "Hit Afterimage":
            this.afterimage(m, rgb);
            break;
         case "Wings":
            ((WingsModule)m).preview(position, this.actor.field_70761_aq, this.time);
            break;
         case "BedESP":
            this.bed(m);
            break;
         case "ChestESP":
            this.prop(new ItemStack(Blocks.field_150486_ae), 0.64, 0.4, 0.32, 0.85);
            box(new AxisAlignedBB(0.24, 0.01, -0.08, 1.04, 0.81, 0.72), rgbSetting(m), toggle(m, "Outline", true), toggle(m, "Shade", false), 0.36F);
            break;
         case "ItemESP":
            this.items(m);
      }
   }

   private void target(Module m, int rgb, float dt) {
      float size = (float)value(m, "Size", 1.0);
      float speed = (float)value(m, "Speed", 4.0) / 4.0F;
      float strength = (float)value(m, "Glow", 75.0) / 100.0F;
      boolean middle = value(m, "Start", 0.0) == 1.0;
      if (this.style == 0) {
         this.mark.tick(dt * 1000.0F);
         if (this.pulse(2.3)) {
            this.mark.strike(3, 1.0F);
         }

         this.mark
            .render(
               this.actor,
               1.0F,
               1.0F,
               this.time * speed,
               this.actor.field_70130_N * 1.35F * size,
               size,
               strength,
               rgb,
               middle ? this.actor.field_70131_O * 0.025 : 0.0
            );
      } else if (this.style == 1) {
         this.mark.renderRing(this.actor, 1.0F, 1.0F, (float)this.time * 120.0F * speed - (middle ? 0 : 90), size, strength, rgb);
      } else if (this.style == 2) {
         box(this.actor.func_174813_aQ().func_72314_b(0.05 * size, 0.05 * size, 0.05 * size), rgb, false, true, 0.16F);
      } else {
         if (this.aura == null) {
            this.aura = new FuriahTargetAura();
         }

         this.aura.renderPreview(AURA[this.style - 3], this.actor, dt, size, speed, strength, rgb);
      }
   }

   private static double jumpPeriod(JumpCirclesModule m) {
      return Math.max(1.65, m.lifetime() / 1000.0 + 0.72);
   }

   private void jump(JumpCirclesModule m, float dt) {
      double period = jumpPeriod(m);
      double local = this.time % period;
      int up = this.style >= 4 ? (int)value(m, "Furiah trigger", 0.0) : (this.style >= 2 ? 1 : 0);
      this.pulse(period);
      if (local >= 0.14 && (this.fired & 1) == 0 && up != 1) {
         this.jumpPulse(m, true, 1);
      }

      if (local >= 0.76 && (this.fired & 2) == 0 && up != 0) {
         this.jumpPulse(m, false, 2);
      }

      if (this.style >= 4) {
         if (this.landing != null) {
            this.landing.renderPreview(m, dt);
         }
      } else if (this.circleAt >= 0L) {
         long now = Math.round(this.time * 1000.0);
         if (now - this.circleAt < m.lifetime()) {
            this.rings.renderAt(Collections.singletonList(new JumpCirclesModule.Circle(ORIGIN, this.circleAt)), m, ORIGIN, now, 256, 320);
         }
      }
   }

   private void jumpPulse(JumpCirclesModule m, boolean jumping, int bit) {
      this.fired |= bit;
      if (this.style < 4) {
         this.circleAt = Math.round(this.time * 1000.0);
      } else {
         if (this.landing == null) {
            this.landing = new FuriahJumpEffects();
         }

         this.landing.previewSpawn(LAND[this.style - 4], m, jumping, this.actor.field_70761_aq);
      }
   }

   private void strike(Module m, int rgb, float dt) {
      if (this.hit == null) {
         this.hit = new FuriahHitEffects();
      }

      float speed = (float)value(m, "Speed", 1.0);
      if (this.pulse(Math.max(1.6, 2.4 / speed))) {
         this.hit.previewSpawn(HIT[this.style], rgb, (float)value(m, "Size", 1.0), speed, (float)value(m, "Opacity", 85.0) / 100.0F, this.actor.field_70761_aq);
      }

      this.hit.renderPreview(rgb, toggle(m, "Through walls", false), dt);
   }

   private void afterimage(Module m, int rgb) {
      double duration = value(m, "Duration", 1.38);
      long now = Math.round(this.time * 1.0E9);
      long local = Math.round(this.time % (duration + 0.35) * 1.0E9);
      Vec3 previous = new Vec3(this.actor.field_70165_t, this.actor.field_70163_u, this.actor.field_70161_v);
      this.actor.func_70107_b(previous.field_72450_a - 0.36, previous.field_72448_b, previous.field_72449_c - 0.19);

      try {
         this.ghosts
            .renderAt(
               Collections.singletonList(new HitAfterimageSnapshot(this.actor, now - local)),
               now,
               Math.round(duration * 1.0E9),
               rgb,
               (float)value(m, "Opacity", 100.0) / 100.0F,
               ORIGIN
            );
      } finally {
         this.actor.func_70107_b(previous.field_72450_a, previous.field_72448_b, previous.field_72449_c);
      }
   }

   private boolean pulse(double period) {
      int next = (int)Math.floor(this.time / period);
      if (next == this.cycle) {
         return false;
      }

      this.cycle = next;
      this.fired = 0;
      return true;
   }

   private void glow(int rgb, float radius, boolean outline) {
      if (!OpenGlHelper.field_148824_g) {
         box(this.actor.func_174813_aQ().func_72314_b(0.09, 0.09, 0.09), rgb, true, false, 0.5F);
      } else {
         boolean outlinePass = outline && EspShaders.valid(EspShaders.fill()) && EspShaders.valid(EspShaders.outline());
         if (radius > 0.0F && this.halo == null) {
            this.halo = Shader.load("onyx_entity_glow", "onyx_jump_glass");
         }

         boolean glowPass = radius > 0.0F && this.halo.valid();
         if (outlinePass || glowPass) {
            if (this.mask == null) {
               this.mask = new VisualPreviewScene.Target();
            }

            this.mask.bind();
            clear(0, 0.0F);
            if (outlinePass) {
               EspShaders.useFill(rgb);
            }

            try {
               this.drawActor();
            } finally {
               Shader.unbind();
            }

            this.target.bind();
            pushMatrices();

            try {
               GL11.glMatrixMode(5889);
               GL11.glLoadIdentity();
               GL11.glMatrixMode(5888);
               GL11.glLoadIdentity();
               GlStateManager.func_179097_i();
               GlStateManager.func_179132_a(false);
               GlStateManager.func_179118_c();
               GlStateManager.func_179147_l();
               GlStateManager.func_179120_a(770, 771, 1, 771);
               GlStateManager.func_179144_i(this.mask.texture);
               if (!(this.module instanceof GlowEspModule) || !((GlowEspModule)this.module).drawMoon(this.moonGlow, this.mask.texture, 256, 320, rgb)) {
                  if (glowPass) {
                     this.halo.use();
                     this.halo.uniform1i("mask", 0);
                     this.halo.uniform2f("texel", 0.00390625F, 0.003125F);
                     this.halo.uniform1f("radius", radius);
                     this.halo.uniform3f("tint", (rgb >> 16 & 0xFF) / 255.0F, (rgb >> 8 & 0xFF) / 255.0F, (rgb & 0xFF) / 255.0F);
                     quad(-1.0F, -1.0F, 2.0F, 2.0F, false);
                  }

                  if (outlinePass) {
                     xyz.daikirai.util.Shader program = EspShaders.outline();
                     program.use();
                     program.uniformi("u_texture", 0);
                     program.uniformf("u_texel_size", 0.00390625F, 0.003125F);
                     program.uniformf("u_radius", 2.0F);
                     program.uniformf("u_alpha_threshold", 0.1F);
                     quad(-1.0F, -1.0F, 2.0F, 2.0F, false);
                  }

                  return;
               }
            } finally {
               Shader.unbind();
               popMatrices();
               GlStateManager.func_179132_a(true);
               GlStateManager.func_179126_j();
            }
         }
      }
   }

   private void bed(Module m) {
      box(new AxisAlignedBB(0.16, 0.0, -0.15, 1.24, 0.21, 0.59), -9415869, false, true, 1.0F);
      box(new AxisAlignedBB(0.16, 0.2, -0.15, 1.24, 0.42, 0.59), -4830120, false, true, 1.0F);
      box(new AxisAlignedBB(0.94, 0.4, -0.12, 1.22, 0.46, 0.56), -791839, false, true, 1.0F);
      if (value(m, "Covering blocks", 0.0) > 0.0) {
         box(new AxisAlignedBB(0.16, 0.47, -0.15, 1.24, 0.88, 0.59), -6516100, true, true, 0.36F);
      }

      int rgb = BedESPModule.theme.getRGB(0.0);
      box(new AxisAlignedBB(0.13, -0.005, -0.18, 1.27, 0.49, 0.62), rgb, false, true, 0.42F);
      if (toggle(m, "Draw beam", false)) {
         box(new AxisAlignedBB(0.62, 0.5, 0.14, 0.78, 3.8, 0.3), -8137217, false, true, 0.29F);
      }
   }

   private void items(Module m) {
      Item[] items = new Item[]{Items.field_151042_j, Items.field_151043_k, Items.field_151045_i, Items.field_151166_bC};
      String[] labels = new String[]{"Disable iron", "Disable gold", "Disable diamond", "Disable emerald"};
      int[] colors = new int[]{-1907998, -1000379, -10620697, -13769091};

      for (int i = 0; i < items.length; i++) {
         double x = 0.52 + i % 2 * 0.5;
         double z = -0.18 + i / 2 * 0.53;
         double height = 0.22 + Math.sin(this.time * 3.0 + i) * 0.06;
         this.prop(new ItemStack(items[i]), x, height, z, 0.34);
         if (!toggle(m, labels[i], false)) {
            box(new AxisAlignedBB(x - 0.18, 0.01, z - 0.18, x + 0.18, height + 0.2, z + 0.18), colors[i], true, false, 0.75F);
         }
      }
   }

   private void prop(ItemStack stack, double x, double y, double z, double scale) {
      GlStateManager.func_179094_E();
      RenderHelper.func_74519_b();

      try {
         GlStateManager.func_179098_w();
         GlStateManager.func_179141_d();
         GlStateManager.func_179131_c(1.0F, 1.0F, 1.0F, 1.0F);
         GlStateManager.func_179137_b(x, y, z);
         GlStateManager.func_179114_b((float)(this.time * 35.0), 0.0F, 1.0F, 0.0F);
         GlStateManager.func_179139_a(scale, scale, scale);
         this.mc.func_175599_af().func_181564_a(stack, TransformType.FIXED);
      } finally {
         RenderHelper.func_74518_a();
         GlStateManager.func_179121_F();
      }
   }

   private static void box(AxisAlignedBB bounds, int rgb, boolean outline, boolean fill, float alpha) {
      try (WorldRenderState state = new WorldRenderState(true)) {
         if (fill) {
            WorldRenderState.color(rgb, alpha);
            WorldRenderState.box(bounds, false);
         }

         if (outline) {
            WorldRenderState.color(rgb, 1.0);
            GL11.glLineWidth(1.65F);
            RenderGlobal.func_181561_a(bounds);
         }
      }
   }

   private static int style(Module m) {
      return m instanceof PlayerESPModule
         ? (int)value(m, "Type", 1.0)
         : (int)value(m, !(m instanceof TrailsModule) && !(m instanceof JumpCirclesModule) ? "Style" : "Mode", 0.0);
   }

   private static int mobColor() {
      if (MobESPModule.zombie.isToggled()) {
         return -11503873;
      } else if (MobESPModule.creeper.isToggled() || MobESPModule.slime.isToggled()) {
         return -9315229;
      } else if (MobESPModule.blaze.isToggled()) {
         return -18615;
      } else {
         return MobESPModule.witch.isToggled() ? -2268705 : -1;
      }
   }

   private static int rgbSetting(Module m) {
      return toggle(m, "Rainbow", false)
         ? RenderUtils.rainbow(2L)
         : 0xFF000000 | (int)value(m, "Red", 255.0) << 16 | (int)value(m, "Green", 255.0) << 8 | (int)value(m, "Blue", 255.0);
   }

   private static int color(Module m, int fallback) {
      Setting setting = setting(m, "Color");
      return setting instanceof ColorSetting ? ((ColorSetting)setting).color() : fallback;
   }

   private static boolean toggle(Module m, String name, boolean fallback) {
      Setting setting = setting(m, name);
      return setting instanceof ButtonSetting ? ((ButtonSetting)setting).isToggled() : fallback;
   }

   private static double value(Module m, String name, double fallback) {
      Setting setting = setting(m, name);
      return setting instanceof SliderSetting ? ((SliderSetting)setting).getInput() : fallback;
   }

   private static Setting setting(Module m, String name) {
      for (Setting setting : m.persistedSettings()) {
         if (name.equals(setting.getName())) {
            return setting;
         }
      }

      return null;
   }

   private static void pushMatrices() {
      GL11.glMatrixMode(5889);
      GL11.glPushMatrix();
      GL11.glMatrixMode(5888);
      GL11.glPushMatrix();
   }

   private static void popMatrices() {
      GL11.glMatrixMode(5888);
      GL11.glPopMatrix();
      GL11.glMatrixMode(5889);
      GL11.glPopMatrix();
      GL11.glMatrixMode(5888);
   }

   private static void clear(int color, float alpha) {
      GL11.glDisable(3089);
      GlStateManager.func_179135_a(true, true, true, true);
      GlStateManager.func_179132_a(true);
      GlStateManager.func_179082_a((color >> 16 & 0xFF) / 255.0F, (color >> 8 & 0xFF) / 255.0F, (color & 0xFF) / 255.0F, alpha);
      GL11.glClearDepth(1.0);
      GL11.glClear(16640);
   }

   static void blit(int texture, float x, float y, float w, float h, float alpha) {
      int activeTexture = GL11.glGetInteger(34016);
      GL11.glPushAttrib(286721);

      try {
         OpenGlHelper.func_77473_a(OpenGlHelper.field_77478_a);
         GL11.glEnable(3553);
         GL11.glDisable(2929);
         GL11.glDisable(2884);
         GL11.glDisable(3008);
         GL11.glDisable(2896);
         GL11.glDisable(2912);
         GL11.glEnable(3042);
         GL11.glBlendFunc(770, 771);
         GL11.glBindTexture(3553, texture);
         GL11.glColor4f(1.0F, 1.0F, 1.0F, alpha);
         quad(x, y, w, h, true);
      } finally {
         GL11.glPopAttrib();
         OpenGlHelper.func_77473_a(activeTexture);
      }
   }

   private static void quad(float x, float y, float w, float h, boolean flip) {
      float top = flip ? 1.0F : 0.0F;
      float bottom = 1.0F - top;
      GL11.glBegin(7);
      GL11.glTexCoord2f(0.0F, top);
      GL11.glVertex2f(x, y);
      GL11.glTexCoord2f(1.0F, top);
      GL11.glVertex2f(x + w, y);
      GL11.glTexCoord2f(1.0F, bottom);
      GL11.glVertex2f(x + w, y + h);
      GL11.glTexCoord2f(0.0F, bottom);
      GL11.glVertex2f(x, y + h);
      GL11.glEnd();
   }

   private static final class DisplayPlayer extends EntityOtherPlayerMP {
      private DisplayPlayer(World world, GameProfile profile) {
         super(world, profile);
      }

      public boolean func_175149_v() {
         return false;
      }

      public ResourceLocation func_110306_p() {
         Minecraft mc = Minecraft.func_71410_x();
         return mc.field_71439_g == null ? DefaultPlayerSkin.func_177334_a(this.func_110124_au()) : mc.field_71439_g.func_110306_p();
      }

      public String func_175154_l() {
         Minecraft mc = Minecraft.func_71410_x();
         return mc.field_71439_g == null ? "default" : mc.field_71439_g.func_175154_l();
      }
   }

   private static final class DisplayWorld extends World {
      private DisplayWorld() {
         super(
            null,
            new WorldInfo(new WorldSettings(0L, GameType.CREATIVE, false, false, WorldType.field_77138_c), "Visual preview"),
            new WorldProviderSurface(),
            Minecraft.func_71410_x().field_71424_I,
            true
         );
         this.field_73020_y = this.func_72970_h();
      }

      public BlockPos func_175694_M() {
         return BlockPos.field_177992_a;
      }

      protected IChunkProvider func_72970_h() {
         return new ChunkProviderClient(this);
      }

      protected int func_152379_p() {
         return 1;
      }
   }

   private static final class Target {
      private int fbo = -1;
      private int texture = -1;
      private int depth = -1;

      private Target() {
         int renderbuffer = GL11.glGetInteger(36007);

         try {
            this.texture = GlStateManager.func_179146_y();
            GlStateManager.func_179138_g(OpenGlHelper.field_77478_a);
            GlStateManager.func_179144_i(this.texture);
            GL11.glTexImage2D(3553, 0, 32856, 256, 320, 0, 6408, 5121, (ByteBuffer)null);
            GL11.glTexParameteri(3553, 10241, 9729);
            GL11.glTexParameteri(3553, 10240, 9729);
            GL11.glTexParameteri(3553, 10242, 33071);
            GL11.glTexParameteri(3553, 10243, 33071);
            this.fbo = OpenGlHelper.func_153165_e();
            this.bind();
            OpenGlHelper.func_153188_a(OpenGlHelper.field_153198_e, OpenGlHelper.field_153200_g, 3553, this.texture, 0);
            this.depth = OpenGlHelper.func_153185_f();
            OpenGlHelper.func_153176_h(OpenGlHelper.field_153199_f, this.depth);
            OpenGlHelper.func_153186_a(OpenGlHelper.field_153199_f, 33190, 256, 320);
            OpenGlHelper.func_153190_b(OpenGlHelper.field_153198_e, OpenGlHelper.field_153201_h, OpenGlHelper.field_153199_f, this.depth);
            if (OpenGlHelper.func_153167_i(OpenGlHelper.field_153198_e) != OpenGlHelper.field_153202_i) {
               throw new IllegalStateException("Preview framebuffer incomplete");
            }
         } catch (RuntimeException | LinkageError error) {
            this.close();
            throw error;
         } finally {
            OpenGlHelper.func_153176_h(OpenGlHelper.field_153199_f, renderbuffer);
         }
      }

      private void bind() {
         OpenGlHelper.func_153171_g(OpenGlHelper.field_153198_e, this.fbo);
         GL11.glViewport(0, 0, 256, 320);
      }

      private void close() {
         if (this.depth >= 0) {
            OpenGlHelper.func_153184_g(this.depth);
         }

         if (this.fbo >= 0) {
            OpenGlHelper.func_153174_h(this.fbo);
         }

         if (this.texture >= 0) {
            GlStateManager.func_179150_h(this.texture);
         }
      }
   }
}
