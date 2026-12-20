package xyz.daikirai.render.victory;

import java.nio.Buffer;
import java.nio.FloatBuffer;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import xyz.daikirai.gui.onyx.render.Shader;
import xyz.daikirai.render.WorldRenderState;

final class ChampionsSky {
   private static Shader sky;
   private final FloatBuffer view = BufferUtils.createFloatBuffer(16);

   void render(double time, double entry, double fade) {
      double strength = VictoryScene.smooth(0.02, 0.73, entry) * fade;
      tint(strength);
      if (!(entry <= 0.17)) {
         GL11.glPushMatrix();
         ((Buffer)this.view).clear();
         GL11.glGetFloat(2982, this.view);
         this.view.put(12, 0.0F).put(13, 0.0F).put(14, 0.0F);
         ((Buffer)this.view).rewind();
         GL11.glLoadMatrix(this.view);
         GL11.glDepthRange(1.0, 1.0);
         if (sky == null) {
            sky = Shader.load("onyx_champions_sky");
         }

         if (sky.valid()) {
            sky.use();
            sky.uniform1f("uTime", (float)time);
         }

         for (int band = -16; band < 16; band++) {
            double low = Math.PI * band / 32.0;
            double high = Math.PI * (band + 1) / 32.0;
            GL11.glBegin(8);

            for (int i = 0; i <= 48; i++) {
               double angle = i * Math.PI / 24.0;
               point(angle, low, time, entry, fade);
               point(angle, high, time, entry, fade);
            }

            GL11.glEnd();
         }

         Shader.unbind();
         GL11.glDepthRange(0.0, 1.0);
         GL11.glPopMatrix();
      }
   }

   private static void point(double angle, double latitude, double time, double entry, double fade) {
      double y = Math.sin(latitude);
      double front = 0.17 + 0.64 * Math.max(0.0, y) + 0.035 * (1.0 + Math.sin(7.0 * angle)) * Math.cos(latitude);
      double cover = VictoryScene.smooth(front, front + 0.12, entry);
      double wave = 0.5 + 0.5 * Math.cos(11.0 * y - 4.0 * time + 0.4 * Math.sin(5.0 * angle));
      int shade = WorldRenderState.mix(2164996, 14977569, 0.42 * wave * wave + 0.56 * (1.0 - cover));
      WorldRenderState.color(shade, cover * fade);
      GL11.glVertex3d(16.0 * Math.cos(latitude) * Math.sin(angle), 16.0 * y, 16.0 * Math.cos(latitude) * Math.cos(angle));
   }

   private static void tint(double strength) {
      GL11.glMatrixMode(5889);
      GL11.glPushMatrix();
      GL11.glLoadIdentity();
      GL11.glMatrixMode(5888);
      GL11.glPushMatrix();
      GL11.glLoadIdentity();
      GL11.glDisable(2929);
      GL11.glBlendFunc(0, 768);
      WorldRenderState.color(WorldRenderState.mix(16777215, 12811090, strength), 1.0);
      GL11.glRectd(-1.0, -1.0, 1.0, 1.0);
      GL11.glBlendFunc(770, 771);
      GL11.glBegin(6);
      WorldRenderState.color(15498775, 0.12 * strength);
      GL11.glVertex2d(0.0, 0.0);
      WorldRenderState.color(2098432, 0.42 * strength);

      for (int i = 0; i <= 48; i++) {
         GL11.glVertex2d(1.5 * Math.cos(i * Math.PI / 24.0), 1.5 * Math.sin(i * Math.PI / 24.0));
      }

      GL11.glEnd();
      GL11.glEnable(2929);
      GL11.glPopMatrix();
      GL11.glMatrixMode(5889);
      GL11.glPopMatrix();
      GL11.glMatrixMode(5888);
   }
}
