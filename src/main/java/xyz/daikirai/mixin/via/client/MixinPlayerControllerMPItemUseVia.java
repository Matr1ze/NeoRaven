package xyz.daikirai.mixin.via.client;

import net.minecraft.client.multiplayer.PlayerControllerMP;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.ItemBow;
import net.minecraft.item.ItemStack;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import xyz.daikirai.via.modern.ViaHooks;
import xyz.daikirai.via.modern.ViaModernItemUsePhysics;
import xyz.daikirai.via.modern.ViaModernWorldProtocol;
import xyz.daikirai.via.modern.ViaOffhandState;
import xyz.daikirai.via.modern.ViaPearlCooldown;

@Mixin(PlayerControllerMP.class)
public abstract class MixinPlayerControllerMPItemUseVia {
   @Redirect(
      method = "onPlayerRightClick",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/item/ItemStack;onItemUse(Lnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/world/World;Lnet/minecraft/util/BlockPos;Lnet/minecraft/util/EnumFacing;FFF)Z"
      ),
      require = 2,
      expect = 2,
      allow = 2
   )
   private boolean boop$shieldIsNotBannerPlacement(ItemStack stack, EntityPlayer player, World world, BlockPos pos, EnumFacing side, float x, float y, float z) {
      if (ViaHooks.nativeInteractionSessionIdentity(player) != null) {
         if (ViaPearlCooldown.coolingDown(player, stack)) {
            return false;
         }

         if (ViaModernItemUsePhysics.isShield(stack)) {
            return false;
         }

         if (ViaModernWorldProtocol.shouldSuppressGlowstonePlacement(stack, ViaModernWorldProtocol.state(pos))) {
            return false;
         }
      }

      return stack.func_179546_a(player, world, pos, side, x, y, z);
   }

   @Redirect(
      method = "sendUseItem",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/item/ItemStack;useItemRightClick(Lnet/minecraft/world/World;Lnet/minecraft/entity/player/EntityPlayer;)Lnet/minecraft/item/ItemStack;"
      ),
      require = 1,
      expect = 1,
      allow = 1
   )
   private ItemStack boop$modernUseState(ItemStack stack, World world, EntityPlayer player) {
      if (ViaPearlCooldown.coolingDown(player, stack)) {
         return stack;
      }

      if (player.func_70694_bm() == stack && ViaHooks.nativeInteractionSessionIdentity(player) != null) {
         if (ViaModernItemUsePhysics.isSpyglass(stack)) {
            player.func_71008_a(stack, ViaModernItemUsePhysics.continuousUseDuration(stack));
            return stack;
         }

         if (ViaModernItemUsePhysics.isShield(stack) || ViaModernItemUsePhysics.isSpear(stack)) {
            player.func_71008_a(stack, 72000);
            return stack;
         }

         if (ViaModernItemUsePhysics.isCrossbow(stack)) {
            if (!ViaModernItemUsePhysics.isChargedCrossbow(stack)
               && (
                  player.field_71075_bZ.field_75098_d
                     || player.field_71071_by.func_146028_b(Items.field_151032_g)
                     || ViaModernItemUsePhysics.isHeldProjectile(ViaOffhandState.get(player), true)
               )) {
               player.func_71008_a(stack, 72000);
            }

            return stack;
         }

         if (stack.func_77973_b() instanceof ItemBow && ViaModernItemUsePhysics.isHeldProjectile(ViaOffhandState.get(player), false)) {
            player.func_71008_a(stack, stack.func_77988_m());
            return stack;
         }
      }

      ViaPearlCooldown.predict(player, stack);
      return stack.func_77957_a(world, player);
   }
}
