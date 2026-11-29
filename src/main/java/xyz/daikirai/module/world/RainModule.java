package xyz.daikirai.module.world;

import net.minecraft.client.Minecraft;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;

/**
 * Forces rain in the client world only.
 *
 * <p>No packet is sent: the module switches the local {@code WorldClient}'s own {@code WorldInfo}
 * copy to raining and pins the rain strength to 1 — exactly the state the client builds when the
 * server announces rain through {@code S2BPacketChangeGameState}. The server, other players and the
 * saved world keep the real weather. Disabling restores the values captured when the module started
 * (or when the world changed under it), so a clear server does not stay rainy on screen.</p>
 */
public class RainModule extends Module {
    public static RainModule instance;

    private World trackedWorld;
    private float savedStrength;
    private boolean savedRaining;
    private boolean captured;

    public RainModule(int key) {
        super("Rain", Category.world, key);
        instance = this;
    }

    /** True while the module forces rain; the weather renderer reads it to keep the rain texture. */
    public static boolean isForcingRain() {
        return instance != null && instance.isEnabled();
    }

    @Override
    public void onEnable() {
        trackedWorld = null;
        captured = false;
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.theWorld == null) {
            trackedWorld = null;
            captured = false;
            return;
        }
        if (mc.theWorld != trackedWorld) {
            // Capture whatever the server's real weather is in this world before forcing it.
            trackedWorld = mc.theWorld;
            savedStrength = mc.theWorld.rainingStrength;
            savedRaining = mc.theWorld.getWorldInfo().isRaining();
            captured = true;
        }
        mc.theWorld.getWorldInfo().setRaining(true);
        mc.theWorld.setRainStrength(1.0F);
    }

    @Override
    public void onDisable() {
        Minecraft mc = Minecraft.getMinecraft();
        if (captured && mc.theWorld != null && mc.theWorld == trackedWorld) {
            mc.theWorld.setRainStrength(savedStrength);
            mc.theWorld.getWorldInfo().setRaining(savedRaining);
        }
        trackedWorld = null;
        captured = false;
    }
}
