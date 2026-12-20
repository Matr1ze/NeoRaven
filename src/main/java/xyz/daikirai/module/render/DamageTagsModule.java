package xyz.daikirai.module.render;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.EntityGolem;
import net.minecraft.entity.monster.EntityMob;
import net.minecraft.entity.monster.EntitySlime;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import xyz.daikirai.client.BotCheck;
import xyz.daikirai.client.Chat;
import xyz.daikirai.client.Hypixel;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.SettingsModule;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.util.RenderUtils;
import xyz.daikirai.util.Strings;
import xyz.daikirai.util.Theme;

public class DamageTagsModule extends Module {
   private static final Random RANDOM = new Random();
   public static SliderSetting length;
   public static SliderSetting scale;
   public static SliderSetting themeSetting;
   public static ButtonSetting showHeal;
   public static ButtonSetting showHurt;
   public static ButtonSetting showInvis;
   public static ButtonSetting showMobs;
   public static ButtonSetting traditionalHealthColor;
   public static Theme theme = Theme.DEFAULT;
   private long lifetime = 1000L;
   private final long fadeTime = 200L;
   private final Map<Integer, Float> lastHealth = new HashMap<>();
   private final List<DamageTagsModule.Tag> tags = new ArrayList<>();

   public DamageTagsModule(int key) {
      super("Damage Tags", Category.render, key);
   }

   @Override
   public void link() {
      length = (SliderSetting)ModuleManager.setting(this, "Length");
      scale = (SliderSetting)ModuleManager.setting(this, "Scale");
      themeSetting = (SliderSetting)ModuleManager.setting(this, "Theme");
      showHeal = (ButtonSetting)ModuleManager.setting(this, "Show heal");
      showHurt = (ButtonSetting)ModuleManager.setting(this, "Show hurt");
      showInvis = (ButtonSetting)ModuleManager.setting(this, "Show invis");
      showMobs = (ButtonSetting)ModuleManager.setting(this, "Show mobs");
      traditionalHealthColor = (ButtonSetting)ModuleManager.setting(this, "Traditional health color");
   }

   @SubscribeEvent(priority = EventPriority.LOW)
   public void onRenderWorld(RenderWorldLastEvent e) {
      if (Chat.inWorld()) {
         long now = System.currentTimeMillis();

         for (DamageTagsModule.Tag t : this.tags) {
            if (t.visible()) {
               long age = now - t.createdAt;
               if (age >= 0L && age <= this.lifetime) {
                  double p = Math.max(0.0, Math.min(1.0, (double)age / this.lifetime));
                  double rise = t.rise * (1.0 - Math.pow(1.0 - p, 2.0));
                  RenderManager rm = mc.func_175598_ae();
                  double dx = t.x - rm.field_78730_l;
                  double dy = t.y + rise - rm.field_78731_m;
                  double dz = t.z - rm.field_78728_n;
                  int alpha = 255;
                  long fadeStart = this.lifetime - 200L;
                  if (age > fadeStart && 200L > 0L) {
                     double d9 = Math.max(0.0, Math.min(1.0, (age - fadeStart) / 200.0));
                     alpha = (int)(255.0 * (1.0 - d9));
                  }

                  if (alpha > 4) {
                     float sc = (float)scale.getInput();
                     GlStateManager.func_179094_E();
                     GlStateManager.func_179109_b((float)dx, (float)dy, (float)dz);
                     GlStateManager.func_179114_b(-rm.field_78735_i, 0.0F, 1.0F, 0.0F);
                     GlStateManager.func_179114_b(rm.field_78732_j, 1.0F, 0.0F, 0.0F);
                     float f2 = -0.02266667F * sc;
                     GlStateManager.func_179152_a(f2, f2, f2);
                     GlStateManager.func_179132_a(false);
                     GlStateManager.func_179097_i();
                     GlStateManager.func_179147_l();
                     GlStateManager.func_179120_a(770, 771, 1, 0);
                     int x = mc.field_71466_p.func_78256_a(t.text) / -2;
                     int color = t.color() & 16777215 | alpha << 24;
                     mc.field_71466_p.func_175065_a(t.text, x, -3.0F, color, true);
                     GlStateManager.func_179084_k();
                     GlStateManager.func_179126_j();
                     GlStateManager.func_179132_a(true);
                     RenderUtils.resetColor();
                     GlStateManager.func_179121_F();
                  }
               }
            }
         }
      }
   }

   @SubscribeEvent
   public void onJoin(EntityJoinWorldEvent e) {
      if (e.entity == mc.field_71439_g) {
         this.onDisable();
      }
   }

   @Override
   public void onDisable() {
      this.lastHealth.clear();
      this.tags.clear();
   }

   @Override
   public void onUpdate() {
      long now = System.currentTimeMillis();

      for (Entity entity : mc.field_71441_e.field_72996_f) {
         if (entity instanceof EntityLivingBase) {
            EntityLivingBase e = (EntityLivingBase)entity;
            if (e != mc.field_71439_g
               && (showInvis.isToggled() || !e.func_82150_aj())
               && !BotCheck.aboveSpawn(e)
               && !(mc.field_71439_g.func_70068_e(e) > 2500.0)
               && (e instanceof EntityPlayer ? !BotCheck.isBot(e) : showMobs.isToggled() && isMob(e) && !Hypixel.sameTeam(e))) {
               float hp = e.func_110143_aJ() + e.func_110139_bj();
               float last = this.lastHealth.getOrDefault(e.func_145782_y(), hp);
               if (hp != last) {
                  float delta = hp - last;
                  this.tags
                     .add(
                        new DamageTagsModule.Tag(
                           delta, e.field_70165_t, e.field_70163_u + e.func_70047_e(), e.field_70161_v, delta < 0.0F && e.field_70725_aQ != 0, now
                        )
                     );
               }

               if (e.field_70725_aQ <= 0) {
                  this.lastHealth.put(e.func_145782_y(), hp);
               } else {
                  this.lastHealth.remove(e.func_145782_y());
               }
            }
         }
      }

      if (!this.tags.isEmpty()) {
         this.tags.removeIf(t -> now - t.createdAt > this.lifetime);
      }
   }

   public static boolean isMob(Entity e) {
      return e instanceof EntityMob || e instanceof EntityGolem || e instanceof EntitySlime;
   }

   @Override
   public void guiUpdate() {
      this.lifetime = (long)(length.getInput() * 1000.0);
      theme = Theme.values()[(int)themeSetting.getInput()];
   }

   private static double range(double d, double d2) {
      return d + (d2 - d) * Math.random();
   }

   private static int sign() {
      return RANDOM.nextBoolean() ? 1 : -1;
   }

   private static final class Tag {
      final long createdAt;
      final boolean fatal;
      final String text;
      final double rise;
      final double delta;
      final double x;
      final double y;
      final double z;

      Tag(double d, double x, double y, double z, boolean fatal, long now) {
         this.delta = d;
         double spread = 1.0;
         double ox = DamageTagsModule.sign() * DamageTagsModule.range(0.15, 0.65) * spread;
         double oy = -DamageTagsModule.range(0.1, 0.45);
         double oz = DamageTagsModule.sign() * DamageTagsModule.range(0.15, 0.65) * spread;
         this.x = x + ox;
         this.y = y + oy;
         this.z = z + oz;
         this.fatal = fatal;
         this.createdAt = now;
         this.rise = DamageTagsModule.range(0.35, 0.7);
         if (SettingsModule.healthAsHearts.isToggled()) {
            d /= 2.0;
         }

         StringBuilder sb = new StringBuilder();
         sb.append(SliderSetting.formatNumber(Strings.round(Math.abs(d), 1)));
         if (SettingsModule.heartSymbol.isToggled()) {
            Strings.heart(sb);
         }

         this.text = sb.toString();
      }

      boolean visible() {
         return (this.delta > 0.0 ? DamageTagsModule.showHeal : DamageTagsModule.showHurt).isToggled();
      }

      int color() {
         if (DamageTagsModule.traditionalHealthColor.isToggled()) {
            if (this.delta > 0.0) {
               return -14221530;
            } else if (this.delta < -6.0 || this.fatal) {
               return -55770;
            } else {
               return this.delta < -3.0 ? -12250 : -218;
            }
         } else {
            return DamageTagsModule.theme.getRGB(0.0);
         }
      }
   }
}
