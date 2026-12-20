package xyz.daikirai.mixin.via.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiIngame;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.entity.RenderItem;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.daikirai.gui.onyx.hud.Hotbar;

@Mixin(GuiIngame.class)
public abstract class MixinGuiIngameOffhandVia {
   private static final ResourceLocation boop$offhandBackground = new ResourceLocation("minecraft:textures/gui/widgets.png");

   @Inject(method = "renderTooltip", at = @At("TAIL"), require = 1, expect = 1, allow = 1)
   private void boop$offhandSlot(ScaledResolution resolution, float partialTicks, CallbackInfo callback) {
      Minecraft minecraft = Minecraft.func_71410_x();
      ItemStack stack = Hotbar.offhandStack(false);
      if (stack != null) {
         int x = resolution.func_78326_a() / 2 - 120;
         int y = resolution.func_78328_b() - 22;
         RenderItem renderer = minecraft.func_175599_af();
         float savedZ = renderer.field_77023_b;

         try {
            GlStateManager.func_179131_c(1.0F, 1.0F, 1.0F, 1.0F);
            GlStateManager.func_179147_l();
            GlStateManager.func_179120_a(770, 771, 1, 0);
            minecraft.func_110434_K().func_110577_a(boop$offhandBackground);
            Gui.func_146110_a(x, y, 0.0F, 0.0F, 11, 22, 256.0F, 256.0F);
            Gui.func_146110_a(x + 11, y, 171.0F, 0.0F, 11, 22, 256.0F, 256.0F);
            GlStateManager.func_179091_B();
            RenderHelper.func_74520_c();
            renderer.field_77023_b = 200.0F;
            renderer.func_180450_b(stack, x + 3, y + 3);
            renderer.func_175030_a(minecraft.field_71466_p, stack, x + 3, y + 3);
         } finally {
            renderer.field_77023_b = savedZ;
            RenderHelper.func_74518_a();
            GlStateManager.func_179101_C();
            GlStateManager.func_179084_k();
         }
      }
   }
}
