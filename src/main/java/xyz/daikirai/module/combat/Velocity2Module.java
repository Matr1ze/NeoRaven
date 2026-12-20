package xyz.daikirai.module.combat;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.boss.EntityDragon;
import net.minecraft.entity.boss.EntityWither;
import net.minecraft.entity.monster.EntityMob;
import net.minecraft.entity.passive.EntityAnimal;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.network.INetHandler;
import net.minecraft.network.Packet;
import net.minecraft.network.play.server.S12PacketEntityVelocity;
import net.minecraft.network.play.server.S19PacketEntityStatus;
import net.minecraft.network.play.server.S27PacketExplosion;
import net.minecraftforge.client.event.MouseEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent.ClientTickEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent.Phase;
import xyz.daikirai.client.BotCheck;
import xyz.daikirai.client.Friends;
import xyz.daikirai.client.Hypixel;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.Setting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.util.PlayerUtils;

public final class Velocity2Module extends Module {
   private static final Minecraft mc = Minecraft.func_71410_x();
   public static Velocity2Module instance;
   private static final int CLIENT_EXPO = 0;
   private static final int CLIENT_AMUNIX = 1;
   private static final int CLIENT_LEADER = 2;
   private final SliderSetting clientSetting = new SliderSetting("Client", "", "", 2.0, 0.0, 2.0, 1.0, new String[]{"Expo", "Amunix", "Leader"}, null);
   private final List<Setting> expoSettings = new ArrayList<>();
   private final List<Setting> amunixSettings = new ArrayList<>();
   private final List<Setting> leaderSettings = new ArrayList<>();
   private int activeClient = 2;
   private Velocity2Amunix amunix;
   private Velocity2Leader leader;
   private final ButtonSetting modifyVelocity = this.flag("Modify-velocity", false);
   private final ButtonSetting reverseVelocity = this.flag("Reverse-velocity", false);
   private final SliderSetting horizontal = this.slider("Horizontal", 100.0, 0.0, 100.0, 1.0, "%");
   private final SliderSetting vertical = this.slider("Vertical", 100.0, 0.0, 100.0, 1.0, "%");
   private final SliderSetting chance = this.slider("Chance", 100.0, 0.0, 100.0, 1.0, "%");
   private final ButtonSetting delayVelocity = this.flag("Delay-velocity", true);
   private final SliderSetting minDelayTicks = this.slider("Min-delay-ticks", 3.0, 1.0, 20.0, 1.0, "t");
   private final SliderSetting maxDelayTicks = this.slider("Max-delay-ticks", 3.0, 1.0, 20.0, 1.0, "t");
   private final ButtonSetting delayReleaseOnGround = this.flag("Delay-release-on-ground", true);
   private final ButtonSetting delayReleaseOnReduce = this.flag("Delay-release-on-reduce", true);
   private final ButtonSetting reduceVelocity = this.flag("Reduce-velocity", false);
   private final SliderSetting reduceEffectTicks = this.slider("Reduce-effect-ticks", 10.0, 0.0, 20.0, 1.0, "t");
   private final ButtonSetting disableWhileHoldingS = this.flag("Disable-while-holding-S", true);
   private final ButtonSetting requireMoving = this.flag("Require-moving", false);
   private final SliderSetting fov = this.slider("FOV", 360.0, 0.0, 360.0, 1.0, "");
   private final ButtonSetting players = this.flag("Players", true);
   private final ButtonSetting mobs = this.flag("Mobs", false);
   private final ButtonSetting animals = this.flag("Animals", false);
   private final ButtonSetting bosses = this.flag("Bosses", false);
   private final ButtonSetting friends = this.flag("Friends", false);
   private final ButtonSetting enemies = this.flag("Enemies", true);
   private final ButtonSetting teammates = this.flag("Teammates", false);
   private final ButtonSetting bots = this.flag("Bots", false);
   private final List<Velocity2Module.Held> held = new ArrayList<>();
   private int reduceTicks;
   private boolean reduced;

   public Velocity2Module(int key) {
      super("Velocity2", Category.combat, key);
      instance = this;
      this.amunix = new Velocity2Amunix(this, this.amunixSettings);
      this.leader = new Velocity2Leader(this, this.leaderSettings);
      this.rebuildSettings();
   }

   @Override
   public ArrayList<Setting> getSettings() {
      this.syncClient();
      return super.getSettings();
   }

   private int clientIndex() {
      return (int)Math.round(this.clientSetting.getInput());
   }

   private void rebuildSettings() {
      List<Setting> extras = new ArrayList<>();

      for (Setting setting : this.settings) {
         if (setting != this.clientSetting
            && !this.expoSettings.contains(setting)
            && !this.amunixSettings.contains(setting)
            && !this.leaderSettings.contains(setting)) {
            extras.add(setting);
         }
      }

      this.settings.clear();
      this.settings.add(this.clientSetting);
      int client = this.clientIndex();
      if (client == 1) {
         this.settings.addAll(this.amunixSettings);
      } else if (client == 2) {
         this.settings.addAll(this.leaderSettings);
      } else {
         this.settings.addAll(this.expoSettings);
      }

      this.settings.addAll(extras);
   }

   private void syncClient() {
      int wanted = this.clientIndex();
      if (wanted != this.activeClient) {
         this.clear();
         this.amunix.reset();
         this.leader.reset();
         this.activeClient = wanted;
         this.rebuildSettings();
      }
   }

   public int delayTicks() {
      int max = 0;

      for (Velocity2Module.Held entry : this.held) {
         max = Math.max(max, Math.max(0, entry.ticks));
      }

      if (this.clientIndex() == 1) {
         max = Math.max(max, this.amunix.delayRemaining());
      } else if (this.clientIndex() == 2) {
         max = Math.max(max, this.leader.delayRemaining());
      }

      return max;
   }

   public int delayPackets() {
      int packets = this.held.size();
      if (this.clientIndex() == 1 && this.amunix.holding()) {
         packets++;
      } else if (this.clientIndex() == 2 && this.leader.holding()) {
         packets++;
      }

      return packets;
   }

   public boolean delaying() {
      if (this.clientIndex() == 1) {
         return this.amunix.holding();
      } else {
         return this.clientIndex() == 2 ? this.leader.holding() : !this.held.isEmpty();
      }
   }

   private SliderSetting slider(String name, double value, double min, double max, double step, String suffix) {
      SliderSetting setting = new SliderSetting(name, "", suffix, value, min, max, step, null, null);
      this.expoSettings.add(setting);
      return setting;
   }

   private ButtonSetting flag(String name, boolean value) {
      ButtonSetting setting = new ButtonSetting(name, value);
      this.expoSettings.add(setting);
      return setting;
   }

   @Override
   public void onDisable() {
      this.clear();
      if (this.amunix != null) {
         this.amunix.reset();
      }

      if (this.leader != null) {
         this.leader.reset();
      }
   }

   private void clear() {
      this.held.clear();
      this.reduceTicks = 0;
      this.reduced = false;
   }

   @Override
   public String getInfo() {
      if (this.clientIndex() == 1) {
         return this.amunix.info();
      } else if (this.clientIndex() == 2) {
         return this.leader.info();
      } else if (this.modifyVelocity.isToggled()) {
         String h = (this.reverseVelocity.isToggled() ? "§m" : "") + (int)this.horizontal.getInput() + "%";
         return h + " " + (int)this.vertical.getInput() + "%";
      } else if (this.delayVelocity.isToggled()) {
         return "Delay " + (int)this.minDelayTicks.getInput() + "-" + (int)this.maxDelayTicks.getInput();
      } else {
         return this.reduceVelocity.isToggled() ? "Reduce" : null;
      }
   }

   @Override
   public void onPostPlayerInput() {
      if (this.clientIndex() == 1) {
         this.amunix.postInput();
      } else if (this.clientIndex() == 2) {
         this.leader.postInput();
      }
   }

   @Override
   public float[] getRotations(float yaw, float pitch) {
      if (this.clientIndex() == 1) {
         return this.amunix.rotations(yaw, pitch);
      } else {
         return this.clientIndex() == 2 ? this.leader.rotations(yaw, pitch) : null;
      }
   }

   @Override
   public boolean onReceivePacket(Packet packet, INetHandler handler) {
      if (mc.field_71439_g == null) {
         return true;
      }

      int client = this.clientIndex();
      if (client == 2) {
         if (packet instanceof S19PacketEntityStatus) {
            this.leader.onStatus((S19PacketEntityStatus)packet);
            return true;
         }

         if (packet instanceof S27PacketExplosion) {
            this.leader.onExplosion((S27PacketExplosion)packet);
            return true;
         }
      }

      if (!(packet instanceof S12PacketEntityVelocity)) {
         return true;
      }

      S12PacketEntityVelocity velocity = (S12PacketEntityVelocity)packet;
      if (velocity.func_149412_c() != mc.field_71439_g.func_145782_y()) {
         return true;
      }

      if (client == 1) {
         return this.amunix.onVelocity(velocity);
      }

      if (client == 2) {
         return this.leader.onVelocity(velocity);
      }

      if (this.reduceVelocity.isToggled()) {
         this.reduceTicks = (int)this.reduceEffectTicks.getInput();
         this.reduced = false;
      }

      boolean holdingS = this.disableWhileHoldingS.isToggled() && GameSettings.func_100015_a(mc.field_71474_y.field_74368_y);
      boolean modify = this.modifyVelocity.isToggled() && !holdingS && (!this.requireMoving.isToggled() || PlayerUtils.isMoving()) && this.hasTarget();
      if (modify && this.horizontal.getInput() == 0.0 && this.vertical.getInput() == 0.0) {
         return false;
      } else {
         boolean jumpResetConflict = ModuleManager.enabled("Jump Reset") != null && mc.field_71439_g.field_70122_E;
         if (this.delayVelocity.isToggled() && !jumpResetConflict) {
            int delay = (int)Math.round(
               this.minDelayTicks.getInput() + Math.random() * Math.max(0.0, this.maxDelayTicks.getInput() - this.minDelayTicks.getInput())
            );
            this.held.add(new Velocity2Module.Held(velocity, delay, modify));
            return false;
         } else if (modify) {
            this.apply(velocity, true);
            return false;
         } else {
            return true;
         }
      }
   }

   private void apply(S12PacketEntityVelocity velocity, boolean modify) {
      double scaleH = modify ? this.horizontal.getInput() / 100.0 : 1.0;
      double scaleV = modify ? this.vertical.getInput() / 100.0 : 1.0;
      if (modify && this.reverseVelocity.isToggled()) {
         scaleH = -scaleH;
      }

      mc.field_71439_g.field_70159_w = velocity.func_149411_d() / 8000.0 * scaleH;
      mc.field_71439_g.field_70181_x = velocity.func_149410_e() / 8000.0 * scaleV;
      mc.field_71439_g.field_70179_y = velocity.func_149409_f() / 8000.0 * scaleH;
   }

   @SubscribeEvent
   public void onTick(ClientTickEvent e) {
      if (e.phase == Phase.END) {
         this.syncClient();
         if (mc.field_71439_g == null) {
            this.clear();
            this.amunix.reset();
            this.leader.reset();
         } else if (this.clientIndex() == 1) {
            this.amunix.tick();
         } else if (this.clientIndex() == 2) {
            this.leader.tick();
            this.leader.attackWindow();
            this.leader.airPushWindow();
         } else {
            this.reduceTicks = Math.max(0, this.reduceTicks - 1);
            if (!this.held.isEmpty()) {
               boolean holdingS = this.disableWhileHoldingS.isToggled() && GameSettings.func_100015_a(mc.field_71474_y.field_74368_y);
               boolean inLiquid = mc.field_71439_g.func_70090_H() || mc.field_71439_g.func_180799_ab();

               for (int i = this.held.size() - 1; i >= 0; i--) {
                  Velocity2Module.Held entry = this.held.get(i);
                  entry.ticks--;
                  boolean release = entry.ticks <= 0
                     || this.delayReleaseOnGround.isToggled() && mc.field_71439_g.field_70122_E
                     || this.delayReleaseOnReduce.isToggled() && this.reduced
                     || holdingS
                     || inLiquid;
                  if (release) {
                     this.apply(entry.packet, entry.modify);
                     this.held.remove(i);
                  }
               }
            }
         }
      }
   }

   @SubscribeEvent
   public void onMouse(MouseEvent e) {
      if (this.clientIndex() == 1) {
         this.amunix.onMouse(e);
      } else if (this.clientIndex() == 2) {
         this.leader.onMouse(e);
      } else if (this.reduceVelocity.isToggled() && this.reduceTicks > 0) {
         if (e.button == 0 && e.buttonstate && mc.field_71462_r == null) {
            if (mc.field_71439_g.func_70051_ag()) {
               EntityLivingBase target = this.nearestTarget(3.0);
               if (target != null) {
                  e.setCanceled(true);
                  PlayerUtils.attack(target, false);
                  mc.field_71439_g.field_70159_w *= 0.6;
                  mc.field_71439_g.field_70179_y *= 0.6;
                  mc.field_71439_g.func_70031_b(false);
                  this.reduced = true;
               }
            }
         }
      }
   }

   private EntityLivingBase nearestTarget(double range) {
      EntityLivingBase best = null;
      double bestDistance = range * range;

      for (Object object : mc.field_71441_e.field_73010_i) {
         EntityPlayer player = (EntityPlayer)object;
         if (player != mc.field_71439_g && player.field_70725_aQ == 0 && !player.field_70128_L && this.accepted(player)) {
            double distance = mc.field_71439_g.func_70068_e(player);
            if (distance <= bestDistance) {
               bestDistance = distance;
               best = player;
            }
         }
      }

      return best;
   }

   private boolean hasTarget() {
      if (this.fov.getInput() != 360.0 && this.fov.getInput() <= 0.0) {
         return false;
      }

      for (Object object : mc.field_71441_e.field_72996_f) {
         if (object instanceof EntityLivingBase) {
            EntityLivingBase entity = (EntityLivingBase)object;
            if (entity != mc.field_71439_g
               && !entity.field_70128_L
               && entity.field_70725_aQ == 0
               && !(mc.field_71439_g.func_70068_e(entity) > 100.0)
               && (!(this.fov.getInput() < 360.0) || PlayerUtils.inFov((float)this.fov.getInput(), entity))
               && this.accepted(entity)) {
               return true;
            }
         }
      }

      return false;
   }

   private boolean accepted(EntityLivingBase entity) {
      if (!(entity instanceof EntityPlayer)) {
         if (entity instanceof EntityDragon || entity instanceof EntityWither) {
            return this.bosses.isToggled();
         } else if (entity instanceof EntityAnimal) {
            return this.animals.isToggled();
         } else {
            return entity instanceof EntityMob ? this.mobs.isToggled() : false;
         }
      } else {
         EntityPlayer player = (EntityPlayer)entity;
         String name = player.func_70005_c_().toLowerCase();
         boolean friend = Friends.friends.contains(name) || Friends.isFriend(player.func_70005_c_());
         boolean enemy = Friends.enemies.contains(name) || Friends.isEnemy(player.func_70005_c_());
         if (friend) {
            return this.friends.isToggled();
         } else if (enemy) {
            return this.enemies.isToggled();
         } else if (Hypixel.sameTeam(player) && !this.teammates.isToggled()) {
            return false;
         } else {
            return BotCheck.isBot(player) && !this.bots.isToggled() ? false : this.players.isToggled();
         }
      }
   }

   private static final class Held {
      final S12PacketEntityVelocity packet;
      int ticks;
      final boolean modify;

      Held(S12PacketEntityVelocity packet, int ticks, boolean modify) {
         this.packet = packet;
         this.ticks = ticks;
         this.modify = modify;
      }
   }
}
