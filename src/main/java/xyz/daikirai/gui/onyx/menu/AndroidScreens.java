package xyz.daikirai.gui.onyx.menu;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiDisconnected;
import net.minecraft.client.gui.GuiIngameMenu;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.gui.GuiMultiplayer;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiSelectWorld;
import net.minecraft.client.multiplayer.GuiConnecting;
import xyz.daikirai.gui.onyx.render.UI;

/**
 * Routes the vanilla world / server selection screens to the Android rewrites.
 *
 * <p>For Android and Tablet title screens: picking "Minecraft" for the menu should
 * still give the untouched game screens. Only the exact vanilla classes are replaced - the
 * create-world and add-server flows are separate screens and stay vanilla.</p>
 *
 * <p>It also owns the "no world, no pause menu" rule: a pause menu requested while no world is
 * loaded cannot work (its quit button dereferences {@code theWorld}), so it is replaced by the
 * title screen instead of being shown and crashing on the first click.</p>
 */
public final class AndroidScreens {

    private static AndroidMultiplayerScreen serverList;

    private AndroidScreens() {
    }

    static void rememberServerList(AndroidMultiplayerScreen list) {
        serverList = list;
    }

    /** Repaint the list without reinitializing it or starting new pings. */
    static void connectionBackground(UI ui, int w, int h, int x, int y) {
        Minecraft mc = Minecraft.getMinecraft();
        if (serverList != null && (mc.currentScreen instanceof GuiDisconnected
                || serverList.ownsConnection(mc.getCurrentServerData()))) {
            serverList.drawBehind(w, h, x, y, 0);
        } else {
            ui.begin();
            M3Page.wallpaper(ui, x, y, w, h);
            ui.end();
        }
    }

    /** The connection overlay already covers these synchronous world changes. */
    public static boolean coversWorldLoading(Minecraft mc, boolean unloading) {
        if (unloading && mc.currentScreen instanceof AndroidMultiplayerScreen
                && ((AndroidMultiplayerScreen) mc.currentScreen).handingOffToConnection()) {
            return true;
        }
        return serverList != null && serverList.ownsConnection(mc.getCurrentServerData())
                && (unloading || mc.currentScreen instanceof GuiConnecting);
    }

    public static GuiScreen wrap(GuiScreen requested) {
        if (requested == null) {
            return null;
        }
        Minecraft mc = Minecraft.getMinecraft();
        if (requested.getClass() == GuiIngameMenu.class && mc.theWorld == null) {
            return MenuStyle.current().screen();
        }
        // The mirror case: a title screen while a world is still loaded is a dead end. Nothing can
        // be joined from there and the pause menu is gone, so the only way out is restarting the
        // client. Send such a request to the pause menu instead.
        if (mc.theWorld != null && requested instanceof GuiMainMenu) {
            return new GuiIngameMenu();
        }
        if (MenuStyle.current() != MenuStyle.ANDROID && MenuStyle.current() != MenuStyle.TABLET) {
            serverList = null;
            return requested;
        }
        // A failure may be reported directly from the list, before GuiConnecting is shown.
        if (requested instanceof GuiDisconnected && mc.currentScreen instanceof AndroidMultiplayerScreen) {
            serverList = (AndroidMultiplayerScreen) mc.currentScreen;
            serverList.rememberSelection();
        }
        if (serverList != null && mc.theWorld == null) {
            // The disconnect notice and Connecting's Cancel point to the original list. The pause
            // menu's Disconnect button instead creates a new vanilla list after unloading the world.
            boolean returningToList = requested.getClass() == GuiMultiplayer.class
                    && (mc.currentScreen instanceof GuiIngameMenu || mc.currentScreen instanceof GuiDisconnected);
            if (requested == serverList || returningToList) {
                AndroidMultiplayerScreen returning = serverList;
                serverList = null;
                return returning;
            }
            if (requested instanceof GuiMainMenu || requested instanceof GuiConnecting) {
                serverList = null;
            }
        }
        GuiScreen parent = parentFor(mc);
        if (requested.getClass() == GuiSelectWorld.class) {
            return new AndroidSelectWorldScreen(parent);
        }
        if (requested.getClass() == GuiMultiplayer.class) {
            return new AndroidMultiplayerScreen(parent);
        }
        return requested;
    }

    /**
     * Whether {@code screen} only works while a world is loaded. The pause menu is the dangerous
     * one: shown without a world, its "Save and Quit" dereferences {@code mc.theWorld} and crashes.
     */
    /** The "Menu background" picker, shared by both title screens. */
    public static GuiScreen backgroundPicker(GuiScreen parent) {
        return new BackgroundScreen(parent);
    }

    public static boolean needsWorld(GuiScreen screen) {
        return screen instanceof GuiIngameMenu || screen instanceof GuiDisconnected
                || screen.getClass() == GuiMultiplayer.class || screen.getClass() == GuiSelectWorld.class;
    }

    /**
     * The screen a list should return to. Transient screens (the disconnect notice, the pause menu,
     * another list) are dropped: returning to them once the world is gone is what left the client
     * on a pause menu whose quit button then crashed.
     */
    private static GuiScreen parentFor(Minecraft mc) {
        GuiScreen current = mc.currentScreen;
        if (current == null) {
            return null;
        }
        if (needsWorld(current) || current instanceof AndroidListScreen) {
            return null;
        }
        if (mc.theWorld == null && !(current instanceof GuiMainMenu)) {
            return null;
        }
        return current;
    }
}
