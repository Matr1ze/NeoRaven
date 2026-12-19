package xyz.daikirai.gui.onyx.menu;

import static xyz.daikirai.client.UiLanguage.text;
import static xyz.daikirai.client.UiLanguage.format;

import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.multiplayer.GuiConnecting;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerList;
import net.minecraft.client.network.OldServerPinger;
import xyz.daikirai.gui.onyx.material.Material;
import xyz.daikirai.gui.onyx.render.Typeface;
import xyz.daikirai.gui.onyx.render.UI;
import xyz.daikirai.via.ViaCompatibility;

import java.util.ArrayList;
import java.util.List;

/** Android-style multiplayer screen: saved servers as a Material list with live ping readouts. */
public final class AndroidMultiplayerScreen extends AndroidListScreen {

    /** One daemon thread for all pings; a batch is serialised and never touches the render thread. */
    private static final java.util.concurrent.ExecutorService PING_THREAD =
            java.util.concurrent.Executors.newSingleThreadExecutor(new java.util.concurrent.ThreadFactory() {
                @Override
                public Thread newThread(Runnable runnable) {
                    Thread thread = new Thread(runnable, "neoraven-server-ping");
                    thread.setDaemon(true);
                    return thread;
                }
            });

    private ServerList servers;
    private OldServerPinger pinger;
    private final List<ServerData> entries = new ArrayList<ServerData>();
    private volatile int pingGeneration;
    private ServerData connection;
    private boolean handingOff;

    public AndroidMultiplayerScreen(GuiScreen parent) {
        super(parent, MenuMotion.App.SERVERS);
    }

    @Override
    protected void onShown() {
        if (servers == null) {
            servers = new ServerList(mc);
        }
        if (pinger == null) {
            pinger = new OldServerPinger();
        }
        reload();
        connection = null;
        pingAll();
    }

    private void reload() {
        entries.clear();
        try {
            servers.loadServerList();
            for (int i = 0; i < servers.countServers(); i++) {
                ServerData data = servers.getServerData(i);
                if (data != null) {
                    entries.add(data);
                }
            }
        } catch (Exception ignored) {
        }
        selected = -1;
        scrollTarget = 0.0F;
    }

    /**
     * Pings every saved server <b>off the render thread</b>.
     *
     * <p>{@code OldServerPinger.ping()} is not a "send a ping packet" call: it does a blocking
     * {@code InetAddress.getByName}, then {@code NetworkManager.createNetworkManagerAndConnect(...)}
     * which ends in {@code connect(...).syncUninterruptibly()} — i.e. it waits for the TCP handshake
     * of every server before returning. Called from {@code initGui} that stalls the client for the sum
     * of all of them (measured: 1.76 s for three servers, 1.5 s of it one slow host), every time the
     * screen is opened. Here the batch runs on one daemon thread and the list simply shows "Pinging…"
     * until the numbers arrive; {@code pingPendingNetworks()} still processes the replies on the main
     * thread via {@link #updateScreen()}.</p>
     */
    private void pingAll() {
        if (pinger == null) {
            return;
        }
        final List<ServerData> batch = new ArrayList<ServerData>(entries);
        int generation = ++pingGeneration;
        for (ServerData entry : batch) {
            entry.pingToServer = -1L;
        }
        if (batch.isEmpty()) {
            pingPendingNow();
            return;
        }
        final OldServerPinger target = pinger;
        PING_THREAD.execute(new Runnable() {
            @Override
            public void run() {
                for (ServerData entry : batch) {
                    if (generation != pingGeneration) {
                        return;
                    }
                    try {
                        target.ping(entry);
                    } catch (Throwable ignored) {
                        entry.pingToServer = -1L;
                    }
                }
            }
        });
    }

    private void pingPendingNow() {
        if (pinger != null) {
            pinger.pingPendingNetworks();
        }
    }

    @Override
    public void updateScreen() {
        pingPendingNow();
    }

    @Override
    public void onGuiClosed() {
        super.onGuiClosed();
        pingGeneration++;
        if (pinger != null) {
            pinger.clearPendingNetworks();
        }
    }

    boolean handingOffToConnection() {
        return handingOff;
    }

    boolean ownsConnection(ServerData server) {
        return connection != null && connection == server;
    }

    @Override
    protected String title() {
        return "Multiplayer";
    }

    @Override
    protected String caption() {
        return format(entries.size() == 1 ? "%d server" : "%d servers", entries.size());
    }

    @Override
    protected int rowCount() {
        return entries.size();
    }

    @Override
    protected String emptyText() {
        return "No servers yet - add one to join";
    }

    @Override
    protected float rowHeight() {
        return 56.0F;
    }

    @Override
    protected void drawRow(int index, float x, float y, float width, float height) {
        ServerData data = entries.get(index);
        float cy = y + height / 2;
        M3Page.badge(ui, "\ue894", 0, x + 14, cy);
        float available = width - 166;
        String name = data.serverName == null ? "" : data.serverName;
        String address = data.serverIP == null ? "" : data.serverIP;
        String motd = data.serverMOTD == null ? "" : stripColors(data.serverMOTD).replace('\n', ' ').trim();
        float titleY = cy - (motd.isEmpty() ? 7 : 15);
        ui.text(Typeface.BODY_MEDIUM, ui.truncate(Typeface.BODY_MEDIUM, name, available), x + 40, titleY,
                AndroidWallpaper.ink(), UI.ALIGN_LEFT);
        ui.text(Typeface.CAPTION, ui.truncate(Typeface.CAPTION, address, available), x + 40, titleY + 16,
                AndroidWallpaper.softInk(), UI.ALIGN_LEFT);
        if (!motd.isEmpty()) {
            ui.text(Typeface.CAPTION, ui.truncate(Typeface.CAPTION, motd, width - 80), x + 40, titleY + 31,
                    AndroidWallpaper.softInk(), UI.ALIGN_LEFT);
        }
        drawPing(x + width, cy, data);
    }

    @Override protected String searchHint() { return "Search servers"; }
    @Override protected String emptyIcon() { return "\ue894"; }
    @Override protected String searchText(int index) {
        ServerData server = entries.get(index);
        return server.serverName + " " + server.serverIP;
    }

    /** Removes legacy colour/format codes, including the "\\u00a7x" hex form. */
    private static String stripColors(String text) {
        return text.replaceAll("\u00a7[0-9a-fk-orA-FK-OR]", "").replaceAll("\u00a7x(\u00a7[0-9a-fA-F]){6}", "")
                .replaceAll("\u00a7.", "");
    }

    /** Four signal bars plus the player count, like the vanilla ping readout. */
    private void drawPing(float right, float cy, ServerData data) {
        long ping = data.pingToServer;
        int bars = 0;
        int color = 0xFF9AA0A6;
        if (ping >= 0) {
            if (ping < 150L) {
                bars = 4;
                color = 0xFF2E7D32;
            } else if (ping < 350L) {
                bars = 3;
                color = 0xFF689F38;
            } else if (ping < 700L) {
                bars = 2;
                color = 0xFFF9A825;
            } else {
                bars = 1;
                color = 0xFFC62828;
            }
        }
        for (int i = 0; i < 4; i++) {
            float h = 5.0F + i * 3.0F;
            float x = right - 30.0F + i * 6.0F;
            ui.rounded(x, cy + 8.0F - h, 4.0F, h, 1.5F,
                    i < bars ? color : Material.withAlpha(color, 0.22F));
        }
        // populationInfo arrives with §7/§8 colour codes; the M3 caption supplies the colour here.
        String label = data.populationInfo == null ? "" : stripColors(data.populationInfo);
        if (label.isEmpty()) {
            label = ping < 0 ? text("Pinging\u2026") : (ping + " ms");
        }
        ui.text(Typeface.CAPTION, ui.truncate(Typeface.CAPTION, label, 74.0F), right - 52.0F, cy - 12.0F,
                AndroidWallpaper.softInk(), UI.ALIGN_RIGHT);
    }

    @Override
    protected void activate(int index) {
        join(index);
    }

    private void join(int index) {
        if (index < 0 || index >= entries.size() || busy) {
            return;
        }
        selected = index;
        showRow(index);
        connect(entries.get(index));
    }

    /** Start networking immediately. The dialog fades independently of the connection. */
    void connect(ServerData data) {
        handingOff = true;
        try {
            GuiConnecting screen = new GuiConnecting(this, mc, data);
            mc.displayGuiScreen(screen);
            if (mc.currentScreen == screen) {
                rememberSelection();
                connection = data;
                AndroidScreens.rememberServerList(this);
            }
        } finally {
            handingOff = false;
        }
    }

    @Override
    protected void buildActions(List<Action> actions) {
        actions.add(new Action(Tone.PRIMARY, "\ue037", "Join", () -> join(selected), selected >= 0));
        actions.add(new Action(Tone.NORMAL, "\ue894", "Direct connect", this::directConnect, true));
        actions.add(new Action(selected < 0 ? Tone.PRIMARY : Tone.NORMAL, "\ue145", "Add server",
                () -> mc.displayGuiScreen(new AndroidServerScreen(this, -1)), true));
        actions.add(new Action(Tone.NORMAL, "\ue3c9", "Edit",
                () -> mc.displayGuiScreen(new AndroidServerScreen(this, selected)), selected >= 0));
        actions.add(new Action(Tone.DELETE, "\ue872", "Delete", this::askDelete, selected >= 0));
        if (ViaCompatibility.available()) {
            actions.add(new Action(Tone.NORMAL, "\ue8d4", text("Protocol") + " " + ViaCompatibility.name(ViaCompatibility.target()),
                    () -> ViaCompatibility.openSelector(this), true));
        }
        actions.add(new Action(Tone.NORMAL, "\ue5d5", "Refresh", this::pingAll, true));
    }

    /**
     * Opens the direct-connect dialog, prefilled with the selected server so the button also works as
     * "join this address once more, maybe with a different port".
     */
    private void directConnect() {
        String initial = "";
        if (selected >= 0 && selected < entries.size()) {
            ServerData data = entries.get(selected);
            if (data.serverIP != null) {
                initial = data.serverIP;
            }
        }
        mc.displayGuiScreen(new AndroidDirectConnectScreen(this, initial));
    }

    private void askDelete() {
        if (selected < 0 || selected >= entries.size()) {
            return;
        }
        final int index = selected;
        final ServerData data = entries.get(index);
        confirm("Remove server?", format("\"%s\" will be removed from your list.", data.serverName), "Remove",
                () -> remove(index));
    }

    private void remove(int index) {
        try {
            servers.removeServerData(index);
            servers.saveServerList();
        } catch (Exception ignored) {
        }
        reload();
        selected = Math.min(index, entries.size() - 1);
    }

    // ------------------------------------------------------------------ //
    // Used by the add/edit dialog
    // ------------------------------------------------------------------ //

    void store(int index, String name, String address) {
        try {
            if (index >= 0 && index < servers.countServers()) {
                servers.removeServerData(index);
            }
            ServerData data = new ServerData(name, address, false);
            servers.addServerData(data);
            servers.saveServerList();
        } catch (Exception ignored) {
        }
        reload();
        pingAll();
    }

    ServerData entry(int index) {
        return index >= 0 && index < entries.size() ? entries.get(index) : null;
    }
}
