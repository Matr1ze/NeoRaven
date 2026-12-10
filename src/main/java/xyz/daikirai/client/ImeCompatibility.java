package xyz.daikirai.client;

import com.github.skystardust.InputMethodBlocker.NativeUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.gui.GuiCommandBlock;
import net.minecraft.client.gui.GuiCreateWorld;
import net.minecraft.client.gui.GuiScreenBook;
import net.minecraft.client.gui.inventory.GuiEditSign;
import net.minecraft.client.gui.GuiRenameWorld;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiScreenAddServer;
import net.minecraft.client.gui.GuiScreenServerList;
import net.minecraft.client.gui.inventory.GuiContainerCreative;
import net.minecraftforge.client.event.GuiOpenEvent;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.fml.common.ObfuscationReflectionHelper;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraft.client.gui.GuiTextField;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;

/** Windows IME focus switching, adapted from InputMethodBlocker 1.8.x (MIT). */
public final class ImeCompatibility {
    private static boolean loaded;
    private static boolean unavailable;
    private static Boolean textMode;
    private ImeCompatibility() { }

    public static void refresh() {
        if (!load()) return;
        setTextMode(isTextScreen(Minecraft.getMinecraft().currentScreen));
    }

    /** When disabled, return IME control to the player instead of forcing gameplay mode. */
    public static void disable() { setTextMode(true); }

    private static boolean isTextScreen(GuiScreen screen) {
        return screen instanceof GuiChat || screen instanceof GuiContainerCreative
                || screen instanceof GuiEditSign || screen instanceof GuiCommandBlock
                || screen instanceof GuiCreateWorld || screen instanceof GuiRenameWorld
                || screen instanceof GuiScreenBook || screen instanceof GuiScreenAddServer
                || screen instanceof GuiScreenServerList;
    }

    private static void setTextMode(boolean active) {
        if (unavailable || !load() || Boolean.valueOf(active).equals(textMode)) return;
        try {
            if (active) NativeUtils.activeInputMethod("");
            else NativeUtils.inactiveInputMethod("");
            textMode = active;
        } catch (Throwable failure) {
            unavailable = true;
            System.err.println("[NeoRaven] IME compatibility native call failed: " + failure);
        }
    }

    private static boolean load() {
        if (loaded) return true;
        if (unavailable) return false;
        String os = System.getProperty("os.name", "").toLowerCase(java.util.Locale.ROOT);
        if (!os.startsWith("windows")) { unavailable = true; return false; }
        String arch = System.getProperty("os.arch", "");
        String resource = arch.contains("64") ? "InputMethodBlocker-Natives-x64.dll"
                : "InputMethodBlocker-Natives-x86.dll";
        File nativeFile = null;
        try (InputStream in = ImeCompatibility.class.getResourceAsStream("/inputmethodblocker/" + resource)) {
            if (in == null) throw new IllegalStateException("Missing native resource " + resource);
            nativeFile = File.createTempFile("NeoRavenIme", ".dll");
            nativeFile.deleteOnExit();
            try (FileOutputStream out = new FileOutputStream(nativeFile)) {
                byte[] buffer = new byte[8192];
                int count;
                while ((count = in.read(buffer)) >= 0) out.write(buffer, 0, count);
            }
            System.load(nativeFile.getAbsolutePath());
            loaded = true;
            return true;
        } catch (Throwable failure) {
            unavailable = true;
            System.err.println("[NeoRaven] IME compatibility unavailable: " + failure);
            if (nativeFile != null) nativeFile.deleteOnExit();
            return false;
        }
    }

    public static final class Events {
        @SubscribeEvent
        public void onGuiOpen(GuiOpenEvent event) { /* Reconcile after the screen is actually installed. */ }

        @SubscribeEvent
        public void onClientTick(net.minecraftforge.fml.common.gameevent.TickEvent.ClientTickEvent event) {
            if (event.phase == net.minecraftforge.fml.common.gameevent.TickEvent.Phase.END) refresh();
        }

        @SubscribeEvent
        public void onCreativeMouse(GuiScreenEvent.MouseInputEvent.Post event) {
            if (event.gui instanceof GuiContainerCreative) {
                try {
                    GuiTextField field = ObfuscationReflectionHelper.getPrivateValue(
                            GuiContainerCreative.class, (GuiContainerCreative) event.gui,
                            "field_147062_A");
                    setTextMode(field.isFocused());
                } catch (Throwable failure) {
                    // Keep IME available in the creative screen rather than breaking GUI input.
                    setTextMode(true);
                }
            }
        }
    }
}
