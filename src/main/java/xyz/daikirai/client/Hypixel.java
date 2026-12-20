package xyz.daikirai.client;

import com.google.common.collect.Iterables;
import com.google.common.collect.Lists;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiPlayerTabOverlay;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.EntityIronGolem;
import net.minecraft.entity.monster.EntitySilverfish;
import net.minecraft.entity.passive.EntityHorse;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.scoreboard.Score;
import net.minecraft.scoreboard.ScoreObjective;
import net.minecraft.scoreboard.ScorePlayerTeam;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.util.IChatComponent;
import net.minecraftforge.fml.relauncher.ReflectionHelper;
import xyz.daikirai.gui.Console;
import xyz.daikirai.module.minigames.TeamsModule;
import xyz.daikirai.module.player.FreecamModule;
import xyz.daikirai.script.ScriptEvents;
import xyz.daikirai.script.ScriptManager;

public final class Hypixel {
   private static final Minecraft mc = Minecraft.func_71410_x();
   public static Hypixel.State state = Hypixel.State.UNKNOWN;
   public static String lastMode;
   public static boolean pendingLocraw;
   public static boolean awaitingLocraw;
   public static long joinedAt;
   private static final String HOST = "hypixel.net";
   private static final String LOBBY_MARK = "  §8L";
   private static final char BED_MARK = '✓';

   private Hypixel() {
   }

   public static boolean sameTeam(EntityLivingBase e) {
      TeamsModule teams = TeamsModule.instance;
      return teams != null && teams.isEnabled() ? TeamsModule.isTeammate(e) : hypixelTeam(e);
   }

   public static boolean hypixelTeam(EntityLivingBase e) {
      if (!onHypixel()) {
         return false;
      }

      if (state == Hypixel.State.PIT) {
         return false;
      }

      if (e instanceof EntitySilverfish) {
         String own;
         if (e.func_70005_c_().length() > 5
            && (own = mc.field_71439_g.func_145748_c_().func_150260_c()).length() > 5
            && e.func_70005_c_().substring(0, 5).equals(own.substring(0, 5))) {
            return true;
         }
      } else if (e instanceof EntityIronGolem) {
         Entity tag = mc.field_71441_e.func_73045_a(e.func_145782_y() + 1);
         String own;
         if (tag != null
            && tag.func_70005_c_().length() > 2
            && (own = mc.field_71439_g.func_145748_c_().func_150260_c()).length() > 2
            && tag.func_70005_c_().substring(0, 2).equals(own.substring(0, 2))) {
            return true;
         }
      } else if (!(e instanceof EntityPlayer)) {
         return !(e instanceof EntityHorse) && (state == Hypixel.State.BEDWARS_GAME_BED || state == Hypixel.State.BEDWARS_GAME_NO_BED);
      }

      ScorePlayerTeam team = (ScorePlayerTeam)e.func_96124_cp();
      if (team == null) {
         return false;
      }

      ScorePlayerTeam own = ownTeam();
      return own == null ? false : team.func_96668_e().equals(own.func_96668_e());
   }

   public static ScorePlayerTeam ownTeam() {
      String nick = Console.nick;
      if (!nick.isEmpty() && mc.func_147114_u() != null) {
         for (NetworkPlayerInfo info : mc.func_147114_u().func_175106_d()) {
            if (info.func_178845_a().getName().equalsIgnoreCase(nick)) {
               return info.func_178850_i();
            }
         }
      }

      return (ScorePlayerTeam)mc.field_71439_g.func_96124_cp();
   }

   public static double positionHash(double d, double d2, double d3) {
      d2 = d2 < 1.0 ? 1.0 : Math.floor(d2);
      return 0.0174 * Double.hashCode(d) + 0.023 * Double.hashCode(d2) + 0.039 * Double.hashCode(d3);
   }

   public static boolean onHypixel() {
      return state != Hypixel.State.NOT_HYPIXEL;
   }

   public static boolean duels(int n) {
      switch (n) {
         case 0:
            return state == Hypixel.State.DUELS_QUEUE || state == Hypixel.State.DUELS_GAME;
         case 1:
            return state == Hypixel.State.DUELS_QUEUE;
         case 2:
            return state == Hypixel.State.DUELS_GAME;
         default:
            return false;
      }
   }

   public static boolean skywars(int n) {
      switch (n) {
         case 0:
            return state == Hypixel.State.SKYWARS_QUEUE || state == Hypixel.State.SKYWARS_GAME_SOLO || state == Hypixel.State.SKYWARS_GAME_TEAM;
         case 1:
            return state == Hypixel.State.SKYWARS_QUEUE;
         case 2:
            return state == Hypixel.State.SKYWARS_GAME_SOLO || state == Hypixel.State.SKYWARS_GAME_TEAM;
         case 3:
            return state == Hypixel.State.SKYWARS_GAME_SOLO;
         case 4:
            return state == Hypixel.State.SKYWARS_GAME_TEAM;
         default:
            return false;
      }
   }

   public static boolean bedwars(int n) {
      switch (n) {
         case 0:
            return state == Hypixel.State.BEDWARS_PREGAME || state == Hypixel.State.BEDWARS_GAME_BED || state == Hypixel.State.BEDWARS_GAME_NO_BED;
         case 1:
            return state == Hypixel.State.BEDWARS_PREGAME;
         case 2:
            return state == Hypixel.State.BEDWARS_GAME_BED || state == Hypixel.State.BEDWARS_GAME_NO_BED;
         default:
            return false;
      }
   }

   public static int buildBattle() {
      List<String> list;
      if (onHypixel() && (list = sidebar()) != null && list.size() > 6 && Chat.strip(list.get(0)).contains("BUILD BATTLE")) {
         boolean startsIn = false;
         boolean timeLeft = false;
         boolean theme = false;
         boolean judging = false;

         for (String s : list) {
            if (s.contains("Mode:") && s.contains("Speed Bu")) {
               return 1;
            }

            if (s.contains("Starts In:")) {
               startsIn = true;
            } else if (s.contains("Time Left:")) {
               timeLeft = true;
            } else if (s.contains("Judging:")) {
               judging = true;
            } else if (s.contains("Theme:")) {
               theme = true;
            } else if (s.contains("Perfect Builds:")) {
               if (!theme) {
                  return 2;
               }

               if (startsIn) {
                  boolean items = false;

                  for (int i = 0; i < 9; i++) {
                     if (Minecraft.func_71410_x().field_71439_g.field_71071_by.func_70301_a(i) != null) {
                        items = true;
                        break;
                     }
                  }

                  return items ? 4 : 3;
               }

               if (timeLeft) {
                  return 4;
               }

               if (judging) {
                  return 5;
               }
            }
         }
      }

      return 0;
   }

   public static boolean isFakeEntity(Entity e) {
      return e.func_145782_y() == -170 || e == FreecamModule.camera || e == FreecamModule.body;
   }

   public static NetworkPlayerInfo info(EntityPlayer p) {
      return p != null && mc.func_147114_u() != null ? mc.func_147114_u().func_175102_a(p.func_110124_au()) : null;
   }

   public static String tabHeader() {
      try {
         Object o = ReflectionHelper.getPrivateValue(GuiPlayerTabOverlay.class, mc.field_71456_v.func_175181_h(), new String[]{"header", "field_175256_i"});
         if (o != null) {
            return ((IChatComponent)o).func_150260_c();
         }
      } catch (Exception var1) {
      }

      return "";
   }

   public static boolean isHypixelServer() {
      if (!mc.func_71356_B() && mc.func_147104_D() != null) {
         return mc.func_147104_D().field_78845_b.toLowerCase().endsWith("hypixel.net") ? true : tabHeader().toLowerCase().contains("hypixel.net");
      } else {
         return false;
      }
   }

   public static List<String> sidebar() {
      if (mc.field_71441_e == null) {
         return null;
      }

      Scoreboard sb = mc.field_71441_e.func_96441_U();
      if (sb == null) {
         return null;
      }

      ScoreObjective obj = sb.func_96539_a(1);
      if (obj == null) {
         return null;
      }

      ArrayList<Score> scores = new ArrayList<>(sb.func_96534_i(obj));
      ArrayList<String> out = new ArrayList<>(10);
      out.add(obj.func_96678_d());
      int n = 0;

      for (int i = scores.size() - 1; i >= 0 && n < 15; i--) {
         Score s = scores.get(i);
         String name;
         if (s != null && (name = s.func_96653_e()) != null && !name.startsWith("#")) {
            ScorePlayerTeam team = sb.func_96509_i(name);
            out.add(ScorePlayerTeam.func_96667_a(team, name));
            n++;
         }
      }

      return out;
   }

   public static List<String> sidebarLines() {
      ArrayList<String> out = new ArrayList<>();
      if (mc.field_71441_e == null) {
         return out;
      }

      Scoreboard sb = mc.field_71441_e.func_96441_U();
      if (sb == null) {
         return out;
      }

      ScoreObjective obj = sb.func_96539_a(1);
      if (obj == null) {
         return out;
      }

      Collection<Score> scores = sb.func_96534_i(obj);
      ArrayList<Score> kept = new ArrayList<>();

      for (Score s : scores) {
         if (s != null && s.func_96653_e() != null && !s.func_96653_e().startsWith("#")) {
            kept.add(s);
         }
      }

      for (Score s : kept.size() > 15 ? Lists.newArrayList(Iterables.skip(kept, scores.size() - 15)) : kept) {
         ScorePlayerTeam team = sb.func_96509_i(s.func_96653_e());
         out.add(ScorePlayerTeam.func_96667_a(team, s.func_96653_e()));
      }

      return out;
   }

   public static Hypixel.State detect() {
      if (!isHypixelServer()) {
         return Hypixel.State.NOT_HYPIXEL;
      }

      List<String> lines = sidebar();
      if (lines == null) {
         return mc.field_71441_e.field_73011_w.func_177502_q() == 1 ? Hypixel.State.LIMBO : Hypixel.State.UNKNOWN;
      }

      boolean bedwars = false;
      boolean skywars = false;
      boolean skyPlayers = false;
      boolean duels = false;
      boolean murder = false;

      for (int i = 0; i < lines.size(); i++) {
         String line = lines.get(i);
         if (i == 0) {
            String t = Chat.strip(line);
            if (t.equals("REPLAY")) {
               return Hypixel.State.REPLAY;
            }

            if (t.equals("BED WARS PRACTICE")) {
               return Hypixel.State.BRIDGE_PRACTICE;
            }

            if (t.equals("THE HYPIXEL PIT")) {
               return Hypixel.State.PIT;
            }

            if (t.equals("BED WARS")) {
               bedwars = true;
            } else if (t.equals("SKYWARS")) {
               skywars = true;
            } else if (t.equals("DUELS")) {
               duels = true;
            } else if (t.equals("MURDER MYSTERY")) {
               murder = true;
            }
         } else {
            if (i == 1 && line.contains("  §8L")) {
               return Hypixel.State.LOBBY;
            }

            if (bedwars) {
               if (i >= 5) {
                  if (i == 8 && line.startsWith("Mode")) {
                     return Hypixel.State.BEDWARS_PREGAME;
                  }

                  if (line.endsWith(" YOU")) {
                     return line.indexOf(10003) != -1 ? Hypixel.State.BEDWARS_GAME_BED : Hypixel.State.BEDWARS_GAME_NO_BED;
                  }
               }
            } else if (skywars) {
               if (i == 3) {
                  if (line.startsWith("Player")) {
                     return Hypixel.State.SKYWARS_QUEUE;
                  }
               } else if (i == 6) {
                  if (line.startsWith("Player")) {
                     skyPlayers = true;
                  }
               } else if (i == 7 && skyPlayers) {
                  return !line.startsWith("Team") ? Hypixel.State.SKYWARS_GAME_SOLO : Hypixel.State.SKYWARS_GAME_TEAM;
               }
            } else if (murder) {
               if (i == 3 && line.startsWith("Role")) {
                  return Hypixel.State.MURDER_MYSTERY_GAME;
               }
            } else if (duels) {
               if (i == 3) {
                  if (line.startsWith("Time")) {
                     return Hypixel.State.DUELS_GAME;
                  }
               } else if (i == 6) {
                  if (line.startsWith("Waiting.")) {
                     return Hypixel.State.DUELS_QUEUE;
                  }

                  if (line.startsWith("Starting ")) {
                     return Hypixel.State.DUELS_QUEUE;
                  }
               }
            }
         }
      }

      return Hypixel.State.UNKNOWN;
   }

   public static void tick() {
      state = detect();
      if (pendingLocraw && Math.abs(System.currentTimeMillis() - joinedAt) > 500L) {
         pendingLocraw = false;
         if (onHypixel()) {
            mc.field_71439_g.func_71165_d("/locraw");
            awaitingLocraw = true;
         }
      }

      if (mc.field_71439_g.field_70173_aa % 60 == 0 && mc.func_147114_u() != null && onHypixel()) {
         Irc.trackFps();
         NetworkPlayerInfo info = info(mc.field_71439_g);
         String name;
         Console.nick = info == null ? "" : ((name = info.func_178845_a().getName()).equals(mc.field_71439_g.func_70005_c_()) ? "" : name);
      }
   }

   public static boolean onChat(String s) {
      if (awaitingLocraw && s.charAt(0) == '{') {
         String key = "\"mode\":\"";
         int i = s.indexOf(key);
         int j;
         if (i != -1 && (j = s.indexOf(34, i = i + key.length())) != -1) {
            String mode = s.substring(i, j).toLowerCase();
            if (!mode.equals("base") && !mode.equals("bedwars_practice")) {
               lastMode = mode;
            }
         }

         if (ScriptManager.events != null) {
            ScriptEvents.locraw(s);
         }

         awaitingLocraw = false;
         return true;
      } else {
         return false;
      }
   }

   public enum State {
      NOT_HYPIXEL,
      UNKNOWN,
      LIMBO,
      LOBBY,
      REPLAY,
      BRIDGE_PRACTICE,
      PIT,
      MURDER_MYSTERY_GAME,
      BEDWARS_PREGAME,
      BEDWARS_GAME_BED,
      BEDWARS_GAME_NO_BED,
      SKYWARS_QUEUE,
      SKYWARS_GAME_SOLO,
      SKYWARS_GAME_TEAM,
      DUELS_QUEUE,
      DUELS_GAME;
   }
}
