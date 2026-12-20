package xyz.daikirai.via.modern;

import com.viaversion.viaversion.api.Via;
import com.viaversion.viaversion.api.protocol.version.ProtocolVersion;
import java.net.InetAddress;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerAddress;
import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.command.WrongUsageException;
import net.minecraft.util.BlockPos;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.EnumChatFormatting;

public final class ViaDiagCommand extends CommandBase {
   public String func_71517_b() {
      return "boopviadiag";
   }

   public String func_71518_a(ICommandSender sender) {
      return "/boopviadiag [host] [port] | /boopviadiag debug <on|off>";
   }

   public int func_82362_a() {
      return 0;
   }

   public boolean func_71519_b(ICommandSender sender) {
      return true;
   }

   public List<String> func_180525_a(ICommandSender sender, String[] args, BlockPos pos) {
      if (args.length == 1) {
         return func_71530_a(args, new String[]{"debug", "hypixel.net", "mc.hypixel.net"});
      } else {
         return args.length == 2 && "debug".equalsIgnoreCase(args[0]) ? func_71530_a(args, new String[]{"on", "off"}) : null;
      }
   }

   public void func_71515_b(ICommandSender sender, String[] args) throws CommandException {
      if (args.length > 0 && "debug".equalsIgnoreCase(args[0])) {
         if (args.length == 2 && ("on".equalsIgnoreCase(args[1]) || "off".equalsIgnoreCase(args[1]))) {
            ViaClient.setDebug("on".equalsIgnoreCase(args[1]));
            say(sender, "§7Via debug: §f" + ViaClient.debugging());
         } else {
            throw new WrongUsageException("/boopviadiag debug <on|off>", new Object[0]);
         }
      } else {
         if (args.length > 2) {
            throw new WrongUsageException(this.func_71518_a(sender), new Object[0]);
         }

         Integer port = args.length == 2 ? func_175764_a(args[1], 1, 65535) : null;
         say(sender, "§8§m                                        ");
         say(sender, "§5Boop§8 / §bVia diagnostics");
         ViaClient.State state = ViaClient.state();
         say(sender, "§7state: §f" + state + "§7  ready: §f" + ViaClient.ready() + "§7  debug: §f" + ViaClient.debugging());
         String problem = ViaClient.problem();
         if (problem != null) {
            say(sender, "§cproblem: §f" + problem);
         }

         String disabled = ViaHooks.disabledReason();
         if (disabled != null) {
            say(sender, "§cdisabled: §f" + disabled);
         }

         if (ViaClient.ready() && disabled == null) {
            try {
               say(
                  sender,
                  "§7versions: §f"
                     + ViaVersions.selectable().size()
                     + "§7  newest: §f"
                     + ViaVersions.newestRelease()
                     + "§7  native: §f"
                     + ViaVersions.nativeVersion()
               );
            } catch (Throwable t) {
               say(sender, "§cversions: §f" + t);
            }

            try {
               ProtocolVersion newest = ViaVersions.newestRelease();
               say(sender, "§7path: §f" + ViaVersions.describePath(newest));
               say(sender, "§7manager initialized: §f" + Via.getManager().isInitialized());
            } catch (Throwable t) {
               say(sender, "§cpath: §f" + t);
            }
         } else {
            say(sender, "§7versions/path: §8unavailable until Via is ready");
         }

         try {
            say(sender, "§7global choice: §f" + ViaSettings.global());
         } catch (Throwable t) {
            say(sender, "§cglobal choice: §f" + t);
         }

         if (args.length >= 1) {
            this.ping(sender, args[0], port);
         } else {
            say(sender, "§8/boopviadiag <host> [port] §7to test a status ping");
         }

         say(sender, "§8§m                                        ");
      }
   }

   private void ping(ICommandSender sender, String inputHost, Integer explicitPort) {
      say(sender, "§7status probes for §f" + inputHost + (explicitPort == null ? "" : ":" + explicitPort) + "§7 ...");
      Thread thread = new Thread(() -> {
         try {
            ServerAddress parsed = explicitPort == null ? ServerAddress.func_78860_a(inputHost) : null;
            if (explicitPort == null && parsed == null) {
               throw new IllegalArgumentException("Invalid server address");
            }

            String host = parsed == null ? inputHost : parsed.func_78861_a();
            int port = parsed == null ? explicitPort : parsed.func_78864_b();
            if (port < 1 || port > 65535) {
               throw new IllegalArgumentException("Port must be 1..65535");
            }

            InetAddress address = InetAddress.getByName(host);
            say(sender, "§7input=§f" + inputHost + "§7 handshakeHost=§f" + host + "§7 socket=§f" + address.getHostAddress() + ":" + port);
            ProtocolVersion newest = ViaClient.ready() && ViaHooks.disabledReason() == null ? ViaVersions.newestRelease() : null;
            Integer asNative = ViaDetect.ping(address, port, host, 4000, 47);
            say(sender, "§7probe as §f1.8 §7-> protocol §f" + asNative + "§7  (§f" + describeReply(asNative) + "§7)");
            if (newest != null) {
               Integer asNewest = ViaDetect.ping(address, port, host, 4000, newest.getVersion());
               say(sender, "§7probe as §f" + newest + " §7-> protocol §f" + asNewest + "§7  (§f" + describeReply(asNewest) + "§7)");
               if (asNative != null && asNative.equals(asNewest)) {
                  say(sender, "§eThe two status probes returned the same protocol.");
               }
            } else {
               say(sender, "§7newest-version probe: §8skipped (Via is not ready)");
            }

            say(sender, "§7Status responses do not prove login success. Enable debug, then reconnect to capture the handshake.");
         } catch (Throwable t) {
            say(sender, "§cping failed: §f" + t);
         }
      }, "Boop-ViaDiag");
      thread.setDaemon(true);
      thread.start();
   }

   private static String describeReply(Integer protocol) {
      if (protocol == null) {
         return "no valid status response";
      } else if (protocol == 47) {
         return "1.8.x (native)";
      } else if (ViaClient.ready() && ViaHooks.disabledReason() == null) {
         ProtocolVersion mapped = ViaVersions.fromServerProtocol(protocol);
         return mapped == null ? "unknown/unreachable" : mapped.getName();
      } else {
         return "unmapped (Via not ready)";
      }
   }

   private static void say(ICommandSender sender, String line) {
      ViaClient.LOGGER.info("[diag] {}", new Object[]{EnumChatFormatting.func_110646_a(line).replace('\r', ' ').replace('\n', ' ')});
      Minecraft.func_71410_x().func_152344_a(() -> sender.func_145747_a(new ChatComponentText(line)));
   }
}
