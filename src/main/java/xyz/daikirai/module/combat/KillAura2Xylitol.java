package xyz.daikirai.module.combat;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderGlobal;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.boss.EntityDragon;
import net.minecraft.entity.monster.EntityGhast;
import net.minecraft.entity.monster.EntityGolem;
import net.minecraft.entity.monster.EntityMob;
import net.minecraft.entity.monster.EntitySlime;
import net.minecraft.entity.passive.EntityAnimal;
import net.minecraft.entity.passive.EntityBat;
import net.minecraft.entity.passive.EntitySquid;
import net.minecraft.entity.passive.EntityVillager;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.network.play.client.C07PacketPlayerDigging;
import net.minecraft.network.play.client.C08PacketPlayerBlockPlacement;
import net.minecraft.network.play.client.C07PacketPlayerDigging.Action;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.MathHelper;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import net.minecraft.util.MovingObjectPosition.MovingObjectType;
import org.lwjgl.opengl.GL11;
import xyz.daikirai.client.BotCheck;
import xyz.daikirai.client.Hypixel;
import xyz.daikirai.gui.onyx.material.Theme;
import xyz.daikirai.module.player.ScaffoldModule;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.ColorSetting;
import xyz.daikirai.module.setting.DescriptionSetting;
import xyz.daikirai.module.setting.Setting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.util.PacketUtils;
import xyz.daikirai.util.PlayerUtils;
import xyz.daikirai.util.Render3D;
import xyz.daikirai.util.RenderUtils;
import xyz.daikirai.util.RotationManager;
import xyz.daikirai.util.RotationUtils;

final class KillAura2Xylitol {
   static final int SLOT_PRE = 0;
   static final int SLOT_POST = 1;
   static final int SLOT_ALL = 2;
   static final int SLOT_UPDATE = 3;
   static final int SLOT_TICK = 4;
   private static final int BLOCK_RIGHT_CLICK = 0;
   private static final int BLOCK_C08 = 1;
   private static final int BLOCK_SEND_USE = 2;
   private static final int BLOCK_SHIELD_19 = 3;
   private static final int BLOCK_WATCHDOG = 4;
   private static final int BLOCK_FAKE = 5;
   private final Minecraft mc = Minecraft.func_71410_x();
   final List<Setting> settings = new ArrayList<>();
   private final DescriptionSetting header = this.desc("Xylitol KillAura: mode, rotations, autoblock, target ESP.");
   private final SliderSetting mode = this.mode("Mode", "Single", "Switch", "Multiple");
   private final SliderSetting targetGet = this.mode("TargetGet", "Angle", "Health", "HurtResistantTime", "TotalArmor", "TicksExisted");
   private final SliderSetting rotationMode = this.mode("Rotation Mode", "Simple", "Normal", "HvH", "Rise", "Hypixel", "Smart");
   private final SliderSetting attackingMode = this.mode("Attacking Mode", "Pre", "Post", "All", "Update", "Tick");
   private final SliderSetting autoBlockMode = this.mode("Auto block Mode", "RightClick", "C08", "SendUseItem", "Shield_1_9", "Watchdog", "Fake");
   private final SliderSetting moveFix = this.mode("Movement Fix", "Silent", "None");
   private final SliderSetting rotationSpeed = this.slider("Rotation Speed", 100.0, 5.0, 100.0, 1.0, "%");
   private final SliderSetting range = this.slider("Range", 3.2, 1.0, 7.0, 0.01, " m");
   private final SliderSetting blockRange = this.slider("Block Range", 3.3, 1.0, 6.0, 0.01, " m");
   private final SliderSetting wallRange = this.slider("Wall Range", 4.5, 1.0, 7.0, 0.1, " m");
   private final SliderSetting fov = this.slider("Fov", 360.0, 0.0, 360.0, 1.0, "°");
   private final SliderSetting switchDelay = this.slider("SwitchDelay", 200.0, 1.0, 1000.0, 10.0, " ms");
   private final SliderSetting cps = this.slider("CPS", 10.0, 1.0, 20.0, 1.0, "");
   private final ButtonSetting autoBlock = this.flag("Auto block", true);
   private final ButtonSetting keepSprint = this.flag("Keep sprint", true);
   private final ButtonSetting rayCast = this.flag("Ray cast", true);
   private final ButtonSetting legit = this.flag("Legit", true);
   private final ButtonSetting players = this.flag("Players", true);
   private final ButtonSetting animals = this.flag("Animals", true);
   private final ButtonSetting mobs = this.flag("Mobs", false);
   private final ButtonSetting invisible = this.flag("Invisible", false);
   private final SliderSetting targetEsp = this.mode("Target ESP", "Circle", "Box", "RedBox", "Normal", "Off");
   private final ButtonSetting circle = this.flag("Circle", true);
   private final ColorSetting circleColor = this.color("CircleColor");
   private final SliderSetting circleAccuracy = this.slider("CircleAccuracy", 15.0, 0.0, 60.0, 1.0, "");
   private final List<EntityLivingBase> targets = new ArrayList<>();
   private EntityLivingBase target;
   private WorldClient world;
   private EntityPlayerSP owner;
   private int index;
   private long lastAttack;
   private long lastSwitch;
   private float currentYaw;
   private float currentPitch;
   private float lastYaw;
   private float lastPitch;
   private float[] pending;
   private float randomYaw;
   private float randomPitch;
   private boolean blocking;
   private boolean fakeBlocking;

   void reset() {
      this.stopBlock();
      this.clearTarget();
      this.resetRotation();
      this.index = 0;
      this.lastAttack = 0L;
      this.lastSwitch = 0L;
      this.randomYaw = 0.0F;
      this.randomPitch = 0.0F;
      this.world = null;
      this.owner = null;
   }

   EntityLivingBase tick() {
      this.pending = null;
      if (this.mc.field_71439_g != null && this.mc.field_71441_e != null) {
         this.syncWorld();
         if (this.mc.field_71462_r == null && this.mc.field_71439_g.func_70089_S() && !this.mc.field_71439_g.func_175149_v() && !ScaffoldModule.active) {
            if (!this.shouldBlock()) {
               this.stopBlock();
            }

            this.collect();
            if (this.targets.isEmpty()) {
               this.clearTarget();
               this.resetRotation();
               return null;
            }

            this.targets.sort(this.comparator());
            this.updateSwitch();
            if (this.index < 0 || this.index >= this.targets.size()) {
               this.index = 0;
            }

            this.target = this.targets.get(this.index);
            if (this.distanceTo(this.target) <= this.range.getInput()) {
               this.rotate();
            }

            if (this.attackSlot() == 3) {
               this.attack();
            }

            return this.target;
         } else {
            this.clearTarget();
            this.stopBlock();
            this.resetRotation();
            return null;
         }
      } else {
         this.clearTarget();
         return null;
      }
   }

   void preMotion() {
      if (this.attackSlot() == 0 || this.attackSlot() == 2) {
         this.attack();
      }
   }

   void postMotion() {
      if (this.attackSlot() == 1 || this.attackSlot() == 2) {
         this.attack();
      }
   }

   void postPlayerInput() {
      if (this.attackSlot() == 4) {
         this.attack();
      }
   }

   float[] pendingRotation() {
      return this.pending;
   }

   boolean fakeBlocking() {
      return this.fakeBlocking;
   }

   boolean movementFixNone() {
      return Math.round(this.moveFix.getInput()) == 1L;
   }

   String modeName() {
      return this.mode.options[(int)Math.round(this.mode.getInput())];
   }

   private void syncWorld() {
      if (this.owner != this.mc.field_71439_g || this.world != this.mc.field_71441_e) {
         this.reset();
         this.owner = this.mc.field_71439_g;
         this.world = this.mc.field_71441_e;
      }
   }

   private void clearTarget() {
      this.targets.clear();
      this.target = null;
      this.pending = null;
   }

   private void collect() {
      this.targets.clear();
      double max = PlayerUtils.holdingSword() ? this.getRange() : this.range.getInput();

      for (Entity entity : this.mc.field_71441_e.field_72996_f) {
         if (entity instanceof EntityLivingBase) {
            EntityLivingBase living = (EntityLivingBase)entity;
            if (living != this.mc.field_71439_g && this.shouldAdd(living, max)) {
               this.targets.add(living);
            }
         }
      }
   }

   private boolean shouldAdd(EntityLivingBase entity, double maxRange) {
      if (this.distanceTo(entity) > maxRange) {
         return false;
      }

      if (entity.func_82150_aj() && !this.invisible.isToggled()) {
         return false;
      }

      if (entity.func_70089_S() && entity.field_70725_aQ == 0 && !entity.field_70128_L) {
         double fovValue = this.fov.getInput();
         if (fovValue < 360.0) {
            float[] wanted = RotationUtils.toEntityBox(entity);
            if (wanted == null) {
               return false;
            }

            double yaw = MathHelper.func_76142_g(wanted[0] - this.mc.field_71439_g.field_70177_z);
            double pitch = wanted[1] - this.mc.field_71439_g.field_70125_A;
            if (Math.hypot(yaw, pitch) > fovValue) {
               return false;
            }
         }

         if (this.isHostile(entity)) {
            if (this.mobs.isToggled()) {
               return true;
            }
         } else if (!(entity instanceof EntitySquid) && !(entity instanceof EntityBat) && !(entity instanceof EntityVillager)) {
            if (entity instanceof EntityAnimal && this.animals.isToggled()) {
               return true;
            }
         } else if (this.animals.isToggled()) {
            return true;
         }

         if (BotCheck.isBot(entity)) {
            return false;
         } else {
            return Hypixel.sameTeam(entity) ? false : entity instanceof EntityPlayer && this.players.isToggled();
         }
      } else {
         return false;
      }
   }

   private boolean isHostile(EntityLivingBase entity) {
      return entity instanceof EntityMob
         || entity instanceof EntityGhast
         || entity instanceof EntityGolem
         || entity instanceof EntityDragon
         || entity instanceof EntitySlime;
   }

   private Comparator<EntityLivingBase> comparator() {
      switch ((int)Math.round(this.targetGet.getInput())) {
         case 1:
            return Comparator.comparingDouble(EntityLivingBase::func_110143_aJ);
         case 2:
            return Comparator.comparingInt(e -> e.field_70172_ad);
         case 3:
            return Comparator.comparingInt(EntityLivingBase::func_70658_aO);
         case 4:
            return Comparator.comparingInt(e -> e.field_70173_aa);
         default:
            return Comparator.comparingDouble(this::distanceTo);
      }
   }

   private void updateSwitch() {
      long now = System.currentTimeMillis();
      int selected = (int)Math.round(this.mode.getInput());
      if (this.targets.size() > 1 && (selected == 1 || selected == 2)) {
         if (selected == 2 || now - this.lastSwitch >= (long)this.switchDelay.getInput()) {
            this.index++;
            this.lastSwitch = now;
         }
      } else if (this.targets.size() > 1
         && selected == 0
         && this.target != null
         && (this.target.field_70128_L || this.distanceTo(this.target) > this.getRange())) {
         this.index++;
      }
   }

   private double distanceTo(Entity entity) {
      Vec3 eyes = this.mc.field_71439_g.func_174824_e(1.0F);
      AxisAlignedBB box = entity.func_174813_aQ();
      double dx = eyes.field_72450_a - MathHelper.func_151237_a(eyes.field_72450_a, box.field_72340_a, box.field_72336_d);
      double dy = eyes.field_72448_b - MathHelper.func_151237_a(eyes.field_72448_b, box.field_72338_b, box.field_72337_e);
      double dz = eyes.field_72449_c - MathHelper.func_151237_a(eyes.field_72449_c, box.field_72339_c, box.field_72334_f);
      return Math.sqrt(dx * dx + dy * dy + dz * dz);
   }

   private double getRange() {
      return Math.max(this.range.getInput(), this.autoBlock.isToggled() ? this.blockRange.getInput() : this.range.getInput());
   }

   private EntityLivingBase mouseTarget() {
      MovingObjectPosition hit = this.mc.field_71476_x;
      return hit != null && hit.field_72313_a == MovingObjectType.ENTITY && hit.field_72308_g instanceof EntityLivingBase
         ? (EntityLivingBase)hit.field_72308_g
         : null;
   }

   private void rotate() {
      float[] wanted;
      switch ((int)Math.round(this.rotationMode.getInput())) {
         case 1:
            wanted = this.relativeRotation(this.target, 0.8F);
            break;
         case 2:
            wanted = this.hvhRotation();
            break;
         case 3:
            wanted = this.jitteredRotation(true);
            break;
         case 4:
            wanted = this.hypixelRotation();
            break;
         case 5:
            wanted = this.jitteredRotation(false);
            break;
         default:
            wanted = this.relativeRotation(this.target, 0.6F);
      }

      this.apply(wanted);
   }

   private float[] relativeRotation(EntityLivingBase entity, float eyeFactor) {
      double xDiff = entity.field_70165_t - this.mc.field_71439_g.field_70165_t;
      double yDiff = entity.field_70163_u + entity.func_70047_e() * eyeFactor - (this.mc.field_71439_g.field_70163_u + this.mc.field_71439_g.func_70047_e());
      double zDiff = entity.field_70161_v - this.mc.field_71439_g.field_70161_v;
      double horizontal = MathHelper.func_76133_a(xDiff * xDiff + zDiff * zDiff);
      float yaw = (float)(Math.atan2(zDiff, xDiff) * 180.0 / Math.PI) - 90.0F;
      float pitch = (float)(-Math.atan2(yDiff, horizontal) * 180.0 / Math.PI);
      return new float[]{
         this.lastYaw + MathHelper.func_76142_g(yaw - this.lastYaw),
         this.mc.field_71439_g.field_70125_A + MathHelper.func_76142_g(pitch - this.mc.field_71439_g.field_70125_A)
      };
   }

   private float[] hvhRotation() {
      return RotationUtils.toPosition(this.target.field_70165_t, this.target.field_70163_u + this.target.func_70047_e() * 0.9, this.target.field_70161_v);
   }

   private float[] hypixelRotation() {
      float[] base = RotationUtils.toEntityBox(this.target);
      if (base == null) {
         base = this.relativeRotation(this.target, 0.8F);
      }

      float yaw = base[0] + (float)(Math.random() * 6.0 - 3.0);
      float pitch = MathHelper.func_76131_a(base[1] + (float)(Math.random() * 6.0 - 3.0), -90.0F, 90.0F);
      return new float[]{yaw, pitch};
   }

   private float[] jitteredRotation(boolean lowPoint) {
      this.randomYaw = this.randomYaw + (float)(Math.random() - 0.5);
      this.randomPitch = this.randomPitch + (float)(Math.random() - 0.5) * 2.0F;
      float[] base = lowPoint ? this.relativeRotation(this.target, 0.6F) : this.smartRotation();
      float yaw = base[0] + this.randomYaw;
      float pitch = base[1] + this.randomPitch;
      if (!PlayerUtils.rayHits(this.target, yaw, pitch, this.range.getInput())) {
         this.randomYaw = 0.0F;
         this.randomPitch = 0.0F;
         yaw = base[0];
         pitch = base[1];
      }

      return new float[]{yaw, pitch};
   }

   private float[] smartRotation() {
      Vec3 point = RotationUtils.visiblePoint(this.target);
      if (point == null) {
         point = RotationUtils.fallbackPoint(this.target, this.mc.field_71439_g.func_174824_e(1.0F));
      }

      return point == null ? this.relativeRotation(this.target, 0.8F) : RotationUtils.toVec(point);
   }

   private void apply(float[] wanted) {
      if (wanted != null) {
         float fraction = (float)(this.rotationSpeed.getInput() / 100.0);
         if (fraction >= 1.0F) {
            this.currentYaw = wanted[0];
            this.currentPitch = wanted[1];
         } else {
            this.currentYaw = this.currentYaw + MathHelper.func_76142_g(wanted[0] - this.currentYaw) * fraction;
            this.currentPitch = this.currentPitch + (wanted[1] - this.currentPitch) * fraction;
         }

         float[] fixed = RotationUtils.fixSensitivity(this.currentYaw, this.currentPitch, RotationManager.lastYaw, RotationManager.lastPitch);
         this.currentYaw = fixed[0];
         this.currentPitch = fixed[1];
         this.lastYaw = this.currentYaw;
         this.lastPitch = this.currentPitch;
         this.pending = new float[]{this.currentYaw, this.currentPitch};
      }
   }

   private void resetRotation() {
      if (this.mc.field_71439_g != null) {
         this.currentYaw = this.lastYaw = this.mc.field_71439_g.field_70177_z;
         this.currentPitch = this.lastPitch = this.mc.field_71439_g.field_70125_A;
      }
   }

   private void attack() {
      if (this.inGame() && this.target != null) {
         if (this.shouldBlock()) {
            this.doBlock();
         }

         if (this.shouldAttack()) {
            EntityLivingBase hit = this.legit.isToggled() ? this.mouseTarget() : this.target;
            if (hit != null) {
               double motionX = this.mc.field_71439_g.field_70159_w;
               double motionZ = this.mc.field_71439_g.field_70179_y;
               boolean sprinting = this.mc.field_71439_g.func_70051_ag();
               PlayerUtils.attack(hit, false);
               if (this.keepSprint.isToggled()) {
                  this.mc.field_71439_g.field_70159_w = motionX;
                  this.mc.field_71439_g.field_70179_y = motionZ;
                  this.mc.field_71439_g.func_70031_b(sprinting);
               }

               this.lastAttack = System.currentTimeMillis();
            }
         }

         if (this.shouldBlock()) {
            this.doBlock();
         }
      }
   }

   private boolean shouldAttack() {
      if (this.target == null) {
         return false;
      } else {
         long interval = (long)(1000.0 / Math.max(1.0, this.cps.getInput() * 1.5));
         if (System.currentTimeMillis() - this.lastAttack < interval) {
            return false;
         } else {
            boolean seen = this.mc.field_71439_g.func_70685_l(this.target);
            if (this.distanceTo(this.target) > (seen ? this.range.getInput() : this.wallRange.getInput())) {
               return false;
            } else if (!this.isLookingAtEntity(this.lastYaw, this.lastPitch)) {
               return false;
            } else if (!this.rayCast.isToggled()) {
               return true;
            } else {
               return !seen ? true : this.mc.field_71476_x != null && this.mc.field_71476_x.field_72308_g == this.target;
            }
         }
      }
   }

   private boolean isLookingAtEntity(float yaw, float pitch) {
      if (this.target == null) {
         return false;
      }

      double reach = this.mc.field_71439_g.func_70685_l(this.target) ? this.range.getInput() : this.wallRange.getInput();
      Vec3 src = this.mc.field_71439_g.func_174824_e(1.0F);
      Vec3 look = RotationUtils.getVectorForRotation(yaw, pitch);
      Vec3 dest = src.func_72441_c(look.field_72450_a * reach, look.field_72448_b * reach, look.field_72449_c * reach);
      MovingObjectPosition hit = this.mc.field_71441_e.func_147447_a(src, dest, false, false, true);
      return hit == null ? false : this.target.func_174813_aQ().func_72314_b(0.1, 0.1, 0.1).func_72327_a(src, dest) != null;
   }

   private int attackSlot() {
      return (int)Math.round(this.attackingMode.getInput());
   }

   private boolean shouldBlock() {
      return this.autoBlock.isToggled() && PlayerUtils.holdingSword() && this.target != null;
   }

   private boolean inGame() {
      return this.mc.field_71439_g != null && this.mc.field_71441_e != null && this.mc.field_71442_b != null && this.mc.func_147114_u() != null;
   }

   private int blockMode() {
      return (int)Math.round(this.autoBlockMode.getInput());
   }

   private void doBlock() {
      if (this.inGame() && PlayerUtils.holdingSword()) {
         switch (this.blockMode()) {
            case 0:
               if (this.blocking && this.mc.field_71439_g.func_71039_bw()) {
                  return;
               }

               KeyBinding.func_74510_a(this.mc.field_71474_y.field_74313_G.func_151463_i(), true);
               if (this.mc.field_71442_b.func_78769_a(this.mc.field_71439_g, this.mc.field_71441_e, this.mc.field_71439_g.field_71071_by.func_70448_g())) {
                  this.mc.func_175597_ag().func_78444_b();
               }
               break;
            case 1:
               if (this.mc.field_71439_g.field_110158_av != -1) {
                  return;
               }

               PacketUtils.send(new C08PacketPlayerBlockPlacement(this.mc.field_71439_g.field_71071_by.func_70448_g()));
               break;
            case 2:
            case 3:
               if (this.blocking && this.mc.field_71439_g.func_71039_bw()) {
                  return;
               }

               this.mc.field_71442_b.func_78769_a(this.mc.field_71439_g, this.mc.field_71441_e, this.mc.field_71439_g.func_70694_bm());
               break;
            case 4:
               if (this.mc.field_71439_g.field_110158_av != -1) {
                  return;
               }

               PacketUtils.send(new C08PacketPlayerBlockPlacement(this.mc.field_71439_g.func_70694_bm()));
               break;
            case 5:
               this.fakeBlocking = true;
               return;
         }

         this.blocking = true;
      }
   }

   private void stopBlock() {
      if (this.blocking || this.fakeBlocking) {
         if (this.inGame()) {
            switch (this.blockMode()) {
               case 0:
                  KeyBinding.func_74510_a(this.mc.field_71474_y.field_74313_G.func_151463_i(), false);
                  this.mc.field_71442_b.func_78766_c(this.mc.field_71439_g);
                  break;
               case 1:
               case 2:
               case 3:
               case 4:
                  if (this.mc.field_71439_g.field_110158_av == -1) {
                     PacketUtils.send(new C07PacketPlayerDigging(Action.RELEASE_USE_ITEM, BlockPos.field_177992_a, EnumFacing.DOWN));
                  }
            }
         }

         this.blocking = false;
         this.fakeBlocking = false;
      }
   }

   void render(float partialTicks) {
      if (this.mc.field_71439_g != null && this.mc.field_71441_e != null) {
         if (this.circle.isToggled()) {
            double step = Math.max(1.0, 61.0 - this.circleAccuracy.getInput());
            int segments = Math.max(8, (int)(360.0 / step));
            Render3D.ring(
               this.mc.field_71439_g.field_70165_t,
               this.mc.field_71439_g.func_174813_aQ().field_72338_b + 0.01,
               this.mc.field_71439_g.field_70161_v,
               this.range.getInput(),
               segments,
               1.5,
               this.circleColor.color(),
               false
            );
         }

         int style = (int)Math.round(this.targetEsp.getInput());
         if (style != 4 && !this.targets.isEmpty() && this.target != null) {
            for (EntityLivingBase entity : this.targets) {
               this.drawTarget(entity, style, partialTicks);
            }
         }
      }
   }

   private void drawTarget(EntityLivingBase entity, int style, float partialTicks) {
      AxisAlignedBB box = entity.func_174813_aQ();
      if (style == 0) {
         int color = Theme.scheme().primary;
         double middle = (box.field_72338_b + box.field_72337_e) * 0.5;
         Render3D.ring(entity.field_70165_t, middle, entity.field_70161_v, 0.67, 45, 1.5, color, false);
         Render3D.ring(entity.field_70165_t, box.field_72338_b + 0.01, entity.field_70161_v, 0.67, 45, 1.5, color, false);
      } else if (style == 2) {
         Render3D.entityBox(entity, 1, -65536, partialTicks);
      } else {
         if (style == 3) {
            double head = box.field_72338_b + entity.func_70047_e() + 0.11;
            double bottom = box.field_72337_e - 0.13;
            if (head >= bottom) {
               head = box.field_72338_b;
               bottom = box.field_72337_e;
            }

            box = new AxisAlignedBB(box.field_72340_a, head, box.field_72339_c, box.field_72336_d, bottom, box.field_72334_f);
         } else {
            box = box.func_72314_b(0.1, 0.1, 0.1);
         }

         int color = entity.field_70737_aN > 3 ? 770254888 : 764870440;
         this.box(box, color);
      }
   }

   private void box(AxisAlignedBB worldBox, int color) {
      RenderManager rm = this.mc.func_175598_ae();
      AxisAlignedBB local = new AxisAlignedBB(
         worldBox.field_72340_a - rm.field_78730_l,
         worldBox.field_72338_b - rm.field_78731_m,
         worldBox.field_72339_c - rm.field_78728_n,
         worldBox.field_72336_d - rm.field_78730_l,
         worldBox.field_72337_e - rm.field_78731_m,
         worldBox.field_72334_f - rm.field_78728_n
      );
      float alpha = (color >> 24 & 0xFF) / 255.0F;
      float red = (color >> 16 & 0xFF) / 255.0F;
      float green = (color >> 8 & 0xFF) / 255.0F;
      float blue = (color & 0xFF) / 255.0F;
      GlStateManager.func_179147_l();
      GlStateManager.func_179120_a(770, 771, 1, 0);
      GlStateManager.func_179090_x();
      GlStateManager.func_179097_i();
      GlStateManager.func_179132_a(false);
      Render3D.filledBox(local, red, green, blue, alpha * 0.35F);
      GlStateManager.func_179131_c(red, green, blue, alpha);
      GL11.glEnable(2848);
      GL11.glLineWidth(1.5F);
      RenderGlobal.func_181561_a(local);
      GL11.glDisable(2848);
      RenderUtils.resetColor();
      GlStateManager.func_179132_a(true);
      GlStateManager.func_179126_j();
      GlStateManager.func_179098_w();
      GlStateManager.func_179084_k();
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

   private ColorSetting color(String name) {
      ColorSetting setting = new ColorSetting(name, -1);
      this.settings.add(setting);
      return setting;
   }

   private DescriptionSetting desc(String name) {
      DescriptionSetting setting = new DescriptionSetting(name);
      this.settings.add(setting);
      return setting;
   }
}
