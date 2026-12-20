package xyz.daikirai.module.combat;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.boss.EntityDragon;
import net.minecraft.entity.boss.EntityWither;
import net.minecraft.entity.monster.EntityIronGolem;
import net.minecraft.entity.monster.EntityMob;
import net.minecraft.entity.monster.EntitySilverfish;
import net.minecraft.entity.passive.EntityAnimal;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemTool;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.MathHelper;
import net.minecraft.util.Vec3;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.event.world.WorldEvent.Unload;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import org.lwjgl.input.Mouse;
import xyz.daikirai.client.BotCheck;
import xyz.daikirai.client.Friends;
import xyz.daikirai.client.Hypixel;
import xyz.daikirai.event.MotionEvent;
import xyz.daikirai.gui.onyx.material.Theme;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.ColorSetting;
import xyz.daikirai.module.setting.DescriptionSetting;
import xyz.daikirai.module.setting.Setting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.util.ItemUtils;
import xyz.daikirai.util.PlayerUtils;
import xyz.daikirai.util.Render3D;
import xyz.daikirai.util.RenderUtils;
import xyz.daikirai.util.RotationManager;
import xyz.daikirai.util.RotationUtils;

public final class KillAura2Module extends Module {
   private static final Minecraft mc = Minecraft.func_71410_x();
   public static KillAura2Module instance;
   private static final int CLIENT_EXPO = 0;
   private static final int CLIENT_LEADER = 1;
   private static final int CLIENT_FLUX = 2;
   private static final int CLIENT_XYLITOL = 3;
   private final SliderSetting clientSetting = new SliderSetting("Client", "", "", 1.0, 0.0, 3.0, 1.0, new String[]{"Expo", "Leader", "Flux", "Xylitol"}, null);
   private final List<Setting> expoSettings = new ArrayList<>();
   private final List<Setting> leaderSettings = new ArrayList<>();
   private final KillAura2Flux flux = new KillAura2Flux();
   private final KillAura2Xylitol xylitol = new KillAura2Xylitol();
   private int activeClient = 1;
   private final SliderSetting lMode = this.leaderMode("Mode", 0, "Single", "Switch");
   private final SliderSetting lSort = this.leaderMode("Sort", 0, "Distance", "Health", "Hurt Time", "FOV");
   private final SliderSetting lRotations = this.leaderMode("Rotations", 2, "None", "Legit", "Silent", "Lock View");
   private final SliderSetting lRotationMode = this.leaderMode("RotationMode", 2, "Normal", "Nearest", "Smart");
   private final SliderSetting lMoveFix = this.leaderMode("Move Fix", 1, "None", "Silent", "Strict", "Strafe");
   private final SliderSetting lSmoothing = this.leaderSlider("Smoothing", 0.0, 0.0, 100.0, 1.0, "%");
   private final SliderSetting lAngleStep = this.leaderSlider("Angle Step", 90.0, 0.0, 180.0, 1.0, "°");
   private final SliderSetting lMinCps = this.leaderSlider("Min Aps", 14.0, 1.0, 20.0, 1.0, "");
   private final SliderSetting lMaxCps = this.leaderSlider("Max Aps", 14.0, 1.0, 20.0, 1.0, "");
   private final SliderSetting lSwitchDelay = this.leaderSlider("Switch Delay", 1.0, 0.0, 20.0, 1.0, "t");
   private final SliderSetting lAttackRange = this.leaderSlider("Attack Range", 3.0, 0.0, 8.0, 0.01, "");
   private final SliderSetting lSwingRange = this.leaderSlider("Swing Range", 5.0, 0.0, 8.0, 0.01, "");
   private final SliderSetting lFov = this.leaderSlider("FOV", 360.0, 1.0, 360.0, 1.0, "°");
   private final ButtonSetting lThroughWalls = this.leaderFlag("Through Walls", false);
   private final ButtonSetting lRequirePress = this.leaderFlag("Require Press", false);
   private final ButtonSetting lWeaponsOnly = this.leaderFlag("Weapons Only", true);
   private final ButtonSetting lAllowTools = this.leaderFlag("Allow Tools", false);
   private final ButtonSetting lBotCheck = this.leaderFlag("Bot Check", true);
   private final ButtonSetting lTeams = this.leaderFlag("Teams", false);
   private final ButtonSetting lPlayers = this.leaderFlag("Players", true);
   private final ButtonSetting lBosses = this.leaderFlag("Bosses", true);
   private final ButtonSetting lMobs = this.leaderFlag("Mobs", false);
   private final ButtonSetting lAnimals = this.leaderFlag("Animals", false);
   private final ButtonSetting lGolems = this.leaderFlag("Golems", false);
   private final ButtonSetting lSilverfish = this.leaderFlag("Silverfish", false);
   private final ButtonSetting pauseWhileBlocking = this.sharedFlag("Pause While Blocking", true);
   private final SliderSetting rotationSmoothing = this.slider("Rotation-smoothing", 0.0, 0.0, 100.0, 1.0, "%");
   private final SliderSetting showTargetOpacity = this.slider("Show-target-opacity", 25.0, 0.0, 100.0, 1.0, "%");
   private final ButtonSetting showReachRing = this.flag("Show-reach-ring", false);
   private final DescriptionSetting blinkNote = this.desc("Blink autoblocks only works in Hypixel");
   private final DescriptionSetting targetHeader = this.desc("Target settings");
   private final ButtonSetting legit = this.flag("Legit", false);
   private final ButtonSetting requireClick = this.flag("Require-click", false);
   private final ButtonSetting requireSword = this.flag("Require-Sword", true);
   private final ButtonSetting screenCheck = this.flag("Screen-check", true);
   private final ButtonSetting throughWall = this.flag("Through-wall", false);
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
   private final SliderSetting minAps = this.slider("Min-APS", 20.0, 1.0, 20.0, 0.1, "");
   private final SliderSetting maxAps = this.slider("Max-APS", 20.0, 1.0, 20.0, 0.1, "");
   private final SliderSetting attackRange = this.slider("Attack-range", 3.0, 0.0, 8.0, 0.01, "");
   private final SliderSetting swingRange = this.slider("Swing-range", 6.0, 0.0, 8.0, 0.01, "");
   private final SliderSetting switchDelay = this.slider("Switch-delay", 100.0, 0.0, 1000.0, 1.0, "ms");
   private final SliderSetting angleStep = this.slider("Angle-step", 90.0, 0.0, 180.0, 1.0, "°");
   private final SliderSetting mode = this.mode("Mode", 0, "SINGLE", "SWITCH");
   private final SliderSetting sort = this.mode("Sort", 0, "VIEW", "DISTANCE", "HEALTH", "HURT_TIME", "ARMOR");
   private final SliderSetting rotation = this.mode("Rotation", 0, "SILENT", "NO_RENDER", "LOCK", "MANUAL", "NONE");
   private final SliderSetting moveFix = this.mode("Move-fix", 0, "SILENT", "STRICT", "NONE");
   private final SliderSetting showTarget = this.mode("Show-target", 0, "BOX", "BOX_WITH_DAMAGE", "HEAD_BOX", "HEAD_BOX_WITH_DAMAGE", "RING", "NONE");
   private final SliderSetting showTargetColor = this.mode("Show-target-color", 0, "THEME", "THEME_CUSTOM", "CUSTOM");
   private final ColorSetting customColor = this.color("Custom-color", -43691);
   private final ColorSetting showTargetDamageColor = this.color("Show-target-damage-color", -57312);
   private EntityLivingBase target;
   private List<EntityLivingBase> candidates = new ArrayList<>();
   private int switchIndex;
   private long lastAttack;
   private long lastSwitch;
   private float[] pending;
   private float currentYaw;
   private float currentPitch;
   private boolean targetChanged;

   public KillAura2Module(int key) {
      super("KillAura2", Category.combat, key);
      instance = this;
      this.rebuildSettings();
   }

   @Override
   public ArrayList<Setting> getSettings() {
      this.syncClient();
      return super.getSettings();
   }

   @Override
   public ArrayList<Setting> persistedSettings() {
      ArrayList<Setting> result = new ArrayList<>(this.getSettings());

      for (List<Setting> rows : Arrays.asList(this.expoSettings, this.leaderSettings, this.flux.settings, this.xylitol.settings)) {
         for (Setting row : rows) {
            if (!result.contains(row)) {
               result.add(row);
            }
         }
      }

      return result;
   }

   public String profileSettingKey(Setting setting) {
      boolean expo = this.expoSettings.contains(setting);
      boolean leader = this.leaderSettings.contains(setting);
      if (expo && !leader) {
         return "Expo: " + setting.getName();
      } else if (leader && !expo) {
         return "Leader: " + setting.getName();
      } else if (this.flux.settings.contains(setting)) {
         return "Flux: " + setting.getName();
      } else {
         return this.xylitol.settings.contains(setting) ? "Xylitol: " + setting.getName() : setting.getName();
      }
   }

   private int clientIndex() {
      return (int)Math.round(this.clientSetting.getInput());
   }

   public boolean fluxSelected() {
      return this.clientIndex() == 2;
   }

   public boolean xylitolSelected() {
      return this.clientIndex() == 3;
   }

   private void rebuildSettings() {
      List<Setting> extras = new ArrayList<>();

      for (Setting setting : this.settings) {
         if (setting != this.clientSetting
            && !this.expoSettings.contains(setting)
            && !this.leaderSettings.contains(setting)
            && !this.flux.settings.contains(setting)
            && !this.xylitol.settings.contains(setting)) {
            extras.add(setting);
         }
      }

      this.settings.clear();
      this.settings.add(this.clientSetting);
      this.settings
         .addAll(
            this.fluxSelected()
               ? this.flux.settings
               : (this.xylitolSelected() ? this.xylitol.settings : (this.leader() ? this.leaderSettings : this.expoSettings))
         );
      this.settings.addAll(extras);
   }

   private void syncClient() {
      int wanted = this.clientIndex();
      if (wanted != this.activeClient) {
         int previous = this.activeClient;
         this.activeClient = wanted;
         this.rebuildSettings();
         this.target = null;
         this.pending = null;
         this.flux.reset();
         this.xylitol.reset();
         if (wanted == 2 || previous == 2 || wanted == 3 || previous == 3) {
            RotationManager.killAura2NoMovementFix = false;
            this.switchIndex = 0;
            this.lastAttack = this.lastSwitch = 0L;
         }
      }
   }

   private SliderSetting slider(String name, double value, double min, double max, double step, String suffix) {
      SliderSetting setting = new SliderSetting(name, "", suffix, value, min, max, step, null, null);
      this.expoSettings.add(setting);
      return setting;
   }

   private SliderSetting mode(String name, int value, String... options) {
      SliderSetting setting = new SliderSetting(name, "", "", value, 0.0, options.length - 1, 1.0, options, null);
      this.expoSettings.add(setting);
      return setting;
   }

   private ButtonSetting flag(String name, boolean value) {
      ButtonSetting setting = new ButtonSetting(name, value);
      this.expoSettings.add(setting);
      return setting;
   }

   private ColorSetting color(String name, int value) {
      ColorSetting setting = new ColorSetting(name, value, 0.0F);
      this.expoSettings.add(setting);
      return setting;
   }

   private DescriptionSetting desc(String name) {
      DescriptionSetting setting = new DescriptionSetting(name);
      this.expoSettings.add(setting);
      return setting;
   }

   private SliderSetting leaderSlider(String name, double value, double min, double max, double step, String suffix) {
      SliderSetting setting = new SliderSetting(name, "", suffix, value, min, max, step, null, null);
      this.leaderSettings.add(setting);
      return setting;
   }

   private SliderSetting leaderMode(String name, int value, String... options) {
      SliderSetting setting = new SliderSetting(name, "", "", value, 0.0, options.length - 1, 1.0, options, null);
      this.leaderSettings.add(setting);
      return setting;
   }

   private ButtonSetting leaderFlag(String name, boolean value) {
      ButtonSetting setting = new ButtonSetting(name, value);
      this.leaderSettings.add(setting);
      return setting;
   }

   private ButtonSetting sharedFlag(String name, boolean value) {
      ButtonSetting setting = new ButtonSetting(name, value);
      this.expoSettings.add(setting);
      this.leaderSettings.add(setting);
      return setting;
   }

   private boolean leader() {
      return this.clientIndex() == 1;
   }

   private int sortCode() {
      if (!this.leader()) {
         return (int)Math.round(this.sort.getInput());
      }

      switch ((int)Math.round(this.lSort.getInput())) {
         case 1:
            return 2;
         case 2:
            return 3;
         case 3:
            return 0;
         default:
            return 1;
      }
   }

   private boolean switchMode() {
      return this.leader() ? Math.round(this.lMode.getInput()) == 1L : this.modeIndex() == 1;
   }

   private int rotationCode() {
      if (!this.leader()) {
         return this.rotationIndex();
      }

      switch ((int)Math.round(this.lRotations.getInput())) {
         case 0:
            return 4;
         case 1:
            return 3;
         case 2:
         default:
            return 0;
         case 3:
            return 2;
      }
   }

   private int moveFixCode() {
      if (!this.leader()) {
         return (int)Math.round(this.moveFix.getInput());
      }

      switch ((int)Math.round(this.lMoveFix.getInput())) {
         case 1:
            return 0;
         case 2:
            return 1;
         default:
            return 2;
      }
   }

   private double smoothingValue() {
      return this.leader() ? this.lSmoothing.getInput() : this.rotationSmoothing.getInput();
   }

   private float angleStepValue() {
      return (float)(this.leader() ? this.lAngleStep.getInput() : this.angleStep.getInput());
   }

   private double attackRangeValue() {
      return this.leader() ? this.lAttackRange.getInput() : this.attackRange.getInput();
   }

   private double swingRangeValue() {
      return this.leader() ? this.lSwingRange.getInput() : this.swingRange.getInput();
   }

   private double minApsValue() {
      return this.leader() ? this.lMinCps.getInput() : this.minAps.getInput();
   }

   private double maxApsValue() {
      return this.leader() ? this.lMaxCps.getInput() : this.maxAps.getInput();
   }

   private long switchDelayValue() {
      return this.leader() ? (long)(this.lSwitchDelay.getInput() * 50.0) : (long)this.switchDelay.getInput();
   }

   private float fovValue() {
      return (float)(this.leader() ? this.lFov.getInput() : this.fov.getInput());
   }

   private boolean throughWallsValue() {
      return this.leader() ? this.lThroughWalls.isToggled() : this.throughWall.isToggled();
   }

   private boolean requireClickValue() {
      return this.leader() ? this.lRequirePress.isToggled() : this.legit.isToggled() || this.requireClick.isToggled();
   }

   private boolean weaponAllowed() {
      if (!this.leader()) {
         return !this.requireSword.isToggled() || ItemUtils.isSword(mc.field_71439_g.func_70694_bm());
      } else if (!this.lWeaponsOnly.isToggled()) {
         return true;
      } else {
         return ItemUtils.isSword(mc.field_71439_g.func_70694_bm())
            ? true
            : this.lAllowTools.isToggled() && mc.field_71439_g.func_70694_bm() != null && mc.field_71439_g.func_70694_bm().func_77973_b() instanceof ItemTool;
      }
   }

   @Override
   public Entity getTarget() {
      this.syncClient();
      return this.target;
   }

   @Override
   public String getInfo() {
      if (this.fluxSelected()) {
         return "Flux " + this.flux.modeName();
      } else if (this.xylitolSelected()) {
         return "Xylitol " + this.xylitol.modeName();
      } else {
         return this.leader() ? "Leader " + this.lMode.options[(int)Math.round(this.lMode.getInput())] : this.mode.options[(int)this.mode.getInput()];
      }
   }

   @Override
   public void onEnable() {
      this.flux.reset();
      this.xylitol.reset();
      this.target = null;
      this.candidates = new ArrayList<>();
      this.switchIndex = 0;
      this.lastAttack = 0L;
      this.lastSwitch = 0L;
      this.pending = null;
   }

   @Override
   public void onDisable() {
      this.flux.reset();
      this.xylitol.reset();
      this.target = null;
      this.pending = null;
      RotationManager.killAura2NoMovementFix = false;
   }

   @Override
   public void onPreUpdate() {
      this.syncClient();
      if (this.fluxSelected()) {
         this.updateFlux();
      } else if (this.xylitolSelected()) {
         this.updateXylitol();
      } else if (mc.field_71439_g != null && mc.field_71441_e != null) {
         RotationManager.killAura2NoMovementFix = this.moveFixCode() == 2;
         if (mc.field_71462_r == null || !this.leader() && !this.screenCheck.isToggled()) {
            this.selectTarget();
            this.updateRotation();
            this.attack();
         } else {
            this.target = null;
            this.pending = null;
         }
      } else {
         this.target = null;
         this.pending = null;
      }
   }

   private void updateXylitol() {
      this.pending = null;
      RotationManager.killAura2NoMovementFix = this.xylitol.movementFixNone();
      this.target = this.xylitol.tick();
   }

   @Override
   public void onPreMotion(MotionEvent event) {
      if (this.isEnabled() && this.xylitolSelected()) {
         this.xylitol.preMotion();
      }
   }

   @Override
   public void onPostMotion() {
      if (this.isEnabled() && this.xylitolSelected()) {
         this.xylitol.postMotion();
      }
   }

   @Override
   public void onPostPlayerInput() {
      if (this.isEnabled() && this.xylitolSelected()) {
         this.xylitol.postPlayerInput();
      }
   }

   @Override
   public boolean isFakeBlocking() {
      return this.xylitolSelected() && this.xylitol.fakeBlocking();
   }

   private void updateFlux() {
      this.pending = null;
      if (this.flux.syncPlayer() && this.flux.autoDisable.isToggled()) {
         this.disable();
      } else if (mc.field_71439_g != null
         && mc.field_71441_e != null
         && mc.field_71462_r == null
         && mc.field_71439_g.func_70089_S()
         && !mc.field_71439_g.func_175149_v()
         && mc.func_175606_aa() == mc.field_71439_g) {
         this.target = this.flux.tick();
      } else {
         this.flux.clearTarget();
         this.target = null;
      }
   }

   @SubscribeEvent
   public void onWorldUnload(Unload event) {
      if (event.world.field_72995_K) {
         if (this.fluxSelected()) {
            this.flux.reset();
            this.target = null;
         }

         if (this.xylitolSelected()) {
            this.xylitol.reset();
            this.target = null;
         }
      }
   }

   private int moveFixIndex() {
      return (int)this.moveFix.getInput();
   }

   private int rotationIndex() {
      return (int)this.rotation.getInput();
   }

   private void selectTarget() {
      EntityLivingBase previous = this.target;
      this.candidates = new ArrayList<>();
      double range = Math.max(this.attackRangeValue(), this.swingRangeValue());

      for (Object object : mc.field_71441_e.field_72996_f) {
         if (object instanceof EntityLivingBase) {
            EntityLivingBase entity = (EntityLivingBase)object;
            if (entity != mc.field_71439_g
               && !entity.field_70128_L
               && entity.field_70725_aQ == 0
               && entity.func_70089_S()
               && !(mc.field_71439_g.func_70068_e(entity) > range * range)
               && (!(this.fovValue() < 360.0) || PlayerUtils.inFov(this.fovValue(), entity))
               && (this.throughWallsValue() || RotationUtils.canSee(entity))
               && this.accepted(entity)) {
               this.candidates.add(entity);
            }
         }
      }

      if (this.candidates.isEmpty()) {
         this.target = null;
         this.pending = null;
      } else {
         this.candidates.sort(this.comparator());
         if (!this.switchMode()) {
            this.target = this.candidates.get(0);
         } else {
            long now = System.currentTimeMillis();
            if (this.target == null || !this.candidates.contains(this.target) || now - this.lastSwitch >= this.switchDelayValue()) {
               this.switchIndex = this.target == null ? 0 : (this.switchIndex + 1) % this.candidates.size();
               this.target = this.candidates.get(this.switchIndex % this.candidates.size());
               this.lastSwitch = now;
            }
         }

         this.targetChanged = this.target != previous;
         if (this.targetChanged) {
            this.lastAttack = 0L;
         }
      }
   }

   private int modeIndex() {
      return (int)this.mode.getInput();
   }

   private Comparator<EntityLivingBase> comparator() {
      switch (this.sortCode()) {
         case 1:
            return Comparator.comparingDouble(e -> mc.field_71439_g.func_70068_e(e));
         case 2:
            return Comparator.comparingDouble(EntityLivingBase::func_110143_aJ);
         case 3:
            return Comparator.comparingInt(e -> -e.field_70737_aN);
         case 4:
            return Comparator.comparingInt(EntityLivingBase::func_70658_aO);
         default:
            return Comparator.comparingDouble(this::viewAngle);
      }
   }

   private double viewAngle(EntityLivingBase entity) {
      float[] rotations = RotationUtils.toEntityBox(entity);
      if (rotations == null) {
         return Double.MAX_VALUE;
      }

      double yaw = Math.abs(MathHelper.func_76142_g(rotations[0] - mc.field_71439_g.field_70177_z));
      double pitch = Math.abs(rotations[1] - mc.field_71439_g.field_70125_A);
      return yaw * yaw + pitch * pitch;
   }

   private Vec3 leaderAimPoint() {
      int mode = (int)Math.round(this.lRotationMode.getInput());
      if (mode == 1) {
         return new Vec3(this.target.field_70165_t, this.target.field_70163_u + this.target.func_70047_e() * 0.5, this.target.field_70161_v);
      }

      if (mode == 2) {
         Vec3 visible = RotationUtils.visiblePoint(this.target);
         if (visible != null) {
            return visible;
         }
      }

      AxisAlignedBB box = this.target.func_174813_aQ();
      return new Vec3(
         (box.field_72340_a + box.field_72336_d) / 2.0, (box.field_72338_b + box.field_72337_e) / 2.0, (box.field_72339_c + box.field_72334_f) / 2.0
      );
   }

   private boolean accepted(EntityLivingBase entity) {
      if (!(entity instanceof EntityPlayer)) {
         if (entity instanceof EntitySilverfish) {
            return this.leader() ? this.lSilverfish.isToggled() : this.silverfishes.isToggled();
         }

         if (entity instanceof EntityIronGolem) {
            return this.leader() ? this.lGolems.isToggled() : this.golems.isToggled();
         }

         if (!(entity instanceof EntityDragon) && !(entity instanceof EntityWither)) {
            if (entity instanceof EntityAnimal) {
               return this.leader() ? this.lAnimals.isToggled() : this.animals.isToggled();
            } else if (entity instanceof EntityMob) {
               return this.leader() ? this.lMobs.isToggled() : this.mobs.isToggled();
            } else {
               return false;
            }
         } else {
            return this.leader() ? this.lBosses.isToggled() : this.bosses.isToggled();
         }
      } else {
         EntityPlayer player = (EntityPlayer)entity;
         if (!this.leader()) {
            String name = player.func_70005_c_().toLowerCase();
            boolean friend = Friends.friends.contains(name) || Friends.isFriend(player.func_70005_c_());
            boolean enemy = Friends.enemies.contains(name) || Friends.isEnemy(player.func_70005_c_());
            if (friend) {
               return this.friends.isToggled();
            }

            if (enemy) {
               return this.enemies.isToggled();
            }
         }

         if (!Hypixel.sameTeam(player) || (this.leader() ? this.lTeams.isToggled() : this.teammates.isToggled())) {
            if (!BotCheck.isBot(player) || (this.leader() ? this.lBotCheck.isToggled() : this.bots.isToggled())) {
               return this.leader() ? this.lPlayers.isToggled() : this.players.isToggled();
            } else {
               return false;
            }
         } else {
            return false;
         }
      }
   }

   private void updateRotation() {
      if (this.target != null && this.rotationCode() != 4) {
         float[] wanted = this.leader() ? RotationUtils.toVec(this.leaderAimPoint()) : RotationUtils.toEntityBox(this.target);
         if (wanted == null) {
            this.pending = null;
         } else {
            float yaw = wanted[0];
            float pitch = wanted[1];
            if (this.smoothingValue() <= 0.0) {
               double step = Math.max(1.0, this.angleStepValue());
               this.currentYaw = approach(this.currentYaw, yaw, (float)step);
               this.currentPitch = approach(this.currentPitch, pitch, (float)step);
            } else {
               float fraction = (float)(Math.max(5.0, this.smoothingValue()) / 100.0);
               this.currentYaw = this.currentYaw + MathHelper.func_76142_g(yaw - this.currentYaw) * fraction;
               this.currentPitch = this.currentPitch + (pitch - this.currentPitch) * fraction;
            }

            float[] fixed = RotationUtils.fixSensitivity(this.currentYaw, this.currentPitch, RotationManager.lastYaw, RotationManager.lastPitch);
            this.currentYaw = fixed[0];
            this.currentPitch = fixed[1];
            this.pending = new float[]{this.currentYaw, this.currentPitch};
            if (this.rotationCode() == 2) {
               mc.field_71439_g.field_70177_z = this.currentYaw;
               mc.field_71439_g.field_70125_A = this.currentPitch;
            }
         }
      } else {
         this.pending = null;
      }
   }

   private static float approach(float from, float to, float step) {
      float diff = MathHelper.func_76142_g(to - from);
      return Math.abs(diff) <= step ? to : from + Math.signum(diff) * step;
   }

   private boolean blocking() {
      return PlayerUtils.isBlocking() ? true : mc.field_71462_r == null && mc.field_71474_y.field_74313_G.func_151470_d() && PlayerUtils.holdingSword();
   }

   @Override
   public float[] getRotations(float yaw, float pitch) {
      if (!this.isEnabled() || this.fluxSelected()) {
         return null;
      } else if (this.xylitolSelected()) {
         return this.xylitol.pendingRotation();
      } else {
         return this.target != null && this.pending != null && this.rotationCode() != 4 ? new float[]{this.pending[0], this.pending[1]} : null;
      }
   }

   private void attack() {
      if (this.target != null) {
         if (this.weaponAllowed()) {
            if (!this.pauseWhileBlocking.isToggled() || !this.blocking()) {
               boolean click = Mouse.isButtonDown(0);
               if (!this.requireClickValue() || click) {
                  long now = System.currentTimeMillis();
                  double min = Math.min(this.minApsValue(), this.maxApsValue());
                  double max = Math.max(this.minApsValue(), this.maxApsValue());
                  double aps = min + Math.random() * (max - min);
                  long interval = (long)(1000.0 / Math.max(0.1, aps));
                  if (now - this.lastAttack >= interval) {
                     double distance = mc.field_71439_g.func_70068_e(this.target);
                     double reach = this.attackRangeValue();
                     if (distance <= reach * reach) {
                        PlayerUtils.attack(this.target, false);
                        this.lastAttack = now;
                     } else if (distance <= this.swingRangeValue() * this.swingRangeValue()) {
                        PlayerUtils.swing(false, true);
                        this.lastAttack = now;
                     }
                  }
               }
            }
         }
      }
   }

   @SubscribeEvent
   public void onRenderWorld(RenderWorldLastEvent event) {
      if (this.isEnabled() && mc.field_71439_g != null) {
         if (this.xylitolSelected()) {
            this.xylitol.render(event.partialTicks);
         } else if (!this.fluxSelected()) {
            if (this.showReachRing.isToggled()) {
               Render3D.ring(
                  mc.field_71439_g.field_70165_t,
                  mc.field_71439_g.func_174813_aQ().field_72338_b + 0.01,
                  mc.field_71439_g.field_70161_v,
                  this.attackRangeValue(),
                  90,
                  1.5,
                  this.color(255),
                  false
               );
            }

            if (this.target != null) {
               int color = this.targetColor();
               int style = (int)this.showTarget.getInput();
               float partial = event.partialTicks;
               if (style == 0 || style == 1) {
                  Render3D.entityBox(this.target, 2, color, partial);
               } else if (style == 2 || style == 3) {
                  AxisAlignedBB box = this.target.func_174813_aQ();
                  AxisAlignedBB head = new AxisAlignedBB(
                     box.field_72340_a, box.field_72337_e - 0.45, box.field_72339_c, box.field_72336_d, box.field_72337_e, box.field_72334_f
                  );
                  RenderManager rm = mc.func_175598_ae();
                  head = head.func_72317_d(-rm.field_78730_l, -rm.field_78731_m, -rm.field_78728_n);
                  float alpha = (float)(this.showTargetOpacity.getInput() / 100.0);
                  float r = (color >> 16 & 0xFF) / 255.0F;
                  float g = (color >> 8 & 0xFF) / 255.0F;
                  float b = (color & 0xFF) / 255.0F;
                  GlStateManager.func_179147_l();
                  GlStateManager.func_179120_a(770, 771, 1, 0);
                  GlStateManager.func_179090_x();
                  GlStateManager.func_179097_i();
                  GlStateManager.func_179132_a(false);
                  Render3D.filledBox(head.func_72314_b(0.02, 0.02, 0.02), r, g, b, alpha);
                  GlStateManager.func_179098_w();
                  GlStateManager.func_179126_j();
                  GlStateManager.func_179132_a(true);
                  GlStateManager.func_179084_k();
               } else if (style == 4) {
                  AxisAlignedBB box = this.target.func_174813_aQ();
                  Render3D.ring(
                     (box.field_72340_a + box.field_72336_d) / 2.0,
                     box.field_72338_b + 0.01,
                     (box.field_72339_c + box.field_72334_f) / 2.0,
                     Math.max(0.4, (box.field_72336_d - box.field_72340_a) * 0.7),
                     80,
                     1.5,
                     color,
                     false
                  );
               }
            }
         }
      }
   }

   private int targetColor() {
      int alpha = (int)(this.showTargetOpacity.getInput() / 100.0 * 255.0);
      if (this.target.field_70737_aN <= 5 || this.showTarget.getInput() != 1.0 && this.showTarget.getInput() != 3.0) {
         if (this.showTargetColor.getInput() == 2.0) {
            return RenderUtils.withAlpha(this.customColor.customColor(), alpha);
         } else {
            return this.showTargetColor.getInput() == 1.0
               ? RenderUtils.withAlpha(Theme.scheme().primaryContainer, alpha)
               : RenderUtils.withAlpha(Theme.scheme().primary, alpha);
         }
      } else {
         return RenderUtils.withAlpha(this.showTargetDamageColor.customColor(), alpha);
      }
   }

   private int color(int alpha) {
      return RenderUtils.withAlpha(Theme.scheme().primary, alpha);
   }
}
