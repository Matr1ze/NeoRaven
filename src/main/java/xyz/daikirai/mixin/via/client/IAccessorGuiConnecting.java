package xyz.daikirai.mixin.via.client;

import net.minecraft.client.multiplayer.GuiConnecting;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * Reads {@code GuiConnecting.cancel}, so a version check that took a while does not connect anyway.
 *
 * <p>Cross-version decides which version to join with on the connecting screen's own thread, and that
 * decision can take a moment - Via has to be loaded, and a server may need a status ping first. During
 * that window the player can press Escape. Without this accessor the check would finish and open a
 * connection the player had already abandoned, which at best wastes a socket and at worst drops them
 * into a world they cancelled out of.</p>
 */
@SideOnly(Side.CLIENT)
@Mixin(GuiConnecting.class)
public interface IAccessorGuiConnecting {
    @Accessor("cancel")
    boolean isConnectCancelled();
}
