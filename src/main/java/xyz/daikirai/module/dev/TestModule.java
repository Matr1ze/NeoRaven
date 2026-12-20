package xyz.daikirai.module.dev;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.multiplayer.GuiConnecting;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.event.ClickEvent;
import net.minecraft.event.HoverEvent;
import net.minecraft.init.Blocks;
import net.minecraft.network.play.client.C03PacketPlayer;
import net.minecraft.network.play.client.C07PacketPlayerDigging;
import net.minecraft.network.play.client.C09PacketHeldItemChange;
import net.minecraft.network.play.client.C03PacketPlayer.C04PacketPlayerPosition;
import net.minecraft.network.play.client.C07PacketPlayerDigging.Action;
import net.minecraft.scoreboard.ScorePlayerTeam;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.util.BlockPos;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.ChatStyle;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.MovingObjectPosition.MovingObjectType;
import net.minecraftforge.client.event.ClientChatReceivedEvent;
import net.minecraftforge.client.event.MouseEvent;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import xyz.daikirai.client.BotCheck;
import xyz.daikirai.client.Chat;
import xyz.daikirai.client.Hypixel;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.util.BlockBreaker;
import xyz.daikirai.util.Executor;
import xyz.daikirai.util.MathUtils;
import xyz.daikirai.util.PacketUtils;
import xyz.daikirai.util.Render3D;
import xyz.daikirai.util.RotationUtils;
import xyz.daikirai.util.Strings;
import xyz.daikirai.util.TeleportPath;

public class TestModule extends Module {
   public static ButtonSetting blockBreakTest;
   public static ButtonSetting breakTime;
   public static ButtonSetting limboPacket;
   public static ButtonSetting printTicks;
   public static ButtonSetting bedwarsTp;
   public static ButtonSetting bedwarsLobbyTp;
   public static ButtonSetting killCounter;
   public static ButtonSetting killCounterCheck;
   public static ButtonSetting antiDcbot;
   public static ButtonSetting entityInfo;
   public static ButtonSetting rejoin;
   public static SliderSetting limboType;
   public static SliderSetting bedwarsTpDelay;
   public static String dcName = "";
   public static long breakStart;
   public static BlockPos breaking;
   public static BlockPos selected;
   public static BlockPos tpTarget;
   public static long lastKillMessage;

   public TestModule(int key) {
      super("Test", Category.other, key);
   }

   @Override
   public void link() {
      blockBreakTest = (ButtonSetting)ModuleManager.setting(this, "Block break test");
      breakTime = (ButtonSetting)ModuleManager.setting(this, "Break time");
      limboPacket = (ButtonSetting)ModuleManager.setting(this, "Limbo packet");
      limboType = (SliderSetting)ModuleManager.setting(this, "Limbo type");
      printTicks = (ButtonSetting)ModuleManager.setting(this, "Print ticks");
      bedwarsTp = (ButtonSetting)ModuleManager.setting(this, "Bedwars TP");
      bedwarsTpDelay = (SliderSetting)ModuleManager.setting(this, "Bedwars TP delay");
      bedwarsLobbyTp = (ButtonSetting)ModuleManager.setting(this, "Bedwars lobby TP");
      killCounter = (ButtonSetting)ModuleManager.setting(this, "Kill counter");
      killCounterCheck = (ButtonSetting)ModuleManager.setting(this, "Kill counter check");
      antiDcbot = (ButtonSetting)ModuleManager.setting(this, "Anti dcbot");
      entityInfo = (ButtonSetting)ModuleManager.setting(this, "Entity info");
      rejoin = (ButtonSetting)ModuleManager.setting(this, "Rejoin");
   }

   public static void onDig(C07PacketPlayerDigging p) {
      if (breakTime.isToggled() && p.func_180762_c() == Action.START_DESTROY_BLOCK) {
         breakStart = System.currentTimeMillis();
         breaking = p.func_179715_a();
      }
   }

   @SubscribeEvent
   public void onChat(ClientChatReceivedEvent e) {
      if (e.type != 2 && Chat.inWorld()) {
         String s = Chat.strip(e.message.func_150260_c());
         if (!s.isEmpty()) {
            if (bedwarsTp.isToggled()) {
               if (!s.equals("You have respawned!") && (tpTarget == null || s.charAt(0) != ' ' || !s.contains("Protect your bed"))) {
                  if (tpTarget != null && s.equals("You will respawn because you still have a bed!")) {
                     RotationUtils.setRotation(RotationUtils.toBlock(tpTarget));
                     Chat.print(
                        "&7updated rotations, distance: &d"
                           + Strings.round(mc.field_71439_g.func_70011_f(tpTarget.func_177958_n(), tpTarget.func_177956_o(), tpTarget.func_177952_p()), 1)
                     );
                  }
               } else {
                  Executor.POOL.execute(this::tpDown);
               }
            }

            if (bedwarsLobbyTp.isToggled() && s.startsWith(mc.field_71439_g.func_70005_c_() + " has joined")) {
               Executor.POOL.execute(TestModule::lobbyTp);
            }

            if (killCounterCheck.isToggled() && s.contains("current kills: ")) {
               lastKillMessage = System.currentTimeMillis();
            }
         }
      }
   }

   @SubscribeEvent
   public void onMouse(MouseEvent e) {
      if (e.buttonstate && Chat.inWorld()) {
         if (blockBreakTest.isToggled()) {
            if (e.button == 0) {
               MovingObjectPosition hit = BotCheck.rayTraceBlocks(25.0);
               if (hit == null || hit.field_72313_a != MovingObjectType.BLOCK) {
                  return;
               }

               e.setCanceled(true);
               if (selected != null) {
                  BlockBreaker.abort(selected);
               }

               selected = hit.func_178782_a();
               BlockBreaker.start(selected);
            } else if (e.button == 1) {
               if (selected != null) {
                  e.setCanceled(true);
                  BlockBreaker.stop(selected);
                  selected = null;
               } else {
                  Chat.print("&cno block selected");
               }
            }
         } else if (bedwarsTp.isToggled() && e.button == 1) {
            MovingObjectPosition hit = BotCheck.rayTraceBlocks(150.0);
            if (hit == null || hit.field_72313_a != MovingObjectType.BLOCK) {
               return;
            }

            tpTarget = hit.func_178782_a();
            Chat.print("&7set target block: &d" + tpTarget.func_177958_n() + " " + tpTarget.func_177956_o() + " " + tpTarget.func_177952_p());
         }
      }
   }

   @Override
   public void onDisable() {
      tpTarget = null;
      breaking = null;
      selected = null;
      lastKillMessage = 0L;
      breakStart = 0L;
   }

   @Override
   public void onUpdate() {
      if (breakTime.isToggled() && breaking != null) {
         long now = System.currentTimeMillis();
         if (mc.field_71441_e.func_180495_p(breaking).func_177230_c() == Blocks.field_150350_a) {
            Chat.print("&7block break took &b" + (now - breakStart) + "ms");
            breaking = null;
         } else if (Math.abs(now - breakStart) >= 10000L) {
            Chat.print("&7timed out, break took too long");
            breaking = null;
         }
      }

      if (printTicks.isToggled()) {
         Chat.print("&7ticks existed: &b" + mc.field_71439_g.field_70173_aa);
      }

      if (killCounter.isToggled() && mc.field_71439_g.field_70173_aa % 60 == 0) {
         String kills = "unknown";

         for (String line : Hypixel.sidebarLines()) {
            String s = Chat.strip(line);
            if (s.startsWith("Kills: ")) {
               try {
                  kills = s.split("Kills: ")[1];
               } catch (Exception ex) {
                  kills = "error";
               }
            }
         }

         mc.field_71439_g.func_71165_d("/pc current kills: " + kills + " (" + Math.round(1000.0 * Math.random()) + ")");
      }

      if (killCounterCheck.isToggled() && lastKillMessage != 0L) {
         if (Hypixel.bedwars(2)) {
            long l = Math.abs(System.currentTimeMillis() - lastKillMessage);
            if (l >= 5000L) {
               Chat.print("&d" + l + "&7ms since last message, sending win message");
               mc.field_71439_g.func_71165_d("/shout gg! " + MathUtils.randomString(10));
               lastKillMessage = 0L;
            }
         } else {
            lastKillMessage = 0L;
            Chat.print("&7not in game, reset last received kill count");
         }
      }
   }

   @Override
   public void onEnable() {
      if (rejoin.isToggled()) {
         ServerData serverData = new ServerData("hypixel", "hypixel.net", false);
         mc.func_147108_a(new GuiConnecting(new GuiMainMenu(), mc, serverData));
         this.disable();
      } else {
         if (limboPacket.isToggled()) {
            switch ((int)limboType.getInput()) {
               case 0:
                  PacketUtils.sendThroughLag(new C09PacketHeldItemChange(-1));
                  break;
               case 1:
                  PacketUtils.sendThroughLag(new C07PacketPlayerDigging());
                  break;
               case 2:
                  PacketUtils.sendThroughLag(
                     new C04PacketPlayerPosition(Double.NaN, Double.NEGATIVE_INFINITY, Double.POSITIVE_INFINITY, !mc.field_71439_g.field_70122_E)
                  );
            }

            this.disable();
         }

         if (antiDcbot.isToggled()) {
            if (dcName.isEmpty()) {
               Chat.print("&7dcname not set, use &ddcname [name]");
            } else {
               EntityPlayer target = null;

               for (EntityPlayer p : mc.field_71441_e.field_73010_i) {
                  if (p != mc.field_71439_g && p.func_70005_c_().equalsIgnoreCase(dcName)) {
                     target = p;
                     break;
                  }
               }

               if (target == null) {
                  Chat.print("&7target not found: &d" + dcName);
               } else {
                  Chat.print("&7players within &b20 &7blocks of &d" + dcName);

                  for (EntityPlayer p : mc.field_71441_e.field_73010_i) {
                     if (p != mc.field_71439_g && !p.func_70005_c_().equalsIgnoreCase(dcName) && !(target.func_70068_e(p) > 400.0)) {
                        ChatComponentText line = new ChatComponentText(Chat.color(Chat.prefix() + " &7- "));
                        ChatStyle style = new ChatStyle();
                        style.func_150209_a(
                           new HoverEvent(net.minecraft.event.HoverEvent.Action.SHOW_TEXT, new ChatComponentText(Chat.color("&7click to paste username")))
                        );
                        style.func_150241_a(new ClickEvent(net.minecraft.event.ClickEvent.Action.SUGGEST_COMMAND, p.func_70005_c_()));
                        line.func_150257_a(new ChatComponentText(Chat.color("&d" + p.func_70005_c_())).func_150255_a(style));
                        mc.field_71439_g.func_145747_a(line);
                     }
                  }
               }
            }

            this.disable();
         }

         if (entityInfo.isToggled()) {
            Chat.print("entity players");
            List<EntityPlayer> players = mc.field_71441_e.field_73010_i;

            for (int i = 0; i < players.size(); i++) {
               EntityPlayer p = players.get(i);
               ChatComponentText line = new ChatComponentText(Chat.color(Chat.prefix() + "&7" + p.func_70005_c_()));
               ChatStyle style = new ChatStyle();
               style.func_150209_a(
                  new HoverEvent(net.minecraft.event.HoverEvent.Action.SHOW_TEXT, new ChatComponentText(Chat.color("&7uuid: &r" + p.func_110124_au())))
               );
               line.func_150255_a(style);
               mc.field_71439_g.func_145747_a(line);
            }

            Chat.print("network players");
            ArrayList<NetworkPlayerInfo> infos = new ArrayList<>(mc.func_147114_u().func_175106_d());
            MathUtils.dedupe(infos);

            for (NetworkPlayerInfo info : infos) {
               ScorePlayerTeam team = info.func_178850_i();
               ChatComponentText line = new ChatComponentText(Chat.color(Chat.prefix() + "&7" + info.func_178845_a().getName()));
               ChatStyle style = new ChatStyle();
               style.func_150209_a(
                  new HoverEvent(
                     net.minecraft.event.HoverEvent.Action.SHOW_TEXT,
                     new ChatComponentText(
                        Chat.color(
                           "&7uuid: &r"
                              + info.func_178845_a().getId()
                              + (team == null ? "&7no team found" : "\n&7team name: &r" + team.func_96669_c() + "\n&7registered: &r" + team.func_96661_b())
                        )
                     )
                  )
               );
               line.func_150255_a(style);
               mc.field_71439_g.func_145747_a(line);
            }

            Scoreboard scoreboard = mc.field_71441_e.func_96441_U();
            if (scoreboard != null) {
               Chat.print("scoreboard (score teams)");

               for (ScorePlayerTeam team : scoreboard.func_96525_g()) {
                  String members = "&emembers";

                  for (String name : team.func_96670_d()) {
                     members = members + "\n&r" + name;
                  }

                  ChatComponentText line = new ChatComponentText(Chat.color(Chat.prefix() + "&7" + team.func_96669_c()));
                  ChatStyle style = new ChatStyle();
                  style.func_150209_a(new HoverEvent(net.minecraft.event.HoverEvent.Action.SHOW_TEXT, new ChatComponentText(Chat.color(members))));
                  line.func_150255_a(style);
                  mc.field_71439_g.func_145747_a(line);
               }
            }

            this.disable();
         }
      }
   }

   public void tpDown() {
      if (bedwarsTpDelay.getInput() != 0.0) {
         try {
            Thread.sleep((long)bedwarsTpDelay.getInput());
         } catch (Exception ex) {
            return;
         }
      }

      mc.func_147114_u().func_147297_a(new C03PacketPlayer(false));
      mc.func_147114_u()
         .func_147297_a(
            new C04PacketPlayerPosition(mc.field_71439_g.field_70165_t, mc.field_71439_g.field_70163_u - 20.0, mc.field_71439_g.field_70161_v, true)
         );
      mc.func_147114_u()
         .func_147297_a(
            new C04PacketPlayerPosition(
               mc.field_71439_g.field_70165_t, mc.field_71439_g.field_70163_u, mc.field_71439_g.field_70161_v, mc.field_71439_g.field_70122_E
            )
         );
      Chat.print("&7teleported, disabling");
      this.disable();
   }

   public static void lobbyTp() {
      try {
         Thread.sleep(200L);
         TeleportPath.teleport(new BlockPos(mc.field_71439_g.field_70165_t, mc.field_71439_g.field_70163_u + 50.0, mc.field_71439_g.field_70161_v), true);
      } catch (Exception ex) {
         Chat.print("&7error teleporting");
      }
   }

   @SubscribeEvent
   public void onRenderWorld(RenderWorldLastEvent e) {
      if (Chat.inWorld()) {
         if (blockBreakTest.isToggled() && selected != null) {
            Render3D.block(selected, Color.orange.getRGB(), false, true);
         }

         if (bedwarsTp.isToggled() && tpTarget != null) {
            for (int i = 0; i < 10; i++) {
               Render3D.block(tpTarget.func_177981_b(i), i == 0 ? Color.orange.getRGB() : Color.yellow.getRGB(), false, true);
            }
         }
      }
   }
}
