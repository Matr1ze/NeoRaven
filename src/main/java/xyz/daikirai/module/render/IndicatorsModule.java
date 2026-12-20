package xyz.daikirai.module.render;

import java.awt.Color;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.block.Block;
import net.minecraft.block.BlockAir;
import net.minecraft.block.BlockFire;
import net.minecraft.block.BlockLiquid;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityEnderPearl;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.entity.projectile.EntityLargeFireball;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.MathHelper;
import net.minecraft.util.Vec3;
import net.minecraft.util.BlockPos.MutableBlockPos;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.ReflectionHelper;
import org.lwjgl.opengl.GL11;
import xyz.daikirai.client.BotCheck;
import xyz.daikirai.client.Chat;
import xyz.daikirai.client.Friends;
import xyz.daikirai.client.Hypixel;
import xyz.daikirai.client.Overlay;
import xyz.daikirai.gui.onyx.material.Theme;
import xyz.daikirai.gui.onyx.render.Blur;
import xyz.daikirai.gui.onyx.render.HudBlur;
import xyz.daikirai.gui.onyx.render.HudTransition;
import xyz.daikirai.gui.onyx.render.UI;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.ClickGuiModule;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.util.PlayerUtils;
import xyz.daikirai.util.Render3D;
import xyz.daikirai.util.RenderUtils;

public class IndicatorsModule extends Module {
   private final UI backdrop = new UI();
   public static ButtonSetting renderArrows;
   public static ButtonSetting renderEnderPearls;
   public static ButtonSetting renderFireballs;
   public static ButtonSetting itemColors;
   public static ButtonSetting renderItem;
   public static ButtonSetting renderOnlyThreats;
   public static SliderSetting arrowSetting;
   public static SliderSetting circleRadius;
   public static IndicatorsModule.Arrow arrow = IndicatorsModule.Arrow.Caret;
   private final List<Entity> tracked = new ArrayList<>();
   private final long throwGrace = 400L;
   private final double threatDistSq = Math.pow(7.0, 2.0);
   private final long ownDistSq = 8L;
   private final Field inGround = ReflectionHelper.findField(EntityArrow.class, new String[]{"inGround", "field_70254_i"});
   private final HudTransition transition = new HudTransition();

   public IndicatorsModule(int key) {
      super("Indicators", Category.render, key);
   }

   @Override
   public void link() {
      renderArrows = (ButtonSetting)ModuleManager.setting(this, "Render arrows");
      renderEnderPearls = (ButtonSetting)ModuleManager.setting(this, "Render ender pearls");
      renderFireballs = (ButtonSetting)ModuleManager.setting(this, "Render fireballs");
      arrowSetting = (SliderSetting)ModuleManager.setting(this, "Arrow");
      circleRadius = (SliderSetting)ModuleManager.setting(this, "Circle radius");
      itemColors = (ButtonSetting)ModuleManager.setting(this, "Item colors");
      renderItem = (ButtonSetting)ModuleManager.setting(this, "Render item");
      renderOnlyThreats = (ButtonSetting)ModuleManager.setting(this, "Render only threats");
   }

   @Override
   public void guiUpdate() {
      arrow = IndicatorsModule.Arrow.values()[(int)arrowSetting.getInput()];
   }

   private void render(Entity entity, IndicatorsModule.Kind kind, float pt) {
      if (this.shouldRender(entity, kind)) {
         int n = itemColors.isToggled() && kind.color != null ? kind.color.getRGB() : -1;
         double x = entity.field_70142_S + (entity.field_70165_t - entity.field_70142_S) * pt;
         double y = entity.field_70131_O / 2.0F + entity.field_70137_T + (entity.field_70163_u - entity.field_70137_T) * pt;
         double z = entity.field_70136_U + (entity.field_70161_v - entity.field_70136_U) * pt;
         ScaledResolution sr = new ScaledResolution(mc);
         Vec3 vec3 = Render3D.project(x, y, z, sr.func_78325_e(), pt);
         if (vec3 != null) {
            double dx = vec3.field_72450_a - sr.func_78326_a() / 2.0;
            double dy = vec3.field_72448_b - sr.func_78328_b() / 2.0;
            boolean inFront = vec3.field_72449_c < 1.0003684;
            if (!inFront) {
               dx *= -1.0;
               dy *= -1.0;
            }

            double angle = Math.atan2(dx, dy);
            double rot = Math.atan2(dy, dx) * (float) (180.0 / Math.PI) + 90.0;
            double dist = Math.hypot(dx, dy);
            double r = circleRadius.getInput();
            if (renderItem.isToggled()) {
               r += 20.0;
            }

            if (!inFront || !(dist < r + 15.0)) {
               double cx = sr.func_78326_a() / 2.0;
               double cy = sr.func_78328_b() / 2.0;
               double sin = Math.sin(angle);
               double cos = Math.cos(angle);
               double px = cx + r * sin;
               double py = cy + r * cos;
               GlStateManager.func_179094_E();
               GlStateManager.func_179137_b(px, py, 0.0);
               GlStateManager.func_179114_b((float)rot, 0.0F, 0.0F, 1.0F);
               GlStateManager.func_179152_a(1.0F, 1.0F, 1.0F);
               if (arrow == IndicatorsModule.Arrow.Caret) {
                  if (n == -1) {
                     GlStateManager.func_179131_c(1.0F, 1.0F, 1.0F, 1.0F);
                  } else {
                     GlStateManager.func_179124_c(kind.color.getRed() / 255.0F, kind.color.getGreen() / 255.0F, kind.color.getBlue() / 255.0F);
                  }

                  GL11.glEnable(3042);
                  GL11.glDisable(3553);
                  GL11.glBlendFunc(770, 771);
                  GL11.glEnable(2848);
                  double a = 0.61086524F;
                  double len = 9.0;
                  double off = 5.0;
                  GL11.glLineWidth(3.0F);
                  GL11.glBegin(3);
                  GL11.glVertex2d(Math.sin(-a) * len, Math.cos(-a) * len - off);
                  GL11.glVertex2d(0.0, -off);
                  GL11.glVertex2d(Math.sin(a) * len, Math.cos(a) * len - off);
                  GL11.glEnd();
                  GL11.glEnable(3553);
                  GL11.glDisable(3042);
                  GL11.glDisable(2848);
                  if (n != -1) {
                     RenderUtils.resetColor();
                  }
               } else if (arrow == IndicatorsModule.Arrow.Greater_than) {
                  GlStateManager.func_179114_b(-90.0F, 0.0F, 0.0F, 1.0F);
                  GlStateManager.func_179139_a(1.5, 1.5, 1.5);
                  mc.field_71466_p.func_175065_a(">", -2.0F, -4.0F, n, false);
                  if (n != -1) {
                     RenderUtils.resetColor();
                  }
               } else if (arrow == IndicatorsModule.Arrow.Triangle) {
                  Render3D.circle(0.0, 0.0, 5.0, 3, n);
               }

               GlStateManager.func_179121_F();
               px = cx + (r - 13.0) * sin;
               py = cy + (r - 13.0) * cos;
               GlStateManager.func_179094_E();
               GlStateManager.func_179137_b(px, py, 0.0);
               GlStateManager.func_179139_a(0.8, 0.8, 0.8);
               String s = (int)mc.field_71439_g.func_70032_d(entity) + "m";
               float labelWidth = mc.field_71466_p.func_78256_a(s);
               if (HudBlur.texture() > 0 || Theme.hudDispersion() && this.backdrop.dispersionReady()) {
                  this.backdrop.begin();

                  try {
                     this.backdrop.hudDispersion(-labelWidth / 2.0F - 3.0F, -6.0F, labelWidth + 6.0F, 13.0F, 5.0F, -585689314);
                  } finally {
                     this.backdrop.end();
                  }
               }

               mc.field_71466_p.func_175065_a(s, -labelWidth / 2.0F, -4.0F, -1, true);
               GlStateManager.func_179121_F();
               if (renderItem.isToggled()) {
                  GlStateManager.func_179094_E();
                  if (kind == IndicatorsModule.Kind.Arrow) {
                     px = cx + (r - 26.0) * sin;
                     py = cy + (r - 26.0) * cos;
                     GlStateManager.func_179137_b(px, py, 0.0);
                     GlStateManager.func_179152_a(1.0F, 1.0F, 1.0F);
                     GlStateManager.func_179114_b((float)rot - 45.0F, 0.0F, 0.0F, 1.0F);
                     mc.func_175599_af().func_175042_a(kind.item, -12, -4);
                  } else {
                     px = cx + (r - 29.0) * sin;
                     py = cy + (r - 29.0) * cos;
                     GlStateManager.func_179137_b(px, py, 0.0);
                     GlStateManager.func_179152_a(1.0F, 1.0F, 1.0F);
                     mc.func_175599_af().func_175042_a(kind.item, -8, -9);
                  }

                  GlStateManager.func_179121_F();
               }
            }
         }
      }
   }

   @SubscribeEvent
   public void onJoin(EntityJoinWorldEvent e) {
      if (e.world.field_72995_K) {
         if (e.entity == mc.field_71439_g) {
            this.tracked.clear();
         } else if (Chat.inWorld()) {
            if (e.entity instanceof EntityArrow) {
               if (renderArrows.isToggled() && mc.field_71439_g.func_70068_e(e.entity) > this.threatDistSq && !this.tracked.contains(e.entity)) {
                  this.tracked.add(e.entity);
               }
            } else if (e.entity instanceof EntityEnderPearl) {
               if (renderEnderPearls.isToggled()
                  && (since(PlayerUtils.lastPearl) > 400L || mc.field_71439_g.func_70068_e(e.entity) > 8.0)
                  && !this.tracked.contains(e.entity)) {
                  this.tracked.add(e.entity);
               }
            } else if (e.entity instanceof EntityLargeFireball
               && renderFireballs.isToggled()
               && (since(PlayerUtils.lastFireball) > 400L || mc.field_71439_g.func_70068_e(e.entity) > 8.0)
               && !this.tracked.contains(e.entity)) {
               this.tracked.add(e.entity);
            }
         }
      }
   }

   private static long since(long t) {
      return Math.abs(System.currentTimeMillis() - t);
   }

   private boolean shouldRender(Entity entity, IndicatorsModule.Kind kind) {
      if (renderOnlyThreats.isToggled() && kind == IndicatorsModule.Kind.Fireball) {
         double range = 200.0;
         double step = 0.5;
         double x = entity.field_70165_t;
         double y = entity.field_70163_u;
         double z = entity.field_70161_v;
         double mx = x - entity.field_70142_S;
         double my = y - entity.field_70137_T;
         double mz = z - entity.field_70136_U;
         if (mx != 0.0 || my != 0.0 || mz != 0.0) {
            MutableBlockPos pos = new MutableBlockPos();

            for (int i = 0; i < range / step; i++) {
               double d = mc.field_71439_g.func_70092_e(x, y, z);
               if (d <= this.threatDistSq) {
                  return true;
               }

               pos.func_181079_c(MathHelper.func_76128_c(x), MathHelper.func_76128_c(y), MathHelper.func_76128_c(z));
               Block block = mc.field_71441_e.func_180495_p(pos).func_177230_c();
               if (!(block instanceof BlockAir) && !(block instanceof BlockLiquid) && !(block instanceof BlockFire)) {
                  break;
               }

               x += mx * step;
               y += my * step;
               z += mz * step;
            }
         }

         return false;
      } else {
         if (kind == IndicatorsModule.Kind.Player) {
            EntityPlayer p = (EntityPlayer)entity;
            if (Friends.isFriend(p.func_70005_c_())) {
               return false;
            }

            if (BotCheck.aboveSpawn(entity) || BotCheck.isBot(entity, false)) {
               return false;
            }

            if (Hypixel.sameTeam(p)) {
               return false;
            }
         }

         return true;
      }
   }

   public static void renderHud(float partialTicks) {
      Module module = ModuleManager.get("Indicators");
      if (module instanceof IndicatorsModule && Chat.inWorld() && (!Overlay.screenOpen() || WatermarkModule.replacesChestScreen())) {
         IndicatorsModule hud = (IndicatorsModule)module;
         hud.transition.render(hud.isEnabled() && !hud.tracked.isEmpty(), () -> hud.drawIndicators(partialTicks));
         if (!hud.isEnabled() && hud.transition.reveal() <= 0.0F) {
            hud.tracked.clear();
         }
      }
   }

   private void drawIndicators(float partialTicks) {
      ClickGuiModule.sync();
      if (Theme.hudDispersion() && !this.tracked.isEmpty()) {
         Blur.prepare();
      }

      for (Entity entity : this.tracked) {
         IndicatorsModule.Kind kind = null;
         if (entity instanceof EntityArrow) {
            try {
               if (!this.inGround.getBoolean(entity)) {
                  kind = IndicatorsModule.Kind.Arrow;
               }
            } catch (IllegalAccessException var6) {
            }
         } else if (entity instanceof EntityEnderPearl) {
            kind = IndicatorsModule.Kind.Ender_pearl;
         } else if (entity instanceof EntityLargeFireball) {
            kind = IndicatorsModule.Kind.Fireball;
         }

         if (kind != null) {
            this.render(entity, kind, partialTicks);
         }
      }
   }

   @Override
   public void onUpdate() {
      if (!this.tracked.isEmpty()) {
         this.tracked.removeIf(en -> en == null || mc.field_71441_e.func_73045_a(en.func_145782_y()) == null);
      }
   }

   public enum Arrow {
      Caret,
      Greater_than,
      Triangle;
   }

   public enum Kind {
      Arrow(Items.field_151032_g, null),
      Fireball(Items.field_151059_bz, new Color(255, 150, 0, 255)),
      Ender_pearl(Items.field_151079_bi, new Color(210, 0, 255, 255)),
      Player(null, null);

      public final ItemStack item;
      public final Color color;

      Kind(Item item, Color color) {
         this.item = item == null ? null : new ItemStack(item);
         this.color = color;
      }
   }
}
