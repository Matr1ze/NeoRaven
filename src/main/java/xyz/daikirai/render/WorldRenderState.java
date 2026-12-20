package xyz.daikirai.render;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.entity.Entity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.Vec3;
import org.lwjgl.opengl.GL11;
import xyz.daikirai.gui.onyx.render.Shader;

public final class WorldRenderState implements AutoCloseable {
   private final int active = GL11.glGetInteger(34016);
   private final int program = OpenGlHelper.field_148824_g ? GL11.glGetInteger(35725) : 0;
   private final int matrix = GL11.glGetInteger(2976);

   public WorldRenderState(boolean throughWalls) {
      GL11.glPushAttrib(1048575);
      GL11.glMatrixMode(5888);
      GL11.glPushMatrix();
      Shader.unbind();
      OpenGlHelper.func_77473_a(OpenGlHelper.field_77476_b);
      GL11.glDisable(3553);
      OpenGlHelper.func_77473_a(OpenGlHelper.field_77478_a);
      GL11.glDisable(3553);
      GL11.glDisable(2896);
      GL11.glDisable(2912);
      GL11.glDisable(3008);
      GL11.glDisable(2884);
      GL11.glEnable(3042);
      OpenGlHelper.func_148821_a(770, 771, 1, 0);
      GL11.glDepthMask(false);
      if (throughWalls) {
         GL11.glDisable(2929);
      } else {
         GL11.glEnable(2929);
      }

      GL11.glShadeModel(7425);
      GL11.glEnable(2848);
   }

   @Override
   public void close() {
      GL11.glMatrixMode(5888);
      GL11.glPopMatrix();
      GL11.glPopAttrib();
      if (OpenGlHelper.field_148824_g) {
         OpenGlHelper.func_153161_d(this.program);
      }

      GlStateManager.func_179138_g(this.active);
      GL11.glMatrixMode(this.matrix);
   }

   public static Vec3 position(Entity entity, float partial) {
      return new Vec3(
         entity.field_70169_q + (entity.field_70165_t - entity.field_70169_q) * partial,
         entity.field_70167_r + (entity.field_70163_u - entity.field_70167_r) * partial,
         entity.field_70166_s + (entity.field_70161_v - entity.field_70166_s) * partial
      );
   }

   public static Vec3 camera(float partial) {
      return position(Minecraft.func_71410_x().func_175606_aa(), partial);
   }

   public static void color(int rgb, double opacity) {
      GL11.glColor4d((rgb >> 16 & 0xFF) / 255.0, (rgb >> 8 & 0xFF) / 255.0, (rgb & 0xFF) / 255.0, Math.max(0.0, Math.min(1.0, opacity)));
   }

   public static int mix(int a, int b, double t) {
      int r = (int)((a >> 16 & 0xFF) + ((b >> 16 & 0xFF) - (a >> 16 & 0xFF)) * t);
      int g = (int)((a >> 8 & 0xFF) + ((b >> 8 & 0xFF) - (a >> 8 & 0xFF)) * t);
      int bl = (int)((a & 0xFF) + ((b & 0xFF) - (a & 0xFF)) * t);
      return 0xFF000000 | r << 16 | g << 8 | bl;
   }

   public static void box(AxisAlignedBB b, boolean outline) {
      double[][] p = new double[][]{
         {b.field_72340_a, b.field_72338_b, b.field_72339_c},
         {b.field_72336_d, b.field_72338_b, b.field_72339_c},
         {b.field_72336_d, b.field_72337_e, b.field_72339_c},
         {b.field_72340_a, b.field_72337_e, b.field_72339_c},
         {b.field_72340_a, b.field_72338_b, b.field_72334_f},
         {b.field_72336_d, b.field_72338_b, b.field_72334_f},
         {b.field_72336_d, b.field_72337_e, b.field_72334_f},
         {b.field_72340_a, b.field_72337_e, b.field_72334_f}
      };
      int[] indices = outline
         ? new int[]{0, 1, 1, 2, 2, 3, 3, 0, 4, 5, 5, 6, 6, 7, 7, 4, 0, 4, 1, 5, 2, 6, 3, 7}
         : new int[]{0, 1, 2, 3, 4, 7, 6, 5, 0, 4, 5, 1, 3, 2, 6, 7, 0, 3, 7, 4, 1, 5, 6, 2};
      GL11.glBegin(outline ? 1 : 7);

      for (int i : indices) {
         GL11.glVertex3d(p[i][0], p[i][1], p[i][2]);
      }

      GL11.glEnd();
   }
}
