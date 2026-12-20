package xyz.daikirai.mixin.via.gui;

import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.gui.inventory.GuiInventory;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.inventory.Container;
import net.minecraft.util.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.daikirai.via.modern.ViaOffhandBridge;
import xyz.daikirai.via.modern.ViaOffhandInventory;
import xyz.daikirai.via.modern.ViaOffhandState;

@Mixin(GuiInventory.class)
public abstract class MixinGuiInventoryOffhandVia extends GuiContainer {
   private static final ResourceLocation boop$emptyOffhand = new ResourceLocation("minecraft:textures/gui/sprites/container/slot/shield.png");

   protected MixinGuiInventoryOffhandVia(Container container) {
      super(container);
   }

   @Inject(method = "initGui", at = @At("TAIL"), require = 1, expect = 1, allow = 1)
   private void boop$attachOffhand(CallbackInfo callback) {
      if (ViaOffhandBridge.active()) {
         ViaOffhandInventory.attach(this.field_146297_k.field_71439_g);
      }
   }

   @Inject(method = "drawGuiContainerBackgroundLayer", at = @At("TAIL"), require = 1, expect = 1, allow = 1)
   private void boop$offhandBackground(float partialTicks, int mouseX, int mouseY, CallbackInfo callback) {
      if (ViaOffhandBridge.active() && ViaOffhandInventory.attached(this.field_146297_k.field_71439_g)) {
         GlStateManager.func_179131_c(1.0F, 1.0F, 1.0F, 1.0F);
         this.field_146297_k.func_110434_K().func_110577_a(field_147001_a);
         this.func_73729_b(this.field_147003_i + 80 - 1, this.field_147009_r + 62 - 1, 143, 35, 18, 18);
         if (ViaOffhandState.get(this.field_146297_k.field_71439_g) == null) {
            this.field_146297_k.func_110434_K().func_110577_a(boop$emptyOffhand);
            GlStateManager.func_179147_l();
            GlStateManager.func_179120_a(770, 771, 1, 0);
            Gui.func_146110_a(this.field_147003_i + 80, this.field_147009_r + 62, 0.0F, 0.0F, 16, 16, 16.0F, 16.0F);
            GlStateManager.func_179084_k();
         }
      }
   }
}
