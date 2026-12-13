package xyz.daikirai.mixin;

import com.google.common.collect.Multimap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import net.minecraft.client.audio.ISound;
import net.minecraft.client.audio.ITickableSound;
import net.minecraft.client.audio.SoundCategory;
import net.minecraft.client.audio.SoundManager;
import net.minecraft.client.audio.SoundPoolEntry;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.daikirai.render.victory.VictoryPlayback;

@Mixin(SoundManager.class)
public abstract class MixinSoundManager {
    @Shadow @Final private Map<String, ISound> playingSounds;
    @Shadow private Map<ISound, SoundPoolEntry> playingSoundPoolEntries;
    @Shadow @Final private Multimap<SoundCategory, String> categorySounds;
    @Shadow @Final private List<ITickableSound> tickableSounds;
    @Shadow private Map<ISound, Integer> delayedSounds;
    @Shadow private Map<String, Integer> playingSoundsStopTime;
    @Shadow public abstract void stopSound(ISound sound);

    /** Keep the live audio source and playback position only across a victory world change. */
    @Inject(method = "stopAllSounds", at = @At("HEAD"), cancellable = true)
    private void onyx$keepVictoryTrack(CallbackInfo ci) {
        ISound music = VictoryPlayback.protectedTrack();
        if (music == null || !playingSounds.containsValue(music)) return;
        Iterator<ISound> sounds = playingSounds.values().iterator();
        while (sounds.hasNext()) {
            ISound sound = sounds.next();
            if (sound == music) continue;
            stopSound(sound);
            // Vanilla's inverse sound lookup shares this BiMap.
            sounds.remove();
        }
        delayedSounds.clear();
        tickableSounds.retainAll(playingSounds.values());
        playingSoundPoolEntries.keySet().retainAll(playingSounds.values());
        playingSoundsStopTime.keySet().retainAll(playingSounds.keySet());
        categorySounds.values().retainAll(playingSounds.keySet());
        ci.cancel();
    }
}
