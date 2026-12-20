package xyz.daikirai.via.modern;

import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.Entity;
import net.minecraft.util.MathHelper;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;

public final class ViaWindChargeRenderer extends Render<Entity> {
   private static final ResourceLocation TEXTURE = ViaModernEntityCatalog.texture("boop:modern/entity/projectiles/wind_charge.png");
   private final ModelRenderer wind;
   private final ModelRenderer charge;

   public ViaWindChargeRenderer(RenderManager manager) {
      super(manager);
      this.field_76989_e = 0.0F;
      ModelBase model = new ModelBase() {};
      model.field_78090_t = 64;
      model.field_78089_u = 32;
      this.wind = new ModelRenderer(model, 15, 20);
      this.wind.func_78789_a(-4.0F, -1.0F, -4.0F, 8, 2, 8);
      this.wind.func_78784_a(0, 9).func_78789_a(-3.0F, -2.0F, -3.0F, 6, 4, 6);
      this.charge = new ModelRenderer(model, 0, 0);
      this.charge.func_78789_a(-2.0F, -2.0F, -2.0F, 4, 4, 4);
   }

   protected ResourceLocation func_110775_a(Entity entity) {
      return TEXTURE;
   }

   protected boolean func_177070_b(Entity entity) {
      return false;
   }

   protected void func_177067_a(Entity entity, double x, double y, double z) {
   }

   public void func_76986_a(Entity entity, double x, double y, double z, float yaw, float partial) {
      boolean culling = GL11.glIsEnabled(2884);
      boolean blending = GL11.glIsEnabled(3042);
      int sourceRgb = GL11.glGetInteger(32969);
      int destinationRgb = GL11.glGetInteger(32968);
      int sourceAlpha = GL11.glGetInteger(32971);
      int destinationAlpha = GL11.glGetInteger(32970);
      GlStateManager.func_179128_n(5888);
      GlStateManager.func_179094_E();
      GlStateManager.func_179128_n(5890);
      GlStateManager.func_179094_E();
      GlStateManager.func_179096_D();
      float framePartial = !Float.isNaN(partial) && !Float.isInfinite(partial) ? MathHelper.func_76131_a(partial, 0.0F, 1.0F) : 0.0F;
      float age = entity.field_70173_aa + framePartial;
      GlStateManager.func_179109_b(age * 0.03F % 1.0F, 0.0F, 0.0F);
      GlStateManager.func_179128_n(5888);

      try {
         GlStateManager.func_179137_b(x, y, z);
         GlStateManager.func_179131_c(1.0F, 1.0F, 1.0F, 1.0F);
         this.func_110776_a(TEXTURE);
         GlStateManager.func_179129_p();
         GlStateManager.func_179147_l();
         GlStateManager.func_179120_a(770, 771, 1, 0);
         this.wind.field_78796_g = age * 16.0F * (float) (Math.PI / 180.0);
         this.charge.field_78796_g = -age * 16.0F * (float) (Math.PI / 180.0);
         this.wind.func_78785_a(0.0625F);
         this.charge.func_78785_a(0.0625F);
      } finally {
         GlStateManager.func_179120_a(sourceRgb, destinationRgb, sourceAlpha, destinationAlpha);
         if (blending) {
            GlStateManager.func_179147_l();
         } else {
            GlStateManager.func_179084_k();
         }

         if (culling) {
            GlStateManager.func_179089_o();
         } else {
            GlStateManager.func_179129_p();
         }

         GlStateManager.func_179128_n(5890);
         GlStateManager.func_179121_F();
         GlStateManager.func_179128_n(5888);
         GlStateManager.func_179121_F();
      }
   }
}
