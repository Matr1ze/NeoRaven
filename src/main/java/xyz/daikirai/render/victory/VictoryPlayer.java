package xyz.daikirai.render.victory;

import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelBox;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.Tessellator;
import org.lwjgl.opengl.GL11;
import xyz.daikirai.render.WorldRenderState;

final class VictoryPlayer {
   private final ModelRenderer model = new ModelRenderer(new ModelBase() {}).func_78787_b(64, 64);
   private final ModelBox head = this.part(0, 0, 8, 8, 8);
   private final ModelBox hat = new ModelBox(this.model, 32, 0, -4.0F, 0.0F, -4.0F, 8, 8, 8, 0.35F);
   private final ModelBox body = this.part(16, 16, 8, 12, 4);
   private final ModelBox rightArm;
   private final ModelBox leftArm;
   private final ModelBox finger = this.part(46, 28, 1, 3, 1);
   private final ModelBox rightThigh = this.part(0, 16, 4, 6, 4);
   private final ModelBox rightShin = this.part(0, 22, 4, 6, 4);
   private final ModelBox leftThigh = this.part(16, 48, 4, 6, 4);
   private final ModelBox leftShin = this.part(16, 54, 4, 6, 4);
   private final double heading;

   VictoryPlayer(boolean slim, double heading) {
      this.rightArm = this.part(40, 16, slim ? 3 : 4, 12, 4);
      this.leftArm = this.part(32, 48, slim ? 3 : 4, 12, 4);
      this.heading = heading;
   }

   private ModelBox part(int u, int v, int width, int height, int depth) {
      return new ModelBox(this.model, u, v, -width / 2.0F, 0.0F, -depth / 2.0F, width, height, depth, 0.0F);
   }

   void render(int texture, double lift, double flash, double opacity) {
      this.render(texture, lift, flash, opacity, false);
   }

   void render(int texture, double lift, double flash, double opacity, boolean floating) {
      GL11.glPushMatrix();
      GL11.glRotated(this.heading, 0.0, 1.0, 0.0);
      if (floating) {
         GL11.glRotated(180.0, 0.0, 1.0, 0.0);
      }

      GL11.glScaled(-0.0625, -0.0625, 0.0625);
      GL11.glDepthMask(true);
      GL11.glEnable(3008);
      GL11.glAlphaFunc(516, 0.01F);
      GL11.glEnable(3553);
      GL11.glBindTexture(3553, texture);
      int tint = floating ? WorldRenderState.mix(14995199, 16282385, flash) : WorldRenderState.mix(4470339, 16768918, 0.23 * lift + flash * 0.77);
      WorldRenderState.color(tint, opacity);
      this.pose(lift, floating);
      GL11.glDisable(3553);
      GL11.glDisable(3008);
      GL11.glDepthMask(false);
      GL11.glBlendFunc(770, 1);
      GL11.glDepthFunc(515);
      WorldRenderState.color(floating ? 11162636 : 16766839, flash * opacity);
      if (flash > 0.0) {
         this.pose(lift, floating);
      }

      GL11.glPolygonMode(1032, 6913);
      GL11.glLineWidth(1.1F);
      WorldRenderState.color(16768656, (0.13 + lift * 0.26 + (floating ? 0.22 * flash : 0.0)) * opacity);
      this.pose(lift, floating);
      GL11.glPolygonMode(1032, 6914);
      GL11.glBlendFunc(770, 771);
      GL11.glPopMatrix();
   }

   private void pose(double lift, boolean floating) {
      if (floating) {
         this.pointUp(lift);
      } else {
         draw(this.rightThigh, -2.0, -8.0, 0.0, 0.0, 0.0);
         draw(this.rightShin, -2.0, -2.0, -2.0, 90.0, 0.0);
         draw(this.leftThigh, 2.0, -8.0, 1.0, -90.0, 0.0);
         draw(this.leftShin, 2.0, -8.0, -5.0, 0.0, 0.0);
         GL11.glPushMatrix();
         GL11.glTranslated(0.0, -8.0, 0.0);
         GL11.glRotated(23.0 - 26.0 * lift, 1.0, 0.0, 0.0);
         draw(this.body, 0.0, -12.0, 0.0, 0.0, 0.0);
         GL11.glPushMatrix();
         GL11.glTranslated(0.0, -12.0, 0.0);
         GL11.glRotated(18.0 - 47.0 * lift, 1.0, 0.0, 0.0);
         draw(this.head, 0.0, -8.0, 0.0, 0.0, 0.0);
         draw(this.hat, 0.0, -8.0, 0.0, 0.0, 0.0);
         GL11.glPopMatrix();
         draw(this.rightArm, -6.0, -10.0, 0.0, -40.0 - 127.0 * lift, -14.0);
         draw(this.leftArm, 6.0, -10.0, 0.0, -40.0 - 127.0 * lift, 14.0);
         GL11.glPopMatrix();
      }
   }

   private void pointUp(double lift) {
      draw(this.body, 0.0, -24.0, 0.0, 0.0, 0.0);
      GL11.glPushMatrix();
      GL11.glTranslated(0.0, -24.0, 0.0);
      GL11.glRotated(-42.0 * lift, 1.0, 0.0, 0.0);
      draw(this.head, 0.0, -8.0, 0.0, 0.0, 0.0);
      draw(this.hat, 0.0, -8.0, 0.0, 0.0, 0.0);
      GL11.glPopMatrix();
      GL11.glPushMatrix();
      GL11.glTranslated(-6.0, -22.0, 0.0);
      GL11.glRotated(-9.0 * lift, 0.0, 0.0, 1.0);
      GL11.glRotated(-175.0 * lift, 1.0, 0.0, 0.0);
      draw(this.rightArm, 0.0, 0.0, 0.0, 0.0, 0.0);
      draw(this.finger, 0.0, 12.0, 0.0, 0.0, 0.0);
      GL11.glPopMatrix();
      draw(this.leftArm, 6.0, -22.0, 0.0, 16.0 * lift, -26.0 * lift);
      draw(this.rightThigh, -2.0, -12.0, 0.0, 8.0 * lift, 0.0);
      draw(this.rightShin, -2.0, -6.0, 0.84 * lift, 13.0 * lift, 0.0);
      double angle = Math.toRadians(-49.0 * lift);
      draw(this.leftThigh, 2.0, -12.0, 0.0, -49.0 * lift, 0.0);
      draw(this.leftShin, 2.0, -12.0 + 6.0 * Math.cos(angle), 6.0 * Math.sin(angle), 25.0 * lift, 0.0);
   }

   private static void draw(ModelBox box, double x, double y, double z, double pitch, double roll) {
      GL11.glPushMatrix();
      GL11.glTranslated(x, y, z);
      GL11.glRotated(roll, 0.0, 0.0, 1.0);
      GL11.glRotated(pitch, 1.0, 0.0, 0.0);
      box.func_178780_a(Tessellator.func_178181_a().func_178180_c(), 1.0F);
      GL11.glPopMatrix();
   }
}
