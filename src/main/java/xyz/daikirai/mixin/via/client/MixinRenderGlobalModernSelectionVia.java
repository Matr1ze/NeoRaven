package xyz.daikirai.mixin.via.client;

import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderGlobal;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.BlockPos;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.MovingObjectPosition.MovingObjectType;
import org.lwjgl.opengl.GL11;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.daikirai.via.modern.ViaModernBlockSelection;

@Mixin(RenderGlobal.class)
public abstract class MixinRenderGlobalModernSelectionVia {
   @Inject(method = "drawSelectionBox", at = @At("HEAD"), cancellable = true, require = 1, expect = 1, allow = 1)
   private void boop$sourceOutline(EntityPlayer player, MovingObjectPosition hit, int pass, float partial, CallbackInfo callback) {
      if (pass == 0 && hit != null && hit.field_72313_a == MovingObjectType.BLOCK) {
         BlockPos pos = hit.func_178782_a();
         AxisAlignedBB[] boxes = ViaModernBlockSelection.boxes(player.field_70170_p, pos);
         if (boxes != null) {
            callback.cancel();
            if (boxes.length != 0 && player.field_70170_p.func_175723_af().func_177746_a(pos)) {
               double x = player.field_70142_S + (player.field_70165_t - player.field_70142_S) * partial;
               double y = player.field_70137_T + (player.field_70163_u - player.field_70137_T) * partial;
               double z = player.field_70136_U + (player.field_70161_v - player.field_70136_U) * partial;
               GlStateManager.func_179147_l();
               GlStateManager.func_179120_a(770, 771, 1, 0);
               GlStateManager.func_179131_c(0.0F, 0.0F, 0.0F, 0.4F);
               GL11.glLineWidth(2.0F);
               GlStateManager.func_179090_x();
               GlStateManager.func_179132_a(false);

               for (AxisAlignedBB box : boxes) {
                  RenderGlobal.func_181561_a(box.func_72314_b(0.002, 0.002, 0.002).func_72317_d(-x, -y, -z));
               }

               GlStateManager.func_179132_a(true);
               GlStateManager.func_179098_w();
               GlStateManager.func_179084_k();
            }
         }
      }
   }
}
