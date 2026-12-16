package xyz.daikirai.module;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.DescriptionSetting;
import xyz.daikirai.module.setting.Setting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.module.movement.NoSlowModule;
import xyz.daikirai.module.other.CountdownModule;
import xyz.daikirai.module.render.WeaponWispsModule;
import xyz.daikirai.module.render.RainReflectionsModule;
import net.minecraft.client.renderer.EntityRenderer;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.relauncher.ReflectionHelper;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class ModuleManager {
    public static final List<Module> modules = new ArrayList<Module>();
    public static ClickGuiModule gui;
    public static CommandLineModule commandLine;
    public static ChatCommandsModule chatCommands;
    public static IrcModule irc;
    public static SettingsModule settings;
    public static AssistantModule assistant;
    public static HudModule hud;
    public static final List<Module> enabledModules = new ArrayList<Module>();
    public static final List<Module> afterDisableQueue = new ArrayList<Module>();
    public static final List<Module> closet = new ArrayList<Module>();
    public static final List<Module> hudOrder = new ArrayList<Module>();
    private static final java.util.Set<String> CLOSET = new java.util.HashSet<String>(java.util.Arrays.asList(
            "AutoClicker", "AimAssist", "Backtrack", "ClickAssist", "Hitbox", "Hit Select", "Jump Reset", "Reach", "Reduce",
            "Velocity", "WTap", "Sprint", "AutoBlockin", "AutoTool", "Delay Remover", "FastMine", "FastPlace", "GhostHand",
            "NoRotate", "AntiBot", "Weather", "BreakProgress", "AutoRequeue", "AutoWho", "Bed Wars", "Sky Wars", "AntiCheat",
            "Chat Bypass", "Hit Particles", "Latency Alerts", "Chat Commands", "IRC", "Bridge Assist"));
    private static final List<Module> linked = new ArrayList<Module>();

    private ModuleManager() {
    }

    public static void init() {
        // The frosted HUD backdrops share one capture per frame; the ticker has to exist before
        // the first render tick, so install it here rather than lazily from a renderer.
        xyz.daikirai.gui.onyx.render.Blur.install();
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(new xyz.daikirai.gui.onyx.render.HudBlur());
        JsonArray arr = new JsonParser().parse(new InputStreamReader(
                ModuleManager.class.getResourceAsStream("/assets/clickgui/modules.json"), StandardCharsets.UTF_8)).getAsJsonArray();
        for (JsonElement e : arr) {
            JsonObject o = e.getAsJsonObject();
            Module m;
            if (!o.get("failed").isJsonNull()) {
                m = new xyz.daikirai.module.render.ShadersModule(0);
            } else {
                String name = o.get("name").getAsString();
                Category cat = Category.valueOf(o.get("category").getAsString());
                int key = o.get("key").getAsInt();
                if (name.equals(ClickGuiModule.NAME)) {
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
                } else if (name.equals(xyz.daikirai.script.ScriptManager.MANAGER_NAME) && cat == Category.scripts) {
                    m = new ScriptManagerModule(cat, key);
                    linked.add(m);
                } else if (name.equals(xyz.daikirai.client.Profiles.MANAGER_NAME) && cat == Category.profiles) {
                    m = new ProfileManagerModule(cat, key);
                    linked.add(m);
                } else if (name.equals("Fake Chat")) {
                    m = new FakeChatModule(cat, key);
                } else if (name.equals("IME Compatibility")) {
                    m = new xyz.daikirai.module.client.ImeCompatibilityModule(key);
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
                    hud = (HudModule) m;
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
        if (notifications != null) notifications.enable();
        Module targetHud = get("TargetHUD");
        if (targetHud != null) {
            targetHud.enable();
        }
        for (String on : new String[]{"Block Animation", "IME Compatibility"}) {
            Module m = get(on);
            if (m != null) m.enable();
        }
    }

    private static Module render(String name, int key) {
        switch (name) {
            case "HUD": return new HudModule(key);
            case "AntiDebuff": return new xyz.daikirai.module.render.AntiDebuffModule(key);
            case "AntiShuffle": return new xyz.daikirai.module.render.AntiShuffleModule(key);
            case "BedESP": return new xyz.daikirai.module.render.BedESPModule(key);
            case "BreakProgress": return new xyz.daikirai.module.render.BreakProgressModule(key);
            case "Chams": return new xyz.daikirai.module.render.ChamsModule(key);
            case "ChestESP": return new xyz.daikirai.module.render.ChestESPModule(key);
            case "Damage Tags": return new xyz.daikirai.module.render.DamageTagsModule(key);
            case "Extend Camera": return new xyz.daikirai.module.render.ExtendCameraModule(key);
            case "Extra Bobbing": return new xyz.daikirai.module.render.ExtraBobbingModule(key);
            case "Fall View": return new xyz.daikirai.module.render.FallViewModule(key);
            case "Indicators": return new xyz.daikirai.module.render.IndicatorsModule(key);
            case "ItemESP": return new xyz.daikirai.module.render.ItemESPModule(key);
            case "MobESP": return new xyz.daikirai.module.render.MobESPModule(key);
            case "Nametags": return new xyz.daikirai.module.render.NametagsModule(key);
            case "NoCameraClip": return new xyz.daikirai.module.render.NoCameraClipModule(key);
            case "NoHurtCam": return new xyz.daikirai.module.render.NoHurtCamModule(key);
            case "PlayerESP": return new xyz.daikirai.module.render.PlayerESPModule(key);
            case "Radar": return new xyz.daikirai.module.render.RadarModule(key);
            case "TargetHUD": return new xyz.daikirai.module.render.TargetHudModule(key);
            case "PotionHUD": return new xyz.daikirai.module.render.PotionHudModule(key);
            case "Health Hearts": return new xyz.daikirai.module.render.HealthHeartsModule(key);
            case "ArrayList": return new xyz.daikirai.module.render.ArrayListModule(key);
            case "SilenceFix": return new xyz.daikirai.module.render.SilenceFixModule(key);
            case "Zoom": return new xyz.daikirai.module.render.ZoomModule(key);
            case "Skybox": return new xyz.daikirai.module.render.SkyboxModule(key);
            case "Tracers": return new xyz.daikirai.module.render.TracersModule(key);
            case "Trajectories": return new xyz.daikirai.module.render.TrajectoriesModule(key);
            case "Xray": return new xyz.daikirai.module.render.XrayModule(key);
            case "Weather": return new xyz.daikirai.module.world.WeatherModule(key);
            case "Rain": return new xyz.daikirai.module.world.RainModule(key);
            case "White Drizzle": return new xyz.daikirai.module.render.WhiteDrizzleModule(key);
            case "Weather Color": return new xyz.daikirai.module.render.WeatherColorModule(key);
            case "Sprint": return new xyz.daikirai.module.movement.SprintModule(key);
            case "AutoRequeue": return new xyz.daikirai.module.minigames.AutoRequeueModule(key);
            case "Stop Motion": return new xyz.daikirai.module.movement.StopMotionModule(key);
            case "Limbo": return new xyz.daikirai.module.network.LimboModule(key);
            case "Delay Remover": return new xyz.daikirai.module.player.DelayRemoverModule(key);
            case "GhostHand": return new xyz.daikirai.module.player.GhostHandModule(key);
            case "KeepSprint": return new xyz.daikirai.module.movement.KeepSprintModule(key);
            case "NoRotate": return new xyz.daikirai.module.player.NoRotateModule(key);
            case "AutoWho": return new xyz.daikirai.module.minigames.AutoWhoModule(key);
            case "Latency Alerts": return new xyz.daikirai.module.other.LatencyAlertsModule(key);
            case "VPN Status": return new xyz.daikirai.module.network.VpnStatusModule(key);
            case "Timer": return new xyz.daikirai.module.movement.TimerModule(key);
            case "AutoJump": return new xyz.daikirai.module.player.AutoJumpModule(key);
            case "AutoTool": return new xyz.daikirai.module.player.AutoToolModule(key);
            case "AutoSwap": return new xyz.daikirai.module.player.AutoSwapModule(key);
            case "FastPlace": return new xyz.daikirai.module.player.FastPlaceModule(key);
            case "Scaffold": return new xyz.daikirai.module.player.ScaffoldModule(key);
            case "Scaffold2": return new xyz.daikirai.module.player.Scaffold2Module(key);
            case "Tower": return new xyz.daikirai.module.player.TowerModule(key);
            case "Reach": return new xyz.daikirai.module.combat.ReachModule(key);
            case "Hitbox": return new xyz.daikirai.module.combat.HitboxModule(key);
            case "SafeWalk": return new xyz.daikirai.module.player.SafeWalkModule(key);
            case "Eagle": return new xyz.daikirai.module.player.EagleModule(key);
            case "AntiVoid": return new xyz.daikirai.module.player.AntiVoidModule(key);
            case "Teleport": return new xyz.daikirai.module.movement.TeleportModule(key);
            case "45 Jump": return new xyz.daikirai.module.movement.Jump45Module(key);
            case "Dolphin": return new xyz.daikirai.module.movement.DolphinModule(key);
            case "Hit Particles": return new xyz.daikirai.module.other.HitParticlesModule(key);
            case "Duels Stats": return new xyz.daikirai.module.minigames.DuelsStatsModule(key);
            case "Bridge Info": return new xyz.daikirai.module.minigames.BridgeInfoModule(key);
            case "Sumo Fences": return new xyz.daikirai.module.minigames.SumoFencesModule(key);
            case "AntiBot": return new xyz.daikirai.module.world.AntiBotModule(key);
            case "Reduce": return new xyz.daikirai.module.combat.ReduceModule(key);
            case "Boost": return new xyz.daikirai.module.movement.BoostModule(key);
            case "TPAura": return new xyz.daikirai.module.combat.TPAuraModule(key);
            case "Velocity": return new xyz.daikirai.module.combat.VelocityModule(key);
            case "Velocity2": return new xyz.daikirai.module.combat.Velocity2Module(key);
            case "Stasis": return new xyz.daikirai.module.movement.StasisModule(key);
            case "Fly": return new xyz.daikirai.module.movement.FlyModule(key);
            case "WTap": return new xyz.daikirai.module.combat.WTapModule(key);
            case "Speed": return new xyz.daikirai.module.movement.SpeedModule(key);
            case "FastMine": return new xyz.daikirai.module.player.FastMineModule(key);
            case "AntiFireball": return new xyz.daikirai.module.player.AntiFireballModule(key);
            case "Jump Reset": return new xyz.daikirai.module.combat.JumpResetModule(key);
            case "Water Bucket": return new xyz.daikirai.module.player.WaterBucketModule(key);
            case "AutoClicker": return new xyz.daikirai.module.combat.AutoClickerModule(key);
            case "ClickAssist": return new xyz.daikirai.module.combat.ClickAssistModule(key);
            case "NoFall": return new xyz.daikirai.module.player.NoFallModule(key);
            case "AutoLadder": return new xyz.daikirai.module.player.AutoLadderModule(key);
            case "AimAssist": return new xyz.daikirai.module.combat.AimAssistModule(key);
            case "Hit Select": return new xyz.daikirai.module.combat.HitSelectModule(key);
            case "Fake Lag": return new xyz.daikirai.module.network.FakeLagModule(key);
            case "AntiAFK": return new xyz.daikirai.module.player.AntiAFKModule(key);
            case "Blink": return new xyz.daikirai.module.network.BlinkModule(key);
            case "VClip": return new xyz.daikirai.module.movement.VClipModule(key);
            case "AutoBlock": return new xyz.daikirai.module.combat.AutoBlockModule(key);
            case "AutoBlock2": return new xyz.daikirai.module.combat.AutoBlock2Module(key);
            case "AutoGapple": return new xyz.daikirai.module.combat.AutoGappleModule(key);
            case "AutoRod": return new xyz.daikirai.module.combat.AutoRodModule(key);
            case "AntiKnockback": return new xyz.daikirai.module.combat.AntiKnockbackModule(key);
            case "Displace": return new xyz.daikirai.module.combat.DisplaceModule(key);
            case "KillAura": return new xyz.daikirai.module.combat.KillAuraModule(key);
            case "KillAura2": return new xyz.daikirai.module.combat.KillAura2Module(key);
            case "Bhop": return new xyz.daikirai.module.movement.BhopModule(key);
            case "InvMove": return new xyz.daikirai.module.movement.InvMoveModule(key);
            case "Disabler": return new xyz.daikirai.module.network.DisablerModule(key);
            case "ESP": return new xyz.daikirai.module.render.EspModule(key);
            case "Target ESP": return new xyz.daikirai.module.render.TargetEspModule(key);
            case "Glow ESP": return new xyz.daikirai.module.render.GlowEspModule(key);
            case "Ambience": return new xyz.daikirai.render.furiah.module.ambience.FuriahAmbienceModule(key);
            case "Camera": return new xyz.daikirai.module.render.CameraModule(key);
            case "Long Jump": return new xyz.daikirai.module.movement.LongJumpModule(key);
            case "NoSlow": return new xyz.daikirai.module.movement.NoSlowModule(key);
            case "TargetStrafe": return new xyz.daikirai.module.movement.TargetStrafeModule(key);
            case "AutoBlockin": return new xyz.daikirai.module.player.AutoBlockinModule(key);
            case "AutoPlace": return new xyz.daikirai.module.player.AutoPlaceModule(key);
            case "BedAura": return new xyz.daikirai.module.player.BedAuraModule(key);
            case "BedAura2": return new xyz.daikirai.module.player.BedAura2Module(key);
            case "Freecam": return new xyz.daikirai.module.player.FreecamModule(key);
            case "InvManager": return new xyz.daikirai.module.player.InvManagerModule(key);
            case "InvManager2": return new xyz.daikirai.module.player.InvManager2Module(key);
            case "ChestStealer": return new xyz.daikirai.module.player.ChestStealerModule(key);
            case "ChestAura": return new xyz.daikirai.module.player.ChestAuraModule(key);
            case "Backtrack": return new xyz.daikirai.module.network.BacktrackModule(key);
            case "Freeze": return new xyz.daikirai.module.network.FreezeModule(key);
            case "Lag Range": return new xyz.daikirai.module.network.LagRangeModule(key);
            case "Bed Wars": return new xyz.daikirai.module.minigames.BedWarsModule(key);
            case "Teams": return new xyz.daikirai.module.minigames.TeamsModule(key);            case "Murder Mystery": return new xyz.daikirai.module.minigames.MurderMysteryModule(key);
            case "Sky Wars": return new xyz.daikirai.module.minigames.SkyWarsModule(key);
            case "Speed Builders": return new xyz.daikirai.module.minigames.SpeedBuildersModule(key);
            case "AntiCheat": return new xyz.daikirai.module.other.AntiCheatModule(key);
            case "Music Player": return new xyz.daikirai.music.MusicModule(key);
            case xyz.daikirai.module.render.MusicLyricsModule.NAME: return new xyz.daikirai.module.render.MusicLyricsModule(key);
            case xyz.daikirai.module.render.LyricCardModule.NAME: return new xyz.daikirai.module.render.LyricCardModule(key);
            case xyz.daikirai.module.render.BlockRateModule.NAME: return new xyz.daikirai.module.render.BlockRateModule(key);
            case "Watermark": return new xyz.daikirai.module.render.WatermarkModule(key);
            case "Low Health": return new xyz.daikirai.module.render.LowHealthModule(key);
            case "Keybinds": return new xyz.daikirai.module.render.KeybindsModule(key);
            case "Notifications": return new xyz.daikirai.module.render.NotificationsModule(key);
            case "Notification Center": return new xyz.daikirai.module.render.NotificationCenterModule(key);
            case "CustomGui": return new xyz.daikirai.module.render.CustomGuiModule(key);
            case "Freelook": return new xyz.daikirai.module.render.FreelookModule(key);
            case "Friendswine": return new xyz.daikirai.module.render.JellyModule(key);
            case "AutoRodNew": return new xyz.daikirai.module.combat.AutoRodNewModule(key);
            case "Bridge Assist": return new xyz.daikirai.module.player.BridgeAssistModule(key);
            case "Better Chat": return new xyz.daikirai.module.render.BetterChatModule(key);
            case "JumpCircles": return new xyz.daikirai.module.render.JumpCirclesModule(key);
            case "BlockOverlay": return new xyz.daikirai.module.render.BlockOverlayModule(key);
            case "Fireball Predict": return new xyz.daikirai.module.render.FireballPredictModule(key);
            case "Strength Timer": return new xyz.daikirai.module.render.StrengthTimerModule(key);
            case "Clock": return new xyz.daikirai.module.render.ClockModule(key);
            case CountdownModule.NAME: return new CountdownModule(key);
            case GameLogModule.NAME: return new GameLogModule(key);
            case "Halo": return new xyz.daikirai.module.render.HaloModule(key);
            case "Flag Detector": return new xyz.daikirai.module.player.FlagDetectorModule(key);
            case "ChinaHat": return new xyz.daikirai.module.render.ChinaHatModule(key);
            case "Fog Blur": return new xyz.daikirai.module.render.FogBlurModule(key);
            case "Projectile Effects": return new xyz.daikirai.module.render.ProjectileEffectsModule(key);
            case "Haze Filter": return new xyz.daikirai.module.render.HazeFilterModule(key);
            case "Warp Transition": return new xyz.daikirai.module.render.WarpTransitionModule(key);
            case "Chunk Animation": return new xyz.daikirai.module.render.ChunkAnimationModule(key);
            case "Block Animation": return new xyz.daikirai.module.render.BlockAnimationModule(key);
            case "Floating Fog": return new xyz.daikirai.module.render.FloatingFogModule(key);
            case RainReflectionsModule.NAME: return new RainReflectionsModule(key);
            case xyz.daikirai.module.render.ModelModifierModule.NAME: return new xyz.daikirai.module.render.ModelModifierModule(key);
            case xyz.daikirai.module.render.RainGlassModule.NAME: return new xyz.daikirai.module.render.RainGlassModule(key);
            case WeaponWispsModule.NAME: return new WeaponWispsModule(key);
            case "Cinematic": return new xyz.daikirai.module.render.CinematicModule(key);
            case "Meteors": return new xyz.daikirai.module.render.MeteorsModule(key);
            case "Hit Afterimage": return new xyz.daikirai.module.render.HitAfterimageModule(key);
            case "Hit Effect": return new xyz.daikirai.module.render.FuriahHitEffectModule(key);
            case "Victory Effect": return new xyz.daikirai.module.render.VictoryEffectModule(key);
            case "Trails": return new xyz.daikirai.module.render.TrailsModule(key);
            case "Wings": return new xyz.daikirai.module.render.WingsModule(key);
            case "HandOutline": return new xyz.daikirai.module.render.HandOutlineModule(key);
            case "WeaponModel": return new xyz.daikirai.module.render.WeaponModelModule(key);
            default: return null;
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
            return new xyz.daikirai.module.setting.ColorSetting(name,
                    s.has("value") && !s.get("value").isJsonNull() ? s.get("value").getAsInt() : 0xFFFFFFFF, 0.0F);
        }
        String[] options = null;
        if (s.has("options") && !s.get("options").isJsonNull()) {
            JsonArray a = s.getAsJsonArray("options");
            options = new String[a.size()];
            for (int i = 0; i < options.length; i++) options[i] = a.get(i).getAsString();
        }
        HashMap<Double, String> labels = null;
        if (s.has("labels") && !s.get("labels").isJsonNull()) {
            labels = new HashMap<Double, String>();
            for (Map.Entry<String, JsonElement> l : s.getAsJsonObject("labels").entrySet()) {
                labels.put(Double.parseDouble(l.getKey()), l.getValue().getAsString());
            }
        }
        return new SliderSetting(name,
                s.has("prefix") && !s.get("prefix").isJsonNull() ? s.get("prefix").getAsString() : "",
                s.has("suffix") && !s.get("suffix").isJsonNull() ? s.get("suffix").getAsString() : "",
                s.get("value").getAsDouble(),
                s.get("min").getAsDouble(), s.get("max").getAsDouble(), s.get("step").getAsDouble(), options, labels);
    }

    private static final Map<String, Module> byName = new HashMap<String, Module>();
    private static final Map<String, Module> byLowerName = new HashMap<String, Module>();
    public static final Map<String, List<String>> categories = new HashMap<String, List<String>>();

    public static void add(Module m) {
        modules.add(m);
        hudOrder.add(m);
        byName.put(m.getName(), m);
        byLowerName.put(m.getName().toLowerCase(), m);
        categories.computeIfAbsent(m.moduleCategory().name(), k -> new ArrayList<String>()).add(m.getName());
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
        return module == null && WeaponWispsModule.LEGACY_NAME.equals(name)
                ? byName.get(WeaponWispsModule.NAME) : module;
    }

    public static Module script(String name) {
        Module m = get(name);
        return m == null || m.isProfile() ? null : m;
    }

    public static Module getIgnoreCase(String name) {
        Module module = byLowerName.get(name.toLowerCase());
        return module == null && WeaponWispsModule.LEGACY_NAME.equalsIgnoreCase(name)
                ? byName.get(WeaponWispsModule.NAME) : module;
    }

    public static Module enabled(String name) {
        Module m = get(name);
        if (m instanceof NoSlowModule && NoSlowModule.requiresVanillaItemUse()) {
            return null;
        }
        return m != null && m.isEnabled() ? m : null;
    }

    public static Setting setting(Module m, String name) {
        for (Setting s : m.getSettings()) {
            if (s.getName().equals(name)) return s;
        }
        throw new IllegalStateException(m.getName() + " has no setting " + name);
    }
}
