package xyz.daikirai.render.victory;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelBox;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.texture.ITextureObject;
import org.lwjgl.opengl.GL11;
import xyz.daikirai.render.WorldRenderState;

final class GiantPlayer {
   private final ModelRenderer atlas = new ModelRenderer(new ModelBase() {}).func_78787_b(64, 64);
   private final ModelBox head = this.part(0, 0, 8, 8, 8);
   private final ModelBox torso = this.part(16, 16, 8, 12, 4);
   private final ModelBox rightLeg = this.part(0, 16, 4, 12, 4);
   private final ModelBox leftLeg = this.part(16, 48, 4, 12, 4);
   private final ModelBox rightArm;
   private final ModelBox leftArm;

   GiantPlayer() {
      int width = "slim".equals(Minecraft.func_71410_x().field_71439_g.func_175154_l()) ? 3 : 4;
      this.rightArm = this.part(40, 16, width, 12, 4);
      this.leftArm = this.part(32, 48, width, 12, 4);
   }

   private ModelBox part(int u, int v, int width, int height, int depth) {
      return new ModelBox(this.atlas, u, v, -width / 2.0F, 0.0F, -depth / 2.0F, width, height, depth, 0.0F);
   }

   void render(ITextureObject skin, double time, double pulse, double opacity) {
      double lift = VictoryScene.smooth(1.0, 2.55, time);
      double sway = Math.sin(time * 0.72);
      GL11.glPushMatrix();
      GL11.glTranslated(0.0, 1.8 + lift * 1.65 + 0.38 * sway, 22.0 + 5.0 * (1.0 - lift));
      GL11.glScaled(-1.02, -1.02, 1.02);
      GL11.glRotated(6.0 * sway, 0.0, 1.0, 0.0);
      GL11.glRotated(-6.0 + 2.0 * Math.cos(time * 0.81), 1.0, 0.0, 0.0);
      GL11.glEnable(2884);
      GL11.glCullFace(1029);
      if (skin != null) {
         GL11.glEnable(3553);
         GL11.glBindTexture(3553, skin.func_110552_b());
      }

      WorldRenderState.color(590855, opacity);
      limb(this.leftLeg, 2.0, 12.0, 8.0 + 4.0 * sway, -6.0);
      limb(this.rightLeg, -2.0, 12.0, -11.0 + 3.0 * sway, 10.0);
      WorldRenderState.color(1050120, opacity);
      double spread = 29.0 + 58.0 * lift + 8.0 * Math.sin(time * 0.92);
      limb(this.leftArm, 4.5, 1.7, -17.0 + 7.0 * sway, -spread);
      limb(this.rightArm, -4.5, 1.7, -23.0 - 6.0 * sway, spread + 7.0);
      WorldRenderState.color(590853, opacity);
      limb(this.torso, 0.0, 0.0, 0.0, 0.0);
      GL11.glRotated(29.0 - 17.0 * lift + 5.0 * sway, 1.0, 0.0, 0.0);
      GL11.glRotated(9.0 * Math.sin(time * 0.46), 0.0, 1.0, 0.0);
      WorldRenderState.color(1378569, opacity);
      limb(this.head, 0.0, -8.0, 0.0, 0.0);
      GL11.glDisable(3553);
      GL11.glDisable(2884);
      GL11.glBlendFunc(770, 1);

      for (int side = -1; side <= 1; side += 2) {
         double x = 2 * side;
         GL11.glBegin(6);
         WorldRenderState.color(16728857, opacity * (0.72 + 0.28 * pulse));
         GL11.glVertex3d(x, -3.55, -4.02);
         WorldRenderState.color(16717568, 0.0);

         for (int i = 0; i <= 24; i++) {
            GL11.glVertex3d(x + 1.6 * Math.cos(i * Math.PI / 12.0), -3.55 + 0.85 * Math.sin(i * Math.PI / 12.0), -4.02);
         }

         GL11.glEnd();
         WorldRenderState.color(16758366, opacity);
         GL11.glBegin(7);
         GL11.glVertex3d(x - 0.26, -3.74, -4.04);
         GL11.glVertex3d(x + 0.26, -3.74, -4.04);
         GL11.glVertex3d(x + 0.26, -3.36, -4.04);
         GL11.glVertex3d(x - 0.26, -3.36, -4.04);
         GL11.glEnd();
      }

      GL11.glPopMatrix();
   }

   private static void limb(ModelBox part, double x, double y, double pitch, double roll) {
      GL11.glPushMatrix();
      GL11.glTranslated(x, y, 0.0);
      GL11.glRotated(roll, 0.0, 0.0, 1.0);
      GL11.glRotated(pitch, 1.0, 0.0, 0.0);
      part.func_178780_a(Tessellator.func_178181_a().func_178180_c(), 1.0F);
      GL11.glPopMatrix();
   }
}
