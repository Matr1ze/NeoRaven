package xyz.daikirai.mixin.via.client;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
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
import xyz.daikirai.via.modern.ViaOffhandBridge;

@Mixin(PlayerControllerMP.class)
public abstract class MixinPlayerControllerMPBreakSoundVia {
   @Redirect(
      method = "onPlayerDestroyBlock",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;playAuxSFX(ILnet/minecraft/util/BlockPos;I)V"),
      require = 1,
      expect = 1,
      allow = 1
   )
   private void boop$localBreakFeedback(World world, int effect, BlockPos pos, int data) {
      if (effect == 2001 && ViaOffhandBridge.active()) {
         Minecraft mc = Minecraft.func_71410_x();
         IBlockState state = Block.func_176220_d(data);
         Block block = state.func_177230_c();
         if (block.func_149688_o() != Material.field_151579_a) {
            mc.func_147118_V()
               .func_147682_a(
                  new PositionedSoundRecord(
                     new ResourceLocation(block.field_149762_H.func_150495_a()),
                     (block.field_149762_H.func_150497_c() + 1.0F) / 2.0F,
                     block.field_149762_H.func_150494_d() * 0.8F,
                     pos.func_177958_n() + 0.5F,
                     pos.func_177956_o() + 0.5F,
                     pos.func_177952_p() + 0.5F
                  )
               );
            mc.field_71452_i.func_180533_a(pos, state);
         }
      } else {
         world.func_175718_b(effect, pos, data);
      }
   }
}
