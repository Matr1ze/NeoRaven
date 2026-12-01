package xyz.daikirai.mixin.via.client;

import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Minecraft.class)
public interface MinecraftRightClickDelayAccessor {
    @Accessor("rightClickDelayTimer")
    int boop$getRightClickDelayTimer();

    @Accessor("rightClickDelayTimer")
    void boop$setRightClickDelayTimer(int value);
}
