package xyz.daikirai.module.render;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.Vec3;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import org.lwjgl.opengl.GL11;
import xyz.daikirai.client.Overlay;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.render.HaloSprites;
import xyz.daikirai.render.WorldRenderState;

public final class HaloModule extends VisualModule {
   private static final double HEAD_HEIGHT = 1.4;
   private static final double FLOAT_HEIGHT = 0.1;
   private static final long FLOAT_MS = 2000L;
   private final SliderSetting style = this.mode("Style", 0, "Shiroko", "Serika", "Hoshino");
   private final SliderSetting size = this.slider("Size", 1.5, 0.1, 3.0, 0.1, "");
   private final SliderSetting spacing = this.slider("Spacing", 0.65, 0.5, 2.0, 0.05, "");
   private final SliderSetting xRot = this.slider("X Rot", 0.0, -90.0, 90.0, 1.0, " deg");
   private final SliderSetting yRot = this.slider("Y Rot", 0.0, -90.0, 90.0, 1.0, " deg");
   private final ButtonSetting inFirstPerson = this.toggle("Render In First Person", false);
   private final ButtonSetting followPitch = this.toggle("Follow Pitch", false);

   public HaloModule(int key) {
      super("Halo", key);
   }

   private double floatOffset() {
      long period = 4000L;
      long phase = System.currentTimeMillis() % period;
      double t = phase < 2000L ? phase / 2000.0 : (period - phase) / 2000.0;
      double eased = t < 0.5 ? 4.0 * t * t * t : 1.0 - Math.pow(-2.0 * t + 2.0, 3.0) / 2.0;
      return 0.1 * eased;
   }

   private String styleName() {
      switch ((int)Math.round(this.style.getInput())) {
         case 1:
            return "serika";
         case 2:
            return "hoshino";
         default:
            return "shiroko";
      }
   }

   @SubscribeEvent
   public void render(RenderWorldLastEvent event) {
      Minecraft mc = Minecraft.func_71410_x();
      EntityPlayer player = mc.field_71439_g;
      if (player != null && mc.field_71441_e != null && Overlay.canRender()) {
         if (mc.field_71474_y.field_74320_O != 0 || this.inFirstPerson.isToggled()) {
            String style = this.styleName();
            List<Integer> layers = HaloSprites.layers(style);
            if (!layers.isEmpty()) {
               float partial = event.partialTicks;
               double x = player.field_70142_S + (player.field_70165_t - player.field_70142_S) * partial;
               double y = player.field_70137_T + (player.field_70163_u - player.field_70137_T) * partial;
               double z = player.field_70136_U + (player.field_70161_v - player.field_70136_U) * partial;
               Vec3 camera = WorldRenderState.camera(partial);
               float yaw = player.field_70126_B + (player.field_70177_z - player.field_70126_B) * partial;
               float pitch = player.field_70127_C + (player.field_70125_A - player.field_70127_C) * partial;
               float width = (float)this.size.getInput();
               double layerSpacing = 0.08 * (width / 1.5) * (style.equals("hoshino") ? 0.75 : 1.0);
               GL11.glPushAttrib(1048575);
               HaloModule.GlStateManagerShim.begin();
               GL11.glMatrixMode(5888);
               GL11.glPushMatrix();

               try {
                  GL11.glTranslated(x - camera.field_72450_a, y + 1.4 - camera.field_72448_b, z - camera.field_72449_c);
                  GL11.glRotated(-yaw, 0.0, 1.0, 0.0);
                  if (this.followPitch.isToggled()) {
                     GL11.glRotated(pitch, 1.0, 0.0, 0.0);
                  }

                  GL11.glRotated(this.xRot.getInput(), 0.0, 0.0, 1.0);
                  GL11.glRotated(this.yRot.getInput(), 1.0, 0.0, 0.0);
                  GL11.glTranslated(0.0, this.spacing.getInput(), 0.0);
                  GL11.glRotated(-90.0, 1.0, 0.0, 0.0);
                  GL11.glTranslated(0.0, this.floatOffset(), 0.0);
                  GL11.glRotated(90.0, 1.0, 0.0, 0.0);

                  for (int texture : layers) {
                     GL11.glBindTexture(3553, texture);
                     quad(-width * 0.5F, -width * 0.5F, width, width);
                     GL11.glRotated(-90.0, 1.0, 0.0, 0.0);
                     GL11.glTranslated(0.0, layerSpacing, 0.0);
                     GL11.glRotated(90.0, 1.0, 0.0, 0.0);
                  }
               } finally {
                  GL11.glPopMatrix();
                  HaloModule.GlStateManagerShim.end();
                  GL11.glPopAttrib();
               }
            }
         }
      }
   }

   private static void quad(float x, float y, float width, float height) {
      GL11.glBegin(7);
      GL11.glTexCoord2f(0.0F, 1.0F);
      GL11.glVertex2f(x, y + height);
      GL11.glTexCoord2f(1.0F, 1.0F);
      GL11.glVertex2f(x + width, y + height);
      GL11.glTexCoord2f(1.0F, 0.0F);
      GL11.glVertex2f(x + width, y);
      GL11.glTexCoord2f(0.0F, 0.0F);
      GL11.glVertex2f(x, y);
      GL11.glEnd();
   }

   private static final class GlStateManagerShim {
      static void begin() {
         GL11.glDisable(2896);
         GL11.glDisable(2912);
         GL11.glDisable(2884);
         GL11.glDisable(3008);
         GL11.glEnable(3042);
         GL11.glBlendFunc(770, 771);
         GL11.glDepthMask(false);
         GL11.glEnable(3553);
         GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
      }

      static void end() {
         GL11.glDepthMask(true);
         GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
      }
   }
}
