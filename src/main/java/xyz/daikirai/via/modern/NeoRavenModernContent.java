package xyz.daikirai.via.modern;

/** Registers local rendering objects before Forge freezes its registries. */
public final class NeoRavenModernContent {
    private static boolean registered;

    private NeoRavenModernContent() { }

    public static synchronized void register() {
        if (registered) return;
        ViaModernBlocks.register();
        ViaTotemContent.register();
        ViaModernItemModels.registerModelVariants();
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(new ViaModernParticleTextures());
        registered = true;
    }
}
