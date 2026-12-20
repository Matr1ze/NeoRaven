package xyz.daikirai.module.combat;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.EntitySlime;
import net.minecraft.entity.passive.EntityBat;
import net.minecraft.entity.passive.EntitySquid;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.MathHelper;
import net.minecraft.util.Vec3;
import xyz.daikirai.client.BotCheck;
import xyz.daikirai.client.Friends;
import xyz.daikirai.client.Hypixel;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.Setting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.util.PlayerUtils;
import xyz.daikirai.util.RotationUtils;

final class KillAura2Flux {
   private final Minecraft mc = Minecraft.func_71410_x();
   final List<Setting> settings = new ArrayList<>();
   private final SliderSetting mode = this.mode("Flux mode", "Single", "Switch");
   private final SliderSetting priority = this.mode("Priority", "Angle", "Health", "FOV", "Range", "Armor");
   private final SliderSetting range = this.slider("Range", 4.2, 1.0, 8.0, 0.1, " m");
   private final SliderSetting aps = this.slider("APS", 10.0, 1.0, 20.0, 1.0, "");
   private final SliderSetting switchDelay = this.slider("Switch Delay", 1000.0, 100.0, 2000.0, 100.0, " ms");
   private final SliderSetting switchSize = this.slider("Switch Size", 3.0, 1.0, 8.0, 1.0, "");
   private final SliderSetting fov = this.slider("FOV", 360.0, 10.0, 360.0, 10.0, "°");
   private final ButtonSetting rotateInstantly = this.flag("Rotate Instantly", true);
   private final SliderSetting rotationSpeed = this.slider("Rotation Speed", 120.0, 30.0, 180.0, 1.0, "°");
   private final SliderSetting yawOffset = this.slider("Yaw Offset", 0.0, -1.0, 1.0, 0.1, "");
   private final SliderSetting pitchOffset = this.slider("Pitch Offset", 0.0, -1.0, 1.0, 0.1, "");
   private final ButtonSetting players = this.flag("Players", true);
   private final ButtonSetting mobs = this.flag("Mobs", false);
   private final ButtonSetting invisible = this.flag("Invisible", true);
   final ButtonSetting autoDisable = this.flag("Auto Disable", true);
   private final List<EntityLivingBase> candidates = new ArrayList<>();
   private WorldClient world;
   private EntityPlayer owner;
   private EntityLivingBase target;
   private long lastSwitch;
   private long nextAttack;

   void reset() {
      this.world = null;
      this.owner = null;
      this.clearTarget();
      this.nextAttack = 0L;
   }

   boolean syncPlayer() {
      boolean changed = this.owner != null && (this.owner != this.mc.field_71439_g || this.world != this.mc.field_71441_e);
      if (this.owner != this.mc.field_71439_g || this.world != this.mc.field_71441_e) {
         this.reset();
         this.owner = this.mc.field_71439_g;
         this.world = this.mc.field_71441_e;
      }

      return changed;
   }

   void clearTarget() {
      this.candidates.clear();
      this.target = null;
      this.lastSwitch = 0L;
   }

   String modeName() {
      return this.mode.options[(int)Math.round(this.mode.getInput())];
   }

   EntityLivingBase tick() {
      long now = System.nanoTime();
      this.candidates.clear();

      for (Entity entity : this.world.field_72996_f) {
         if (entity instanceof EntityLivingBase && this.valid((EntityLivingBase)entity)) {
            this.candidates.add((EntityLivingBase)entity);
         }
      }

      if (this.candidates.isEmpty()) {
         this.clearTarget();
         return null;
      }

      this.candidates.sort(this.comparator().thenComparingInt(Entity::func_145782_y));
      if (this.mode.getInput() == 0.0) {
         this.target = this.candidates.get(0);
      } else {
         int count = Math.min(this.candidates.size(), (int)this.switchSize.getInput());
         int index = this.candidates.indexOf(this.target);
         if (index >= 0 && index < count) {
            if (now - this.lastSwitch >= this.switchDelay.getInput() * 1000000.0) {
               this.target = this.candidates.get((index + 1) % count);
               this.lastSwitch = now;
            }
         } else {
            this.target = this.candidates.get(0);
            this.lastSwitch = now;
         }
      }

      if (now >= this.nextAttack
         && this.mc.field_71476_x != null
         && this.mc.field_71476_x.field_72308_g == this.target
         && this.mc.field_71476_x.field_72307_f != null
         && this.owner.func_174824_e(1.0F).func_72438_d(this.mc.field_71476_x.field_72307_f) <= PlayerUtils.vanillaReach()
         && !this.owner.func_71039_bw()) {
         PlayerUtils.attack(this.target, false);
         this.nextAttack = now + (long)(1.0E9 / this.aps.getInput());
      }

      this.rotate();
      return this.target;
   }

   private boolean valid(EntityLivingBase entity) {
      if (entity != this.owner
         && entity.func_70089_S()
         && entity.field_70725_aQ == 0
         && (this.invisible.isToggled() || !entity.func_82150_aj())
         && !(this.owner.func_70068_e(entity) > this.range.getInput() * this.range.getInput())
         && (!(this.fov.getInput() < 360.0) || PlayerUtils.inFov((float)this.fov.getInput(), entity))) {
         if (entity instanceof EntityPlayer) {
            EntityPlayer player = (EntityPlayer)entity;
            if (!this.players.isToggled()
               || player.func_175149_v()
               || Friends.isFriend(player.func_70005_c_())
               || Hypixel.sameTeam(player)
               || BotCheck.isBot(player)) {
               return false;
            }
         } else if (!this.mobs.isToggled()
            || !(entity instanceof EntityCreature) && !(entity instanceof EntitySlime) && !(entity instanceof EntityBat) && !(entity instanceof EntitySquid)) {
            return false;
         }

         return RotationUtils.canSee(entity);
      } else {
         return false;
      }
   }

   private Comparator<EntityLivingBase> comparator() {
      switch ((int)this.priority.getInput()) {
         case 1:
            return Comparator.comparingDouble(EntityLivingBase::func_110143_aJ);
         case 2:
            return Comparator.comparingDouble(this::viewAngle);
         case 3:
            return Comparator.comparingDouble(this.owner::func_70068_e);
         case 4:
            return Comparator.comparingInt(EntityLivingBase::func_70658_aO);
         default:
            return Comparator.comparingDouble(this::yawDifference);
      }
   }

   private double yawDifference(EntityLivingBase entity) {
      float[] wanted = RotationUtils.toEntityBox(entity);
      return Math.abs(MathHelper.func_76142_g(wanted[0] - this.owner.field_70177_z));
   }

   private double viewAngle(EntityLivingBase entity) {
      float[] wanted = RotationUtils.toEntityBox(entity);
      double yaw = MathHelper.func_76142_g(wanted[0] - this.owner.field_70177_z);
      return Math.hypot(yaw, wanted[1] - this.owner.field_70125_A);
   }

   private void rotate() {
      AxisAlignedBB box = this.target.func_174813_aQ();
      double horizontal = MathHelper.func_151237_a(0.5 + this.yawOffset.getInput() / 2.0, 0.05, 0.95);
      double vertical = MathHelper.func_151237_a(0.5 + this.pitchOffset.getInput() / 2.0, 0.05, 0.95);
      Vec3 point = new Vec3(
         box.field_72340_a + (box.field_72336_d - box.field_72340_a) * horizontal,
         box.field_72338_b + (box.field_72337_e - box.field_72338_b) * vertical,
         box.field_72339_c + (box.field_72334_f - box.field_72339_c) * horizontal
      );
      if (this.world.func_72933_a(this.owner.func_174824_e(1.0F), point) != null) {
         Vec3 visible = RotationUtils.visiblePoint(this.target);
         if (visible != null) {
            point = visible;
         }
      }

      float[] wanted = RotationUtils.toVec(point);
      float step = this.rotateInstantly.isToggled() ? 180.0F : (float)this.rotationSpeed.getInput();
      this.owner.field_70177_z = this.owner.field_70177_z + MathHelper.func_76131_a(MathHelper.func_76142_g(wanted[0] - this.owner.field_70177_z), -step, step);
      this.owner.field_70125_A = this.owner.field_70125_A + MathHelper.func_76131_a(wanted[1] - this.owner.field_70125_A, -step, step);
   }

   private SliderSetting slider(String name, double value, double min, double max, double step, String suffix) {
      SliderSetting setting = new SliderSetting(name, "", suffix, value, min, max, step, null, null);
      this.settings.add(setting);
      return setting;
   }

   private SliderSetting mode(String name, String... options) {
      SliderSetting setting = new SliderSetting(name, "", "", 0.0, 0.0, options.length - 1, 1.0, options, null);
      this.settings.add(setting);
      return setting;
   }

   private ButtonSetting flag(String name, boolean value) {
      ButtonSetting setting = new ButtonSetting(name, value);
      this.settings.add(setting);
      return setting;
   }
}
