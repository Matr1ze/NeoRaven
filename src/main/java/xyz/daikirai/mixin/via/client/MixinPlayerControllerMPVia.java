package xyz.daikirai.mixin.via.client;

import xyz.daikirai.via.modern.ViaHooks;
import xyz.daikirai.via.modern.ViaModernWorldProtocol;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.multiplayer.PlayerControllerMP;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.Vec3;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Captures the view at interaction time, which the old C08 format cannot carry. */
@Mixin(PlayerControllerMP.class)
public abstract class MixinPlayerControllerMPVia {
    @Unique private ViaModernWorldProtocol.Prediction boop$blockPrediction;

    @Inject(method = "sendUseItem", at = @At("HEAD"))
    private void boop$captureUseItemRotation(EntityPlayer player, World world, ItemStack item,
                                             CallbackInfoReturnable<Boolean> callback) {
        ViaHooks.onNativeUseItem(player);
    }

    @Inject(method = "onPlayerRightClick", at = @At("HEAD"))
    private void boop$captureBlockUseRotation(EntityPlayerSP player, WorldClient world, ItemStack item,
                                              BlockPos pos, EnumFacing face, Vec3 hit,
                                              CallbackInfoReturnable<Boolean> callback) {
        ViaHooks.onNativeUseItem(player);
        boop$blockPrediction=ViaModernWorldProtocol.beginPrediction(world,pos,item);
    }

    @Inject(method="onPlayerRightClick",at=@At("RETURN"),require=1)
    private void boop$finishBlockPrediction(EntityPlayerSP player,WorldClient world,ItemStack item,
                                            BlockPos pos,EnumFacing face,Vec3 hit,CallbackInfoReturnable<Boolean> callback){
        ViaModernWorldProtocol.endPrediction(boop$blockPrediction);boop$blockPrediction=null;
    }

    @Inject(method="onPlayerDestroyBlock",at=@At("HEAD"),require=1)
    private void boop$beginDestroyPrediction(BlockPos pos,EnumFacing face,CallbackInfoReturnable<Boolean> callback){
        boop$blockPrediction=ViaModernWorldProtocol.beginPrediction(Minecraft.getMinecraft().theWorld,pos);
    }

    @Inject(method="onPlayerDestroyBlock",at=@At("RETURN"),require=1)
    private void boop$finishDestroyPrediction(BlockPos pos,EnumFacing face,CallbackInfoReturnable<Boolean> callback){
        ViaModernWorldProtocol.endPrediction(boop$blockPrediction);boop$blockPrediction=null;
    }
}
