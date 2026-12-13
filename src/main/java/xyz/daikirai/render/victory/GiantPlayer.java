package xyz.daikirai.render.victory;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelBox;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.texture.ITextureObject;
import org.lwjgl.opengl.GL11;

import static java.lang.Math.*;
import static xyz.daikirai.render.WorldRenderState.color;
import static xyz.daikirai.render.victory.VictoryScene.smooth;

/** A dark, floating version of the local player, posed in the sky's coordinate system. */
final class GiantPlayer {
    private final ModelRenderer atlas = new ModelRenderer(new ModelBase() {}).setTextureSize(64, 64);
    private final ModelBox head = part(0, 0, 8, 8, 8);
    private final ModelBox torso = part(16, 16, 8, 12, 4);
    private final ModelBox rightLeg = part(0, 16, 4, 12, 4);
    private final ModelBox leftLeg = part(16, 48, 4, 12, 4);
    private final ModelBox rightArm;
    private final ModelBox leftArm;

    GiantPlayer() {
        int width = "slim".equals(Minecraft.getMinecraft().thePlayer.getSkinType()) ? 3 : 4;
        rightArm = part(40, 16, width, 12, 4);
        leftArm = part(32, 48, width, 12, 4);
    }

    private ModelBox part(int u, int v, int width, int height, int depth) {
        return new ModelBox(atlas, u, v, -width / 2f, 0, -depth / 2f, width, height, depth, 0);
    }

    void render(ITextureObject skin, double time, double pulse, double opacity) {
        double lift = smooth(1, 2.55, time);
        double sway = sin(time * .72);
        GL11.glPushMatrix();
        GL11.glTranslated(0, 1.8 + lift * 1.65 + .38 * sway, 22 + 5 * (1 - lift));
        GL11.glScaled(-1.02, -1.02, 1.02);
        GL11.glRotated(6 * sway, 0, 1, 0);
        GL11.glRotated(-6 + 2 * cos(time * .81), 1, 0, 0);
        GL11.glEnable(GL11.GL_CULL_FACE);
        GL11.glCullFace(GL11.GL_BACK);
        if (skin != null) {
            GL11.glEnable(GL11.GL_TEXTURE_2D);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, skin.getGlTextureId());
        }
        color(0x090407, opacity);
        limb(leftLeg, 2, 12, 8 + 4 * sway, -6);
        limb(rightLeg, -2, 12, -11 + 3 * sway, 10);
        color(0x100608, opacity);
        double spread = 29 + 58 * lift + 8 * sin(time * .92);
        limb(leftArm, 4.5, 1.7, -17 + 7 * sway, -spread);
        limb(rightArm, -4.5, 1.7, -23 - 6 * sway, spread + 7);
        color(0x090405, opacity);
        limb(torso, 0, 0, 0, 0);
        GL11.glRotated(29 - 17 * lift + 5 * sway, 1, 0, 0);
        GL11.glRotated(9 * sin(time * .46), 0, 1, 0);
        color(0x150909, opacity);
        limb(head, 0, -8, 0, 0);
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        GL11.glDisable(GL11.GL_CULL_FACE);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
        for (int side = -1; side <= 1; side += 2) {
            double x = 2 * side;
            GL11.glBegin(GL11.GL_TRIANGLE_FAN);
            color(0xff4319, opacity * (.72 + .28 * pulse));
            GL11.glVertex3d(x, -3.55, -4.02);
            color(0xff1700, 0);
            for (int i = 0; i <= 24; i++) {
                GL11.glVertex3d(x + 1.6 * cos(i * PI / 12), -3.55 + .85 * sin(i * PI / 12), -4.02);
            }
            GL11.glEnd();
            color(0xffb65e, opacity);
            GL11.glBegin(GL11.GL_QUADS);
            GL11.glVertex3d(x - .26, -3.74, -4.04);
            GL11.glVertex3d(x + .26, -3.74, -4.04);
            GL11.glVertex3d(x + .26, -3.36, -4.04);
            GL11.glVertex3d(x - .26, -3.36, -4.04);
            GL11.glEnd();
        }
        GL11.glPopMatrix();
    }

    private static void limb(ModelBox part, double x, double y, double pitch, double roll) {
        GL11.glPushMatrix();
        GL11.glTranslated(x, y, 0);
        GL11.glRotated(roll, 0, 0, 1);
        GL11.glRotated(pitch, 1, 0, 0);
        part.render(Tessellator.getInstance().getWorldRenderer(), 1);
        GL11.glPopMatrix();
    }
}
