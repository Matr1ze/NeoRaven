package xyz.daikirai.via;

import java.util.List;
import java.util.Set;
import org.spongepowered.asm.lib.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/**
 * Mixin fails a whole target class when an injector names a method that does not exist, and require=0
 * does not change that. Injectors aimed at OptiFine-only methods therefore live in mixins whose names
 * end in "OptifineVia", and those are applied only when OptiFine is on the class path.
 */
public final class OptifineMixinPlugin implements IMixinConfigPlugin {
    private static final String SUFFIX = "OptifineVia";
    private static final String[] MARKERS = {
            "optifine/OptiFineClassTransformer.class",
            "optifine/OptiFineTweaker.class",
            "net/optifine/reflect/Reflector.class",
            "net/optifine/Config.class"
    };

    private boolean optifine;

    @Override
    public void onLoad(String mixinPackage) {
        optifine = detect();
        System.out.println("[NeoRaven] OptiFine " + (optifine
                ? "found: OptiFine-specific Via mixins enabled"
                : "not found: OptiFine-specific Via mixins skipped"));
    }

    private static boolean detect() {
        ClassLoader[] loaders = {
                OptifineMixinPlugin.class.getClassLoader(),
                Thread.currentThread().getContextClassLoader(),
                ClassLoader.getSystemClassLoader()
        };
        for (ClassLoader loader : loaders) {
            if (loader == null) continue;
            for (String marker : MARKERS) {
                if (loader.getResource(marker) != null) return true;
            }
        }
        return false;
    }

    @Override
    public String getRefMapperConfig() { return null; }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        return optifine || !mixinClassName.endsWith(SUFFIX);
    }

    @Override
    public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) { }

    @Override
    public List<String> getMixins() { return null; }

    @Override
    public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) { }

    @Override
    public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) { }
}
