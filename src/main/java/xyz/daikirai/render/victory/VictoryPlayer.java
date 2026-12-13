package xyz.daikirai.render.victory;

import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelBox;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.Tessellator;
import org.lwjgl.opengl.GL11;
import xyz.daikirai.render.WorldRenderState;

/** A posed skin snapshot. Split legs use the upper and lower halves of the original skin. */
final class VictoryPlayer {
    private final ModelRenderer model = new ModelRenderer(new ModelBase() {}).setTextureSize(64, 64);
    private final ModelBox head = part(0, 0, 8, 8, 8);
    private final ModelBox hat = new ModelBox(model, 32, 0, -4, 0, -4, 8, 8, 8, .35f);
    private final ModelBox body = part(16, 16, 8, 12, 4);
    private final ModelBox rightArm;
    private final ModelBox leftArm;
    private final ModelBox finger = part(46, 28, 1, 3, 1);
    private final ModelBox rightThigh = part(0, 16, 4, 6, 4);
    private final ModelBox rightShin = part(0, 22, 4, 6, 4);
    private final ModelBox leftThigh = part(16, 48, 4, 6, 4);
    private final ModelBox leftShin = part(16, 54, 4, 6, 4);
    private final double heading;

    VictoryPlayer(boolean slim, double heading) {
        rightArm = part(40, 16, slim ? 3 : 4, 12, 4);
        leftArm = part(32, 48, slim ? 3 : 4, 12, 4);
        this.heading = heading;
    }

    private ModelBox part(int u, int v, int width, int height, int depth) {
        return new ModelBox(model, u, v, -width / 2f, 0, -depth / 2f, width, height, depth, 0);
    }

    void render(int texture, double lift, double flash, double opacity) {
        render(texture, lift, flash, opacity, false);
    }

    void render(int texture, double lift, double flash, double opacity, boolean floating) {
        GL11.glPushMatrix();
        GL11.glRotated(heading, 0, 1, 0);
        if (floating) GL11.glRotated(180, 0, 1, 0);
        GL11.glScaled(-.0625, -.0625, .0625);
        GL11.glDepthMask(true);
        GL11.glEnable(GL11.GL_ALPHA_TEST);
        GL11.glAlphaFunc(GL11.GL_GREATER, .01f);
        GL11.glEnable(GL11.GL_TEXTURE_2D);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture);
        int tint = floating ? WorldRenderState.mix(0xe4ceff, 0xf87311, flash)
                : WorldRenderState.mix(0x443643, 0xffdf96, .23 * lift + flash * .77);
        WorldRenderState.color(tint, opacity);
        pose(lift, floating);
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        GL11.glDisable(GL11.GL_ALPHA_TEST);
        GL11.glDepthMask(false);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
        GL11.glDepthFunc(GL11.GL_LEQUAL);
        WorldRenderState.color(floating ? 0xaa540c : 0xffd777, flash * opacity);
        if (flash > 0) pose(lift, floating);
        GL11.glPolygonMode(GL11.GL_FRONT_AND_BACK, GL11.GL_LINE);
        GL11.glLineWidth(1.1f);
        WorldRenderState.color(0xffde90, (.13 + lift * .26 + (floating ? .22 * flash : 0)) * opacity);
        pose(lift, floating);
        GL11.glPolygonMode(GL11.GL_FRONT_AND_BACK, GL11.GL_FILL);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GL11.glPopMatrix();
    }

    private void pose(double lift, boolean floating) {
        if (floating) {
            pointUp(lift);
            return;
        }
        draw(rightThigh, -2, -8, 0, 0, 0);
        draw(rightShin, -2, -2, -2, 90, 0);
        draw(leftThigh, 2, -8, 1, -90, 0);
        draw(leftShin, 2, -8, -5, 0, 0);
        GL11.glPushMatrix();
        GL11.glTranslated(0, -8, 0);
        GL11.glRotated(23 - 26 * lift, 1, 0, 0);
        draw(body, 0, -12, 0, 0, 0);
        GL11.glPushMatrix();
        GL11.glTranslated(0, -12, 0);
        GL11.glRotated(18 - 47 * lift, 1, 0, 0);
        draw(head, 0, -8, 0, 0, 0);
        draw(hat, 0, -8, 0, 0, 0);
        GL11.glPopMatrix();
        draw(rightArm, -6, -10, 0, -40 - 127 * lift, -14);
        draw(leftArm, 6, -10, 0, -40 - 127 * lift, 14);
        GL11.glPopMatrix();
    }

    private void pointUp(double lift) {
        draw(body, 0, -24, 0, 0, 0);
        GL11.glPushMatrix();
        GL11.glTranslated(0, -24, 0);
        GL11.glRotated(-42 * lift, 1, 0, 0);
        draw(head, 0, -8, 0, 0, 0);
        draw(hat, 0, -8, 0, 0, 0);
        GL11.glPopMatrix();
        GL11.glPushMatrix();
        GL11.glTranslated(-6, -22, 0);
        GL11.glRotated(-9 * lift, 0, 0, 1);
        GL11.glRotated(-175 * lift, 1, 0, 0);
        draw(rightArm, 0, 0, 0, 0, 0);
        draw(finger, 0, 12, 0, 0, 0);
        GL11.glPopMatrix();
        draw(leftArm, 6, -22, 0, 16 * lift, -26 * lift);
        draw(rightThigh, -2, -12, 0, 8 * lift, 0);
        draw(rightShin, -2, -6, .84 * lift, 13 * lift, 0);
        double angle = Math.toRadians(-49 * lift);
        draw(leftThigh, 2, -12, 0, -49 * lift, 0);
        draw(leftShin, 2, -12 + 6 * Math.cos(angle), 6 * Math.sin(angle), 25 * lift, 0);
    }

    private static void draw(ModelBox box, double x, double y, double z, double pitch, double roll) {
        GL11.glPushMatrix();
        GL11.glTranslated(x, y, z);
        GL11.glRotated(roll, 0, 0, 1);
        GL11.glRotated(pitch, 1, 0, 0);
        box.render(Tessellator.getInstance().getWorldRenderer(), 1);
        GL11.glPopMatrix();
    }
}
