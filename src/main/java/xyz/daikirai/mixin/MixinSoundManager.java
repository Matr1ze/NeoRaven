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
   @Shadow
   @Final
   private Map<String, ISound> field_148629_h;
   @Shadow
   private Map<ISound, SoundPoolEntry> field_148627_j;
   @Shadow
   @Final
   private Multimap<SoundCategory, String> field_148628_k;
   @Shadow
   @Final
   private List<ITickableSound> field_148625_l;
   @Shadow
   private Map<ISound, Integer> field_148626_m;
   @Shadow
   private Map<String, Integer> field_148624_n;

   @Shadow
   public abstract void func_148602_b(ISound var1);

   @Inject(method = "stopAllSounds", at = @At("HEAD"), cancellable = true)
   private void onyx$keepVictoryTrack(CallbackInfo ci) {
      ISound music = VictoryPlayback.protectedTrack();
      if (music != null && this.field_148629_h.containsValue(music)) {
         Iterator<ISound> sounds = this.field_148629_h.values().iterator();

         while (sounds.hasNext()) {
            ISound sound = sounds.next();
            if (sound != music) {
               this.func_148602_b(sound);
               sounds.remove();
            }
         }

         this.field_148626_m.clear();
         this.field_148625_l.retainAll(this.field_148629_h.values());
         this.field_148627_j.keySet().retainAll(this.field_148629_h.values());
         this.field_148624_n.keySet().retainAll(this.field_148629_h.keySet());
         this.field_148628_k.values().retainAll(this.field_148629_h.keySet());
         ci.cancel();
      }
   }
}
