package xyz.daikirai.mixin.via.client;

import net.minecraft.client.multiplayer.GuiConnecting;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@SideOnly(Side.CLIENT)
@Mixin(GuiConnecting.class)
public interface IAccessorGuiConnecting {
   @Accessor("cancel")
   boolean isConnectCancelled();
}
