package xyz.daikirai.module.render;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.MathHelper;
import net.minecraft.util.Vec3;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import org.lwjgl.opengl.GL11;
import xyz.daikirai.gui.onyx.render.Shader;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.ColorSetting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.render.WingShape;
import xyz.daikirai.render.WorldRenderState;
import xyz.daikirai.render.XYRecord;

public final class WingsModule extends VisualModule {
   private final SliderSetting type = this.mode("Wing type", 0, "Angelic", "Dragon", "Butterfly", "Phoenix", "Crystal", "Mechanical", "Fairy", "Demon");
   private final SliderSetting fill = this.mode("Fill", 1, "Solid", "Shader");
   private final ButtonSetting self = this.toggle("Targets: Self", true);
   private final ButtonSetting players = this.toggle("Targets: Players", false);
   private final SliderSetting scale = this.slider("Scale", 1.0, 0.3, 3.0, 0.1, "x");
   private final SliderSetting angle = this.slider("Angle", 20.0, 0.0, 90.0, 1.0, " deg");
   private final SliderSetting height = this.slider("Height", 1.5, 0.8, 2.5, 0.05, "");
   private final SliderSetting depth = this.slider("Depth", 0.15, 0.0, 0.5, 0.01, "");
   private final ButtonSetting flapping = this.toggle("Flapping", true);
   private final SliderSetting strength = this.slider("Flap strength", 30.0, 5.0, 60.0, 1.0, "");
   private final SliderSetting speed = this.slider("Flap speed", 3.0, 0.5, 8.0, 0.5, "");
   private final ButtonSetting throughWalls = this.toggle("Through walls", false);
   private final ColorSetting color = this.color("Color", -1);
   private final SliderSetting opacity = this.slider("Opacity", 100.0, 5.0, 100.0, 1.0, "%");
   private Shader aurora;

   public WingsModule(int key) {
      super("Wings", key);
   }

   @SubscribeEvent
   public void render(RenderWorldLastEvent event) {
      if (mc.field_71441_e != null && mc.field_71439_g != null && mc.func_175606_aa() != null) {
         Vec3 origin = WorldRenderState.camera(event.partialTicks);

         try (WorldRenderState state = new WorldRenderState(this.throughWalls.isToggled())) {
            for (EntityPlayer player : mc.field_71441_e.field_73010_i) {
               if (player.func_70089_S()
                  && !player.func_70090_H()
                  && (player == mc.field_71439_g ? this.self.isToggled() && mc.field_71474_y.field_74320_O != 0 : this.players.isToggled())) {
                  this.drawPlayer(player, origin, event.partialTicks);
               }
            }
         }
      }
   }

   private void drawPlayer(EntityPlayer player, Vec3 origin, float partial) {
      Vec3 p = WorldRenderState.position(player, partial).func_178788_d(origin);
      float yaw = player.field_70760_ar + MathHelper.func_76142_g(player.field_70761_aq - player.field_70760_ar) * partial;
      boolean sneak = player.func_70093_af();
      double motion = Math.min(1.0, Math.sqrt(player.field_70159_w * player.field_70159_w + player.field_70179_y * player.field_70179_y) * 10.0);
      this.drawAt(p, yaw, sneak, motion, player.field_70173_aa + partial);
   }

   public void preview(Vec3 position, float yaw, double seconds) {
      try (WorldRenderState state = new WorldRenderState(this.throughWalls.isToggled())) {
         this.drawAt(position, yaw, false, 0.0, seconds * 20.0);
      }
   }

   private void drawAt(Vec3 p, float yaw, boolean sneak, double motion, double ticks) {
      double flap = this.flapping.isToggled() ? Math.sin(ticks * 0.12 * this.speed.getInput() / 3.0) * 4.5 * this.strength.getInput() / 30.0 : 0.0;
      double open = flap + motion * 0.18 - this.angle.getInput();
      GL11.glPushMatrix();

      try {
         GL11.glTranslated(p.field_72450_a, p.field_72448_b, p.field_72449_c);
         GL11.glRotatef(180.0F - yaw, 0.0F, 1.0F, 0.0F);
         if (sneak) {
            GL11.glRotatef(18.0F, 1.0F, 0.0F, 0.0F);
         }

         GL11.glTranslated(0.0, (sneak ? 0.96 : 1.38) + this.height.getInput() - 1.5, 0.1 + this.depth.getInput() - 0.15);
         GL11.glScaled(this.scale.getInput(), this.scale.getInput(), this.scale.getInput());

         for (int side : new int[]{-1, 1}) {
            GL11.glPushMatrix();
            GL11.glTranslated(side * 0.06, 0.0, 0.02);
            GL11.glRotated(side * open, 0.0, 1.0, 0.0);
            GL11.glRotatef(side * -11, 0.0F, 0.0F, 1.0F);
            GL11.glRotatef(-4.0F, 1.0F, 0.0F, 0.0F);
            this.drawWing(side);
            GL11.glPopMatrix();
         }
      } finally {
         GL11.glPopMatrix();
      }
   }

   private void drawWing(int side) {
      WingShape shape = WingShape.values()[(int)this.type.getInput()];
      XYRecord[] vertices = shape.getXYRecordArray();
      int base = this.color.color();
      double alpha = this.opacity.getInput() / 100.0;
      membrane(vertices, side, 1.22, WorldRenderState.mix(base, -1, 0.28), alpha * 0.22, 0.0);
      membrane(vertices, side, 0.84, WorldRenderState.mix(base, -1, 0.55), alpha * 0.26, 0.0);
      if (this.fill.getInput() == 1.0) {
         if (this.aurora == null) {
            this.aurora = Shader.load("onyx_wings_aurora");
         }

         if (this.aurora.valid()) {
            this.aurora.use();
            this.aurora.uniform1f("uTime", (float)(System.nanoTime() % 180000000000L) / 1.0E9F);
            this.aurora.uniform2f("uResolution", mc.field_71443_c, mc.field_71440_d);
         }
      }

      membrane(vertices, side, 1.0, base, alpha, alpha * 0.45);
      Shader.unbind();
      GL11.glLineWidth(2.2F);
      WorldRenderState.color(base, alpha * 0.95);
      GL11.glBegin(2);

      for (XYRecord vertex : vertices) {
         GL11.glVertex3f(side * vertex.x(), vertex.y(), 0.0F);
      }

      GL11.glEnd();
      GL11.glBegin(1);

      for (int index : shape.getIntArray()) {
         if (index < vertices.length) {
            XYRecord vertex = vertices[index];
            WorldRenderState.color(WorldRenderState.mix(base, -1, 0.28), Math.max(0.03137254901960784 * alpha, alpha * 0.15));
            GL11.glVertex3f(0.0F, 0.0F, 0.0F);
            WorldRenderState.color(WorldRenderState.mix(base, -1, 0.28), alpha * 0.2 * vertex.alphaMul());
            GL11.glVertex3f(side * vertex.x() * 0.96F, vertex.y() * 0.96F, 0.0F);
         }
      }

      GL11.glEnd();
   }

   private static void membrane(XYRecord[] vertices, int side, double size, int color, double root, double edge) {
      GL11.glBegin(4);

      for (int i = 0; i < vertices.length; i++) {
         WorldRenderState.color(color, root);
         GL11.glVertex3f(0.0F, 0.0F, 0.0F);

         for (XYRecord vertex : new XYRecord[]{vertices[i], vertices[(i + 1) % vertices.length]}) {
            WorldRenderState.color(color, edge * vertex.alphaMul());
            GL11.glVertex3d(side * vertex.x() * size, vertex.y() * size, 0.0);
         }
      }

      GL11.glEnd();
   }
}
