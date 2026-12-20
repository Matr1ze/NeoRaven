package xyz.daikirai.client;

import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.Set;
import java.util.TreeMap;
import java.util.Map.Entry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.event.ClickEvent;
import net.minecraft.event.HoverEvent;
import net.minecraft.event.HoverEvent.Action;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.ChatStyle;
import net.minecraftforge.client.event.ClientChatReceivedEvent;
import org.lwjgl.input.Keyboard;
import xyz.daikirai.gui.CategoryComponent;
import xyz.daikirai.gui.ClickGui;
import xyz.daikirai.gui.Component;
import xyz.daikirai.gui.ModuleComponent;
import xyz.daikirai.gui.onyx.hud.KeybindsHidden;
import xyz.daikirai.gui.onyx.menu.FontSelectScreen;
import xyz.daikirai.module.ChatCommandsModule;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.render.KeybindsModule;
import xyz.daikirai.module.render.VictoryEffectModule;
import xyz.daikirai.module.render.WatermarkModule;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.SliderSetting;

public final class ChatCommands {
   private static final Minecraft mc = Minecraft.func_71410_x();
   private static final Random RANDOM = new Random();
   public static long pingSentAt;
   public static String tracking;
   public static final HashMap<String, Double> speedBuilderScores = new HashMap<>();
   public static String fakeChatMessage = "&eThis is a fake chat message.";
   public static String nameHiderRaw = "raven";
   public static String nameHider = Chat.color("raven");
   public static String ravenUser = "";
   private static final double KEYBINDS_SIZE_STEP = 0.05;

   private ChatCommands() {
   }

   public static String tag(String cmd, String s) {
      return "&7[&f" + cmd + "&7] &r" + s;
   }

   public static String lower(String s) {
      if (ChatCommandsModule.lowercase.isToggled()) {
         s = s.toLowerCase();
      }

      return s;
   }

   public static void line(String s) {
      Chat.print(lower(s));
   }

   public static void reply(String cmd, String s) {
      line(tag(cmd, s));
   }

   public static boolean handle(String s) {
      String prefix = ChatCommandsModule.prefix;
      if (!s.startsWith(prefix)) {
         return false;
      }

      String[] args = s.split(" ");
      int n = args[0].replace(prefix, "").length();
      if (n != 0 && n == args[0].length() - prefix.length()) {
         String cmd = args[0].substring(prefix.length()).toLowerCase();
         String rest = args.length > 1 ? s.substring(cmd.length() + prefix.length() + 1) : "";
         switch (cmd) {
            case "help":
            case "?":
               help(cmd);
               break;
            case "ask":
               reply(cmd, "&cAssistants are currently out of service :(");
               break;
            case "clear":
               for (int i = 0; i < 30; i++) {
                  Chat.raw("");
               }
               break;
            case "ign":
            case "name":
               ign(cmd);
               break;
            case "enemy":
            case "e":
               enemy(cmd, args);
               break;
            case "fakechat":
               if (!rest.isEmpty()) {
                  fakeChatMessage = rest;
               }

               ModuleManager.get("Fake Chat").enable();
               break;
            case "fakeplayer":
               String mode = rest.trim();
               if (mode.equalsIgnoreCase("clear")) {
                  mc.func_152344_a(() -> {
                     int removed = FakePlayer.clear();
                     reply(cmd, "&7Fake players removed: &b" + removed);
                  });
               } else if (!mode.isEmpty() && !mode.equalsIgnoreCase("health")) {
                  reply(cmd, "&7Usage: " + prefix + "fakeplayer [health|clear]");
               } else {
                  mc.func_152344_a(
                     () -> {
                        boolean damageable = !mode.isEmpty();
                        if (FakePlayer.spawn(damageable)) {
                           reply(
                              cmd,
                              !damageable && VictoryEffectModule.debugInstance() == null
                                 ? "&7Spawned an invulnerable fake player."
                                 : "&7Spawned a fake player with &b20 HP&7."
                           );
                        }
                     }
                  );
               }
               break;
            case "fps":
               int fps = Minecraft.func_175610_ah();
               String c = "&";
               c = fps < 60 ? c + "4" : (fps < 120 ? c + "c" : (fps < 300 ? c + "6" : (fps < 600 ? c + "e" : (fps < 1500 ? c + "a" : c + "2"))));
               reply(cmd, "&7FPS: " + c + fps);
               break;
            case "friend":
            case "f":
               friend(cmd, args);
               break;
            case "ping":
               if (mc.func_71356_B()) {
                  reply(cmd, "&7Your ping: &20&7ms");
               } else if (pingSentAt == 0L) {
                  pingSentAt = -1L;
                  reply(cmd, "&7Estimating...");
               } else {
                  reply(cmd, "&cWait for the result!");
               }
               break;
            case "play":
            case "p":
               play(cmd, args);
               break;
            case "requeue":
            case "rq":
               if (!Hypixel.onHypixel()) {
                  reply(cmd, "&cMust be on Hypixel!");
               } else if (Hypixel.lastMode == null) {
                  reply(cmd, "&cYou haven't queued any games yet.");
               } else {
                  mc.field_71439_g.func_71165_d("/play " + Hypixel.lastMode);
               }
               break;
            case "stats":
               Chat.print("&b" + ravenUser + "&7's raven stats");
               Chat.print("&7 IRC Messages: &b" + commas(Irc.messages));
               Chat.print("&7 KillAura Hits: &b" + commas(Irc.killAuraHits));
               Chat.print("&7 Scaffold Blocks: &b" + commas(Irc.scaffoldBlocks));
               Chat.print("&7 Highest FPS: &b" + commas(Irc.highestFps));
               break;
            case "time":
               time(cmd, args);
               break;
            case "track":
               track(cmd, args);
               break;
            case "rotate":
               if (args.length != 3) {
                  reply(cmd, "&7Enter yaw/pitch.");
               } else {
                  float pitch;
                  float yaw;
                  try {
                     yaw = Float.parseFloat(args[1]);
                     pitch = Float.parseFloat(args[2]);
                  } catch (NumberFormatException e) {
                     reply(cmd, "&7Enter valid yaw/pitch.");
                     break;
                  }

                  mc.field_71439_g.field_70177_z = yaw;
                  mc.field_71439_g.field_70125_A = pitch;
               }
               break;
            case "cname":
               if (rest.isEmpty()) {
                  reply(cmd, "&7Current name hider name: &b" + nameHider);
               } else {
                  nameHiderRaw = rest;
                  nameHider = Chat.color(rest);
                  Chat.print("&7Set name hider name to &b" + nameHider);
               }
               break;
            case "binds":
               binds(cmd, args);
               break;
            case "bind":
            case "b":
               bind(cmd, args);
               break;
            case "find":
               find(cmd, rest);
               break;
            case "hide":
               hide(cmd, rest);
               break;
            case "hidekey":
            case "hk":
               Runnable action = () -> {
                  try {
                     hideKey(cmd, rest);
                  } catch (IOException e) {
                     reply(cmd, "&cCould not save the hidden keybinds to the config.");
                     System.err.println("[onyx] could not save hidden keybinds: " + e);
                  }
               };
               if (mc.func_152345_ab()) {
                  action.run();
               } else {
                  mc.func_152344_a(action);
               }
               break;
            case "keysize":
            case "ks":
               keySize(cmd, rest);
               break;
            case "blur":
               blur(cmd, rest);
               break;
            case "font":
               font(cmd, rest);
               break;
            case "limbo":
               ModuleManager.get("Limbo").enable();
               break;
            case "panic":
               int count = panic();
               if (count == 0) {
                  reply(cmd, "&cNo modules enabled.");
               } else {
                  Profiles.markModified();
                  reply(cmd, "&7Disabled &b" + count + " &7enabled modules.");
               }
               break;
            case "renameprofile":
               if (args.length != 2) {
                  reply(cmd, "&cInvalid syntax, enter new profile name.");
               } else {
                  renameProfile(cmd, args[1]);
               }
               break;
            case "resetgui":
               resetGui();
               reply(cmd, "&7Reset GUI positions.");
               break;
            case "sb":
               speedBuilders(cmd, rest);
               break;
            case "toggle":
            case "t":
               if (rest.isEmpty()) {
                  reply(cmd, "&cInvalid syntax, enter a module name.");
               } else {
                  Module m = find(rest);
                  if (m == null) {
                     reply(cmd, "&cInvalid module.");
                  } else if (m.noToggle) {
                     reply(cmd, "&cModule cannot be toggled.");
                  } else {
                     m.toggle();
                     reply(cmd, (m.isEnabled() ? "&a+" : "&c-") + " &b" + m.getName() + " &7" + (m.isEnabled() ? "enabled." : "disabled."));
                  }
               }
               break;
            default:
               reply(cmd.length() > 8 ? cmd.substring(0, 8) + "..." : cmd, "&cInvalid command.");
         }

         return true;
      } else {
         return false;
      }
   }

   public static Module find(String name) {
      for (Module m : ModuleManager.modules) {
         if (m.getName().toLowerCase().equals(name.toLowerCase())) {
            return m;
         }
      }

      return null;
   }

   private static void renameProfile(String cmd, String name) {
      Profile current = Profiles.current;
      if (current == null) {
         reply(cmd, "&cNo profile selected.");
      } else if (name.length() <= 14 && Profiles.validName(name)) {
         for (Profile p : Profiles.profiles.keySet()) {
            if (p.name.equals(name)) {
               reply(cmd, "&cProfile already exists.");
               return;
            }
         }

         File file = new File(current.path);
         if (file.exists() && file.isFile()) {
            File to = new File(file.getParent(), name + ".json");
            if (!file.renameTo(to)) {
               reply(cmd, "&cError renaming profile.");
            } else {
               current.set(name, to.getAbsolutePath());
               Module m = Profiles.profiles.get(current);
               if (m != null) {
                  m.name = name;
               }

               reply(cmd, "&7Renamed profile: &b" + name);
            }
         } else {
            reply(cmd, "&cError locating profile.");
         }
      } else {
         reply(cmd, "&cInvalid profile name.");
      }
   }

   public static int panic() {
      int n = 0;

      for (Module m : ModuleManager.modules) {
         if (m.isEnabled() && m != ModuleManager.commandLine) {
            m.disable();
            n++;
         }
      }

      return n;
   }

   public static String commas(int n) {
      String s = String.valueOf(n);
      if (s.length() <= 3) {
         return s;
      } else {
         String[] parts = s.split("\\.");
         String re = "(\\d)(?=(\\d{3})+$)";
         if (parts.length != 2) {
            return s.replaceAll(re, "$1,");
         } else {
            return parts[0].length() <= 3 ? s : parts[0].replaceAll(re, "$1,") + "." + parts[1];
         }
      }
   }

   public static String distance(double d, boolean brackets) {
      char c = (char)(d <= 10.0 ? 99 : (d <= 25.0 ? 54 : (d <= 50.0 ? 101 : (d <= 100.0 ? 97 : 50))));
      String s = "&" + c + (int)d + "m";
      if (brackets && ((ButtonSetting)ModuleManager.setting(ModuleManager.get("Settings"), "Add brackets to distance")).isToggled()) {
         s = "&7(" + s + "&7)";
      }

      return s;
   }

   private static boolean validName(String s) {
      if (s.length() > 16) {
         return false;
      }

      for (char c : s.toCharArray()) {
         if (!Character.isLetterOrDigit(c) && c != '_') {
            return false;
         }
      }

      return true;
   }

   private static String keyName(int n) {
      return n < 0 ? "MB" + (n + 100) : Keyboard.getKeyName(n);
   }

   private static void enemy(String cmd, String[] args) {
      listOrEdit(
         cmd,
         args,
         Friends.enemies,
         " &7enemies added.",
         "&7&oEnemies are highlighted and targeted.",
         " &7enemies.",
         "&7Removed enemy: &b",
         "&7Added enemy: &b"
      );
   }

   private static void friend(String cmd, String[] args) {
      listOrEdit(
         cmd, args, Friends.friends, " &7friends added.", "&7&oFriends are exempt from targeting.", " &7friends.", "&7Removed friend: &b", "&7Added friend: &b"
      );
   }

   private static void listOrEdit(String cmd, String[] args, Set<String> set, String added, String note, String cleared, String removedMsg, String addedMsg) {
      if (args.length < 2) {
         reply(cmd, "&7You have &b" + set.size() + added);
         reply(cmd, note);
         if (!set.isEmpty()) {
            int n = 0;
            StringBuilder sb = new StringBuilder(" &b");

            for (String s : set) {
               if (n > 0) {
                  sb.append("&7, &b");
               }

               sb.append(s);
               if (++n >= 3) {
                  reply(cmd, sb.toString());
                  n = 0;
                  sb.setLength(0);
                  sb.append(" &b");
               }
            }

            if (n > 0) {
               reply(cmd, sb.toString());
            }
         }
      } else {
         if (args[1].equals("-")) {
            reply(cmd, "&7Cleared &b" + set.size() + cleared);
            set.clear();
         } else {
            for (int i = 1; i < args.length; i++) {
               String s = args[i].toLowerCase();
               if (set.contains(s)) {
                  set.remove(s);
                  reply(cmd, removedMsg + s + " &7[&c-&7]");
               } else {
                  set.add(s);
                  reply(cmd, addedMsg + s + " &7[&a+&7]");
               }
            }
         }

         ClientConfig.save();
      }
   }

   private static void ign(String cmd) {
      if (!Chat.inWorld()) {
         reply(cmd, "&cError getting username.");
      } else {
         String name = mc.field_71439_g.func_70005_c_();

         try {
            Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(name), null);
         } catch (Exception var5) {
         }

         ChatComponentText text = new ChatComponentText(Chat.color(Chat.prefix() + lower(tag(cmd, "&7Your username: "))));
         ChatStyle style = new ChatStyle();
         style.func_150209_a(new HoverEvent(Action.SHOW_TEXT, new ChatComponentText(Chat.color(lower("&7Copied to clipboard")))));
         style.func_150241_a(new ClickEvent(net.minecraft.event.ClickEvent.Action.SUGGEST_COMMAND, name));
         String s = "&b" + (name.length() > 1 ? name.charAt(0) + "&b" + name.substring(1) : name);
         text.func_150257_a(new ChatComponentText(Chat.color(s)).func_150255_a(style));
         mc.field_71439_g.func_145747_a(text);
      }
   }

   private static void track(String cmd, String[] args) {
      if (args.length != 2) {
         if (tracking == null) {
            reply(cmd, "&cEnter player name.");
         } else {
            tracking = null;
            reply(cmd, "&7Cleared tracking target.");
         }
      } else if (!validName(args[1])) {
         reply(cmd, "&cInvalid username.");
      } else if (tracking != null && tracking.equalsIgnoreCase(args[1])) {
         reply(cmd, "&cAlready tracking target.");
      } else {
         EntityPlayer target = null;

         for (EntityPlayer p : mc.field_71441_e.field_73010_i) {
            if (p != mc.field_71439_g && p.func_70005_c_().equalsIgnoreCase(args[1])) {
               tracking = p.func_70005_c_();
               target = p;
               break;
            }
         }

         if (target == null) {
            reply(cmd, "&cInvalid player.");
         } else {
            double d = mc.field_71439_g.func_70032_d(target);
            reply(cmd, "&7Tracking &b" + target.func_70005_c_() + " " + distance(d, true));
         }
      }
   }

   private static void bind(String cmd, String[] args) {
      if (args.length != 2 && args.length != 3 && args.length != 4) {
         reply(cmd, "&cInvalid syntax, enter module name and keybind.");
      } else {
         Module m = null;
         String key = null;
         String name;
         if (args.length == 2) {
            name = args[1];
         } else if (args.length == 3) {
            name = args[1] + " " + args[2];
            m = find(name);
            if (m == null) {
               name = args[1];
               key = args[2];
            }
         } else {
            name = args[1] + " " + args[2];
            key = args[3];
         }

         if (m == null) {
            m = find(name);
         }

         if (m == null) {
            reply(cmd, "&cInvalid module.");
         } else if (!m.canBeBound()) {
            reply(cmd, "&cModule cannot be bound.");
         } else if (key == null) {
            if (m.getKeycode() == 0) {
               reply(cmd, "&b" + m.getName() + " &7has no keybind.");
            } else {
               reply(cmd, "&b" + m.getName() + " &7is set to &d" + keyName(m.getKeycode()) + "&7.");
            }
         } else if (key.equals("-")) {
            if (m.getKeycode() == 0) {
               reply(cmd, "&b" + m.getName() + " &7has no keybind.");
            } else {
               m.setBind(0);
               reply(cmd, "&b" + m.getName() + " &7has been unbound.");
            }
         } else {
            key = key.toUpperCase();
            int n = Keyboard.getKeyIndex(key);
            if (n == 0) {
               reply(cmd, "&cKeybind not supported as text, use GUI.");
            } else if (n == m.getKeycode()) {
               reply(cmd, "&b" + m.getName() + " &7is already set to &d" + key + "&7.");
            } else {
               m.setBind(n);
               reply(cmd, "&b" + m.getName() + " &7set to &d" + key + "&7.");
            }
         }
      }
   }

   private static void binds(String cmd, String[] args) {
      if (args.length != 1 && args.length != 2) {
         reply(cmd, "&cInvalid syntax.");
      } else {
         String key = null;
         int n = 0;
         if (args.length == 2 && (n = Keyboard.getKeyIndex(key = args[1].toUpperCase())) == 0) {
            reply(cmd, "&cKeybind not supported as text.");
         } else {
            int count = 0;
            TreeMap<String, ArrayList<String>> map = new TreeMap<>();

            for (Module m : ModuleManager.modules) {
               if (m.getKeycode() != 0 && (key == null || m.getKeycode() == n)) {
                  String k = keyName(m.getKeycode());
                  ArrayList<String> list = map.get(k);
                  if (list == null) {
                     list = new ArrayList<>();
                  }

                  count++;
                  list.add(m.getName());
                  map.put(k, list);
               }
            }

            if (key == null) {
               reply(cmd, "&b" + count + " &7module" + (count == 1 ? " has a keybind" : "s have keybinds") + ".");
            } else {
               reply(cmd, "&b" + count + " &7module" + (count == 1 ? " is" : "s are") + " bound to &d" + key + "&7.");
            }

            for (Entry<String, ArrayList<String>> e : map.entrySet()) {
               StringBuilder sb = new StringBuilder(" &b" + e.getKey() + " &7");
               List<String> list = e.getValue();

               for (int i = 0; i < list.size(); i++) {
                  if (i > 0) {
                     sb.append(", &7");
                  }

                  sb.append(list.get(i));
               }

               line(sb.toString());
            }
         }
      }
   }

   private static void find(String cmd, String name) {
      if (name.isEmpty()) {
         reply(cmd, "&cInvalid syntax, enter a module name.");
      } else {
         Module m = find(name);
         if (m == null) {
            reply(cmd, "&cInvalid module.");
         } else {
            HashMap<String, List<String>> byCategory = new HashMap<>();

            for (Module x : ModuleManager.modules) {
               List<String> list = byCategory.get(x.moduleCategory().name());
               if (list == null) {
                  byCategory.put(x.moduleCategory().name(), list = new ArrayList<>());
               }

               list.add(x.getName());
            }

            for (Entry<String, List<String>> e : byCategory.entrySet()) {
               List<String> list = e.getValue();

               for (int i = 0; i < list.size(); i++) {
                  String s = list.get(i);
                  if (s.equals(m.getName())) {
                     String cat = e.getKey().substring(0, 1).toUpperCase() + e.getKey().substring(1);
                     reply(cmd, "&b" + cat + " &7-> &b" + s + " &7(" + (i + 1) + "/" + list.size() + ")");
                     return;
                  }
               }
            }
         }
      }
   }

   private static void hide(String cmd, String name) {
      if (name.isEmpty()) {
         reply(cmd, "&cInvalid syntax, enter a module name.");
      } else {
         Module m = find(name);
         if (m == null) {
            reply(cmd, "&cInvalid module.");
         } else {
            boolean was = m.isHidden();
            m.toggleHidden();
            if (was == m.isHidden()) {
               reply(cmd, "&cCannot hide this module.");
            } else if (was) {
               reply(cmd, "&b" + m.getName() + " &7is now &avisible &7in HUD.");
            } else {
               reply(cmd, "&b" + m.getName() + " &7is now &chidden &7from HUD.");
            }
         }
      }
   }

   private static void hideKey(String cmd, String args) throws IOException {
      String arg = args == null ? "" : args.trim();
      if (arg.isEmpty()) {
         keybindsUsage(cmd);
      } else {
         String lower = arg.toLowerCase(Locale.ROOT);
         if (lower.equals("list")) {
            List<String> hidden = KeybindsHidden.names();
            if (hidden.isEmpty()) {
               reply(cmd, "&7No modules are hidden from the Keybinds HUD.");
            } else {
               reply(cmd, "&7Hidden from Keybinds (&b" + hidden.size() + "&7): &b" + String.join("&7, &b", hidden));
            }
         } else if (lower.equals("clear")) {
            int count = KeybindsHidden.clear();
            reply(cmd, count == 0 ? "&7Nothing to unhide." : "&7Unhid &b" + count + " &7module(s) from the Keybinds HUD.");
         } else if (!lower.equals("size") && !lower.startsWith("size ")) {
            boolean forceHide = arg.startsWith("+");
            boolean forceShow = arg.startsWith("-");
            String name = !forceHide && !forceShow ? arg : arg.substring(1).trim();
            if (name.isEmpty()) {
               keybindsUsage(cmd);
            } else {
               Module module = findLoose(cmd, name);
               if (module != null) {
                  if (forceHide) {
                     boolean changed = KeybindsHidden.hide(module);
                     reply(
                        cmd,
                        "&b" + module.getName() + (changed ? " &7is now &chidden &7from the Keybinds HUD." : " &7is already hidden from the Keybinds HUD.")
                     );
                  } else if (forceShow) {
                     boolean changed = KeybindsHidden.show(module);
                     reply(cmd, "&b" + module.getName() + (changed ? " &7is now &avisible &7in the Keybinds HUD." : " &7is not hidden from the Keybinds HUD."));
                  } else {
                     boolean hidden = KeybindsHidden.toggle(module);
                     reply(
                        cmd, "&b" + module.getName() + (hidden ? " &7is now &chidden &7from the Keybinds HUD." : " &7is now &avisible &7in the Keybinds HUD.")
                     );
                  }
               }
            }
         } else {
            keySize(cmd, arg.length() > 4 ? arg.substring(4) : "");
         }
      }
   }

   private static void keybindsUsage(String cmd) {
      reply(cmd, "&7Usage: &b" + ChatCommandsModule.prefix + "hidekey +<module>&7, &b-<module>&7, &blist&7, &bclear&7, &bsize <1.0>&7.");
   }

   private static void blur(String cmd, String args) {
      String arg = args == null ? "" : args.trim().toLowerCase(Locale.ROOT);
      boolean on;
      if (arg.isEmpty() || arg.equals("toggle")) {
         on = !blurEnabled();
      } else if (!arg.equals("on") && !arg.equals("true") && !arg.equals("1")) {
         if (!arg.equals("off") && !arg.equals("false") && !arg.equals("0")) {
            reply(cmd, "&7Usage: &b" + ChatCommandsModule.prefix + "blur on&7 / &boff&7 / &btoggle&7.");
            return;
         }

         on = false;
      } else {
         on = true;
      }

      applyBlur(on);
      reply(cmd, "&7HUD blur: " + (on ? "&aON" : "&cOFF") + "&7 (Watermark + Keybinds + Tablist).");
   }

   private static void font(String cmd, String args) {
      String arg = args == null ? "" : args.trim().toLowerCase(Locale.ROOT);
      if (arg.isEmpty()) {
         GuiScreen parent = mc.field_71462_r instanceof GuiChat ? null : mc.field_71462_r;
         mc.func_147108_a(new FontSelectScreen(parent));
      } else {
         FontPreference.Face face;
         if (!arg.equals("auto") && !arg.equals("mixed") && !arg.equals("google")) {
            if (!arg.equals("misans") && !arg.equals("mi")) {
               reply(
                  cmd,
                  "&7Usage: &b"
                     + ChatCommandsModule.prefix
                     + "font&7 opens the picker, &b"
                     + ChatCommandsModule.prefix
                     + "font auto&7 / &bmisans&7 switches directly."
               );
               return;
            }

            face = FontPreference.Face.MISANS;
         } else {
            face = FontPreference.Face.AUTO;
         }

         FontPreference.select(face);
         reply(cmd, "&7UI font: &b" + face.latinTitle() + "&7 (Chinese stays MiSans).");
      }
   }

   private static boolean blurEnabled() {
      return (WatermarkModule.frostedGlass == null || WatermarkModule.frostedGlass.isToggled())
         && (KeybindsModule.frostedGlass == null || KeybindsModule.frostedGlass.isToggled())
         && WatermarkModule.tablistFrosted();
   }

   private static void applyBlur(boolean on) {
      if (WatermarkModule.frostedGlass != null) {
         WatermarkModule.frostedGlass.set(on);
      }

      if (KeybindsModule.frostedGlass != null) {
         KeybindsModule.frostedGlass.set(on);
      }

      if (WatermarkModule.tablistFrostedGlass != null) {
         WatermarkModule.tablistFrostedGlass.set(on);
      }
   }

   private static Module findLoose(String cmd, String name) {
      Module exact = find(name);
      if (exact != null) {
         return exact;
      }

      String query = name.toLowerCase(Locale.ROOT);
      List<Module> matches = new ArrayList<>();

      for (Module candidate : ModuleManager.modules) {
         if (candidate.getName().toLowerCase(Locale.ROOT).contains(query)) {
            matches.add(candidate);
         }
      }

      if (matches.size() == 1) {
         return matches.get(0);
      }

      if (matches.isEmpty()) {
         reply(cmd, "&cInvalid module.");
         return null;
      }

      StringBuilder builder = new StringBuilder();

      for (int i = 0; i < matches.size() && i < 4; i++) {
         if (i > 0) {
            builder.append("&7, &b");
         }

         builder.append(matches.get(i).getName());
      }

      reply(cmd, "&cAmbiguous module: &b" + builder + (matches.size() > 4 ? "&7..." : ""));
      return null;
   }

   private static void keySize(String cmd, String args) {
      if (KeybindsModule.instance != null && KeybindsModule.scale != null) {
         String arg = args == null ? "" : args.trim();
         double current = KeybindsModule.scale.getInput();
         if (arg.isEmpty()) {
            reply(cmd, "&7Keybinds size: &b" + size(current) + " &7(range &b0.50-2.00&7).");
         } else {
            double next;
            try {
               if (arg.equals("+")) {
                  next = current + 0.05;
               } else if (arg.equals("-")) {
                  next = current - 0.05;
               } else if (arg.startsWith("+")) {
                  next = current + parseSize(arg.substring(1));
               } else if (arg.startsWith("-")) {
                  next = current - parseSize(arg.substring(1));
               } else {
                  next = parseSize(arg);
               }
            } catch (NumberFormatException e) {
               reply(cmd, "&cInvalid size, use e.g. &b" + ChatCommandsModule.prefix + "keysize 1.2&7.");
               return;
            }

            KeybindsModule.scale.setValue(next);
            reply(cmd, "&7Keybinds size: &b" + size(KeybindsModule.scale.getInput()) + "&7.");
         }
      } else {
         reply(cmd, "&cThe Keybinds module is not loaded.");
      }
   }

   private static double parseSize(String value) {
      String text = value.trim();
      boolean percent = text.endsWith("%");
      if (percent) {
         text = text.substring(0, text.length() - 1).trim();
      }

      double parsed = Double.parseDouble(text);
      if (!Double.isNaN(parsed) && !Double.isInfinite(parsed)) {
         return percent ? parsed / 100.0 : parsed;
      } else {
         throw new NumberFormatException("not a number");
      }
   }

   private static String size(double value) {
      return String.format(Locale.ROOT, "%.2fx", value);
   }

   public static void resetGui() {
      if (ClickGui.categories != null) {
         float y = 5.0F;

         for (CategoryComponent c : ClickGui.categories) {
            for (Component comp : c.modules) {
               ModuleComponent mc = (ModuleComponent)comp;
               if (mc.opened) {
                  mc.toggleOpen();
               }
            }

            c.x = 5.0F;
            c.y = y;
            c.setOpened(false);
            y += 20.0F;
         }
      }
   }

   private static void play(String cmd, String[] args) {
      if (!Hypixel.onHypixel()) {
         reply(cmd, "&cMust be on Hypixel!");
      } else if (args.length != 2) {
         reply(cmd, "&7All modes");
         line(" &bbridge &7Bridge duel");
         line(" &bclassic &7Classic duel");
         line(" &bop &7OP duel");
         line(" &bsumo &7Sumo duel");
         line(" &buhc &7UHC duel");
         line(" &bbw[1-4,24,d,p] &7Bed Wars");
         line(" &bswn[1,2] &7Sky Wars Normal");
         line(" &bswi[1,2] &7Sky Wars Insane");
         line(" &bmm &7Murder Mystery Classic");
         line(" &bsb &7Speed Builders");
      } else {
         String mode = "";
         switch (args[1].toLowerCase()) {
            case "bridge":
               mode = "duels_bridge_duel";
               break;
            case "classic":
               mode = "duels_classic_duel";
               break;
            case "op":
               mode = "duels_op_duel";
               break;
            case "sumo":
               mode = "duels_sumo_duel";
               break;
            case "uhc":
               mode = "duels_uhc_duel";
               break;
            case "bw1":
               mode = "bedwars_eight_one";
               break;
            case "bw2":
               mode = "bedwars_eight_two";
               break;
            case "bw3":
               mode = "bedwars_four_three";
               break;
            case "bw4":
               mode = "bedwars_four_four";
               break;
            case "bw24":
               mode = "bedwars_two_four";
               break;
            case "bwd":
               mode = "bedwars_two_one_duels";
               break;
            case "bwp":
               mode = "bedwars_practice";
               break;
            case "swn1":
               mode = "solo_normal";
               break;
            case "swn2":
               mode = "teams_normal";
               break;
            case "swi1":
               mode = "solo_insane";
               break;
            case "swi2":
               mode = "teams_insane";
               break;
            case "mm":
               mode = "murder_classic";
               break;
            case "sb":
               mode = "build_battle_speed_builders";
         }

         if (mode.isEmpty()) {
            reply(cmd, "&cInvalid mode, use &b.play");
         } else {
            mc.field_71439_g.func_71165_d("/play " + mode);
         }
      }
   }

   private static void time(String cmd, String[] args) {
      if (args.length != 2) {
         reply(cmd, "&cInvalid syntax, enter day/sunset/night/vanilla.");
      } else {
         Module weather = ModuleManager.get("Weather");
         SliderSetting time = (SliderSetting)ModuleManager.setting(weather, "Time");
         switch (args[1].toLowerCase()) {
            case "day":
               time.setValue(14.1);
               weather.enable();
               reply(cmd, "&7Set time to &bday&7.");
               break;
            case "sunset":
               time.setValue(21.0);
               weather.enable();
               reply(cmd, "&7Set time to &bsunset&7.");
               break;
            case "night":
               time.setValue(2.1);
               weather.enable();
               reply(cmd, "&7Set time to &bnight&7.");
               break;
            case "vanilla":
               time.setValue(0.0);
               reply(cmd, "&7Set time to &bvanilla&7.");
               break;
            default:
               reply(cmd, "&cInvalid time, enter day/sunset/night/vanilla.");
         }
      }
   }

   private static void speedBuilders(String cmd, String theme) {
      if (speedBuilderScores.isEmpty()) {
         reply(cmd, "&cNo speed builder scores saved.");
      } else {
         if (theme.isEmpty()) {
            double total = 0.0;

            for (Entry<String, Double> e : speedBuilderScores.entrySet()) {
               total += e.getValue();
            }

            reply(
               cmd,
               "&b"
                  + SliderSetting.formatNumber(round(total / speedBuilderScores.size(), 1))
                  + "s &7average time with &b"
                  + speedBuilderScores.size()
                  + " &7builds"
            );
            reply(cmd, "&7Fastest times:");
            speedBuilderScores.entrySet().stream().sorted(Entry.comparingByValue()).limit(5L).forEach(ex -> score(cmd, ex));
            reply(cmd, "&7Slowest times:");
            speedBuilderScores.entrySet().stream().sorted(Entry.<String, Double>comparingByValue().reversed()).limit(5L).forEach(ex -> score(cmd, ex));
         } else {
            String name = null;
            String difficulty = null;
            double d = 0.0;

            for (Entry<String, Double> e : speedBuilderScores.entrySet()) {
               if (e.getKey().toLowerCase().startsWith(theme.toLowerCase() + "-")) {
                  String[] parts = e.getKey().split("-");
                  name = parts[0];
                  difficulty = parts[1];
                  d = e.getValue();
               }
            }

            if (name == null) {
               reply(cmd, "&cTheme not found.");
            } else {
               String c = difficulty.equals("Simple") ? "&2" : (difficulty.equals("Easy") ? "&a" : (difficulty.equals("Medium") ? "&6" : "&c"));
               reply(cmd, "&e" + name + " " + c + difficulty + " &7- &b" + d + "s");
            }
         }
      }
   }

   private static void score(String cmd, Entry<String, Double> e) {
      reply(cmd, " &e" + e.getKey().split("-")[0] + " &7- &b" + e.getValue() + "s");
   }

   private static double round(double d, int places) {
      double p = Math.pow(10.0, places);
      return Math.round(d * p) / p;
   }

   public static void tick() {
      if (pingSentAt == -1L) {
         pingSentAt = System.currentTimeMillis();
         StringBuilder sb = new StringBuilder();
         int n = RANDOM.nextInt(3) + 4;

         for (int i = 0; i < n; i++) {
            sb.append('/');
         }

         mc.field_71439_g.func_71165_d(sb.toString());
      } else if (pingSentAt > 0L && System.currentTimeMillis() - pingSentAt > 3000L) {
         pingSentAt = 0L;
         reply("ping", "&cPing timed out.");
      }
   }

   public static void onChat(ClientChatReceivedEvent event, String s) {
      if (s.startsWith("Unknown command")) {
         event.setCanceled(true);
         long l = Math.max(System.currentTimeMillis() - pingSentAt - 20L, 0L);
         String c = "&";
         c = l < 30L ? c + "2" : (l < 80L ? c + "a" : (l < 130L ? c + "e" : (l < 180L ? c + "6" : (l < 230L ? c + "c" : c + "4"))));
         reply("ping", "&7Your ping: " + c + l + "&7ms");
         pingSentAt = 0L;
      }
   }

   private static void help(String cmd) {
      reply(cmd, "&7Commands - &dGeneral");
      line(" &b.ask [msg] &7Talk to Raven AI.");
      line(" &b.clear &7Clears the chat.");
      line(" &b.ign/name &7Copy your username.");
      line(" &b.enemy/e (name/-) &7Manage enemies.");
      line(" &b.fakechat (text) &7Print fake messages.");
      line(" &b.fakeplayer [health] &7Spawn a practice player. Health or Victory Effect Debug enables damage.");
      line(" &b.fakeplayer clear &7Remove all local practice players.");
      line(" &b.fps &7Check your framerate.");
      line(" &b.friend/f (name/-) &7Manage friends.");
      line(" &b.ping &7Estimate your ping.");
      line(" &b.play/p (mode) &7Quick play Hypixel games.");
      line(" &b.requeue/rq &7Requeue last Hypixel gamemode.");
      line(" &b.stats &7View your Raven stats.");
      line(" &b.time [time] &7Set world time.");
      line(" &b.track [name] &7Highlight a player.");
      line(" &b.rotate [yaw] [pitch] &7Set rotations.");
      reply(cmd, "&7Commands - &dModules");
      line(" &b.cname [name] &7Set name hider name.");
      line(" &b.binds (key) &7List module binds.");
      line(" &b.bind/b [module] (key/-) &7Bind a module.");
      line(" &b.find [module] &7Find a module in GUI.");
      line(" &b.hide [module] &7Hide a module from HUD.");
      line(" &b.hidekey (+/-/list/clear/size) [module] &7Hide modules from the Keybinds HUD.");
      line(" &b.keysize [1.0] &7Resize the Keybinds HUD.");
      line(" &b.blur (on/off) &7Toggle the frosted glass on the Onyx HUDs.");
      line(" &b.font (auto/misans) &7Pick the UI font (Chinese stays MiSans).");
      line(" &b.limbo &7Sends you to Hypixel limbo.");
      line(" &b.panic &7Disable all modules.");
      line(" &b.renameprofile [name] &7Rename profile.");
      line(" &b.resetgui &7Reset GUI positions.");
      line(" &b.sb (theme) &7View speed builder stats.");
      line(" &b.toggle/t [module] &7Toggle a module.");
   }
}
