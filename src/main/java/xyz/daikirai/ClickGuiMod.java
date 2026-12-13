package xyz.daikirai;

import xyz.daikirai.client.Chat;
import xyz.daikirai.client.ChatCommands;
import xyz.daikirai.client.ClientConfig;
import xyz.daikirai.client.Hypixel;
import xyz.daikirai.client.Irc;
import xyz.daikirai.client.MiddleClickFriends;
import xyz.daikirai.client.Sounds;
import xyz.daikirai.gui.ClickGui;
import xyz.daikirai.gui.onyx.render.ClickGuiBlur;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.client.RenderDispatcher;
import xyz.daikirai.module.HudModule;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.render.weaponmodel.BlockDeltaPaths;
import xyz.daikirai.util.Zoom;
import xyz.daikirai.util.RotationManager;
import xyz.daikirai.via.ViaCompatibility;
import net.minecraft.client.Minecraft;
import net.minecraftforge.client.event.ClientChatReceivedEvent;
import net.minecraftforge.client.event.MouseEvent;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPostInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.apache.logging.log4j.LogManager;

import java.io.IOException;
import java.nio.file.Files;

@Mod(modid = "clickgui", name = "NeoRaven", version = "1.0.0", clientSideOnly = true, acceptedMinecraftVersions = "[1.8.9]")
public class ClickGuiMod {
    private static final Minecraft mc = Minecraft.getMinecraft();

    @Mod.EventHandler
    public void preInit(net.minecraftforge.fml.common.event.FMLPreInitializationEvent event) {
        xyz.daikirai.via.modern.NeoRavenModernContent.register();
    }

    @Mod.EventHandler
    public void init(FMLInitializationEvent e) {
        // Sample the config folder before anything creates it: a fresh install has no
        // "keystrokes" directory and gets the welcome screen.
        xyz.daikirai.client.FirstRun.capture();
        // The chosen UI face has to be known before the first screen rasterises a glyph.
        xyz.daikirai.client.FontPreference.load();
        xyz.daikirai.client.UiLanguage.load();
        try {
            Files.createDirectories(BlockDeltaPaths.modelDirectory());
        } catch (IOException | SecurityException error) {
            LogManager.getLogger("WeaponModel").warn("Could not create model directory at startup", error);
        }
        ModuleManager.init();
        xyz.daikirai.script.ScriptReflection.init();
        xyz.daikirai.script.ScriptEvents.bind(xyz.daikirai.script.ScriptDelegated.class);
        xyz.daikirai.lua.LuaScripts.registerManager();
        ClickGui.instance = new ClickGui();
        MinecraftForge.EVENT_BUS.register(new xyz.daikirai.lua.LuaEvents());
        ClientConfig.load();
        xyz.daikirai.account.AccountManager.instance().load();
        MinecraftForge.EVENT_BUS.register(this);
        MinecraftForge.EVENT_BUS.register(new RenderDispatcher());
        MinecraftForge.EVENT_BUS.register(new xyz.daikirai.gui.onyx.hud.ChatHudDrag());
        MinecraftForge.EVENT_BUS.register(new xyz.daikirai.gui.BlockAnimationChatEditor());
        net.minecraftforge.client.ClientCommandHandler.instance.registerCommand(new xyz.daikirai.client.KeystrokesGui.Command());
        MinecraftForge.EVENT_BUS.register(new xyz.daikirai.client.Keystrokes());
        xyz.daikirai.client.Keystrokes.instance = new xyz.daikirai.client.Keystrokes();
        xyz.daikirai.client.Keystrokes.load();
    }

    @Mod.EventHandler
    public void postInit(FMLPostInitializationEvent event) {
        ViaCompatibility.initialize(mc.mcDataDir);
    }

    private boolean pollBind(Module m) {
        return m.pollBind();
    }

    @SubscribeEvent
    public void onGuiOpen(net.minecraftforge.client.event.GuiOpenEvent event) {
        if (xyz.daikirai.client.FirstRun.pending()
                && mc.theWorld == null && event.gui instanceof net.minecraft.client.gui.GuiMainMenu) {
            event.gui = new xyz.daikirai.gui.onyx.menu.WelcomeScreen();
            System.out.println("[NeoRaven] Opening first-run setup before title screen initialization");
            return;
        }
        if (event.gui == null && ClickGuiBlur.selectClose(mc.currentScreen)) {
            if (ClickGuiBlur.deferClose()) {
                event.setCanceled(true);
                return;
            }
        } else if (mc.currentScreen instanceof xyz.daikirai.gui.onyx.OnyxClickGui && event.gui == null
                && ((xyz.daikirai.gui.onyx.OnyxClickGui) mc.currentScreen).deferClose()) {
            event.setCanceled(true);
            return;
        }
        if (mc.currentScreen instanceof xyz.daikirai.music.MusicScreen
                && event.gui == null
                && ((xyz.daikirai.music.MusicScreen) mc.currentScreen).deferClose()) {
            event.setCanceled(true);
            return;
        }
        event.gui = xyz.daikirai.gui.onyx.menu.MenuStyle.wrap(event.gui);
        event.gui = xyz.daikirai.gui.onyx.menu.SettingsStyle.wrap(event.gui);
        event.gui = xyz.daikirai.gui.onyx.menu.AndroidScreens.wrap(event.gui);
        ClickGuiBlur.screenOpening(mc.currentScreen, event.gui);
    }

    private static boolean firstTick = true;

    @SubscribeEvent
    public void onTick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) {
            return;
        }
        // Runs in menus too, so the animated window title keeps typing before a world exists.
        xyz.daikirai.client.WindowTitle.tick();
        if (xyz.daikirai.util.PacketQueue.active) {
            xyz.daikirai.util.PacketQueue.tick();
        }
        if (mc.thePlayer == null || mc.theWorld == null) {
            for (Module m : ModuleManager.modules) m.releaseBind();
            return;
        }
        if (firstTick) {
            firstTick = false;
            xyz.daikirai.script.ScriptManager.reload();
            xyz.daikirai.lua.LuaScripts.reload(false);
            xyz.daikirai.client.Profiles.loadDefault();
            Zoom.find();
        }
        boolean profileHandled = false;
        for (Module m : ModuleManager.modules) {
            if (m.moduleCategory() == Category.profiles) {
                if (profileHandled || mc.currentScreen != null || !this.pollBind(m)) continue;
                profileHandled = true;
                continue;
            }
            this.pollBind(m);
            if (mc.currentScreen instanceof ClickGui) {
                m.guiUpdate();
            }
            if (!m.isEnabled()) continue;
            m.onUpdate();
        }
        if (ModuleManager.hud.isEnabled()) {
            HudModule.sort();
        }
        Irc.tick();
        Sounds.flush();
        if (xyz.daikirai.client.KeystrokesGui.open) {
            xyz.daikirai.client.KeystrokesGui.open = false;
            mc.displayGuiScreen(new xyz.daikirai.client.KeystrokesGui());
        }
        if (mc.thePlayer.isRiding()) {
            if (RotationManager.rotating) {
                RotationManager.updateBody(RotationManager.serverYaw);
            }
            RotationManager.wasRotating = RotationManager.rotating;
            RotationManager.setLast(RotationManager.serverYaw, RotationManager.serverPitch, RotationManager.lastPitch);
        }
    }

    @SubscribeEvent
    public void onChat(ClientChatReceivedEvent e) {
        if (e.type == 2 || !Chat.inWorld()) {
            return;
        }
        String s = Chat.strip(e.message.getUnformattedText());
        if (s.isEmpty()) {
            return;
        }
        if (ChatCommands.pingSentAt > 0L) {
            ChatCommands.onChat(e, s);
        }
        for (String name : new String[]{"AntiBot", "AutoWho", "AutoRequeue", "Duels Stats", "NoFall", "Sky Wars", "Speed Builders"}) {
            Module m = ModuleManager.enabled(name);
            if (m != null) {
                m.onChat(e, s);
            }
        }
        if (s.charAt(0) == ' ') {
            boolean bedWars = ModuleManager.enabled("Bed Wars") != null;
            boolean bedEsp = ModuleManager.enabled("BedESP") != null && xyz.daikirai.module.render.BedESPModule.optimizeForBedWars.isToggled();
            boolean autoWho = ModuleManager.enabled("AutoWho") != null && xyz.daikirai.module.minigames.AutoWhoModule.runBedWarsInGame.isToggled();
            if (bedWars || bedEsp || autoWho) {
                xyz.daikirai.module.minigames.BedWarsModule.onGameStartChat(e, s, bedWars, bedEsp, autoWho);
            }
        }
                if (Hypixel.onChat(s)) {
            e.setCanceled(true);
        }
    }

    @SubscribeEvent
    public void onJoinQueue(EntityJoinWorldEvent e) {
        if (e.entity == mc.thePlayer) {
            xyz.daikirai.util.PacketQueue.onJoinWorld();
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onJoin(EntityJoinWorldEvent e) {
        if (e.entity == mc.thePlayer) {
            Hypixel.joinedAt = System.currentTimeMillis();
            Hypixel.pendingLocraw = true;
        }
    }

    @SubscribeEvent
    public void onMouse(MouseEvent e) {
        xyz.daikirai.util.ClickUtils.onMouse(e);
    }

}
