package xyz.daikirai.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.KeyBinding;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import xyz.daikirai.module.render.BlockAnimationModule;

/**
 * Block Animation: the left click that is supposed to start the swing while a sword is blocked.
 *
 * <p>{@code Minecraft.runTick} reads the attack key twice. The first read sits inside the
 * {@code thePlayer.isUsingItem()} branch, where every attack click is drained and thrown away; the
 * second one sits after it and is the read that reaches {@code clickMouse()}. While a sword is held
 * out only the first branch runs, so vanilla never swings, {@code getSwingProgress} stays at 0 and
 * every block pose renders as a frozen rest pose.</p>
 *
 * <p>This redirect is that first read - the eighth {@code KeyBinding.isPressed()} in the method,
 * after drop, chat, command, three hotbar/shift reads, the pause screen and sneak. When it reports
 * a click the swing is started by hand. Nothing is cancelled and the value is passed through, so
 * key state, drop, pick block and the use key behave exactly as before.</p>
 */
@Mixin(Minecraft.class)
public class MixinMinecraftBlockAnimation {

    @Redirect(method = "runTick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/settings/KeyBinding;isPressed()Z", ordinal = 7),
            require = 1)
    private boolean neoraven$swingWhileBlocking(KeyBinding key) {
        boolean pressed = key.isPressed();
        if (pressed) BlockAnimationModule.swingWhileBlocking((Minecraft) (Object) this);
        return pressed;
    }
}
