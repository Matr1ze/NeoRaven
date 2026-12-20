package xyz.daikirai.module.render;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.AxisAlignedBB;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import xyz.daikirai.gui.onyx.material.Theme;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.setting.ColorSetting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.render.TargetEspRenderer;
import xyz.daikirai.render.furiah.module.targetaura.EffectType;
import xyz.daikirai.render.furiah.module.targetaura.FuriahTargetAura;
import xyz.daikirai.util.Render3D;

public final class TargetEspModule extends Module {
   private static final Minecraft mc = Minecraft.func_71410_x();
   private static final float FADE_MS = 250.0F;
   private static final int STRIKE_SHARDS = 3;
   private static final float STRIKE_SPEED = 1.0F;
   private static final EffectType[] FURIAH_STYLES = EffectType.values();
   public static TargetEspModule instance;
   public static SliderSetting style;
   public static SliderSetting start;
   public static SliderSetting size;
   public static SliderSetting speed;
   public static SliderSetting glow;
   public static ColorSetting color;
   private final TargetEspRenderer renderer = new TargetEspRenderer();
   private FuriahTargetAura furiah;
   private EntityLivingBase shown;
   private EntityLivingBase struck;
   private float fade;
   private float ringPhase = -90.0F;
   private int lastHurtTime;
   private long frameNanos;

   public TargetEspModule(int key) {
      super("Target ESP", Category.render, key);
      instance = this;
   }

   @Override
   public void link() {
      style = (SliderSetting)ModuleManager.setting(this, "Style");
      start = (SliderSetting)ModuleManager.setting(this, "Start");
      size = (SliderSetting)ModuleManager.setting(this, "Size");
      speed = (SliderSetting)ModuleManager.setting(this, "Speed");
      glow = (SliderSetting)ModuleManager.setting(this, "Glow");
      color = (ColorSetting)ModuleManager.setting(this, "Color");
   }

   @Override
   public String getInfo() {
      return style == null ? null : style.getDisplay(false);
   }

   @Override
   public void onEnable() {
      this.reset();
   }

   @Override
   public void onDisable() {
      this.reset();
   }

   private void reset() {
      this.shown = null;
      this.struck = null;
      this.fade = 0.0F;
      this.ringPhase = -90.0F;
      this.lastHurtTime = 0;
      this.frameNanos = 0L;
      this.renderer.reset();
      if (this.furiah != null) {
         this.furiah.clear();
      }
   }

   private static EntityLivingBase resolveTarget() {
      Module second = ModuleManager.get("KillAura2");
      if (second != null && second.isEnabled() && second.getTarget() instanceof EntityLivingBase) {
         return (EntityLivingBase)second.getTarget();
      }

      Module first = ModuleManager.get("KillAura");
      return first != null && first.isEnabled() && first.getTarget() instanceof EntityLivingBase ? (EntityLivingBase)first.getTarget() : null;
   }

   @SubscribeEvent
   public void onRenderWorld(RenderWorldLastEvent event) {
      if (this.isEnabled() && mc.field_71439_g != null && mc.field_71441_e != null) {
         long now = System.nanoTime();
         float delta = this.frameNanos == 0L ? 16.0F : Math.min(100.0F, (float)(now - this.frameNanos) / 1000000.0F);
         this.frameNanos = now;
         this.renderer.tick(delta);
         int styleIndex = style == null ? 0 : (int)Math.round(style.getInput());
         EntityLivingBase target = resolveTarget();
         if (styleIndex >= 3
            && target == null
            && mc.field_71476_x != null
            && mc.field_71476_x.field_72308_g instanceof EntityLivingBase
            && mc.field_71476_x.field_72308_g != mc.field_71439_g
            && mc.field_71476_x.field_72308_g.func_70089_S()) {
            target = (EntityLivingBase)mc.field_71476_x.field_72308_g;
         }

         this.updateFade(target, delta);
         EntityLivingBase marked = this.shown;
         if (marked != null && !(this.fade <= 0.0F) && marked.field_70170_p == mc.field_71441_e && !marked.field_70128_L) {
            this.watchHits(marked);
            double seconds = now / 1.0E9;
            float scale = size == null ? 1.0F : (float)size.getInput();
            float glowAmount = glow == null ? 0.75F : (float)(glow.getInput() / 100.0);
            int rgb = color == null ? Theme.scheme().primary : color.color();
            if (styleIndex >= 3) {
               if (this.furiah == null) {
                  this.furiah = new FuriahTargetAura();
               }

               this.furiah
                  .render(
                     FURIAH_STYLES[styleIndex - 3],
                     marked,
                     event.partialTicks,
                     delta / 1000.0F,
                     this.fade,
                     target != marked,
                     scale,
                     speed == null ? 1.0F : (float)speed.getInput() / 4.0F,
                     glowAmount,
                     rgb
                  );
            } else {
               if (this.furiah != null) {
                  this.furiah.clear();
               }

               boolean middle = start != null && Math.round(start.getInput()) == 1L;
               this.ringPhase = this.ringPhase + delta * 0.001F * 120.0F * (speed == null ? 1.0F : (float)(speed.getInput() / 4.0));
               if (this.ringPhase > 100000.0F) {
                  this.ringPhase -= 100000.0F;
               }

               double startOffset = middle ? marked.field_70131_O * 0.5 - marked.field_70131_O * 0.95 * 0.5 : 0.0;
               if (styleIndex == 1) {
                  this.renderer.renderRing(marked, event.partialTicks, this.fade, this.ringPhase + (middle ? 0.0F : -90.0F), scale, glowAmount, rgb);
               } else if (styleIndex == 2) {
                  this.box(marked, rgb, scale);
               } else {
                  float radius = 1.35F * marked.field_70130_N * scale;
                  this.renderer.render(marked, event.partialTicks, this.fade, seconds, radius, scale, glowAmount, rgb, startOffset);
               }
            }
         } else {
            if (this.furiah != null) {
               this.furiah.clear();
            }
         }
      }
   }

   private void updateFade(EntityLivingBase target, float delta) {
      float step = Math.max(0.0F, delta) / 250.0F;
      if (target == this.shown) {
         this.fade = this.shown == null ? Math.max(0.0F, this.fade - step) : Math.min(1.0F, this.fade + step);
      } else if (this.shown != null && this.fade > 0.0F) {
         this.fade = Math.max(0.0F, this.fade - step);
      } else {
         this.shown = target;
         this.fade = 0.0F;
         this.lastHurtTime = target == null ? 0 : target.field_70737_aN;
      }
   }

   private void watchHits(EntityLivingBase target) {
      if (this.struck != target) {
         this.struck = target;
         this.lastHurtTime = target.field_70737_aN;
      } else {
         if (target.field_70737_aN > this.lastHurtTime) {
            this.renderer.strike(3, 1.0F);
         }

         this.lastHurtTime = target.field_70737_aN;
      }
   }

   private void box(EntityLivingBase target, int rgb, float scale) {
      RenderManager manager = mc.func_175598_ae();
      AxisAlignedBB box = target.func_174813_aQ();
      AxisAlignedBB relative = new AxisAlignedBB(
            box.field_72340_a - manager.field_78730_l,
            box.field_72338_b - manager.field_78731_m,
            box.field_72339_c - manager.field_78728_n,
            box.field_72336_d - manager.field_78730_l,
            box.field_72337_e - manager.field_78731_m,
            box.field_72334_f - manager.field_78728_n
         )
         .func_72314_b(0.05 * scale, 0.05 * scale, 0.05 * scale);
      Render3D.filledBox(relative, (rgb >> 16 & 0xFF) / 255.0F, (rgb >> 8 & 0xFF) / 255.0F, (rgb & 0xFF) / 255.0F, 0.16F * this.fade);
   }
}
