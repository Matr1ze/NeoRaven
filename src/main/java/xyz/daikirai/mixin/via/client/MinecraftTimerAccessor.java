package xyz.daikirai.mixin.via.client;

import net.minecraft.client.Minecraft;
import net.minecraft.util.Timer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Minecraft.class)
public interface MinecraftTimerAccessor {
    @Accessor("timer")
    Timer boop$getTimer();
}
