package xyz.daikirai.gui.onyx;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.resources.I18n;
import xyz.daikirai.client.UiLanguage;
import xyz.daikirai.module.render.WarpTransitionModule;
import xyz.daikirai.via.modern.ViaHooks;

/** Native terrain UI for world changes, separate from the initial connection dialog. */
public final class WorldTransferScreen extends GuiScreen {
    private static final long BRIEF = 300_000_000L;
    private static boolean transfer;
    private static long briefUntil;
    private static boolean pending;
    private static boolean configurationLabel;

    public static void beforeLoad(Minecraft client, WorldClient next) {
        transfer = next != null && client.theWorld != null && next != client.theWorld
                && !client.isIntegratedServerRunning();
        if (!transfer) {
            briefUntil = 0;
            pending = false;
            configurationLabel = false;
        } else {
            showBriefly(false);
        }
    }

    // Same-dimension respawns do not call loadWorld or create GuiDownloadTerrain in 1.8.
    public static void beforeRespawn(int dimension) {
        Minecraft client = Minecraft.getMinecraft();
        if (!client.isIntegratedServerRunning() && client.thePlayer != null
                && client.thePlayer.dimension == dimension && client.thePlayer.isEntityAlive()) {
            showBriefly(false);
        }
    }

    public static boolean inTransfer() {
        return transfer;
    }

    private static void showBriefly(boolean configuration) {
        configurationLabel = configuration;
        pending = true;
    }

    public static void tick(Minecraft client) {
        boolean playing = client.theWorld != null && !client.isIntegratedServerRunning()
                && client.getNetHandler() != null && client.getNetHandler().getNetworkManager().isChannelOpen();
        ViaHooks.WorldConfiguration state = playing
                ? ViaHooks.pollWorldConfiguration() : ViaHooks.WorldConfiguration.NONE;
        if (state == ViaHooks.WorldConfiguration.ACTIVE) {
            if (client.currentScreen == null) {
                showBriefly(true);
                client.displayGuiScreen(new WorldTransferScreen());
            }
            return;
        }
        // Never close a server dialog, a disconnect screen or a terrain screen that replaced us.
        if (client.currentScreen instanceof WorldTransferScreen) client.displayGuiScreen(null);
        if (state == ViaHooks.WorldConfiguration.BRIEF) showBriefly(true);
    }

    @Override public boolean doesGuiPauseGame() { return false; }

    @Override public void drawScreen(int x, int y, float partialTicks) {
        drawBackground(0);
        drawCenteredString(fontRendererObj, status(true), width / 2, height / 2 - 50, 0xffffff);
    }

    private static String status(boolean configuring) {
        return configuring ? UiLanguage.text("Reconfiguring...")
                : I18n.format("multiplayer.downloadingTerrain");
    }

    // A respawn and its position update can open and close GuiDownloadTerrain in one tick.
    // Keep only the label visible in that case, without holding input or delaying the world.
    public static void drawBriefStatus() {
        if (pending) {
            // Start at the first rendered frame, even if loading stalled the client thread.
            briefUntil = System.nanoTime() + BRIEF;
            pending = false;
        }
        if (briefUntil == 0 || System.nanoTime() >= briefUntil || WarpTransitionModule.hidesLoadingScreen()) return;
        Minecraft client = Minecraft.getMinecraft();
        if (client.currentScreen == null && client.theWorld != null) drawLabel(configurationLabel);
    }

    public static void drawWarpStatus() {
        drawLabel(Minecraft.getMinecraft().currentScreen instanceof WorldTransferScreen
                || (configurationLabel && System.nanoTime() < briefUntil));
    }

    private static void drawLabel(boolean configuring) {
        Minecraft client = Minecraft.getMinecraft();
        ScaledResolution resolution = new ScaledResolution(client);
        client.entityRenderer.setupOverlayRendering();
        String text = status(configuring);
        int x = resolution.getScaledWidth() / 2, y = resolution.getScaledHeight() / 2 - 50;
        int half = client.fontRendererObj.getStringWidth(text) / 2 + 6;
        drawRect(x - half, y - 4, x + half, y + 13, 0xb0000000);
        client.fontRendererObj.drawStringWithShadow(text, x - half + 6, y, 0xffffff);
    }
}
