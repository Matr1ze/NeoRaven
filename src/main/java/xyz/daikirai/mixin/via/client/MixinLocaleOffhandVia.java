package xyz.daikirai.mixin.via.client;

import xyz.daikirai.via.modern.ViaOffhandTranslations;
import java.util.List;
import java.util.Map;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.client.resources.Locale;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Make the offhand control label available on every native language/resource reload. */
@Mixin(Locale.class)
public abstract class MixinLocaleOffhandVia {
    @Shadow Map<String, String> properties;

    @Inject(method = "loadLocaleDataFiles", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/resources/Locale;checkUnicode()V"), require = 1, allow = 1)
    private void boop$loadOffhandKeyName(IResourceManager resources, List<String> languageCodes, CallbackInfo callback) {
        ViaOffhandTranslations.loadFallback(properties, languageCodes);
    }
}
