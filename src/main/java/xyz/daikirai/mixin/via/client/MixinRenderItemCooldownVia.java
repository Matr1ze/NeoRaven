package xyz.daikirai.mixin.via.client;

import java.nio.FloatBuffer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.RenderItem;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Timer;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.daikirai.via.modern.ViaPearlCooldown;

@Mixin(RenderItem.class)
public abstract class MixinRenderItemCooldownVia {
   @Inject(method = "renderItemOverlayIntoGUI", at = @At("HEAD"), require = 1, expect = 1, allow = 1)
   private void boop$pearlCooldownOverlay(FontRenderer font, ItemStack stack, int x, int y, String count, CallbackInfo callback) {
      Minecraft minecraft = Minecraft.func_71410_x();
      if (minecraft != null && minecraft.field_71439_g != null && stack != null) {
         Timer timer = ((MinecraftTimerAccessor)minecraft).boop$getTimer();
         float fraction = ViaPearlCooldown.fraction(stack, timer == null ? 0.0F : timer.field_74281_c);
         if (fraction > 0.0F) {
            int top = y + (int)Math.floor(16.0F * (1.0F - fraction));
            int bottom = top + (int)Math.ceil(16.0F * fraction);
            boolean lighting = GL11.glIsEnabled(2896);
            boolean depth = GL11.glIsEnabled(2929);
            boolean alpha = GL11.glIsEnabled(3008);
            boolean texture = GL11.glIsEnabled(3553);
            boolean blend = GL11.glIsEnabled(3042);
            int sourceRgb = GL11.glGetInteger(32969);
            int destinationRgb = GL11.glGetInteger(32968);
            int sourceAlpha = GL11.glGetInteger(32971);
            int destinationAlpha = GL11.glGetInteger(32970);
            FloatBuffer color = BufferUtils.createFloatBuffer(16);
            GL11.glGetFloat(2816, color);

            try {
               GlStateManager.func_179140_f();
               GlStateManager.func_179097_i();
               GlStateManager.func_179118_c();
               Gui.func_73734_a(x, top, x + 16, bottom, Integer.MAX_VALUE);
            } finally {
               if (lighting) {
                  GlStateManager.func_179145_e();
               } else {
                  GlStateManager.func_179140_f();
               }

               if (depth) {
                  GlStateManager.func_179126_j();
               } else {
                  GlStateManager.func_179097_i();
               }

               if (alpha) {
                  GlStateManager.func_179141_d();
               } else {
                  GlStateManager.func_179118_c();
               }

               if (texture) {
                  GlStateManager.func_179098_w();
               } else {
                  GlStateManager.func_179090_x();
               }

               GlStateManager.func_179120_a(sourceRgb, destinationRgb, sourceAlpha, destinationAlpha);
               if (blend) {
                  GlStateManager.func_179147_l();
               } else {
                  GlStateManager.func_179084_k();
               }

               GlStateManager.func_179131_c(color.get(0), color.get(1), color.get(2), color.get(3));
            }
         }
      }
   }
}
