package xyz.daikirai.module.other;

import java.util.HashMap;
import java.util.HashSet;
import java.util.UUID;
import net.minecraft.block.Block;
import net.minecraft.block.BlockAir;
import net.minecraft.block.BlockBush;
import net.minecraft.block.BlockLeaves;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.event.ClickEvent;
import net.minecraft.event.HoverEvent;
import net.minecraft.event.HoverEvent.Action;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.network.INetHandler;
import net.minecraft.network.Packet;
import net.minecraft.network.play.server.S22PacketMultiBlockChange;
import net.minecraft.network.play.server.S23PacketBlockChange;
import net.minecraft.network.play.server.S25PacketBlockBreakAnim;
import net.minecraft.util.BlockPos;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.ChatStyle;
import net.minecraft.util.MathHelper;
import net.minecraft.util.Vec3;
import net.minecraft.util.BlockPos.MutableBlockPos;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import xyz.daikirai.client.BotCheck;
import xyz.daikirai.client.Chat;
import xyz.daikirai.client.ChatCommands;
import xyz.daikirai.client.Friends;
import xyz.daikirai.client.Hypixel;
import xyz.daikirai.client.Overlay;
import xyz.daikirai.event.MotionEvent;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.script.ScriptEvents;
import xyz.daikirai.script.ScriptManager;
import xyz.daikirai.util.BlockUtils;
import xyz.daikirai.util.ItemUtils;
import xyz.daikirai.util.PlayerUtils;
import xyz.daikirai.util.Strings;

public class AntiCheatModule extends Module {
   public static SliderSetting flagInterval;
   public static ButtonSetting addCheatersAsEnemy;
   public static ButtonSetting autoReport;
   public static ButtonSetting disableOutsideMinigames;
   public static ButtonSetting hideChatAlerts;
   public static ButtonSetting ignoreTeammates;
   public static ButtonSetting sendPartyChat;
   public static ButtonSetting shouldPing;
   private static final MutableBlockPos below = new MutableBlockPos();
   private static final HashMap<UUID, AntiCheatModule.Tracker> trackers = new HashMap<>();
   private static final HashMap<UUID, HashMap<AntiCheatModule.Check, Long>> lastFlags = new HashMap<>();
   private static final HashMap<UUID, S25PacketBlockBreakAnim> breakingPlayers = new HashMap<>();
   private static final HashMap<BlockPos, S25PacketBlockBreakAnim> breakingBlocks = new HashMap<>();
   private static final HashSet<String> reported = new HashSet<>();
   private static String partyMessage;
   private static String reportName;
   private static long lastPing;

   public AntiCheatModule(int key) {
      super("AntiCheat", Category.other, key);
   }

   private static Minecraft mc() {
      return Minecraft.func_71410_x();
   }

   @Override
   public void link() {
      flagInterval = (SliderSetting)ModuleManager.setting(this, "Flag interval");
      addCheatersAsEnemy = (ButtonSetting)ModuleManager.setting(this, "Add cheaters as enemy");
      autoReport = (ButtonSetting)ModuleManager.setting(this, "Auto report");
      disableOutsideMinigames = (ButtonSetting)ModuleManager.setting(this, "Disable outside minigames");
      hideChatAlerts = (ButtonSetting)ModuleManager.setting(this, "Hide chat alerts");
      ignoreTeammates = (ButtonSetting)ModuleManager.setting(this, "Ignore teammates");
      sendPartyChat = (ButtonSetting)ModuleManager.setting(this, "Send party chat");
      shouldPing = (ButtonSetting)ModuleManager.setting(this, "Should ping");

      for (AntiCheatModule.Check c : AntiCheatModule.Check.values()) {
         if (c != AntiCheatModule.Check.BedNuker) {
            c.button = (ButtonSetting)ModuleManager.setting(this, c.displayName);
         }
      }
   }

   private static void check(EntityPlayer p, AntiCheatModule.Tracker t) {
      Minecraft mc = mc();
      int n = p.field_70173_aa;
      boolean adventure = PlayerUtils.isAdventure();
      if (AntiCheatModule.Check.AimAssist.enabled() && p.field_70125_A > -80.0F && p.field_70125_A < 80.0F && t.yawTicks >= 25 && n - t.lastPitchTick >= 25) {
         flag(p, AntiCheatModule.Check.AimAssist, "&b" + t.yawTicks + " " + (n - t.lastPitchTick));
      } else {
         ItemStack held;
         if (!AntiCheatModule.Check.AutoClicker.enabled()
            || adventure
            || t.quickSwings < 10
            || !(mc.field_71439_g.func_70068_e(p) < 700.0)
            || (held = p.func_70694_bm()) != null && held.func_77973_b() == Items.field_151112_aM) {
            if (AntiCheatModule.Check.AutoBlock.enabled() && t.swingBlockTicks >= 15) {
               flag(p, AntiCheatModule.Check.AutoBlock, "&b" + t.swingBlockTicks);
            } else if (AntiCheatModule.Check.Blink.enabled()
               && !adventure
               && t.lastSprintTicks >= 2
               && t.lastRestTicks >= 6
               && t.maxHorizontal > 0.5
               && t.maxHorizontal < 3.0
               && System.currentTimeMillis() - LatencyAlertsModule.lastPacket < 100L) {
               flag(p, AntiCheatModule.Check.Blink, "&b" + t.lastSprintTicks + " " + t.lastRestTicks + " " + t.maxHorizontal);
            } else if (AntiCheatModule.Check.LegitScaffold.enabled() && t.perfectSneaks >= 3) {
               flag(p, AntiCheatModule.Check.LegitScaffold, "&b" + t.perfectSneaks);
            } else {
               if (AntiCheatModule.Check.NoFall.enabled()) {
                  if (t.stillTicks == 10 && t.belowBlock == Blocks.field_150350_a) {
                     t.fallStart = new Vec3(p.field_70165_t, p.field_70163_u, p.field_70161_v);
                  }

                  if (t.fallStart != null) {
                     if (p.field_70737_aN != 0) {
                        t.fallStart = null;
                     } else if (t.lastFallingTicks > 0
                        && t.lastFallingTicks < 6
                        && t.belowBlock != Blocks.field_150350_a
                        && !ItemUtils.is(p.func_70694_bm(), Item.func_150898_a(Blocks.field_150468_ap))) {
                        double dx = p.field_70165_t - t.fallStart.field_72450_a;
                        double dz = p.field_70161_v - t.fallStart.field_72449_c;
                        double h = dx * dx + dz * dz;
                        double dy = p.field_70163_u - t.fallStart.field_72448_b;
                        t.fallStart = null;
                        if (h < 144.0
                           && dy <= -5.0
                           && Hypixel.state != Hypixel.State.LOBBY
                           && Hypixel.state != Hypixel.State.PIT
                           && Hypixel.state != Hypixel.State.REPLAY
                           && !Hypixel.skywars(0)
                           && Hypixel.buildBattle() == 0) {
                           flag(p, AntiCheatModule.Check.NoFall, "&b" + dy + "m");
                           return;
                        }
                     }
                  }
               }

               if (AntiCheatModule.Check.NoSlow.enabled() && t.useSprintTicks >= 11 && t.maxHorizontal >= 0.08 && n - t.lastStopUsingTick >= 35) {
                  flag(p, AntiCheatModule.Check.NoSlow, "&b" + t.useSprintTicks + " " + (n - t.lastStopUsingTick));
               } else {
                  if (AntiCheatModule.Check.Scaffold.enabled()
                     && t.scaffoldTicks > 0
                     && n - t.lastSneakTick >= 25
                     && (n - t.lastDeltaYTick >= 20 || t.scaffoldTicks > 25)
                     && Hypixel.buildBattle() == 0) {
                     boolean air = true;
                     BlockPos pos = p.func_180425_c().func_177979_c(2);

                     for (int i = 0; i < 4; i++) {
                        if (!(BlockUtils.getBlock(pos) instanceof BlockAir)) {
                           air = false;
                           break;
                        }

                        pos = pos.func_177977_b();
                     }

                     if (air) {
                        flag(p, AntiCheatModule.Check.Scaffold, "&b" + t.scaffoldTicks + " " + (n - t.lastSneakTick));
                        return;
                     }
                  }

                  if (AntiCheatModule.Check.Protocol.enabled() && Math.abs(p.field_70125_A) >= 92.0F) {
                     flag(p, AntiCheatModule.Check.Protocol, "&bp:" + p.field_70125_A);
                  }
               }
            }
         } else {
            flag(p, AntiCheatModule.Check.AutoClicker, "&b" + t.quickSwings);
         }
      }
   }

   @Override
   public void onPreMotion(MotionEvent e) {
      Minecraft mc = mc();
      if (active()) {
         if (partyMessage != null) {
            PlayerUtils.sendChatMessage("/pc " + partyMessage);
            partyMessage = null;
         } else if (reportName != null) {
            PlayerUtils.sendChatMessage("/report " + reportName + " cheating");
            reportName = null;
         }

         for (EntityPlayer p : mc.field_71441_e.field_73010_i) {
            if (!ignored(p)) {
               AntiCheatModule.Tracker t = trackers.get(p.func_110124_au());
               if (t == null) {
                  t = new AntiCheatModule.Tracker();
               }

               t.update(p);
               check(p, t);
               t.endTick(p);
               trackers.put(p.func_110124_au(), t);
            }
         }
      }
   }

   @Override
   public void onDisable() {
      trackers.clear();
      lastFlags.clear();
      breakingPlayers.clear();
      breakingBlocks.clear();
      reported.clear();
      partyMessage = null;
      reportName = null;
      lastPing = 0L;
   }

   private static boolean ignored(EntityPlayer p) {
      return p == mc().field_71439_g || p.field_70725_aQ != 0 || BotCheck.isBot(p, false);
   }

   @SubscribeEvent
   public void onJoin(EntityJoinWorldEvent e) {
      if (e.entity == mc().field_71439_g) {
         this.onDisable();
      }
   }

   private static boolean active() {
      return Chat.inWorld() && !mc().func_71356_B() && (!disableOutsideMinigames.isToggled() || Hypixel.onHypixel() && Hypixel.state != Hypixel.State.LOBBY);
   }

   @Override
   public boolean onReceivePacket(Packet packet, INetHandler handler) {
      Minecraft mc = mc();
      if (!active()) {
         return true;
      }

      Entity entity;
      if (packet instanceof S25PacketBlockBreakAnim
         && (AntiCheatModule.Check.AutoClicker.enabled() || AntiCheatModule.Check.FastMine.enabled())
         && (entity = mc.field_71441_e.func_73045_a(((S25PacketBlockBreakAnim)packet).func_148845_c())) instanceof EntityPlayer) {
         AntiCheatModule.Tracker t = trackers.get(entity.func_110124_au());
         if (t != null) {
            t.onBreakAnim((EntityPlayer)entity, (S25PacketBlockBreakAnim)packet);
         }
      }

      if (packet instanceof S23PacketBlockChange) {
         S23PacketBlockChange p = (S23PacketBlockChange)packet;
         if (p.func_180728_a().func_177230_c() instanceof BlockAir) {
            BlockPos pos = p.func_179827_b();
            Block block = BlockUtils.getBlock(pos);
            if (block == Blocks.field_150350_a
               || block == Blocks.field_150324_C
               || block == Blocks.field_150468_ap
               || block instanceof BlockBush
               || block instanceof BlockLeaves) {
               return true;
            }

            EntityPlayer breaker = null;
            S25PacketBlockBreakAnim anim = breakingBlocks.get(pos);
            if (anim != null) {
               Entity e = mc.field_71441_e.func_73045_a(anim.func_148845_c());
               if (e instanceof EntityPlayer) {
                  breaker = (EntityPlayer)e;
                  if (anim.func_148846_g() > 4 && anim.func_148846_g() < 10) {
                     flag(breaker, AntiCheatModule.Check.FastMine, "&b" + anim.func_148846_g());
                  }
               }

               breakingBlocks.remove(anim);
            }

            if (AntiCheatModule.Check.Nuker.enabled()) {
               if (BlockUtils.exposed(pos)) {
                  return true;
               }

               double d = -1.0;
               if (breaker == null && (ModuleManager.enabled("BedAura") == null || !(mc.field_71439_g.func_174818_b(pos) <= 36.0))) {
                  for (EntityPlayer other : mc.field_71441_e.field_73010_i) {
                     if (!ignored(other)) {
                        double d2 = other.func_174818_b(pos);
                        if (d == -1.0 || d2 < d) {
                           d = d2;
                           breaker = other;
                        }
                     }
                  }
               }

               if (breaker != null) {
                  flag(
                     breaker,
                     AntiCheatModule.Check.Nuker,
                     "&b"
                        + block.getRegistryName()
                        + " "
                        + pos.func_177958_n()
                        + ","
                        + pos.func_177956_o()
                        + ","
                        + pos.func_177952_p()
                        + ","
                        + Strings.round(d, 3)
                  );
               }
            }
         }
      } else if (packet instanceof S22PacketMultiBlockChange && AntiCheatModule.Check.Nuker.enabled()) {
         S22PacketMultiBlockChange p = (S22PacketMultiBlockChange)packet;
         if (p.func_179844_a().length != 2) {
            return true;
         }

         if (!(p.func_179844_a()[0].func_180088_c().func_177230_c() instanceof BlockAir)) {
            return true;
         }

         BlockPos a = p.func_179844_a()[0].func_180090_a();
         BlockPos b = p.func_179844_a()[1].func_180090_a();
         if (BlockUtils.exposed(a) || BlockUtils.exposed(b)) {
            return true;
         }

         EntityPlayer breaker = null;

         for (EntityPlayer other : mc.field_71441_e.field_73010_i) {
            if (other == mc.field_71439_g && ModuleManager.enabled("BedAura") != null && (other.func_174818_b(a) <= 36.0 || other.func_174818_b(b) <= 36.0)) {
               break;
            }

            if (!ignored(other) && (!(other.func_174818_b(a) > 36.0) || !(other.func_174818_b(b) > 36.0))) {
               breaker = other;
               break;
            }
         }

         if (breaker != null) {
            flag(breaker, AntiCheatModule.Check.BedNuker, "");
         }
      }

      return true;
   }

   private static void flag(EntityPlayer p, AntiCheatModule.Check check, String info) {
      Minecraft mc = mc();
      if (!PlayerUtils.isFriend(p) && (!ignoreTeammates.isToggled() || !Hypixel.sameTeam(p))) {
         if (addCheatersAsEnemy.isToggled()) {
            Friends.addEnemy(p.func_70005_c_());
         }

         long now = System.currentTimeMillis();
         if (flagInterval.getInput() > 0.0) {
            HashMap<AntiCheatModule.Check, Long> flags = lastFlags.get(p.func_110124_au());
            if (flags == null) {
               flags = new HashMap<>();
            } else {
               Long last = flags.get(check);
               if (last != null && Math.abs(now - last) <= flagInterval.getInput() * 1000.0) {
                  return;
               }
            }

            flags.put(check, now);
            lastFlags.put(p.func_110124_au(), flags);
         }

         boolean hypixel = Hypixel.onHypixel();
         String name = p.func_70005_c_();
         if (hypixel) {
            if (name.endsWith("§r")) {
               name = Chat.strip(p.func_145748_c_().func_150260_c()).trim();
            }

            if (autoReport.isToggled() && !reported.contains(name) && !Overlay.screenOpen()) {
               reportName = name;
               reported.add(reportName);
            }
         }

         double d = mc.field_71439_g.func_70032_d(p);
         String s = p.func_145748_c_().func_150260_c() + " &7detected for &d" + check.displayName + " " + ChatCommands.distance(d, true);
         ChatComponentText text = new ChatComponentText(Chat.color(Chat.prefix() + s));
         if (hypixel && sendPartyChat.isToggled()) {
            partyMessage = Chat.strip(text.func_150260_c());
         }

         if (!hideChatAlerts.isToggled()) {
            if (hypixel) {
               ChatStyle style = new ChatStyle();
               style.func_150209_a(new HoverEvent(Action.SHOW_TEXT, new ChatComponentText(Chat.color("&7/report &c" + name + " &7cheating"))));
               style.func_150241_a(new ClickEvent(net.minecraft.event.ClickEvent.Action.RUN_COMMAND, "/report " + name + " cheating"));
               text.func_150257_a(new ChatComponentText(Chat.color(" &7[&cWDR&7]")).func_150255_a(style));
            }

            mc.field_71439_g.func_145747_a(text);
         }

         if (shouldPing.isToggled() && now - lastPing > 1500L) {
            PlayerUtils.ping();
            lastPing = now;
         }

         if (ScriptManager.events != null) {
            ScriptEvents.antiCheatFlag(check.displayName, p);
         }
      }
   }

   public enum Check {
      AutoBlock("AutoBlock", false),
      LegitScaffold("Legit Scaffold", false),
      NoSlow("NoSlow", false),
      Nuker("Nuker", false),
      BedNuker("Bed Nuker", false),
      Scaffold("Scaffold", false),
      AimAssist("AimAssist", true),
      AutoClicker("AutoClicker", true),
      Blink("Blink", true),
      FastMine("FastMine", true),
      NoFall("NoFall", true),
      Protocol("Protocol", true);

      public final String displayName;
      public final boolean experimental;
      ButtonSetting button;

      Check(String displayName, boolean experimental) {
         this.displayName = displayName;
         this.experimental = experimental;
      }

      public boolean enabled() {
         return this.button.isToggled();
      }
   }

   static class Tracker {
      Block belowBlock;
      int quickSwings;
      int lastPitchTick;
      int lastSwing;
      int lastMoveTick;
      int yawTicks;
      int restTicks;
      int sprintTicks;
      int lastRestTicks;
      int lastSprintTicks;
      int lastStopUsingTick;
      int lastFallingTicks;
      int lastDeltaYTick;
      int stillTicks;
      int lastBreakAnim = -1;
      int lastSneakTick;
      int swingBlockTicks;
      int useSprintTicks;
      int lastHorizontalMoveTick;
      int perfectSneaks;
      int fallingTicks;
      int scaffoldTicks;
      int horizontalTicks;
      boolean wasUsing;
      boolean wasSneaking;
      double maxHorizontal;
      final double[] motionX = new double[1];
      final double[] motionY = new double[1];
      final double[] motionZ = new double[1];
      Vec3 fallStart;

      void update(EntityPlayer p) {
         int n = p.field_70173_aa;
         this.updateMotion(p);
         AntiCheatModule.below
            .func_181079_c(MathHelper.func_76128_c(p.field_70165_t), MathHelper.func_76128_c(p.field_70163_u - 1.0), MathHelper.func_76128_c(p.field_70161_v));
         this.belowBlock = BlockUtils.getBlock(AntiCheatModule.below);
         this.maxHorizontal = Math.max(Math.abs(this.motionX[0]), Math.abs(this.motionZ[0]));
         if (this.maxHorizontal == 0.0 && this.motionY[0] == 0.0) {
            this.restTicks++;
         } else {
            this.restTicks = 0;
            this.lastMoveTick = n;
         }

         if (this.maxHorizontal >= 0.07) {
            this.horizontalTicks++;
            this.lastHorizontalMoveTick = n;
         } else {
            this.horizontalTicks = 0;
         }

         if (Math.abs(this.motionY[0]) >= 0.1) {
            this.lastDeltaYTick = n;
         }

         this.fallingTicks = this.motionY[0] < 0.0 && this.belowBlock == Blocks.field_150350_a ? ++this.fallingTicks : 0;
         if (p.func_70093_af()) {
            this.lastSneakTick = n;
         }

         if (p.field_70125_A != p.field_70127_C) {
            this.lastPitchTick = n;
         }

         if (!p.func_71039_bw() && this.wasUsing) {
            this.lastStopUsingTick = n;
         }

         this.yawTicks = Math.abs(p.field_70177_z - p.field_70126_B) >= 1.0F ? ++this.yawTicks : 0;
         this.swingBlockTicks = p.field_82175_bq && p.func_70632_aY() ? ++this.swingBlockTicks : 0;
         this.sprintTicks = p.func_70051_ag() ? ++this.sprintTicks : 0;
         this.useSprintTicks = p.func_70051_ag() && p.func_71039_bw() && !p.func_70115_ae() && !p.func_70090_H() ? ++this.useSprintTicks : 0;
         if (p.field_82175_bq && p.field_70125_A >= 65.0F && ItemUtils.isBlock(p.func_70694_bm())) {
            this.scaffoldTicks = this.horizontalTicks >= 15 ? ++this.scaffoldTicks : 0;
            if (p.field_110158_av == 1) {
               this.perfectSneaks = !this.wasSneaking && p.func_70093_af() ? ++this.perfectSneaks : 0;
            }
         } else {
            this.perfectSneaks = 0;
            this.scaffoldTicks = 0;
         }

         if (p.field_82175_bq && (this.lastBreakAnim == -1 || this.lastBreakAnim == 255)) {
            if (p.field_110158_av == 0) {
               this.quickSwings = this.lastSwing == 3 ? ++this.quickSwings : 0;
            }
         } else {
            this.quickSwings = 0;
         }

         this.stillTicks = !p.func_70093_af()
               && !p.field_82175_bq
               && this.maxHorizontal == 0.0
               && this.motionY[0] == 0.0
               && p.field_70177_z == p.field_70126_B
               && p.field_70125_A == p.field_70127_C
            ? ++this.stillTicks
            : 0;
      }

      void endTick(EntityPlayer p) {
         this.lastRestTicks = this.restTicks;
         this.lastSprintTicks = this.sprintTicks;
         this.lastFallingTicks = this.fallingTicks;
         this.wasSneaking = p.func_70093_af();
         this.lastSwing = p.field_110158_av;
         this.wasUsing = p.func_71039_bw();
      }

      void onBreakAnim(EntityPlayer p, S25PacketBlockBreakAnim anim) {
         this.lastBreakAnim = anim.func_148846_g();
         if (AntiCheatModule.Check.FastMine.enabled()) {
            S25PacketBlockBreakAnim previous = AntiCheatModule.breakingPlayers.get(p.func_110124_au());
            if (previous != null && anim.func_148846_g() == 255) {
               AntiCheatModule.breakingBlocks.put(anim.func_179821_b(), previous);
            }

            AntiCheatModule.breakingPlayers.put(p.func_110124_au(), anim);
         }
      }

      void updateMotion(EntityPlayer p) {
         this.motionX[0] = p.field_70165_t - p.field_70142_S;
         this.motionY[0] = p.field_70163_u - p.field_70137_T;
         this.motionZ[0] = p.field_70161_v - p.field_70136_U;
      }
   }
}
