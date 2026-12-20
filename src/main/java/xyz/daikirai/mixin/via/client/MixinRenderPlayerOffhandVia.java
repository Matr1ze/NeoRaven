package xyz.daikirai.mixin.via.client;

import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.model.ModelPlayer;
import net.minecraft.client.renderer.entity.RenderPlayer;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.daikirai.via.modern.ViaModernItemUsePhysics;
import xyz.daikirai.via.modern.ViaModernWeaponRenderer;
import xyz.daikirai.via.modern.ViaOffhandBridge;
import xyz.daikirai.via.modern.ViaOffhandState;

@Mixin(RenderPlayer.class)
public abstract class MixinRenderPlayerOffhandVia {
   @Inject(method = "setModelVisibilities", at = @At("RETURN"), require = 1, expect = 1, allow = 1)
   private void boop$leftHeldPose(AbstractClientPlayer player, CallbackInfo callback) {
      if (ViaOffhandBridge.active()) {
         ModelPlayer model = ((RenderPlayer)(Object)this).func_177087_b();
         ItemStack stack = ViaOffhandState.get(player);
         if (ViaOffhandState.using(player) || ViaModernWeaponRenderer.handles(player.func_70694_bm()) || ViaModernWeaponRenderer.handles(stack)) {
            model.field_78120_m = player.func_70694_bm() == null ? 0 : 1;
            model.field_78118_o = false;
         }

         model.field_78119_l = stack == null ? 0 : (ViaOffhandState.using(player) && ViaModernItemUsePhysics.isShield(stack) ? 3 : 1);
      }
   }
}
