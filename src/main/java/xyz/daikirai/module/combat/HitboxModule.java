package xyz.daikirai.module.combat;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderGlobal;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityArmorStand;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Timer;
import net.minecraft.util.Vec3;
import net.minecraft.util.MovingObjectPosition.MovingObjectType;
import net.minecraftforge.client.event.MouseEvent;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.ReflectionHelper;
import org.lwjgl.opengl.GL11;
import xyz.daikirai.client.BotCheck;
import xyz.daikirai.client.Chat;
import xyz.daikirai.client.Friends;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.util.PacketUtils;
import xyz.daikirai.util.PlayerUtils;
import xyz.daikirai.util.WorldUtils;

public class HitboxModule extends Module {
   public static SliderSetting multiplier;
   public static ButtonSetting playersOnly;
   public static ButtonSetting showModifiedHitbox;
   public static ButtonSetting weaponOnly;
   public static EntityLivingBase target;
   public static boolean pending;

   public HitboxModule(int key) {
      super("Hitbox", Category.combat, key);
   }

   @Override
   public void link() {
      multiplier = (SliderSetting)ModuleManager.setting(this, "Multiplier");
      playersOnly = (ButtonSetting)ModuleManager.setting(this, "Players only");
      showModifiedHitbox = (ButtonSetting)ModuleManager.setting(this, "Show modified hitbox");
      weaponOnly = (ButtonSetting)ModuleManager.setting(this, "Weapon only");
   }

   @SubscribeEvent(priority = EventPriority.LOW)
   public void onMouse(MouseEvent e) {
      Minecraft mc = Minecraft.func_71410_x();
      if (e.buttonstate && e.button == 0 && Chat.inWorld() && !multiplier.isAtMin() && mc.field_71462_r == null && !PlayerUtils.isBlocking()) {
         if (mc.field_71476_x != null && mc.field_71476_x.field_72313_a != MovingObjectType.ENTITY) {
            if (!weaponOnly.enabled || PlayerUtils.holdingWeapon()) {
               EntityLivingBase e2 = this.pick();
               if (e2 != null) {
                  if (e2 instanceof EntityPlayer) {
                     if (Friends.isFriend(e2.func_70005_c_())) {
                        return;
                     }
                  } else if (playersOnly.enabled) {
                     return;
                  }

                  e.setCanceled(true);
                  target = e2;
                  pending = true;
               }
            }
         }
      }
   }

   @Override
   public void onPreUpdateAlways() {
      if (pending) {
         attackPending();
      }
   }

   private static void attackPending() {
      Minecraft mc = Minecraft.func_71410_x();
      pending = false;
      if (PacketUtils.noAttackPlaceOrDig() && target != null && mc.field_71441_e.func_73045_a(target.func_145782_y()) != null) {
         if (mc.field_71462_r == null && !PlayerUtils.isBlocking()) {
            PlayerUtils.attack(target, false);
         }
      }
   }

   @Override
   public void onDisable() {
      pending = false;
      target = null;
   }

   private void drawBox(Entity entity) {
      Minecraft mc = Minecraft.func_71410_x();

      Timer timer;
      try {
         timer = (Timer)ReflectionHelper.getPrivateValue(Minecraft.class, mc, new String[]{"timer", "field_71428_T"});
      } catch (Exception ex) {
         return;
      }

      if (timer != null) {
         float pt = timer.field_74281_c;
         RenderManager rm = mc.func_175598_ae();
         double x = entity.field_70142_S + (entity.field_70165_t - entity.field_70142_S) * pt - rm.field_78730_l;
         double y = entity.field_70137_T + (entity.field_70163_u - entity.field_70137_T) * pt - rm.field_78731_m;
         double z = entity.field_70136_U + (entity.field_70161_v - entity.field_70136_U) * pt - rm.field_78728_n;
         float f = (float)(entity.func_70111_Y() * multiplier.getInput());
         AxisAlignedBB bb = entity.func_174813_aQ().func_72314_b(f, f, f);
         AxisAlignedBB box = new AxisAlignedBB(
            bb.field_72340_a - entity.field_70165_t + x,
            bb.field_72338_b - entity.field_70163_u + y,
            bb.field_72339_c - entity.field_70161_v + z,
            bb.field_72336_d - entity.field_70165_t + x,
            bb.field_72337_e - entity.field_70163_u + y,
            bb.field_72334_f - entity.field_70161_v + z
         );
         GL11.glBlendFunc(770, 771);
         GL11.glEnable(3042);
         GL11.glDisable(3553);
         GL11.glDisable(2929);
         GL11.glDepthMask(false);
         GlStateManager.func_179131_c(1.0F, 1.0F, 1.0F, 1.0F);
         GL11.glEnable(2848);
         GL11.glLineWidth(2.0F);
         RenderGlobal.func_181561_a(box);
         GL11.glDisable(2848);
         GlStateManager.func_179131_c(1.0F, 1.0F, 1.0F, 1.0F);
         GL11.glEnable(3553);
         GL11.glEnable(2929);
         GL11.glDepthMask(true);
         GL11.glDisable(3042);
      }
   }

   @SubscribeEvent
   public void onRenderWorld(RenderWorldLastEvent e) {
      Minecraft mc = Minecraft.func_71410_x();
      if (showModifiedHitbox.enabled && Chat.inWorld()) {
         for (Entity entity : mc.field_71441_e.field_72996_f) {
            if (entity instanceof EntityLivingBase
               && entity != mc.field_71439_g
               && !(entity instanceof EntityArmorStand)
               && !entity.func_82150_aj()
               && ((EntityLivingBase)entity).field_70725_aQ == 0) {
               this.drawBox(entity);
            }
         }
      }
   }

   private EntityLivingBase pick() {
      Minecraft mc = Minecraft.func_71410_x();
      double d = PlayerUtils.attackReach();
      Vec3 eyes = mc.field_71439_g.func_174824_e(1.0F);
      Vec3 look = BotCheck.look(mc.field_71439_g.field_70177_z, mc.field_71439_g.field_70125_A);
      Vec3 end = eyes.func_72441_c(look.field_72450_a * d, look.field_72448_b * d, look.field_72449_c * d);

      for (Entity entity : mc.field_71441_e
         .func_72839_b(
            mc.func_175606_aa(),
            mc.func_175606_aa()
               .func_174813_aQ()
               .func_72321_a(look.field_72450_a * d, look.field_72448_b * d, look.field_72449_c * d)
               .func_72314_b(1.0, 1.0, 1.0)
         )) {
         if (entity instanceof EntityLivingBase && entity.func_70067_L() && ((EntityLivingBase)entity).field_70725_aQ == 0) {
            float f = (float)(entity.func_70111_Y() * multiplier.getInput());
            AxisAlignedBB box = entity.func_174813_aQ().func_72314_b(f, f, f);
            MovingObjectPosition mop = box.func_72327_a(eyes, end);
            if (mop != null && WorldUtils.clearLine(eyes, mop.field_72307_f)) {
               return (EntityLivingBase)entity;
            }
         }
      }

      return null;
   }
}
