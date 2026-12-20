package xyz.daikirai;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraftforge.client.ClientCommandHandler;
import net.minecraftforge.client.event.ClientChatReceivedEvent;
import net.minecraftforge.client.event.GuiOpenEvent;
import net.minecraftforge.client.event.MouseEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.Mod.EventHandler;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPostInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent.ClientTickEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent.Phase;
import xyz.daikirai.account.AccountManager;
import xyz.daikirai.client.Chat;
import xyz.daikirai.client.ChatCommands;
import xyz.daikirai.client.ClientConfig;
import xyz.daikirai.client.FirstRun;
import xyz.daikirai.client.FontPreference;
import xyz.daikirai.client.Hypixel;
import xyz.daikirai.client.Irc;
import xyz.daikirai.client.Keystrokes;
import xyz.daikirai.client.KeystrokesGui;
import xyz.daikirai.client.Profiles;
import xyz.daikirai.client.RenderDispatcher;
import xyz.daikirai.client.Sounds;
import xyz.daikirai.client.UiLanguage;
import xyz.daikirai.client.WindowTitle;
import xyz.daikirai.gui.BlockAnimationChatEditor;
import xyz.daikirai.gui.ClickGui;
import xyz.daikirai.gui.onyx.OnyxClickGui;
import xyz.daikirai.gui.onyx.hud.ChatHudDrag;
import xyz.daikirai.gui.onyx.menu.AndroidScreens;
import xyz.daikirai.gui.onyx.menu.MenuStyle;
import xyz.daikirai.gui.onyx.menu.SettingsStyle;
import xyz.daikirai.gui.onyx.menu.WelcomeScreen;
import xyz.daikirai.gui.onyx.render.ClickGuiBlur;
import xyz.daikirai.lua.LuaEvents;
import xyz.daikirai.lua.LuaScripts;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.HudModule;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.minigames.AutoWhoModule;
import xyz.daikirai.module.minigames.BedWarsModule;
import xyz.daikirai.module.render.BedESPModule;
import xyz.daikirai.music.MusicScreen;
import xyz.daikirai.script.ScriptDelegated;
import xyz.daikirai.script.ScriptEvents;
import xyz.daikirai.script.ScriptManager;
import xyz.daikirai.script.ScriptReflection;
import xyz.daikirai.util.ClickUtils;
import xyz.daikirai.util.PacketQueue;
import xyz.daikirai.util.RotationManager;
import xyz.daikirai.util.Zoom;
import xyz.daikirai.via.ViaCompatibility;
import xyz.daikirai.via.modern.NeoRavenModernContent;

@Mod(modid = "clickgui", name = "NeoRaven", version = "1.0.0", clientSideOnly = true, acceptedMinecraftVersions = "[1.8.9]")
public class ClickGuiMod {
   private static final Minecraft mc = Minecraft.func_71410_x();
   private static boolean firstTick = true;

   @EventHandler
   public void preInit(FMLPreInitializationEvent event) {
      NeoRavenModernContent.register();
   }

   @EventHandler
   public void init(FMLInitializationEvent e) {
      FirstRun.capture();
      FontPreference.load();
      UiLanguage.load();

      ModuleManager.init();
      ScriptReflection.init();
      ScriptEvents.bind(ScriptDelegated.class);
      LuaScripts.registerManager();
      ClickGui.instance = new ClickGui();
      MinecraftForge.EVENT_BUS.register(new LuaEvents());
      ClientConfig.load();
      AccountManager.instance().load();
      MinecraftForge.EVENT_BUS.register(this);
      MinecraftForge.EVENT_BUS.register(new RenderDispatcher());
      MinecraftForge.EVENT_BUS.register(new ChatHudDrag());
      MinecraftForge.EVENT_BUS.register(new BlockAnimationChatEditor());
      ClientCommandHandler.instance.func_71560_a(new KeystrokesGui.Command());
      MinecraftForge.EVENT_BUS.register(new Keystrokes());
      Keystrokes.instance = new Keystrokes();
      Keystrokes.load();
   }

   @EventHandler
   public void postInit(FMLPostInitializationEvent event) {
      ViaCompatibility.initialize(mc.field_71412_D);
   }

   private boolean pollBind(Module m) {
      return m.pollBind();
   }

   @SubscribeEvent
   public void onGuiOpen(GuiOpenEvent event) {
      if (FirstRun.pending() && mc.field_71441_e == null && event.gui instanceof GuiMainMenu) {
         event.gui = new WelcomeScreen();
         System.out.println("[NeoRaven] Opening first-run setup before title screen initialization");
      } else {
         if (event.gui == null && ClickGuiBlur.selectClose(mc.field_71462_r)) {
            if (ClickGuiBlur.deferClose()) {
               event.setCanceled(true);
               return;
            }
         } else if (mc.field_71462_r instanceof OnyxClickGui && event.gui == null && ((OnyxClickGui)mc.field_71462_r).deferClose()) {
            event.setCanceled(true);
            return;
         }

         if (mc.field_71462_r instanceof MusicScreen && event.gui == null && ((MusicScreen)mc.field_71462_r).deferClose()) {
            event.setCanceled(true);
         } else {
            event.gui = MenuStyle.wrap(event.gui);
            event.gui = SettingsStyle.wrap(event.gui);
            event.gui = AndroidScreens.wrap(event.gui);
            ClickGuiBlur.screenOpening(mc.field_71462_r, event.gui);
         }
      }
   }

   @SubscribeEvent
   public void onTick(ClientTickEvent e) {
      if (e.phase == Phase.END) {
         WindowTitle.tick();
         if (PacketQueue.active) {
            PacketQueue.tick();
         }

         if (mc.field_71439_g != null && mc.field_71441_e != null) {
            if (firstTick) {
               firstTick = false;
               ScriptManager.reload();
               LuaScripts.reload(false);
               Profiles.loadDefault();
               Zoom.find();
            }

            boolean profileHandled = false;

            for (Module m : ModuleManager.modules) {
               if (m.moduleCategory() == Category.profiles) {
                  if (!profileHandled && mc.field_71462_r == null && this.pollBind(m)) {
                     profileHandled = true;
                  }
               } else {
                  this.pollBind(m);
                  if (mc.field_71462_r instanceof ClickGui) {
                     m.guiUpdate();
                  }

                  if (m.isEnabled()) {
                     m.onUpdate();
                  }
               }
            }

            if (ModuleManager.hud.isEnabled()) {
               HudModule.sort();
            }

            Irc.tick();
            Sounds.flush();
            if (KeystrokesGui.open) {
               KeystrokesGui.open = false;
               mc.func_147108_a(new KeystrokesGui());
            }

            if (mc.field_71439_g.func_70115_ae()) {
               if (RotationManager.rotating) {
                  RotationManager.updateBody(RotationManager.serverYaw);
               }

               RotationManager.wasRotating = RotationManager.rotating;
               RotationManager.setLast(RotationManager.serverYaw, RotationManager.serverPitch, RotationManager.lastPitch);
            }
         } else {
            for (Module m : ModuleManager.modules) {
               m.releaseBind();
            }
         }
      }
   }

   @SubscribeEvent
   public void onChat(ClientChatReceivedEvent e) {
      if (e.type != 2 && Chat.inWorld()) {
         String s = Chat.strip(e.message.func_150260_c());
         if (!s.isEmpty()) {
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
               boolean bedEsp = ModuleManager.enabled("BedESP") != null && BedESPModule.optimizeForBedWars.isToggled();
               boolean autoWho = ModuleManager.enabled("AutoWho") != null && AutoWhoModule.runBedWarsInGame.isToggled();
               if (bedWars || bedEsp || autoWho) {
                  BedWarsModule.onGameStartChat(e, s, bedWars, bedEsp, autoWho);
               }
            }

            if (Hypixel.onChat(s)) {
               e.setCanceled(true);
            }
         }
      }
   }

   @SubscribeEvent
   public void onJoinQueue(EntityJoinWorldEvent e) {
      if (e.entity == mc.field_71439_g) {
         PacketQueue.onJoinWorld();
      }
   }

   @SubscribeEvent(priority = EventPriority.LOWEST)
   public void onJoin(EntityJoinWorldEvent e) {
      if (e.entity == mc.field_71439_g) {
         Hypixel.joinedAt = System.currentTimeMillis();
         Hypixel.pendingLocraw = true;
      }
   }

   @SubscribeEvent
   public void onMouse(MouseEvent e) {
      ClickUtils.onMouse(e);
   }
}
