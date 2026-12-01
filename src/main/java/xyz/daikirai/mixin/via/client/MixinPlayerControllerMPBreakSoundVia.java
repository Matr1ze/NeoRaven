package xyz.daikirai.mixin.via.client;
import xyz.daikirai.via.modern.ViaOffhandBridge;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.client.multiplayer.PlayerControllerMP;
import net.minecraft.util.BlockPos;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
@Mixin(PlayerControllerMP.class)
public abstract class MixinPlayerControllerMPBreakSoundVia {
    @Redirect(method="onPlayerDestroyBlock",at=@At(value="INVOKE",target="Lnet/minecraft/world/World;playAuxSFX(ILnet/minecraft/util/BlockPos;I)V"),require=1,expect=1,allow=1)
    private void boop$localBreakFeedback(World world,int effect,BlockPos pos,int data){
        if(effect!=2001||!ViaOffhandBridge.active()){world.playAuxSFX(effect,pos,data);return;}
        Minecraft mc=Minecraft.getMinecraft();IBlockState state=Block.getStateById(data);Block block=state.getBlock();
        if(block.getMaterial()==net.minecraft.block.material.Material.air)return;
        // Own the local feedback once. Modern servers can suppress their source-player event.
        mc.getSoundHandler().playSound(new PositionedSoundRecord(new ResourceLocation(block.stepSound.getBreakSound()),
                (block.stepSound.getVolume()+1F)/2F,block.stepSound.getFrequency()*.8F,pos.getX()+.5F,pos.getY()+.5F,pos.getZ()+.5F));
        mc.effectRenderer.addBlockDestroyEffects(pos,state);
    }
}
