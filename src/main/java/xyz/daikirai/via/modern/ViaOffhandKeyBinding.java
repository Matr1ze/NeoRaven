package xyz.daikirai.via.modern;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.KeyBinding;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import org.lwjgl.input.Keyboard;

/** A normal remappable Minecraft key binding, with F as its initial value. */
public final class ViaOffhandKeyBinding {
    private static KeyBinding swap;
    private ViaOffhandKeyBinding() { }
    public static void tick() {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.gameSettings == null) return;
        if (swap == null) {
            swap = new KeyBinding("key.boop.swapOffhand", Keyboard.KEY_F, "key.categories.inventory");
            ClientRegistry.registerKeyBinding(swap);
            // GameSettings may already have loaded before this lazy client bootstrap.
            // Read only our own saved binding, without reloading unrelated game settings.
            File options = new File(mc.mcDataDir,"options.txt");
            if (options.isFile()) {
                try (BufferedReader reader = new BufferedReader(new FileReader(options))) {
                    String line;
                    while ((line=reader.readLine())!=null) {
                        if (line.startsWith("key_key.boop.swapOffhand:")) {
                            swap.setKeyCode(Integer.parseInt(line.substring(line.indexOf(':')+1)));
                            KeyBinding.resetKeyBindingArrayAndHash();
                            break;
                        }
                    }
                } catch (java.io.IOException | NumberFormatException failure) { ViaClient.LOGGER.warn("Could not read offhand key binding",failure); }
            }
        }
        while (swap.isPressed()) {
            if (mc.currentScreen == null && mc.thePlayer != null && mc.theWorld != null) ViaOffhandBridge.swap(mc.thePlayer);
        }
    }
}
