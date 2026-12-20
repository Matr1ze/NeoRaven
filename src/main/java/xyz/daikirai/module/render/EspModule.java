package xyz.daikirai.module.render;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.EntityMob;
import net.minecraft.entity.passive.EntityAnimal;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.AxisAlignedBB;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import org.lwjgl.opengl.GL11;
import xyz.daikirai.gui.onyx.material.Theme;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.ColorSetting;
import xyz.daikirai.module.setting.Setting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.util.Render3D;

public final class EspModule extends Module {
   private static final Minecraft mc = Minecraft.func_71410_x();
   public static EspModule instance;
   public static ButtonSetting boxes;
   public static ButtonSetting shape;
   public static ButtonSetting boxStyle;
   public static SliderSetting fillOpacity;
   public static SliderSetting lineWidth;
   public static ButtonSetting glow;
   public static SliderSetting glowWidth;
   public static SliderSetting glowOpacity;
   public static ButtonSetting skeleton;
   public static SliderSetting skeletonWidth;
   public static ButtonSetting players;
   public static ButtonSetting mobs;
   public static ButtonSetting animals;
   public static ButtonSetting self;
   public static ColorSetting color;

   public EspModule(int key) {
      super("ESP", Category.render, key);
      instance = this;
   }

   @Override
   public void link() {
      boxes = (ButtonSetting)ModuleManager.setting(this, "Boxes");
      shape = (ButtonSetting)ModuleManager.setting(this, "Shape 3D");
      boxStyle = (ButtonSetting)ModuleManager.setting(this, "Filled");
      fillOpacity = (SliderSetting)ModuleManager.setting(this, "Fill opacity");
      lineWidth = (SliderSetting)ModuleManager.setting(this, "Line width");
      glow = (ButtonSetting)ModuleManager.setting(this, "Glow");
      glowWidth = (SliderSetting)ModuleManager.setting(this, "Glow width");
      glowOpacity = (SliderSetting)ModuleManager.setting(this, "Glow opacity");
      skeleton = (ButtonSetting)ModuleManager.setting(this, "Skeleton");
      skeletonWidth = (SliderSetting)ModuleManager.setting(this, "Skeleton width");
      players = (ButtonSetting)ModuleManager.setting(this, "Players");
      mobs = (ButtonSetting)ModuleManager.setting(this, "Mobs");
      animals = (ButtonSetting)ModuleManager.setting(this, "Animals");
      self = (ButtonSetting)ModuleManager.setting(this, "Self box");
      color = (ColorSetting)ModuleManager.setting(this, "Color");

      for (Setting setting : new Setting[]{boxes, shape, boxStyle, fillOpacity, lineWidth}) {
         setting.describeInOnyx("Boxes", null, Setting.OnyxControl.DEFAULT);
      }

      for (Setting setting : new Setting[]{glow, glowWidth, glowOpacity}) {
         setting.describeInOnyx("Glow", null, Setting.OnyxControl.DEFAULT);
      }

      for (Setting setting : new Setting[]{skeleton, skeletonWidth}) {
         setting.describeInOnyx("Skeleton", null, Setting.OnyxControl.DEFAULT);
      }

      for (Setting setting : new Setting[]{players, mobs, animals, self}) {
         setting.describeInOnyx("Targets", null, Setting.OnyxControl.CHIP);
      }

      color.describeInOnyx("Targets", null, Setting.OnyxControl.DEFAULT);
   }

   @Override
   public String getInfo() {
      int parts = 0;
      if (boxes != null && boxes.isToggled()) {
         parts++;
      }

      if (glow != null && glow.isToggled()) {
         parts++;
      }

      if (skeleton != null && skeleton.isToggled()) {
         parts++;
      }

      return parts == 0 ? null : parts + " on";
   }

   @SubscribeEvent
   public void onRenderWorld(RenderWorldLastEvent event) {
      if (this.isEnabled() && mc.field_71439_g != null && mc.field_71441_e != null) {
         RenderManager manager = mc.func_175598_ae();
         double tickRemainder = 1.0 - event.partialTicks;
         int rgb = color == null ? Theme.scheme().primary : color.color();
         float fill = fillOpacity == null ? 0.18F : (float)(fillOpacity.getInput() / 100.0);
         float width = lineWidth == null ? 1.5F : (float)lineWidth.getInput();

         for (Object object : mc.field_71441_e.field_72996_f) {
            if (object instanceof EntityLivingBase) {
               EntityLivingBase entity = (EntityLivingBase)object;
               if (this.accepted(entity)) {
                  AxisAlignedBB relative = entity.func_174813_aQ()
                     .func_72317_d(
                        (entity.field_70142_S - entity.field_70165_t) * tickRemainder - manager.field_78730_l,
                        (entity.field_70137_T - entity.field_70163_u) * tickRemainder - manager.field_78731_m,
                        (entity.field_70136_U - entity.field_70161_v) * tickRemainder - manager.field_78728_n
                     );
                  this.drawTarget(entity, relative, rgb, fill, width);
               }
            }
         }
      }
   }

   public void preview(EntityLivingBase actor) {
      this.drawTarget(actor, actor.func_174813_aQ(), color.color(), (float)fillOpacity.getInput() / 100.0F, (float)lineWidth.getInput());
   }

   private void drawTarget(EntityLivingBase entity, AxisAlignedBB box, int rgb, float fill, float width) {
      if (boxes != null && boxes.isToggled()) {
         this.drawBoxes(box, rgb, fill, width);
      }

      if (glow != null && glow.isToggled()) {
         this.drawGlow(box, rgb);
      }

      if (skeleton != null && skeleton.isToggled()) {
         this.drawSkeleton(entity, box.field_72340_a, box.field_72338_b, box.field_72339_c, box.field_72336_d, box.field_72337_e, box.field_72334_f, rgb);
      }
   }

   private void drawBoxes(AxisAlignedBB box, int rgb, float fill, float width) {
      boolean filled = boxStyle != null && boxStyle.isToggled();
      boolean threeD = shape == null || shape.isToggled();
      if (filled && threeD) {
         Render3D.filledBox(box, (rgb >> 16 & 0xFF) / 255.0F, (rgb >> 8 & 0xFF) / 255.0F, (rgb & 0xFF) / 255.0F, fill);
      }

      GlStateManager.func_179090_x();
      GlStateManager.func_179147_l();
      GlStateManager.func_179120_a(770, 771, 1, 0);
      GlStateManager.func_179097_i();
      GlStateManager.func_179132_a(false);
      GL11.glLineWidth(width);
      GL11.glColor4f((rgb >> 16 & 0xFF) / 255.0F, (rgb >> 8 & 0xFF) / 255.0F, (rgb & 0xFF) / 255.0F, 0.95F);
      GL11.glBegin(1);
      if (threeD) {
         edges(box);
      } else {
         GL11.glVertex3d(box.field_72340_a, box.field_72338_b, box.field_72339_c);
         GL11.glVertex3d(box.field_72336_d, box.field_72338_b, box.field_72339_c);
         GL11.glVertex3d(box.field_72336_d, box.field_72338_b, box.field_72339_c);
         GL11.glVertex3d(box.field_72336_d, box.field_72338_b, box.field_72334_f);
         GL11.glVertex3d(box.field_72336_d, box.field_72338_b, box.field_72334_f);
         GL11.glVertex3d(box.field_72340_a, box.field_72338_b, box.field_72334_f);
         GL11.glVertex3d(box.field_72340_a, box.field_72338_b, box.field_72334_f);
         GL11.glVertex3d(box.field_72340_a, box.field_72338_b, box.field_72339_c);
      }

      GL11.glEnd();
      GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
      GL11.glLineWidth(1.0F);
      GlStateManager.func_179132_a(true);
      GlStateManager.func_179126_j();
      GlStateManager.func_179084_k();
      GlStateManager.func_179098_w();
   }

   private void drawGlow(AxisAlignedBB box, int rgb) {
      float width = glowWidth == null ? 1.2F : (float)(glowWidth.getInput() * 0.01);
      float base = glowOpacity == null ? 0.35F : (float)(glowOpacity.getInput() / 100.0);

      for (int i = 3; i >= 1; i--) {
         double grow = width * i;
         AxisAlignedBB shell = box.func_72314_b(grow, grow, grow);
         Render3D.filledBox(shell, (rgb >> 16 & 0xFF) / 255.0F, (rgb >> 8 & 0xFF) / 255.0F, (rgb & 0xFF) / 255.0F, base / (i * 2.2F));
      }
   }

   private void drawSkeleton(EntityLivingBase entity, double minX, double minY, double minZ, double maxX, double maxY, double maxZ, int rgb) {
      double cx = (minX + maxX) / 2.0;
      double cz = (minZ + maxZ) / 2.0;
      double head = maxY - 0.15;
      double neck = minY + 1.35;
      double chest = minY + 1.1;
      double pelvis = minY + 0.72;
      double shoulder = 0.32;
      double yaw = Math.toRadians(entity.field_70761_aq);
      double sideX = Math.cos(yaw) * shoulder;
      double sideZ = Math.sin(yaw) * shoulder;
      GlStateManager.func_179090_x();
      GlStateManager.func_179147_l();
      GlStateManager.func_179120_a(770, 771, 1, 0);
      GlStateManager.func_179097_i();
      GlStateManager.func_179132_a(false);
      GL11.glLineWidth(skeletonWidth == null ? 1.4F : (float)skeletonWidth.getInput());
      GL11.glColor4f((rgb >> 16 & 0xFF) / 255.0F, (rgb >> 8 & 0xFF) / 255.0F, (rgb & 0xFF) / 255.0F, 0.9F);
      GL11.glBegin(1);
      line(cx, head, cz, cx, neck, cz);
      line(cx, neck, cz, cx, pelvis, cz);
      line(cx - sideX, chest, cz - sideZ, cx + sideX, chest, cz + sideZ);
      line(cx - sideX, chest, cz - sideZ, cx - sideX * 1.6, pelvis + 0.15, cz - sideZ * 1.6);
      line(cx + sideX, chest, cz + sideZ, cx + sideX * 1.6, pelvis + 0.15, cz + sideZ * 1.6);
      line(cx - sideX * 0.5, pelvis, cz - sideZ * 0.5, cx - sideX * 0.7, minY, cz - sideZ * 0.7);
      line(cx + sideX * 0.5, pelvis, cz + sideZ * 0.5, cx + sideX * 0.7, minY, cz + sideZ * 0.7);
      GL11.glEnd();
      GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
      GL11.glLineWidth(1.0F);
      GlStateManager.func_179132_a(true);
      GlStateManager.func_179126_j();
      GlStateManager.func_179084_k();
      GlStateManager.func_179098_w();
   }

   private static void edges(AxisAlignedBB b) {
      line(b.field_72340_a, b.field_72338_b, b.field_72339_c, b.field_72336_d, b.field_72338_b, b.field_72339_c);
      line(b.field_72336_d, b.field_72338_b, b.field_72339_c, b.field_72336_d, b.field_72338_b, b.field_72334_f);
      line(b.field_72336_d, b.field_72338_b, b.field_72334_f, b.field_72340_a, b.field_72338_b, b.field_72334_f);
      line(b.field_72340_a, b.field_72338_b, b.field_72334_f, b.field_72340_a, b.field_72338_b, b.field_72339_c);
      line(b.field_72340_a, b.field_72337_e, b.field_72339_c, b.field_72336_d, b.field_72337_e, b.field_72339_c);
      line(b.field_72336_d, b.field_72337_e, b.field_72339_c, b.field_72336_d, b.field_72337_e, b.field_72334_f);
      line(b.field_72336_d, b.field_72337_e, b.field_72334_f, b.field_72340_a, b.field_72337_e, b.field_72334_f);
      line(b.field_72340_a, b.field_72337_e, b.field_72334_f, b.field_72340_a, b.field_72337_e, b.field_72339_c);
      line(b.field_72340_a, b.field_72338_b, b.field_72339_c, b.field_72340_a, b.field_72337_e, b.field_72339_c);
      line(b.field_72336_d, b.field_72338_b, b.field_72339_c, b.field_72336_d, b.field_72337_e, b.field_72339_c);
      line(b.field_72336_d, b.field_72338_b, b.field_72334_f, b.field_72336_d, b.field_72337_e, b.field_72334_f);
      line(b.field_72340_a, b.field_72338_b, b.field_72334_f, b.field_72340_a, b.field_72337_e, b.field_72334_f);
   }

   private static void line(double x1, double y1, double z1, double x2, double y2, double z2) {
      GL11.glVertex3d(x1, y1, z1);
      GL11.glVertex3d(x2, y2, z2);
   }

   private boolean accepted(Entity entity) {
      if (entity == mc.field_71439_g) {
         return self != null && Render3D.showSelf(self);
      } else if (!(entity instanceof EntityLivingBase) || entity.field_70128_L) {
         return false;
      } else if (entity instanceof EntityPlayer) {
         return players != null && players.isToggled();
      } else if (entity instanceof EntityMob) {
         return mobs != null && mobs.isToggled();
      } else {
         return !(entity instanceof EntityAnimal) ? false : animals != null && animals.isToggled();
      }
   }
}
