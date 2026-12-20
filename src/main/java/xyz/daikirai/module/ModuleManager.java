package xyz.daikirai.module;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;
import net.minecraftforge.common.MinecraftForge;
import xyz.daikirai.gui.onyx.render.Blur;
import xyz.daikirai.gui.onyx.render.HudBlur;
import xyz.daikirai.module.client.ImeCompatibilityModule;
import xyz.daikirai.module.combat.AimAssistModule;
import xyz.daikirai.module.combat.AntiKnockbackModule;
import xyz.daikirai.module.combat.AutoBlock2Module;
import xyz.daikirai.module.combat.AutoBlockModule;
import xyz.daikirai.module.combat.AutoClickerModule;
import xyz.daikirai.module.combat.AutoGappleModule;
import xyz.daikirai.module.combat.AutoRodModule;
import xyz.daikirai.module.combat.AutoRodNewModule;
import xyz.daikirai.module.combat.ClickAssistModule;
import xyz.daikirai.module.combat.DisplaceModule;
import xyz.daikirai.module.combat.HitSelectModule;
import xyz.daikirai.module.combat.HitboxModule;
import xyz.daikirai.module.combat.JumpResetModule;
import xyz.daikirai.module.combat.KillAura2Module;
import xyz.daikirai.module.combat.KillAuraModule;
import xyz.daikirai.module.combat.ReachModule;
import xyz.daikirai.module.combat.ReduceModule;
import xyz.daikirai.module.combat.TPAuraModule;
import xyz.daikirai.module.combat.Velocity2Module;
import xyz.daikirai.module.combat.VelocityModule;
import xyz.daikirai.module.combat.WTapModule;
import xyz.daikirai.module.minigames.AutoRequeueModule;
import xyz.daikirai.module.minigames.AutoWhoModule;
import xyz.daikirai.module.minigames.BedWarsModule;
import xyz.daikirai.module.minigames.BridgeInfoModule;
import xyz.daikirai.module.minigames.DuelsStatsModule;
import xyz.daikirai.module.minigames.MurderMysteryModule;
import xyz.daikirai.module.minigames.SkyWarsModule;
import xyz.daikirai.module.minigames.SpeedBuildersModule;
import xyz.daikirai.module.minigames.SumoFencesModule;
import xyz.daikirai.module.minigames.TeamsModule;
import xyz.daikirai.module.movement.BhopModule;
import xyz.daikirai.module.movement.BoostModule;
import xyz.daikirai.module.movement.DolphinModule;
import xyz.daikirai.module.movement.FlyModule;
import xyz.daikirai.module.movement.InvMoveModule;
import xyz.daikirai.module.movement.Jump45Module;
import xyz.daikirai.module.movement.KeepSprintModule;
import xyz.daikirai.module.movement.LongJumpModule;
import xyz.daikirai.module.movement.NoSlowModule;
import xyz.daikirai.module.movement.SpeedModule;
import xyz.daikirai.module.movement.SprintModule;
import xyz.daikirai.module.movement.StasisModule;
import xyz.daikirai.module.movement.StopMotionModule;
import xyz.daikirai.module.movement.TargetStrafeModule;
import xyz.daikirai.module.movement.TeleportModule;
import xyz.daikirai.module.movement.TimerModule;
import xyz.daikirai.module.movement.VClipModule;
import xyz.daikirai.module.network.BacktrackModule;
import xyz.daikirai.module.network.BlinkModule;
import xyz.daikirai.module.network.DisablerModule;
import xyz.daikirai.module.network.FakeLagModule;
import xyz.daikirai.module.network.FreezeModule;
import xyz.daikirai.module.network.LagRangeModule;
import xyz.daikirai.module.network.LimboModule;
import xyz.daikirai.module.network.VpnStatusModule;
import xyz.daikirai.module.other.AntiCheatModule;
import xyz.daikirai.module.other.CountdownModule;
import xyz.daikirai.module.other.HitParticlesModule;
import xyz.daikirai.module.other.LatencyAlertsModule;
import xyz.daikirai.module.player.AntiAFKModule;
import xyz.daikirai.module.player.AntiFireballModule;
import xyz.daikirai.module.player.AntiVoidModule;
import xyz.daikirai.module.player.AutoBlockinModule;
import xyz.daikirai.module.player.AutoJumpModule;
import xyz.daikirai.module.player.AutoLadderModule;
import xyz.daikirai.module.player.AutoPlaceModule;
import xyz.daikirai.module.player.AutoSwapModule;
import xyz.daikirai.module.player.AutoToolModule;
import xyz.daikirai.module.player.BedAuraModule;
import xyz.daikirai.module.player.BridgeAssistModule;
import xyz.daikirai.module.player.ChestAuraModule;
import xyz.daikirai.module.player.ChestStealerModule;
import xyz.daikirai.module.player.DelayRemoverModule;
import xyz.daikirai.module.player.FastMineModule;
import xyz.daikirai.module.player.FastPlaceModule;
import xyz.daikirai.module.player.FlagDetectorModule;
import xyz.daikirai.module.player.FreecamModule;
import xyz.daikirai.module.player.GhostHandModule;
import xyz.daikirai.module.player.InvManager2Module;
import xyz.daikirai.module.player.InvManagerModule;
import xyz.daikirai.module.player.NoFallModule;
import xyz.daikirai.module.player.NoRotateModule;
import xyz.daikirai.module.player.SafeWalkModule;
import xyz.daikirai.module.player.Scaffold2Module;
import xyz.daikirai.module.player.ScaffoldModule;
import xyz.daikirai.module.player.TowerModule;
import xyz.daikirai.module.player.WaterBucketModule;
import xyz.daikirai.module.render.AntiDebuffModule;
import xyz.daikirai.module.render.AntiShuffleModule;
import xyz.daikirai.module.render.ArrayListModule;
import xyz.daikirai.module.render.BedESPModule;
import xyz.daikirai.module.render.BetterChatModule;
import xyz.daikirai.module.render.BlockAnimationModule;
import xyz.daikirai.module.render.BlockOverlayModule;
import xyz.daikirai.module.render.BlockRateModule;
import xyz.daikirai.module.render.BreakProgressModule;
import xyz.daikirai.module.render.CameraModule;
import xyz.daikirai.module.render.ChamsModule;
import xyz.daikirai.module.render.ChestESPModule;
import xyz.daikirai.module.render.ChinaHatModule;
import xyz.daikirai.module.render.ChunkAnimationModule;
import xyz.daikirai.module.render.CinematicModule;
import xyz.daikirai.module.render.ClockModule;
import xyz.daikirai.module.render.CustomGuiModule;
import xyz.daikirai.module.render.DamageTagsModule;
import xyz.daikirai.module.render.EspModule;
import xyz.daikirai.module.render.ExtendCameraModule;
import xyz.daikirai.module.render.ExtraBobbingModule;
import xyz.daikirai.module.render.FallViewModule;
import xyz.daikirai.module.render.FireballPredictModule;
import xyz.daikirai.module.render.FloatingFogModule;
import xyz.daikirai.module.render.FogBlurModule;
import xyz.daikirai.module.render.FreelookModule;
import xyz.daikirai.module.render.FuriahHitEffectModule;
import xyz.daikirai.module.render.GlowEspModule;
import xyz.daikirai.module.render.HaloModule;
import xyz.daikirai.module.render.HandOutlineModule;
import xyz.daikirai.module.render.HazeFilterModule;
import xyz.daikirai.module.render.HealthHeartsModule;
import xyz.daikirai.module.render.HitAfterimageModule;
import xyz.daikirai.module.render.IndicatorsModule;
import xyz.daikirai.module.render.ItemESPModule;
import xyz.daikirai.module.render.JellyModule;
import xyz.daikirai.module.render.JumpCirclesModule;
import xyz.daikirai.module.render.KeybindsModule;
import xyz.daikirai.module.render.LowHealthModule;
import xyz.daikirai.module.render.LyricCardModule;
import xyz.daikirai.module.render.MeteorsModule;
import xyz.daikirai.module.render.MobESPModule;
import xyz.daikirai.module.render.ModelModifierModule;
import xyz.daikirai.module.render.MusicLyricsModule;
import xyz.daikirai.module.render.NametagsModule;
import xyz.daikirai.module.render.NoCameraClipModule;
import xyz.daikirai.module.render.NoHurtCamModule;
import xyz.daikirai.module.render.NotificationCenterModule;
import xyz.daikirai.module.render.NotificationsModule;
import xyz.daikirai.module.render.PlayerESPModule;
import xyz.daikirai.module.render.PotionHudModule;
import xyz.daikirai.module.render.ProjectileEffectsModule;
import xyz.daikirai.module.render.RadarModule;
import xyz.daikirai.module.render.RainGlassModule;
import xyz.daikirai.module.render.RainReflectionsModule;
import xyz.daikirai.module.render.ShadersModule;
import xyz.daikirai.module.render.SilenceFixModule;
import xyz.daikirai.module.render.SkyboxModule;
import xyz.daikirai.module.render.StrengthTimerModule;
import xyz.daikirai.module.render.TargetEspModule;
import xyz.daikirai.module.render.TargetHudModule;
import xyz.daikirai.module.render.TracersModule;
import xyz.daikirai.module.render.TrailsModule;
import xyz.daikirai.module.render.TrajectoriesModule;
import xyz.daikirai.module.render.VictoryEffectModule;
import xyz.daikirai.module.render.WarpTransitionModule;
import xyz.daikirai.module.render.WatermarkModule;
import xyz.daikirai.module.render.WeaponWispsModule;
import xyz.daikirai.module.render.WeatherColorModule;
import xyz.daikirai.module.render.WhiteDrizzleModule;
import xyz.daikirai.module.render.WingsModule;
import xyz.daikirai.module.render.XrayModule;
import xyz.daikirai.module.render.ZoomModule;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.ColorSetting;
import xyz.daikirai.module.setting.DescriptionSetting;
import xyz.daikirai.module.setting.Setting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.module.world.AntiBotModule;
import xyz.daikirai.module.world.RainModule;
import xyz.daikirai.module.world.WeatherModule;
import xyz.daikirai.music.MusicModule;
import xyz.daikirai.render.furiah.module.ambience.FuriahAmbienceModule;

public final class ModuleManager {
   public static final List<Module> modules = new ArrayList<>();
   public static ClickGuiModule gui;
   public static CommandLineModule commandLine;
   public static ChatCommandsModule chatCommands;
   public static IrcModule irc;
   public static SettingsModule settings;
   public static AssistantModule assistant;
   public static HudModule hud;
   public static final List<Module> enabledModules = new ArrayList<>();
   public static final List<Module> afterDisableQueue = new ArrayList<>();
   public static final List<Module> closet = new ArrayList<>();
   public static final List<Module> hudOrder = new ArrayList<>();
   private static final Set<String> CLOSET = new HashSet<>(
      Arrays.asList(
         "AutoClicker",
         "AimAssist",
         "Backtrack",
         "ClickAssist",
         "Hitbox",
         "Hit Select",
         "Jump Reset",
         "Reach",
         "Reduce",
         "Velocity",
         "WTap",
         "Sprint",
         "AutoBlockin",
         "AutoTool",
         "Delay Remover",
         "FastMine",
         "FastPlace",
         "GhostHand",
         "NoRotate",
         "AntiBot",
         "Weather",
         "BreakProgress",
         "AutoRequeue",
         "AutoWho",
         "Bed Wars",
         "Sky Wars",
         "AntiCheat",
         "Chat Bypass",
         "Hit Particles",
         "Latency Alerts",
         "Chat Commands",
         "IRC",
         "Bridge Assist"
      )
   );
   private static final List<Module> linked = new ArrayList<>();
   private static final Map<String, Module> byName = new HashMap<>();
   private static final Map<String, Module> byLowerName = new HashMap<>();
   public static final Map<String, List<String>> categories = new HashMap<>();

   private ModuleManager() {
   }

   public static void init() {
      Blur.install();
      MinecraftForge.EVENT_BUS.register(new HudBlur());

      for (JsonElement e : new JsonParser()
         .parse(new InputStreamReader(ModuleManager.class.getResourceAsStream("/assets/clickgui/modules.json"), StandardCharsets.UTF_8))
         .getAsJsonArray()) {
         JsonObject o = e.getAsJsonObject();
         Module m;
         if (!o.get("failed").isJsonNull()) {
            m = new ShadersModule(0);
         } else {
            String name = o.get("name").getAsString();
            Category cat = Category.valueOf(o.get("category").getAsString());
            int key = o.get("key").getAsInt();
            if (name.equals("Click GUI")) {
               m = gui = new ClickGuiModule(key);
            } else if (name.equals("Command Line")) {
               m = commandLine = new CommandLineModule(key);
            } else if (name.equals("Chat Commands")) {
               m = chatCommands = new ChatCommandsModule(key);
            } else if (name.equals("IRC")) {
               m = irc = new IrcModule(key);
            } else if (name.equals("Settings")) {
               m = settings = new SettingsModule(key);
            } else if (name.equals("Assistant")) {
               m = assistant = new AssistantModule(key);
            } else if (name.equals("Manager") && cat == Category.scripts) {
               m = new ScriptManagerModule(cat, key);
               linked.add(m);
            } else if (name.equals("Manager") && cat == Category.profiles) {
               m = new ProfileManagerModule(cat, key);
               linked.add(m);
            } else if (name.equals("Fake Chat")) {
               m = new FakeChatModule(cat, key);
            } else if (name.equals("IME Compatibility")) {
               m = new ImeCompatibilityModule(key);
            } else if ((m = render(name, key)) != null) {
               linked.add(m);
            } else {
               m = new Module(name, cat, key);
            }

            m.noToggle = o.get("noToggle").getAsBoolean();
            m.hidden = o.get("hidden").getAsBoolean();
            m.lite = o.get("lite").getAsBoolean();

            for (JsonElement se : o.getAsJsonArray("settings")) {
               JsonObject spec = se.getAsJsonObject();
               Setting row = setting(spec);
               if (m == gui && spec.has("style")) {
                  gui.registerStyleSetting(spec.get("style").getAsString(), row);
               } else {
                  m.registerSetting(row);
               }
            }

            if (name.equals("HUD")) {
               hud = (HudModule)m;
            }
         }

         add(m);
         if (CLOSET.contains(m.getName())) {
            closet.add(m);
         }
      }

      gui.link();
      commandLine.link();
      chatCommands.link();
      irc.link();
      settings.link();
      assistant.link();

      for (Module m : linked) {
         m.link();
      }

      get("AntiBot").enable();
      get("Chat Commands").enable();
      get("Sprint").enable();
      Module watermark = get("Watermark");
      if (watermark != null) {
         watermark.enable();
      }

      Module keybinds = get("Keybinds");
      if (keybinds != null) {
         keybinds.enable();
      }

      Module customGui = get("CustomGui");
      if (customGui != null) {
         customGui.enable();
      }

      Module notifications = get("Notifications");
      if (notifications != null) {
         notifications.enable();
      }

      Module targetHud = get("TargetHUD");
      if (targetHud != null) {
         targetHud.enable();
      }

      for (String on : new String[]{"Block Animation", "IME Compatibility"}) {
         Module m = get(on);
         if (m != null) {
            m.enable();
         }
      }
   }

   private static Module render(String name, int key) {
      switch (name) {
         case "HUD":
            return new HudModule(key);
         case "AntiDebuff":
            return new AntiDebuffModule(key);
         case "AntiShuffle":
            return new AntiShuffleModule(key);
         case "BedESP":
            return new BedESPModule(key);
         case "BreakProgress":
            return new BreakProgressModule(key);
         case "Chams":
            return new ChamsModule(key);
         case "ChestESP":
            return new ChestESPModule(key);
         case "Damage Tags":
            return new DamageTagsModule(key);
         case "Extend Camera":
            return new ExtendCameraModule(key);
         case "Extra Bobbing":
            return new ExtraBobbingModule(key);
         case "Fall View":
            return new FallViewModule(key);
         case "Indicators":
            return new IndicatorsModule(key);
         case "ItemESP":
            return new ItemESPModule(key);
         case "MobESP":
            return new MobESPModule(key);
         case "Nametags":
            return new NametagsModule(key);
         case "NoCameraClip":
            return new NoCameraClipModule(key);
         case "NoHurtCam":
            return new NoHurtCamModule(key);
         case "PlayerESP":
            return new PlayerESPModule(key);
         case "Radar":
            return new RadarModule(key);
         case "TargetHUD":
            return new TargetHudModule(key);
         case "PotionHUD":
            return new PotionHudModule(key);
         case "Health Hearts":
            return new HealthHeartsModule(key);
         case "ArrayList":
            return new ArrayListModule(key);
         case "SilenceFix":
            return new SilenceFixModule(key);
         case "Zoom":
            return new ZoomModule(key);
         case "Skybox":
            return new SkyboxModule(key);
         case "Tracers":
            return new TracersModule(key);
         case "Trajectories":
            return new TrajectoriesModule(key);
         case "Xray":
            return new XrayModule(key);
         case "Weather":
            return new WeatherModule(key);
         case "Rain":
            return new RainModule(key);
         case "White Drizzle":
            return new WhiteDrizzleModule(key);
         case "Weather Color":
            return new WeatherColorModule(key);
         case "Sprint":
            return new SprintModule(key);
         case "AutoRequeue":
            return new AutoRequeueModule(key);
         case "Stop Motion":
            return new StopMotionModule(key);
         case "Limbo":
            return new LimboModule(key);
         case "Delay Remover":
            return new DelayRemoverModule(key);
         case "GhostHand":
            return new GhostHandModule(key);
         case "KeepSprint":
            return new KeepSprintModule(key);
         case "NoRotate":
            return new NoRotateModule(key);
         case "AutoWho":
            return new AutoWhoModule(key);
         case "Latency Alerts":
            return new LatencyAlertsModule(key);
         case "VPN Status":
            return new VpnStatusModule(key);
         case "Timer":
            return new TimerModule(key);
         case "AutoJump":
            return new AutoJumpModule(key);
         case "AutoTool":
            return new AutoToolModule(key);
         case "AutoSwap":
            return new AutoSwapModule(key);
         case "FastPlace":
            return new FastPlaceModule(key);
         case "Scaffold":
            return new ScaffoldModule(key);
         case "Scaffold2":
            return new Scaffold2Module(key);
         case "Tower":
            return new TowerModule(key);
         case "Reach":
            return new ReachModule(key);
         case "Hitbox":
            return new HitboxModule(key);
         case "SafeWalk":
            return new SafeWalkModule(key);
         case "AntiVoid":
            return new AntiVoidModule(key);
         case "Teleport":
            return new TeleportModule(key);
         case "45 Jump":
            return new Jump45Module(key);
         case "Dolphin":
            return new DolphinModule(key);
         case "Hit Particles":
            return new HitParticlesModule(key);
         case "Duels Stats":
            return new DuelsStatsModule(key);
         case "Bridge Info":
            return new BridgeInfoModule(key);
         case "Sumo Fences":
            return new SumoFencesModule(key);
         case "AntiBot":
            return new AntiBotModule(key);
         case "Reduce":
            return new ReduceModule(key);
         case "Boost":
            return new BoostModule(key);
         case "TPAura":
            return new TPAuraModule(key);
         case "Velocity":
            return new VelocityModule(key);
         case "Velocity2":
            return new Velocity2Module(key);
         case "Stasis":
            return new StasisModule(key);
         case "Fly":
            return new FlyModule(key);
         case "WTap":
            return new WTapModule(key);
         case "Speed":
            return new SpeedModule(key);
         case "FastMine":
            return new FastMineModule(key);
         case "AntiFireball":
            return new AntiFireballModule(key);
         case "Jump Reset":
            return new JumpResetModule(key);
         case "Water Bucket":
            return new WaterBucketModule(key);
         case "AutoClicker":
            return new AutoClickerModule(key);
         case "ClickAssist":
            return new ClickAssistModule(key);
         case "NoFall":
            return new NoFallModule(key);
         case "AutoLadder":
            return new AutoLadderModule(key);
         case "AimAssist":
            return new AimAssistModule(key);
         case "Hit Select":
            return new HitSelectModule(key);
         case "Fake Lag":
            return new FakeLagModule(key);
         case "AntiAFK":
            return new AntiAFKModule(key);
         case "Blink":
            return new BlinkModule(key);
         case "VClip":
            return new VClipModule(key);
         case "AutoBlock":
            return new AutoBlockModule(key);
         case "AutoBlock2":
            return new AutoBlock2Module(key);
         case "AutoGapple":
            return new AutoGappleModule(key);
         case "AutoRod":
            return new AutoRodModule(key);
         case "AntiKnockback":
            return new AntiKnockbackModule(key);
         case "Displace":
            return new DisplaceModule(key);
         case "KillAura":
            return new KillAuraModule(key);
         case "KillAura2":
            return new KillAura2Module(key);
         case "Bhop":
            return new BhopModule(key);
         case "InvMove":
            return new InvMoveModule(key);
         case "Disabler":
            return new DisablerModule(key);
         case "ESP":
            return new EspModule(key);
         case "Target ESP":
            return new TargetEspModule(key);
         case "Glow ESP":
            return new GlowEspModule(key);
         case "Ambience":
            return new FuriahAmbienceModule(key);
         case "Camera":
            return new CameraModule(key);
         case "Long Jump":
            return new LongJumpModule(key);
         case "NoSlow":
            return new NoSlowModule(key);
         case "TargetStrafe":
            return new TargetStrafeModule(key);
         case "AutoBlockin":
            return new AutoBlockinModule(key);
         case "AutoPlace":
            return new AutoPlaceModule(key);
         case "BedAura":
            return new BedAuraModule(key);
         case "Freecam":
            return new FreecamModule(key);
         case "InvManager":
            return new InvManagerModule(key);
         case "InvManager2":
            return new InvManager2Module(key);
         case "ChestStealer":
            return new ChestStealerModule(key);
         case "ChestAura":
            return new ChestAuraModule(key);
         case "Backtrack":
            return new BacktrackModule(key);
         case "Freeze":
            return new FreezeModule(key);
         case "Lag Range":
            return new LagRangeModule(key);
         case "Bed Wars":
            return new BedWarsModule(key);
         case "Teams":
            return new TeamsModule(key);
         case "Murder Mystery":
            return new MurderMysteryModule(key);
         case "Sky Wars":
            return new SkyWarsModule(key);
         case "Speed Builders":
            return new SpeedBuildersModule(key);
         case "AntiCheat":
            return new AntiCheatModule(key);
         case "Music Player":
            return new MusicModule(key);
         case "Music Lyrics":
            return new MusicLyricsModule(key);
         case "Lyric Card":
            return new LyricCardModule(key);
         case "Block Rate":
            return new BlockRateModule(key);
         case "Watermark":
            return new WatermarkModule(key);
         case "Low Health":
            return new LowHealthModule(key);
         case "Keybinds":
            return new KeybindsModule(key);
         case "Notifications":
            return new NotificationsModule(key);
         case "Notification Center":
            return new NotificationCenterModule(key);
         case "CustomGui":
            return new CustomGuiModule(key);
         case "Freelook":
            return new FreelookModule(key);
         case "Friendswine":
            return new JellyModule(key);
         case "AutoRodNew":
            return new AutoRodNewModule(key);
         case "Bridge Assist":
            return new BridgeAssistModule(key);
         case "Better Chat":
            return new BetterChatModule(key);
         case "JumpCircles":
            return new JumpCirclesModule(key);
         case "BlockOverlay":
            return new BlockOverlayModule(key);
         case "Fireball Predict":
            return new FireballPredictModule(key);
         case "Strength Timer":
            return new StrengthTimerModule(key);
         case "Clock":
            return new ClockModule(key);
         case "Countdown":
            return new CountdownModule(key);
         case "Game Console":
            return new GameLogModule(key);
         case "Halo":
            return new HaloModule(key);
         case "Flag Detector":
            return new FlagDetectorModule(key);
         case "ChinaHat":
            return new ChinaHatModule(key);
         case "Fog Blur":
            return new FogBlurModule(key);
         case "Projectile Effects":
            return new ProjectileEffectsModule(key);
         case "Haze Filter":
            return new HazeFilterModule(key);
         case "Warp Transition":
            return new WarpTransitionModule(key);
         case "Chunk Animation":
            return new ChunkAnimationModule(key);
         case "Block Animation":
            return new BlockAnimationModule(key);
         case "Floating Fog":
            return new FloatingFogModule(key);
         case "Rain Reflections":
            return new RainReflectionsModule(key);
         case "Model Modifier":
            return new ModelModifierModule(key);
         case "Rain Glass":
            return new RainGlassModule(key);
         case "Orbit Particles":
            return new WeaponWispsModule(key);
         case "Cinematic":
            return new CinematicModule(key);
         case "Meteors":
            return new MeteorsModule(key);
         case "Hit Afterimage":
            return new HitAfterimageModule(key);
         case "Hit Effect":
            return new FuriahHitEffectModule(key);
         case "Victory Effect":
            return new VictoryEffectModule(key);
         case "Trails":
            return new TrailsModule(key);
         case "Wings":
            return new WingsModule(key);
         case "HandOutline":
            return new HandOutlineModule(key);
         default:
            return null;
      }
   }

   private static Setting setting(JsonObject s) {
      String t = s.get("t").getAsString();
      String name = s.get("name").getAsString();
      if (t.equals("toggle")) {
         return new ButtonSetting(name, s.get("value").getAsBoolean());
      }

      if (t.equals("button")) {
         return new ButtonSetting(name);
      }

      if (t.equals("desc")) {
         return new DescriptionSetting(name);
      }

      if (t.equals("color")) {
         return new ColorSetting(name, s.has("value") && !s.get("value").isJsonNull() ? s.get("value").getAsInt() : -1, 0.0F);
      }

      String[] options = null;
      if (s.has("options") && !s.get("options").isJsonNull()) {
         JsonArray a = s.getAsJsonArray("options");
         options = new String[a.size()];

         for (int i = 0; i < options.length; i++) {
            options[i] = a.get(i).getAsString();
         }
      }

      HashMap<Double, String> labels = null;
      if (s.has("labels") && !s.get("labels").isJsonNull()) {
         labels = new HashMap<>();

         for (Entry<String, JsonElement> l : s.getAsJsonObject("labels").entrySet()) {
            labels.put(Double.parseDouble(l.getKey()), l.getValue().getAsString());
         }
      }

      return new SliderSetting(
         name,
         s.has("prefix") && !s.get("prefix").isJsonNull() ? s.get("prefix").getAsString() : "",
         s.has("suffix") && !s.get("suffix").isJsonNull() ? s.get("suffix").getAsString() : "",
         s.get("value").getAsDouble(),
         s.get("min").getAsDouble(),
         s.get("max").getAsDouble(),
         s.get("step").getAsDouble(),
         options,
         labels
      );
   }

   public static void add(Module m) {
      modules.add(m);
      hudOrder.add(m);
      byName.put(m.getName(), m);
      byLowerName.put(m.getName().toLowerCase(), m);
      categories.computeIfAbsent(m.moduleCategory().name(), k -> new ArrayList<>()).add(m.getName());
   }

   public static void remove(Module m) {
      modules.remove(m);
      hudOrder.remove(m);
      byName.remove(m.getName());
      byLowerName.remove(m.getName().toLowerCase());
      List<String> list = categories.get(m.moduleCategory().name());
      if (list != null) {
         list.remove(m.getName());
      }
   }

   public static Module get(String name) {
      Module module = byName.get(name);
      return module == null && "Weapon Wisps".equals(name) ? byName.get("Orbit Particles") : module;
   }

   public static Module script(String name) {
      Module m = get(name);
      return m != null && !m.isProfile() ? m : null;
   }

   public static Module getIgnoreCase(String name) {
      Module module = byLowerName.get(name.toLowerCase());
      return module == null && "Weapon Wisps".equalsIgnoreCase(name) ? byName.get("Orbit Particles") : module;
   }

   public static Module enabled(String name) {
      Module m = get(name);
      if (m instanceof NoSlowModule && NoSlowModule.requiresVanillaItemUse()) {
         return null;
      } else {
         return m != null && m.isEnabled() ? m : null;
      }
   }

   public static Setting setting(Module m, String name) {
      for (Setting s : m.getSettings()) {
         if (s.getName().equals(name)) {
            return s;
         }
      }

      throw new IllegalStateException(m.getName() + " has no setting " + name);
   }
}
