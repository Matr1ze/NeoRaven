package xyz.daikirai.module.render;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.network.INetHandler;
import net.minecraft.network.Packet;
import net.minecraft.network.play.server.S02PacketChat;
import net.minecraft.network.play.server.S45PacketTitle;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.IChatComponent;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.Vec3;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent.ClientTickEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent.Phase;
import xyz.daikirai.client.FakePlayer;
import xyz.daikirai.client.Hypixel;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.Setting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.render.victory.ChampionsScene;
import xyz.daikirai.render.victory.VictoryPlayback;
import xyz.daikirai.render.victory.VictoryScene;

public final class VictoryEffectModule extends VisualModule {
   private static final Pattern WIN = Pattern.compile(
      "^(?:victory|you (?:win|won)(?: the game)?|your team (?:wins|won)|(?:你|您|你们|你所在的队伍|你的队伍)?(?:获得了?|取得了?)?(?:游戏)?胜利|你赢了|勝利)[!！。. ]*$", 2
   );
   private static final String NAME = "([A-Za-z0-9_]{1,16}|你|您)(?![A-Za-z0-9_])";
   private static final Pattern PASSIVE = Pattern.compile(
      "^([A-Za-z0-9_]{1,16}|你|您)(?![A-Za-z0-9_])\\s*(?:was .{1,64}? by |fell into the void while (?:escaping|fighting) |被(?=.{1,64}(?:击杀|击败|淘汰|杀死|虚空|摔死|击落|推下))|死于)\\s*([A-Za-z0-9_]{1,16}|你|您)(?![A-Za-z0-9_])",
      2
   );
   private static final Pattern ACTIVE = Pattern.compile(
      "^([A-Za-z0-9_]{1,16}|你|您)(?![A-Za-z0-9_])\\s*(?:killed |slayed |eliminated |(?:最终)?(?:击杀|击败|淘汰|杀死)了?\\s*)([A-Za-z0-9_]{1,16}|你|您)(?![A-Za-z0-9_])", 2
   );
   private static final Pattern TAGS = Pattern.compile("\\[[^\\]]{1,32}\\]\\s*");
   private final Map<String, VictoryEffectModule.Target> recent = new HashMap<>();
   private final SliderSetting mode = this.mode("Mode", 0, "Champions 2021", "Champions 2023");
   private final ButtonSetting waitForMusic = this.toggle("Wait for victory music", false);
   private final ButtonSetting debug = this.toggle("Debug", false);
   private final ButtonSetting showGiant = this.toggle("Show giant player", false);
   private VictoryPlayback playback;
   private WorldClient world;
   private VictoryEffectModule.Target finisher;
   private VictoryScene scene;
   private ChampionsScene champions;
   private long killedAt;
   private long wonAt;

   public VictoryEffectModule(int key) {
      super("Victory Effect", key);
   }

   public static VictoryEffectModule debugInstance() {
      VictoryEffectModule module = (VictoryEffectModule)ModuleManager.get("Victory Effect");
      return module != null && module.isEnabled() && module.debug.isToggled() ? module : null;
   }

   public void onPracticeKill(FakePlayer victim) {
      if (victim.field_70170_p == mc.field_71441_e && mc.field_71439_g != null) {
         long now = System.nanoTime();
         VictoryEffectModule.Target target = new VictoryEffectModule.Target();
         target.update(victim, now);
         this.startDebug(target, now);
      }
   }

   public void resetProfileSettings() {
      this.mode.setValue(this.mode.defaultValue);
      this.showGiant.set(false);
   }

   @Override
   public ArrayList<Setting> getSettings() {
      if (this.mode.getInput() == 0.0) {
         return super.getSettings();
      }

      ArrayList<Setting> rows = new ArrayList<>(super.getSettings());
      rows.remove(this.waitForMusic);
      rows.remove(this.showGiant);
      return rows;
   }

   @Override
   public ArrayList<Setting> persistedSettings() {
      return super.getSettings();
   }

   @Override
   public void onDisable() {
      this.finish();
      this.world = null;
      this.clearTargets();
   }

   private void clearTargets() {
      this.recent.clear();
      this.finisher = null;
      this.wonAt = 0L;
   }

   private void finish() {
      if (this.champions != null) {
         this.champions.dispose();
      }

      this.champions = null;
      if (this.scene != null) {
         this.scene.dispose();
      }

      this.scene = null;
      VictoryPlayback previous = this.playback;
      this.playback = null;
      if (previous != null) {
         previous.finish();
      }
   }

   @SubscribeEvent
   public void tick(ClientTickEvent event) {
      if (event.phase == Phase.END) {
         if (this.world != mc.field_71441_e) {
            if (mc.field_71441_e == null || this.playback == null || !this.playback.continuing()) {
               this.finish();
            }

            this.clearTargets();
            this.world = mc.field_71441_e;
         }

         long now = System.nanoTime();
         if (this.champions != null && this.champions.finished(now)) {
            this.finish();
         }

         if (this.scene != null && this.playback.shouldFinish(this.waitForMusic.isToggled(), this.scene.finished(now), now)) {
            this.finish();
         } else if (this.world != null && mc.field_71439_g != null) {
            if (this.champions != null) {
               this.champions.updateEntry(now, mc.field_71439_g.func_174791_d());
            }

            if (this.scene != null) {
               this.scene.resumeAfterTransfer();
               if (this.scene.checkEntry(now)) {
                  this.playback.enterEclipse(now);
               }
            }

            if (this.finisher != null && now - this.killedAt > 2500000000L) {
               this.finisher = null;
            }

            if (this.wonAt != 0L && now - this.wonAt > 1000000000L) {
               this.wonAt = 0L;
            }

            this.recent.values().removeIf(targetx -> now - targetx.lastSeen > 6000000000L);

            for (EntityPlayer player : this.world.field_73010_i) {
               if (player instanceof AbstractClientPlayer
                  && !(player instanceof FakePlayer)
                  && player != mc.field_71439_g
                  && !player.func_175149_v()
                  && !player.field_70128_L
                  && !(player.func_110143_aJ() <= 0.0F)) {
                  if (!mc.field_71439_g.func_142014_c(player) && !Hypixel.sameTeam(player)) {
                     VictoryEffectModule.Target target = this.recent.computeIfAbsent(player.func_70005_c_(), name -> new VictoryEffectModule.Target());
                     target.update((AbstractClientPlayer)player, now);
                  } else {
                     this.recent.remove(player.func_70005_c_());
                  }
               }
            }
         }
      }
   }

   @Override
   public boolean onReceivePacket(Packet packet, INetHandler handler) {
      boolean title = packet instanceof S45PacketTitle;
      IChatComponent component;
      if (title) {
         component = ((S45PacketTitle)packet).func_179805_b();
      } else {
         if (!(packet instanceof S02PacketChat) || ((S02PacketChat)packet).func_179841_c() == 2) {
            return true;
         }

         component = ((S02PacketChat)packet).func_148915_c();
      }

      if (component != null) {
         String line = EnumChatFormatting.func_110646_a(component.func_150260_c()).trim();
         mc.func_152344_a(
            () -> {
               if (this.isEnabled()
                  && this.world != null
                  && this.world == mc.field_71441_e
                  && mc.field_71439_g != null
                  && handler == mc.func_147114_u()
                  && (!this.playing() || this.debug.isToggled())) {
                  this.message(line, title);
               }
            }
         );
      }

      return true;
   }

   private void message(String line, boolean title) {
      long now = System.nanoTime();
      if (WIN.matcher(line).matches()) {
         if (this.debug.isToggled()) {
            return;
         }

         this.wonAt = now;
      } else {
         if (title || line.contains(":") || line.contains("：")) {
            return;
         }

         String text = TAGS.matcher(line).replaceAll("").trim();
         Matcher passive = PASSIVE.matcher(text);
         Matcher active = ACTIVE.matcher(text);
         String victim;
         String killer;
         if (passive.find()) {
            victim = passive.group(1);
            killer = passive.group(2);
         } else {
            if (!active.find()) {
               return;
            }

            victim = active.group(2);
            killer = active.group(1);
         }

         boolean ownKill = mc.field_71439_g.func_70005_c_().equalsIgnoreCase(killer)
            || "You".equalsIgnoreCase(killer)
            || "你".equals(killer)
            || "您".equals(killer);
         this.finisher = ownKill ? this.recent.get(victim) : null;
         this.killedAt = now;
         if (this.debug.isToggled() && this.finisher != null) {
            this.startDebug(this.finisher, now);
            return;
         }
      }

      if (this.finisher != null && this.wonAt != 0L && now - this.killedAt <= 2500000000L && now - this.wonAt <= 1000000000L) {
         this.start(now);
      }
   }

   private void startDebug(VictoryEffectModule.Target target, long now) {
      this.finisher = null;
      if (this.playback == null || this.playback.canRestart()) {
         if (!this.playing() || now - target.lastTrigger > 1000000000L) {
            this.finish();
            this.world = mc.field_71441_e;
            this.finisher = target;
            this.start(now);
         }
      }
   }

   private boolean playing() {
      return this.scene != null || this.champions != null;
   }

   public boolean replacesClouds() {
      return this.champions != null && this.world == mc.field_71441_e && this.champions.replacesClouds(System.nanoTime());
   }

   private void start(long now) {
      if (this.mode.getInput() == 1.0) {
         this.champions = new ChampionsScene(this.finisher.position, this.finisher.skin, this.finisher.slim, now);
      } else {
         this.scene = new VictoryScene(this.finisher.position, this.finisher.skin, this.finisher.slim, now);
         this.playback = new VictoryPlayback(this.scene, this.waitForMusic.isToggled(), now);
      }

      this.finisher.lastTrigger = now;
      this.finisher = null;
      this.wonAt = 0L;
   }

   @SubscribeEvent
   public void render(RenderWorldLastEvent event) {
      if (this.world == mc.field_71441_e && mc.func_175606_aa() != null) {
         if (this.champions != null) {
            this.champions.render(System.nanoTime());
         }

         if (this.scene != null) {
            this.scene.render(System.nanoTime(), this.showGiant.isToggled());
         }
      }
   }

   private static final class Target {
      long lastSeen;
      long lastTrigger;
      ResourceLocation skin;
      boolean slim;
      Vec3 position;
      Vec3 ground;

      private Target() {
      }

      void update(AbstractClientPlayer player, long now) {
         this.lastSeen = now;
         this.skin = player.func_110306_p();
         this.slim = "slim".equals(player.func_175154_l());
         this.position = player.func_174791_d();
         if (player.field_70122_E) {
            this.ground = this.position;
         }

         if (this.ground != null && this.position.field_72448_b < this.ground.field_72448_b - 4.0) {
            this.position = this.ground;
         }
      }
   }
}
