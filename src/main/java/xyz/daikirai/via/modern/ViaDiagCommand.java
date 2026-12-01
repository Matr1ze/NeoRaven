package xyz.daikirai.via.modern;

import com.viaversion.viaversion.api.Via;
import com.viaversion.viaversion.api.protocol.version.ProtocolVersion;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerAddress;
import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.command.WrongUsageException;
import net.minecraft.util.BlockPos;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.EnumChatFormatting;

import java.util.List;

/**
 * {@code /boopviadiag} - prints the cross-version state without connecting anywhere.
 *
 * <p>Diagnosing "cross-version does not work" from a log means correlating a state machine, a ping
 * reply, a protocol path and a pipeline dump across several hundred lines of unrelated output. This
 * command answers the same questions on demand, in order, in one screen:</p>
 *
 * <ol>
 *   <li>whether Via loaded, and what it says when it did not;</li>
 *   <li>how many versions are reachable and what the newest is;</li>
 *   <li>the translation chain to a version, which is where a missing add-on shows up;</li>
 *   <li>what a status ping to a host returns, and as which protocol it was asked.</li>
 * </ol>
 *
 * <p>Each line is a value that was just read, not a cached summary, so running it twice after a
 * change shows the change.</p>
 */
public final class ViaDiagCommand extends CommandBase {

    @Override
    public String getCommandName() {
        return "boopviadiag";
    }

    @Override
    public String getCommandUsage(ICommandSender sender) {
        return "/boopviadiag [host] [port] | /boopviadiag debug <on|off>";
    }

    @Override
    public int getRequiredPermissionLevel() {
        // Client-side command; the server never sees it.
        return 0;
    }

    @Override
    public boolean canCommandSenderUseCommand(ICommandSender sender) {
        return true;
    }

    @Override
    public List<String> addTabCompletionOptions(ICommandSender sender, String[] args, BlockPos pos) {
        if (args.length == 1) return getListOfStringsMatchingLastWord(args, "debug", "hypixel.net", "mc.hypixel.net");
        if (args.length == 2 && "debug".equalsIgnoreCase(args[0])) {
            return getListOfStringsMatchingLastWord(args, "on", "off");
        }
        return null;
    }

    @Override
    public void processCommand(ICommandSender sender, String[] args) throws CommandException {
        if (args.length > 0 && "debug".equalsIgnoreCase(args[0])) {
            if (args.length != 2 || !("on".equalsIgnoreCase(args[1]) || "off".equalsIgnoreCase(args[1]))) {
                throw new WrongUsageException("/boopviadiag debug <on|off>");
            }
            ViaClient.setDebug("on".equalsIgnoreCase(args[1]));
            say(sender, "§7Via debug: §f" + ViaClient.debugging());
            return;
        }
        if (args.length > 2) throw new WrongUsageException(getCommandUsage(sender));
        Integer port = args.length == 2 ? parseInt(args[1], 1, 65535) : null;
        say(sender, "§8§m                                        ");
        say(sender, "§5Boop§8 / §bVia diagnostics");

        // 1. Load state.
        ViaClient.State state = ViaClient.state();
        say(sender, "§7state: §f" + state + "§7  ready: §f" + ViaClient.ready()
                + "§7  debug: §f" + ViaClient.debugging());
        String problem = ViaClient.problem();
        if (problem != null) say(sender, "§cproblem: §f" + problem);
        String disabled = ViaHooks.disabledReason();
        if (disabled != null) say(sender, "§cdisabled: §f" + disabled);

        // Do not enter ViaManager while initialization is incomplete or it has been disabled.
        if (ViaClient.ready() && disabled == null) {
            try {
                say(sender, "§7versions: §f" + ViaVersions.selectable().size()
                        + "§7  newest: §f" + ViaVersions.newestRelease()
                        + "§7  native: §f" + ViaVersions.nativeVersion());
            } catch (Throwable t) {
                say(sender, "§cversions: §f" + t);
            }

            // 3. The chain to the newest version, which is where an unregistered add-on shows up.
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

        // 4. What the player has chosen.
        try {
            say(sender, "§7global choice: §f" + ViaSettings.global());
        } catch (Throwable t) {
            say(sender, "§cglobal choice: §f" + t);
        }

        // 5. Optional ping.
        if (args.length >= 1) {
            ping(sender, args[0], port);
        } else {
            say(sender, "§8/boopviadiag <host> [port] §7to test a status ping");
        }
        say(sender, "§8§m                                        ");
    }

    private void ping(ICommandSender sender, String inputHost, Integer explicitPort) {
        say(sender, "§7status probes for §f" + inputHost
                + (explicitPort == null ? "" : ":" + explicitPort) + "§7 ...");
        Thread thread = new Thread(() -> {
            try {
                // Match vanilla's host:port/SRV parsing unless the user supplied a separate port.
                ServerAddress parsed = explicitPort == null ? ServerAddress.fromString(inputHost) : null;
                if (explicitPort == null && parsed == null) throw new IllegalArgumentException("Invalid server address");
                String host = parsed == null ? inputHost : parsed.getIP();
                int port = parsed == null ? explicitPort : parsed.getPort();
                if (port < 1 || port > 65535) throw new IllegalArgumentException("Port must be 1..65535");
                java.net.InetAddress address = java.net.InetAddress.getByName(host);
                say(sender, "§7input=§f" + inputHost + "§7 handshakeHost=§f" + host
                        + "§7 socket=§f" + address.getHostAddress() + ":" + port);
                ProtocolVersion newest = ViaClient.ready() && ViaHooks.disabledReason() == null
                        ? ViaVersions.newestRelease() : null;

                // These are two status responses to different announced protocols. Neither proves
                // that login succeeds or identifies the server's underlying implementation.
                Integer asNative = ViaDetect.ping(address, port, host, 4000, 47);
                say(sender, "§7probe as §f1.8 §7-> protocol §f" + asNative
                        + "§7  (§f" + describeReply(asNative) + "§7)");
                if (newest != null) {
                    Integer asNewest = ViaDetect.ping(address, port, host, 4000, newest.getVersion());
                    say(sender, "§7probe as §f" + newest + " §7-> protocol §f" + asNewest
                            + "§7  (§f" + describeReply(asNewest) + "§7)");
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
        if (protocol == null) return "no valid status response";
        if (protocol == 47) return "1.8.x (native)";
        if (!ViaClient.ready() || ViaHooks.disabledReason() != null) return "unmapped (Via not ready)";
        ProtocolVersion mapped = ViaVersions.fromServerProtocol(protocol);
        return mapped == null ? "unknown/unreachable" : mapped.getName();
    }

    private static void say(ICommandSender sender, String line) {
        ViaClient.LOGGER.info("[diag] {}", EnumChatFormatting.getTextWithoutFormattingCodes(line)
                .replace('\r', ' ').replace('\n', ' '));
        Minecraft.getMinecraft().addScheduledTask(() -> sender.addChatMessage(new ChatComponentText(line)));
    }
}
