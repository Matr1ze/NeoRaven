package xyz.daikirai.module.combat;

import net.minecraft.client.Minecraft;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.boss.EntityDragon;
import net.minecraft.entity.boss.EntityWither;
import net.minecraft.entity.monster.EntityIronGolem;
import net.minecraft.entity.monster.EntityMob;
import net.minecraft.entity.monster.EntitySilverfish;
import net.minecraft.entity.passive.EntityAnimal;
import net.minecraft.entity.player.EntityPlayer;
import org.lwjgl.input.Mouse;
import xyz.daikirai.client.BotCheck;
import xyz.daikirai.client.Friends;
import xyz.daikirai.client.Hypixel;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.DescriptionSetting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.util.KeyUtils;
import xyz.daikirai.util.PlayerUtils;

public final class AutoBlock2Module extends Module {
   private static final Minecraft mc = Minecraft.func_71410_x();
   public static AutoBlock2Module instance;
   private final SliderSetting mode = this.mode(
      "Mode", 0, "VANILLA", "LEGIT", "LAG", "LAG_NEW", "LAG_LEGIT", "LEGIT_PRE", "LAG_PRE", "LAG_NEW_PRE", "LAG_LEGIT_PRE", "NONE"
   );
   private final SliderSetting apsMode = this.mode("APS-mode", 1, "3APS", "5APS", "7APS", "10APS", "14APS");
   private final SliderSetting smartUnblockChance = this.slider("Smart-unblock-chance", 100.0, 0.0, 100.0, 1.0, "%");
   private final ButtonSetting smartUnblock = this.flag("Smart-unblock", false);
   private final SliderSetting smartUnblockTicks = this.slider("Smart-unblock-ticks", 8.0, 0.0, 15.0, 1.0, "t");
   private final ButtonSetting manualLeftClick = this.flag("Manual-left-click", false);
   private final ButtonSetting requireRightClick = this.flag("Require-right-click", false);
   private final ButtonSetting requireKillAura = this.flag("Require-KillAura", true);
   private final ButtonSetting allowNoSlow = this.flag("Allow-NoSlow", true);
   private final ButtonSetting onlyUnblockWithoutNoSlow = this.flag("Only-unblock-without-NoSlow", true);
   private final ButtonSetting disableNoSlowInRange = this.flag("Disable-NoSlow-in-range", true);
   private final SliderSetting noSlowDisableRange = this.slider("NoSlow-disable-range", 3.5, 0.0, 8.0, 0.01, "");
   private final ButtonSetting visualBlocking = this.flag("Visual-blocking", true);
   private final DescriptionSetting targetHeader = this.desc("Target settings");
   private final ButtonSetting players = this.flag("Players", true);
   private final ButtonSetting mobs = this.flag("Mobs", false);
   private final ButtonSetting animals = this.flag("Animals", false);
   private final ButtonSetting bosses = this.flag("Bosses", false);
   private final ButtonSetting friends = this.flag("Friends", false);
   private final ButtonSetting enemies = this.flag("Enemies", true);
   private final ButtonSetting teammates = this.flag("Teammates", false);
   private final ButtonSetting bots = this.flag("Bots", false);
   private final ButtonSetting silverfishes = this.flag("Silverfishes", false);
   private final ButtonSetting golems = this.flag("Golems", false);
   private final SliderSetting fov = this.slider("FOV", 360.0, 1.0, 360.0, 1.0, "");
   private final SliderSetting targetRange = this.slider("Target-range", 5.0, 1.0, 8.0, 0.01, "");
   private boolean blocking;
   private boolean fakeBlocking;
   private boolean pressedByUs;
   private long lastTap;
   private int tapTicks;
   private int smartTicks;
   private long lastSmartRoll;

   public AutoBlock2Module(int key) {
      super("AutoBlock2", Category.combat, key);
      instance = this;
   }

   private SliderSetting slider(String name, double value, double min, double max, double step, String suffix) {
      SliderSetting setting = new SliderSetting(name, "", suffix, value, min, max, step, null, null);
      this.registerSetting(setting);
      return setting;
   }

   private SliderSetting mode(String name, int value, String... options) {
      SliderSetting setting = new SliderSetting(name, "", "", value, 0.0, options.length - 1, 1.0, options, null);
      this.registerSetting(setting);
      return setting;
   }

   private ButtonSetting flag(String name, boolean value) {
      ButtonSetting setting = new ButtonSetting(name, value);
      this.registerSetting(setting);
      return setting;
   }

   private DescriptionSetting desc(String name) {
      DescriptionSetting setting = new DescriptionSetting(name);
      this.registerSetting(setting);
      return setting;
   }

   @Override
   public boolean isFakeBlocking() {
      return this.fakeBlocking;
   }

   @Override
   public String getInfo() {
      return this.mode.options[(int)this.mode.getInput()] + " " + this.apsMode.options[(int)this.apsMode.getInput()];
   }

   @Override
   public void onEnable() {
      this.blocking = false;
      this.fakeBlocking = false;
      this.pressedByUs = false;
      this.tapTicks = 0;
      this.smartTicks = 0;
      this.lastTap = 0L;
      this.lastSmartRoll = 0L;
   }

   @Override
   public void onDisable() {
      this.release();
      this.fakeBlocking = false;
      this.blocking = false;
      this.smartTicks = 0;
   }

   @Override
   public void onPostMotion() {
      if (mc.field_71439_g != null && mc.field_71441_e != null) {
         int style = (int)this.mode.getInput();
         boolean sword = PlayerUtils.holdingSword();
         boolean inRange = style != 9 && sword && mc.field_71462_r == null && this.conditions();
         this.fakeBlocking = this.visualBlocking.isToggled() && inRange && style != 9;
         if (!inRange) {
            this.release();
            this.smartTicks = 0;
            this.lastSmartRoll = 0L;
         } else if (!this.allowNoSlow.isToggled() && ModuleManager.enabled("NoSlow") != null) {
            this.release();
         } else if (this.disableNoSlowInRange.isToggled()
            && ModuleManager.enabled("NoSlow") != null
            && this.nearestTarget() != null
            && mc.field_71439_g.func_70068_e(this.nearestTarget()) <= this.noSlowDisableRange.getInput() * this.noSlowDisableRange.getInput()) {
            this.release();
         } else {
            boolean noSlowEnabled = ModuleManager.enabled("NoSlow") != null;
            if (this.smartUnblock.isToggled() && (!this.onlyUnblockWithoutNoSlow.isToggled() || !noSlowEnabled)) {
               if (this.smartTicks > 0) {
                  this.smartTicks--;
                  this.release();
                  return;
               }

               long now = System.currentTimeMillis();
               if (now - this.lastSmartRoll >= 200L
                  && this.nearestTarget() != null
                  && mc.field_71439_g.func_70068_e(this.nearestTarget()) <= 9.0
                  && Math.random() * 100.0 < this.smartUnblockChance.getInput()) {
                  this.lastSmartRoll = now;
                  this.smartTicks = (int)this.smartUnblockTicks.getInput();
                  this.release();
                  return;
               }
            }

            switch (style) {
               case 0:
               case 2:
               case 3:
               case 6:
               case 7:
                  this.hold();
                  break;
               case 1:
               case 4:
               case 5:
               case 8:
               default:
                  this.tap();
                  break;
               case 9:
                  this.release();
            }
         }
      } else {
         this.release();
         this.fakeBlocking = false;
      }
   }

   private void hold() {
      this.blocking = true;
      if (!this.pressedByUs) {
         this.pressedByUs = true;
         KeyUtils.press(mc.field_71474_y.field_74313_G);
      }
   }

   private void tap() {
      long now = System.currentTimeMillis();
      long interval = (long)(1000.0 / this.aps());
      if (this.tapTicks > 0) {
         this.tapTicks--;
         this.hold();
      } else {
         if (now - this.lastTap >= interval) {
            this.lastTap = now;
            this.tapTicks = 1;
            this.hold();
         } else {
            this.release();
         }
      }
   }

   private double aps() {
      switch ((int)this.apsMode.getInput()) {
         case 0:
            return 3.0;
         case 1:
            return 5.0;
         case 2:
            return 7.0;
         case 3:
            return 10.0;
         default:
            return 14.0;
      }
   }

   private void release() {
      this.blocking = false;
      if (this.pressedByUs) {
         this.pressedByUs = false;
         KeyUtils.release(mc.field_71474_y.field_74313_G);
      }
   }

   private boolean conditions() {
      if (this.requireRightClick.isToggled() && !Mouse.isButtonDown(1)) {
         return false;
      } else if (this.manualLeftClick.isToggled() && !Mouse.isButtonDown(0)) {
         return false;
      } else {
         return this.requireKillAura.isToggled() && this.auraTarget() == null ? false : this.nearestTarget() != null;
      }
   }

   private EntityLivingBase auraTarget() {
      for (String name : new String[]{"KillAura", "KillAura2"}) {
         Module module = ModuleManager.enabled(name);
         if ((!(module instanceof KillAura2Module) || !((KillAura2Module)module).fluxSelected()) && module != null && module.getTarget() != null) {
            return (EntityLivingBase)module.getTarget();
         }
      }

      return null;
   }

   private EntityLivingBase nearestTarget() {
      double range = this.targetRange.getInput();
      EntityLivingBase best = null;
      double bestDistance = range * range;

      for (Object object : mc.field_71441_e.field_72996_f) {
         if (object instanceof EntityLivingBase) {
            EntityLivingBase entity = (EntityLivingBase)object;
            if (entity != mc.field_71439_g
               && !entity.field_70128_L
               && entity.field_70725_aQ == 0
               && entity.func_70089_S()
               && (!(this.fov.getInput() < 360.0) || PlayerUtils.inFov((float)this.fov.getInput(), entity))
               && this.accepted(entity)) {
               double distance = mc.field_71439_g.func_70068_e(entity);
               if (distance <= bestDistance) {
                  bestDistance = distance;
                  best = entity;
               }
            }
         }
      }

      return best;
   }

   private boolean accepted(EntityLivingBase entity) {
      if (entity instanceof EntityPlayer) {
         EntityPlayer player = (EntityPlayer)entity;
         String name = player.func_70005_c_().toLowerCase();
         if (Friends.friends.contains(name) || Friends.isFriend(player.func_70005_c_())) {
            return this.friends.isToggled();
         } else if (Friends.enemies.contains(name) || Friends.isEnemy(player.func_70005_c_())) {
            return this.enemies.isToggled();
         } else if (Hypixel.sameTeam(player) && !this.teammates.isToggled()) {
            return false;
         } else {
            return BotCheck.isBot(player) && !this.bots.isToggled() ? false : this.players.isToggled();
         }
      } else if (entity instanceof EntitySilverfish) {
         return this.silverfishes.isToggled();
      } else if (entity instanceof EntityIronGolem) {
         return this.golems.isToggled();
      } else if (entity instanceof EntityDragon || entity instanceof EntityWither) {
         return this.bosses.isToggled();
      } else if (entity instanceof EntityAnimal) {
         return this.animals.isToggled();
      } else {
         return entity instanceof EntityMob ? this.mobs.isToggled() : false;
      }
   }
}
