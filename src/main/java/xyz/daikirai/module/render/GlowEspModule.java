package xyz.daikirai.module.render;

import java.util.ArrayList;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityArmorStand;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import xyz.daikirai.gui.onyx.render.MoonGlow;
import xyz.daikirai.gui.onyx.render.Shader;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.ColorSetting;
import xyz.daikirai.module.setting.Setting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.render.MoonEntityLights;
import xyz.daikirai.util.Render3D;
import xyz.daikirai.util.RenderUtils;

public final class GlowEspModule extends Module {
   private ColorSetting color;
   private ButtonSetting players;
   private ButtonSetting mobs;
   private ButtonSetting renderSelf;
   private SliderSetting radius;
   private Shader halo;
   private final MoonGlow moon = new MoonGlow();
   private SliderSetting mode;
   private SliderSetting moonRadius;
   private SliderSetting iterations;
   private SliderSetting offset;
   private SliderSetting exposure;
   private ButtonSetting cut;
   private ButtonSetting dynamicLights;
   private SliderSetting lightRadius;
   private SliderSetting lightIntensity;
   private final MoonEntityLights lights = new MoonEntityLights();

   public GlowEspModule(int key) {
      super("Glow ESP", Category.render, key);
   }

   @Override
   public void link() {
      this.color = (ColorSetting)ModuleManager.setting(this, "Color");
      this.players = (ButtonSetting)ModuleManager.setting(this, "Players");
      this.mobs = (ButtonSetting)ModuleManager.setting(this, "Mobs");
      this.renderSelf = (ButtonSetting)ModuleManager.setting(this, "Render self");
      this.radius = (SliderSetting)ModuleManager.setting(this, "Glow radius");
      this.moonRadius = (SliderSetting)ModuleManager.setting(this, "Moon radius");
      this.iterations = (SliderSetting)ModuleManager.setting(this, "Blur iterations");
      this.offset = (SliderSetting)ModuleManager.setting(this, "Blur offset");
      this.exposure = (SliderSetting)ModuleManager.setting(this, "Blur exposure");
      this.cut = (ButtonSetting)ModuleManager.setting(this, "Cut entity");
      this.dynamicLights = (ButtonSetting)ModuleManager.setting(this, "Dynamic lights");
      this.lightRadius = (SliderSetting)ModuleManager.setting(this, "Light radius");
      this.lightIntensity = (SliderSetting)ModuleManager.setting(this, "Light intensity");
      this.mode = (SliderSetting)ModuleManager.setting(this, "Mode");
   }

   @Override
   public ArrayList<Setting> persistedSettings() {
      return super.getSettings();
   }

   @Override
   public ArrayList<Setting> getSettings() {
      if (this.mode == null) {
         return super.getSettings();
      }

      ArrayList<Setting> rows = new ArrayList<>(super.getSettings());
      if (this.mode.getInput() == 1.0) {
         rows.remove(this.radius);
         if (!this.dynamicLights.isToggled()) {
            rows.remove(this.lightRadius);
            rows.remove(this.lightIntensity);
         }
      } else {
         rows.removeIf(
            s -> s == this.moonRadius
               || s == this.iterations
               || s == this.offset
               || s == this.exposure
               || s == this.cut
               || s == this.dynamicLights
               || s == this.lightRadius
               || s == this.lightIntensity
         );
      }

      return rows;
   }

   public boolean drawMoon(MoonGlow renderer, int texture, int width, int height, int rgb) {
      return this.mode.getInput() == 1.0
         && renderer.render(
            texture,
            width,
            height,
            rgb,
            (int)this.moonRadius.getInput(),
            (int)this.iterations.getInput(),
            (float)this.offset.getInput(),
            (float)this.exposure.getInput(),
            this.cut.isToggled()
         );
   }

   @Override
   public void onDisable() {
      this.moon.release();
      this.lights.release();
   }

   private boolean lightSource(Entity entity) {
      return entity == mc.field_71439_g
         ? this.renderSelf.isToggled() && mc.field_71439_g.func_70089_S() && !mc.field_71439_g.func_70608_bn()
         : entity instanceof EntityLivingBase
            && entity != mc.func_175606_aa()
            && !(entity instanceof EntityArmorStand)
            && entity.func_70089_S()
            && !entity.func_82150_aj()
            && (entity instanceof EntityPlayer ? this.players.isToggled() : this.mobs.isToggled());
   }

   private boolean accepts(Entity entity) {
      return entity == mc.field_71439_g ? Render3D.showSelf(this.renderSelf) : this.lightSource(entity) && Render3D.isVisible(entity);
   }

   @SubscribeEvent
   public void render(RenderWorldLastEvent event) {
      if (mc.field_71441_e != null && mc.field_71439_g != null && OpenGlHelper.func_148822_b() && OpenGlHelper.field_148824_g) {
         int rgb = this.color.color();
         if (this.mode.getInput() == 1.0 && this.dynamicLights.isToggled()) {
            this.lights.render(event.partialTicks, this::lightSource, rgb, (float)this.lightRadius.getInput(), (float)this.lightIntensity.getInput() / 100.0F);
         } else if (this.lights.allocated()) {
            this.lights.release();
         }

         if (this.players.isToggled() || this.mobs.isToggled() || Render3D.showSelf(this.renderSelf)) {
            if (this.halo == null) {
               this.halo = Shader.load("onyx_entity_glow", "onyx_jump_glass");
            }

            if (this.halo.valid()) {
               PlayerESPModule.renderMask(event.partialTicks, mc.field_71441_e.field_72996_f, this::accepts, entity -> rgb, mask -> {
                  GlStateManager.func_179118_c();
                  if (!this.drawMoon(this.moon, mask.field_147617_g, mask.field_147621_c, mask.field_147618_d, rgb)) {
                     this.halo.use();
                     this.halo.uniform1i("mask", 0);
                     this.halo.uniform2f("texel", 1.0F / mask.field_147622_a, 1.0F / mask.field_147620_b);
                     this.halo.uniform1f("radius", (float)this.radius.getInput());
                     this.halo.uniform3f("tint", (rgb >> 16 & 0xFF) / 255.0F, (rgb >> 8 & 0xFF) / 255.0F, (rgb & 0xFF) / 255.0F);
                     GlStateManager.func_179144_i(mask.field_147617_g);
                     RenderUtils.screenQuad();
                     GlStateManager.func_179144_i(0);
                  }
               });
            }
         }
      }
   }
}
