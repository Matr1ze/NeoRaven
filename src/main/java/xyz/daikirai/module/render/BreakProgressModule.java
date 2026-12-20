package xyz.daikirai.module.render;

import java.lang.reflect.Field;
import java.text.DecimalFormat;
import java.util.ArrayList;
import net.minecraft.client.multiplayer.PlayerControllerMP;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.util.BlockPos;
import net.minecraft.util.MovingObjectPosition.MovingObjectType;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.ReflectionHelper;
import org.lwjgl.input.Mouse;
import xyz.daikirai.client.Chat;
import xyz.daikirai.gui.onyx.material.Material;
import xyz.daikirai.gui.onyx.material.Theme;
import xyz.daikirai.gui.onyx.render.M3MiningProgress;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.player.BedAuraModule;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.Setting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.util.BlockUtils;
import xyz.daikirai.util.RenderUtils;
import xyz.daikirai.util.Strings;

public class BreakProgressModule extends Module {
   public static BreakProgressModule.Mode mode = BreakProgressModule.Mode.Percentage;
   public static SliderSetting modeSetting;
   public static ButtonSetting showManual;
   public static ButtonSetting showBedAura;
   public static ButtonSetting fadeIn;
   private final M3MiningProgress circle = new M3MiningProgress();
   private SliderSetting circleStyle;
   private ArrayList<Setting> textSettings;
   private String text;
   private float progress;
   private final Field curBlockDamage;
   private BlockPos pos;
   private final DecimalFormat format = new DecimalFormat("0.00");

   public BreakProgressModule(int key) {
      super("BreakProgress", Category.render, key);
      this.curBlockDamage = ReflectionHelper.findField(PlayerControllerMP.class, new String[]{"curBlockDamageMP", "field_78770_f"});
   }

   @Override
   public void link() {
      modeSetting = (SliderSetting)this.setting("Mode");
      showManual = (ButtonSetting)this.setting("Show Manual");
      showBedAura = (ButtonSetting)this.setting("Show BedAura");
      fadeIn = (ButtonSetting)this.setting("Fade in");
      this.circleStyle = (SliderSetting)this.setting("Circle style");
      this.textSettings = new ArrayList<>(this.settings);
      this.textSettings.remove(this.circleStyle);
   }

   private Setting setting(String name) {
      for (Setting s : this.settings) {
         if (s.getName().equals(name)) {
            return s;
         }
      }

      throw new IllegalStateException("BreakProgress has no setting " + name);
   }

   @Override
   public ArrayList<Setting> getSettings() {
      return this.textSettings != null && (modeSetting == null || (int)modeSetting.getInput() != BreakProgressModule.Mode.Circle.ordinal())
         ? this.textSettings
         : this.settings;
   }

   @Override
   public ArrayList<Setting> persistedSettings() {
      return this.settings;
   }

   @Override
   public void guiUpdate() {
      BreakProgressModule.Mode next = BreakProgressModule.Mode.values()[Math.max(
         0, Math.min(BreakProgressModule.Mode.values().length - 1, (int)modeSetting.getInput())
      )];
      if (mode == BreakProgressModule.Mode.Circle && next != mode) {
         this.circle.close();
      }

      mode = next;
   }

   private void updateText() {
      switch (mode) {
         case Circle:
            this.text = (int)(100.0 * Material.clamp(this.progress, 0.0F, 1.0F)) + "%";
            break;
         case Percentage:
            this.text = (int)(100.0 * this.progress) + "%";
            break;
         case Seconds:
            float f = BlockUtils.breakSpeed(mc.field_71441_e.func_180495_p(this.pos).func_177230_c(), mc.field_71439_g.func_70694_bm(), false);
            double d = (1.0F - this.progress) / f / 20.0;
            this.text = Strings.round(d, 1) + "s";
            break;
         case Raw:
            this.text = this.format.format(this.progress);
      }
   }

   @Override
   public void onUpdate() {
      this.guiUpdate();
      if (mc.field_71439_g.field_71075_bZ.field_75098_d || !mc.field_71439_g.field_71075_bZ.field_75099_e) {
         this.reset();
      } else if (showBedAura.isToggled() && BedAuraModule.progress != 0.0F && BedAuraModule.target != null) {
         this.progress = Math.min(1.0F, BedAuraModule.progress);
         this.pos = BedAuraModule.target;
         this.updateText();
      } else if (showManual.isToggled() && mc.field_71476_x != null && mc.field_71476_x.field_72313_a == MovingObjectType.BLOCK && Mouse.isButtonDown(0)) {
         try {
            this.progress = this.curBlockDamage.getFloat(mc.field_71442_b);
            if (this.progress == 0.0F) {
               this.reset();
               return;
            }

            this.pos = mc.field_71476_x.func_178782_a();
            this.updateText();
         } catch (IllegalAccessException var2) {
         }
      } else {
         this.reset();
      }
   }

   @Override
   public void onDisable() {
      this.reset();
   }

   private void reset() {
      this.circle.close();
      this.progress = 0.0F;
      this.pos = null;
      this.text = "";
   }

   @SubscribeEvent
   public void onRenderWorld(RenderWorldLastEvent e) {
      this.guiUpdate();
      if (this.progress != 0.0F && this.pos != null && Chat.inWorld()) {
         RenderManager rm = mc.func_175598_ae();
         double d = this.pos.func_177958_n() + 0.5 - rm.field_78730_l;
         double d2 = this.pos.func_177956_o() + 0.5 - rm.field_78731_m;
         double d3 = this.pos.func_177952_p() + 0.5 - rm.field_78728_n;
         GlStateManager.func_179094_E();
         GlStateManager.func_179109_b((float)d, (float)d2, (float)d3);
         GlStateManager.func_179114_b(-rm.field_78735_i, 0.0F, 1.0F, 0.0F);
         GlStateManager.func_179114_b(rm.field_78732_j, 1.0F, 0.0F, 0.0F);
         GlStateManager.func_179152_a(-0.02266667F, -0.02266667F, -0.02266667F);
         GlStateManager.func_179132_a(false);
         GlStateManager.func_179097_i();
         if (mode == BreakProgressModule.Mode.Circle) {
            this.text = (int)(100.0 * Material.clamp(this.progress, 0.0F, 1.0F)) + "%";
         }

         int n = mc.field_71466_p.func_78256_a(this.text) / -2;
         GlStateManager.func_179118_c();
         GlStateManager.func_179147_l();
         GlStateManager.func_179120_a(770, 771, 1, 0);
         if (mode == BreakProgressModule.Mode.Circle) {
            float opacity = (fadeIn.isToggled() ? 26.0F + 214.0F * Material.clamp(this.progress, 0.0F, 1.0F) : 240.0F) / 255.0F;
            this.circle.draw(0.0F, 0.0F, 32.0F, (int)this.circleStyle.getInput(), Material.clamp(this.progress, 0.0F, 1.0F), Theme.scheme().primary, opacity);
         }

         if (fadeIn.isToggled()) {
            int alpha = 26 + (int)(214.0F * this.progress);
            mc.field_71466_p.func_175065_a(this.text, n, -3.0F, RenderUtils.withAlpha(-1, alpha), true);
         } else {
            mc.field_71466_p.func_175065_a(this.text, n, -3.0F, RenderUtils.withAlpha(-1, 240), true);
         }

         GlStateManager.func_179084_k();
         GlStateManager.func_179141_d();
         GlStateManager.func_179126_j();
         GlStateManager.func_179132_a(true);
         GlStateManager.func_179131_c(1.0F, 1.0F, 1.0F, 1.0F);
         GlStateManager.func_179121_F();
      }
   }

   public enum Mode {
      Percentage,
      Seconds,
      Raw,
      Circle;
   }
}
