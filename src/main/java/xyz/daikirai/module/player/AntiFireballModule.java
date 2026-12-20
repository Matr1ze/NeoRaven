package xyz.daikirai.module.player;

import java.util.HashSet;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.entity.projectile.EntityFireball;
import net.minecraft.entity.projectile.EntityLargeFireball;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemBow;
import net.minecraft.item.ItemEgg;
import net.minecraft.item.ItemEnderPearl;
import net.minecraft.item.ItemFireball;
import net.minecraft.item.ItemSnowball;
import net.minecraft.item.ItemStack;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import xyz.daikirai.client.Hypixel;
import xyz.daikirai.client.Overlay;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.util.PacketUtils;
import xyz.daikirai.util.PlayerUtils;
import xyz.daikirai.util.RotationUtils;

public class AntiFireballModule extends Module {
   public static AntiFireballModule instance;
   public static SliderSetting fov;
   public static SliderSetting range;
   public static ButtonSetting disableWhileFlying;
   public static ButtonSetting disableWhileScaffold;
   public static ButtonSetting rotateWithBlocks;
   public static ButtonSetting rotateWithProjectiles;
   public static ButtonSetting silentSwing;
   private final HashSet<Entity> fireballs = new HashSet<>();
   private double lastRange;
   private double rangeSq;
   private static int ticks;
   public static EntityFireball target;
   public static boolean pending;

   public AntiFireballModule(int key) {
      super("AntiFireball", Category.player, key);
      instance = this;
   }

   @Override
   public void link() {
      fov = (SliderSetting)ModuleManager.setting(this, "FOV");
      range = (SliderSetting)ModuleManager.setting(this, "Range");
      disableWhileFlying = (ButtonSetting)ModuleManager.setting(this, "Disable while flying");
      disableWhileScaffold = (ButtonSetting)ModuleManager.setting(this, "Disable while scaffold");
      rotateWithBlocks = (ButtonSetting)ModuleManager.setting(this, "Rotate with blocks");
      rotateWithProjectiles = (ButtonSetting)ModuleManager.setting(this, "Rotate with projectiles");
      silentSwing = (ButtonSetting)ModuleManager.setting(this, "Silent swing");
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
         if (!PlayerUtils.isBlocking() && !Overlay.screenOpen()) {
            PlayerUtils.attack(target, silentSwing.enabled);
         }
      }
   }

   @Override
   public void onUpdate() {
      Minecraft mc = Minecraft.func_71410_x();
      if (++ticks >= 1200) {
         ticks = 0;
         if (!this.fireballs.isEmpty()) {
            this.fireballs.removeIf(e -> mc.field_71441_e.func_73045_a(e.func_145782_y()) == null);
         }
      }

      if (!Overlay.screenOpen()
         && (!disableWhileFlying.enabled || !mc.field_71439_g.field_71075_bZ.field_75100_b)
         && (!disableWhileScaffold.enabled || !ScaffoldModule.active)) {
         target = this.find();
         if (target != null && mc.field_71439_g.field_70173_aa % 2 == 0) {
            pending = true;
         }
      } else {
         pending = false;
         target = null;
      }
   }

   @Override
   public void onDisable() {
      pending = false;
      ticks = 0;
      this.fireballs.clear();
      target = null;
   }

   private EntityFireball find() {
      Minecraft mc = Minecraft.func_71410_x();

      for (Entity e : mc.field_71441_e.field_72996_f) {
         if (e instanceof EntityLargeFireball && this.fireballs.contains(e) && !(mc.field_71439_g.func_70068_e(e) > this.rangeSq)) {
            float f = (float)fov.getInput();
            if (f == 360.0F || PlayerUtils.inFov(f, e)) {
               return (EntityFireball)e;
            }
         }
      }

      return null;
   }

   @Override
   public void guiUpdate() {
      if (this.lastRange != range.getInput()) {
         this.lastRange = range.getInput();
         this.rangeSq = this.lastRange * this.lastRange;
      }
   }

   @SubscribeEvent
   public void onJoin(EntityJoinWorldEvent e) {
      Minecraft mc = Minecraft.func_71410_x();
      if (e.entity == mc.field_71439_g) {
         this.fireballs.clear();
      } else if (Hypixel.state != Hypixel.State.LOBBY && e.entity instanceof EntityLargeFireball && mc.field_71439_g.func_70068_e(e.entity) > 20.0) {
         this.fireballs.add(e.entity);
      }
   }

   @Override
   public float[] getRotations(float lastYaw, float lastPitch) {
      Minecraft mc = Minecraft.func_71410_x();
      if (target == null) {
         return null;
      }

      ItemStack s = mc.field_71439_g.func_70694_bm();
      if (s != null) {
         if (!rotateWithBlocks.enabled && s.func_77973_b() instanceof ItemBlock) {
            return null;
         }

         if (!rotateWithProjectiles.enabled
            && (
               s.func_77973_b() instanceof ItemSnowball
                  || s.func_77973_b() instanceof ItemEgg
                  || s.func_77973_b() instanceof ItemEnderPearl
                  || s.func_77973_b() instanceof ItemFireball
                  || s.func_77973_b() instanceof ItemBow
            )) {
            return null;
         }
      }

      return RotationUtils.toEntityFixed(target, lastYaw, lastPitch);
   }
}
